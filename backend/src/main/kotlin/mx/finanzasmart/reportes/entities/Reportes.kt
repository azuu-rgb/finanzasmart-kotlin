package mx.finanzasmart.reportes.entities

import kotlinx.serialization.Serializable

@Serializable
data class TotalCategoria(val categoriaId: String? = null, val categoriaNombre: String, val total: Double, val porcentaje: Double)

@Serializable
data class ReporteCategorias(
    val desde: String? = null,
    val hasta: String? = null,
    /** GASTO o INGRESO. */
    val tipo: String,
    val total: Double,
    val categorias: List<TotalCategoria>,
)

@Serializable
data class ExportarPeticion(
    val espacioId: String,
    val desde: String? = null,
    val hasta: String? = null,
    val tipo: String? = null,
)

@Serializable
data class ArchivoCsv(val nombreArchivo: String, val contenido: String)
