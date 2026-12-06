package mx.finanzasmart.movimientos.repositories

import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.basedatos.Fila
import mx.finanzasmart.movimientos.entities.EstadoMovimiento
import mx.finanzasmart.movimientos.entities.FiltrosMovimientos
import mx.finanzasmart.movimientos.entities.Movimiento

class MovimientosRepository(private val bd: BaseDatos) {

    private val columnas = """m.id, m.espacio_id, m.tipo, m.monto, m.moneda_codigo,
              to_char(m.fecha_operacion, 'YYYY-MM-DD') AS fecha_operacion,
              m.descripcion, m.notas, m.categoria_id, c.nombre AS categoria_nombre,
              m.cuenta_origen_id, m.cuenta_destino_id, cu.nombre AS cuenta_nombre,
              m.registrado_por, concat_ws(' ', p.nombres, p.apellidos) AS integrante,
              m.version,
              to_char(m.creado_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS creado_en,
              to_char(m.actualizado_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS actualizado_en"""

    private val uniones = """FROM movimiento m
             LEFT JOIN categoria c ON c.id = m.categoria_id
             LEFT JOIN cuenta_financiera cu ON cu.id = COALESCE(m.cuenta_origen_id, m.cuenta_destino_id)
             LEFT JOIN perfil_usuario p ON p.usuario_id = m.registrado_por"""

    private fun movimiento(f: Fila) = Movimiento(
        id = f.texto("id"), tipo = f.texto("tipo"), monto = f.numero("monto"), monedaCodigo = f.texto("moneda_codigo"),
        fechaOperacion = f.texto("fecha_operacion"), descripcion = f.textoONulo("descripcion"), notas = f.textoONulo("notas"),
        categoriaId = f.textoONulo("categoria_id"), categoriaNombre = f.textoONulo("categoria_nombre"),
        cuentaId = f.textoONulo("cuenta_origen_id") ?: f.textoONulo("cuenta_destino_id"), cuentaNombre = f.textoONulo("cuenta_nombre"),
        registradoPor = f.texto("registrado_por"), integrante = f.textoONulo("integrante"), version = f.entero("version"),
        creadoEn = f.texto("creado_en"), actualizadoEn = f.texto("actualizado_en"),
    )

    fun categoriaExiste(db: Db, espacioId: String, categoriaId: String, tipo: String): Boolean = db.una(
        "SELECT 1 FROM categoria WHERE id = $1 AND espacio_id = $2 AND tipo = $3 AND activa",
        categoriaId, espacioId, tipo,
    ) != null

    fun cuentaExiste(db: Db, espacioId: String, cuentaId: String, monedaCodigo: String): Boolean = db.una(
        """SELECT 1 FROM cuenta_financiera
            WHERE id = $1 AND espacio_id = $2 AND moneda_codigo = $3 AND activa AND archivada_en IS NULL""",
        cuentaId, espacioId, monedaCodigo,
    ) != null

    fun crear(
        db: Db, espacioId: String, tipo: String, monto: Double, monedaCodigo: String, fechaOperacion: String,
        descripcion: String?, notas: String?, categoriaId: String, cuentaId: String, usuarioId: String,
    ): String = db.una(
        """INSERT INTO movimiento
             (espacio_id, tipo, monto, moneda_codigo, fecha_operacion, descripcion, notas,
              categoria_id, cuenta_origen_id, cuenta_destino_id, registrado_por)
           VALUES ($1, $2, $3, $4, $5::date, $6, $7, $8, $9, $10, $11)
           RETURNING id""",
        espacioId, tipo, monto, monedaCodigo, fechaOperacion, descripcion, notas, categoriaId,
        if (tipo == "GASTO") cuentaId else null, if (tipo == "INGRESO") cuentaId else null, usuarioId,
    )!!.texto("id")

    suspend fun listar(espacioId: String, f: FiltrosMovimientos, soloPropios: Boolean, usuarioId: String): Pair<List<Movimiento>, Int> {
        val where = """WHERE m.espacio_id = $1
             AND m.eliminado_en IS NULL
             AND ($2::uuid IS NULL OR m.categoria_id = $2::uuid)
             AND ($3::text IS NULL OR m.tipo = $3::text)
             AND ($4::uuid IS NULL OR m.cuenta_origen_id = $4::uuid OR m.cuenta_destino_id = $4::uuid)
             AND ($5::date IS NULL OR m.fecha_operacion >= $5::date)
             AND ($6::date IS NULL OR m.fecha_operacion <= $6::date)
             AND (NOT $7::boolean OR m.registrado_por = $8::uuid)"""
        val params = arrayOf<Any?>(espacioId, f.categoria, f.tipo, f.cuenta, f.desde, f.hasta, soloPropios, usuarioId)
        return bd.conexion { db ->
            val total = db.una("SELECT count(*)::int AS total $uniones $where", *params)!!.entero("total")
            val items = db.consultar(
                "SELECT $columnas $uniones $where ORDER BY m.fecha_operacion DESC, m.id DESC LIMIT $9 OFFSET $10",
                *params, f.limite, (f.pagina - 1) * f.limite,
            ).map(::movimiento)
            items to total
        }
    }

    fun estado(db: Db, id: String): EstadoMovimiento? = db.una(
        "SELECT id, espacio_id, tipo, version, registrado_por, (eliminado_en IS NOT NULL) AS eliminado FROM movimiento WHERE id = $1",
        id,
    )?.let {
        EstadoMovimiento(it.texto("id"), it.texto("espacio_id"), it.texto("tipo"), it.entero("version"), it.texto("registrado_por"), it.booleano("eliminado"))
    }

    /** Aplica solo los campos enviados; devuelve false si la versión ya cambió. */
    fun actualizar(
        db: Db, id: String, version: Int, tipo: String, monto: Double?, categoriaId: String?, cuentaId: String?,
        fechaOperacion: String?, descripcion: String?, notas: String?,
    ): Boolean = db.ejecutar(
        """UPDATE movimiento
              SET monto = CASE WHEN $3::boolean THEN $4 ELSE monto END,
                  categoria_id = CASE WHEN $5::boolean THEN $6::uuid ELSE categoria_id END,
                  cuenta_origen_id = CASE WHEN $7::boolean THEN $8::uuid ELSE cuenta_origen_id END,
                  cuenta_destino_id = CASE WHEN $9::boolean THEN $10::uuid ELSE cuenta_destino_id END,
                  fecha_operacion = CASE WHEN $11::boolean THEN $12::date ELSE fecha_operacion END,
                  descripcion = CASE WHEN $13::boolean THEN $14 ELSE descripcion END,
                  notas = CASE WHEN $15::boolean THEN $16 ELSE notas END
            WHERE id = $1 AND version = $2 AND eliminado_en IS NULL""",
        id, version,
        monto != null, monto,
        categoriaId != null, categoriaId,
        tipo == "GASTO" && cuentaId != null, if (tipo == "GASTO") cuentaId else null,
        tipo == "INGRESO" && cuentaId != null, if (tipo == "INGRESO") cuentaId else null,
        fechaOperacion != null, fechaOperacion,
        descripcion != null, descripcion,
        notas != null, notas,
    ) == 1

    fun eliminar(db: Db, id: String, usuarioId: String): Boolean = db.ejecutar(
        "UPDATE movimiento SET eliminado_en = now(), eliminado_por = $2 WHERE id = $1 AND eliminado_en IS NULL",
        id, usuarioId,
    ) == 1

    fun obtener(db: Db, id: String): Movimiento? =
        db.una("SELECT $columnas $uniones WHERE m.id = $1 AND m.eliminado_en IS NULL", id)?.let(::movimiento)

    fun saldoCuenta(db: Db, cuentaId: String): Double =
        db.una("SELECT COALESCE(saldo_actual, 0) AS saldo FROM v_saldo_cuenta WHERE cuenta_id = $1", cuentaId)?.numero("saldo") ?: 0.0
}
