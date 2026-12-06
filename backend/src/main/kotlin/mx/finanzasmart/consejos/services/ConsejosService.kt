package mx.finanzasmart.consejos.services

import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.consejos.entities.RespuestaConsejos
import mx.finanzasmart.consejos.repositories.ConsejosRepository
import mx.finanzasmart.espacios.services.EspaciosService
import org.slf4j.LoggerFactory
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/** Tras un fallo de Gemini (p. ej. límite del nivel gratuito) no se reintenta para ese espacio durante 10 min. */
private const val ESPERA_TRAS_FALLO_MS = 10 * 60 * 1000L

class ConsejosService(
    private val bd: BaseDatos,
    private val repo: ConsejosRepository,
    private val espacios: EspaciosService,
    private val ia: GeneradorConsejos,
) {
    private val log = LoggerFactory.getLogger("Consejos")
    private val fallas = ConcurrentHashMap<String, Long>()

    suspend fun consejos(usuarioId: String, espacioId: String?): RespuestaConsejos {
        val espacio = espacios.exigirAcceso(usuarioId, espacioId)
        val hoy = Reglas.hoyMexico().toString()
        val datos = repo.datos(espacio.id, espacio.monedaCodigo, hoy, espacio.soloPropios, usuarioId)
        if (datos.meses.all { it.ingresos == 0.0 && it.gastos == 0.0 }) {
            return RespuestaConsejos(false, "Registra tus ingresos y gastos para recibir consejos de ahorro.")
        }
        fun reglas(aviso: String? = null) = RespuestaConsejos(
            disponible = true, origen = "REGLAS", generadoEn = Instant.now().toString(), consejos = ReglasConsejos.generar(datos), aviso = aviso,
        )
        if (!ia.disponible()) return reglas()

        val dueno = if (espacio.soloPropios) usuarioId else null
        repo.consejosDelDia(espacio.id, dueno, hoy)?.let {
            return RespuestaConsejos(true, origen = "IA", modelo = it.modelo, generadoEn = it.generadoEn.toInstant().toString(), consejos = it.consejos)
        }

        val clave = "${espacio.id}:${dueno ?: "todos"}"
        val ultimaFalla = fallas[clave]
        if (ultimaFalla != null && System.currentTimeMillis() - ultimaFalla < ESPERA_TRAS_FALLO_MS) {
            return reglas("Por ahora te mostramos consejos básicos; intenta más tarde para recibir consejos con IA.")
        }
        return try {
            val consejos = ia.generar(datos)
            bd.tx(usuarioId) { db -> repo.guardar(db, espacio.id, dueno, hoy, ia.modelo, consejos) }
            fallas.remove(clave)
            RespuestaConsejos(true, origen = "IA", modelo = ia.modelo, generadoEn = Instant.now().toString(), consejos = consejos)
        } catch (e: Exception) {
            fallas[clave] = System.currentTimeMillis()
            log.warn("No se pudieron generar consejos con IA: {}", e.message)
            reglas("No pudimos generar consejos con IA en este momento; te mostramos consejos básicos.")
        }
    }
}
