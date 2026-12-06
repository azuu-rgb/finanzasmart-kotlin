package mx.finanzasmart.app.familia.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.compartido.ui.BotonPrincipal
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.compartido.ui.fechaCorta
import mx.finanzasmart.app.familia.viewmodels.InvitacionViewModel

@Composable
fun PantallaInvitacion(vm: InvitacionViewModel, alTerminar: () -> Unit) {
    ContenidoCarga(vm.estado, vm::recargar) { inv ->
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Invitación familiar", style = MaterialTheme.typography.titleLarge)
            Text("Te invitaron a «${inv.familia}» como ${inv.rol.lowercase()}.")
            Text("Enviada a ${inv.correoEnmascarado}. Vence el ${fechaCorta(inv.expiraEn)}.", style = MaterialTheme.typography.bodySmall)
            val resultado = vm.resultado
            when {
                resultado != null -> {
                    Text(resultado, color = MaterialTheme.colorScheme.primary)
                    BotonPrincipal("Continuar", false, alTerminar)
                }
                inv.estado != "PENDIENTE" -> {
                    Text("Esta invitación ya no está disponible (${inv.estado.lowercase()}).")
                    BotonPrincipal("Volver", false, alTerminar)
                }
                else -> {
                    TextoError(vm.error)
                    BotonPrincipal("Aceptar invitación", vm.enviando, vm::aceptar)
                    TextButton(onClick = alTerminar) { Text("Ahora no") }
                }
            }
        }
    }
}
