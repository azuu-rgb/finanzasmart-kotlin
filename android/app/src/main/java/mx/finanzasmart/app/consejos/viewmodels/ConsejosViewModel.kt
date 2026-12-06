package mx.finanzasmart.app.consejos.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.cargar
import mx.finanzasmart.app.consejos.entities.RespuestaConsejos
import mx.finanzasmart.app.consejos.services.ConsejosService

class ConsejosViewModel(private val servicio: ConsejosService, private val espacioId: String) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<RespuestaConsejos>>(EstadoCarga.Cargando)
        private set

    fun fuente(r: RespuestaConsejos): String = servicio.fuente(r)

    init {
        recargar()
    }

    fun recargar() {
        estado = EstadoCarga.Cargando
        viewModelScope.launch { estado = cargar { servicio.delEspacio(espacioId) } }
    }
}
