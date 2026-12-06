package mx.finanzasmart.app.metas.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.compartido.ui.BarraAvance
import mx.finanzasmart.app.compartido.ui.BotonPrincipal
import mx.finanzasmart.app.compartido.ui.CampoTexto
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.MensajeVacio
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.compartido.ui.dinero
import mx.finanzasmart.app.compartido.ui.fechaCorta
import mx.finanzasmart.app.metas.viewmodels.DialogoMeta
import mx.finanzasmart.app.metas.viewmodels.MetasViewModel

@Composable
fun PantallaMetas(vm: MetasViewModel, puedeEditar: Boolean) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.aviso) { vm.aviso?.let { snackbar.showSnackbar(it); vm.aviso = null } }

    Scaffold(
        // La barra superior e inferior ya las pone la pantalla principal.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (puedeEditar) FloatingActionButton(onClick = { vm.abrir(DialogoMeta.Nueva()) }) { Icon(Icons.Filled.Add, "Nueva meta") }
        },
    ) { relleno ->
        ContenidoCarga(vm.estado, vm::recargar) { metas ->
            LazyColumn(Modifier.fillMaxSize().padding(relleno), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (metas.isEmpty()) item { MensajeVacio("Define una meta de ahorro, por ejemplo un viaje o un fondo de emergencia.") }
                items(metas, key = { it.id }) { meta ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(meta.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                AssistChip(onClick = {}, label = { Text(meta.estado.lowercase().replaceFirstChar { it.uppercase() }) })
                            }
                            BarraAvance(meta.porcentaje, umbral = 101)
                            Text("${dinero(meta.aportado, meta.monedaCodigo)} de ${dinero(meta.montoObjetivo, meta.monedaCodigo)} (${"%.0f".format(meta.porcentaje)} %)")
                            meta.fechaLimite?.let { Text("Fecha límite: ${fechaCorta(it)} · faltan ${dinero(meta.restante, meta.monedaCodigo)}", style = MaterialTheme.typography.bodySmall) }
                            if (puedeEditar && meta.estado == "ACTIVA") {
                                OutlinedButton(onClick = { vm.abrir(DialogoMeta.Aportar(meta)) }, modifier = Modifier.padding(top = 8.dp)) { Text("Aportar") }
                            }
                        }
                    }
                }
            }
        }
    }

    val d = vm.dialogo ?: return
    AlertDialog(
        onDismissRequest = { vm.abrir(null) },
        title = { Text(if (d is DialogoMeta.Aportar) "Aportar a «${d.meta.nombre}»" else "Nueva meta de ahorro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (d) {
                    is DialogoMeta.Nueva -> {
                        CampoTexto(d.nombre, { vm.editarDialogo(d.copy(nombre = it)) }, "Nombre")
                        CampoTexto(d.monto, { vm.editarDialogo(d.copy(monto = it)) }, "Monto objetivo", teclado = KeyboardType.Decimal)
                        CampoTexto(d.fecha, { vm.editarDialogo(d.copy(fecha = it)) }, "Fecha límite (AAAA-MM-DD)")
                    }
                    is DialogoMeta.Aportar -> {
                        Text("Faltan ${dinero(d.meta.restante, d.meta.monedaCodigo)}")
                        CampoTexto(d.monto, { vm.editarDialogo(d.copy(monto = it)) }, "Monto", teclado = KeyboardType.Decimal)
                        CampoTexto(d.nota, { vm.editarDialogo(d.copy(nota = it)) }, "Nota (opcional)")
                    }
                }
                TextoError(vm.error)
            }
        },
        confirmButton = { BotonPrincipal("Guardar", vm.enviando, vm::guardar) },
        dismissButton = { TextButton(onClick = { vm.abrir(null) }) { Text("Cancelar") } },
    )
}
