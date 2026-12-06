package mx.finanzasmart.espacios.services

import io.ktor.http.HttpStatusCode
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.errores.validar
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.espacios.entities.AccesoEspacio
import mx.finanzasmart.espacios.entities.Categoria
import mx.finanzasmart.espacios.entities.Cuenta
import mx.finanzasmart.espacios.repositories.EspaciosRepository

fun errorEspacio() = ErrorNegocio(HttpStatusCode.NotFound, "ESPACIO_NO_ENCONTRADO", "No encontramos el espacio")

class EspaciosService(private val repo: EspaciosRepository) {

    suspend fun exigirAcceso(usuarioId: String, espacioId: String?): AccesoEspacio {
        validar { regla(Reglas.esUuid(espacioId), "espacioId debe ser un UUID") }
        return repo.acceso(usuarioId, espacioId!!) ?: throw errorEspacio()
    }

    suspend fun cuentas(usuarioId: String, espacioId: String?): List<Cuenta> {
        val espacio = exigirAcceso(usuarioId, espacioId)
        return repo.cuentas(espacio.id)
    }

    suspend fun categorias(usuarioId: String, espacioId: String?, tipo: String?): List<Categoria> {
        validar { regla(tipo == "GASTO" || tipo == "INGRESO", "tipo debe ser GASTO o INGRESO") }
        val espacio = exigirAcceso(usuarioId, espacioId)
        return repo.categorias(espacio.id, tipo!!)
    }
}
