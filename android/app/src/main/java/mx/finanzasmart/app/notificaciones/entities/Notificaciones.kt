package mx.finanzasmart.app.notificaciones.entities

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
