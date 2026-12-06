package mx.finanzasmart.app.perfil.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.compartido.ui.BotonPrincipal
import mx.finanzasmart.app.compartido.ui.CampoTexto
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.perfil.viewmodels.PerfilViewModel

@Composable
fun PantallaPerfil(vm: PerfilViewModel) {
    ContenidoCarga(vm.estado, vm::recargar) { perfil ->
        var nombres by rememberSaveable(perfil) { mutableStateOf(perfil.nombres) }
        var apellidos by rememberSaveable(perfil) { mutableStateOf(perfil.apellidos) }
        var telefono by rememberSaveable(perfil) { mutableStateOf(perfil.telefono.orEmpty()) }
        var actual by rememberSaveable { mutableStateOf("") }
        var nueva by rememberSaveable { mutableStateOf("") }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(perfil.correo, style = MaterialTheme.typography.titleMedium)
            Text("Moneda: ${perfil.monedaCodigo}", style = MaterialTheme.typography.bodySmall)
            CampoTexto(nombres, { nombres = it }, "Nombre(s)")
            CampoTexto(apellidos, { apellidos = it }, "Apellidos")
            CampoTexto(telefono, { telefono = it }, "Teléfono", teclado = KeyboardType.Phone)
            BotonPrincipal("Guardar cambios", vm.enviando, { vm.guardar(nombres, apellidos, telefono) })

            Text("Cambiar contraseña", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
            CampoTexto(actual, { actual = it }, "Contraseña actual", contrasena = true)
            CampoTexto(nueva, { nueva = it }, "Nueva contraseña", contrasena = true)
            BotonPrincipal("Cambiar contraseña", vm.enviando, { vm.cambiarContrasena(actual, nueva); actual = ""; nueva = "" })

            vm.mensaje?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            TextoError(vm.error)
            OutlinedButton(onClick = vm::cerrarSesion, modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) { Text("Cerrar sesión") }
        }
    }
}
