package mx.finanzasmart.compartido.http

import io.github.smiley4.ktoropenapi.config.RequestConfig
import io.github.smiley4.ktoropenapi.config.ResponsesConfig
import io.ktor.http.HttpStatusCode
import mx.finanzasmart.compartido.errores.RespuestaError

/** Respuestas de error documentadas en Swagger, todas con la misma forma { codigo, mensaje, detalles? }. */
fun ResponsesConfig.errores(vararg casos: Pair<HttpStatusCode, String>) {
    for ((estado, descripcion) in casos) {
        code(estado) {
            this.description = descripcion
            body<RespuestaError>()
        }
    }
}

val DATOS_INVALIDOS = HttpStatusCode.BadRequest to "Datos inválidos (DATOS_INVALIDOS) u otra regla de negocio incumplida"
val NO_AUTENTICADO = HttpStatusCode.Unauthorized to "Falta el token de acceso o venció (NO_AUTENTICADO)"
val SIN_PERMISO = HttpStatusCode.Forbidden to "El rol en la familia no permite la acción (SIN_PERMISO)"
val NO_ENCONTRADO = HttpStatusCode.NotFound to "El recurso no existe o no pertenece a tus espacios"
val CONFLICTO = HttpStatusCode.Conflict to "Conflicto con el estado actual (duplicado, versión, etc.)"

fun RequestConfig.espacioId() = queryParameter<String>("espacioId") {
    description = "Id (UUID) del espacio financiero, personal o familiar. Se obtiene de GET /auth/yo"
    required = true
}

fun RequestConfig.idEnRuta(descripcion: String = "Id (UUID) del recurso") = pathParameter<String>("id") {
    description = descripcion
    required = true
}
