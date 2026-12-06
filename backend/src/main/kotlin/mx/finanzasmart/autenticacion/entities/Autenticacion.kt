package mx.finanzasmart.autenticacion.entities

import kotlinx.serialization.Serializable

/** Políticas de seguridad de la cuenta. */
object Politicas {
    const val MAX_INTENTOS_LOGIN = 5
    const val BLOQUEO_MINUTOS = 15
    const val CODIGO_VIGENCIA_MIN = 10
    const val CODIGO_MAX_INTENTOS = 5
    const val REENVIO_ESPERA_SEG = 60
    const val ACCESS_TTL_SEG = 15L * 60
    const val REFRESH_TTL_DIAS = 30
    const val FAMILIA_CODIGO_DIAS = 7
}

@Serializable
data class RegistroPeticion(
    val nombres: String,
    val apellidos: String,
    val correo: String,
    val telefono: String,
    val password: String,
    /** INDIVIDUAL o FAMILIAR. */
    val plan: String,
    /** Solo plan FAMILIAR: nombre de la familia nueva. */
    val nombreFamilia: String? = null,
    /** Solo plan FAMILIAR: código FAM-XXXX-XXXX para unirse a una familia existente. */
    val codigoFamilia: String? = null,
)

@Serializable
data class RegistroRespuesta(val mensaje: String, val correo: String, val vigenciaMinutos: Int)

@Serializable
data class VerificarPeticion(val correo: String, val codigo: String)

@Serializable
data class CorreoPeticion(val correo: String)

@Serializable
data class LoginPeticion(val correo: String, val password: String)

@Serializable
data class RefreshPeticion(val refreshToken: String)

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

@Serializable
data class EspacioContexto(
    val id: String,
    /** PERSONAL o FAMILIAR. */
    val tipo: String,
    val moneda: String,
    val familiaId: String? = null,
    val familiaNombre: String? = null,
    /** Rol en la familia: ADMIN, EDITOR o LECTOR. */
    val rol: String? = null,
    /** Solo para ADMIN: código para que otros se unan. */
    val codigoFamilia: String? = null,
)

@Serializable
data class Contexto(val usuario: UsuarioContexto, val espacios: List<EspacioContexto>)

/** Sesión emitida. La app guarda el refreshToken de forma segura y renueva el accessToken con /auth/refresh. */
@Serializable
data class SesionRespuesta(
    val accessToken: String,
    val expiresIn: Long,
    val refreshToken: String,
    val usuario: UsuarioResumen,
    val contexto: Contexto? = null,
    val avisoFamilia: String? = null,
)

/** Datos que se guardan con el código de verificación (plan elegido al registrarse). */
@Serializable
data class DatosRegistro(
    val plan: String? = null,
    val codigoFamilia: String? = null,
    val nombreFamilia: String? = null,
)

data class Usuario(
    val id: String,
    val correo: String,
    val passwordHash: String,
    val estado: String,
    val bloqueadoHasta: java.time.OffsetDateTime?,
    val nombres: String,
    val apellidos: String,
)

data class CodigoVerificacion(
    val id: String,
    val tokenHash: String,
    val creadoEn: java.time.OffsetDateTime,
    val expiraEn: java.time.OffsetDateTime,
    val intentos: Int,
    val datos: DatosRegistro?,
)

data class Sesion(
    val id: String,
    val usuarioId: String,
    val expiraEn: java.time.OffsetDateTime,
    val revocadaEn: java.time.OffsetDateTime?,
    val motivoRevocacion: String?,
    val estadoUsuario: String,
)

data class FamiliaPorCodigo(val id: String, val nombre: String, val vigente: Boolean)
