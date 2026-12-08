package mx.finanzasmart.tiemporeal.controllers

import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.routing.Route
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import kotlinx.coroutines.launch
import mx.finanzasmart.JSON
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.espacios.repositories.EspaciosRepository
import mx.finanzasmart.tiemporeal.entities.CambioEspacio
import mx.finanzasmart.tiemporeal.services.TiempoRealService

/**
 * WebSocket wss://.../api/tiempo-real?espacioId=A&espacioId=B (con el mismo JWT del API).
 * Envía un JSON {"espacioId","tipo"} cada vez que alguien cambia datos de esos espacios,
 * para que la app recargue al instante sin esperar.
 */
fun Route.tiempoRealController(servicio: TiempoRealService, espacios: EspaciosRepository) {
    webSocket("tiempo-real") {
        val usuarioId = call.principal<JWTPrincipal>()?.subject
        val pedidos = call.request.queryParameters.getAll("espacioId").orEmpty().filter { Reglas.esUuid(it) }.take(10)
        val permitidos = if (usuarioId == null) emptySet() else pedidos.filter { espacios.acceso(usuarioId, it) != null }.toSet()
        if (permitidos.isEmpty()) {
            close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Sin espacios autorizados"))
            return@webSocket
        }
        val envio = launch {
            servicio.de(permitidos).collect { send(Frame.Text(JSON.encodeToString(CambioEspacio.serializer(), it))) }
        }
        try {
            for (frame in incoming) Unit // La app no envía nada; solo mantenemos la conexión abierta.
        } finally {
            envio.cancel()
        }
    }
}
