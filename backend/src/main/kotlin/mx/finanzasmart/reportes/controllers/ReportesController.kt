package mx.finanzasmart.reportes.controllers

import io.github.smiley4.ktoropenapi.get
import io.github.smiley4.ktoropenapi.post
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import mx.finanzasmart.compartido.http.DATOS_INVALIDOS
import mx.finanzasmart.compartido.http.NO_AUTENTICADO
import mx.finanzasmart.compartido.http.NO_ENCONTRADO
import mx.finanzasmart.compartido.http.consulta
import mx.finanzasmart.compartido.http.cuerpo
import mx.finanzasmart.compartido.http.errores
import mx.finanzasmart.compartido.http.espacioId
import mx.finanzasmart.compartido.http.usuarioId
import mx.finanzasmart.reportes.entities.ArchivoCsv
import mx.finanzasmart.reportes.entities.ExportarPeticion
import mx.finanzasmart.reportes.entities.ReporteCategorias
import mx.finanzasmart.reportes.services.ReportesService

fun Route.reportesController(servicio: ReportesService) {
    route("reportes") {
        get("categorias", {
            tags("Reportes")
            summary = "Total y porcentaje por categoría en un periodo"
            request {
                espacioId()
                queryParameter<String>("tipo") { description = "GASTO (por defecto) o INGRESO" }
                queryParameter<String>("desde") { description = "Fecha inicial YYYY-MM-DD" }
                queryParameter<String>("hasta") { description = "Fecha final YYYY-MM-DD" }
            }
            response {
                code(HttpStatusCode.OK) { body<ReporteCategorias>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            val c = call
            c.respond(servicio.categorias(c.usuarioId(), c.consulta("espacioId"), c.consulta("desde"), c.consulta("hasta"), c.consulta("tipo")))
        }

        post("exportar", {
            tags("Reportes")
            summary = "Exportar el reporte por categoría a CSV"
            request { body<ExportarPeticion> { required = true } }
            response {
                code(HttpStatusCode.OK) { body<ArchivoCsv>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            val p = call.cuerpo<ExportarPeticion>()
            call.respond(servicio.exportar(call.usuarioId(), p.espacioId, p.desde, p.hasta, p.tipo))
        }
    }
}
