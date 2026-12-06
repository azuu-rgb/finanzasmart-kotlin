package mx.finanzasmart.app.compartido.ui

import java.text.NumberFormat
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

private val localeMx = Locale.forLanguageTag("es-MX")

fun dinero(monto: Double, moneda: String = "MXN"): String =
    NumberFormat.getCurrencyInstance(localeMx).apply {
        currency = runCatching { Currency.getInstance(moneda) }.getOrDefault(Currency.getInstance("MXN"))
    }.format(monto)

fun fechaCorta(iso: String): String = runCatching {
    val fecha = if (iso.length > 10) OffsetDateTime.parse(iso).toLocalDate() else LocalDate.parse(iso)
    fecha.format(DateTimeFormatter.ofPattern("d MMM yyyy", localeMx))
}.getOrDefault(iso)

fun periodoActual(): String = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"))

fun hoy(): String = LocalDate.now().toString()
