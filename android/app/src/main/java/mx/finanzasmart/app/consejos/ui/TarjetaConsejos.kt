package mx.finanzasmart.app.consejos.ui

import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.compartido.ui.ColorIngreso
import mx.finanzasmart.app.compartido.ui.ColorMuted
import mx.finanzasmart.app.compartido.ui.ColorOro
import mx.finanzasmart.app.compartido.ui.ColorOroFondo
import mx.finanzasmart.app.compartido.ui.ColorOroTexto
import mx.finanzasmart.app.compartido.ui.ColorTexto2
import mx.finanzasmart.app.compartido.ui.Etiqueta
import mx.finanzasmart.app.compartido.ui.EstadoCarga
import mx.finanzasmart.app.compartido.ui.Panel
import mx.finanzasmart.app.compartido.ui.Separador
import mx.finanzasmart.app.compartido.ui.TonoEtiqueta
import mx.finanzasmart.app.compartido.ui.dinero
import mx.finanzasmart.app.consejos.viewmodels.ConsejosViewModel

@Composable
fun TarjetaConsejos(vm: ConsejosViewModel, moneda: String) {
    Panel(acento = ColorOro) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(ColorOroFondo), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.AutoAwesome, null, tint = ColorOroTexto, modifier = Modifier.size(20.dp))
            }
            Text(stringResource(R.string.consejos_titulo), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 10.dp).weight(1f))
            IconButton(onClick = vm::recargar) { Icon(Icons.Filled.Refresh, stringResource(R.string.actualizar), tint = ColorMuted) }
        }
        when (val e = vm.estado) {
            EstadoCarga.Cargando -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = ColorOro)
            is EstadoCarga.Error -> Text(e.mensaje, color = ColorTexto2)
            is EstadoCarga.Listo -> {
                val r = e.datos
                if (r.origen != null) {
                    Etiqueta(stringResource(if (r.origen == "IA") R.string.consejos_con_ia else R.string.consejos_con_reglas), if (r.origen == "IA") TonoEtiqueta.AVISO else TonoEtiqueta.NEUTRO)
                }
                if (!r.disponible) Text(r.mensaje ?: stringResource(R.string.consejos_sin_datos), color = ColorTexto2)
                r.consejos.forEachIndexed { i, c ->
                    if (i > 0) Separador()
                    Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(c.titulo, fontWeight = FontWeight.Bold)
                        Text(c.mensaje, style = MaterialTheme.typography.bodyMedium, color = ColorTexto2)
                        c.ahorroMensualEstimado?.let {
                            Text(stringResource(R.string.consejos_ahorro_estimado, dinero(it, moneda)), style = MaterialTheme.typography.bodySmall, color = ColorIngreso, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(vm.fuente(r), style = MaterialTheme.typography.labelSmall, color = ColorMuted)
            }
        }
    }
}
