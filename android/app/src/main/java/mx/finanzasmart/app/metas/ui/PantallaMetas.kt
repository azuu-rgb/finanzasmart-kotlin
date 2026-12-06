package mx.finanzasmart.app.metas.ui

import mx.finanzasmart.app.compartido.ui.textoEstado
import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import mx.finanzasmart.app.compartido.ui.AnilloProgreso
import mx.finanzasmart.app.compartido.ui.BotonAgregar
import mx.finanzasmart.app.compartido.ui.ColorIngreso
import mx.finanzasmart.app.compartido.ui.ColorMuted
import mx.finanzasmart.app.compartido.ui.ColorOro
import mx.finanzasmart.app.compartido.ui.ColorTinta
import mx.finanzasmart.app.compartido.ui.Etiqueta
import mx.finanzasmart.app.compartido.ui.Panel
import mx.finanzasmart.app.compartido.ui.TituloSeccion
import mx.finanzasmart.app.compartido.ui.TonoEtiqueta
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
            if (puedeEditar) BotonAgregar(stringResource(R.string.metas_nueva)) { vm.abrir(DialogoMeta.Nueva()) }
        },
    ) { relleno ->
        ContenidoCarga(vm.estado, vm::recargar) { metas ->
            LazyColumn(
                Modifier.fillMaxSize().padding(relleno),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { TituloSeccion(stringResource(R.string.metas_titulo)) }
                if (metas.isEmpty()) item { MensajeVacio(stringResource(R.string.metas_vacio)) }
                items(metas, key = { it.id }) { meta ->
                    Panel {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(meta.nombre, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Etiqueta(
                                textoEstado(meta.estado),
                                when (meta.estado) {
                                    "ACTIVA", "LOGRADA" -> TonoEtiqueta.EXITO
                                    "PAUSADA" -> TonoEtiqueta.AVISO
                                    else -> TonoEtiqueta.NEUTRO
                                },
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            AnilloProgreso(meta.porcentaje, color = if (meta.porcentaje >= 100) ColorIngreso else ColorOro)
                            Column(Modifier.weight(1f)) {
                                Text(dinero(meta.aportado, meta.monedaCodigo), style = MaterialTheme.typography.titleLarge)
                                Text(stringResource(R.string.metas_de_objetivo, dinero(meta.montoObjetivo, meta.monedaCodigo)), color = ColorMuted, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        BarraAvance(meta.porcentaje, umbral = 101, color = ColorOro)
                        meta.fechaLimite?.let {
                            Text(
                                stringResource(R.string.metas_fecha_limite_faltan, fechaCorta(it), dinero(meta.restante, meta.monedaCodigo)),
                                style = MaterialTheme.typography.bodySmall,
                                color = ColorMuted,
                            )
                        }
                        if (puedeEditar && meta.estado == "ACTIVA") {
                            BotonPrincipal(stringResource(R.string.aportar), false, { vm.abrir(DialogoMeta.Aportar(meta)) }, Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
    }

    val d = vm.dialogo ?: return
    AlertDialog(
        onDismissRequest = { vm.abrir(null) },
        containerColor = Color.White,
        title = { Text(if (d is DialogoMeta.Aportar) stringResource(R.string.metas_aportar_a, d.meta.nombre) else stringResource(R.string.metas_nueva_titulo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (d) {
                    is DialogoMeta.Nueva -> {
                        CampoTexto(d.nombre, { vm.editarDialogo(d.copy(nombre = it)) }, stringResource(R.string.campo_nombre))
                        CampoTexto(d.monto, { vm.editarDialogo(d.copy(monto = it)) }, stringResource(R.string.campo_monto_objetivo), teclado = KeyboardType.Decimal)
                        CampoTexto(d.fecha, { vm.editarDialogo(d.copy(fecha = it)) }, stringResource(R.string.campo_fecha_limite))
                    }
                    is DialogoMeta.Aportar -> {
                        Text(stringResource(R.string.metas_faltan, dinero(d.meta.restante, d.meta.monedaCodigo)))
                        CampoTexto(d.monto, { vm.editarDialogo(d.copy(monto = it)) }, stringResource(R.string.campo_monto), teclado = KeyboardType.Decimal)
                        CampoTexto(d.nota, { vm.editarDialogo(d.copy(nota = it)) }, stringResource(R.string.campo_nota_opcional))
                    }
                }
                TextoError(vm.error)
            }
        },
        confirmButton = { BotonPrincipal(stringResource(R.string.guardar), vm.enviando, vm::guardar) },
        dismissButton = { TextButton(onClick = { vm.abrir(null) }) { Text(stringResource(R.string.cancelar), color = ColorTinta) } },
    )
}
