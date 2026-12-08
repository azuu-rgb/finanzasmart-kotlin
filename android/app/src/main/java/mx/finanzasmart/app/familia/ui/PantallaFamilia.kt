package mx.finanzasmart.app.familia.ui

import mx.finanzasmart.app.compartido.ui.textoRol
import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import mx.finanzasmart.app.compartido.ui.Avatar
import mx.finanzasmart.app.compartido.ui.ColorGrisClaro
import mx.finanzasmart.app.compartido.ui.ColorMenta
import mx.finanzasmart.app.compartido.ui.ColorMuted
import mx.finanzasmart.app.compartido.ui.ColorOroClaro
import mx.finanzasmart.app.compartido.ui.Dato
import mx.finanzasmart.app.compartido.ui.Etiqueta
import mx.finanzasmart.app.compartido.ui.EstiloEtiqueta
import mx.finanzasmart.app.compartido.ui.Panel
import mx.finanzasmart.app.compartido.ui.PanelDestacado
import mx.finanzasmart.app.compartido.ui.Separador
import mx.finanzasmart.app.compartido.ui.TextoExito
import mx.finanzasmart.app.compartido.ui.TonoEtiqueta
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.autenticacion.entities.Espacio
import mx.finanzasmart.app.compartido.ui.BarraAvance
import mx.finanzasmart.app.compartido.ui.BotonPrincipal
import mx.finanzasmart.app.compartido.ui.AlVolverAPantalla
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import mx.finanzasmart.app.compartido.ui.BotonSecundario
import mx.finanzasmart.app.compartido.ui.ColorTinta
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import mx.finanzasmart.app.familia.entities.Familia
import mx.finanzasmart.app.compartido.ui.CampoTexto
import mx.finanzasmart.app.compartido.ui.ColorGasto
import mx.finanzasmart.app.compartido.ui.ColorIngreso
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.compartido.ui.dinero
import mx.finanzasmart.app.compartido.ui.fechaCorta
import mx.finanzasmart.app.familia.entities.PanelFamilia
import mx.finanzasmart.app.familia.viewmodels.FamiliaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaFamilia(vm: FamiliaViewModel, espacio: Espacio, alCambiarAFamilia: (() -> Unit)? = null) {
    val estado = vm.estado
    AlVolverAPantalla(vm::refrescar)
    // Mientras la pantalla está abierta, consulta cada 20 s lo que registran los demás integrantes.
    LaunchedEffect(vm) {
        while (true) {
            delay(20_000)
            vm.refrescar()
        }
    }
    PullToRefreshBox(isRefreshing = vm.refrescando, onRefresh = vm::actualizarManual, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextoExito(vm.aviso)
            if (estado == null) {
                SinFamilia(vm)
            } else {
                if (alCambiarAFamilia != null) AvisoEspacioPersonal(espacio.nombre, alCambiarAFamilia)
                ContenidoCarga(estado, vm::recargar) { datos -> ConFamilia(vm, datos) }
            }
        }
    }
}

/** Los movimientos se registran en el espacio activo; si es el personal, no aparecen en el resumen familiar. */
@Composable
private fun AvisoEspacioPersonal(familia: String, alCambiar: () -> Unit) {
    Panel {
        Text(stringResource(R.string.familia_aviso_personal_titulo), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.familia_aviso_personal, familia), style = MaterialTheme.typography.bodyMedium, color = ColorMuted)
        BotonSecundario(stringResource(R.string.familia_cambiar_a, familia), alCambiar, Modifier.fillMaxWidth())
    }
}

@Composable
private fun SinFamilia(vm: FamiliaViewModel) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var codigo by rememberSaveable { mutableStateOf("") }
    PanelDestacado(Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Groups, null, tint = ColorOroClaro, modifier = Modifier.size(32.dp))
        Text(stringResource(R.string.familia_titulo), style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(
            stringResource(R.string.familia_descripcion),
            color = ColorGrisClaro,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    Panel {
        Text(stringResource(R.string.familia_crear_titulo), style = MaterialTheme.typography.titleMedium)
        CampoTexto(nombre, { nombre = it }, stringResource(R.string.campo_nombre_familia))
        BotonPrincipal(stringResource(R.string.crear), vm.enviando, { vm.crear(nombre) })
    }
    Panel {
        Text(stringResource(R.string.familia_unirme_codigo), style = MaterialTheme.typography.titleMedium)
        CampoTexto(codigo, { codigo = it.uppercase() }, "FAM-XXXX-XXXX")
        BotonPrincipal(stringResource(R.string.unirme), vm.enviando, { vm.unirse(codigo) })
    }
    TextoError(vm.error)
}

@Composable
private fun ConFamilia(vm: FamiliaViewModel, datos: PanelFamilia) {
    val (familia, resumen) = datos
    val moneda = resumen.monedaCodigo

    PanelDestacado(Modifier.fillMaxWidth()) {
        Text(familia.nombre.uppercase(), style = EstiloEtiqueta, color = ColorMenta)
        Text(stringResource(R.string.familia_saldo_de, resumen.mes), style = MaterialTheme.typography.bodySmall, color = ColorGrisClaro)
        Text(dinero(resumen.saldo, moneda), style = MaterialTheme.typography.headlineMedium, color = Color.White)
    }

    CodigoParaUnirse(vm, familia)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Dato(stringResource(R.string.ingresos), dinero(resumen.ingresos, moneda), Modifier.weight(1f), color = ColorIngreso)
        Dato(stringResource(R.string.gastos), dinero(resumen.gastos, moneda), Modifier.weight(1f), color = ColorGasto)
        Dato(stringResource(R.string.seccion_metas), dinero(resumen.aportes, moneda), Modifier.weight(1f))
    }

    if (resumen.presupuestos.isNotEmpty()) {
        Panel {
            Text(stringResource(R.string.familia_presupuestos), style = MaterialTheme.typography.titleMedium)
            resumen.presupuestos.forEach { p ->
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(p.categoriaNombre, fontWeight = FontWeight.SemiBold)
                    Text("${dinero(p.gastado, moneda)} / ${dinero(p.limite, moneda)}", style = MaterialTheme.typography.bodySmall, color = ColorMuted)
                }
                BarraAvance(p.porcentajeConsumo)
            }
        }
    }

    Panel {
        Text(stringResource(R.string.familia_integrantes), style = MaterialTheme.typography.titleMedium)
        familia.miembros.forEachIndexed { i, m ->
            if (i > 0) Separador()
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar("${m.nombres} ${m.apellidos}")
                Column(Modifier.weight(1f)) {
                    Text("${m.nombres} ${m.apellidos}", fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.familia_desde, fechaCorta(m.unidoEn)), style = MaterialTheme.typography.bodySmall, color = ColorMuted)
                }
                Etiqueta(textoRol(m.rol), tonoRol(m.rol))
            }
        }
    }

    if (familia.soyAdmin) {
        var correo by rememberSaveable { mutableStateOf("") }
        var rol by rememberSaveable { mutableStateOf("EDITOR") }
        Panel {
            Text(stringResource(R.string.familia_invitar), style = MaterialTheme.typography.titleMedium)
            CampoTexto(correo, { correo = it }, stringResource(R.string.campo_correo), teclado = KeyboardType.Email)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(rol == "EDITOR", { rol = "EDITOR" }, { Text(stringResource(R.string.rol_editor)) })
                FilterChip(rol == "LECTOR", { rol = "LECTOR" }, { Text(stringResource(R.string.rol_lector)) })
            }
            TextoError(vm.error)
            BotonPrincipal(stringResource(R.string.enviar_invitacion), vm.enviando, { vm.invitar(correo, rol); correo = "" })
        }

        if (familia.invitacionesPendientes.isNotEmpty()) {
            Panel {
                Text(stringResource(R.string.familia_invitaciones_pendientes), style = MaterialTheme.typography.titleMedium)
                familia.invitacionesPendientes.forEachIndexed { idx, i ->
                    if (idx > 0) Separador()
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(i.correo, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.familia_invitacion_vence, textoRol(i.rol), fechaCorta(i.expiraEn)), style = MaterialTheme.typography.bodySmall, color = ColorMuted)
                        }
                        TextButton(onClick = { vm.cancelar(i.id) }) { Text(stringResource(R.string.cancelar), color = ColorGasto, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

/** Código para que otras personas se unan: quien administra lo ve, lo copia y puede generar uno nuevo. */
@Composable
private fun CodigoParaUnirse(vm: FamiliaViewModel, familia: Familia) {
    val portapapeles = LocalClipboardManager.current
    Panel {
        Text(stringResource(R.string.familia_codigo_titulo), style = MaterialTheme.typography.titleMedium)
        val codigo = familia.codigo
        if (!familia.soyAdmin) {
            val admins = familia.administradores.joinToString { "${it.nombres} ${it.apellidos}" }
            Text(stringResource(R.string.familia_codigo_pidelo, admins), style = MaterialTheme.typography.bodyMedium, color = ColorMuted)
            return@Panel
        }
        if (codigo != null) {
            Text(
                codigo.codigo,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (codigo.vigente) ColorTinta else ColorMuted,
            )
            Text(
                if (codigo.vigente) {
                    stringResource(R.string.familia_codigo_vigente, fechaCorta(codigo.expiraEn), codigo.usosRestantes)
                } else {
                    stringResource(R.string.familia_codigo_vencido)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (codigo.vigente) ColorMuted else ColorGasto,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (codigo != null && codigo.vigente) {
                BotonSecundario(
                    stringResource(R.string.familia_codigo_copiar),
                    {
                        portapapeles.setText(AnnotatedString(codigo.codigo))
                        vm.aviso = "Código copiado."
                    },
                    Modifier.weight(1f),
                )
            }
            BotonSecundario(stringResource(R.string.familia_codigo_nuevo), vm::regenerarCodigo, Modifier.weight(1f))
        }
    }
}

private fun tonoRol(rol: String) = when (rol) {
    "ADMIN" -> TonoEtiqueta.OSCURO
    "EDITOR" -> TonoEtiqueta.AVISO
    else -> TonoEtiqueta.NEUTRO
}
