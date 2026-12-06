package mx.finanzasmart.app.autenticacion.repositories

import io.ktor.client.HttpClient
import io.ktor.client.plugins.auth.authProviders
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import mx.finanzasmart.app.autenticacion.entities.Contexto
import mx.finanzasmart.app.autenticacion.entities.CorreoPeticion
import mx.finanzasmart.app.autenticacion.entities.LoginPeticion
import mx.finanzasmart.app.autenticacion.entities.RegistroPeticion
import mx.finanzasmart.app.autenticacion.entities.RegistroRespuesta
import mx.finanzasmart.app.autenticacion.entities.SesionRespuesta
import mx.finanzasmart.app.autenticacion.entities.VerificarPeticion
import mx.finanzasmart.app.compartido.red.RefreshPeticion
import mx.finanzasmart.app.compartido.red.leer
import mx.finanzasmart.app.compartido.sesion.AlmacenSesion

class AutenticacionRepository(private val api: HttpClient, private val almacen: AlmacenSesion) {

    suspend fun login(correo: String, password: String): SesionRespuesta =
        api.post("auth/login") { setBody(LoginPeticion(correo.trim(), password)) }.leer<SesionRespuesta>().also { guardar(it) }

    suspend fun registrar(peticion: RegistroPeticion): RegistroRespuesta =
        api.post("auth/registro") { setBody(peticion) }.leer()

    suspend fun verificar(correo: String, codigo: String): SesionRespuesta =
        api.post("auth/verificar") { setBody(VerificarPeticion(correo, codigo.trim())) }.leer<SesionRespuesta>().also { guardar(it) }

    suspend fun reenviarCodigo(correo: String) {
        api.post("auth/reenviar-codigo") { setBody(CorreoPeticion(correo)) }.leer<Map<String, String>>()
    }

    suspend fun contexto(): Contexto = api.get("auth/yo").leer()

    suspend fun haySesionGuardada(): Boolean = almacen.refreshToken() != null

    suspend fun cerrarSesion() {
        val refresh = almacen.refreshToken()
        if (refresh != null) runCatching { api.post("auth/logout") { setBody(RefreshPeticion(refresh)) } }
        almacen.limpiar()
        api.authProviders.filterIsInstance<BearerAuthProvider>().forEach { it.clearToken() }
    }

    private suspend fun guardar(sesion: SesionRespuesta) {
        almacen.guardar(sesion.accessToken, sesion.refreshToken)
        // Olvida los tokens que el cliente tenía en caché para usar los nuevos.
        api.authProviders.filterIsInstance<BearerAuthProvider>().forEach { it.clearToken() }
    }
}
