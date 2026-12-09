package mx.finanzasmart.app.analisis.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import mx.finanzasmart.app.analisis.entities.ArchivoCsv
import mx.finanzasmart.app.analisis.entities.PanelAnalisis
import mx.finanzasmart.app.analisis.entities.Recomendacion
import mx.finanzasmart.app.analisis.services.AnalisisService
import mx.finanzasmart.app.compartido.red.mensajeUsuario
import mx.finanzasmart.app.compartido.sesion.CambiosDatos
import mx.finanzasmart.app.compartido.ui.Frescura
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.cargar

class AnalisisViewModel(
    private val servicio: AnalisisService,
    private val espacioId: String,
    private val cambios: CambiosDatos,
) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<PanelAnalisis>>(EstadoCarga.Cargando)
        private set
    var tipo by mutableStateOf("GASTO")
        private set
    /** CSV listo para compartir; la pantalla lo consume y lo limpia. */
    var csv by mutableStateOf<ArchivoCsv?>(null)
    var aviso by mutableStateOf<String?>(null)

    // Debe declararse antes de init: recargar() la usa al crear el ViewModel.
    private val frescura = Frescura()

    init {
        recargar()
        // Los movimientos se registran en otra pantalla: al cambiar, el reporte del mes se vuelve a consultar.
        viewModelScope.launch { cambios.del(espacioId).collect { recargar() } }
    }

    fun recargar() {
        frescura.marcar()
        viewModelScope.launch {
            if (estado !is EstadoCarga.Listo) estado = EstadoCarga.Cargando
            estado = cargar { servicio.panelDelMes(espacioId, tipo) }
        }
    }

    /** Al volver a la pantalla: recarga salvo que se acabe de cargar. */
    fun refrescar() {
        if (frescura.vencida()) recargar()
    }

    fun cambiarTipo(nuevo: String) {
        tipo = nuevo
        recargar()
    }

    fun descartar(r: Recomendacion) {
        val actual = (estado as? EstadoCarga.Listo)?.datos ?: return
        viewModelScope.launch {
            runCatching { servicio.descartar(actual, r) }
                .onSuccess { estado = EstadoCarga.Listo(it) }
                .onFailure { aviso = it.mensajeUsuario() }
        }
    }

    fun exportar() {
        viewModelScope.launch {
            runCatching { servicio.exportarMes(espacioId, tipo) }
                .onSuccess { csv = it }
                .onFailure { aviso = it.mensajeUsuario() }
        }
    }
}
