package mx.finanzasmart

import kotlinx.serialization.json.Json
import mx.finanzasmart.consejos.entities.DatosFinancieros
import mx.finanzasmart.consejos.entities.GastoCategoria
import mx.finanzasmart.consejos.entities.MesFinanciero
import mx.finanzasmart.consejos.entities.MetaResumen
import mx.finanzasmart.consejos.entities.PresupuestoResumen
import mx.finanzasmart.consejos.services.GeminiCliente
import mx.finanzasmart.consejos.services.ReglasConsejos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ConsejosTest {
    private val datos = DatosFinancieros(
        moneda = "MXN", hoy = "2026-12-06", alcance = "ESPACIO",
        meses = listOf(MesFinanciero("2026-10", 10000.0, 8000.0), MesFinanciero("2026-11", 10000.0, 9000.0), MesFinanciero("2026-12", 10000.0, 4000.0)),
        gastoPorCategoria = listOf(GastoCategoria("Alimentación", 3000.0, 2500.0), GastoCategoria("Entretenimiento", 900.0, 500.0)),
        presupuestos = listOf(PresupuestoResumen("Alimentación", 3200.0, 3000.0, 93.75, 90)),
        metas = listOf(MetaResumen("Viaje", 20000.0, 5000.0, "2027-06-01")),
    )

    @Test
    fun `reglas generan consejos con montos reales`() {
        val consejos = ReglasConsejos.generar(datos)
        assertEquals("Recorta 10 % en Alimentación", consejos[0].titulo)
        assertEquals(300.0, consejos[0].ahorroMensualEstimado)
        assertTrue(consejos.any { it.titulo.contains("Entretenimiento subió 80 %") })
        assertTrue(consejos.any { it.titulo.contains("«Viaje»") })
        assertTrue(consejos.size <= 4)
    }

    @Test
    fun `interpreta la respuesta de Gemini y descarta elementos mal formados`() {
        val respuesta = Json.parseToJsonElement(
            """{"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":"```json\n{\"consejos\":[{\"titulo\":\"Cocina en casa\",\"mensaje\":\"Ahorra 500\",\"categoria\":\"Alimentación\",\"ahorroMensualEstimado\":500.456},{\"titulo\":\"\"}]}\n```"}]}}]}""",
        )
        val consejos = GeminiCliente.interpretar(respuesta)
        assertEquals(1, consejos.size)
        assertEquals(500.46, consejos[0].ahorroMensualEstimado)
    }

    @Test
    fun `respuesta bloqueada lanza error`() {
        assertFailsWith<IllegalStateException> {
            GeminiCliente.interpretar(Json.parseToJsonElement("""{"promptFeedback":{"blockReason":"SAFETY"}}"""))
        }
    }
}
