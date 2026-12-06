package mx.finanzasmart.app.consejos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.dinero
import mx.finanzasmart.app.consejos.viewmodels.ConsejosViewModel

@Composable
fun TarjetaConsejos(vm: ConsejosViewModel, moneda: String) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, null)
                Text("Consejos de ahorro", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp).weight(1f))
                IconButton(onClick = vm::recargar) { Icon(Icons.Filled.Refresh, "Actualizar") }
            }
            when (val e = vm.estado) {
                EstadoCarga.Cargando -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                is EstadoCarga.Error -> Text(e.mensaje)
                is EstadoCarga.Listo -> {
                    val r = e.datos
                    if (!r.disponible) Text(r.mensaje ?: "Registra más movimientos para recibir consejos.")
                    r.consejos.forEach { c ->
                        Column {
                            Text(c.titulo, fontWeight = FontWeight.SemiBold)
                            Text(c.mensaje, style = MaterialTheme.typography.bodyMedium)
                            c.ahorroMensualEstimado?.let {
                                Text("Ahorro estimado: ${dinero(it, moneda)} al mes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    val fuente = if (r.origen == "IA") "Generado con Google Gemini${r.modelo?.let { " ($it)" } ?: ""}" else "Generado con reglas a partir de tus datos"
                    Text(fuente + (r.aviso?.let { ". $it" } ?: ""), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
