package mx.finanzasmart.app.movimientos.viewmodels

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
import mx.finanzasmart.app.compartido.ui.hoy
import mx.finanzasmart.app.movimientos.entities.Categoria
import mx.finanzasmart.app.movimientos.entities.Cuenta
import mx.finanzasmart.app.movimientos.entities.Movimiento
import mx.finanzasmart.app.movimientos.entities.ResumenMovimientos
import mx.finanzasmart.app.movimientos.services.MovimientosService

data class FormularioMovimiento(
    val tipo: String = "GASTO",
    val monto: String = "",
    val categoria: Categoria? = null,
    val cuenta: Cuenta? = null,
    val fecha: String = hoy(),
    val descripcion: String = "",
)

class MovimientosViewModel(
    private val servicio: MovimientosService,
    private val espacioId: String,
    private val cambios: CambiosDatos,
) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<ResumenMovimientos>>(EstadoCarga.Cargando)
        private set
    /** null = todos; INGRESO o GASTO */
    var filtro by mutableStateOf<String?>(null)
        private set
    var formulario by mutableStateOf<FormularioMovimiento?>(null)
        private set
    var categorias by mutableStateOf<List<Categoria>>(emptyList())
        private set
    var enviando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Alerta de presupuesto u otro aviso tras guardar. */
    var aviso by mutableStateOf<String?>(null)

    // Debe declararse antes de init: recargar() la usa al crear el ViewModel.
    private val frescura = Frescura()

    init {
        recargar()
        // Cambios hechos desde otra pantalla o por otro integrante (aviso en tiempo real).
        viewModelScope.launch { cambios.del(espacioId, excepto = this@MovimientosViewModel).collect { recargar() } }
    }

    fun recargar() {
        frescura.marcar()
        viewModelScope.launch {
            if (estado !is EstadoCarga.Listo) estado = EstadoCarga.Cargando
            estado = cargar { servicio.resumen(espacioId, filtro) }
        }
    }

    /** Al volver a la pantalla: recarga salvo que se acabe de cargar. */
    fun refrescar() {
        if (frescura.vencida()) recargar()
    }

    fun filtrar(tipo: String?) {
        filtro = tipo
        estado = EstadoCarga.Cargando
        recargar()
    }

    fun abrirFormulario() {
        val cuentas = (estado as? EstadoCarga.Listo)?.datos?.cuentas.orEmpty()
        formulario = FormularioMovimiento(cuenta = cuentas.firstOrNull())
        error = null
        cargarCategorias("GASTO")
    }

    fun cerrarFormulario() {
        formulario = null
    }

    fun editar(cambio: FormularioMovimiento.() -> FormularioMovimiento) {
        val anterior = formulario ?: return
        val nuevo = anterior.cambio()
        formulario = nuevo
        if (nuevo.tipo != anterior.tipo) {
            formulario = nuevo.copy(categoria = null)
            cargarCategorias(nuevo.tipo)
        }
    }

    private fun cargarCategorias(tipo: String) {
        viewModelScope.launch {
            categorias = runCatching { servicio.categorias(espacioId, tipo) }.getOrDefault(emptyList())
        }
    }

    fun guardar() {
        val f = formulario ?: return
        if (enviando) return
        enviando = true
        error = null
        viewModelScope.launch {
            try {
                val nuevo = servicio.registrar(espacioId, f.tipo, f.monto, f.categoria, f.cuenta, f.fecha, f.descripcion)
                formulario = null
                aviso = (listOf("Movimiento registrado.") + nuevo.alertas.orEmpty()).joinToString(" ")
                cambios.notificar(espacioId, this@MovimientosViewModel)
                recargar()
            } catch (e: Exception) {
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }

    fun eliminar(movimiento: Movimiento) {
        viewModelScope.launch {
            try {
                servicio.eliminar(movimiento)
                aviso = "Movimiento eliminado."
                cambios.notificar(espacioId, this@MovimientosViewModel)
                recargar()
            } catch (e: Exception) {
                aviso = e.mensajeUsuario()
            }
        }
    }
}
