package mx.finanzasmart.app.compartido.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrescuraTest {
    private var ahora = 10_000L
    private val frescura = Frescura(minimoMs = 2_000, reloj = { ahora })

    @Test
    fun `sin cargas previas hay que cargar`() {
        assertTrue(frescura.vencida())
    }

    @Test
    fun `no repite una carga recien hecha`() {
        frescura.marcar()
        ahora += 500
        assertFalse(frescura.vencida())
    }

    @Test
    fun `al volver despues de un rato vuelve a cargar`() {
        frescura.marcar()
        ahora += 2_000
        assertTrue(frescura.vencida())
    }
}
