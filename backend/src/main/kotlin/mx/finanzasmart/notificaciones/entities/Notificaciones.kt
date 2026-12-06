package mx.finanzasmart.notificaciones.entities

import kotlinx.serialization.Serializable

@Serializable
data class Notificacion(
    val id: String,
    val tipo: String,
    val titulo: String,
    val mensaje: String,
    val entidadTipo: String? = null,
    val entidadId: String? = null,
    val creadaEn: String,
    val leida: Boolean,
)

@Serializable
data class Notificaciones(val items: List<Notificacion>, val noLeidas: Int)

@Serializable
data class NotificacionLeida(val id: String, val leida: Boolean)

data class PresupuestoAfectado(
    val presupuestoId: String,
    val categoriaNombre: String,
    val umbralAlertaPct: Int,
    val gastado: Double,
    val porcentajeConsumo: Double,
)
