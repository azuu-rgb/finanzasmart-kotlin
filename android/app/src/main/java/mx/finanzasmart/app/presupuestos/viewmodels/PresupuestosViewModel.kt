package mx.finanzasmart.app.presupuestos.viewmodels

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
import mx.finanzasmart.app.compartido.ui.periodoActual
import mx.finanzasmart.app.movimientos.entities.Categoria
import mx.finanzasmart.app.presupuestos.entities.FormularioPresupuesto
import mx.finanzasmart.app.presupuestos.entities.Presupuesto
import mx.finanzasmart.app.presupuestos.services.PresupuestosService

class PresupuestosViewModel(
    private val servicio: PresupuestosService,
    private val espacioId: String,
    private val cambios: CambiosDatos,
) : ViewModel() {
    var periodo by mutableStateOf(periodoActual())
        private set
    var estado by mutableStateOf<EstadoCarga<List<Presupuesto>>>(EstadoCarga.Cargando)
        private set
    var formulario by mutableStateOf<FormularioPresupuesto?>(null)
        private set
    var categorias by mutableStateOf<List<Categoria>>(emptyList())
        private set
    var enviando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    // Debe declararse antes de init: recargar() la usa al crear el ViewModel.
    private val frescura = Frescura()

    init {
        recargar()
        // Un gasto nuevo cambia lo consumido de cada presupuesto.
        viewModelScope.launch { cambios.del(espacioId, excepto = this@PresupuestosViewModel).collect { recargar() } }
    }

    fun recargar() {
        frescura.marcar()
        viewModelScope.launch { estado = cargar { servicio.delPeriodo(espacioId, periodo) } }
    }

    /** Al volver a la pantalla: recarga salvo que se acabe de cargar. */
    fun refrescar() {
        if (frescura.vencida()) recargar()
    }

    fun moverPeriodo(meses: Long) {
        periodo = servicio.desplazarPeriodo(periodo, meses)
        estado = EstadoCarga.Cargando
        recargar()
    }

    fun abrirNuevo() {
        error = null
        formulario = FormularioPresupuesto()
        viewModelScope.launch {
            categorias = runCatching { servicio.categoriasDeGasto(espacioId) }.getOrDefault(emptyList())
        }
    }

    fun abrirEdicion(p: Presupuesto) {
        error = null
        formulario = servicio.formularioEdicion(p)
    }

    fun cerrar() {
        formulario = null
    }

    fun editar(cambio: FormularioPresupuesto.() -> FormularioPresupuesto) {
        formulario = formulario?.cambio()
    }

    fun guardar() {
        val f = formulario ?: return
        if (enviando) return
        enviando = true
        error = null
        viewModelScope.launch {
            try {
                servicio.guardar(espacioId, periodo, f)
                formulario = null
                cambios.notificar(espacioId, this@PresupuestosViewModel)
                recargar()
            } catch (e: Exception) {
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }
}
