package mx.finanzasmart.familias.controllers

import io.github.smiley4.ktoropenapi.get
import io.github.smiley4.ktoropenapi.post
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import io.ktor.server.routing.get as getSinDocumentar
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.http.AUTH_JWT
import mx.finanzasmart.compartido.http.CONFLICTO
import mx.finanzasmart.compartido.http.DATOS_INVALIDOS
import mx.finanzasmart.compartido.http.NO_AUTENTICADO
import mx.finanzasmart.compartido.http.NO_ENCONTRADO
import mx.finanzasmart.compartido.http.SIN_PERMISO
import mx.finanzasmart.compartido.http.cuerpo
import mx.finanzasmart.compartido.http.errores
import mx.finanzasmart.compartido.http.idEnRuta
import mx.finanzasmart.compartido.http.parametro
import mx.finanzasmart.compartido.http.usuarioId
import mx.finanzasmart.familias.entities.ConsultaInvitacion
import mx.finanzasmart.familias.entities.CrearFamiliaPeticion
import mx.finanzasmart.familias.entities.CrearInvitacionPeticion
import mx.finanzasmart.familias.entities.CodigoFamilia
import mx.finanzasmart.familias.entities.Familia
import mx.finanzasmart.familias.entities.FamiliaCreada
import mx.finanzasmart.familias.entities.InvitacionCreada
import mx.finanzasmart.familias.entities.ResumenFamiliar
import mx.finanzasmart.familias.entities.UnionFamilia
import mx.finanzasmart.familias.entities.UnirseFamiliaPeticion
import mx.finanzasmart.familias.services.FamiliasService

/** Rutas de familia que requieren sesión. */
fun Route.familiasController(servicio: FamiliasService) {
    route("familias") {
        post({
            tags("Familia")
            summary = "Crear una familia (quien la crea queda como ADMIN)"
            request { body<CrearFamiliaPeticion> { required = true } }
            response {
                code(HttpStatusCode.OK) { body<FamiliaCreada>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, HttpStatusCode.Conflict to "Ya eres administrador de una familia (YA_TIENE_FAMILIA)")
            }
        }) {
            call.respond(servicio.crear(call.usuarioId(), call.cuerpo()))
        }

        post("unirse", {
            tags("Familia")
            summary = "Unirse a una familia con el código FAM-XXXX-XXXX"
            request { body<UnirseFamiliaPeticion> { required = true } }
            response {
                code(HttpStatusCode.OK) { body<UnionFamilia>() }
                errores(
                    HttpStatusCode.BadRequest to "Código inválido o vencido (CODIGO_FAMILIA_INVALIDO)", NO_AUTENTICADO,
                    HttpStatusCode.Conflict to "Ya perteneces a otra familia",
                )
            }
        }) {
            call.respond(servicio.unirse(call.usuarioId(), call.cuerpo<UnirseFamiliaPeticion>().codigo))
        }

        get("{id}", {
            tags("Familia")
            summary = "Integrantes de la familia e invitaciones pendientes"
            request { idEnRuta("Id de la familia") }
            response {
                code(HttpStatusCode.OK) { body<Familia>() }
                errores(NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            call.respond(servicio.obtener(call.usuarioId(), call.parametro("id")))
        }

        get("{id}/resumen", {
            tags("Familia")
            summary = "Resumen financiero del mes de la familia"
            request { idEnRuta("Id de la familia") }
            response {
                code(HttpStatusCode.OK) { body<ResumenFamiliar>() }
                errores(NO_AUTENTICADO, NO_ENCONTRADO)
            }
        }) {
            call.respond(servicio.resumen(call.usuarioId(), call.parametro("id")))
        }

        post("{id}/codigo", {
            tags("Familia")
            summary = "Generar un código nuevo para unirse a la familia"
            description = "Solo ADMIN. El código anterior deja de servir; el nuevo vence en 7 días y admite 10 usos."
            request { idEnRuta("Id de la familia") }
            response {
                code(HttpStatusCode.OK) { body<CodigoFamilia>() }
                errores(NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO, CONFLICTO)
            }
        }) {
            call.respond(servicio.regenerarCodigo(call.usuarioId(), call.parametro("id")))
        }

        post("{id}/invitaciones", {
            tags("Familia")
            summary = "Invitar por correo a un integrante (EDITOR o LECTOR)"
            description = "Envía un correo con un enlace de invitación válido por 7 días."
            request {
                idEnRuta("Id de la familia")
                body<CrearInvitacionPeticion> { required = true }
            }
            response {
                code(HttpStatusCode.OK) { body<InvitacionCreada>() }
                errores(DATOS_INVALIDOS, NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO, CONFLICTO)
            }
        }) {
            call.respond(servicio.invitar(call.usuarioId(), call.parametro("id"), call.cuerpo()))
        }

        post("{id}/invitaciones/{invitacionId}/cancelar", {
            tags("Familia")
            summary = "Cancelar una invitación pendiente"
            request {
                idEnRuta("Id de la familia")
                pathParameter<String>("invitacionId") { description = "Id de la invitación"; required = true }
            }
            response {
                code(HttpStatusCode.NoContent) { description = "Invitación cancelada" }
                errores(NO_AUTENTICADO, SIN_PERMISO, NO_ENCONTRADO, CONFLICTO)
            }
        }) {
            servicio.cancelar(call.usuarioId(), call.parametro("id"), call.parametro("invitacionId"))
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

/** Consultar una invitación es público; aceptarla requiere sesión. */
fun Route.invitacionesController(servicio: FamiliasService) {
    route("invitaciones") {
        get("{token}", {
            tags("Familia")
            summary = "Consultar una invitación por su token"
            securitySchemeNames = emptyList()
            request { pathParameter<String>("token") { description = "Token del enlace de invitación"; required = true } }
            response {
                code(HttpStatusCode.OK) { body<ConsultaInvitacion>() }
                errores(NO_ENCONTRADO)
            }
        }) {
            call.respond(servicio.consultarInvitacion(call.parametro("token")))
        }

        authenticate(AUTH_JWT) {
            post("{token}/aceptar", {
                tags("Familia")
                summary = "Aceptar una invitación (el correo de la sesión debe coincidir)"
                request { pathParameter<String>("token") { description = "Token del enlace de invitación"; required = true } }
                response {
                    code(HttpStatusCode.OK) { body<UnionFamilia>() }
                    errores(
                        NO_AUTENTICADO, NO_ENCONTRADO, HttpStatusCode.Forbidden to "La invitación es para otro correo",
                        HttpStatusCode.Conflict to "La invitación ya no está vigente", HttpStatusCode.Gone to "La invitación expiró",
                    )
                }
            }) {
                call.respond(servicio.aceptar(call.usuarioId(), call.parametro("token")))
            }
        }
    }
}

/** Página que abre el enlace del correo: muestra la invitación y un botón para abrirla en la app. */
fun Route.paginaInvitacion(servicio: FamiliasService) {
    getSinDocumentar("invitaciones/{token}") {
        val token = call.parametro("token").filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        val texto = try {
            val i = servicio.consultarInvitacion(token)
            "Te invitaron a la familia <b>${escapar(i.familia)}</b> con el rol <b>${i.rol}</b> (estado: ${i.estado})."
        } catch (e: ErrorNegocio) {
            escapar(e.mensaje)
        }
        call.respondText(
            """<!DOCTYPE html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
               <title>Invitación · FinanzasSmart</title>
               <style>body{font-family:system-ui,sans-serif;max-width:480px;margin:48px auto;padding:0 16px;color:#1b1b1f}
               a.boton{display:inline-block;background:#1E6B52;color:#fff;padding:14px 20px;border-radius:12px;text-decoration:none}</style></head>
               <body><h1>FinanzasSmart</h1><p>$texto</p>
               <p><a class="boton" href="finanzasmart://invitaciones/$token">Abrir en la app</a></p>
               <p>Si no tienes la app, instálala e inicia sesión con el correo al que llegó la invitación.</p></body></html>""",
            ContentType.Text.Html,
        )
    }
}

private fun escapar(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
