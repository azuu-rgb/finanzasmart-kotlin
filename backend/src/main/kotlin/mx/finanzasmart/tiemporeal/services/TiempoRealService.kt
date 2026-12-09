package mx.finanzasmart.tiemporeal.services

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.tiemporeal.entities.CambioEspacio

/**
 * Canal en memoria de cambios por espacio. Los servicios publican al confirmar la transacción y el
 * WebSocket /api/tiempo-real los reenvía a las apps que tienen abierto ese espacio. Basta con una sola
 * instancia del API (Render); con varias habría que pasar los avisos por RabbitMQ o LISTEN/NOTIFY.
 */
class TiempoRealService {
    private val cambios = MutableSharedFlow<CambioEspacio>(extraBufferCapacity = 256)

    /** Publica el cambio cuando la transacción de [db] se confirme (si falla, no se avisa nada). */
    fun publicar(db: Db, espacioId: String, tipo: String, usuarioId: String) {
        db.despuesDeConfirmar { cambios.tryEmit(CambioEspacio(espacioId, tipo, usuarioId)) }
    }

    fun publicar(espacioId: String, tipo: String, usuarioId: String) {
        cambios.tryEmit(CambioEspacio(espacioId, tipo, usuarioId))
    }

    fun de(espacios: Set<String>): Flow<CambioEspacio> = cambios.filter { it.espacioId in espacios }

    companion object {
        const val MOVIMIENTOS = "MOVIMIENTOS"
        const val PRESUPUESTOS = "PRESUPUESTOS"
        const val METAS = "METAS"
        const val FAMILIA = "FAMILIA"
    }
}
