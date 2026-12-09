package mx.finanzasmart.app.perfil.ui

import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.compartido.idioma.SelectorIdioma
import mx.finanzasmart.app.compartido.ui.Avatar
import mx.finanzasmart.app.compartido.ui.BotonPrincipal
import mx.finanzasmart.app.compartido.ui.BotonSecundario
import mx.finanzasmart.app.compartido.ui.CampoTexto
import mx.finanzasmart.app.compartido.ui.ColorGrisClaro
import mx.finanzasmart.app.compartido.ui.ColorOro
import mx.finanzasmart.app.compartido.ui.ColorTinta
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.Panel
import mx.finanzasmart.app.compartido.ui.PanelDestacado
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.compartido.ui.TextoExito
import mx.finanzasmart.app.perfil.viewmodels.PerfilViewModel

@Composable
fun PantallaPerfil(vm: PerfilViewModel) {
    ContenidoCarga(vm.estado, vm::recargar) { perfil ->
        var nombres by rememberSaveable(perfil) { mutableStateOf(perfil.nombres) }
        var apellidos by rememberSaveable(perfil) { mutableStateOf(perfil.apellidos) }
        var telefono by rememberSaveable(perfil) { mutableStateOf(perfil.telefono.orEmpty()) }
        var actual by rememberSaveable { mutableStateOf("") }
        var nueva by rememberSaveable { mutableStateOf("") }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PanelDestacado(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar("${perfil.nombres} ${perfil.apellidos}", tamano = 56.dp, fondo = ColorOro, texto = ColorTinta)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text("${perfil.nombres} ${perfil.apellidos}", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(perfil.correo, style = MaterialTheme.typography.bodyMedium, color = ColorGrisClaro)
                        Text(stringResource(R.string.perfil_moneda, perfil.monedaCodigo), style = MaterialTheme.typography.bodySmall, color = ColorGrisClaro)
                    }
                }
            }
            TextoExito(vm.mensaje)
            TextoError(vm.error)

            Panel {
                Text(stringResource(R.string.perfil_datos_personales), style = MaterialTheme.typography.titleMedium)
                CampoTexto(nombres, { nombres = it }, stringResource(R.string.campo_nombres))
                CampoTexto(apellidos, { apellidos = it }, stringResource(R.string.campo_apellidos))
                CampoTexto(telefono, { telefono = it }, stringResource(R.string.campo_telefono), teclado = KeyboardType.Phone)
                BotonPrincipal(stringResource(R.string.guardar_cambios), vm.enviando, { vm.guardar(nombres, apellidos, telefono) })
            }

            Panel {
                Text(stringResource(R.string.cambiar_contrasena), style = MaterialTheme.typography.titleMedium)
                CampoTexto(actual, { actual = it }, stringResource(R.string.contrasena_actual), contrasena = true)
                CampoTexto(nueva, { nueva = it }, stringResource(R.string.contrasena_nueva), contrasena = true)
                BotonPrincipal(stringResource(R.string.cambiar_contrasena), vm.enviando, { vm.cambiarContrasena(actual, nueva); actual = ""; nueva = "" })
            }

            Panel {
                Text(stringResource(R.string.idioma), style = MaterialTheme.typography.titleMedium)
                SelectorIdioma()
            }

            BotonSecundario(stringResource(R.string.cerrar_sesion), vm::cerrarSesion, Modifier.fillMaxWidth().padding(top = 8.dp), peligro = true)
        }
    }
}
