package mx.finanzasmart.app.consejos.repositories

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import mx.finanzasmart.app.compartido.red.leer
import mx.finanzasmart.app.consejos.entities.RespuestaConsejos

/** Consejos de ahorro personalizados generados por Gemini en el API. */
class ConsejosRepository(private val api: HttpClient) {
    suspend fun obtener(espacioId: String): RespuestaConsejos =
        api.get("consejos") { parameter("espacioId", espacioId) }.leer()
}
