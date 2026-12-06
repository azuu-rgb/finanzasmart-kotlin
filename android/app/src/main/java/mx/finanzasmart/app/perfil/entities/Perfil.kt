package mx.finanzasmart.app.perfil.entities

import kotlinx.serialization.Serializable

@Serializable
data class Perfil(val correo: String, val nombres: String, val apellidos: String, val telefono: String? = null, val monedaCodigo: String)

@Serializable
data class ActualizarPerfilPeticion(val nombres: String? = null, val apellidos: String? = null, val telefono: String? = null)

@Serializable
data class CambiarContrasenaPeticion(val actual: String, val nueva: String)
