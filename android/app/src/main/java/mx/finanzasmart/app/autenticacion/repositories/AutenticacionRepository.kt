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
import mx.finanzasmart.app.compartido.cache.CacheOffline
import mx.finanzasmart.app.compartido.cache.obtener
import mx.finanzasmart.app.compartido.red.RefreshPeticion
import mx.finanzasmart.app.compartido.red.leer
import mx.finanzasmart.app.compartido.sesion.AlmacenSesion

class AutenticacionRepository(
    private val api: HttpClient,
    private val almacen: AlmacenSesion,
    private val cache: CacheOffline,
) {

    suspend fun login(correo: String, password: String): SesionRespuesta =
        api.post("auth/login") { setBody(LoginPeticion(correo.trim(), password)) }.leer<SesionRespuesta>().also { guardar(it) }

    suspend fun registrar(peticion: RegistroPeticion): RegistroRespuesta =
        api.post("auth/registro") { setBody(peticion) }.leer()

    suspend fun verificar(correo: String, codigo: String): SesionRespuesta =
        api.post("auth/verificar") { setBody(VerificarPeticion(correo, codigo.trim())) }.leer<SesionRespuesta>().also { guardar(it) }

    suspend fun reenviarCodigo(correo: String) {
        api.post("auth/reenviar-codigo") { setBody(CorreoPeticion(correo)) }.leer<Map<String, String>>()
    }

    /** Con la caché, la app abre sin conexión con la última sesión conocida. */
    suspend fun contexto(): Contexto = cache.obtener("auth-yo") { api.get("auth/yo").leer() }

    suspend fun haySesionGuardada(): Boolean = almacen.refreshToken() != null

    suspend fun cerrarSesion() {
        val refresh = almacen.refreshToken()
        if (refresh != null) runCatching { api.post("auth/logout") { setBody(RefreshPeticion(refresh)) } }
        olvidarSesionLocal()
        api.authProviders.filterIsInstance<BearerAuthProvider>().forEach { it.clearToken() }
    }

    /** Borra tokens y datos en caché del dispositivo (cierre de sesión o refresh token vencido). */
    suspend fun olvidarSesionLocal() {
        almacen.limpiar()
        cache.limpiar()
    }

    private suspend fun guardar(sesion: SesionRespuesta) {
        almacen.guardar(sesion.accessToken, sesion.refreshToken)
        // Olvida los tokens que el cliente tenía en caché para usar los nuevos.
        api.authProviders.filterIsInstance<BearerAuthProvider>().forEach { it.clearToken() }
    }
}
