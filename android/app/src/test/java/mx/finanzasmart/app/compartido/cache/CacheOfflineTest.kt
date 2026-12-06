package mx.finanzasmart.app.compartido.cache

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import mx.finanzasmart.app.compartido.red.ErrorApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class CacheOfflineTest {

    @Serializable
    data class Meta(val nombre: String, val ahorrado: Double)

    private class DaoEnMemoria : RespuestaCacheDao {
        val filas = mutableMapOf<String, RespuestaCache>()
        override suspend fun buscar(clave: String) = filas[clave]
        override suspend fun guardar(respuesta: RespuestaCache) { filas[respuesta.clave] = respuesta }
        override suspend fun borrarTodo() = filas.clear()
    }

    private val dao = DaoEnMemoria()
    private val cache = CacheOffline(dao, reloj = { 1_000L })

    @Test
    fun `con conexion devuelve la respuesta del API y la guarda`() = runTest {
        val metas = cache.obtener("metas:1") { listOf(Meta("Viaje", 500.0)) }

        assertEquals(listOf(Meta("Viaje", 500.0)), metas)
        assertTrue(dao.filas.getValue("metas:1").json.contains("Viaje"))
        assertEquals(1_000L, dao.filas.getValue("metas:1").guardadoEn)
    }

    @Test
    fun `sin conexion devuelve la ultima respuesta guardada`() = runTest {
        cache.obtener("metas:1") { listOf(Meta("Viaje", 500.0)) }

        val sinRed: List<Meta> = cache.obtener("metas:1") { throw UnknownHostException("sin red") }

        assertEquals(listOf(Meta("Viaje", 500.0)), sinRed)
    }

    @Test
    fun `sin conexion y sin datos guardados propaga el error original`() = runTest {
        val error = UnknownHostException("sin red")
        val lanzado = runCatching { cache.obtener<List<Meta>>("metas:2") { throw error } }.exceptionOrNull()
        assertSame(error, lanzado)
    }

    @Test
    fun `los errores del API no usan la cache`() = runTest {
        cache.obtener("metas:1") { listOf(Meta("Viaje", 500.0)) }
        val lanzado = runCatching {
            cache.obtener<List<Meta>>("metas:1") { throw ErrorApi(403, "SIN_PERMISO", "Sin permiso") }
        }.exceptionOrNull()
        assertTrue(lanzado is ErrorApi)
    }

    @Test
    fun `limpiar borra los datos guardados`() = runTest {
        cache.obtener("perfil") { Meta("x", 1.0) }
        cache.limpiar()
        assertTrue(dao.filas.isEmpty())
        assertThrows(UnknownHostException::class.java) {
            kotlinx.coroutines.runBlocking { cache.obtener<Meta>("perfil") { throw UnknownHostException() } }
        }
    }
}
