package mx.finanzasmart.app.analisis.ui

import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.finanzasmart.app.analisis.entities.ArchivoCsv
import mx.finanzasmart.app.compartido.ui.ColorOro
import mx.finanzasmart.app.compartido.ui.ColorFondo
import mx.finanzasmart.app.compartido.ui.ColorLineaSuave
import mx.finanzasmart.app.compartido.ui.ColorMuted
import mx.finanzasmart.app.compartido.ui.ColorOroFondo
import mx.finanzasmart.app.compartido.ui.ColorOroTexto
import mx.finanzasmart.app.compartido.ui.ColorTinta

private const val FILAS_VISTA_PREVIA = 12

/** Muestra las primeras filas del reporte CSV en forma de tabla antes de compartirlo. */
@Composable
fun VistaPreviaReporte(archivo: ArchivoCsv, alCompartir: () -> Unit, alCerrar: () -> Unit) {
    val filas = remember(archivo) { leerCsv(archivo.contenido) }
    val encabezado = filas.firstOrNull().orEmpty()
    val cuerpo = filas.drop(1)
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Color.White,
        icon = {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(ColorOroFondo), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Description, null, tint = ColorOroTexto)
            }
        },
        title = { Text(stringResource(R.string.reporte_vista_previa), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(archivo.nombreArchivo, style = MaterialTheme.typography.bodySmall, color = ColorMuted)
                Text(stringResource(R.string.reporte_filas_columnas, cuerpo.size, encabezado.size), style = MaterialTheme.typography.labelMedium, color = ColorTinta)
                Box(
                    Modifier
                        .heightIn(max = 320.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, ColorLineaSuave, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState()),
                ) {
                    Column {
                        FilaTabla(encabezado, esEncabezado = true)
                        cuerpo.take(FILAS_VISTA_PREVIA).forEachIndexed { i, fila ->
                            FilaTabla(fila, fondo = if (i % 2 == 1) ColorFondo else Color.White)
                        }
                    }
                }
                if (cuerpo.size > FILAS_VISTA_PREVIA) {
                    Text(stringResource(R.string.reporte_filas_mas, cuerpo.size - FILAS_VISTA_PREVIA), style = MaterialTheme.typography.bodySmall, color = ColorMuted)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = alCompartir,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ColorOro, contentColor = ColorTinta),
            ) { Text(stringResource(R.string.compartir), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(R.string.cerrar), color = ColorTinta) } },
    )
}

@Composable
private fun FilaTabla(celdas: List<String>, esEncabezado: Boolean = false, fondo: Color = Color.White) {
    Row(Modifier.background(if (esEncabezado) ColorTinta else fondo)) {
        celdas.forEach { celda ->
            Text(
                celda,
                color = if (esEncabezado) Color.White else ColorTinta,
                fontWeight = if (esEncabezado) FontWeight.Bold else FontWeight.Normal,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(110.dp).padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

/** Lector CSV sencillo: respeta comillas dobles y comas dentro de ellas. */
private fun leerCsv(texto: String): List<List<String>> =
    texto.lineSequence().filter { it.isNotBlank() }.map { linea ->
        val celdas = mutableListOf<String>()
        val actual = StringBuilder()
        var entreComillas = false
        var i = 0
        while (i < linea.length) {
            val c = linea[i]
            when {
                c == '"' && entreComillas && i + 1 < linea.length && linea[i + 1] == '"' -> { actual.append('"'); i++ }
                c == '"' -> entreComillas = !entreComillas
                c == ',' && !entreComillas -> { celdas += actual.toString(); actual.clear() }
                else -> actual.append(c)
            }
            i++
        }
        celdas += actual.toString()
        celdas.map { it.trim() }
    }.toList()
