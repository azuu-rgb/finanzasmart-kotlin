package mx.finanzasmart.app.presupuestos.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import mx.finanzasmart.app.compartido.red.mensajeUsuario
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.cargar
import mx.finanzasmart.app.compartido.ui.leerMonto
import mx.finanzasmart.app.compartido.ui.periodoActual
import mx.finanzasmart.app.movimientos.entities.Categoria
import mx.finanzasmart.app.movimientos.repositories.MovimientosRepository
import mx.finanzasmart.app.presupuestos.entities.ActualizarPresupuestoPeticion
import mx.finanzasmart.app.presupuestos.entities.CrearPresupuestoPeticion
import mx.finanzasmart.app.presupuestos.entities.Presupuesto
import mx.finanzasmart.app.presupuestos.repositories.PresupuestosRepository
import java.time.YearMonth

data class FormularioPresupuesto(
    val editando: Presupuesto? = null,
    val categoria: Categoria? = null,
    val limite: String = "",
    val umbral: String = "80",
)

class PresupuestosViewModel(
    private val repositorio: PresupuestosRepository,
    private val catalogos: MovimientosRepository,
    private val espacioId: String,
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

    init {
        recargar()
    }

    fun recargar() {
        viewModelScope.launch { estado = cargar { repositorio.listar(espacioId, periodo) } }
    }

    fun moverPeriodo(meses: Long) {
        periodo = YearMonth.parse(periodo).plusMonths(meses).toString()
        estado = EstadoCarga.Cargando
        recargar()
    }

    fun abrirNuevo() {
        error = null
        formulario = FormularioPresupuesto()
        viewModelScope.launch {
            categorias = runCatching { catalogos.categorias(espacioId, "GASTO") }.getOrDefault(emptyList())
        }
    }

    fun abrirEdicion(p: Presupuesto) {
        error = null
        formulario = FormularioPresupuesto(editando = p, limite = p.limite.toString(), umbral = p.umbralAlertaPct.toString())
    }

    fun cerrar() {
        formulario = null
    }

    fun editar(cambio: FormularioPresupuesto.() -> FormularioPresupuesto) {
        formulario = formulario?.cambio()
    }

    fun guardar() {
        val f = formulario ?: return
        val limite = leerMonto(f.limite)
        val umbral = f.umbral.toIntOrNull()
        error = when {
            limite == null -> "Escribe un límite mayor a cero."
            umbral == null || umbral !in 1..100 -> "El umbral de alerta va de 1 a 100 %."
            f.editando == null && f.categoria == null -> "Elige una categoría."
            else -> null
        }
        if (error != null) return
        enviando = true
        viewModelScope.launch {
            try {
                if (f.editando != null) {
                    repositorio.actualizar(f.editando.id, ActualizarPresupuestoPeticion(limite = limite, umbralAlertaPct = umbral))
                } else {
                    repositorio.crear(CrearPresupuestoPeticion(espacioId, f.categoria!!.id, periodo, limite!!, umbral))
                }
                formulario = null
                recargar()
            } catch (e: Exception) {
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }
}
