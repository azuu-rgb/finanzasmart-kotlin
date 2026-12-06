package mx.finanzasmart.consejos.services

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import mx.finanzasmart.consejos.entities.Consejo
import mx.finanzasmart.consejos.entities.DatosFinancieros
import mx.finanzasmart.consejos.entities.MAX_CONSEJOS
import kotlin.math.round

/** Fuente de consejos con IA. En pruebas se reemplaza por un doble. */
interface GeneradorConsejos {
    val modelo: String
    fun disponible(): Boolean
    suspend fun generar(datos: DatosFinancieros): List<Consejo>
}

/** Cliente REST de Google Gemini (generateContent): servicio de terceros para los consejos de ahorro. */
class GeminiCliente(
    private val http: HttpClient,
    private val apiKey: String?,
    override val modelo: String,
) : GeneradorConsejos {
    private val json = Json { ignoreUnknownKeys = true }

    override fun disponible() = apiKey != null

    override suspend fun generar(datos: DatosFinancieros): List<Consejo> {
        val clave = apiKey ?: error("Falta GEMINI_API_KEY")
        val cuerpo = buildJsonObject {
            putJsonObject("systemInstruction") { putJsonArray("parts") { addJsonObject { put("text", INSTRUCCIONES) } } }
            putJsonArray("contents") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("parts") { addJsonObject { put("text", json.encodeToString(DatosFinancieros.serializer(), datos)) } }
                }
            }
            putJsonObject("generationConfig") {
                put("responseMimeType", "application/json")
                put("temperature", 0.4)
                put("maxOutputTokens", 4096)
            }
        }
        val r = http.post("$ENDPOINT/${modelo.encodeURLPathPart()}:generateContent") {
            header("x-goog-api-key", clave)
            contentType(ContentType.Application.Json)
            setBody(cuerpo.toString())
            timeout { requestTimeoutMillis = 20_000 }
        }
        // Nunca se registra la clave ni el cuerpo completo: solo el estado HTTP.
        if (!r.status.isSuccess()) error("Gemini respondió HTTP ${r.status.value}")
        return interpretar(json.parseToJsonElement(r.bodyAsText()))
    }

    companion object {
        private const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models"

        val INSTRUCCIONES = listOf(
            "Eres un asistente de finanzas personales para personas en México. Respondes siempre en español, con trato de \"tú\".",
            "Recibes un JSON con el resumen financiero de una persona o familia: ingresos y gastos de los últimos 3 meses (el último mes va incompleto), gasto por categoría, presupuestos del mes y metas de ahorro activas.",
            "Da de 3 a 5 consejos concretos y accionables para ahorrar dinero, basados SOLO en esos datos. Usa los montos reales y calcula el ahorro estimado al mes cuando se pueda.",
            "No inventes datos que no estén en el JSON. No recomiendes productos financieros, inversiones, créditos, bancos ni temas fiscales o legales. No juzgues; sé breve y amable.",
            "Si alcance es \"SOLO_PROPIOS\", los datos son solo de los gastos de esa persona dentro de su familia.",
            "Responde ÚNICAMENTE con JSON válido con esta forma exacta:",
            "{\"consejos\":[{\"titulo\":\"máximo 80 caracteres\",\"mensaje\":\"máximo 300 caracteres\",\"categoria\":\"nombre de la categoría o null\",\"ahorroMensualEstimado\":123.45 o null}]}",
        ).joinToString("\n")

        /** Extrae y valida los consejos de una respuesta de generateContent. Lanza si viene bloqueada o vacía. */
        fun interpretar(respuesta: kotlinx.serialization.json.JsonElement): List<Consejo> {
            val raiz = respuesta as? JsonObject ?: error("Gemini devolvió una respuesta vacía")
            (raiz["promptFeedback"] as? JsonObject)?.get("blockReason")?.jsonPrimitive?.contentOrNull
                ?.let { error("Gemini bloqueó la petición ($it)") }
            val candidato = (raiz["candidates"] as? JsonArray)?.firstOrNull()?.jsonObject ?: error("Gemini no devolvió candidatos")
            candidato["finishReason"]?.jsonPrimitive?.contentOrNull?.let { if (it != "STOP") error("Gemini terminó con $it") }
            val texto = (candidato["content"]?.jsonObject?.get("parts") as? JsonArray).orEmpty()
                .joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: "" }
                .trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val json = runCatching { Json.parseToJsonElement(texto) }.getOrElse { error("Gemini no devolvió JSON válido") }
            val consejos = validar(json)
            if (consejos.isEmpty()) error("Gemini no devolvió consejos válidos")
            return consejos
        }

        /** Valida y limpia lo que devuelve el modelo; descarta lo que no tenga la forma esperada. */
        fun validar(entrada: kotlinx.serialization.json.JsonElement): List<Consejo> {
            fun texto(v: kotlinx.serialization.json.JsonElement?, max: Int) =
                (v as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.replace(Regex("\\s+"), " ")?.take(max)?.ifEmpty { null }
            val lista = ((entrada as? JsonObject)?.get("consejos") as? JsonArray) ?: return emptyList()
            return lista.mapNotNull { item ->
                val o = item as? JsonObject ?: return@mapNotNull null
                val titulo = texto(o["titulo"], 80) ?: return@mapNotNull null
                val mensaje = texto(o["mensaje"], 400) ?: return@mapNotNull null
                val ahorro = (o["ahorroMensualEstimado"] as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() && it > 0 }
                Consejo(titulo, mensaje, texto(o["categoria"], 60), ahorro?.let { round(it * 100) / 100 })
            }.take(MAX_CONSEJOS)
        }
    }
}

