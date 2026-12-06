package mx.finanzasmart.presupuestos.entities

import kotlinx.serialization.Serializable

@Serializable
data class Presupuesto(
    val id: String,
    val categoriaId: String,
    val categoriaNombre: String,
    /** Mes del presupuesto (YYYY-MM). */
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
    /** Categoría de GASTO del espacio. */
    val categoriaId: String,
    /** Mes con formato YYYY-MM. */
    val periodo: String,
    val limite: Double,
    /** Porcentaje (1 a 100) a partir del cual se avisa. Por defecto 90. */
    val umbralAlertaPct: Int? = null,
)

@Serializable
data class ActualizarPresupuestoPeticion(
    val limite: Double? = null,
    val umbralAlertaPct: Int? = null,
    val activo: Boolean? = null,
)

data class PresupuestoGuardado(val presupuesto: Presupuesto, val espacioId: String)
