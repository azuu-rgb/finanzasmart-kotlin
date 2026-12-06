package mx.finanzasmart.actividad.services

import com.rabbitmq.client.CancelCallback
import com.rabbitmq.client.Channel
import com.rabbitmq.client.Connection
import com.rabbitmq.client.ConnectionFactory
import com.rabbitmq.client.DeliverCallback
import com.rabbitmq.client.MessageProperties
import java.net.URI
import javax.net.ssl.SSLContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel as CanalCorrutinas
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import mx.finanzasmart.actividad.entities.EventoActividad
import org.slf4j.LoggerFactory

/** Puerto de la cola de mensajes: el API publica eventos y un consumidor los procesa aparte. */
interface ColaEventos {
    val nombre: String
    fun publicar(evento: EventoActividad)
    fun consumir(manejador: suspend (EventoActividad) -> Unit)
    fun cerrar()
}

private val json = Json { ignoreUnknownKeys = true }

/**
 * RabbitMQ (por ejemplo CloudAMQP, plan gratuito). Cola durable "finanzasmart.actividad":
 * los mensajes son persistentes y se confirman (ack) solo cuando el consumidor los guardó.
 */
class ColaRabbitMq(url: String, private val cola: String = COLA_ACTIVIDAD) : ColaEventos {
    override val nombre = "rabbitmq"
    private val log = LoggerFactory.getLogger(ColaRabbitMq::class.java)

    private val conexion: Connection = ConnectionFactory().apply {
        if (url.startsWith("amqps://")) {
            // setUri("amqps://...") confiaría en cualquier certificado. Se configura el TLS a mano:
            // certificados del sistema y verificación del nombre del servidor.
            setUri("amqp://" + url.removePrefix("amqps://"))
            if (URI(url).port == -1) port = ConnectionFactory.DEFAULT_AMQP_OVER_SSL_PORT
            useSslProtocol(SSLContext.getDefault())
            enableHostnameVerification()
        } else {
            setUri(url)
        }
        isAutomaticRecoveryEnabled = true
        connectionTimeout = 10_000
    }.newConnection("finanzasmart-api")

    private val canalPublicacion: Channel = conexion.createChannel().also { declarar(it) }

    private fun declarar(canal: Channel) {
        canal.queueDeclare(cola, true, false, false, null)
    }

    override fun publicar(evento: EventoActividad) {
        val cuerpo = json.encodeToString(EventoActividad.serializer(), evento).toByteArray()
        synchronized(canalPublicacion) {
            canalPublicacion.basicPublish("", cola, MessageProperties.PERSISTENT_TEXT_PLAIN, cuerpo)
        }
    }

    override fun consumir(manejador: suspend (EventoActividad) -> Unit) {
        val canal = conexion.createChannel().also { declarar(it) }
        canal.basicQos(20)
        val alRecibir = DeliverCallback { _, mensaje ->
            val etiqueta = mensaje.envelope.deliveryTag
            try {
                val evento = json.decodeFromString(EventoActividad.serializer(), String(mensaje.body))
                runBlocking { manejador(evento) }
                canal.basicAck(etiqueta, false)
            } catch (e: Exception) {
                log.error("No se pudo procesar un evento de actividad; se descarta", e)
                canal.basicNack(etiqueta, false, false)
            }
        }
        canal.basicConsume(cola, false, alRecibir, CancelCallback { })
        log.info("Consumidor de RabbitMQ escuchando la cola {}", cola)
    }

    override fun cerrar() {
        try {
            conexion.close()
        } catch (e: Exception) {
            log.debug("La conexión con RabbitMQ ya estaba cerrada", e)
        }
    }

    companion object {
        const val COLA_ACTIVIDAD = "finanzasmart.actividad"
    }
}

/** Sin AMQP_URL: cola en memoria dentro del mismo proceso (mismo flujo, sin broker externo). */
class ColaEnMemoria(capacidad: Int = 1_000) : ColaEventos {
    override val nombre = "memoria"
    private val log = LoggerFactory.getLogger(ColaEnMemoria::class.java)
    private val canal = CanalCorrutinas<EventoActividad>(capacidad)
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun publicar(evento: EventoActividad) {
        if (canal.trySend(evento).isFailure) log.warn("Cola en memoria llena; se descarta un evento de actividad")
    }

    override fun consumir(manejador: suspend (EventoActividad) -> Unit) {
        alcance.launch {
            for (evento in canal) {
                runCatching { manejador(evento) }.onFailure { log.error("No se pudo procesar un evento de actividad", it) }
            }
        }
    }

    override fun cerrar() {
        canal.close()
        alcance.cancel()
    }
}
