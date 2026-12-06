package mx.finanzasmart.reportes.repositories

import mx.finanzasmart.compartido.basedatos.BaseDatos

class ReportesRepository(private val bd: BaseDatos) {

    /** Total por categoría en el periodo; en familia, sin permiso de ver todo, solo los movimientos propios. */
    suspend fun porCategoria(
        espacioId: String, tipo: String, desde: String?, hasta: String?, soloPropios: Boolean, usuarioId: String,
    ): List<Triple<String?, String?, Double>> = bd.consultar(
        """SELECT m.categoria_id, c.nombre AS categoria_nombre, SUM(m.monto) AS total
             FROM movimiento m
             LEFT JOIN categoria c ON c.id = m.categoria_id
            WHERE m.espacio_id = $1 AND m.eliminado_en IS NULL AND m.tipo = $2
              AND ($3::date IS NULL OR m.fecha_operacion >= $3::date)
              AND ($4::date IS NULL OR m.fecha_operacion <= $4::date)
              AND (NOT $5::boolean OR m.registrado_por = $6::uuid)
            GROUP BY m.categoria_id, c.nombre
            ORDER BY total DESC, c.nombre""",
        espacioId, tipo, desde, hasta, soloPropios, usuarioId,
    ).map { Triple(it.textoONulo("categoria_id"), it.textoONulo("categoria_nombre"), it.numero("total")) }
}
