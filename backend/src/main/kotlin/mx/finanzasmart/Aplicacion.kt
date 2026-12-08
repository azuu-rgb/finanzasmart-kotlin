package mx.finanzasmart

import io.github.smiley4.ktoropenapi.OpenApi
import io.github.smiley4.ktoropenapi.config.AuthScheme
import io.github.smiley4.ktoropenapi.config.AuthType
import io.github.smiley4.ktoropenapi.config.SchemaGenerator
import io.github.smiley4.ktoropenapi.openApi
import io.github.smiley4.schemakenerator.swagger.data.RefType
import io.github.smiley4.ktorswaggerui.swaggerUI
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import mx.finanzasmart.tiemporeal.controllers.tiempoRealController
import mx.finanzasmart.tiemporeal.services.TiempoRealService
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.forwardedheaders.XForwardedHeaders
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.server.application.ApplicationStopped
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import mx.finanzasmart.actividad.controllers.RegistroActividad
import mx.finanzasmart.actividad.controllers.actividadController
import mx.finanzasmart.actividad.services.ActividadService
import mx.finanzasmart.analisis.controllers.analisisController
import mx.finanzasmart.analisis.repositories.AnalisisRepository
import mx.finanzasmart.analisis.services.AnalisisService
import mx.finanzasmart.autenticacion.controllers.LIMITE_ESTRICTO
import mx.finanzasmart.autenticacion.controllers.autenticacionController
import mx.finanzasmart.autenticacion.repositories.AutenticacionRepository
import mx.finanzasmart.autenticacion.services.AutenticacionService
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Migraciones
import mx.finanzasmart.compartido.configuracion.Configuracion
import mx.finanzasmart.compartido.correo.CorreoBrevo
import mx.finanzasmart.compartido.correo.CorreoConsola
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.errores.RespuestaError
import mx.finanzasmart.compartido.errores.comoJson
import mx.finanzasmart.compartido.http.AUTH_JWT
import mx.finanzasmart.compartido.seguridad.Contrasenas
import mx.finanzasmart.compartido.seguridad.Tokens
import mx.finanzasmart.consejos.controllers.consejosController
import mx.finanzasmart.consejos.repositories.ConsejosRepository
import mx.finanzasmart.consejos.services.ConsejosService
import mx.finanzasmart.consejos.services.GeminiCliente
import mx.finanzasmart.espacios.controllers.espaciosController
import mx.finanzasmart.espacios.repositories.EspaciosRepository
import mx.finanzasmart.espacios.services.EspaciosService
import mx.finanzasmart.familias.controllers.familiasController
import mx.finanzasmart.familias.controllers.invitacionesController
import mx.finanzasmart.familias.controllers.paginaInvitacion
import mx.finanzasmart.familias.repositories.FamiliasRepository
import mx.finanzasmart.familias.services.FamiliasService
import mx.finanzasmart.metas.controllers.metasController
import mx.finanzasmart.metas.repositories.MetasRepository
import mx.finanzasmart.metas.services.MetasService
import mx.finanzasmart.movimientos.controllers.movimientosController
import mx.finanzasmart.movimientos.repositories.MovimientosRepository
import mx.finanzasmart.movimientos.services.MovimientosService
import mx.finanzasmart.notificaciones.controllers.notificacionesController
import mx.finanzasmart.notificaciones.repositories.NotificacionesRepository
import mx.finanzasmart.notificaciones.services.NotificacionesService
import mx.finanzasmart.perfil.controllers.perfilController
import mx.finanzasmart.perfil.repositories.PerfilRepository
import mx.finanzasmart.perfil.services.PerfilService
import mx.finanzasmart.plataforma.controllers.plataformaController
import mx.finanzasmart.presupuestos.controllers.presupuestosController
import mx.finanzasmart.presupuestos.repositories.PresupuestosRepository
import mx.finanzasmart.presupuestos.services.PresupuestosService
import mx.finanzasmart.reportes.controllers.reportesController
import mx.finanzasmart.reportes.repositories.ReportesRepository
import mx.finanzasmart.reportes.services.ReportesService
import org.slf4j.LoggerFactory
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

fun main() {
    val configuracion = Configuracion.desdeEntorno()
    val bd = BaseDatos(configuracion.databaseUrl)
    Migraciones.aplicar(bd)
    embeddedServer(Netty, port = configuracion.puerto, host = "0.0.0.0") {
        modulo(configuracion, bd)
    }.start(wait = true)
}

val JSON = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
    encodeDefaults = true
}

/** Raíz de composición: crea repositorios, servicios y controladores de cada funcionalidad. */
fun Application.modulo(configuracion: Configuracion, bd: BaseDatos) {
    val log = LoggerFactory.getLogger("FinanzasSmart")
    val http = HttpClient(CIO) { install(HttpTimeout) }
    val correo = if (configuracion.correoDriver == "brevo") {
        CorreoBrevo(http, configuracion.brevoApiKey!!, configuracion.correoRemitente, configuracion.correoRemitenteNombre)
    } else {
        CorreoConsola()
    }
    val tokens = Tokens(configuracion.jwtSecret)
    val contrasenas = Contrasenas()

    val espaciosRepo = EspaciosRepository(bd)
    val espacios = EspaciosService(espaciosRepo)
    val autenticacionRepo = AutenticacionRepository(bd)
    val autenticacion = AutenticacionService(bd, autenticacionRepo, contrasenas, tokens, correo, configuracion.codePepper)
    val perfil = PerfilService(bd, PerfilRepository(bd), autenticacionRepo, contrasenas)
    val notificaciones = NotificacionesService(NotificacionesRepository(bd))
    // Avisos en tiempo real por WebSocket: los servicios publican al confirmar cada cambio.
    val tiempoReal = TiempoRealService()
    val movimientos = MovimientosService(bd, MovimientosRepository(bd), espaciosRepo, notificaciones, tiempoReal)
    val presupuestos = PresupuestosService(bd, PresupuestosRepository(bd), espaciosRepo, notificaciones, tiempoReal)
    val metas = MetasService(bd, MetasRepository(bd), espaciosRepo, notificaciones, tiempoReal)
    val familias = FamiliasService(bd, FamiliasRepository(bd), autenticacionRepo, correo, configuracion.webBaseUrl, tiempoReal)
    val reportes = ReportesService(ReportesRepository(bd), espacios)
    val analisis = AnalisisService(AnalisisRepository(bd), espacios)
    val consejos = ConsejosService(bd, ConsejosRepository(bd), espacios, GeminiCliente(http, configuracion.geminiApiKey, configuracion.geminiModelo))

    // Bitácora de actividad orientada a eventos: RabbitMQ (cola) -> consumidor -> MongoDB (NoSQL).
    val actividad = ActividadService.crear(configuracion.amqpUrl, configuracion.mongodbUri, configuracion.mongodbBaseDatos)
    launch { actividad.iniciar() }
    monitor.subscribe(ApplicationStopped) { actividad.cerrar() }
    install(RegistroActividad) { servicio = actividad }

    install(ContentNegotiation) { json(JSON) }
    install(WebSockets) {
        // Render cierra conexiones inactivas: un ping periódico mantiene vivo el canal de tiempo real.
        pingPeriod = 20.seconds
        timeout = 40.seconds
    }
    install(XForwardedHeaders)
    install(CallLogging) { filter { it.request.path().startsWith("/api") } }
    install(CORS) {
        anyHost()
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        allowMethod(HttpMethod.Patch)
        allowMethod(HttpMethod.Delete)
    }
    install(RateLimit) {
        if (configuracion.limitarPeticiones) {
            global { rateLimiter(limit = 60, refillPeriod = 1.minutes) }
            register(LIMITE_ESTRICTO) { rateLimiter(limit = 10, refillPeriod = 1.minutes) }
        } else {
            register(LIMITE_ESTRICTO) { rateLimiter(limit = Int.MAX_VALUE, refillPeriod = 1.minutes) }
        }
    }
    install(Authentication) {
        jwt(AUTH_JWT) {
            verifier(tokens.verificador)
            validate { cred -> if (cred.payload.subject != null) JWTPrincipal(cred.payload) else null }
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, RespuestaError("NO_AUTENTICADO", "Inicia sesión para continuar"))
            }
        }
    }
    install(StatusPages) {
        exception<ErrorNegocio> { call, e -> call.respond(e.estado, e.comoJson()) }
        exception<Throwable> { call, e ->
            log.error("Error no controlado en {}", call.request.path(), e)
            call.respond(HttpStatusCode.InternalServerError, RespuestaError("ERROR_INTERNO", "Ocurrió un error inesperado"))
        }
        status(HttpStatusCode.NotFound) { call, _ ->
            call.respond(HttpStatusCode.NotFound, RespuestaError("RUTA_NO_ENCONTRADA", "La ruta no existe"))
        }
    }
    install(OpenApi) {
        info {
            title = "FinanzasSmart API"
            version = "1.0.0"
            description = "API REST de FinanzasSmart: finanzas personales y familiares con presupuestos, metas de ahorro, " +
                "reportes y consejos de ahorro con IA (Google Gemini). Autenticación con JWT Bearer: inicia sesión en " +
                "POST /api/auth/login y usa el accessToken en el botón Authorize."
        }
        configuracion.urlPublica?.let { url -> server { this.url = url; description = "Nube" } }
        server { url = "http://localhost:${configuracion.puerto}"; description = "Local" }
        security {
            securityScheme("bearer") {
                type = AuthType.HTTP
                scheme = AuthScheme.BEARER
                bearerFormat = "JWT"
            }
            defaultSecuritySchemeNames("bearer")
        }
        schemas {
            generator = SchemaGenerator.kotlinx(JSON) {
                referencePath = RefType.OPENAPI_SIMPLE
            }
        }
        // Solo se documenta la API; la página del enlace de invitación y la raíz quedan fuera.
        pathFilter = { _, url -> url.firstOrNull() == "api" }
        ignoredRouteSelectorClassNames = setOf("io.ktor.server.plugins.ratelimit.RateLimitRouteSelector")
    }

    routing {
        get("/") { call.respondRedirect("/swagger") }
        paginaInvitacion(familias)
        route("api/openapi.json") { openApi() }
        route("swagger") { swaggerUI("/api/openapi.json") }
        route("api") {
            plataformaController(bd)
            autenticacionController(autenticacion)
            authenticate(AUTH_JWT) {
                espaciosController(espacios)
                perfilController(perfil)
                movimientosController(movimientos)
                presupuestosController(presupuestos)
                metasController(metas)
                familiasController(familias)
                notificacionesController(notificaciones)
                reportesController(reportes)
                analisisController(analisis)
                consejosController(consejos)
                actividadController(actividad)
                tiempoRealController(tiempoReal, espaciosRepo)
            }
            invitacionesController(familias)
        }
    }
}
