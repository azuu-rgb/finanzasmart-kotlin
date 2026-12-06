package mx.finanzasmart.autenticacion.repositories

import kotlinx.serialization.json.Json as JsonSerializador
import mx.finanzasmart.autenticacion.entities.CodigoVerificacion
import mx.finanzasmart.autenticacion.entities.Contexto
import mx.finanzasmart.autenticacion.entities.DatosRegistro
import mx.finanzasmart.autenticacion.entities.EspacioContexto
import mx.finanzasmart.autenticacion.entities.FamiliaPorCodigo
import mx.finanzasmart.autenticacion.entities.Sesion
import mx.finanzasmart.autenticacion.entities.Usuario
import mx.finanzasmart.autenticacion.entities.UsuarioContexto
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.basedatos.Fila
import mx.finanzasmart.compartido.basedatos.Json
import java.time.OffsetDateTime

class AutenticacionRepository(private val bd: BaseDatos) {
    private val json = JsonSerializador { ignoreUnknownKeys = true }

    private fun usuario(f: Fila) = Usuario(
        id = f.texto("id"), correo = f.texto("correo"), passwordHash = f.texto("password_hash"), estado = f.texto("estado"),
        bloqueadoHasta = f.instanteONulo("bloqueado_hasta"), nombres = f.texto("nombres"), apellidos = f.texto("apellidos"),
    )

    fun buscarPorCorreo(db: Db, correo: String): Usuario? = db.una(
        """SELECT u.id, u.correo, u.password_hash, u.estado, u.bloqueado_hasta, p.nombres, p.apellidos
             FROM usuario u JOIN perfil_usuario p ON p.usuario_id = u.id
            WHERE lower(u.correo) = lower($1) AND u.eliminado_en IS NULL""",
        correo,
    )?.let(::usuario)

    suspend fun buscarPorCorreo(correo: String) = bd.conexion { buscarPorCorreo(it, correo) }

    suspend fun buscarPorId(id: String): Usuario? = bd.una(
        """SELECT u.id, u.correo, u.password_hash, u.estado, u.bloqueado_hasta, p.nombres, p.apellidos
             FROM usuario u JOIN perfil_usuario p ON p.usuario_id = u.id WHERE u.id = $1 AND u.eliminado_en IS NULL""",
        id,
    )?.let(::usuario)

    fun crearUsuarioPendiente(db: Db, correo: String, hash: String, nombres: String, apellidos: String, telefono: String?): String {
        val id = db.una("INSERT INTO usuario (correo, password_hash) VALUES ($1, $2) RETURNING id", correo, hash)!!.texto("id")
        db.ejecutar(
            "INSERT INTO perfil_usuario (usuario_id, nombres, apellidos, telefono) VALUES ($1,$2,$3,$4)",
            id, nombres, apellidos, telefono,
        )
        return id
    }

    fun reemplazarPendiente(db: Db, id: String, hash: String, nombres: String, apellidos: String, telefono: String?) {
        db.ejecutar("UPDATE usuario SET password_hash = $2, actualizado_en = now() WHERE id = $1", id, hash)
        db.ejecutar(
            "UPDATE perfil_usuario SET nombres=$2, apellidos=$3, telefono=$4, actualizado_en=now() WHERE usuario_id=$1",
            id, nombres, apellidos, telefono,
        )
    }

    /** Invalida cualquier código vigente y guarda el nuevo (solo hay uno vigente por usuario). */
    fun emitirCodigo(db: Db, usuarioId: String, hash: String, minutos: Int, datos: DatosRegistro?) {
        db.ejecutar(
            "UPDATE token_seguridad SET usado_en = now() WHERE usuario_id=$1 AND proposito='VERIFICAR_CORREO' AND usado_en IS NULL",
            usuarioId,
        )
        db.ejecutar(
            """INSERT INTO token_seguridad (usuario_id, proposito, token_hash, expira_en, datos)
               VALUES ($1,'VERIFICAR_CORREO',$2, now() + make_interval(mins => $3), $4)""",
            usuarioId, hash, minutos, Json(json.encodeToString(DatosRegistro.serializer(), datos ?: DatosRegistro())),
        )
    }

    private fun codigo(f: Fila) = CodigoVerificacion(
        id = f.texto("id"), tokenHash = f.texto("token_hash"), creadoEn = f.instante("creado_en"), expiraEn = f.instante("expira_en"),
        intentos = f.entero("intentos"),
        datos = (f["datos"] as Json?)?.let { json.decodeFromString(DatosRegistro.serializer(), it.texto) },
    )

    suspend fun codigoVigente(usuarioId: String): CodigoVerificacion? = bd.una(
        """SELECT id, token_hash, creado_en, expira_en, intentos, datos FROM token_seguridad
            WHERE usuario_id=$1 AND proposito='VERIFICAR_CORREO' AND usado_en IS NULL""",
        usuarioId,
    )?.let(::codigo)

    suspend fun ultimoCodigo(usuarioId: String): CodigoVerificacion? = bd.una(
        """SELECT id, token_hash, creado_en, expira_en, intentos, datos FROM token_seguridad
            WHERE usuario_id=$1 AND proposito='VERIFICAR_CORREO' ORDER BY creado_en DESC LIMIT 1""",
        usuarioId,
    )?.let(::codigo)

    suspend fun sumarIntentoCodigo(tokenId: String): Int =
        bd.una("UPDATE token_seguridad SET intentos = intentos + 1 WHERE id=$1 RETURNING intentos", tokenId)!!.entero("intentos")

    fun consumirCodigo(db: Db, tokenId: String) {
        db.ejecutar("UPDATE token_seguridad SET usado_en = now() WHERE id=$1", tokenId)
    }

    fun activarUsuario(db: Db, id: String) {
        db.ejecutar("UPDATE usuario SET estado='ACTIVO', correo_verificado_en=now(), actualizado_en=now() WHERE id=$1", id)
    }

    fun crearEspacioPersonal(db: Db, usuarioId: String): String {
        val id = db.una("INSERT INTO espacio_financiero (tipo, usuario_id) VALUES ('PERSONAL',$1) RETURNING id", usuarioId)!!.texto("id")
        db.ejecutar("INSERT INTO cuenta_financiera (espacio_id, nombre, tipo, moneda_codigo) VALUES ($1,'Efectivo','EFECTIVO','MXN')", id)
        sembrarCategorias(db, id)
        return id
    }

    fun sembrarCategorias(db: Db, espacioId: String) {
        db.ejecutar(
            """INSERT INTO categoria (espacio_id, nombre, tipo, es_predeterminada)
               VALUES ($1, 'Alimentación', 'GASTO', true), ($1, 'Transporte', 'GASTO', true), ($1, 'Vivienda', 'GASTO', true),
                      ($1, 'Servicios', 'GASTO', true), ($1, 'Salud', 'GASTO', true), ($1, 'Educación', 'GASTO', true),
                      ($1, 'Entretenimiento', 'GASTO', true), ($1, 'Ropa', 'GASTO', true), ($1, 'Otros gastos', 'GASTO', true),
                      ($1, 'Salario', 'INGRESO', true), ($1, 'Otros ingresos', 'INGRESO', true)
               ON CONFLICT DO NOTHING""",
            espacioId,
        )
    }

    /** Crea la familia con su espacio financiero; quien la crea queda como ADMIN. */
    fun crearFamilia(db: Db, usuarioId: String, nombre: String, codigo: String, dias: Int): Pair<String, String> {
        val familiaId = db.una(
            """INSERT INTO familia (nombre, creada_por, codigo_union, codigo_union_expira_en)
               VALUES ($1,$2,$3, now() + make_interval(days => $4)) RETURNING id""",
            nombre, usuarioId, codigo, dias,
        )!!.texto("id")
        db.ejecutar("INSERT INTO miembro_familia (familia_id, usuario_id, rol_codigo) VALUES ($1,$2,'ADMIN')", familiaId, usuarioId)
        val espacioId = db.una("INSERT INTO espacio_financiero (tipo, familia_id) VALUES ('FAMILIAR',$1) RETURNING id", familiaId)!!.texto("id")
        db.ejecutar(
            "INSERT INTO cuenta_financiera (espacio_id, nombre, tipo, moneda_codigo) VALUES ($1,'Efectivo familiar','EFECTIVO','MXN')",
            espacioId,
        )
        sembrarCategorias(db, espacioId)
        return familiaId to espacioId
    }

    fun familiaPorCodigo(db: Db, codigo: String, bloquear: Boolean = false): FamiliaPorCodigo? {
        val f = db.una(
            """SELECT id, nombre, codigo_union_usos, codigo_union_max_usos, codigo_union_expira_en
                 FROM familia WHERE codigo_union = $1 AND eliminada_en IS NULL ${if (bloquear) "FOR UPDATE" else ""}""",
            codigo,
        ) ?: return null
        val vigente = f.instanteONulo("codigo_union_expira_en")?.isAfter(OffsetDateTime.now()) == true &&
            f.entero("codigo_union_usos") < f.entero("codigo_union_max_usos")
        return FamiliaPorCodigo(f.texto("id"), f.texto("nombre"), vigente)
    }

    suspend fun familiaPorCodigo(codigo: String) = bd.conexion { familiaPorCodigo(it, codigo) }

    fun unirAFamilia(db: Db, familiaId: String, usuarioId: String, rol: String) {
        db.ejecutar("INSERT INTO miembro_familia (familia_id, usuario_id, rol_codigo) VALUES ($1,$2,$3)", familiaId, usuarioId, rol)
        db.ejecutar("UPDATE familia SET codigo_union_usos = codigo_union_usos + 1 WHERE id=$1", familiaId)
    }

    suspend fun registrarFalloLogin(id: String, maxIntentos: Int, bloqueoMin: Int) {
        bd.ejecutar(
            """UPDATE usuario SET
                 intentos_fallidos = CASE WHEN intentos_fallidos + 1 >= $2 THEN 0 ELSE intentos_fallidos + 1 END,
                 bloqueado_hasta   = CASE WHEN intentos_fallidos + 1 >= $2 THEN now() + make_interval(mins => $3) ELSE bloqueado_hasta END
               WHERE id=$1""",
            id, maxIntentos, bloqueoMin,
        )
    }

    fun registrarAccesoExitoso(db: Db, id: String) {
        db.ejecutar("UPDATE usuario SET intentos_fallidos=0, bloqueado_hasta=NULL, ultimo_acceso_en=now() WHERE id=$1", id)
    }

    fun auditar(db: Db, usuarioId: String?, accion: String, ip: String?, datos: String? = null) {
        db.ejecutar(
            "INSERT INTO auditoria (usuario_id, entidad, entidad_id, accion, datos_despues, ip) VALUES ($1,'usuario',$1,$2,$3,$4::inet)",
            usuarioId, accion, datos?.let { Json(it) }, ip,
        )
    }

    suspend fun auditar(usuarioId: String?, accion: String, ip: String?) = bd.conexion { auditar(it, usuarioId, accion, ip) }

    fun crearSesion(db: Db, usuarioId: String, hash: String, dias: Int, dispositivo: String?, ip: String?): String = db.una(
        "INSERT INTO sesion (usuario_id, token_hash, expira_en, dispositivo, ip) VALUES ($1,$2, now() + make_interval(days => $3), $4, $5::inet) RETURNING id",
        usuarioId, hash, dias, dispositivo?.take(120), ip,
    )!!.texto("id")

    suspend fun sesionPorHash(hash: String): Sesion? = bd.una(
        """SELECT s.id, s.usuario_id, s.expira_en, s.revocada_en, s.motivo_revocacion, u.estado
             FROM sesion s JOIN usuario u ON u.id = s.usuario_id WHERE s.token_hash=$1""",
        hash,
    )?.let {
        Sesion(
            it.texto("id"), it.texto("usuario_id"), it.instante("expira_en"), it.instanteONulo("revocada_en"),
            it.textoONulo("motivo_revocacion"), it.texto("estado"),
        )
    }

    fun revocarSesion(db: Db, id: String, motivo: String) {
        db.ejecutar("UPDATE sesion SET revocada_en = now(), motivo_revocacion = $2 WHERE id=$1 AND revocada_en IS NULL", id, motivo)
    }

    suspend fun revocarSesionesDeUsuario(usuarioId: String) {
        bd.ejecutar(
            "UPDATE sesion SET revocada_en = now(), motivo_revocacion = 'ROTADA' WHERE usuario_id=$1 AND revocada_en IS NULL",
            usuarioId,
        )
    }

    suspend fun contexto(usuarioId: String): Contexto = bd.conexion { db ->
        val u = db.una(
            "SELECT u.id, u.correo, p.nombres, p.apellidos, p.telefono FROM usuario u JOIN perfil_usuario p ON p.usuario_id=u.id WHERE u.id=$1",
            usuarioId,
        )!!
        val espacios = db.consultar(
            """SELECT e.id, e.tipo, e.moneda_codigo AS moneda, f.id AS familia_id, f.nombre AS familia_nombre, m.rol_codigo AS rol,
                      CASE WHEN m.rol_codigo='ADMIN' THEN f.codigo_union END AS codigo_familia
                 FROM espacio_financiero e
                 LEFT JOIN familia f ON f.id = e.familia_id
                 LEFT JOIN miembro_familia m ON m.familia_id = f.id AND m.usuario_id = $1 AND m.estado='ACTIVO'
                WHERE (e.tipo='PERSONAL' AND e.usuario_id=$1) OR (e.tipo='FAMILIAR' AND m.id IS NOT NULL)
                ORDER BY e.tipo DESC""",
            usuarioId,
        ).map {
            EspacioContexto(
                it.texto("id"), it.texto("tipo"), it.texto("moneda"), it.textoONulo("familia_id"), it.textoONulo("familia_nombre"),
                it.textoONulo("rol"), it.textoONulo("codigo_familia"),
            )
        }
        Contexto(
            UsuarioContexto(u.texto("id"), u.texto("correo"), u.texto("nombres"), u.texto("apellidos"), u.textoONulo("telefono")),
            espacios,
        )
    }
}
