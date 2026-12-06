package mx.finanzasmart.app.compartido.ui

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/*
 * Paleta tomada del sitio web de FinanzaSmart (estilos.css): verde petróleo muy oscuro ("tinta")
 * para encabezados y texto, dorado como color de acción y un gris suave como fondo de la app.
 */
val ColorTinta = Color(0xFF12262A)
val ColorTintaClara = Color(0xFF234044)
val ColorTintaMedia = Color(0xFF314649)
val ColorOro = Color(0xFFB98A3E)
val ColorOroClaro = Color(0xFFC9A05A)
val ColorOroTexto = Color(0xFF8A5A12)
val ColorOroSuave = Color(0xFFF1E6D0)
val ColorOroFondo = Color(0xFFFBF6EC)
val ColorMenta = Color(0xFF8FC4BF)
val ColorTexto2 = Color(0xFF3A4A4D)
val ColorMuted = Color(0xFF5B6B6E)
val ColorLinea = Color(0xFFCFD6D7)
val ColorLineaSuave = Color(0xFFDFE5E5)
val ColorGrisClaro = Color(0xFFE6EAEA)
val ColorFondo = Color(0xFFF4F6F6)

val ColorIngreso = Color(0xFF1F7A4D)
val ColorIngresoFondo = Color(0xFFE8F5EE)
val ColorIngresoTexto = Color(0xFF14573A)
val ColorGasto = Color(0xFFB3261E)
val ColorGastoFondo = Color(0xFFFDECEA)
val ColorGastoTexto = Color(0xFF7A1B15)

/** Degradado de los encabezados oscuros y las tarjetas destacadas. */
val DegradadoTinta = Brush.linearGradient(listOf(ColorTinta, ColorTintaClara, Color(0xFF2B5257)))

/** Degradado dorado para acentos (logo, tarjeta principal). */
val DegradadoOro = Brush.linearGradient(listOf(ColorOroClaro, ColorOro))

private val Claro = lightColorScheme(
    primary = ColorOro,
    onPrimary = ColorTinta,
    primaryContainer = ColorOroSuave,
    onPrimaryContainer = Color(0xFF6B4410),
    inversePrimary = ColorOroClaro,
    secondary = ColorTinta,
    onSecondary = Color.White,
    secondaryContainer = ColorOroSuave,
    onSecondaryContainer = ColorTinta,
    tertiary = ColorMenta,
    onTertiary = ColorTinta,
    tertiaryContainer = Color(0xFFDCEFED),
    onTertiaryContainer = ColorTinta,
    background = ColorFondo,
    onBackground = ColorTinta,
    surface = Color.White,
    onSurface = ColorTinta,
    surfaceVariant = ColorGrisClaro,
    onSurfaceVariant = ColorMuted,
    surfaceTint = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = ColorFondo,
    inverseSurface = ColorTinta,
    inverseOnSurface = Color.White,
    outline = ColorLinea,
    outlineVariant = ColorLineaSuave,
    error = ColorGasto,
    onError = Color.White,
    errorContainer = ColorGastoFondo,
    onErrorContainer = ColorGastoTexto,
    scrim = ColorTinta,
)

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val base = Typography()

private val Tipografia = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Bold),
    labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.copy(fontWeight = FontWeight.SemiBold),
)

/** Estilo de las etiquetas pequeñas en mayúsculas ("DISPONIBLE", "SALDO"), como en el sitio web. */
val EstiloEtiqueta = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)

/**
 * Tema de la app. Igual que el sitio web, usa siempre el esquema claro: los encabezados ya son
 * oscuros, así que la app se ve igual de bien con el modo oscuro del sistema.
 */
@Composable
fun TemaFinanzaSmart(contenido: @Composable () -> Unit) {
    val vista = LocalView.current
    if (!vista.isInEditMode) {
        SideEffect {
            val ventana = (vista.context as? Activity)?.window ?: return@SideEffect
            // Los encabezados son oscuros: íconos claros en la barra de estado.
            WindowCompat.getInsetsController(ventana, vista).isAppearanceLightStatusBars = false
        }
    }
    MaterialTheme(colorScheme = Claro, shapes = Formas, typography = Tipografia, content = contenido)
}
