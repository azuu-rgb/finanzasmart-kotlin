package mx.finanzasmart.analisis.services

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import mx.finanzasmart.analisis.entities.GastoMes
import mx.finanzasmart.analisis.entities.MesProyectado
import mx.finanzasmart.analisis.entities.Proyeccion
import mx.finanzasmart.analisis.entities.RecomendacionDescartada
import mx.finanzasmart.analisis.entities.Recomendaciones
import mx.finanzasmart.analisis.repositories.AnalisisRepository
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.errores.validar
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.espacios.services.EspaciosService
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.round

private const val DIAS_HISTORIAL = 30

private fun redondear(v: Double) = round(v * 100) / 100

class AnalisisService(private val repo: AnalisisRepository, private val espacios: EspaciosService) {

    private suspend fun diasDeHistorial(espacioId: String, soloPropios: Boolean, usuarioId: String, hoy: LocalDate): Long {
        val primera = repo.primeraFechaGasto(espacioId, soloPropios, usuarioId) ?: return 0
        return maxOf(0, ChronoUnit.DAYS.between(LocalDate.parse(primera), hoy))
    }

    /** Proyección del gasto de los próximos meses con el promedio de hasta 3 meses de historial. */
    suspend fun proyeccion(usuarioId: String, espacioId: String?, meses: String?): Proyeccion {
        val numMeses = meses?.toIntOrNull()
        validar { regla(meses == null || (numMeses != null && numMeses in 1..12), "meses debe estar entre 1 y 12") }
        val espacio = espacios.exigirAcceso(usuarioId, espacioId)
        val hoy = Reglas.hoyMexico()
        val dias = diasDeHistorial(espacio.id, espacio.soloPropios, usuarioId, hoy)
        if (dias < DIAS_HISTORIAL) {
            val faltan = (DIAS_HISTORIAL - dias).toInt()
            return Proyeccion(false, faltan, "Necesitas al menos $DIAS_HISTORIAL días de historial; te faltan $faltan.")
        }
        val mesesBase = (dias / 30).toInt().coerceIn(1, 3)
        val inicio = hoy.withDayOfMonth(1).minusMonths((mesesBase - 1).toLong())
        val filas = repo.gastoPorMes(espacio.id, inicio.toString(), hoy.toString(), espacio.soloPropios, usuarioId)
        val promedio = redondear(filas.sumOf { it.second } / mesesBase)
        val proyeccion = (1..(numMeses ?: 3)).map {
            MesProyectado(hoy.withDayOfMonth(1).plusMonths(it.toLong()).toString().substring(0, 7), promedio)
        }
        val plural = if (mesesBase == 1) "" else "es"
        return Proyeccion(
            disponible = true,
            promedioMensual = promedio,
            historico = filas.map { GastoMes(it.first, it.second) },
            proyeccion = proyeccion,
            resumen = "Con base en tu promedio de los últimos $mesesBase mes$plural, se proyecta un gasto de " +
                "${String.format(Locale.ROOT, "%.2f", promedio)} al mes.",
        )
    }

    /** Recomendaciones por reglas: categorías cuyo gasto subió 20 % o más frente a los 30 días anteriores. */
    suspend fun recomendaciones(usuarioId: String, espacioId: String?): Recomendaciones {
        val espacio = espacios.exigirAcceso(usuarioId, espacioId)
        val hoy = Reglas.hoyMexico()
        val dias = diasDeHistorial(espacio.id, espacio.soloPropios, usuarioId, hoy)
        if (dias < DIAS_HISTORIAL) {
            val faltan = (DIAS_HISTORIAL - dias).toInt()
            return Recomendaciones(false, faltan, "Necesitas al menos $DIAS_HISTORIAL días de movimientos; te faltan $faltan.")
        }
        val actuales = repo.gastoPorCategoria(
            espacio.id, hoy.minusDays(29).toString(), hoy.toString(), espacio.soloPropios, usuarioId,
        )
        val anteriores = repo.gastoPorCategoria(
            espacio.id, hoy.minusDays(59).toString(), hoy.minusDays(30).toString(), espacio.soloPropios, usuarioId,
        ).associate { it.first to it.third }

        for ((categoriaId, nombre, actual) in actuales) {
            if (categoriaId == null) continue
            val anterior = anteriores[categoriaId] ?: 0.0
            if (anterior <= 0 || actual <= anterior) continue
            val variacion = redondear((actual - anterior) / anterior * 100)
            // Solo una recomendación por categoría cada 30 días (antes era una sola para siempre).
            if (variacion < 20 || repo.existeRecomendacionCategoria(espacio.id, categoriaId)) continue
            val categoria = nombre ?: "Sin categoría"
            val evidencia = buildJsonObject {
                put("categoriaId", categoriaId)
                put("categoria", categoria)
                put("actual", actual)
                put("anterior", anterior)
                put("variacionPct", variacion)
            }
            val pct = java.math.BigDecimal.valueOf(variacion).stripTrailingZeros().toPlainString()
            repo.crearRecomendacion(
                espacio.id, if (variacion >= 50) "CRITICA" else "AVISO", "Reduce un 10 % tu gasto en $categoria",
                "Tu gasto en $categoria subió $pct % respecto a los 30 días anteriores.", evidencia.toString(),
            )
        }
        repo.marcarVistas(espacio.id)
        return Recomendaciones(true, recomendaciones = repo.listarRecomendaciones(espacio.id))
    }

    suspend fun descartar(usuarioId: String, id: String): RecomendacionDescartada {
        fun noEncontrada() = ErrorNegocio(HttpStatusCode.NotFound, "RECOMENDACION_NO_ENCONTRADA", "No encontramos la recomendación")
        if (!Reglas.esUuid(id)) throw noEncontrada()
        val espacioId = repo.espacioDeRecomendacion(id) ?: throw noEncontrada()
        try {
            espacios.exigirAcceso(usuarioId, espacioId)
        } catch (e: ErrorNegocio) {
            throw noEncontrada()
        }
        repo.descartar(id)
        return RecomendacionDescartada(id, true)
    }
}
