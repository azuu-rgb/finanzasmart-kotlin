package mx.finanzasmart.app.compartido.red

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.parameter
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.serialization.Serializable
import mx.finanzasmart.app.compartido.sesion.CambiosDatos

/** Aviso del servidor: alguien cambió datos de un espacio. */
@Serializable
data class AvisoCambio(val espacioId: String, val tipo: String, val usuarioId: String)

/**
 * Conexión WebSocket con /api/tiempo-real. Cuando otro integrante registra un movimiento, un presupuesto
 * o un aporte, el servidor avisa al instante y las pantallas de ese espacio se recargan solas.
 * Si la conexión se cae, se reintenta con espera creciente (la recarga cada 20 s queda como respaldo).
 */
class CanalTiempoReal(
    private val api: HttpClient,
    baseUrl: String,
    private val cambios: CambiosDatos,
) {
    private val url = urlTiempoReal(baseUrl)

    /** Escucha mientras la corrutina siga activa (la app en primer plano). */
    suspend fun escuchar(espacios: List<String>, usuarioId: String) {
        if (espacios.isEmpty()) return
        var espera = ESPERA_INICIAL
        var reconexion = false
        while (currentCoroutineContext().isActive) {
            try {
                api.webSocket(url, {
                    espacios.forEach { parameter("espacioId", it) }
                    timeout { requestTimeoutMillis = Long.MAX_VALUE }
                }) {
                    espera = ESPERA_INICIAL
                    // Al reconectar pudo haber cambios mientras no había conexión: recargamos una vez.
                    if (reconexion) espacios.forEach { cambios.notificar(it, this@CanalTiempoReal) }
                    reconexion = true
                    for (frame in incoming) {
                        if (frame !is Frame.Text) continue
                        val aviso = runCatching { JsonApi.decodeFromString(AvisoCambio.serializer(), frame.readText()) }.getOrNull()
                        // Los cambios propios ya recargaron las pantallas de este teléfono.
                        if (aviso != null && aviso.usuarioId != usuarioId) cambios.notificar(aviso.espacioId, this@CanalTiempoReal)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Sin conexión o servidor despertando: se reintenta más tarde.
            }
            delay(espera)
            espera = (espera * 2).coerceAtMost(ESPERA_MAXIMA)
        }
    }

    companion object {
        private const val ESPERA_INICIAL = 1_000L
        private const val ESPERA_MAXIMA = 30_000L

        /** https://host/api/ -> wss://host/api/tiempo-real */
        fun urlTiempoReal(baseUrl: String): String {
            val base = baseUrl.trimEnd('/') + "/tiempo-real"
            return when {
                base.startsWith("https://") -> "wss://" + base.removePrefix("https://")
                base.startsWith("http://") -> "ws://" + base.removePrefix("http://")
                else -> base
            }
        }
    }
}
