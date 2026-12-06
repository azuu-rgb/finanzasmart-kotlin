package mx.finanzasmart.app.movimientos.ui

import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import mx.finanzasmart.app.compartido.ui.BotonAgregar
import mx.finanzasmart.app.compartido.ui.ColorGrisClaro
import mx.finanzasmart.app.compartido.ui.ColorMenta
import mx.finanzasmart.app.compartido.ui.ColorMuted
import mx.finanzasmart.app.compartido.ui.ColorTinta
import mx.finanzasmart.app.compartido.ui.EstiloEtiqueta
import mx.finanzasmart.app.compartido.ui.IconoMovimiento
import mx.finanzasmart.app.compartido.ui.Panel
import mx.finanzasmart.app.compartido.ui.PanelDestacado
import mx.finanzasmart.app.compartido.ui.TituloSeccion
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.compartido.ui.BotonPrincipal
import mx.finanzasmart.app.compartido.ui.CampoTexto
import mx.finanzasmart.app.compartido.ui.ColorGasto
import mx.finanzasmart.app.compartido.ui.ColorIngreso
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.DialogoConfirmar
import mx.finanzasmart.app.compartido.ui.MensajeVacio
import mx.finanzasmart.app.compartido.ui.Selector
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.compartido.ui.dinero
import mx.finanzasmart.app.compartido.ui.fechaCorta
import mx.finanzasmart.app.movimientos.entities.Movimiento
import mx.finanzasmart.app.movimientos.viewmodels.MovimientosViewModel

@Composable
fun PantallaMovimientos(vm: MovimientosViewModel, puedeEditar: Boolean) {
    val snackbar = remember { SnackbarHostState() }
    var porEliminar by remember { mutableStateOf<Movimiento?>(null) }

    LaunchedEffect(vm.aviso) {
        vm.aviso?.let { snackbar.showSnackbar(it); vm.aviso = null }
    }

    Scaffold(
        // La barra superior e inferior ya las pone la pantalla principal.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (puedeEditar) BotonAgregar(stringResource(R.string.movimientos_nuevo), vm::abrirFormulario)
        },
    ) { relleno ->
        ContenidoCarga(vm.estado, vm::recargar) { datos ->
            LazyColumn(
                Modifier.fillMaxSize().padding(relleno),
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(datos.cuentas, key = { it.id }) { cuenta ->
                            PanelDestacado(Modifier.width(190.dp)) {
                                Text(cuenta.nombre.uppercase(), style = EstiloEtiqueta, color = ColorMenta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    dinero(cuenta.saldoActual, cuenta.monedaCodigo),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                )
                                Text(stringResource(R.string.saldo_disponible), style = MaterialTheme.typography.bodySmall, color = ColorGrisClaro)
                            }
                        }
                    }
                }
                item {
                    TituloSeccion(stringResource(R.string.seccion_movimientos), Modifier.padding(horizontal = 16.dp))
                }
                item {
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(vm.filtro == null, { vm.filtrar(null) }, { Text(stringResource(R.string.filtro_todos)) })
                        FilterChip(vm.filtro == "INGRESO", { vm.filtrar("INGRESO") }, { Text(stringResource(R.string.ingresos)) })
                        FilterChip(vm.filtro == "GASTO", { vm.filtrar("GASTO") }, { Text(stringResource(R.string.gastos)) })
                    }
                }
                if (datos.movimientos.isEmpty()) item { MensajeVacio(stringResource(R.string.movimientos_vacio)) }
                items(datos.movimientos, key = { it.id }) { m ->
                    Panel(Modifier.padding(horizontal = 16.dp), relleno = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconoMovimiento(m.esIngreso)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    m.descripcion ?: m.categoriaNombre ?: m.tipo,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    listOfNotNull(m.categoriaNombre, m.cuentaNombre, fechaCorta(m.fechaOperacion), m.integrante).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ColorMuted,
                                )
                            }
                            Text(
                                (if (m.esIngreso) "+" else "−") + dinero(m.monto, m.monedaCodigo),
                                color = if (m.esIngreso) ColorIngreso else ColorGasto,
                                fontWeight = FontWeight.Bold,
                            )
                            if (puedeEditar) {
                                IconButton(onClick = { porEliminar = m }) { Icon(Icons.Outlined.Delete, stringResource(R.string.eliminar), tint = ColorMuted) }
                            }
                        }
                    }
                }
            }
        }
    }

    porEliminar?.let { m ->
        DialogoConfirmar(
            stringResource(R.string.movimientos_eliminar_titulo),
            stringResource(R.string.movimientos_eliminar_mensaje, m.descripcion ?: m.categoriaNombre.orEmpty(), dinero(m.monto, m.monedaCodigo)),
            alConfirmar = { vm.eliminar(m) },
            alCerrar = { porEliminar = null },
        )
    }
    if (vm.formulario != null) DialogoMovimiento(vm)
}

@Composable
private fun DialogoMovimiento(vm: MovimientosViewModel) {
    val f = vm.formulario ?: return
    val cuentas = (vm.estado as? mx.finanzasmart.app.compartido.ui.EstadoCarga.Listo)?.datos?.cuentas.orEmpty()
    AlertDialog(
        onDismissRequest = vm::cerrarFormulario,
        containerColor = Color.White,
        title = { Text(stringResource(R.string.movimientos_nuevo), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(f.tipo == "GASTO", { vm.editar { copy(tipo = "GASTO") } }, { Text(stringResource(R.string.gasto)) })
                    FilterChip(f.tipo == "INGRESO", { vm.editar { copy(tipo = "INGRESO") } }, { Text(stringResource(R.string.ingreso)) })
                }
                CampoTexto(f.monto, { v -> vm.editar { copy(monto = v) } }, stringResource(R.string.campo_monto), teclado = KeyboardType.Decimal)
                Selector(stringResource(R.string.campo_categoria), vm.categorias, f.categoria, { it.nombre }, { c -> vm.editar { copy(categoria = c) } }, Modifier.fillMaxWidth())
                Selector(stringResource(R.string.campo_cuenta), cuentas, f.cuenta, { it.nombre }, { c -> vm.editar { copy(cuenta = c) } }, Modifier.fillMaxWidth())
                CampoTexto(f.fecha, { v -> vm.editar { copy(fecha = v) } }, stringResource(R.string.campo_fecha))
                CampoTexto(f.descripcion, { v -> vm.editar { copy(descripcion = v) } }, stringResource(R.string.campo_descripcion_opcional))
                TextoError(vm.error)
            }
        },
        confirmButton = { BotonPrincipal(stringResource(R.string.guardar), vm.enviando, vm::guardar) },
        dismissButton = { TextButton(onClick = vm::cerrarFormulario) { Text(stringResource(R.string.cancelar), color = ColorTinta) } },
    )
}
