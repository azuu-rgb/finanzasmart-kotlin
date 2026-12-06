package mx.finanzasmart.app.perfil.repositories

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import mx.finanzasmart.app.compartido.cache.CacheOffline
import mx.finanzasmart.app.compartido.cache.obtener
import mx.finanzasmart.app.compartido.red.exigirExito
import mx.finanzasmart.app.compartido.red.leer
import mx.finanzasmart.app.perfil.entities.ActualizarPerfilPeticion
import mx.finanzasmart.app.perfil.entities.CambiarContrasenaPeticion
import mx.finanzasmart.app.perfil.entities.Perfil

class PerfilRepository(private val api: HttpClient, private val cache: CacheOffline) {
    suspend fun obtener(): Perfil = cache.obtener("perfil") { api.get("perfil").leer() }

    suspend fun actualizar(peticion: ActualizarPerfilPeticion): Perfil = api.patch("perfil") { setBody(peticion) }.leer()

    suspend fun cambiarContrasena(actual: String, nueva: String): Unit =
        api.post("perfil/contrasena") { setBody(CambiarContrasenaPeticion(actual, nueva)) }.exigirExito()
}
