package mx.finanzasmart.metas.controllers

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
import mx.finanzasmart.metas.entities.ActualizarMetaPeticion
import mx.finanzasmart.metas.entities.AportePeticion
import mx.finanzasmart.metas.entities.AporteRegistrado
import mx.finanzasmart.metas.entities.CrearMetaPeticion
import mx.finanzasmart.metas.entities.Meta
import mx.finanzasmart.metas.entities.MetaDetalle
import mx.finanzasmart.metas.entities.ReporteMeta
import mx.finanzasmart.metas.services.MetasService

fun Route.metasController(servicio: MetasService) {
    route("metas") {
        get({
            tags("Metas de ahorro")
            summary = "Metas del espacio con su progreso"
            request { espacioId() }
            response {
                code(HttpStatusCode.OK) { body<List<Meta>>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            call.respond(servicio.listar(call.usuarioId(), call.consulta("espacioId")))
        }

        get("reportes", {
            tags("Metas de ahorro")
            summary = "Reporte de metas: resumen, eventos y serie de aportes acumulados"
            request {
                espacioId()
                queryParameter<String>("metaId") { description = "Limitar a una meta" }
                queryParameter<String>("desde") { description = "Fecha inicial YYYY-MM-DD" }
                queryParameter<String>("hasta") { description = "Fecha final YYYY-MM-DD" }
                queryParameter<String>("estado") { description = "ACTIVAS, LOGRADAS o TODAS (por defecto)" }
                queryParameter<Int>("limite") { description = "Eventos por meta (1 a 200). Por defecto 20" }
            }
            response {
                code(HttpStatusCode.OK) { body<List<ReporteMeta>>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            val c = call
            c.respond(
                servicio.reportes(
                    c.usuarioId(), c.consulta("espacioId"), c.consulta("metaId"), c.consulta("desde"), c.consulta("hasta"),
                    c.consulta("estado"), c.consulta("limite"),
                ),
            )
        }

        get("{id}", {
            tags("Metas de ahorro")
            summary = "Detalle de una meta con sus aportes"
            request { idEnRuta("Id de la meta") }
            response {
                code(HttpStatusCode.OK) { body<MetaDetalle>() }
                errores(NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            call.respond(servicio.detalle(call.usuarioId(), call.parametro("id")))
        }

        post({
            tags("Metas de ahorro")
            summary = "Crear una meta de ahorro"
            request { body<CrearMetaPeticion> { required = true } }
            response {
                code(HttpStatusCode.Created) { body<Meta>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO, CONFLICTO)
            }
        }) {
            call.respond(HttpStatusCode.Created, servicio.crear(call.usuarioId(), call.cuerpo()))
        }

        patch("{id}", {
            tags("Metas de ahorro")
            summary = "Editar, pausar o cancelar una meta"
            request {
                idEnRuta("Id de la meta")
                body<ActualizarMetaPeticion> { required = true }
            }
            response {
                code(HttpStatusCode.OK) { body<Meta>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO, CONFLICTO)
            }
        }) {
            call.respond(servicio.actualizar(call.usuarioId(), call.parametro("id"), call.cuerpo()))
        }

        post("{id}/aportes", {
            tags("Metas de ahorro")
            summary = "Registrar un aporte a una meta"
            description = "Si el total aportado alcanza el objetivo, la meta pasa a LOGRADA."
            request {
                idEnRuta("Id de la meta")
                body<AportePeticion> { required = true }
            }
            response {
                code(HttpStatusCode.Created) { body<AporteRegistrado>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO, HttpStatusCode.Conflict to "La meta no está activa")
            }
        }) {
            call.respond(HttpStatusCode.Created, servicio.registrarAporte(call.usuarioId(), call.parametro("id"), call.cuerpo()))
        }
    }
}
