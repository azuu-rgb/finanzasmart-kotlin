package mx.finanzasmart.consejos.controllers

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
import mx.finanzasmart.consejos.entities.RespuestaConsejos
import mx.finanzasmart.consejos.services.ConsejosService

fun Route.consejosController(servicio: ConsejosService) {
    get("consejos", {
        tags("Consejos con IA")
        summary = "Consejos de ahorro generados con Google Gemini"
        description = "Envía al modelo solo totales (sin nombres ni correos) de los últimos 3 meses. La respuesta se guarda por día. " +
            "Si no hay clave de Gemini o el modelo falla, responde consejos calculados por reglas (origen=REGLAS)."
        request { espacioId() }
        response {
            code(HttpStatusCode.OK) { body<RespuestaConsejos>() }
            errores(DATOS_INVALIDOS, NO_AUTENTICADO, NO_ENCONTRADO)
        }
    }) {
        call.respond(servicio.consejos(call.usuarioId(), call.consulta("espacioId")))
    }
}
