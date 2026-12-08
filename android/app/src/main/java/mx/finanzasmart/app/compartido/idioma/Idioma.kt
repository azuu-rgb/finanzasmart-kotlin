package mx.finanzasmart.app.compartido.idioma

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Locale

/**
 * Idioma elegido dentro de la app. Si el usuario no elige uno, la app sigue el idioma del teléfono.
 * La elección se guarda en preferencias y se aplica al crear la actividad ([aplicar]).
 */
object Idioma {
    /** Idiomas con traducción: código y nombre en su propio idioma. */
    val disponibles = listOf("es" to "Español", "en" to "English")

    private const val PREFERENCIAS = "preferencias_idioma"
    private const val CLAVE = "codigo"

    private fun guardado(context: Context): String? =
        context.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).getString(CLAVE, null)

    /** Devuelve un contexto con el idioma elegido; se usa en `attachBaseContext` de la actividad. */
    fun aplicar(base: Context): Context {
        val codigo = guardado(base) ?: return base
        val locale = Locale.forLanguageTag(codigo)
        Locale.setDefault(locale)
        val configuracion = Configuration(base.resources.configuration).apply { setLocale(locale) }
        return base.createConfigurationContext(configuracion)
    }

    /** Guarda el idioma y vuelve a crear la pantalla para mostrar los textos traducidos. */
    fun cambiar(activity: Activity, codigo: String) {
        activity.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).edit().putString(CLAVE, codigo).apply()
        activity.recreate()
    }
}

private fun Context.actividad(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.actividad()
    else -> null
}

/** Botones "Español | English" para cambiar el idioma de la app. */
@Composable
fun SelectorIdioma(modifier: Modifier = Modifier) {
    val actividad = LocalContext.current.actividad()
    val actual = LocalConfiguration.current.locales[0].language
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Idioma.disponibles.forEach { (codigo, nombre) ->
            FilterChip(
                selected = actual == codigo,
                onClick = { if (actual != codigo && actividad != null) Idioma.cambiar(actividad, codigo) },
                label = { Text(nombre) },
            )
        }
    }
}
