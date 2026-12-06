package mx.finanzasmart.app.autenticacion.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import mx.finanzasmart.app.autenticacion.entities.FormularioRegistro
import mx.finanzasmart.app.autenticacion.services.AutenticacionService
import mx.finanzasmart.app.compartido.red.mensajeUsuario
import mx.finanzasmart.app.compartido.sesion.GestorSesion

class AutenticacionViewModel(
    private val servicio: AutenticacionService,
    private val sesion: GestorSesion,
) : ViewModel() {
    var enviando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var aviso by mutableStateOf<String?>(null)
        private set
    /** Correo pendiente de verificar después del registro. */
    var correoPorVerificar by mutableStateOf<String?>(null)
        private set
    var registro by mutableStateOf(FormularioRegistro())
        private set

    fun limpiarMensajes() {
        error = null
        aviso = null
    }

    fun actualizarRegistro(cambio: FormularioRegistro.() -> FormularioRegistro) {
        registro = registro.cambio()
    }

    fun iniciarSesion(correo: String, password: String): Unit = ejecutar {
        val respuesta = servicio.iniciarSesion(correo, password)
        respuesta.contexto?.let { sesion.establecer(it) } ?: sesion.recargar()
    }

    fun registrar(): Unit = ejecutar {
        val respuesta = servicio.registrar(registro)
        aviso = "Te enviamos un código a ${respuesta.correo}. Vence en ${respuesta.vigenciaMinutos} minutos."
        correoPorVerificar = respuesta.correo
    }

    fun verificar(codigo: String) {
        val correo = correoPorVerificar ?: return
        ejecutar {
            val respuesta = servicio.verificar(correo, codigo)
            respuesta.contexto?.let { sesion.establecer(it) } ?: sesion.recargar()
        }
    }

    fun reenviarCodigo() {
        val correo = correoPorVerificar ?: return
        ejecutar {
            servicio.reenviarCodigo(correo)
            aviso = "Si el correo está pendiente de verificar, te llegará un código nuevo."
        }
    }

    fun verificarOtroCorreo(correo: String) {
        correoPorVerificar = correo.trim().lowercase()
    }

    fun volverAlRegistro() {
        correoPorVerificar = null
        limpiarMensajes()
    }

    private fun ejecutar(accion: suspend () -> Unit) {
        if (enviando) return
        enviando = true
        error = null
        viewModelScope.launch {
            try {
                accion()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }
}
