package mx.finanzasmart.app.compartido.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colores para distinguir categorías en las gráficas (tinta, dorado, menta y variantes). */
val PaletaGraficas = listOf(
    ColorTinta,
    ColorOro,
    ColorMenta,
    ColorIngreso,
    ColorGasto,
    ColorTintaMedia,
    ColorOroClaro,
    ColorMuted,
)

fun colorSerie(indice: Int): Color = PaletaGraficas[indice % PaletaGraficas.size]

/** Un segmento de la gráfica de dona. */
data class SegmentoDona(val etiqueta: String, val valor: Double, val color: Color)

/** Gráfica de dona con un texto al centro (`.grafico-dona` del sitio web). */
@Composable
fun GraficaDona(
    segmentos: List<SegmentoDona>,
    centro: String,
    subtitulo: String,
    modifier: Modifier = Modifier,
    tamano: Dp = 150.dp,
) {
    val total = segmentos.sumOf { it.valor }.takeIf { it > 0 } ?: 1.0
    Box(modifier.size(tamano), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val grosor = size.minDimension * 0.16f
            val lado = size.minDimension - grosor
            val esquina = Offset((size.width - lado) / 2, (size.height - lado) / 2)
            val area = Size(lado, lado)
            drawArc(ColorGrisClaro, 0f, 360f, useCenter = false, topLeft = esquina, size = area, style = Stroke(grosor))
            var inicio = -90f
            val separacion = if (segmentos.size > 1) 1.5f else 0f
            segmentos.forEach { s ->
                val barrido = (s.valor / total * 360.0).toFloat()
                if (barrido > separacion) {
                    drawArc(s.color, inicio, barrido - separacion, useCenter = false, topLeft = esquina, size = area, style = Stroke(grosor))
                }
                inicio += barrido
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centro, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ColorTinta, maxLines = 1)
            Text(subtitulo, fontSize = 11.sp, color = ColorMuted)
        }
    }
}

/** Leyenda con cuadritos de color (`.grafico-leyenda`). */
@Composable
fun Leyenda(elementos: List<Pair<String, Color>>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        elementos.forEach { (texto, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
                Text(
                    texto,
                    fontSize = 12.sp,
                    color = ColorTexto2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}

/** Una barra de la gráfica mensual. [estimada] la dibuja con contorno punteado (proyección). */
data class BarraMes(val etiqueta: String, val valor: Double, val estimada: Boolean = false)

/** Gráfica de barras por mes (`.grafico-mensual`), con línea de promedio opcional. */
@Composable
fun GraficaBarras(
    barras: List<BarraMes>,
    modifier: Modifier = Modifier,
    promedio: Double? = null,
    alto: Dp = 160.dp,
) {
    val maximo = (barras.maxOfOrNull { it.valor } ?: 0.0).coerceAtLeast(promedio ?: 0.0).takeIf { it > 0 } ?: 1.0
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(alto)) {
            val n = barras.size.coerceAtLeast(1)
            val hueco = size.width / n
            val ancho = hueco * 0.56f
            val radio = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            // Eje base
            drawLine(ColorLineaSuave, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            barras.forEachIndexed { i, b ->
                val altura = (b.valor / maximo).toFloat() * (size.height - 4.dp.toPx())
                val x = i * hueco + (hueco - ancho) / 2
                val arriba = Offset(x, size.height - altura)
                if (b.estimada) {
                    drawRoundRect(ColorOroFondo, arriba, Size(ancho, altura), radio)
                    drawRoundRect(
                        ColorOro,
                        arriba,
                        Size(ancho, altura),
                        radio,
                        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                    )
                } else {
                    drawRoundRect(ColorTinta, arriba, Size(ancho, altura), radio)
                }
            }
            promedio?.let {
                val y = size.height - (it / maximo).toFloat() * (size.height - 4.dp.toPx())
                drawLine(
                    ColorOro,
                    Offset(0f, y),
                    Offset(size.width, y),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            barras.forEach { b ->
                Text(
                    b.etiqueta,
                    fontSize = 11.sp,
                    color = if (b.estimada) ColorOroTexto else ColorMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Barra apilada horizontal (`.grafico-apilado`): reparto de un total en segmentos. */
@Composable
fun BarraApilada(segmentos: List<SegmentoDona>, modifier: Modifier = Modifier) {
    val total = segmentos.sumOf { it.valor }.takeIf { it > 0 } ?: return
    Row(modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)).background(ColorGrisClaro)) {
        segmentos.filter { it.valor > 0 }.forEach { s ->
            Box(Modifier.weight((s.valor / total).toFloat()).height(12.dp).background(s.color))
        }
    }
}

/** Mes "2026-11" → "nov" (en español) o "Nov" (en el idioma del dispositivo). */
fun mesCorto(mes: String, idioma: java.util.Locale = java.util.Locale.getDefault()): String {
    val numero = mes.substringAfter('-', "").take(2).toIntOrNull() ?: return mes.take(3)
    if (numero !in 1..12) return mes
    if (idioma.language == "es") {
        val nombres = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
        return nombres[numero - 1]
    }
    return java.time.Month.of(numero).getDisplayName(java.time.format.TextStyle.SHORT, idioma).removeSuffix(".")
}
