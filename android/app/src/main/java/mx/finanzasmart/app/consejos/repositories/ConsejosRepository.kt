package mx.finanzasmart.app.consejos.repositories

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import mx.finanzasmart.app.compartido.cache.CacheOffline
import mx.finanzasmart.app.compartido.cache.obtener
import mx.finanzasmart.app.compartido.red.leer
import mx.finanzasmart.app.consejos.entities.RespuestaConsejos

/** Consejos de ahorro personalizados generados por Gemini en el API. */
class ConsejosRepository(private val api: HttpClient, private val cache: CacheOffline) {
    suspend fun obtener(espacioId: String): RespuestaConsejos =
        cache.obtener("consejos:$espacioId") { api.get("consejos") { parameter("espacioId", espacioId) }.leer() }
}
