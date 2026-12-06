package mx.finanzasmart.actividad.controllers

import io.github.smiley4.ktoropenapi.get
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.server.application.ApplicationPlugin
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.hooks.ResponseSent
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import mx.finanzasmart.actividad.entities.ActividadRespuesta
import mx.finanzasmart.actividad.services.ActividadService
import mx.finanzasmart.compartido.http.NO_AUTENTICADO
import mx.finanzasmart.compartido.http.consulta
import mx.finanzasmart.compartido.http.errores
import mx.finanzasmart.compartido.http.usuarioId

class ConfiguracionRegistroActividad {
    lateinit var servicio: ActividadService
}

private val MUTACIONES = setOf(HttpMethod.Post, HttpMethod.Patch, HttpMethod.Put, HttpMethod.Delete)

/**
 * Al terminar cada petición exitosa que modifica datos (POST, PATCH, DELETE) de un usuario autenticado,
 * publica un evento de actividad en la cola. No cambia la respuesta ni el tiempo de respuesta de la petición.
 */
val RegistroActividad: ApplicationPlugin<ConfiguracionRegistroActividad> =
    createApplicationPlugin("RegistroActividad", ::ConfiguracionRegistroActividad) {
        val servicio = pluginConfig.servicio
        on(ResponseSent) { call ->
            val estado = call.response.status() ?: return@on
            if (!estado.isSuccess() || call.request.httpMethod !in MUTACIONES) return@on
            val usuarioId = call.principal<JWTPrincipal>()?.subject ?: return@on
            servicio.registrar(usuarioId, call.request.httpMethod.value, call.request.path(), estado.value)
        }
    }

fun Route.actividadController(servicio: ActividadService) {
    get("actividad", {
        tags("Actividad")
        summary = "Mi bitácora de actividad (eventos procesados por RabbitMQ y guardados en MongoDB)"
        description = "Cada acción que modifica datos se publica como evento en una cola de RabbitMQ; un consumidor " +
            "lo guarda en MongoDB. Indica qué cola y qué almacén están activos en el servidor."
        request {
            queryParameter<Int>("limite") {
                description = "Máximo de eventos (1 a 100, por defecto 50)"
                required = false
            }
        }
        response {
            code(HttpStatusCode.OK) { body<ActividadRespuesta>() }
            errores(NO_AUTENTICADO)
        }
    }) {
        val limite = call.consulta("limite")?.toIntOrNull() ?: 50
        call.respond(servicio.listar(call.usuarioId(), limite))
    }
}
