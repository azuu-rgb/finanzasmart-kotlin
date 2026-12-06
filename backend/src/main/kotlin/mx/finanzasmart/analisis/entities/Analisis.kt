package mx.finanzasmart.analisis.entities

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class GastoMes(val mes: String, val gasto: Double)

@Serializable
data class MesProyectado(val mes: String, val gastoProyectado: Double)

@Serializable
data class Proyeccion(
    /** false si aún no hay 30 días de historial. */
    val disponible: Boolean,
    val diasFaltantes: Int? = null,
    val mensaje: String? = null,
    val promedioMensual: Double? = null,
    val historico: List<GastoMes> = emptyList(),
    val proyeccion: List<MesProyectado> = emptyList(),
    val resumen: String? = null,
)

@Serializable
data class Recomendacion(
    val id: String,
    val tipo: String,
    /** INFO, AVISO o CRITICA. */
    val severidad: String,
    val titulo: String,
    val mensaje: String,
    val evidencia: JsonElement? = null,
    val generadaEn: String,
)

@Serializable
data class Recomendaciones(
    val disponible: Boolean,
    val diasFaltantes: Int? = null,
    val mensaje: String? = null,
    val recomendaciones: List<Recomendacion> = emptyList(),
)

@Serializable
data class RecomendacionDescartada(val id: String, val descartada: Boolean)
