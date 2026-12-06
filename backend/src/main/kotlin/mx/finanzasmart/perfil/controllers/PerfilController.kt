package mx.finanzasmart.perfil.controllers

import io.github.smiley4.ktoropenapi.get
import io.github.smiley4.ktoropenapi.patch
import io.github.smiley4.ktoropenapi.post
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import mx.finanzasmart.compartido.http.DATOS_INVALIDOS
import mx.finanzasmart.compartido.http.NO_AUTENTICADO
import mx.finanzasmart.compartido.http.cuerpo
import mx.finanzasmart.compartido.http.errores
import mx.finanzasmart.compartido.http.meta
import mx.finanzasmart.compartido.http.sesionId
import mx.finanzasmart.compartido.http.usuarioId
import mx.finanzasmart.perfil.entities.ActualizarPerfilPeticion
import mx.finanzasmart.perfil.entities.CambiarContrasenaPeticion
import mx.finanzasmart.perfil.entities.Perfil
import mx.finanzasmart.perfil.services.PerfilService

fun Route.perfilController(servicio: PerfilService) {
    route("perfil") {
        get({
            tags("Perfil")
            summary = "Ver mi perfil"
            response {
                code(HttpStatusCode.OK) { body<Perfil>() }
                errores(NO_AUTENTICADO)
            }
        }) {
            call.respond(servicio.obtener(call.usuarioId()))
        }

        patch({
            tags("Perfil")
            summary = "Actualizar mi perfil"
            description = "Solo se cambian los campos enviados. El teléfono se guarda en formato E.164."
            request { body<ActualizarPerfilPeticion> { required = true } }
            response {
                code(HttpStatusCode.OK) { body<Perfil>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, HttpStatusCode.UnprocessableEntity to "Teléfono o moneda inválidos")
            }
        }) {
            call.respond(servicio.actualizar(call.usuarioId(), call.cuerpo(), call.meta().ip))
        }

        post("contrasena", {
            tags("Perfil")
            summary = "Cambiar mi contraseña"
            description = "Cierra todas las demás sesiones abiertas."
            request { body<CambiarContrasenaPeticion> { required = true } }
            response {
                code(HttpStatusCode.NoContent) { description = "Contraseña cambiada" }
                errores(
                    DATOS_INVALIDOS,
                    HttpStatusCode.Unauthorized to "Contraseña actual incorrecta",
                    HttpStatusCode.UnprocessableEntity to "La nueva contraseña es igual a la actual",
                )
            }
        }) {
            servicio.cambiarContrasena(call.usuarioId(), call.sesionId(), call.cuerpo(), call.meta().ip)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
