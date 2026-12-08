package mx.finanzasmart.app.compartido.red

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import mx.finanzasmart.app.compartido.sesion.AlmacenSesion

/** Error de negocio devuelto por el API: {"codigo": "...", "mensaje": "..."}. */
class ErrorApi(val estado: Int, val codigo: String, override val message: String) : Exception(message)

@Serializable
private data class CuerpoError(val codigo: String = "ERROR", val mensaje: String = "Ocurrió un error inesperado.")

@Serializable
data class TokensRespuesta(val accessToken: String, val refreshToken: String)

@Serializable
data class RefreshPeticion(val refreshToken: String)

val JsonApi = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    isLenient = true
    coerceInputValues = true
}

/**
 * Cliente HTTP compartido. Agrega el access token a cada petición y, cuando el API
 * responde 401, renueva la sesión con el refresh token guardado (rotación).
 */
fun crearClienteApi(baseUrl: String, almacen: AlmacenSesion, alExpirarSesion: suspend () -> Unit): HttpClient =
    HttpClient(OkHttp) {
        expectSuccess = false
        install(ContentNegotiation) { json(JsonApi) }
        install(WebSockets) // Canal de avisos en tiempo real (/api/tiempo-real).
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000 // Render puede tardar en despertar
            connectTimeoutMillis = 30_000
        }
        install(Auth) {
            bearer {
                loadTokens {
                    val refresh = almacen.refreshToken() ?: return@loadTokens null
                    BearerTokens(almacen.accessToken.orEmpty(), refresh)
                }
                refreshTokens {
                    val refresh = oldTokens?.refreshToken ?: almacen.refreshToken()
                    if (refresh == null) {
                        alExpirarSesion()
                        return@refreshTokens null
                    }
                    val respuesta = client.post("auth/refresh") {
                        markAsRefreshTokenRequest()
                        contentType(ContentType.Application.Json)
                        setBody(RefreshPeticion(refresh))
                    }
                    if (!respuesta.status.isSuccess()) {
                        alExpirarSesion()
                        return@refreshTokens null
                    }
                    val tokens = respuesta.body<TokensRespuesta>()
                    almacen.guardar(tokens.accessToken, tokens.refreshToken)
                    BearerTokens(tokens.accessToken, tokens.refreshToken)
                }
                sendWithoutRequest { true }
            }
        }
        defaultRequest {
            url(baseUrl)
            contentType(ContentType.Application.Json)
        }
    }

/** Convierte la respuesta en [T] o lanza [ErrorApi] con el mensaje del servidor. */
suspend inline fun <reified T> HttpResponse.leer(): T {
    if (!status.isSuccess()) lanzarError(this)
    return body()
}

/** Para respuestas sin cuerpo (204). */
suspend fun HttpResponse.exigirExito() {
    if (!status.isSuccess()) lanzarError(this)
}

suspend fun lanzarError(respuesta: HttpResponse): Nothing {
    val error = runCatching { respuesta.body<CuerpoError>() }.getOrNull()
    throw ErrorApi(
        estado = respuesta.status.value,
        codigo = error?.codigo ?: "HTTP_${respuesta.status.value}",
        message = error?.mensaje ?: "El servidor respondió ${respuesta.status.value}.",
    )
}

/** Mensaje legible para mostrar en pantalla. */
fun Throwable.mensajeUsuario(): String = when (this) {
    is ErrorApi -> message
    is java.net.UnknownHostException, is java.net.ConnectException -> "No hay conexión con el servidor."
    is io.ktor.client.plugins.HttpRequestTimeoutException -> "El servidor tardó demasiado en responder."
    else -> message ?: "Ocurrió un error inesperado."
}
