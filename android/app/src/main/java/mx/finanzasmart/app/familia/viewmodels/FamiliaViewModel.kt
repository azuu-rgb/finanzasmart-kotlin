package mx.finanzasmart.app.familia.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import mx.finanzasmart.app.compartido.red.mensajeUsuario
import mx.finanzasmart.app.compartido.sesion.GestorSesion
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.cargar
import mx.finanzasmart.app.familia.entities.ConsultaInvitacion
import mx.finanzasmart.app.familia.entities.Familia
import mx.finanzasmart.app.familia.entities.ResumenFamiliar
import mx.finanzasmart.app.familia.repositories.FamiliaRepository

data class DatosFamilia(val familia: Familia, val resumen: ResumenFamiliar)

/**
 * Pantalla de familia. Si el espacio activo es familiar muestra resumen e integrantes;
 * si no, permite crear una familia o unirse con un código.
 */
class FamiliaViewModel(
    private val repositorio: FamiliaRepository,
    private val sesion: GestorSesion,
    private val familiaId: String?,
) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<DatosFamilia>?>(null)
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
        val id = familiaId ?: return
        viewModelScope.launch {
            if (estado !is EstadoCarga.Listo) estado = EstadoCarga.Cargando
            estado = cargar {
                val familia = async { repositorio.detalle(id) }
                val resumen = async { repositorio.resumen(id) }
                DatosFamilia(familia.await(), resumen.await())
            }
        }
    }

    fun crear(nombre: String): Unit = ejecutar {
        if (nombre.isBlank()) throw IllegalArgumentException("Escribe el nombre de la familia.")
        val f = repositorio.crear(nombre.trim())
        sesion.recargar()
        "Se creó la familia «${f.nombre}». Cámbiate a su espacio desde el menú superior."
    }

    fun unirse(codigo: String): Unit = ejecutar {
        if (codigo.isBlank()) throw IllegalArgumentException("Escribe el código de la familia.")
        val u = repositorio.unirse(codigo.trim())
        sesion.recargar()
        if (u.yaEraMiembro) "Ya eras parte de «${u.familia}»." else "Te uniste a «${u.familia}» como ${u.rol.lowercase()}."
    }

    fun invitar(correo: String, rol: String): Unit = ejecutar {
        val i = repositorio.invitar(familiaId!!, correo.trim().lowercase(), rol)
        recargar()
        if (i.correoEnviado) "Invitación enviada a ${i.correo}." else "Invitación creada, pero no se pudo enviar el correo."
    }

    fun cancelar(invitacionId: String): Unit = ejecutar {
        repositorio.cancelarInvitacion(familiaId!!, invitacionId)
        recargar()
        "Invitación cancelada."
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
    private val repositorio: FamiliaRepository,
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
        viewModelScope.launch { estado = cargar { repositorio.consultarInvitacion(token) } }
    }

    fun aceptar() {
        enviando = true
        viewModelScope.launch {
            try {
                val u = repositorio.aceptarInvitacion(token)
                sesion.recargar()
                resultado = "Ahora formas parte de «${u.familia}»."
            } catch (e: Exception) {
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }
}
