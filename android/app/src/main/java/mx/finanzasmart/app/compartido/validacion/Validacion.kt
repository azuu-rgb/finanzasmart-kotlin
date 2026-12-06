package mx.finanzasmart.app.compartido.validacion

/** Error de validación detectado en la app antes de llamar al API. Su mensaje se muestra tal cual. */
class ErrorValidacion(mensaje: String) : IllegalArgumentException(mensaje)

/** Lanza [ErrorValidacion] con [mensaje] si la condición no se cumple. */
fun regla(condicion: Boolean, mensaje: String) {
    if (!condicion) throw ErrorValidacion(mensaje)
}

object Reglas {
    val CORREO = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    /** Mismo criterio que el API: 8 a 72 caracteres con mayúscula, minúscula y número. */
    val PASSWORD = Regex("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,72}$")

    /** Acepta "1,250.50" o "1250.5"; null si no es un monto positivo con máximo 2 decimales. */
    fun monto(texto: String): Double? {
        val limpio = texto.replace(",", "").trim()
        if (!Regex("^\\d{1,12}(\\.\\d{1,2})?$").matches(limpio)) return null
        return limpio.toDouble().takeIf { it > 0 }
    }

    fun fecha(texto: String): java.time.LocalDate? = runCatching { java.time.LocalDate.parse(texto.trim()) }.getOrNull()
}
