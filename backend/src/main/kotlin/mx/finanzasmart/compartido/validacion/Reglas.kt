package mx.finanzasmart.compartido.validacion

import com.google.i18n.phonenumbers.PhoneNumberUtil
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.util.UUID

/** Reglas de formato compartidas por todas las funcionalidades. */
object Reglas {
    private val ZONA_MEXICO: ZoneId = ZoneId.of("America/Mexico_City")
    private val CORREO = Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""")
    private val FECHA = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val PERIODO = Regex("""^(?!0000)\d{4}-(0[1-9]|1[0-2])$""")
    const val MONTO_MAXIMO = 999_999_999_999.99

    /** Mínimo 8 caracteres con mayúscula, minúscula y número. */
    val PASSWORD = Regex("""^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,72}$""")

    fun hoyMexico(): LocalDate = LocalDate.now(ZONA_MEXICO)

    fun esUuid(valor: String?): Boolean = valor != null && runCatching { UUID.fromString(valor) }.isSuccess &&
        valor.length == 36

    fun esCorreo(valor: String?): Boolean = valor != null && valor.length <= 254 && CORREO.matches(valor)

    fun esFecha(valor: String?): Boolean = valor != null && FECHA.matches(valor) &&
        try { LocalDate.parse(valor); true } catch (_: DateTimeParseException) { false }

    fun esPeriodo(valor: String?): Boolean = valor != null && PERIODO.matches(valor)

    /** Monto positivo, con máximo dos decimales y dentro del límite de numeric(14,2). */
    fun esMontoValido(valor: Double?): Boolean {
        if (valor == null || !valor.isFinite() || valor <= 0 || valor > MONTO_MAXIMO) return false
        return BigDecimal.valueOf(valor).stripTrailingZeros().scale() <= 2
    }

    /** Teléfono en formato E.164 (+52...) o null si no es válido. Se asume México si no trae lada. */
    fun normalizarTelefono(telefono: String): String? = runCatching {
        val util = PhoneNumberUtil.getInstance()
        val numero = util.parse(telefono.trim(), "MX")
        if (util.isValidNumber(numero)) util.format(numero, PhoneNumberUtil.PhoneNumberFormat.E164) else null
    }.getOrNull()
}
