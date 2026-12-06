package mx.finanzasmart.app.consejos.entities

import kotlinx.serialization.Serializable

@Serializable
data class Consejo(
    val titulo: String,
    val mensaje: String,
    val categoria: String? = null,
    val ahorroMensualEstimado: Double? = null,
)

@Serializable
data class RespuestaConsejos(
    val disponible: Boolean,
    val mensaje: String? = null,
    /** IA (Gemini) o REGLAS */
    val origen: String? = null,
    val modelo: String? = null,
    val generadoEn: String? = null,
    val consejos: List<Consejo> = emptyList(),
    val aviso: String? = null,
)
