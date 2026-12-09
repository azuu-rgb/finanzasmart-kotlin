package mx.finanzasmart.tiemporeal.entities

import kotlinx.serialization.Serializable

/** Aviso que reciben las apps conectadas: algo cambió en un espacio y conviene recargar. */
@Serializable
data class CambioEspacio(
    val espacioId: String,
    /** MOVIMIENTOS, PRESUPUESTOS, METAS o FAMILIA. */
    val tipo: String,
    /** Quién hizo el cambio: su propia app ya recargó y puede ignorar el aviso. */
    val usuarioId: String,
)
