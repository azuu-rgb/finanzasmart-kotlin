package mx.finanzasmart.app.perfil.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import mx.finanzasmart.app.compartido.red.mensajeUsuario
import mx.finanzasmart.app.compartido.sesion.GestorSesion
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.cargar
import mx.finanzasmart.app.perfil.entities.ActualizarPerfilPeticion
import mx.finanzasmart.app.perfil.entities.Perfil
import mx.finanzasmart.app.perfil.repositories.PerfilRepository

class PerfilViewModel(private val repositorio: PerfilRepository, private val sesion: GestorSesion) : ViewModel() {
    var estado by mutableStateOf<EstadoCarga<Perfil>>(EstadoCarga.Cargando)
        private set
    var enviando by mutableStateOf(false)
        private set
    var mensaje by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        recargar()
    }

    fun recargar() {
        viewModelScope.launch { estado = cargar { repositorio.obtener() } }
    }

    fun guardar(nombres: String, apellidos: String, telefono: String): Unit = ejecutar {
        estado = EstadoCarga.Listo(repositorio.actualizar(ActualizarPerfilPeticion(nombres.trim(), apellidos.trim(), telefono.trim())))
        sesion.recargar()
        "Perfil actualizado."
    }

    fun cambiarContrasena(actual: String, nueva: String): Unit = ejecutar {
        repositorio.cambiarContrasena(actual, nueva)
        "Contraseña actualizada. Las demás sesiones se cerraron."
    }

    fun cerrarSesion() {
        viewModelScope.launch { sesion.cerrarSesion() }
    }

    private fun ejecutar(accion: suspend () -> String) {
        enviando = true
        error = null
        mensaje = null
        viewModelScope.launch {
            try {
                mensaje = accion()
            } catch (e: Exception) {
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }
}
