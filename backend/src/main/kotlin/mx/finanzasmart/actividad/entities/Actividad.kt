package mx.finanzasmart.actividad.entities

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Evento de actividad del usuario. Se publica en la cola de mensajes (RabbitMQ) al terminar una
 * acción y un consumidor lo guarda en MongoDB, que funciona como bitácora de actividad.
 */
@Serializable
data class EventoActividad(
    @SerialName("_id") val id: String,
    val usuarioId: String,
    val accion: String,
    val descripcion: String,
    val metodo: String,
    val ruta: String,
    val estado: Int,
    /** Milisegundos desde 1970; se usa para ordenar. */
    val marcaTiempo: Long,
    /** Misma fecha en ISO-8601 (UTC) para leerla fácilmente. */
    val fecha: String,
)

@Serializable
data class ActividadRespuesta(
    /** "rabbitmq" o "memoria" (cuando no hay AMQP_URL configurado). */
    val cola: String,
    /** "mongodb" o "deshabilitado" (cuando no hay MONGODB_URI configurado). */
    val almacen: String,
    val eventos: List<EventoActividad>,
)
