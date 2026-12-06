package mx.finanzasmart.app.presupuestos.entities

import kotlinx.serialization.Serializable

@Serializable
data class Presupuesto(
    val id: String,
    val categoriaId: String,
    val categoriaNombre: String,
    /** AAAA-MM */
    val periodo: String,
    val limite: Double,
    val umbralAlertaPct: Int,
    val gastado: Double,
    val porcentajeConsumo: Double,
    val activo: Boolean,
)

@Serializable
data class CrearPresupuestoPeticion(
    val espacioId: String,
    val categoriaId: String,
    val periodo: String,
    val limite: Double,
    val umbralAlertaPct: Int? = null,
)

@Serializable
data class ActualizarPresupuestoPeticion(val limite: Double? = null, val umbralAlertaPct: Int? = null, val activo: Boolean? = null)

/** Datos que captura el diálogo para crear o editar un presupuesto. */
data class FormularioPresupuesto(
    val editando: Presupuesto? = null,
    val categoria: mx.finanzasmart.app.movimientos.entities.Categoria? = null,
    val limite: String = "",
    val umbral: String = "80",
)
