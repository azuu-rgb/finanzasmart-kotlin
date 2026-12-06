package mx.finanzasmart.app.familia.ui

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
import mx.finanzasmart.app.compartido.ui.CampoTexto
import mx.finanzasmart.app.compartido.ui.ColorGasto
import mx.finanzasmart.app.compartido.ui.ColorIngreso
import mx.finanzasmart.app.compartido.ui.ContenidoCarga
import mx.finanzasmart.app.compartido.ui.TextoError
import mx.finanzasmart.app.compartido.ui.dinero
import mx.finanzasmart.app.compartido.ui.fechaCorta
import mx.finanzasmart.app.familia.entities.PanelFamilia
import mx.finanzasmart.app.familia.services.FamiliaService.Companion.nombreRol
import mx.finanzasmart.app.familia.viewmodels.FamiliaViewModel

@Composable
fun PantallaFamilia(vm: FamiliaViewModel, espacio: Espacio) {
    val estado = vm.estado
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextoExito(vm.aviso)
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
    PanelDestacado(Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Groups, null, tint = ColorOroClaro, modifier = Modifier.size(32.dp))
        Text("Finanzas en familia", style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(
            "Comparte gastos, presupuestos y metas con tu familia. Crea una o únete con el código que te compartieron.",
            color = ColorGrisClaro,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    Panel {
        Text("Crear familia", style = MaterialTheme.typography.titleMedium)
        CampoTexto(nombre, { nombre = it }, "Nombre de la familia")
        BotonPrincipal("Crear", vm.enviando, { vm.crear(nombre) })
    }
    Panel {
        Text("Unirme con código", style = MaterialTheme.typography.titleMedium)
        CampoTexto(codigo, { codigo = it.uppercase() }, "FAM-XXXX-XXXX")
        BotonPrincipal("Unirme", vm.enviando, { vm.unirse(codigo) })
    }
    TextoError(vm.error)
}

@Composable
private fun ConFamilia(vm: FamiliaViewModel, datos: PanelFamilia, codigo: String?) {
    val (familia, resumen) = datos
    val moneda = resumen.monedaCodigo

    PanelDestacado(Modifier.fillMaxWidth()) {
        Text(familia.nombre.uppercase(), style = EstiloEtiqueta, color = ColorMenta)
        Text("Saldo de ${resumen.mes}", style = MaterialTheme.typography.bodySmall, color = ColorGrisClaro)
        Text(dinero(resumen.saldo, moneda), style = MaterialTheme.typography.headlineMedium, color = Color.White)
        if (familia.soyAdmin && codigo != null) {
            Text(
                "Código para unirse: $codigo",
                color = ColorOroClaro,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Dato("Ingresos", dinero(resumen.ingresos, moneda), Modifier.weight(1f), color = ColorIngreso)
        Dato("Gastos", dinero(resumen.gastos, moneda), Modifier.weight(1f), color = ColorGasto)
        Dato("Metas", dinero(resumen.aportes, moneda), Modifier.weight(1f))
    }

    if (resumen.presupuestos.isNotEmpty()) {
        Panel {
            Text("Presupuestos familiares", style = MaterialTheme.typography.titleMedium)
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
        Text("Integrantes", style = MaterialTheme.typography.titleMedium)
        familia.miembros.forEachIndexed { i, m ->
            if (i > 0) Separador()
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar("${m.nombres} ${m.apellidos}")
                Column(Modifier.weight(1f)) {
                    Text("${m.nombres} ${m.apellidos}", fontWeight = FontWeight.Bold)
                    Text("Desde ${fechaCorta(m.unidoEn)}", style = MaterialTheme.typography.bodySmall, color = ColorMuted)
                }
                Etiqueta(nombreRol(m.rol), tonoRol(m.rol))
            }
        }
    }

    if (familia.soyAdmin) {
        var correo by rememberSaveable { mutableStateOf("") }
        var rol by rememberSaveable { mutableStateOf("EDITOR") }
        Panel {
            Text("Invitar integrante", style = MaterialTheme.typography.titleMedium)
            CampoTexto(correo, { correo = it }, "Correo", teclado = KeyboardType.Email)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(rol == "EDITOR", { rol = "EDITOR" }, { Text("Editor") })
                FilterChip(rol == "LECTOR", { rol = "LECTOR" }, { Text("Lector") })
            }
            TextoError(vm.error)
            BotonPrincipal("Enviar invitación", vm.enviando, { vm.invitar(correo, rol); correo = "" })
        }

        if (familia.invitacionesPendientes.isNotEmpty()) {
            Panel {
                Text("Invitaciones pendientes", style = MaterialTheme.typography.titleMedium)
                familia.invitacionesPendientes.forEachIndexed { idx, i ->
                    if (idx > 0) Separador()
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(i.correo, fontWeight = FontWeight.Bold)
                            Text("${nombreRol(i.rol)} · vence ${fechaCorta(i.expiraEn)}", style = MaterialTheme.typography.bodySmall, color = ColorMuted)
                        }
                        TextButton(onClick = { vm.cancelar(i.id) }) { Text("Cancelar", color = ColorGasto, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

private fun tonoRol(rol: String) = when (rol) {
    "ADMIN" -> TonoEtiqueta.OSCURO
    "EDITOR" -> TonoEtiqueta.AVISO
    else -> TonoEtiqueta.NEUTRO
}
