package mx.finanzasmart.analisis.repositories

import kotlinx.serialization.json.Json as JsonSerializador
import mx.finanzasmart.analisis.entities.Recomendacion
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Json

class AnalisisRepository(private val bd: BaseDatos) {
    private val filtroPropios = "AND (NOT $3::boolean OR registrado_por = $4::uuid)"

    suspend fun primeraFechaGasto(espacioId: String, soloPropios: Boolean, usuarioId: String): String? = bd.una(
        """SELECT to_char(MIN(fecha_operacion), 'YYYY-MM-DD') AS primera
             FROM movimiento
            WHERE espacio_id = $1 AND tipo = 'GASTO' AND eliminado_en IS NULL
              AND (NOT $2::boolean OR registrado_por = $3::uuid)""",
        espacioId, soloPropios, usuarioId,
    )?.textoONulo("primera")

    suspend fun gastoPorMes(espacioId: String, desde: String, hasta: String, soloPropios: Boolean, usuarioId: String) = bd.consultar(
        """SELECT to_char(date_trunc('month', fecha_operacion), 'YYYY-MM') AS mes, SUM(monto) AS total
             FROM movimiento
            WHERE espacio_id = $1 AND tipo = 'GASTO' AND eliminado_en IS NULL
              AND fecha_operacion >= $5::date AND fecha_operacion <= $2::date
              $filtroPropios
            GROUP BY 1 ORDER BY 1""",
        espacioId, hasta, soloPropios, usuarioId, desde,
    ).map { it.texto("mes") to it.numero("total") }

    suspend fun gastoPorCategoria(espacioId: String, desde: String, hasta: String, soloPropios: Boolean, usuarioId: String) = bd.consultar(
        """SELECT m.categoria_id, c.nombre AS categoria_nombre, SUM(m.monto) AS total
             FROM movimiento m LEFT JOIN categoria c ON c.id = m.categoria_id
            WHERE m.espacio_id = $1 AND m.tipo = 'GASTO' AND m.eliminado_en IS NULL
              AND m.fecha_operacion >= $5::date AND m.fecha_operacion <= $2::date
              AND (NOT $3::boolean OR m.registrado_por = $4::uuid)
            GROUP BY m.categoria_id, c.nombre""",
        espacioId, hasta, soloPropios, usuarioId, desde,
    ).map { Triple(it.textoONulo("categoria_id"), it.textoONulo("categoria_nombre"), it.numero("total")) }

    suspend fun existeRecomendacionCategoria(espacioId: String, categoriaId: String): Boolean = bd.una(
        """SELECT 1 FROM recomendacion
            WHERE espacio_id = $1 AND tipo = 'REDUCCION_GASTO' AND evidencia->>'categoriaId' = $2
              AND generada_en >= now() - INTERVAL '30 days'
            LIMIT 1""",
        espacioId, categoriaId,
    ) != null

    suspend fun crearRecomendacion(espacioId: String, severidad: String, titulo: String, mensaje: String, evidencia: String) {
        bd.ejecutar(
            """INSERT INTO recomendacion (espacio_id, tipo, severidad, titulo, mensaje, evidencia, modelo_version)
               VALUES ($1, 'REDUCCION_GASTO', $2, $3, $4, $5, 'reglas-v1')""",
            espacioId, severidad, titulo, mensaje, Json(evidencia),
        )
    }

    suspend fun listarRecomendaciones(espacioId: String): List<Recomendacion> = bd.consultar(
        """SELECT id, tipo, severidad, titulo, mensaje, evidencia,
                  to_char(generada_en AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS generada_en
             FROM recomendacion
            WHERE espacio_id = $1 AND descartada_en IS NULL
            ORDER BY generada_en DESC""",
        espacioId,
    ).map {
        Recomendacion(
            it.texto("id"), it.texto("tipo"), it.texto("severidad"), it.texto("titulo"), it.texto("mensaje"),
            (it["evidencia"] as Json?)?.let { e -> JsonSerializador.parseToJsonElement(e.texto) }, it.texto("generada_en"),
        )
    }

    suspend fun marcarVistas(espacioId: String) {
        bd.ejecutar(
            "UPDATE recomendacion SET vista_en = now() WHERE espacio_id = $1 AND descartada_en IS NULL AND vista_en IS NULL",
            espacioId,
        )
    }

    /** Devuelve el espacio de la recomendación si la persona tiene acceso a él. */
    suspend fun espacioDeRecomendacion(id: String): String? =
        bd.una("SELECT espacio_id FROM recomendacion WHERE id = $1", id)?.texto("espacio_id")

    suspend fun descartar(id: String) {
        bd.ejecutar("UPDATE recomendacion SET descartada_en = now() WHERE id = $1", id)
    }
}
