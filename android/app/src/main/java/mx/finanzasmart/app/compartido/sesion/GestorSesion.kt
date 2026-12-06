package mx.finanzasmart.app.compartido.sesion

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import mx.finanzasmart.app.autenticacion.entities.Contexto
import mx.finanzasmart.app.autenticacion.entities.Espacio
import mx.finanzasmart.app.autenticacion.repositories.AutenticacionRepository
import mx.finanzasmart.app.compartido.red.ErrorApi
import mx.finanzasmart.app.compartido.red.mensajeUsuario

sealed interface EstadoSesion {
    data object Cargando : EstadoSesion
    data object SinSesion : EstadoSesion
    data class SinConexion(val mensaje: String) : EstadoSesion
    data class Activa(val contexto: Contexto, val espacio: Espacio) : EstadoSesion
}

/** Fuente única de verdad de la sesión y del espacio (personal o familiar) activo. */
class GestorSesion(
    private val autenticacion: AutenticacionRepository,
    private val almacen: AlmacenSesion,
) {
    private val _estado = MutableStateFlow<EstadoSesion>(EstadoSesion.Cargando)
    val estado: StateFlow<EstadoSesion> = _estado.asStateFlow()

    /** Espacio activo; las pantallas financieras solo se muestran con sesión activa. */
    val espacio: Espacio get() = (estado.value as EstadoSesion.Activa).espacio

    suspend fun iniciar() {
        _estado.value = EstadoSesion.Cargando
        if (!autenticacion.haySesionGuardada()) {
            _estado.value = EstadoSesion.SinSesion
            return
        }
        recargar()
    }

    suspend fun recargar() {
        try {
            establecer(autenticacion.contexto())
        } catch (e: ErrorApi) {
            if (e.estado == 401) cerrarLocal() else _estado.value = EstadoSesion.SinConexion(e.message)
        } catch (e: Exception) {
            if (estado.value !is EstadoSesion.Activa) _estado.value = EstadoSesion.SinConexion(e.mensajeUsuario())
        }
    }

    suspend fun establecer(contexto: Contexto) {
        val guardado = almacen.espacioActivo()
        val espacio = contexto.espacios.firstOrNull { it.id == guardado }
            ?: contexto.espacios.firstOrNull { !it.esFamiliar }
            ?: contexto.espacios.first()
        _estado.value = EstadoSesion.Activa(contexto, espacio)
    }

    suspend fun cambiarEspacio(id: String) {
        val actual = estado.value as? EstadoSesion.Activa ?: return
        val espacio = actual.contexto.espacios.firstOrNull { it.id == id } ?: return
        almacen.guardarEspacioActivo(id)
        _estado.value = actual.copy(espacio = espacio)
    }

    suspend fun cerrarSesion() {
        autenticacion.cerrarSesion()
        _estado.value = EstadoSesion.SinSesion
    }

    /** Llamado por el cliente HTTP cuando el refresh token ya no es válido. */
    suspend fun cerrarLocal() {
        autenticacion.olvidarSesionLocal()
        _estado.value = EstadoSesion.SinSesion
    }
}
