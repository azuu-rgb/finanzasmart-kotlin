package mx.finanzasmart.metas.entities

import kotlinx.serialization.Serializable

@Serializable
data class Meta(
    val id: String,
    val nombre: String,
    val descripcion: String? = null,
    val montoObjetivo: Double,
    val monedaCodigo: String,
    val fechaLimite: String? = null,
    /** ACTIVA, PAUSADA, LOGRADA o CANCELADA. */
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
    /** YYYY-MM-DD, debe ser futura. */
    val fechaLimite: String,
)

@Serializable
data class ActualizarMetaPeticion(
    val nombre: String? = null,
    val descripcion: String? = null,
    val montoObjetivo: Double? = null,
    val fechaLimite: String? = null,
    /** ACTIVA, PAUSADA o CANCELADA. */
    val estado: String? = null,
)

@Serializable
data class AportePeticion(
    val monto: Double,
    /** YYYY-MM-DD; por defecto hoy. No puede ser futura. */
    val fechaAporte: String? = null,
    val nota: String? = null,
)

@Serializable
data class AporteRegistrado(val aporte: Aporte, val meta: Meta, val lograda: Boolean)

@Serializable
data class PuntoSerie(val fecha: String, val acumulado: Double)

@Serializable
data class EventoMeta(
    val id: String,
    /** APORTE, CREADA, ACTUALIZADA o LOGRADA. */
    val tipo: String,
    val fecha: String,
    val monto: Double? = null,
    val integrante: String? = null,
    val acumuladoDespues: Double? = null,
    val cambios: List<String> = emptyList(),
)

@Serializable
data class ResumenMeta(
    val totalAportado: Double,
    val aportesRealizados: Int,
    val promedioPorAporte: Double? = null,
    val ultimoAporte: String? = null,
)

@Serializable
data class ReporteMeta(
    val meta: Meta,
    val creadaEn: String,
    val resumen: ResumenMeta,
    val eventos: List<EventoMeta>,
    val eventosTotal: Int,
    val serieAportes: List<PuntoSerie>,
)

data class MetaGuardada(val meta: Meta, val espacioId: String)
