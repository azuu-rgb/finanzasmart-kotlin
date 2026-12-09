package mx.finanzasmart.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.flow.MutableStateFlow
import mx.finanzasmart.app.compartido.idioma.Idioma
import mx.finanzasmart.app.compartido.navegacion.Aplicacion
import mx.finanzasmart.app.compartido.ui.TemaFinanzaSmart

class MainActivity : ComponentActivity() {
    /** Token de una invitación familiar abierta desde un enlace. */
    private val invitacion = MutableStateFlow<String?>(null)

    /** Aplica el idioma elegido en la app (si no hay uno, se usa el del teléfono). */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Idioma.aplicar(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        leerEnlace(intent)
        val contenedor = (application as FinanzaSmartApp).contenedor
        setContent {
            TemaFinanzaSmart {
                Aplicacion(contenedor, invitacion)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        leerEnlace(intent)
    }

    private fun leerEnlace(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "finanzasmart" && uri.host == "invitaciones") {
            uri.lastPathSegment?.takeIf { it.isNotBlank() }?.let { invitacion.value = it }
        }
    }
}
