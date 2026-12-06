package mx.finanzasmart.compartido.http

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.request.userAgent
import io.ktor.server.routing.RoutingCall
import kotlinx.serialization.Serializable
import mx.finanzasmart.compartido.errores.ErrorNegocio

/** Nombre del esquema de autenticación JWT (Bearer). */
const val AUTH_JWT = "jwt"

fun RoutingCall.usuarioId(): String = principal<JWTPrincipal>()?.subject
    ?: throw ErrorNegocio(HttpStatusCode.Unauthorized, "NO_AUTENTICADO", "Inicia sesión para continuar")

fun RoutingCall.sesionId(): String? = principal<JWTPrincipal>()?.payload?.getClaim("sid")?.asString()

/** Datos del cliente que se guardan con la sesión y en la bitácora. */
data class MetaPeticion(val ip: String?, val dispositivo: String?)

fun RoutingCall.meta() = MetaPeticion(request.origin.remoteAddress, request.userAgent())

fun RoutingCall.parametro(nombre: String): String = parameters[nombre]
    ?: throw ErrorNegocio(HttpStatusCode.BadRequest, "DATOS_INVALIDOS", "Falta el parámetro $nombre")

fun RoutingCall.consulta(nombre: String): String? = request.queryParameters[nombre]?.takeIf { it.isNotBlank() }

/** Lee el cuerpo JSON; si no tiene la forma esperada responde 400 DATOS_INVALIDOS. */
suspend inline fun <reified T : Any> RoutingCall.cuerpo(): T = try {
    receive<T>()
} catch (e: ErrorNegocio) {
    throw e
} catch (e: Exception) {
    throw ErrorNegocio(HttpStatusCode.BadRequest, "DATOS_INVALIDOS", "El cuerpo de la petición no es válido")
}

@Serializable
data class Mensaje(val mensaje: String)
