package mx.finanzasmart.app.metas.entities

import kotlinx.serialization.Serializable

@Serializable
data class Meta(
    val id: String,
    val nombre: String,
    val descripcion: String? = null,
    val montoObjetivo: Double,
    val monedaCodigo: String,
    val fechaLimite: String? = null,
    /** ACTIVA, PAUSADA, LOGRADA o CANCELADA */
    val estado: String,
    val aportado: Double,
    val porcentaje: Double,
    val restante: Double,
)

@Serializable
data class Aporte(val id: String, val monto: Double, val fechaAporte: String, val nota: String? = null)

@Serializable
data class MetaDetalle(val meta: Meta, val aportes: List<Aporte>)

@Serializable
data class CrearMetaPeticion(
    val espacioId: String,
    val nombre: String,
    val descripcion: String? = null,
    val montoObjetivo: Double,
    val fechaLimite: String,
)

@Serializable
data class AportePeticion(val monto: Double, val fechaAporte: String? = null, val nota: String? = null)

@Serializable
data class AporteRegistrado(val aporte: Aporte, val meta: Meta, val lograda: Boolean)
