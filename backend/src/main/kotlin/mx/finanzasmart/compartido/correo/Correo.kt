package mx.finanzasmart.compartido.correo

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.slf4j.LoggerFactory

data class DatosInvitacion(val invitador: String, val familia: String, val rol: String, val enlace: String, val dias: Int)

data class Plantilla(val asunto: String, val texto: String, val html: String)

/** Puerto de salida de correo: los servicios dependen de esta interfaz, no del proveedor. */
interface Correo {
    suspend fun enviarCodigoVerificacion(para: String, nombre: String, codigo: String, minutos: Int)
    suspend fun enviarInvitacion(para: String, datos: DatosInvitacion)
}

object Plantillas {
    fun codigo(nombre: String, codigo: String, minutos: Int) = Plantilla(
        asunto = "Tu código de verificación de FinanzasSmart: $codigo",
        texto = "Hola $nombre,\n\nTu código de verificación es: $codigo\n\nVence en $minutos minutos. Si no creaste una cuenta, ignora este mensaje.\n\nFinanzasSmart",
        html = "<p>Hola ${escapar(nombre)},</p><p>Tu código de verificación es:</p><p style=\"font-size:28px;letter-spacing:4px\"><b>$codigo</b></p><p>Vence en $minutos minutos. Si no creaste una cuenta, ignora este mensaje.</p>",
    )

    fun invitacion(d: DatosInvitacion) = Plantilla(
        asunto = "Invitación a la familia ${d.familia} en FinanzasSmart",
        texto = "Hola,\n\n${d.invitador} te invita a unirte a la familia ${d.familia} en FinanzasSmart con el rol ${d.rol}.\n\nAcepta la invitación en este enlace:\n${d.enlace}\n\nLa invitación vence en ${d.dias} días.\n\nFinanzasSmart",
        html = "<p>Hola,</p><p><b>${escapar(d.invitador)}</b> te invita a unirte a la familia <b>${escapar(d.familia)}</b> en FinanzasSmart con el rol <b>${escapar(d.rol)}</b>.</p><p><a href=\"${escapar(d.enlace)}\">Aceptar invitación</a></p><p>La invitación vence en ${d.dias} días.</p>",
    )

    private fun escapar(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&#39;")
}

/** Envío por la API HTTPS de Brevo (servicio de terceros). */
class CorreoBrevo(
    private val http: HttpClient,
    private val apiKey: String,
    private val remitente: String,
    private val remitenteNombre: String,
) : Correo {
    private val log = LoggerFactory.getLogger(CorreoBrevo::class.java)

    override suspend fun enviarCodigoVerificacion(para: String, nombre: String, codigo: String, minutos: Int) =
        enviar(para, Plantillas.codigo(nombre, codigo, minutos))

    override suspend fun enviarInvitacion(para: String, datos: DatosInvitacion) = enviar(para, Plantillas.invitacion(datos))

    private suspend fun enviar(para: String, p: Plantilla) {
        val cuerpo = buildJsonObject {
            putJsonObject("sender") { put("email", remitente); put("name", remitenteNombre) }
            putJsonArray("to") { addJsonObject { put("email", para) } }
            put("subject", p.asunto)
            put("textContent", p.texto)
            put("htmlContent", p.html)
        }
        val r = http.post("https://api.brevo.com/v3/smtp/email") {
            header("api-key", apiKey)
            header("Accept", "application/json")
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), cuerpo))
            timeout { requestTimeoutMillis = 10_000 }
        }
        if (!r.status.isSuccess()) {
            val mensaje = "Brevo rechazó el correo (HTTP ${r.status.value}): ${r.bodyAsText().take(200)}"
            log.error(mensaje)
            throw IllegalStateException(mensaje)
        }
    }
}

/** Solo desarrollo: imprime el código en la consola en lugar de enviar correo. */
class CorreoConsola : Correo {
    private val log = LoggerFactory.getLogger("CorreoDeDesarrollo")
    override suspend fun enviarCodigoVerificacion(para: String, nombre: String, codigo: String, minutos: Int) {
        log.warn("CODIGO para {}: {} (vence en {} min)", para, codigo, minutos)
    }

    override suspend fun enviarInvitacion(para: String, datos: DatosInvitacion) {
        log.warn("Invitación para {} a {}, rol {}, enlace {}", para, datos.familia, datos.rol, datos.enlace)
    }
}
