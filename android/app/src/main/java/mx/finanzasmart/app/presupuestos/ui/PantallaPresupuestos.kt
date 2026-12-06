package mx.finanzasmart.app.presupuestos.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import mx.finanzasmart.app.compartido.ui.Selector
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.compartido.ui.dinero
import mx.finanzasmart.app.presupuestos.viewmodels.PresupuestosViewModel

@Composable
fun PantallaPresupuestos(vm: PresupuestosViewModel, puedeEditar: Boolean, moneda: String) {
    Scaffold(
        // La barra superior e inferior ya las pone la pantalla principal.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (puedeEditar) FloatingActionButton(onClick = vm::abrirNuevo) { Icon(Icons.Filled.Add, "Nuevo presupuesto") }
        },
    ) { relleno ->
        Column(Modifier.fillMaxSize().padding(relleno)) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = { vm.moverPeriodo(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior") }
                Text("Periodo ${vm.periodo}", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { vm.moverPeriodo(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente") }
            }
            ContenidoCarga(vm.estado, vm::recargar) { lista ->
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (lista.isEmpty()) item { MensajeVacio("No hay presupuestos para este mes. Crea uno por categoría para recibir alertas.") }
                    items(lista, key = { it.id }) { p ->
                        Card(Modifier.fillMaxWidth().clickable(enabled = puedeEditar) { vm.abrirEdicion(p) }) {
                            Column(Modifier.padding(16.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(p.categoriaNombre, fontWeight = FontWeight.SemiBold)
                                    Text("${"%.0f".format(p.porcentajeConsumo)} %")
                                }
                                BarraAvance(p.porcentajeConsumo, p.umbralAlertaPct)
                                Text(
                                    "${dinero(p.gastado, moneda)} de ${dinero(p.limite, moneda)} · alerta al ${p.umbralAlertaPct} %",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    val f = vm.formulario ?: return
    AlertDialog(
        onDismissRequest = vm::cerrar,
        title = { Text(if (f.editando != null) "Editar ${f.editando.categoriaNombre}" else "Nuevo presupuesto (${vm.periodo})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (f.editando == null) {
                    Selector("Categoría de gasto", vm.categorias, f.categoria, { it.nombre }, { c -> vm.editar { copy(categoria = c) } })
                }
                CampoTexto(f.limite, { v -> vm.editar { copy(limite = v) } }, "Límite mensual", teclado = KeyboardType.Decimal)
                CampoTexto(f.umbral, { v -> vm.editar { copy(umbral = v.filter(Char::isDigit).take(3)) } }, "Avisarme al (%)", teclado = KeyboardType.Number)
                TextoError(vm.error)
            }
        },
        confirmButton = { BotonPrincipal("Guardar", vm.enviando, vm::guardar) },
        dismissButton = { TextButton(onClick = vm::cerrar) { Text("Cancelar") } },
    )
}
