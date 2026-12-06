package mx.finanzasmart.app.autenticacion.entities

import kotlinx.serialization.Serializable

@Serializable
data class LoginPeticion(val correo: String, val password: String)

@Serializable
data class RegistroPeticion(
    val nombres: String,
    val apellidos: String,
    val correo: String,
    val telefono: String,
    val password: String,
    /** INDIVIDUAL o FAMILIAR (crear con nombreFamilia o unirse con codigoFamilia) */
    val plan: String,
    val nombreFamilia: String? = null,
    val codigoFamilia: String? = null,
)

@Serializable
data class RegistroRespuesta(val mensaje: String, val correo: String, val vigenciaMinutos: Int)

@Serializable
data class VerificarPeticion(val correo: String, val codigo: String)

@Serializable
data class CorreoPeticion(val correo: String)

@Serializable
data class UsuarioResumen(val id: String, val correo: String, val nombres: String, val apellidos: String)

@Serializable
data class UsuarioContexto(
    val id: String,
    val correo: String,
    val nombres: String,
    val apellidos: String,
    val telefono: String? = null,
)

/** Espacio de trabajo: PERSONAL o FAMILIAR. Todo dato financiero pertenece a uno. */
@Serializable
data class Espacio(
    val id: String,
    val tipo: String,
    val moneda: String,
    val familiaId: String? = null,
    val familiaNombre: String? = null,
    val rol: String? = null,
    val codigoFamilia: String? = null,
) {
    val esFamiliar get() = tipo == "FAMILIAR"
    val nombre get() = if (esFamiliar) familiaNombre ?: "Familia" else "Personal"
}

@Serializable
data class Contexto(val usuario: UsuarioContexto, val espacios: List<Espacio>)

@Serializable
data class SesionRespuesta(
    val accessToken: String,
    val expiresIn: Long,
    val refreshToken: String,
    val usuario: UsuarioResumen,
    val contexto: Contexto? = null,
    val avisoFamilia: String? = null,
)

/** Cómo usará la app la persona al registrarse. */
enum class Plan(val clave: String, val texto: String) {
    INDIVIDUAL("INDIVIDUAL", "Solo yo"),
    CREAR_FAMILIA("FAMILIAR", "Crear una familia"),
    UNIRSE_FAMILIA("FAMILIAR", "Unirme a una familia"),
}

/** Datos que captura la pantalla de registro. */
data class FormularioRegistro(
    val nombres: String = "",
    val apellidos: String = "",
    val correo: String = "",
    val telefono: String = "",
    val password: String = "",
    val confirmacion: String = "",
    val plan: Plan = Plan.INDIVIDUAL,
    val nombreFamilia: String = "",
    val codigoFamilia: String = "",
)
