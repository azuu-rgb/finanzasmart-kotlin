package mx.finanzasmart.consejos.services

import mx.finanzasmart.consejos.entities.Consejo
import mx.finanzasmart.consejos.entities.DatosFinancieros
import mx.finanzasmart.consejos.entities.MesFinanciero
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.round

/**
 * Consejos calculados sin IA a partir de los mismos datos. Se usan cuando no hay clave de Gemini
 * o cuando el modelo falla, para que la pantalla siempre tenga algo útil.
 */
object ReglasConsejos {
    fun generar(datos: DatosFinancieros): List<Consejo> {
        val formato = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).apply {
            runCatching { currency = Currency.getInstance(datos.moneda) }
            maximumFractionDigits = 2
        }
        fun dinero(v: Double) = formato.format(v)
        fun redondo(v: Double) = round(v * 100) / 100
        val consejos = mutableListOf<Consejo>()
        val mesActual = datos.meses.lastOrNull() ?: MesFinanciero(datos.hoy.take(7), 0.0, 0.0)

        // 1. La categoría con más gasto: recortar 10 %.
        val mayor = datos.gastoPorCategoria
            .map { it to if (it.mesActual > 0) it.mesActual else it.promedioMesesAnteriores }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
        if (mayor != null) {
            val (c, base) = mayor
            val ahorro = redondo(base * 0.1)
            consejos += Consejo(
                "Recorta 10 % en ${c.categoria}",
                "${c.categoria} es tu mayor gasto (${dinero(base)} ${if (c.mesActual > 0) "este mes" else "al mes"}). " +
                    "Si lo reduces 10 %, ahorrarías ${dinero(ahorro)} al mes.",
                c.categoria, ahorro,
            )
        }

        // 2. Una categoría que subió 20 % o más frente al promedio de los meses anteriores.
        val subio = datos.gastoPorCategoria
            .filter { it.promedioMesesAnteriores > 0 && it.mesActual >= it.promedioMesesAnteriores * 1.2 && it.categoria != mayor?.first?.categoria }
            .maxByOrNull { it.mesActual - it.promedioMesesAnteriores }
        if (subio != null) {
            val diferencia = redondo(subio.mesActual - subio.promedioMesesAnteriores)
            val porcentaje = round((subio.mesActual / subio.promedioMesesAnteriores - 1) * 100).toInt()
            consejos += Consejo(
                "Tu gasto en ${subio.categoria} subió $porcentaje %",
                "Este mes llevas ${dinero(subio.mesActual)} en ${subio.categoria}, contra un promedio de " +
                    "${dinero(subio.promedioMesesAnteriores)}. Volver a tu promedio te ahorraría ${dinero(diferencia)}.",
                subio.categoria, diferencia,
            )
        }

        // 3. Presupuestos que llegaron a su umbral o se pasaron.
        val enRiesgo = datos.presupuestos.filter { it.porcentajeConsumo >= it.umbral }.maxByOrNull { it.porcentajeConsumo }
        if (enRiesgo != null) {
            consejos += if (enRiesgo.gastado > enRiesgo.limite) {
                Consejo(
                    "Te pasaste del presupuesto de ${enRiesgo.categoria}",
                    "Llevas ${dinero(enRiesgo.gastado)} de ${dinero(enRiesgo.limite)} (${enRiesgo.porcentajeConsumo} %). " +
                        "Evita nuevos gastos en ${enRiesgo.categoria} lo que resta del mes.",
                    enRiesgo.categoria,
                )
            } else {
                Consejo(
                    "Cuida tu presupuesto de ${enRiesgo.categoria}",
                    "Ya usaste el ${enRiesgo.porcentajeConsumo} % y te quedan ${dinero(enRiesgo.limite - enRiesgo.gastado)} para el resto del mes.",
                    enRiesgo.categoria,
                )
            }
        }

        // 4. Balance del mes: apartar lo que sobra para una meta, o avisar si se gasta de más.
        val balance = redondo(mesActual.ingresos - mesActual.gastos)
        val meta = datos.metas.firstOrNull { it.objetivo > it.aportado }
        if (balance > 0 && meta != null) {
            val apartar = redondo(balance / 2)
            val meses = maxOf(1, ceil((meta.objetivo - meta.aportado) / apartar).toInt())
            consejos += Consejo(
                "Aparta dinero para «${meta.nombre}»",
                "Este mes te sobran ${dinero(balance)}. Si apartas la mitad (${dinero(apartar)}) cada mes, completarías tu meta en " +
                    "$meses ${if (meses == 1) "mes" else "meses"}.",
                null, apartar,
            )
        } else if (balance < 0) {
            consejos += Consejo(
                "Este mes gastas más de lo que ingresas",
                "Tus gastos superan a tus ingresos por ${dinero(-balance)}. Revisa los gastos que puedas posponer para cerrar el mes en equilibrio.",
            )
        }
        return consejos.take(4)
    }
}
