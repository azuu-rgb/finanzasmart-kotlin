package mx.finanzasmart.compartido.configuracion

/** Configuración leída de variables de entorno (12-factor). En producción no hay valores por defecto para secretos. */
data class Configuracion(
    val puerto: Int,
    val databaseUrl: String,
    val jwtSecret: String,
    val codePepper: String,
    val webBaseUrl: String,
    val correoDriver: String,
    val brevoApiKey: String?,
    val correoRemitente: String,
    val correoRemitenteNombre: String,
    val geminiApiKey: String?,
    val geminiModelo: String,
    val limitarPeticiones: Boolean,
    val urlPublica: String?,
    /** Cola de mensajes RabbitMQ (p. ej. CloudAMQP). Sin valor se usa una cola en memoria. */
    val amqpUrl: String? = null,
    /** Base NoSQL MongoDB (p. ej. Atlas) para la bitácora de actividad. Sin valor queda deshabilitada. */
    val mongodbUri: String? = null,
    val mongodbBaseDatos: String = "finanzasmart",
) {
    companion object {
        fun desdeEntorno(env: Map<String, String> = System.getenv()): Configuracion {
            val produccion = env["APP_ENV"] == "production" || env["NODE_ENV"] == "production"
            fun requerida(clave: String, desarrollo: String? = null): String =
                env[clave]?.takeIf { it.isNotBlank() } ?: (if (produccion) null else desarrollo)
                    ?: throw IllegalStateException("Falta la variable de entorno $clave")

            val jwtSecret = requerida("JWT_SECRET", "dev-secret-solo-para-desarrollo-local-0123456789")
            require(!produccion || jwtSecret.length >= 32) { "JWT_SECRET debe tener al menos 32 caracteres" }

            val driver = env["MAIL_DRIVER"]?.takeIf { it.isNotBlank() } ?: if (produccion) "brevo" else "consola"
            require(driver in setOf("brevo", "consola", "console")) { "MAIL_DRIVER debe ser brevo o consola" }
            require(!(produccion && driver != "brevo")) { "En producción el correo debe enviarse con Brevo" }
            val brevo = env["BREVO_API_KEY"]?.takeIf { it.isNotBlank() }
            require(driver != "brevo" || brevo != null) { "Falta la variable de entorno BREVO_API_KEY" }

            return Configuracion(
                puerto = env["PORT"]?.toIntOrNull() ?: 8080,
                databaseUrl = requerida("DATABASE_URL", "postgres://finanzas:finanzas@localhost:5432/finanzasmart"),
                jwtSecret = jwtSecret,
                codePepper = requerida("CODE_PEPPER", "dev-pepper-solo-para-desarrollo"),
                webBaseUrl = (env["WEB_BASE_URL"] ?: "http://localhost:8080").trimEnd('/'),
                correoDriver = if (driver == "console") "consola" else driver,
                brevoApiKey = brevo,
                correoRemitente = env["MAIL_FROM_EMAIL"]?.takeIf { it.isNotBlank() } ?: "no-responder@finanzasmart.local",
                correoRemitenteNombre = env["MAIL_FROM_NAME"]?.takeIf { it.isNotBlank() } ?: "FinanzasSmart",
                geminiApiKey = env["GEMINI_API_KEY"]?.takeIf { it.isNotBlank() },
                geminiModelo = env["GEMINI_MODEL"]?.takeIf { it.isNotBlank() } ?: "gemini-3.5-flash-lite",
                limitarPeticiones = env["DISABLE_THROTTLE"] != "1",
                urlPublica = env["PUBLIC_URL"]?.takeIf { it.isNotBlank() }?.trimEnd('/'),
                amqpUrl = env["AMQP_URL"]?.takeIf { it.isNotBlank() },
                mongodbUri = env["MONGODB_URI"]?.takeIf { it.isNotBlank() },
                mongodbBaseDatos = env["MONGODB_DB"]?.takeIf { it.isNotBlank() } ?: "finanzasmart",
            )
        }
    }
}
