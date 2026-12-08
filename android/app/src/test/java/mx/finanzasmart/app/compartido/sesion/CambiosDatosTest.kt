package mx.finanzasmart.app.compartido.sesion

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CambiosDatosTest {

    @Test
    fun `avisa a quien escucha el espacio familiar cuando se registra un movimiento ahi`() = runTest(UnconfinedTestDispatcher()) {
        val cambios = CambiosDatos()
        var recargasFamilia = 0
        var recargasPersonal = 0
        cambios.del("familia").onEach { recargasFamilia++ }.launchIn(backgroundScope)
        cambios.del("personal").onEach { recargasPersonal++ }.launchIn(backgroundScope)

        cambios.notificar("familia", origen = "movimientos")

        assertEquals(1, recargasFamilia)
        assertEquals(0, recargasPersonal)
    }

    @Test
    fun `no avisa a quien hizo el cambio para no recargar dos veces`() = runTest(UnconfinedTestDispatcher()) {
        val cambios = CambiosDatos()
        val presupuestos = Any()
        var recargas = 0
        cambios.del("familia", excepto = presupuestos).onEach { recargas++ }.launchIn(backgroundScope)

        cambios.notificar("familia", origen = presupuestos)
        cambios.notificar("familia", origen = "movimientos")

        assertEquals(1, recargas)
    }
}
