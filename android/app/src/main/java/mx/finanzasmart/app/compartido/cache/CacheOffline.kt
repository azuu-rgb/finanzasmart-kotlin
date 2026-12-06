package mx.finanzasmart.app.compartido.cache

import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
import mx.finanzasmart.app.compartido.red.JsonApi
import java.io.IOException

/**
 * Estrategia "red primero, caché como respaldo":
 * - Con conexión se consulta el API como siempre y la respuesta se guarda en Room.
 * - Si no hay conexión (o el servidor no responde) se devuelve la última respuesta guardada.
 * - Los errores del API (400, 401, 404...) no usan la caché: se propagan igual que antes.
 */
class CacheOffline(
    private val dao: RespuestaCacheDao,
    private val reloj: () -> Long = System::currentTimeMillis,
) {
    suspend fun <T> obtener(clave: String, serializador: KSerializer<T>, remoto: suspend () -> T): T {
        val resultado = try {
            remoto()
        } catch (e: IOException) {
            val guardado = runCatching { dao.buscar(clave) }.getOrNull() ?: throw e
            return runCatching { JsonApi.decodeFromString(serializador, guardado.json) }.getOrElse { throw e }
        }
        runCatching { dao.guardar(RespuestaCache(clave, JsonApi.encodeToString(serializador, resultado), reloj())) }
        return resultado
    }

    /** Se llama al cerrar sesión para no dejar datos financieros de la cuenta en el dispositivo. */
    suspend fun limpiar() {
        runCatching { dao.borrarTodo() }
    }
}

/** Atajo: `cache.obtener("metas:$id") { api.get(...).leer() }`. */
suspend inline fun <reified T> CacheOffline.obtener(clave: String, noinline remoto: suspend () -> T): T =
    obtener(clave, serializer<T>(), remoto)
