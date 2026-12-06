package mx.finanzasmart.presupuestos.controllers

import io.github.smiley4.ktoropenapi.get
import io.github.smiley4.ktoropenapi.patch
import io.github.smiley4.ktoropenapi.post
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import mx.finanzasmart.compartido.http.CONFLICTO
import mx.finanzasmart.compartido.http.DATOS_INVALIDOS
import mx.finanzasmart.compartido.http.NO_AUTENTICADO
import mx.finanzasmart.compartido.http.NO_ENCONTRADO
import mx.finanzasmart.compartido.http.SIN_PERMISO
import mx.finanzasmart.compartido.http.consulta
import mx.finanzasmart.compartido.http.cuerpo
import mx.finanzasmart.compartido.http.errores
import mx.finanzasmart.compartido.http.espacioId
import mx.finanzasmart.compartido.http.idEnRuta
import mx.finanzasmart.compartido.http.parametro
import mx.finanzasmart.compartido.http.usuarioId
import mx.finanzasmart.presupuestos.entities.ActualizarPresupuestoPeticion
import mx.finanzasmart.presupuestos.entities.CrearPresupuestoPeticion
import mx.finanzasmart.presupuestos.entities.Presupuesto
import mx.finanzasmart.presupuestos.services.PresupuestosService

fun Route.presupuestosController(servicio: PresupuestosService) {
    route("presupuestos") {
        get({
            tags("Presupuestos")
            summary = "Presupuestos del mes con su consumo"
            request {
                espacioId()
                queryParameter<String>("periodo") { description = "Mes YYYY-MM. Por defecto, el mes actual" }
            }
            response {
                code(HttpStatusCode.OK) { body<List<Presupuesto>>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            call.respond(servicio.listar(call.usuarioId(), call.consulta("espacioId"), call.consulta("periodo")))
        }

        post({
            tags("Presupuestos")
            summary = "Crear un presupuesto mensual por categoría"
            request { body<CrearPresupuestoPeticion> { required = true } }
            response {
                code(HttpStatusCode.Created) { body<Presupuesto>() }
                errores(
                    DATOS_INVALIDOS, NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO,
                    HttpStatusCode.Conflict to "Ya existe un presupuesto activo para esa categoría y mes",
                    HttpStatusCode.UnprocessableEntity to "La categoría no es de gasto o no pertenece al espacio",
                )
            }
        }) {
            call.respond(HttpStatusCode.Created, servicio.crear(call.usuarioId(), call.cuerpo()))
        }

        patch("{id}", {
            tags("Presupuestos")
            summary = "Cambiar límite, umbral o activar/desactivar un presupuesto"
            request {
                idEnRuta("Id del presupuesto")
                body<ActualizarPresupuestoPeticion> { required = true }
            }
            response {
                code(HttpStatusCode.OK) { body<Presupuesto>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO, CONFLICTO)
            }
        }) {
            call.respond(servicio.actualizar(call.usuarioId(), call.parametro("id"), call.cuerpo()))
        }
    }
}
