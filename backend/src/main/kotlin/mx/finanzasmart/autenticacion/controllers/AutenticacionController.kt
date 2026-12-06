package mx.finanzasmart.autenticacion.controllers

import io.github.smiley4.ktoropenapi.get
import io.github.smiley4.ktoropenapi.post
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import mx.finanzasmart.autenticacion.entities.Contexto
import mx.finanzasmart.autenticacion.entities.CorreoPeticion
import mx.finanzasmart.autenticacion.entities.LoginPeticion
import mx.finanzasmart.autenticacion.entities.RefreshPeticion
import mx.finanzasmart.autenticacion.entities.RegistroPeticion
import mx.finanzasmart.autenticacion.entities.RegistroRespuesta
import mx.finanzasmart.autenticacion.entities.SesionRespuesta
import mx.finanzasmart.autenticacion.entities.VerificarPeticion
import mx.finanzasmart.autenticacion.services.AutenticacionService
import mx.finanzasmart.compartido.http.AUTH_JWT
import mx.finanzasmart.compartido.http.DATOS_INVALIDOS
import mx.finanzasmart.compartido.http.Mensaje
import mx.finanzasmart.compartido.http.NO_AUTENTICADO
import mx.finanzasmart.compartido.http.cuerpo
import mx.finanzasmart.compartido.http.errores
import mx.finanzasmart.compartido.http.meta
import mx.finanzasmart.compartido.http.usuarioId

val LIMITE_ESTRICTO = RateLimitName("estricto")

fun Route.autenticacionController(servicio: AutenticacionService) {
    route("auth") {
        rateLimit(LIMITE_ESTRICTO) {
            post("registro", {
                tags("Autenticación")
                summary = "Crear cuenta"
                description = "Crea la cuenta en estado PENDIENTE y envía un código de 8 caracteres al correo (vigencia 10 min). " +
                    "Con plan FAMILIAR se puede crear una familia nueva (nombreFamilia) o unirse a una existente (codigoFamilia)."
                securitySchemeNames = emptyList()
                request { body<RegistroPeticion> { required = true } }
                response {
                    code(HttpStatusCode.Created) { description = "Código enviado"; body<RegistroRespuesta>() }
                    errores(DATOS_INVALIDOS, HttpStatusCode.Conflict to "Ya existe una cuenta activa con ese correo (CORREO_REGISTRADO)")
                }
            }) {
                call.respond(HttpStatusCode.Created, servicio.registrar(call.cuerpo()))
            }

            post("verificar", {
                tags("Autenticación")
                summary = "Verificar correo con el código"
                description = "Activa la cuenta, crea el espacio personal (y la familia si aplica) e inicia sesión."
                securitySchemeNames = emptyList()
                request { body<VerificarPeticion> { required = true } }
                response {
                    code(HttpStatusCode.OK) { description = "Sesión iniciada"; body<SesionRespuesta>() }
                    errores(
                        HttpStatusCode.BadRequest to "Código incorrecto o vencido (CODIGO_INVALIDO, CODIGO_EXPIRADO)",
                        HttpStatusCode.TooManyRequests to "Demasiados intentos (CODIGO_BLOQUEADO)",
                    )
                }
            }) {
                call.respond(servicio.verificar(call.cuerpo(), call.meta()))
            }

            post("reenviar-codigo", {
                tags("Autenticación")
                summary = "Reenviar código de verificación"
                description = "Siempre responde lo mismo para no revelar si el correo existe. Espera mínima de 60 s entre envíos."
                securitySchemeNames = emptyList()
                request { body<CorreoPeticion> { required = true } }
                response { code(HttpStatusCode.Accepted) { body<Mensaje>() } }
            }) {
                val p = call.cuerpo<CorreoPeticion>()
                call.respond(HttpStatusCode.Accepted, servicio.reenviarCodigo(p.correo))
            }

            post("login", {
                tags("Autenticación")
                summary = "Iniciar sesión"
                description = "Devuelve accessToken (JWT, 15 min) y refreshToken (30 días). Tras 5 intentos fallidos la cuenta se bloquea 15 min."
                securitySchemeNames = emptyList()
                request { body<LoginPeticion> { required = true } }
                response {
                    code(HttpStatusCode.OK) { body<SesionRespuesta>() }
                    errores(
                        HttpStatusCode.Unauthorized to "Correo o contraseña incorrectos (CREDENCIALES_INVALIDAS)",
                        HttpStatusCode.Forbidden to "Correo sin verificar o cuenta inactiva",
                        HttpStatusCode.Locked to "Cuenta bloqueada temporalmente (CUENTA_BLOQUEADA)",
                    )
                }
            }) {
                call.respond(servicio.login(call.cuerpo(), call.meta()))
            }
        }

        post("refresh", {
            tags("Autenticación")
            summary = "Renovar la sesión"
            description = "Rota el refreshToken: el anterior deja de servir. Reutilizar uno ya rotado cierra todas las sesiones."
            securitySchemeNames = emptyList()
            request { body<RefreshPeticion> { required = true } }
            response {
                code(HttpStatusCode.OK) { body<SesionRespuesta>() }
                errores(HttpStatusCode.Unauthorized to "Sesión inválida o vencida (SESION_INVALIDA)")
            }
        }) {
            val p = call.cuerpo<RefreshPeticion>()
            call.respond(servicio.refrescar(p.refreshToken, call.meta()))
        }

        post("logout", {
            tags("Autenticación")
            summary = "Cerrar sesión"
            securitySchemeNames = emptyList()
            request { body<RefreshPeticion> { required = true } }
            response { code(HttpStatusCode.NoContent) { description = "Sesión cerrada" } }
        }) {
            val p = call.cuerpo<RefreshPeticion>()
            servicio.cerrarSesion(p.refreshToken, call.meta())
            call.respond(HttpStatusCode.NoContent)
        }

        authenticate(AUTH_JWT) {
            get("yo", {
                tags("Autenticación")
                summary = "Contexto de la persona"
                description = "Datos de la persona y espacios a los que tiene acceso (personal y familiar, con su rol)."
                response {
                    code(HttpStatusCode.OK) { body<Contexto>() }
                    errores(NO_AUTENTICADO)
                }
            }) {
                call.respond(servicio.yo(call.usuarioId()))
            }
        }
    }
}
