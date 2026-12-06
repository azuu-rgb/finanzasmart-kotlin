package mx.finanzasmart.app.analisis.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.analisis.viewmodels.AnalisisViewModel
import mx.finanzasmart.app.compartido.ui.BarraAvance
import mx.finanzasmart.app.compartido.ui.ColorGasto
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.dinero
import mx.finanzasmart.app.consejos.ui.TarjetaConsejos
import mx.finanzasmart.app.consejos.viewmodels.ConsejosViewModel

@Composable
fun PantallaAnalisis(vm: AnalisisViewModel, consejos: ConsejosViewModel, moneda: String) {
    val contexto = LocalContext.current
    LaunchedEffect(vm.csv) {
        val archivo = vm.csv ?: return@LaunchedEffect
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, archivo.nombreArchivo)
            putExtra(Intent.EXTRA_TEXT, archivo.contenido)
        }
        contexto.startActivity(Intent.createChooser(envio, "Compartir reporte"))
        vm.csv = null
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TarjetaConsejos(consejos, moneda)
        vm.aviso?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        ContenidoCarga(vm.estado, vm::recargar) { datos ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(vm.tipo == "GASTO", { vm.cambiarTipo("GASTO") }, { Text("Gastos") })
                            FilterChip(vm.tipo == "INGRESO", { vm.cambiarTipo("INGRESO") }, { Text("Ingresos") })
                        }
                        Text("Este mes: ${dinero(datos.categorias.total, moneda)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp))
                        if (datos.categorias.categorias.isEmpty()) Text("Sin movimientos este mes.")
                        datos.categorias.categorias.forEach { c ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(c.categoriaNombre)
                                Text("${dinero(c.total, moneda)} (${"%.0f".format(c.porcentaje)} %)")
                            }
                            BarraAvance(c.porcentaje, umbral = 101)
                        }
                        OutlinedButton(onClick = vm::exportar, modifier = Modifier.padding(top = 8.dp)) { Text("Exportar CSV") }
                    }
                }

                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Proyección de gastos", style = MaterialTheme.typography.titleMedium)
                        val p = datos.proyeccion
                        if (!p.disponible) {
                            Text(p.mensaje ?: "Aún no hay suficiente historial.")
                        } else {
                            p.promedioMensual?.let { Text("Promedio mensual: ${dinero(it, moneda)}") }
                            p.proyeccion.forEach { Text("${it.mes}: ${dinero(it.gastoProyectado, moneda)}", color = ColorGasto) }
                            p.resumen?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
                        }
                    }
                }

                Text("Recomendaciones", style = MaterialTheme.typography.titleMedium)
                if (datos.recomendaciones.isEmpty()) Text(datos.mensajeRecomendaciones ?: "Sin recomendaciones por ahora.")
                datos.recomendaciones.forEach { r ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                r.titulo,
                                fontWeight = FontWeight.SemiBold,
                                color = if (r.severidad == "CRITICA") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(r.mensaje, style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { vm.descartar(r) }) { Text("Descartar") }
                        }
                    }
                }
            }
        }
    }
}
