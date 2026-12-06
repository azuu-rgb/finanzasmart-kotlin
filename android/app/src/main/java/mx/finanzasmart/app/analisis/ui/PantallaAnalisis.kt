package mx.finanzasmart.app.analisis.ui

import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.analisis.viewmodels.AnalisisViewModel
import mx.finanzasmart.app.compartido.ui.BarraAvance
import mx.finanzasmart.app.compartido.ui.BarraMes
import mx.finanzasmart.app.compartido.ui.BotonSecundario
import mx.finanzasmart.app.compartido.ui.ColorGasto
import mx.finanzasmart.app.compartido.ui.ColorGrisClaro
import mx.finanzasmart.app.compartido.ui.ColorMenta
import mx.finanzasmart.app.compartido.ui.ColorMuted
import mx.finanzasmart.app.compartido.ui.ColorOro
import mx.finanzasmart.app.compartido.ui.ColorOroTexto
import mx.finanzasmart.app.compartido.ui.ColorTexto2
import mx.finanzasmart.app.compartido.ui.ColorTinta
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.Dato
import mx.finanzasmart.app.compartido.ui.Etiqueta
import mx.finanzasmart.app.compartido.ui.EstiloEtiqueta
import mx.finanzasmart.app.compartido.ui.GraficaBarras
import mx.finanzasmart.app.compartido.ui.GraficaDona
import mx.finanzasmart.app.compartido.ui.Leyenda
import mx.finanzasmart.app.compartido.ui.Panel
import mx.finanzasmart.app.compartido.ui.PanelDestacado
import mx.finanzasmart.app.compartido.ui.SegmentoDona
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.compartido.ui.TituloSeccion
import mx.finanzasmart.app.compartido.ui.TonoEtiqueta
import mx.finanzasmart.app.compartido.ui.colorSerie
import mx.finanzasmart.app.compartido.ui.dinero
import mx.finanzasmart.app.compartido.ui.mesCorto
import mx.finanzasmart.app.consejos.ui.TarjetaConsejos
import mx.finanzasmart.app.consejos.viewmodels.ConsejosViewModel

@Composable
fun PantallaAnalisis(vm: AnalisisViewModel, consejos: ConsejosViewModel, moneda: String) {
    val contexto = LocalContext.current

    // Antes de compartir el CSV se muestra una vista previa del reporte.
    vm.csv?.let { archivo ->
        VistaPreviaReporte(
            archivo = archivo,
            alCompartir = {
                val envio = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_SUBJECT, archivo.nombreArchivo)
                    putExtra(Intent.EXTRA_TEXT, archivo.contenido)
                }
                contexto.startActivity(Intent.createChooser(envio, contexto.getString(R.string.compartir_reporte)))
                vm.csv = null
            },
            alCerrar = { vm.csv = null },
        )
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TarjetaConsejos(consejos, moneda)
        TextoError(vm.aviso)
        ContenidoCarga(vm.estado, vm::recargar) { datos ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val categorias = datos.categorias.categorias
                PanelDestacado(Modifier.fillMaxWidth()) {
                    Text(stringResource(if (vm.tipo == "GASTO") R.string.analisis_gastos_mes else R.string.analisis_ingresos_mes), style = EstiloEtiqueta, color = ColorMenta)
                    Text(dinero(datos.categorias.total, moneda), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text(stringResource(R.string.analisis_n_categorias, categorias.size), style = MaterialTheme.typography.bodySmall, color = ColorGrisClaro)
                }

                // Reparto por categoría: dona + leyenda + barras.
                Panel {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(vm.tipo == "GASTO", { vm.cambiarTipo("GASTO") }, { Text(stringResource(R.string.gastos)) })
                        FilterChip(vm.tipo == "INGRESO", { vm.cambiarTipo("INGRESO") }, { Text(stringResource(R.string.ingresos)) })
                    }
                    Text(stringResource(R.string.analisis_por_categoria), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                    if (categorias.isEmpty()) {
                        Text(stringResource(R.string.analisis_sin_movimientos), color = ColorMuted)
                    } else {
                        val segmentos = categorias.mapIndexed { i, c -> SegmentoDona(c.categoriaNombre, c.total, colorSerie(i)) }
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            GraficaDona(
                                segmentos,
                                centro = "${"%.0f".format(categorias.first().porcentaje)}%",
                                subtitulo = categorias.first().categoriaNombre,
                            )
                            Leyenda(segmentos.take(6).map { it.etiqueta to it.color }, Modifier.weight(1f))
                        }
                    }
                    categorias.forEachIndexed { i, c ->
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(c.categoriaNombre, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("${dinero(c.total, moneda)} · ${"%.0f".format(c.porcentaje)} %", color = ColorMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        BarraAvance(c.porcentaje, color = colorSerie(i))
                    }
                    BotonSecundario(stringResource(R.string.analisis_exportar), vm::exportar, Modifier.fillMaxWidth().padding(top = 8.dp))
                }

                // Gasto mensual: histórico (barras sólidas) + proyección (punteadas) y promedio.
                Panel {
                    Text(stringResource(R.string.analisis_gasto_proyeccion), style = MaterialTheme.typography.titleMedium)
                    val p = datos.proyeccion
                    if (!p.disponible) {
                        Text(p.mensaje ?: stringResource(R.string.analisis_sin_historial), color = ColorTexto2)
                    } else {
                        val barras = p.historico.takeLast(6).map { BarraMes(mesCorto(it.mes), it.gasto) } +
                            p.proyeccion.map { BarraMes(mesCorto(it.mes), it.gastoProyectado, estimada = true) }
                        if (barras.isNotEmpty()) {
                            GraficaBarras(barras, Modifier.padding(top = 8.dp), promedio = p.promedioMensual)
                            Leyenda(
                                listOf(stringResource(R.string.analisis_real) to ColorTinta, stringResource(R.string.analisis_proyectado) to ColorOro) +
                                    (if (p.promedioMensual != null) listOf(stringResource(R.string.analisis_promedio) to ColorOroTexto) else emptyList()),
                                Modifier.padding(top = 4.dp),
                            )
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            p.promedioMensual?.let { Dato(stringResource(R.string.analisis_promedio_mensual), dinero(it, moneda), Modifier.weight(1f)) }
                            p.proyeccion.firstOrNull()?.let {
                                Dato(stringResource(R.string.analisis_proximo_mes), dinero(it.gastoProyectado, moneda), Modifier.weight(1f), color = ColorGasto)
                            }
                        }
                        p.resumen?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = ColorMuted, modifier = Modifier.padding(top = 4.dp)) }
                    }
                }

                TituloSeccion(stringResource(R.string.analisis_recomendaciones))
                if (datos.recomendaciones.isEmpty()) Text(datos.mensajeRecomendaciones ?: stringResource(R.string.analisis_sin_recomendaciones), color = ColorMuted)
                datos.recomendaciones.forEach { r ->
                    val (acento, tono, nombre) = when (r.severidad) {
                        "CRITICA" -> Triple(ColorGasto, TonoEtiqueta.ERROR, stringResource(R.string.prioridad_critica))
                        "AVISO" -> Triple(ColorOro, TonoEtiqueta.AVISO, stringResource(R.string.prioridad_aviso))
                        else -> Triple(ColorMuted, TonoEtiqueta.NEUTRO, stringResource(R.string.prioridad_info))
                    }
                    Panel(acento = acento) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Etiqueta(nombre, tono)
                            Text(r.titulo, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        }
                        Text(r.mensaje, style = MaterialTheme.typography.bodyMedium, color = ColorTexto2)
                        TextButton(onClick = { vm.descartar(r) }, modifier = Modifier.align(Alignment.End)) {
                            Text(stringResource(R.string.descartar), color = ColorOroTexto, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
