package mx.finanzasmart

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import mx.finanzasmart.tiemporeal.services.TiempoRealService
import kotlin.test.Test
import kotlin.test.assertEquals

class TiempoRealTest {
    @Test
    fun `solo llegan los cambios de los espacios pedidos`() = runBlocking {
        val servicio = TiempoRealService()
        val recibido = async { withTimeout(2_000) { servicio.de(setOf("B")).first() } }
        yield()
        servicio.publicar("A", TiempoRealService.METAS, "u1")
        servicio.publicar("B", TiempoRealService.MOVIMIENTOS, "u2")
        val cambio = recibido.await()
        assertEquals("B", cambio.espacioId)
        assertEquals(TiempoRealService.MOVIMIENTOS, cambio.tipo)
        assertEquals("u2", cambio.usuarioId)
    }
}
