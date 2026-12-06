package mx.finanzasmart.app.notificaciones.ui

import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.compartido.ui.ColorGrisClaro
import mx.finanzasmart.app.compartido.ui.ColorMuted
import mx.finanzasmart.app.compartido.ui.ColorOro
import mx.finanzasmart.app.compartido.ui.ColorOroFondo
import mx.finanzasmart.app.compartido.ui.ColorOroTexto
import mx.finanzasmart.app.compartido.ui.ColorTexto2
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.MensajeVacio
import mx.finanzasmart.app.compartido.ui.Panel
import mx.finanzasmart.app.compartido.ui.TituloSeccion
import mx.finanzasmart.app.compartido.ui.fechaCorta
import mx.finanzasmart.app.notificaciones.viewmodels.NotificacionesViewModel

@Composable
fun PantallaNotificaciones(vm: NotificacionesViewModel) {
    ContenidoCarga(vm.estado, vm::recargar) { datos ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { TituloSeccion(stringResource(R.string.notificaciones)) }
            if (datos.items.isEmpty()) item { MensajeVacio(stringResource(R.string.notificaciones_vacio)) }
            items(datos.items, key = { it.id }) { n ->
                // Las no leídas llevan franja dorada, como en el sitio web.
                Panel(Modifier.clickable { vm.marcarLeida(n) }, acento = if (n.leida) null else ColorOro, relleno = 14.dp) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(if (n.leida) ColorGrisClaro else ColorOroFondo),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (n.leida) Icons.Outlined.Notifications else Icons.Filled.Notifications,
                                if (n.leida) null else stringResource(R.string.notificacion_no_leida),
                                tint = if (n.leida) ColorMuted else ColorOroTexto,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(n.titulo, fontWeight = if (n.leida) FontWeight.SemiBold else FontWeight.Bold)
                            Text(n.mensaje, style = MaterialTheme.typography.bodyMedium, color = ColorTexto2)
                            Text(fechaCorta(n.creadaEn), style = MaterialTheme.typography.bodySmall, color = ColorMuted)
                        }
                    }
                }
            }
        }
    }
}
