package mx.finanzasmart.app.notificaciones.repositories

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.patch
import mx.finanzasmart.app.compartido.cache.CacheOffline
import mx.finanzasmart.app.compartido.cache.obtener
import mx.finanzasmart.app.compartido.red.exigirExito
import mx.finanzasmart.app.compartido.red.leer
import mx.finanzasmart.app.notificaciones.entities.Notificaciones

class NotificacionesRepository(private val api: HttpClient, private val cache: CacheOffline) {
    suspend fun listar(): Notificaciones = cache.obtener("notificaciones") { api.get("notificaciones").leer() }

    suspend fun marcarLeida(id: String): Unit = api.patch("notificaciones/$id/leida").exigirExito()
}
