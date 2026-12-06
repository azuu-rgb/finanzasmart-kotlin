package mx.finanzasmart.app.analisis.entities

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class GastoMes(val mes: String, val gasto: Double)

@Serializable
data class MesProyectado(val mes: String, val gastoProyectado: Double)

@Serializable
data class Proyeccion(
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
    /** INFO, AVISO o CRITICA */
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
data class TotalCategoria(val categoriaId: String? = null, val categoriaNombre: String, val total: Double, val porcentaje: Double)

@Serializable
data class ReporteCategorias(
    val desde: String? = null,
    val hasta: String? = null,
    val tipo: String,
    val total: Double,
    val categorias: List<TotalCategoria>,
)

@Serializable
data class ExportarPeticion(val espacioId: String, val desde: String? = null, val hasta: String? = null, val tipo: String? = null)

@Serializable
data class ArchivoCsv(val nombreArchivo: String, val contenido: String)

/** Lo que muestra la pantalla de análisis del mes. */
data class PanelAnalisis(
    val categorias: ReporteCategorias,
    val proyeccion: Proyeccion,
    val recomendaciones: List<Recomendacion>,
    val mensajeRecomendaciones: String?,
)
