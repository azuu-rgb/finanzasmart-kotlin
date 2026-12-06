package mx.finanzasmart.plataforma.controllers

import io.github.smiley4.ktoropenapi.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import kotlinx.serialization.Serializable
import mx.finanzasmart.compartido.basedatos.BaseDatos

@Serializable
data class Estado(val estado: String, val bd: String? = null)

@Serializable
data class Version(val version: String)

/** Endpoints de plataforma para el proveedor de la nube (health checks). */
fun Route.plataformaController(bd: BaseDatos) {
    get("healthz", {
        tags("Plataforma")
        summary = "Liveness: el proceso responde"
        securitySchemeNames = emptyList()
        response { code(HttpStatusCode.OK) { body<Estado>() } }
    }) {
        call.respond(Estado("ok"))
    }

    get("readyz", {
        tags("Plataforma")
        summary = "Readiness: además hay conexión con la base de datos"
        securitySchemeNames = emptyList()
        response {
            code(HttpStatusCode.OK) { body<Estado>() }
            code(HttpStatusCode.ServiceUnavailable) { body<Estado>() }
        }
    }) {
        val ok = runCatching { bd.consultar("SELECT 1") }.isSuccess
        if (ok) call.respond(Estado("ok", "ok")) else call.respond(HttpStatusCode.ServiceUnavailable, Estado("no-listo", "caida"))
    }

    get("version", {
        tags("Plataforma")
        summary = "Versión desplegada"
        securitySchemeNames = emptyList()
        response { code(HttpStatusCode.OK) { body<Version>() } }
    }) {
        call.respond(Version(System.getenv("APP_VERSION") ?: "dev"))
    }
}
