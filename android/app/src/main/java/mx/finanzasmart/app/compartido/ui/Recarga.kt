package mx.finanzasmart.app.compartido.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Recuerda cuándo se cargaron los datos por última vez para no repetir una consulta que acaba de hacerse
 * (la carga inicial del ViewModel y el primer "al volver a la pantalla" llegan casi juntos).
 */
class Frescura(private val minimoMs: Long = 2_000, private val reloj: () -> Long = System::currentTimeMillis) {
    private var ultima: Long? = null

    fun marcar() {
        ultima = reloj()
    }

    fun vencida(): Boolean = ultima?.let { reloj() - it >= minimoMs } ?: true
}

/**
 * Ejecuta [accion] cada vez que la pantalla vuelve a verse: al regresar a la pestaña o al volver a la app.
 * Así se ven los cambios que hicieron otros integrantes de la familia desde su teléfono.
 */
@Composable
fun AlVolverAPantalla(accion: () -> Unit) {
    val actual by rememberUpdatedState(accion)
    LifecycleResumeEffect(Unit) {
        actual()
        onPauseOrDispose { }
    }
}
