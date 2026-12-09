package mx.finanzasmart.familias.repositories

import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.basedatos.Fila
import mx.finanzasmart.familias.entities.AccesoFamilia
import mx.finanzasmart.familias.entities.CodigoFamilia
import mx.finanzasmart.familias.entities.Invitacion
import mx.finanzasmart.familias.entities.InvitacionPendiente
import mx.finanzasmart.familias.entities.Miembro
import mx.finanzasmart.familias.entities.PresupuestoFamiliar

class FamiliasRepository(private val bd: BaseDatos) {

    fun bloquearUsuario(db: Db, usuarioId: String) {
        db.consultar("SELECT id FROM usuario WHERE id = $1 FOR UPDATE", usuarioId)
    }

    fun yaEsAdminActivo(db: Db, usuarioId: String): Boolean = db.una(
        """SELECT 1 FROM miembro_familia m JOIN familia f ON f.id = m.familia_id
            WHERE m.usuario_id = $1 AND m.estado = 'ACTIVO' AND m.rol_codigo = 'ADMIN' AND f.eliminada_en IS NULL
            LIMIT 1""",
        usuarioId,
    ) != null

    fun buscarFamilia(db: Db, usuarioId: String, familiaId: String): AccesoFamilia? = db.una(
        """SELECT f.id, f.nombre, m.rol_codigo AS mi_rol,
                  EXISTS (SELECT 1 FROM rol_permiso rp WHERE rp.rol_codigo = m.rol_codigo AND rp.permiso_codigo = 'FAMILIA_INVITAR') AS puede_invitar
             FROM familia f
             JOIN miembro_familia m ON m.familia_id = f.id AND m.usuario_id = $1 AND m.estado = 'ACTIVO'
            WHERE f.id = $2 AND f.eliminada_en IS NULL""",
        usuarioId, familiaId,
    )?.let { AccesoFamilia(it.texto("id"), it.texto("nombre"), it.texto("mi_rol"), it.booleano("puede_invitar")) }

    suspend fun buscarFamilia(usuarioId: String, familiaId: String) = bd.conexion { buscarFamilia(it, usuarioId, familiaId) }

    private val consultaCodigo = """SELECT codigo_union,
                  to_char(codigo_union_expira_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS expira_en,
                  (codigo_union_expira_en > now() AND codigo_union_usos < codigo_union_max_usos) AS vigente,
                  GREATEST(codigo_union_max_usos - codigo_union_usos, 0)::int AS usos_restantes
             FROM familia"""

    private fun codigo(f: Fila): CodigoFamilia? = f.textoONulo("codigo_union")?.let {
        CodigoFamilia(it, f.textoONulo("expira_en") ?: "", f.booleano("vigente"), f.entero("usos_restantes"))
    }

    suspend fun codigo(familiaId: String): CodigoFamilia? =
        bd.una("$consultaCodigo WHERE id = $1", familiaId)?.let(::codigo)

    /** Reemplaza el código de la familia por uno nuevo, vigente [dias] días y con sus usos en cero. */
    fun regenerarCodigo(db: Db, familiaId: String, codigo: String, dias: Int): CodigoFamilia = db.una(
        """UPDATE familia
              SET codigo_union = $2, codigo_union_expira_en = now() + make_interval(days => $3), codigo_union_usos = 0
            WHERE id = $1
        RETURNING codigo_union,
                  to_char(codigo_union_expira_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS expira_en,
                  true AS vigente, codigo_union_max_usos::int AS usos_restantes""",
        familiaId, codigo, dias,
    )!!.let { codigo(it)!! }

    suspend fun miembros(familiaId: String): List<Miembro> = bd.consultar(
        """SELECT u.id AS usuario_id, p.nombres, p.apellidos, m.rol_codigo,
                  to_char(m.unido_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS unido_en
             FROM miembro_familia m
             JOIN usuario u ON u.id = m.usuario_id
             JOIN perfil_usuario p ON p.usuario_id = u.id
            WHERE m.familia_id = $1 AND m.estado = 'ACTIVO'
            ORDER BY m.unido_en, p.apellidos, p.nombres""",
        familiaId,
    ).map { Miembro(it.texto("usuario_id"), it.texto("nombres"), it.texto("apellidos"), it.texto("rol_codigo"), it.texto("unido_en")) }

    suspend fun invitacionesPendientes(familiaId: String): List<InvitacionPendiente> = bd.consultar(
        """SELECT id, correo_invitado, rol_codigo,
                  to_char(creada_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS creada_en,
                  to_char(expira_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS expira_en
             FROM invitacion_familia
            WHERE familia_id = $1 AND estado = 'PENDIENTE' AND expira_en > now()
            ORDER BY creada_en DESC""",
        familiaId,
    ).map { InvitacionPendiente(it.texto("id"), it.texto("correo_invitado"), it.texto("rol_codigo"), it.texto("creada_en"), it.texto("expira_en")) }

    fun correoEsMiembroActivo(db: Db, familiaId: String, correo: String): Boolean = db.una(
        """SELECT 1 FROM miembro_familia m JOIN usuario u ON u.id = m.usuario_id
            WHERE m.familia_id = $1 AND m.estado = 'ACTIVO' AND lower(u.correo) = lower($2) LIMIT 1""",
        familiaId, correo,
    ) != null

    fun expirarPendientePorCorreo(db: Db, familiaId: String, correo: String) {
        db.ejecutar(
            """UPDATE invitacion_familia SET estado = 'EXPIRADA', respondida_en = now()
                WHERE familia_id = $1 AND lower(correo_invitado) = lower($2)
                  AND estado = 'PENDIENTE' AND expira_en <= now()""",
            familiaId, correo,
        )
    }

    fun crearInvitacion(db: Db, familiaId: String, correo: String, rol: String, tokenHash: String, usuarioId: String, dias: Int) = db.una(
        """INSERT INTO invitacion_familia (familia_id, correo_invitado, rol_codigo, token_hash, invitada_por, expira_en)
           VALUES ($1, $2, $3, $4, $5, now() + make_interval(days => $6))
           RETURNING id, correo_invitado, rol_codigo, to_char(expira_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS expira_en""",
        familiaId, correo, rol, tokenHash, usuarioId, dias,
    )!!

    fun nombreInvitador(db: Db, usuarioId: String): String =
        db.una("SELECT nombres, apellidos FROM perfil_usuario WHERE usuario_id = $1", usuarioId)
            ?.let { "${it.texto("nombres")} ${it.texto("apellidos")}".trim() } ?: ""

    fun cancelarInvitacion(db: Db, familiaId: String, invitacionId: String): Boolean = db.una(
        """UPDATE invitacion_familia SET estado = 'CANCELADA', respondida_en = now()
            WHERE id = $1 AND familia_id = $2 AND estado = 'PENDIENTE'
            RETURNING id""",
        invitacionId, familiaId,
    ) != null

    fun invitacionPorHash(db: Db, tokenHash: String): Invitacion? = db.una(
        """SELECT i.id, i.familia_id, f.nombre AS familia, i.correo_invitado, i.rol_codigo, i.estado, i.expira_en
             FROM invitacion_familia i
             JOIN familia f ON f.id = i.familia_id
            WHERE i.token_hash = $1 AND f.eliminada_en IS NULL
            FOR UPDATE OF i""",
        tokenHash,
    )?.let {
        Invitacion(
            it.texto("id"), it.texto("familia_id"), it.texto("familia"), it.texto("correo_invitado"), it.texto("rol_codigo"),
            it.texto("estado"), it.instante("expira_en"),
        )
    }

    fun actualizarEstado(db: Db, id: String, estado: String) {
        db.ejecutar("UPDATE invitacion_familia SET estado = $2, respondida_en = now() WHERE id = $1", id, estado)
    }

    fun correoUsuario(db: Db, usuarioId: String): String? =
        db.una("SELECT correo FROM usuario WHERE id = $1 AND eliminado_en IS NULL", usuarioId)?.texto("correo")

    fun unirMiembro(db: Db, familiaId: String, usuarioId: String, rol: String) {
        db.ejecutar(
            """INSERT INTO miembro_familia (familia_id, usuario_id, rol_codigo)
               VALUES ($1, $2, $3)
               ON CONFLICT (familia_id, usuario_id) DO UPDATE
                 SET rol_codigo = EXCLUDED.rol_codigo, estado = 'ACTIVO', removido_en = NULL, unido_en = now()""",
            familiaId, usuarioId, rol,
        )
    }

    fun familiaDelMiembro(db: Db, usuarioId: String): String? = db.una(
        """SELECT m.familia_id FROM miembro_familia m
             JOIN familia f ON f.id = m.familia_id AND f.eliminada_en IS NULL
            WHERE m.usuario_id = $1 AND m.estado = 'ACTIVO' LIMIT 1""",
        usuarioId,
    )?.texto("familia_id")

    fun incrementarUsosCodigo(db: Db, familiaId: String) {
        db.ejecutar("UPDATE familia SET codigo_union_usos = codigo_union_usos + 1 WHERE id = $1", familiaId)
    }

    fun espacioFamiliar(db: Db, familiaId: String): String? =
        db.una("SELECT id FROM espacio_financiero WHERE familia_id = $1 AND tipo = 'FAMILIAR'", familiaId)?.texto("id")

    suspend fun espacioFamiliar(familiaId: String): Pair<String, String>? =
        bd.una("SELECT id, moneda_codigo FROM espacio_financiero WHERE familia_id = $1 AND tipo = 'FAMILIAR'", familiaId)
            ?.let { it.texto("id") to it.texto("moneda_codigo") }

    data class DatosResumen(val saldo: Double, val ingresos: Double, val gastos: Double, val aportes: Double, val presupuestos: List<PresupuestoFamiliar>)

    suspend fun resumen(espacioId: String, periodoInicio: String): DatosResumen = bd.conexion { db ->
        val saldo = db.una("SELECT COALESCE(SUM(saldo_actual), 0) AS saldo FROM v_saldo_cuenta WHERE espacio_id = $1", espacioId)!!.numero("saldo")
        val flujo = db.una(
            """SELECT COALESCE(SUM(CASE WHEN tipo = 'INGRESO' THEN monto ELSE 0 END), 0) AS ingresos,
                      COALESCE(SUM(CASE WHEN tipo = 'GASTO' THEN monto ELSE 0 END), 0) AS gastos
                 FROM movimiento
                WHERE espacio_id = $1 AND eliminado_en IS NULL AND tipo IN ('INGRESO', 'GASTO')
                  AND fecha_operacion >= $2::date AND fecha_operacion < ($2::date + INTERVAL '1 month')""",
            espacioId, periodoInicio,
        )!!
        val presupuestos = db.consultar(
            """SELECT v.presupuesto_id AS id, v.categoria_id, c.nombre AS categoria_nombre, v.limite, v.gastado, v.porcentaje_consumo
                 FROM v_consumo_presupuesto v
                 JOIN categoria c ON c.id = v.categoria_id
                WHERE v.espacio_id = $1 AND v.periodo_inicio = $2::date
                ORDER BY v.porcentaje_consumo DESC""",
            espacioId, periodoInicio,
        ).map {
            PresupuestoFamiliar(
                it.texto("id"), it.texto("categoria_id"), it.texto("categoria_nombre"), it.numero("limite"), it.numero("gastado"),
                it.numero("porcentaje_consumo"),
            )
        }
        val aportes = db.una(
            """SELECT COALESCE(SUM(a.monto), 0) AS aportes
                 FROM aporte_meta a JOIN meta_ahorro g ON g.id = a.meta_id
                WHERE g.espacio_id = $1 AND g.eliminada_en IS NULL AND a.anulado_en IS NULL
                  AND a.fecha_aporte >= $2::date AND a.fecha_aporte < ($2::date + INTERVAL '1 month')""",
            espacioId, periodoInicio,
        )!!.numero("aportes")
        DatosResumen(saldo, flujo.numero("ingresos"), flujo.numero("gastos"), aportes, presupuestos)
    }
}
