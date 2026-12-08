package mx.finanzasmart.app.familia.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import mx.finanzasmart.app.compartido.red.mensajeUsuario
import mx.finanzasmart.app.compartido.sesion.CambiosDatos
import mx.finanzasmart.app.compartido.sesion.GestorSesion
import mx.finanzasmart.app.compartido.ui.Frescura
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.cargar
import mx.finanzasmart.app.familia.entities.ConsultaInvitacion
import mx.finanzasmart.app.familia.entities.PanelFamilia
import mx.finanzasmart.app.familia.services.FamiliaService

/**
 * Pantalla de familia. Si la persona ya tiene familia muestra resumen e integrantes;
 * si no, permite crear una familia o unirse con un código.
 */
class FamiliaViewModel(
    private val servicio: FamiliaService,
    private val sesion: GestorSesion,
    private val familiaId: String?,
    /** Espacio financiero de la familia: los movimientos registrados ahí cambian el resumen. */
    private val espacioFamiliarId: String?,
    private val cambios: CambiosDatos,
) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<PanelFamilia>?>(null)
        private set
    var enviando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var aviso by mutableStateOf<String?>(null)
    /** true mientras se recarga al deslizar hacia abajo. */
    var refrescando by mutableStateOf(false)
        private set
    private val frescura = Frescura()

    init {
        recargar()
        espacioFamiliarId?.let { espacio ->
            viewModelScope.launch { cambios.del(espacio).collect { recargar() } }
        }
    }

    fun recargar() {
        val id = familiaId ?: return
        frescura.marcar()
        viewModelScope.launch {
            if (estado !is EstadoCarga.Listo) estado = EstadoCarga.Cargando
            estado = cargar { servicio.panel(id) }
        }
    }

    /** Al volver a la pantalla: trae lo que otros integrantes registraron, salvo que se acabe de cargar. */
    fun refrescar() {
        if (frescura.vencida()) recargar()
    }

    /** Deslizar hacia abajo para actualizar. */
    fun actualizarManual() {
        val id = familiaId ?: return
        if (refrescando) return
        refrescando = true
        frescura.marcar()
        viewModelScope.launch {
            try {
                estado = cargar { servicio.panel(id) }
            } finally {
                refrescando = false
            }
        }
    }

    fun crear(nombre: String): Unit = ejecutar {
        servicio.crear(nombre).also { sesion.recargar() }
    }

    fun unirse(codigo: String): Unit = ejecutar {
        servicio.unirse(codigo).also { sesion.recargar() }
    }

    fun invitar(correo: String, rol: String): Unit = ejecutar {
        servicio.invitar(familiaId!!, correo, rol).also { recargar() }
    }

    fun regenerarCodigo(): Unit = ejecutar {
        servicio.regenerarCodigo(familiaId!!).also { recargar() }
    }

    fun cancelar(invitacionId: String): Unit = ejecutar {
        servicio.cancelarInvitacion(familiaId!!, invitacionId).also { recargar() }
    }

    private fun ejecutar(accion: suspend () -> String) {
        if (enviando) return
        enviando = true
        error = null
        viewModelScope.launch {
            try {
                aviso = accion()
            } catch (e: Exception) {
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }
}

/** Invitación abierta desde el enlace finanzasmart://invitaciones/{token}. */
class InvitacionViewModel(
    private val servicio: FamiliaService,
    private val sesion: GestorSesion,
    private val token: String,
) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<ConsultaInvitacion>>(EstadoCarga.Cargando)
        private set
    var enviando by mutableStateOf(false)
        private set
    var resultado by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        recargar()
    }

    fun recargar() {
        viewModelScope.launch { estado = cargar { servicio.consultarInvitacion(token) } }
    }

    fun aceptar() {
        if (enviando) return
        enviando = true
        viewModelScope.launch {
            try {
                resultado = servicio.aceptarInvitacion(token)
                sesion.recargar()
            } catch (e: Exception) {
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }
}
