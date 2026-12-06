package mx.finanzasmart

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mx.finanzasmart.actividad.entities.EventoActividad
import mx.finanzasmart.actividad.repositories.ActividadEnMemoria
import mx.finanzasmart.actividad.services.ActividadService
import mx.finanzasmart.actividad.services.ColaEnMemoria
import mx.finanzasmart.actividad.services.ColaEventos
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ActividadTest {
    private val uuid = "3f2b9c1e-8a4d-4e6f-9b0a-1c2d3e4f5a6b"

    @Test
    fun `las rutas con ids se normalizan a una plantilla`() {
        assertEquals("/api/metas/{id}/aportes", ActividadService.plantilla("/api/metas/$uuid/aportes"))
        assertEquals("/api/movimientos", ActividadService.plantilla("/api/movimientos/"))
    }

    @Test
    fun `cada operacion conocida tiene accion y descripcion`() {
        assertEquals("MOVIMIENTO_CREADO" to "Registró un movimiento", ActividadService.describir("POST", "/api/movimientos"))
        assertEquals("APORTE_REGISTRADO", ActividadService.describir("POST", "/api/metas/$uuid/aportes")?.first)
        assertEquals("INVITACION_ACEPTADA", ActividadService.describir("POST", "/api/invitaciones/tok_ABC123/aceptar")?.first)
        assertNull(ActividadService.describir("POST", "/api/auth/login"))
        assertNull(ActividadService.describir("GET", "/api/movimientos"))
    }

    @Test
    fun `el evento pasa por la cola y queda guardado en el almacen`() = runBlocking {
        val almacen = ActividadEnMemoria()
        val ahora = Instant.parse("2026-12-06T18:00:00Z")
        val servicio = ActividadService(ColaEnMemoria(), almacen) { ahora }
        servicio.iniciar()

        val publicado = servicio.registrar("usuario-1", "DELETE", "/api/movimientos/$uuid", 200)
        assertNotNull(publicado)

        val guardados = withTimeout(5_000) {
            var lista = emptyList<EventoActividad>()
            while (lista.isEmpty()) { delay(20); lista = servicio.listar("usuario-1", 10).eventos }
            lista
        }
        assertEquals("MOVIMIENTO_ELIMINADO", guardados.single().accion)
        assertEquals("2026-12-06T18:00:00Z", guardados.single().fecha)
        assertEquals(emptyList(), servicio.listar("otro-usuario", 10).eventos)
        servicio.cerrar()
    }

    @Test
    fun `si la cola falla la peticion no se ve afectada`() {
        val colaCaida = object : ColaEventos {
            override val nombre = "caida"
            override fun publicar(evento: EventoActividad) = throw IllegalStateException("broker caído")
            override fun consumir(manejador: suspend (EventoActividad) -> Unit) {}
            override fun cerrar() {}
        }
        val servicio = ActividadService(colaCaida, ActividadEnMemoria())
        assertNotNull(servicio.registrar("usuario-1", "POST", "/api/metas", 201))
    }

    @Test
    fun `sin variables de entorno usa cola en memoria y bitacora deshabilitada`() = runBlocking {
        val servicio = ActividadService.crear(amqpUrl = null, mongodbUri = null, mongodbBaseDatos = "finanzasmart")
        val respuesta = servicio.listar("usuario-1", 10)
        assertEquals("memoria", respuesta.cola)
        assertEquals("deshabilitado", respuesta.almacen)
        servicio.cerrar()
    }
}
