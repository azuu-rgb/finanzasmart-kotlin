package mx.finanzasmart

import mx.finanzasmart.compartido.seguridad.Contrasenas
import mx.finanzasmart.compartido.seguridad.Criptografia
import mx.finanzasmart.compartido.validacion.Reglas
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReglasTest {
    @Test
    fun `montos con mas de dos decimales o fuera de rango no son validos`() {
        assertTrue(Reglas.esMontoValido(10.5))
        assertTrue(Reglas.esMontoValido(0.01))
        assertFalse(Reglas.esMontoValido(10.555))
        assertFalse(Reglas.esMontoValido(0.0))
        assertFalse(Reglas.esMontoValido(-3.0))
        assertFalse(Reglas.esMontoValido(1e13))
    }

    @Test
    fun `telefono se normaliza a E164 asumiendo Mexico`() {
        assertEquals("+528711234567", Reglas.normalizarTelefono("871 123 4567"))
        assertEquals("+528711234567", Reglas.normalizarTelefono("+52 871 123 4567"))
        assertNull(Reglas.normalizarTelefono("123"))
    }

    @Test
    fun `fechas y periodos`() {
        assertTrue(Reglas.esFecha("2026-02-28"))
        assertFalse(Reglas.esFecha("2026-02-30"))
        assertTrue(Reglas.esPeriodo("2026-12"))
        assertFalse(Reglas.esPeriodo("2026-13"))
    }

    @Test
    fun `codigo de familia se normaliza`() {
        assertEquals("FAM-ABCD-2345", Criptografia.normalizarCodigoFamilia(" fam abcd2345 "))
        assertTrue(Regex("^FAM-[A-Z0-9]{4}-[A-Z0-9]{4}$").matches(Criptografia.codigoFamilia()))
    }

    @Test
    fun `hash de codigo depende del usuario`() {
        val a = Criptografia.hashCodigo("pimienta", "u1", "abcd2345")
        assertEquals(a, Criptografia.hashCodigo("pimienta", "u1", "ABCD 2345"))
        assertNotEquals(a, Criptografia.hashCodigo("pimienta", "u2", "ABCD2345"))
    }

    @Test
    fun `argon2 verifica hashes generados por la version anterior`() {
        val c = Contrasenas()
        val anterior = "\$argon2id\$v=19\$m=19456,t=2,p=1\$vsZ9FRkUjI1v2aqNWVeT1g\$sZqRvC7fhDtiiNyNtBTUdCxvPgXoH0ab6qef9rWlG28"
        assertTrue(c.verificar(anterior, "Compat123"))
        assertFalse(c.verificar(anterior, "Otra123"))
        assertTrue(c.verificar(c.hash("Nueva123"), "Nueva123"))
    }
}
