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
import mx.finanzasmart.app.notificaciones.repositories.NotificacionesRepository

class NotificacionesViewModel(private val repositorio: NotificacionesRepository) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<Notificaciones>>(EstadoCarga.Cargando)
        private set

    init {
        recargar()
    }

    fun recargar() {
        viewModelScope.launch { estado = cargar { repositorio.listar() } }
    }

    fun marcarLeida(n: Notificacion) {
        if (n.leida) return
        viewModelScope.launch {
            runCatching { repositorio.marcarLeida(n.id) }.onSuccess {
                val actual = (estado as? EstadoCarga.Listo)?.datos ?: return@onSuccess
                estado = EstadoCarga.Listo(
                    actual.copy(
                        items = actual.items.map { if (it.id == n.id) it.copy(leida = true) else it },
                        noLeidas = (actual.noLeidas - 1).coerceAtLeast(0),
                    ),
                )
            }
        }
    }
}
