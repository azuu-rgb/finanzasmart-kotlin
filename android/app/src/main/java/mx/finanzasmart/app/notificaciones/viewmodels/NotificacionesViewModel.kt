package mx.finanzasmart.app.notificaciones.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.cargar
import mx.finanzasmart.app.notificaciones.entities.Notificacion
import mx.finanzasmart.app.notificaciones.entities.Notificaciones
import mx.finanzasmart.app.notificaciones.services.NotificacionesService

class NotificacionesViewModel(private val servicio: NotificacionesService) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<Notificaciones>>(EstadoCarga.Cargando)
        private set

    init {
        recargar()
    }

    fun recargar() {
        viewModelScope.launch { estado = cargar { servicio.bandeja() } }
    }

    fun marcarLeida(n: Notificacion) {
        val actual = (estado as? EstadoCarga.Listo)?.datos ?: return
        viewModelScope.launch {
            runCatching { servicio.marcarLeida(actual, n) }.onSuccess { estado = EstadoCarga.Listo(it) }
        }
    }
}
