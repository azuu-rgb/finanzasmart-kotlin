package mx.finanzasmart.movimientos.controllers

import io.github.smiley4.ktoropenapi.delete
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
import mx.finanzasmart.movimientos.entities.ActualizarMovimientoPeticion
import mx.finanzasmart.movimientos.entities.CrearMovimientoPeticion
import mx.finanzasmart.movimientos.entities.Movimiento
import mx.finanzasmart.movimientos.entities.MovimientoEliminado
import mx.finanzasmart.movimientos.entities.PaginaMovimientos
import mx.finanzasmart.movimientos.services.MovimientosService

fun Route.movimientosController(servicio: MovimientosService) {
    route("movimientos") {
        get({
            tags("Movimientos")
            summary = "Historial de movimientos con filtros y paginación"
            description = "En un espacio familiar, quien no tiene el permiso MOVIMIENTO_VER_TODOS solo ve sus propios movimientos."
            request {
                espacioId()
                queryParameter<String>("tipo") { description = "GASTO o INGRESO" }
                queryParameter<String>("categoria") { description = "Id de la categoría" }
                queryParameter<String>("cuenta") { description = "Id de la cuenta" }
                queryParameter<String>("desde") { description = "Fecha inicial YYYY-MM-DD" }
                queryParameter<String>("hasta") { description = "Fecha final YYYY-MM-DD" }
                queryParameter<Int>("pagina") { description = "Página (desde 1). Por defecto 1" }
                queryParameter<Int>("limite") { description = "Elementos por página (1 a 100). Por defecto 20" }
            }
            response {
                code(HttpStatusCode.OK) { body<PaginaMovimientos>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            val c = call
            call.respond(
                servicio.listar(
                    c.usuarioId(), c.consulta("espacioId"), c.consulta("categoria"), c.consulta("tipo"), c.consulta("cuenta"),
                    c.consulta("desde"), c.consulta("hasta"), c.consulta("pagina"), c.consulta("limite"),
                ),
            )
        }

        post({
            tags("Movimientos")
            summary = "Registrar un ingreso o gasto"
            description = "Si es un gasto, evalúa los presupuestos del mes y genera alertas al llegar al umbral o al excederse."
            request { body<CrearMovimientoPeticion> { required = true } }
            response {
                code(HttpStatusCode.Created) { body<Movimiento>() }
                errores(
                    DATOS_INVALIDOS, NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO,
                    HttpStatusCode.UnprocessableEntity to "Categoría o cuenta no válidas para el espacio",
                )
            }
        }) {
            call.respond(HttpStatusCode.Created, servicio.crear(call.usuarioId(), call.cuerpo()))
        }

        patch("{id}", {
            tags("Movimientos")
            summary = "Editar un movimiento"
            description = "Usa control de concurrencia optimista: envía la version leída."
            request {
                idEnRuta("Id del movimiento")
                body<ActualizarMovimientoPeticion> { required = true }
            }
            response {
                code(HttpStatusCode.OK) { body<Movimiento>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO, CONFLICTO)
            }
        }) {
            call.respond(servicio.actualizar(call.usuarioId(), call.parametro("id"), call.cuerpo()))
        }

        delete("{id}", {
            tags("Movimientos")
            summary = "Eliminar un movimiento (baja lógica)"
            request { idEnRuta("Id del movimiento") }
            response {
                code(HttpStatusCode.OK) { body<MovimientoEliminado>() }
                errores(NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO, CONFLICTO)
            }
        }) {
            call.respond(servicio.eliminar(call.usuarioId(), call.parametro("id")))
        }
    }
}
