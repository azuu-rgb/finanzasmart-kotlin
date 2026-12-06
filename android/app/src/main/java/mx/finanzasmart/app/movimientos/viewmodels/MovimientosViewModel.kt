package mx.finanzasmart.app.movimientos.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import mx.finanzasmart.app.compartido.red.mensajeUsuario
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.cargar
import mx.finanzasmart.app.compartido.ui.hoy
import mx.finanzasmart.app.compartido.ui.leerMonto
import mx.finanzasmart.app.movimientos.entities.Categoria
import mx.finanzasmart.app.movimientos.entities.CrearMovimientoPeticion
import mx.finanzasmart.app.movimientos.entities.Cuenta
import mx.finanzasmart.app.movimientos.entities.Movimiento
import mx.finanzasmart.app.movimientos.repositories.MovimientosRepository

data class DatosMovimientos(val movimientos: List<Movimiento>, val cuentas: List<Cuenta>, val total: Int)

data class FormularioMovimiento(
    val tipo: String = "GASTO",
    val monto: String = "",
    val categoria: Categoria? = null,
    val cuenta: Cuenta? = null,
    val fecha: String = hoy(),
    val descripcion: String = "",
)

class MovimientosViewModel(
    private val repositorio: MovimientosRepository,
    private val espacioId: String,
) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<DatosMovimientos>>(EstadoCarga.Cargando)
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

    init {
        recargar()
    }

    fun recargar() {
        viewModelScope.launch {
            if (estado !is EstadoCarga.Listo) estado = EstadoCarga.Cargando
            estado = cargar {
                val pagina = async { repositorio.listar(espacioId, filtro) }
                val cuentas = async { repositorio.cuentas(espacioId) }
                val p = pagina.await()
                DatosMovimientos(p.items, cuentas.await(), p.total)
            }
        }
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
            categorias = runCatching { repositorio.categorias(espacioId, tipo) }.getOrDefault(emptyList())
        }
    }

    fun guardar() {
        val f = formulario ?: return
        val monto = leerMonto(f.monto)
        error = when {
            monto == null -> "Escribe un monto mayor a cero."
            f.categoria == null -> "Elige una categoría."
            f.cuenta == null -> "Elige una cuenta."
            else -> null
        }
        if (error != null) return
        enviando = true
        viewModelScope.launch {
            try {
                repositorio.crear(
                    CrearMovimientoPeticion(
                        espacioId = espacioId,
                        tipo = f.tipo,
                        monto = monto!!,
                        categoriaId = f.categoria!!.id,
                        cuentaId = f.cuenta!!.id,
                        fechaOperacion = f.fecha,
                        descripcion = f.descripcion.trim().ifEmpty { null },
                    ),
                )
                formulario = null
                aviso = "Movimiento registrado."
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
                repositorio.eliminar(movimiento.id)
                aviso = "Movimiento eliminado."
                recargar()
            } catch (e: Exception) {
                aviso = e.mensajeUsuario()
            }
        }
    }
}
