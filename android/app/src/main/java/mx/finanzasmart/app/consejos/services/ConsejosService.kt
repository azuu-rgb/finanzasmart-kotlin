package mx.finanzasmart.app.consejos.services

import mx.finanzasmart.app.consejos.entities.RespuestaConsejos
import mx.finanzasmart.app.consejos.repositories.ConsejosRepository

/** Consejos de ahorro personalizados. El API los genera con Google Gemini a partir de los datos del espacio. */
class ConsejosService(private val repositorio: ConsejosRepository) {
    suspend fun delEspacio(espacioId: String): RespuestaConsejos = repositorio.obtener(espacioId)

    /** Texto que explica de dónde salen los consejos. */
    fun fuente(r: RespuestaConsejos): String {
        val base = if (r.origen == "IA") {
            "Generado con Google Gemini" + (r.modelo?.let { " ($it)" } ?: "")
        } else {
            "Generado con reglas a partir de tus datos"
        }
        return base + (r.aviso?.let { ". $it" } ?: "")
    }
}
