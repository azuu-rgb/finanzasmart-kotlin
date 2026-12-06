package mx.finanzasmart.app.compartido.ui

import mx.finanzasmart.app.compartido.red.mensajeUsuario

/** Estado genérico de una pantalla que carga datos remotos. */
sealed interface EstadoCarga<out T> {
    data object Cargando : EstadoCarga<Nothing>
    data class Listo<T>(val datos: T) : EstadoCarga<T>
    data class Error(val mensaje: String) : EstadoCarga<Nothing>
}

suspend fun <T> cargar(bloque: suspend () -> T): EstadoCarga<T> =
    try {
        EstadoCarga.Listo(bloque())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        EstadoCarga.Error(e.mensajeUsuario())
    }
