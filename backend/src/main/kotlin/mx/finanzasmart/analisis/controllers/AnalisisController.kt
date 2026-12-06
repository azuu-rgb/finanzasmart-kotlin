package mx.finanzasmart.analisis.controllers

import io.github.smiley4.ktoropenapi.get
import io.github.smiley4.ktoropenapi.patch
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import mx.finanzasmart.analisis.entities.Proyeccion
import mx.finanzasmart.analisis.entities.RecomendacionDescartada
import mx.finanzasmart.analisis.entities.Recomendaciones
import mx.finanzasmart.analisis.services.AnalisisService
import mx.finanzasmart.compartido.http.DATOS_INVALIDOS
import mx.finanzasmart.compartido.http.NO_AUTENTICADO
import mx.finanzasmart.compartido.http.NO_ENCONTRADO
import mx.finanzasmart.compartido.http.consulta
import mx.finanzasmart.compartido.http.errores
import mx.finanzasmart.compartido.http.espacioId
import mx.finanzasmart.compartido.http.idEnRuta
import mx.finanzasmart.compartido.http.parametro
import mx.finanzasmart.compartido.http.usuarioId

fun Route.analisisController(servicio: AnalisisService) {
    route("analisis") {
        get("proyeccion", {
            tags("Análisis")
            summary = "Proyección del gasto mensual"
            description = "Requiere al menos 30 días de historial de gastos; si no, responde disponible=false y los días faltantes."
            request {
                espacioId()
                queryParameter<Int>("meses") { description = "Meses a proyectar (1 a 12). Por defecto 3" }
            }
            response {
                code(HttpStatusCode.OK) { body<Proyeccion>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            call.respond(servicio.proyeccion(call.usuarioId(), call.consulta("espacioId"), call.consulta("meses")))
        }

        get("recomendaciones", {
            tags("Análisis")
            summary = "Recomendaciones de reducción de gasto por categoría"
            request { espacioId() }
            response {
                code(HttpStatusCode.OK) { body<Recomendaciones>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            call.respond(servicio.recomendaciones(call.usuarioId(), call.consulta("espacioId")))
        }

        patch("recomendaciones/{id}/descartar", {
            tags("Análisis")
            summary = "Descartar una recomendación"
            request { idEnRuta("Id de la recomendación") }
            response {
                code(HttpStatusCode.OK) { body<RecomendacionDescartada>() }
                errores(NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            call.respond(servicio.descartar(call.usuarioId(), call.parametro("id")))
        }
    }
}
