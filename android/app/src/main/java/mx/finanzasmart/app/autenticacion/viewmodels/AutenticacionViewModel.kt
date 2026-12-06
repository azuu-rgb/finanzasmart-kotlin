package mx.finanzasmart.app.autenticacion.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import mx.finanzasmart.app.autenticacion.entities.RegistroPeticion
import mx.finanzasmart.app.autenticacion.repositories.AutenticacionRepository
import mx.finanzasmart.app.compartido.red.mensajeUsuario
import mx.finanzasmart.app.compartido.sesion.GestorSesion

enum class Plan(val clave: String, val texto: String) {
    INDIVIDUAL("INDIVIDUAL", "Solo yo"),
    CREAR_FAMILIA("FAMILIAR", "Crear una familia"),
    UNIRSE_FAMILIA("FAMILIAR", "Unirme a una familia"),
}

data class FormularioRegistro(
    val nombres: String = "",
    val apellidos: String = "",
    val correo: String = "",
    val telefono: String = "",
    val password: String = "",
    val confirmacion: String = "",
    val plan: Plan = Plan.INDIVIDUAL,
    val nombreFamilia: String = "",
    val codigoFamilia: String = "",
)

private val PASSWORD = Regex("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,72}$")
private val CORREO = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

class AutenticacionViewModel(
    private val repositorio: AutenticacionRepository,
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

    fun iniciarSesion(correo: String, password: String) {
        if (correo.isBlank() || password.isBlank()) {
            error = "Escribe tu correo y contraseña."
            return
        }
        ejecutar {
            val respuesta = repositorio.login(correo, password)
            respuesta.contexto?.let { sesion.establecer(it) } ?: sesion.recargar()
        }
    }

    fun registrar() {
        val f = registro
        error = when {
            f.nombres.isBlank() || f.apellidos.isBlank() -> "Escribe tu nombre y apellidos."
            !CORREO.matches(f.correo.trim()) -> "El correo no es válido."
            f.telefono.filter(Char::isDigit).length < 10 -> "El teléfono debe tener 10 dígitos."
            !PASSWORD.matches(f.password) -> "La contraseña necesita 8 caracteres, una mayúscula, una minúscula y un número."
            f.password != f.confirmacion -> "Las contraseñas no coinciden."
            f.plan == Plan.CREAR_FAMILIA && f.nombreFamilia.isBlank() -> "Escribe el nombre de la familia."
            f.plan == Plan.UNIRSE_FAMILIA && f.codigoFamilia.isBlank() -> "Escribe el código de la familia."
            else -> null
        }
        if (error != null) return
        ejecutar {
            val respuesta = repositorio.registrar(
                RegistroPeticion(
                    nombres = f.nombres.trim(),
                    apellidos = f.apellidos.trim(),
                    correo = f.correo.trim().lowercase(),
                    telefono = f.telefono.trim(),
                    password = f.password,
                    plan = f.plan.clave,
                    nombreFamilia = f.nombreFamilia.trim().takeIf { f.plan == Plan.CREAR_FAMILIA },
                    codigoFamilia = f.codigoFamilia.trim().takeIf { f.plan == Plan.UNIRSE_FAMILIA },
                ),
            )
            aviso = "Te enviamos un código a ${respuesta.correo}. Vence en ${respuesta.vigenciaMinutos} minutos."
            correoPorVerificar = respuesta.correo
        }
    }

    fun verificar(codigo: String) {
        val correo = correoPorVerificar ?: return
        if (codigo.length != 8) {
            error = "El código tiene 8 caracteres."
            return
        }
        ejecutar {
            val respuesta = repositorio.verificar(correo, codigo)
            respuesta.contexto?.let { sesion.establecer(it) } ?: sesion.recargar()
        }
    }

    fun reenviarCodigo() {
        val correo = correoPorVerificar ?: return
        ejecutar {
            repositorio.reenviarCodigo(correo)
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
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                error = e.mensajeUsuario()
            } finally {
                enviando = false
            }
        }
    }
}
