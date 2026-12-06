package mx.finanzasmart.presupuestos.repositories

import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.basedatos.Fila
import mx.finanzasmart.presupuestos.entities.Presupuesto
import mx.finanzasmart.presupuestos.entities.PresupuestoGuardado

class PresupuestosRepository(private val bd: BaseDatos) {
    private val consulta = """SELECT p.id, p.espacio_id, p.categoria_id, c.nombre AS categoria_nombre,
              to_char(p.periodo_inicio, 'YYYY-MM') AS periodo,
              p.limite, p.umbral_alerta_pct,
              COALESCE(v.gastado, 0) AS gastado,
              COALESCE(v.porcentaje_consumo, 0) AS porcentaje_consumo,
              p.activo
         FROM presupuesto p
         JOIN categoria c ON c.id = p.categoria_id
         LEFT JOIN v_consumo_presupuesto v ON v.presupuesto_id = p.id"""

    private fun presupuesto(f: Fila) = PresupuestoGuardado(
        Presupuesto(
            f.texto("id"), f.texto("categoria_id"), f.texto("categoria_nombre"), f.texto("periodo"), f.numero("limite"),
            f.entero("umbral_alerta_pct"), f.numero("gastado"), f.numero("porcentaje_consumo"), f.booleano("activo"),
        ),
        f.texto("espacio_id"),
    )

    fun categoriaGastoExiste(db: Db, espacioId: String, categoriaId: String): Boolean =
        db.una("SELECT 1 FROM categoria WHERE id = $1 AND espacio_id = $2 AND tipo = 'GASTO'", categoriaId, espacioId) != null

    fun duplicadoActivo(db: Db, espacioId: String, categoriaId: String, periodoInicio: String, excluirId: String? = null): Boolean = db.una(
        """SELECT 1 FROM presupuesto
            WHERE espacio_id = $1 AND categoria_id = $2 AND periodo_inicio = $3::date
              AND activo AND ($4::uuid IS NULL OR id <> $4::uuid)
            LIMIT 1""",
        espacioId, categoriaId, periodoInicio, excluirId,
    ) != null

    fun crear(
        db: Db, espacioId: String, categoriaId: String, periodoInicio: String, limite: Double, umbral: Int, moneda: String, usuarioId: String,
    ): String = db.una(
        """INSERT INTO presupuesto (espacio_id, categoria_id, periodo_inicio, limite, umbral_alerta_pct, moneda_codigo, creado_por)
           VALUES ($1, $2, $3::date, $4, $5, $6, $7)
           RETURNING id""",
        espacioId, categoriaId, periodoInicio, limite, umbral, moneda, usuarioId,
    )!!.texto("id")

    fun actualizar(db: Db, id: String, limite: Double?, umbral: Int?, activo: Boolean?) {
        db.ejecutar(
            """UPDATE presupuesto
                  SET limite = COALESCE($2, limite),
                      umbral_alerta_pct = COALESCE($3, umbral_alerta_pct),
                      activo = COALESCE($4, activo),
                      actualizado_en = now()
                WHERE id = $1""",
            id, limite, umbral, activo,
        )
    }

    fun obtener(db: Db, id: String): PresupuestoGuardado? = db.una("$consulta WHERE p.id = $1", id)?.let(::presupuesto)

    suspend fun obtener(id: String) = bd.conexion { obtener(it, id) }

    suspend fun listar(espacioId: String, periodo: String?): List<Presupuesto> = bd.consultar(
        """$consulta
            WHERE p.espacio_id = $1
              AND p.periodo_inicio = COALESCE($2::date, date_trunc('month', CURRENT_DATE)::date)
            ORDER BY c.nombre, p.id""",
        espacioId, periodo?.let { "$it-01" },
    ).map { presupuesto(it).presupuesto }
}
