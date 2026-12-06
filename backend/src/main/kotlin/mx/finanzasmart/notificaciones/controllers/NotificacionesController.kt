package mx.finanzasmart.notificaciones.controllers

import io.github.smiley4.ktoropenapi.get
import io.github.smiley4.ktoropenapi.patch
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import mx.finanzasmart.compartido.http.NO_AUTENTICADO
import mx.finanzasmart.compartido.http.NO_ENCONTRADO
import mx.finanzasmart.compartido.http.errores
import mx.finanzasmart.compartido.http.idEnRuta
import mx.finanzasmart.compartido.http.parametro
import mx.finanzasmart.compartido.http.usuarioId
import mx.finanzasmart.notificaciones.entities.NotificacionLeida
import mx.finanzasmart.notificaciones.entities.Notificaciones
import mx.finanzasmart.notificaciones.services.NotificacionesService

fun Route.notificacionesController(servicio: NotificacionesService) {
    route("notificaciones") {
        get({
            tags("Notificaciones")
            summary = "Mis notificaciones (últimas 50) y cuántas no he leído"
            response {
                code(HttpStatusCode.OK) { body<Notificaciones>() }
                errores(NO_AUTENTICADO)
            }
        }) {
            call.respond(servicio.listar(call.usuarioId()))
        }

        patch("{id}/leida", {
            tags("Notificaciones")
            summary = "Marcar una notificación como leída"
            request { idEnRuta("Id de la notificación") }
            response {
                code(HttpStatusCode.OK) { body<NotificacionLeida>() }
                errores(NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            call.respond(servicio.marcarLeida(call.usuarioId(), call.parametro("id")))
        }
    }
}
