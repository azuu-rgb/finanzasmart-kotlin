package mx.finanzasmart.app.analisis.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import mx.finanzasmart.app.analisis.entities.ArchivoCsv
import mx.finanzasmart.app.analisis.entities.ExportarPeticion
import mx.finanzasmart.app.analisis.entities.Proyeccion
import mx.finanzasmart.app.analisis.entities.Recomendacion
import mx.finanzasmart.app.analisis.entities.ReporteCategorias
import mx.finanzasmart.app.analisis.repositories.AnalisisRepository
import mx.finanzasmart.app.compartido.red.mensajeUsuario
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.cargar
import java.time.LocalDate

data class DatosAnalisis(
    val categorias: ReporteCategorias,
    val proyeccion: Proyeccion,
    val recomendaciones: List<Recomendacion>,
    val mensajeRecomendaciones: String?,
)

class AnalisisViewModel(private val repositorio: AnalisisRepository, private val espacioId: String) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<DatosAnalisis>>(EstadoCarga.Cargando)
        private set
    var tipo by mutableStateOf("GASTO")
        private set
    /** CSV listo para compartir; la pantalla lo consume y lo limpia. */
    var csv by mutableStateOf<ArchivoCsv?>(null)
    var aviso by mutableStateOf<String?>(null)

    private val desde get() = LocalDate.now().withDayOfMonth(1).toString()
    private val hasta get() = LocalDate.now().toString()

    init {
        recargar()
    }

    fun recargar() {
        viewModelScope.launch {
            if (estado !is EstadoCarga.Listo) estado = EstadoCarga.Cargando
            estado = cargar {
                val categorias = async { repositorio.categorias(espacioId, tipo, desde, hasta) }
                val proyeccion = async { repositorio.proyeccion(espacioId) }
                val recomendaciones = async { repositorio.recomendaciones(espacioId) }
                val r = recomendaciones.await()
                DatosAnalisis(categorias.await(), proyeccion.await(), r.recomendaciones, r.mensaje)
            }
        }
    }

    fun cambiarTipo(nuevo: String) {
        tipo = nuevo
        recargar()
    }

    fun descartar(r: Recomendacion) {
        viewModelScope.launch {
            runCatching { repositorio.descartar(r.id) }
                .onSuccess {
                    val actual = (estado as? EstadoCarga.Listo)?.datos ?: return@onSuccess
                    estado = EstadoCarga.Listo(actual.copy(recomendaciones = actual.recomendaciones - r))
                }
                .onFailure { aviso = it.mensajeUsuario() }
        }
    }

    fun exportar() {
        viewModelScope.launch {
            runCatching { repositorio.exportar(ExportarPeticion(espacioId, desde, hasta, tipo)) }
                .onSuccess { csv = it }
                .onFailure { aviso = it.mensajeUsuario() }
        }
    }
}
