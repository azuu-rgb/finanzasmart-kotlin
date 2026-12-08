package mx.finanzasmart.app.metas.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import mx.finanzasmart.app.compartido.red.mensajeUsuario
import mx.finanzasmart.app.compartido.sesion.CambiosDatos
import mx.finanzasmart.app.compartido.ui.Frescura
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.cargar
import mx.finanzasmart.app.metas.entities.Meta
import mx.finanzasmart.app.metas.services.MetasService
import java.time.LocalDate

sealed interface DialogoMeta {
    data class Nueva(val nombre: String = "", val monto: String = "", val fecha: String = LocalDate.now().plusMonths(6).toString()) : DialogoMeta
    data class Aportar(val meta: Meta, val monto: String = "", val nota: String = "") : DialogoMeta
}

class MetasViewModel(
    private val servicio: MetasService,
    private val espacioId: String,
    private val cambios: CambiosDatos,
) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<List<Meta>>>(EstadoCarga.Cargando)
        private set
    var dialogo by mutableStateOf<DialogoMeta?>(null)
        private set
    var enviando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var aviso by mutableStateOf<String?>(null)

    // Debe declararse antes de init: recargar() la usa al crear el ViewModel.
    private val frescura = Frescura()

    init {
        recargar()
        // Cambios hechos desde otra pantalla o por otro integrante (aviso en tiempo real).
        viewModelScope.launch { cambios.del(espacioId, excepto = this@MetasViewModel).collect { recargar() } }
    }

    fun recargar() {
        frescura.marcar()
        viewModelScope.launch { estado = cargar { servicio.listar(espacioId) } }
    }

    /** Al volver a la pantalla: recarga salvo que se acabe de cargar. */
    fun refrescar() {
        if (frescura.vencida()) recargar()
    }

    fun abrir(d: DialogoMeta?) {
        error = null
        dialogo = d
    }

    fun guardar() {
        when (val d = dialogo) {
            is DialogoMeta.Nueva -> enviar { servicio.crear(espacioId, d.nombre, d.monto, d.fecha) }
            is DialogoMeta.Aportar -> enviar { servicio.aportar(d.meta, d.monto, d.nota) }
            null -> Unit
        }
    }

    fun editarDialogo(d: DialogoMeta) {
        dialogo = d
    }

    private fun enviar(accion: suspend () -> String) {
        if (enviando) return
        enviando = true
        error = null
        viewModelScope.launch {
            try {
                aviso = accion()
                dialogo = null
                cambios.notificar(espacioId, this@MetasViewModel)
                recargar()
            } catch (e: Exception) {
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }
}
