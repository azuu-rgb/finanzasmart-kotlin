package mx.finanzasmart.app.perfil.services

import mx.finanzasmart.app.compartido.validacion.Reglas
import mx.finanzasmart.app.compartido.validacion.regla
import mx.finanzasmart.app.perfil.entities.ActualizarPerfilPeticion
import mx.finanzasmart.app.perfil.entities.Perfil
import mx.finanzasmart.app.perfil.repositories.PerfilRepository

/** Datos personales y cambio de contraseña. */
class PerfilService(private val repositorio: PerfilRepository) {
    suspend fun obtener(): Perfil = repositorio.obtener()

    suspend fun actualizar(nombres: String, apellidos: String, telefono: String): Perfil {
        regla(nombres.isNotBlank() && apellidos.isNotBlank(), "El nombre y los apellidos son obligatorios.")
        regla(telefono.isBlank() || telefono.count(Char::isDigit) >= 10, "El teléfono debe tener 10 dígitos.")
        return repositorio.actualizar(
            ActualizarPerfilPeticion(nombres.trim(), apellidos.trim(), telefono.trim().ifEmpty { null }),
        )
    }

    suspend fun cambiarContrasena(actual: String, nueva: String) {
        regla(actual.isNotEmpty(), "Escribe tu contraseña actual.")
        regla(Reglas.PASSWORD.matches(nueva), "La nueva contraseña necesita 8 caracteres, una mayúscula, una minúscula y un número.")
        regla(actual != nueva, "La nueva contraseña debe ser distinta a la actual.")
        repositorio.cambiarContrasena(actual, nueva)
    }
}
