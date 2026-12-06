package mx.finanzasmart.app.familia.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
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
import mx.finanzasmart.app.compartido.ui.CampoTexto
import mx.finanzasmart.app.compartido.ui.ColorGasto
import mx.finanzasmart.app.compartido.ui.ColorIngreso
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.compartido.ui.dinero
import mx.finanzasmart.app.compartido.ui.fechaCorta
import mx.finanzasmart.app.familia.viewmodels.DatosFamilia
import mx.finanzasmart.app.familia.viewmodels.FamiliaViewModel

@Composable
fun PantallaFamilia(vm: FamiliaViewModel, espacio: Espacio) {
    val estado = vm.estado
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        vm.aviso?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        if (estado == null) {
            SinFamilia(vm)
        } else {
            ContenidoCarga(estado, vm::recargar) { datos -> ConFamilia(vm, datos, espacio.codigoFamilia) }
        }
    }
}

@Composable
private fun SinFamilia(vm: FamiliaViewModel) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var codigo by rememberSaveable { mutableStateOf("") }
    Text("Finanzas en familia", style = MaterialTheme.typography.titleLarge)
    Text("Comparte gastos, presupuestos y metas con tu familia. Crea una o únete con el código que te compartieron.")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Crear familia", fontWeight = FontWeight.SemiBold)
            CampoTexto(nombre, { nombre = it }, "Nombre de la familia")
            BotonPrincipal("Crear", vm.enviando, { vm.crear(nombre) })
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Unirme con código", fontWeight = FontWeight.SemiBold)
            CampoTexto(codigo, { codigo = it.uppercase() }, "FAM-XXXX-XXXX")
            BotonPrincipal("Unirme", vm.enviando, { vm.unirse(codigo) })
        }
    }
    TextoError(vm.error)
}

@Composable
private fun ConFamilia(vm: FamiliaViewModel, datos: DatosFamilia, codigo: String?) {
    val (familia, resumen) = datos
    val moneda = resumen.monedaCodigo
    Text(familia.nombre, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    if (familia.soyAdmin && codigo != null) Text("Código para unirse: $codigo", style = MaterialTheme.typography.bodyMedium)

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Resumen de ${resumen.mes}", style = MaterialTheme.typography.titleMedium)
            Text("Saldo: ${dinero(resumen.saldo, moneda)}", fontWeight = FontWeight.SemiBold)
            Text("Ingresos: ${dinero(resumen.ingresos, moneda)}", color = ColorIngreso)
            Text("Gastos: ${dinero(resumen.gastos, moneda)}", color = ColorGasto)
            Text("Aportes a metas: ${dinero(resumen.aportes, moneda)}")
            resumen.presupuestos.forEach { p ->
                Text("${p.categoriaNombre}: ${dinero(p.gastado, moneda)} / ${dinero(p.limite, moneda)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                BarraAvance(p.porcentajeConsumo)
            }
        }
    }

    Text("Integrantes", style = MaterialTheme.typography.titleMedium)
    familia.miembros.forEach { m ->
        ListItem(
            headlineContent = { Text("${m.nombres} ${m.apellidos}") },
            supportingContent = { Text("${nombreRol(m.rol)} · desde ${fechaCorta(m.unidoEn)}") },
        )
        HorizontalDivider()
    }

    if (familia.soyAdmin) {
        var correo by rememberSaveable { mutableStateOf("") }
        var rol by rememberSaveable { mutableStateOf("EDITOR") }
        Text("Invitar integrante", style = MaterialTheme.typography.titleMedium)
        CampoTexto(correo, { correo = it }, "Correo", teclado = KeyboardType.Email)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(rol == "EDITOR", { rol = "EDITOR" }, { Text("Editor") })
            FilterChip(rol == "LECTOR", { rol = "LECTOR" }, { Text("Lector") })
        }
        TextoError(vm.error)
        BotonPrincipal("Enviar invitación", vm.enviando, { vm.invitar(correo, rol); correo = "" })

        if (familia.invitacionesPendientes.isNotEmpty()) {
            Text("Invitaciones pendientes", style = MaterialTheme.typography.titleMedium)
            familia.invitacionesPendientes.forEach { i ->
                ListItem(
                    headlineContent = { Text(i.correo) },
                    supportingContent = { Text("${nombreRol(i.rol)} · vence ${fechaCorta(i.expiraEn)}") },
                    trailingContent = { TextButton(onClick = { vm.cancelar(i.id) }) { Text("Cancelar") } },
                )
            }
        }
    }
}

private fun nombreRol(rol: String) = when (rol) {
    "ADMIN" -> "Administrador"
    "EDITOR" -> "Editor"
    "LECTOR" -> "Lector"
    else -> rol
}
