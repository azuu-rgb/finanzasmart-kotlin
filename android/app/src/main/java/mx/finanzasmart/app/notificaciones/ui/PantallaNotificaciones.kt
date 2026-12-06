package mx.finanzasmart.app.notificaciones.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.MensajeVacio
import mx.finanzasmart.app.compartido.ui.fechaCorta
import mx.finanzasmart.app.notificaciones.viewmodels.NotificacionesViewModel

@Composable
fun PantallaNotificaciones(vm: NotificacionesViewModel) {
    ContenidoCarga(vm.estado, vm::recargar) { datos ->
        LazyColumn(Modifier.fillMaxSize()) {
            if (datos.items.isEmpty()) item { MensajeVacio("No tienes notificaciones.") }
            items(datos.items, key = { it.id }) { n ->
                ListItem(
                    modifier = Modifier.clickable { vm.marcarLeida(n) },
                    headlineContent = { Text(n.titulo, fontWeight = if (n.leida) FontWeight.Normal else FontWeight.Bold) },
                    supportingContent = { Text("${n.mensaje}\n${fechaCorta(n.creadaEn)}") },
                    leadingContent = {
                        if (!n.leida) Icon(Icons.Filled.Circle, "No leída", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(10.dp))
                    },
                )
                HorizontalDivider()
            }
        }
    }
}
