package mx.finanzasmart.app.compartido.red

import org.junit.Assert.assertEquals
import org.junit.Test

class CanalTiempoRealTest {
    @Test
    fun `la url del api se convierte en la del websocket`() {
        assertEquals("wss://finanzasmart.onrender.com/api/tiempo-real", CanalTiempoReal.urlTiempoReal("https://finanzasmart.onrender.com/api/"))
        assertEquals("ws://10.0.2.2:8080/api/tiempo-real", CanalTiempoReal.urlTiempoReal("http://10.0.2.2:8080/api/"))
    }
}
