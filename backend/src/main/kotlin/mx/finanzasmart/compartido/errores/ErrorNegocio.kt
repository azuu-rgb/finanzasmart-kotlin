package mx.finanzasmart.compartido.errores

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Error de negocio con un código estable para que la app reaccione sin interpretar texto. */
class ErrorNegocio(
    val estado: HttpStatusCode,
    val codigo: String,
    val mensaje: String,
    val extra: Map<String, JsonElement> = emptyMap(),
) : RuntimeException(mensaje)

/** Forma de todas las respuestas de error de la API. */
@Serializable
data class RespuestaError(
    val codigo: String,
    val mensaje: String,
    val detalles: List<String>? = null,
)

fun ErrorNegocio.comoJson(): JsonObject = JsonObject(
    buildMap {
        put("codigo", kotlinx.serialization.json.JsonPrimitive(codigo))
        put("mensaje", kotlinx.serialization.json.JsonPrimitive(mensaje))
        putAll(extra)
    },
)

/** Acumula errores de validación de una petición y responde 400 DATOS_INVALIDOS si hay alguno. */
class Validacion {
    private val errores = mutableListOf<String>()

    fun regla(cumple: Boolean, mensaje: String) {
        if (!cumple) errores += mensaje
    }

    fun terminar() {
        if (errores.isNotEmpty()) {
            throw ErrorNegocio(
                HttpStatusCode.BadRequest, "DATOS_INVALIDOS", "Hay datos inválidos",
                mapOf("detalles" to kotlinx.serialization.json.JsonArray(errores.map { kotlinx.serialization.json.JsonPrimitive(it) })),
            )
        }
    }
}

fun validar(bloque: Validacion.() -> Unit) = Validacion().apply(bloque).terminar()
