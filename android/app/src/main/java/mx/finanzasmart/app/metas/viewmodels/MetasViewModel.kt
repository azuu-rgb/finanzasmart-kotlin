package mx.finanzasmart.app.metas.viewmodels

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
import mx.finanzasmart.app.metas.entities.AportePeticion
import mx.finanzasmart.app.metas.entities.CrearMetaPeticion
import mx.finanzasmart.app.metas.entities.Meta
import mx.finanzasmart.app.metas.repositories.MetasRepository
import java.time.LocalDate

sealed interface DialogoMeta {
    data class Nueva(val nombre: String = "", val monto: String = "", val fecha: String = LocalDate.now().plusMonths(6).toString()) : DialogoMeta
    data class Aportar(val meta: Meta, val monto: String = "", val nota: String = "") : DialogoMeta
}

class MetasViewModel(
    private val repositorio: MetasRepository,
    private val espacioId: String,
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

    init {
        recargar()
    }

    fun recargar() {
        viewModelScope.launch { estado = cargar { repositorio.listar(espacioId) } }
    }

    fun abrir(d: DialogoMeta?) {
        error = null
        dialogo = d
    }

    fun guardar() {
        when (val d = dialogo) {
            is DialogoMeta.Nueva -> {
                val monto = leerMonto(d.monto)
                error = when {
                    d.nombre.isBlank() -> "Ponle un nombre a la meta."
                    monto == null -> "Escribe el monto objetivo."
                    runCatching { LocalDate.parse(d.fecha) }.getOrNull()?.isAfter(LocalDate.now()) != true -> "La fecha límite debe ser futura (AAAA-MM-DD)."
                    else -> null
                }
                if (error == null) enviar {
                    repositorio.crear(CrearMetaPeticion(espacioId, d.nombre.trim(), null, monto!!, d.fecha))
                    "Meta creada."
                }
            }
            is DialogoMeta.Aportar -> {
                val monto = leerMonto(d.monto)
                error = if (monto == null) "Escribe un monto mayor a cero." else null
                if (error == null) enviar {
                    val r = repositorio.aportar(d.meta.id, AportePeticion(monto!!, nota = d.nota.trim().ifEmpty { null }))
                    if (r.lograda) "¡Felicidades! Lograste la meta «${r.meta.nombre}»." else "Aporte registrado: llevas ${"%.0f".format(r.meta.porcentaje)} %."
                }
            }
            null -> Unit
        }
    }

    fun editarDialogo(d: DialogoMeta) {
        dialogo = d
    }

    private fun enviar(accion: suspend () -> String) {
        enviando = true
        viewModelScope.launch {
            try {
                aviso = accion()
                dialogo = null
                recargar()
            } catch (e: Exception) {
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }
}
