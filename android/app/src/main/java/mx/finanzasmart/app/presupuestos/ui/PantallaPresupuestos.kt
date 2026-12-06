package mx.finanzasmart.app.presupuestos.ui

import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import mx.finanzasmart.app.compartido.ui.BarraApilada
import mx.finanzasmart.app.compartido.ui.BotonAgregar
import mx.finanzasmart.app.compartido.ui.Leyenda
import mx.finanzasmart.app.compartido.ui.SegmentoDona
import mx.finanzasmart.app.compartido.ui.colorSerie
import mx.finanzasmart.app.compartido.ui.ColorGrisClaro
import mx.finanzasmart.app.compartido.ui.ColorLineaSuave
import mx.finanzasmart.app.compartido.ui.ColorMenta
import mx.finanzasmart.app.compartido.ui.ColorMuted
import mx.finanzasmart.app.compartido.ui.ColorTexto2
import mx.finanzasmart.app.compartido.ui.ColorTinta
import mx.finanzasmart.app.compartido.ui.Etiqueta
import mx.finanzasmart.app.compartido.ui.EstiloEtiqueta
import mx.finanzasmart.app.compartido.ui.Panel
import mx.finanzasmart.app.compartido.ui.PanelDestacado
import mx.finanzasmart.app.compartido.ui.TonoEtiqueta
import mx.finanzasmart.app.compartido.ui.colorConsumo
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
import androidx.compose.material3.AlertDialog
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
            if (puedeEditar) BotonAgregar(stringResource(R.string.presupuestos_nuevo), vm::abrirNuevo)
        },
    ) { relleno ->
        Column(Modifier.fillMaxSize().padding(relleno)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, ColorLineaSuave, CircleShape),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = { vm.moverPeriodo(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.mes_anterior)) }
                Text(stringResource(R.string.presupuestos_periodo, vm.periodo), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { vm.moverPeriodo(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.mes_siguiente)) }
            }
            ContenidoCarga(vm.estado, vm::recargar) { lista ->
                LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (lista.isEmpty()) {
                        item { MensajeVacio(stringResource(R.string.presupuestos_vacio)) }
                    } else {
                        item {
                            val gastado = lista.sumOf { it.gastado }
                            val limite = lista.sumOf { it.limite }
                            PanelDestacado(Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.presupuestos_gastado_mes), style = EstiloEtiqueta, color = ColorMenta)
                                Text(dinero(gastado, moneda), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                                Text(stringResource(R.string.presupuestos_de_presupuestados, dinero(limite, moneda)), style = MaterialTheme.typography.bodySmall, color = ColorGrisClaro)
                                BarraAvance(if (limite > 0) gastado / limite * 100 else 0.0)
                            }
                        }
                        item {
                            // Reparto del gasto entre categorías (`.grafico-apilado` del sitio web).
                            val segmentos = lista.mapIndexed { i, p -> SegmentoDona(p.categoriaNombre, p.gastado, colorSerie(i)) }
                            if (segmentos.any { it.valor > 0 }) {
                                Panel {
                                    Text(stringResource(R.string.presupuestos_en_que_se_va), style = MaterialTheme.typography.titleMedium)
                                    BarraApilada(segmentos, Modifier.padding(vertical = 6.dp))
                                    Leyenda(segmentos.filter { it.valor > 0 }.map { "${it.etiqueta} · ${dinero(it.valor, moneda)}" to it.color })
                                }
                            }
                        }
                    }
                    items(lista, key = { it.id }) { p ->
                        val color = colorConsumo(p.porcentajeConsumo, p.umbralAlertaPct)
                        Panel(Modifier.clickable(enabled = puedeEditar) { vm.abrirEdicion(p) }) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
                                Text(p.categoriaNombre, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                when {
                                    p.porcentajeConsumo >= 100 -> Etiqueta(stringResource(R.string.presupuesto_excedido), TonoEtiqueta.ERROR)
                                    p.porcentajeConsumo >= p.umbralAlertaPct -> Etiqueta(stringResource(R.string.presupuesto_cerca_limite), TonoEtiqueta.AVISO)
                                    else -> Etiqueta(stringResource(R.string.presupuesto_en_orden), TonoEtiqueta.EXITO)
                                }
                            }
                            BarraAvance(p.porcentajeConsumo, p.umbralAlertaPct)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.monto_de_monto, dinero(p.gastado, moneda), dinero(p.limite, moneda)), style = MaterialTheme.typography.bodyMedium, color = ColorTexto2)
                                Text("${"%.0f".format(p.porcentajeConsumo)} %", fontWeight = FontWeight.Bold)
                            }
                            Text(stringResource(R.string.presupuesto_alerta_al, p.umbralAlertaPct), style = MaterialTheme.typography.bodySmall, color = ColorMuted)
                        }
                    }
                }
            }
        }
    }
    val f = vm.formulario ?: return
    AlertDialog(
        onDismissRequest = vm::cerrar,
        containerColor = Color.White,
        title = { Text(if (f.editando != null) stringResource(R.string.presupuestos_editar, f.editando.categoriaNombre) else stringResource(R.string.presupuestos_nuevo_periodo, vm.periodo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (f.editando == null) {
                    Selector(stringResource(R.string.campo_categoria_gasto), vm.categorias, f.categoria, { it.nombre }, { c -> vm.editar { copy(categoria = c) } })
                }
                CampoTexto(f.limite, { v -> vm.editar { copy(limite = v) } }, stringResource(R.string.campo_limite_mensual), teclado = KeyboardType.Decimal)
                CampoTexto(f.umbral, { v -> vm.editar { copy(umbral = v.filter(Char::isDigit).take(3)) } }, stringResource(R.string.campo_avisarme_al), teclado = KeyboardType.Number)
                TextoError(vm.error)
            }
        },
        confirmButton = { BotonPrincipal(stringResource(R.string.guardar), vm.enviando, vm::guardar) },
        dismissButton = { TextButton(onClick = vm::cerrar) { Text(stringResource(R.string.cancelar), color = ColorTinta) } },
    )
}
