package mx.finanzasmart.app.familia.ui

import mx.finanzasmart.app.compartido.ui.textoEstado
import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.compartido.ui.BotonPrincipal
import mx.finanzasmart.app.compartido.ui.ColorGrisClaro
import mx.finanzasmart.app.compartido.ui.ColorMuted
import mx.finanzasmart.app.compartido.ui.ColorOroClaro
import mx.finanzasmart.app.compartido.ui.ColorOroTexto
import mx.finanzasmart.app.compartido.ui.ColorTexto2
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.Panel
import mx.finanzasmart.app.compartido.ui.PanelDestacado
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.compartido.ui.TextoExito
import mx.finanzasmart.app.compartido.ui.fechaCorta
import mx.finanzasmart.app.familia.viewmodels.InvitacionViewModel

@Composable
fun PantallaInvitacion(vm: InvitacionViewModel, alTerminar: () -> Unit) {
    ContenidoCarga(vm.estado, vm::recargar) { inv ->
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PanelDestacado(Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Groups, null, tint = ColorOroClaro, modifier = Modifier.size(32.dp))
                Text(stringResource(R.string.invitacion_titulo), style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(stringResource(R.string.invitacion_detalle, inv.familia, textoEstado(inv.rol).lowercase()), color = ColorGrisClaro)
            }
            Panel {
                Text(stringResource(R.string.invitacion_enviada_a, inv.correoEnmascarado, fechaCorta(inv.expiraEn)), style = MaterialTheme.typography.bodyMedium, color = ColorTexto2)
                val resultado = vm.resultado
                when {
                    resultado != null -> {
                        TextoExito(resultado)
                        BotonPrincipal(stringResource(R.string.continuar), false, alTerminar)
                    }
                    inv.estado != "PENDIENTE" -> {
                        Text(stringResource(R.string.invitacion_no_disponible, textoEstado(inv.estado).lowercase()), color = ColorMuted)
                        BotonPrincipal(stringResource(R.string.volver), false, alTerminar)
                    }
                    else -> {
                        TextoError(vm.error)
                        BotonPrincipal(stringResource(R.string.aceptar_invitacion), vm.enviando, vm::aceptar)
                        TextButton(onClick = alTerminar, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text(stringResource(R.string.ahora_no), color = ColorOroTexto, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
