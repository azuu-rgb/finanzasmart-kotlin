package mx.finanzasmart.consejos.entities

import kotlinx.serialization.Serializable

/** Resumen financiero que se envía al modelo. Solo totales: sin nombres de personas ni correos. */
@Serializable
data class DatosFinancieros(
    val moneda: String,
    /** Hoy en America/Mexico_City (YYYY-MM-DD). */
    val hoy: String,
    /** ESPACIO = todos los movimientos; SOLO_PROPIOS = solo los de la persona (EDITOR en familia). */
    val alcance: String,
    /** Últimos 3 meses, del más antiguo al actual (el actual va incompleto). */
    val meses: List<MesFinanciero>,
    val gastoPorCategoria: List<GastoCategoria>,
    val presupuestos: List<PresupuestoResumen>,
    val metas: List<MetaResumen>,
)

@Serializable
data class MesFinanciero(val mes: String, val ingresos: Double, val gastos: Double)

@Serializable
data class GastoCategoria(val categoria: String, val mesActual: Double, val promedioMesesAnteriores: Double)

@Serializable
data class PresupuestoResumen(val categoria: String, val limite: Double, val gastado: Double, val porcentajeConsumo: Double, val umbral: Int)

@Serializable
data class MetaResumen(val nombre: String, val objetivo: Double, val aportado: Double, val fechaLimite: String? = null)

@Serializable
data class Consejo(
    val titulo: String,
    val mensaje: String,
    val categoria: String? = null,
    /** Ahorro mensual estimado en la moneda del espacio, si aplica. */
    val ahorroMensualEstimado: Double? = null,
)

@Serializable
data class RespuestaConsejos(
    val disponible: Boolean,
    val mensaje: String? = null,
    /** IA (Gemini) o REGLAS (respaldo sin IA). */
    val origen: String? = null,
    val modelo: String? = null,
    val generadoEn: String? = null,
    val consejos: List<Consejo> = emptyList(),
    val aviso: String? = null,
)

const val MAX_CONSEJOS = 5
