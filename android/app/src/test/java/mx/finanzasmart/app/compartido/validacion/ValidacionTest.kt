package mx.finanzasmart.app.compartido.validacion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ValidacionTest {

    @Test
    fun `monto acepta separador de miles y hasta dos decimales`() {
        assertEquals(1250.5, Reglas.monto("1,250.50")!!, 0.0)
        assertEquals(1250.5, Reglas.monto(" 1250.5 ")!!, 0.0)
        assertEquals(10.0, Reglas.monto("10")!!, 0.0)
    }

    @Test
    fun `monto rechaza cero, negativos, letras y mas de dos decimales`() {
        assertNull(Reglas.monto("0"))
        assertNull(Reglas.monto("-5"))
        assertNull(Reglas.monto("abc"))
        assertNull(Reglas.monto("10.123"))
        assertNull(Reglas.monto(""))
    }

    @Test
    fun `correo valida el formato basico`() {
        assertTrue(Reglas.CORREO.matches("ana@correo.com"))
        assertFalse(Reglas.CORREO.matches("ana@correo"))
        assertFalse(Reglas.CORREO.matches("ana correo.com"))
    }

    @Test
    fun `password exige mayuscula, minuscula, numero y 8 caracteres`() {
        assertTrue(Reglas.PASSWORD.matches("Segura123"))
        assertFalse(Reglas.PASSWORD.matches("segura123"))
        assertFalse(Reglas.PASSWORD.matches("SEGURA123"))
        assertFalse(Reglas.PASSWORD.matches("Segura"))
    }

    @Test
    fun `fecha usa el formato ISO`() {
        assertEquals(LocalDate.of(2026, 12, 6), Reglas.fecha("2026-12-06"))
        assertNull(Reglas.fecha("06/12/2026"))
    }

    @Test
    fun `regla lanza ErrorValidacion con el mensaje indicado`() {
        val error = assertThrows(ErrorValidacion::class.java) { regla(false, "El monto es obligatorio") }
        assertEquals("El monto es obligatorio", error.message)
        regla(true, "no se lanza")
    }
}
