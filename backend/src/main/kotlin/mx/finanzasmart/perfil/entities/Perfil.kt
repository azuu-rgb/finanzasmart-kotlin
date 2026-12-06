package mx.finanzasmart.perfil.entities

import kotlinx.serialization.Serializable

@Serializable
data class Perfil(
    val correo: String,
    val nombres: String,
    val apellidos: String,
    val telefono: String? = null,
    val monedaCodigo: String,
)

/** Todos los campos son opcionales: solo se cambia lo que llega. */
@Serializable
data class ActualizarPerfilPeticion(
    val nombres: String? = null,
    val apellidos: String? = null,
    val telefono: String? = null,
    val monedaCodigo: String? = null,
)

@Serializable
data class CambiarContrasenaPeticion(val actual: String, val nueva: String)
