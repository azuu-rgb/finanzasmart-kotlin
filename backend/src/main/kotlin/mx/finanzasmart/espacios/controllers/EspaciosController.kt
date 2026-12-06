package mx.finanzasmart.espacios.controllers

import io.github.smiley4.ktoropenapi.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import mx.finanzasmart.compartido.http.DATOS_INVALIDOS
import mx.finanzasmart.compartido.http.NO_AUTENTICADO
import mx.finanzasmart.compartido.http.NO_ENCONTRADO
import mx.finanzasmart.compartido.http.consulta
import mx.finanzasmart.compartido.http.errores
import mx.finanzasmart.compartido.http.espacioId
import mx.finanzasmart.compartido.http.usuarioId
import mx.finanzasmart.espacios.entities.Categoria
import mx.finanzasmart.espacios.entities.Cuenta
import mx.finanzasmart.espacios.services.EspaciosService

fun Route.espaciosController(servicio: EspaciosService) {
    get("cuentas", {
        tags("Cuentas y categorías")
        summary = "Cuentas del espacio con su saldo actual"
        request { espacioId() }
        response {
            code(HttpStatusCode.OK) { body<List<Cuenta>>() }
            errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
        }
    }) {
        call.respond(servicio.cuentas(call.usuarioId(), call.consulta("espacioId")))
    }

    get("categorias", {
        tags("Cuentas y categorías")
        summary = "Categorías activas del espacio"
        request {
            espacioId()
            queryParameter<String>("tipo") { description = "GASTO o INGRESO"; required = true }
        }
        response {
            code(HttpStatusCode.OK) { body<List<Categoria>>() }
            errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
        }
    }) {
        call.respond(servicio.categorias(call.usuarioId(), call.consulta("espacioId"), call.consulta("tipo")))
    }
}
