package mx.finanzasmart.app.compartido.sesion

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/**
 * Avisa a las pantallas que los datos de un espacio cambiaron (un movimiento, un presupuesto o un aporte)
 * para que vuelvan a consultar el API. Sin esto, cada ViewModel solo cargaba al crearse y los paneles
 * de análisis y de familia mostraban cifras viejas hasta reiniciar la app.
 */
class CambiosDatos {
    /** Un cambio en un espacio; [origen] es quien lo hizo, para que no se recargue dos veces. */
    data class Cambio(val espacioId: String, val origen: Any)

    private val _cambios = MutableSharedFlow<Cambio>(extraBufferCapacity = 16)
    val cambios: SharedFlow<Cambio> = _cambios.asSharedFlow()

    fun notificar(espacioId: String, origen: Any) {
        _cambios.tryEmit(Cambio(espacioId, origen))
    }

    /** Cambios del espacio indicado hechos por alguien distinto de [excepto]. */
    fun del(espacioId: String, excepto: Any? = null): Flow<Unit> =
        cambios.filter { it.espacioId == espacioId && it.origen !== excepto }.map { }
}
