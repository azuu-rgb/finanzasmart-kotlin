package mx.finanzasmart.app.compartido.ui

import mx.finanzasmart.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val FormaCampo = RoundedCornerShape(10.dp)
private val FormaPanel = RoundedCornerShape(16.dp)

@Composable
fun Cargando(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ColorOro) }
}

@Composable
fun PantallaError(mensaje: String, alReintentar: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(ColorGastoFondo), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.CloudOff, null, tint = ColorGasto, modifier = Modifier.size(32.dp))
        }
        Text(mensaje, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 16.dp))
        BotonSecundario(stringResource(R.string.reintentar), alReintentar, Modifier.padding(top = 16.dp))
    }
}

/** Dibuja el contenido según el estado de carga. */
@Composable
fun <T> ContenidoCarga(estado: EstadoCarga<T>, alReintentar: () -> Unit, contenido: @Composable (T) -> Unit) {
    when (estado) {
        EstadoCarga.Cargando -> Cargando()
        is EstadoCarga.Error -> PantallaError(estado.mensaje, alReintentar)
        is EstadoCarga.Listo -> contenido(estado.datos)
    }
}

/** Estado vacío con ícono, como el recuadro punteado del sitio web. */
@Composable
fun MensajeVacio(texto: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .border(BorderStroke(1.dp, ColorLinea), FormaPanel)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(ColorOroFondo), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Inbox, null, tint = ColorOroTexto)
        }
        Text(
            texto,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
fun CampoTexto(
    valor: String,
    alCambiar: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    teclado: KeyboardType = KeyboardType.Text,
    contrasena: Boolean = false,
    error: String? = null,
    unaLinea: Boolean = true,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = alCambiar,
        label = { Text(etiqueta) },
        modifier = modifier.fillMaxWidth(),
        singleLine = unaLinea,
        isError = error != null,
        shape = FormaCampo,
        colors = coloresCampo(),
        supportingText = if (error != null) {
            { Text(error) }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(keyboardType = if (contrasena) KeyboardType.Password else teclado),
        visualTransformation = if (contrasena) PasswordVisualTransformation() else VisualTransformation.None,
    )
}

@Composable
private fun coloresCampo() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ColorOro,
    unfocusedBorderColor = ColorLinea,
    focusedLabelColor = ColorOroTexto,
    cursorColor = ColorOroTexto,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
)

/** Botón dorado con texto tinta (contraste 5.1:1, igual que en el sitio web). */
@Composable
fun BotonPrincipal(texto: String, enviando: Boolean, alPulsar: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = alPulsar,
        enabled = !enviando,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = FormaCampo,
        colors = ButtonDefaults.buttonColors(
            containerColor = ColorOro,
            contentColor = ColorTinta,
            disabledContainerColor = ColorOro.copy(alpha = 0.55f),
            disabledContentColor = ColorTinta.copy(alpha = 0.7f),
        ),
    ) {
        if (enviando) {
            CircularProgressIndicator(Modifier.padding(end = 8.dp).size(18.dp), color = ColorTinta, strokeWidth = 2.dp)
        }
        Text(texto, fontWeight = FontWeight.Bold)
    }
}

/** Botón blanco con borde gris, para acciones secundarias. */
@Composable
fun BotonSecundario(texto: String, alPulsar: () -> Unit, modifier: Modifier = Modifier, peligro: Boolean = false) {
    OutlinedButton(
        onClick = alPulsar,
        modifier = modifier.heightIn(min = 44.dp),
        shape = FormaCampo,
        border = BorderStroke(1.dp, if (peligro) ColorGasto else ColorLinea),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = if (peligro) ColorGasto else ColorTinta),
    ) { Text(texto, fontWeight = FontWeight.Bold) }
}

/** Botón flotante para añadir (dorado, como el botón principal). */
@Composable
fun BotonAgregar(descripcion: String, alPulsar: () -> Unit) {
    FloatingActionButton(onClick = alPulsar, containerColor = ColorOro, contentColor = ColorTinta, shape = RoundedCornerShape(18.dp)) {
        Icon(Icons.Filled.Add, descripcion)
    }
}

@Composable
fun TextoError(mensaje: String?) {
    if (mensaje != null) {
        Text(
            mensaje,
            color = ColorGastoTexto,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .clip(FormaCampo)
                .background(ColorGastoFondo)
                .border(1.dp, Color(0xFFF5C2BE), FormaCampo)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

/** Aviso verde de éxito, como `.alerta--exito` del sitio web. */
@Composable
fun TextoExito(mensaje: String?) {
    if (mensaje != null) {
        Text(
            mensaje,
            color = ColorIngresoTexto,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .clip(FormaCampo)
                .background(ColorIngresoFondo)
                .border(1.dp, Color(0xFFBFE3CF), FormaCampo)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

/** Selector desplegable genérico. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> Selector(
    etiqueta: String,
    opciones: List<T>,
    seleccionada: T?,
    texto: (T) -> String,
    alElegir: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var abierto by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = abierto, onExpandedChange = { abierto = it }, modifier = modifier) {
        OutlinedTextField(
            value = seleccionada?.let(texto).orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(etiqueta) },
            shape = FormaCampo,
            colors = coloresCampo(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = abierto) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEach { opcion ->
                DropdownMenuItem(text = { Text(texto(opcion)) }, onClick = { alElegir(opcion); abierto = false })
            }
        }
    }
}

/** Color de consumo: verde en orden, dorado cerca del límite, rojo excedido. */
fun colorConsumo(porcentaje: Double, umbral: Int = 80): Color = when {
    porcentaje >= 100 -> ColorGasto
    porcentaje >= umbral -> ColorOro
    else -> ColorIngreso
}

/** Barra de avance redondeada (8 dp) con color según el consumo. */
@Composable
fun BarraAvance(porcentaje: Double, umbral: Int = 80, modifier: Modifier = Modifier, color: Color? = null) {
    val fraccion = (porcentaje / 100).toFloat().coerceIn(0f, 1f)
    Box(
        modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .height(8.dp)
            .clip(CircleShape)
            .background(ColorGrisClaro),
    ) {
        if (fraccion > 0f) {
            Box(Modifier.fillMaxWidth(fraccion).height(8.dp).clip(CircleShape).background(color ?: colorConsumo(porcentaje, umbral)))
        }
    }
}

/** Anillo de progreso con el porcentaje al centro (metas). */
@Composable
fun AnilloProgreso(porcentaje: Double, modifier: Modifier = Modifier, tamano: Dp = 64.dp, color: Color = ColorOro) {
    val fraccion = (porcentaje / 100).toFloat().coerceIn(0f, 1f)
    Box(modifier.size(tamano), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val grosor = 7.dp.toPx()
            val lado = size.minDimension - grosor
            val esquina = Offset(grosor / 2, grosor / 2)
            val area = Size(lado, lado)
            drawArc(ColorGrisClaro, 0f, 360f, useCenter = false, topLeft = esquina, size = area, style = Stroke(grosor))
            drawArc(color, -90f, 360f * fraccion, useCenter = false, topLeft = esquina, size = area, style = Stroke(grosor, cap = StrokeCap.Round))
        }
        Text("${"%.0f".format(porcentaje)}%", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ColorTinta)
    }
}

/** Tarjeta blanca con borde suave (`.panel` del sitio web). Con [acento] dibuja una franja a la izquierda. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    acento: Color? = null,
    relleno: Dp = 16.dp,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = FormaPanel,
        colors = CardDefaults.cardColors(containerColor = Color.White, contentColor = ColorTinta),
        border = BorderStroke(1.dp, ColorLineaSuave),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind { if (acento != null) drawRect(acento, size = Size(4.dp.toPx(), size.height)) }
                .padding(start = if (acento != null) relleno + 4.dp else relleno, top = relleno, end = relleno, bottom = relleno),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = contenido,
        )
    }
}

/** Tarjeta destacada con degradado oscuro y texto claro (saldo, totales). */
@Composable
fun PanelDestacado(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(DegradadoTinta)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = contenido,
    )
}

/** Título de sección con acción opcional a la derecha. */
@Composable
fun TituloSeccion(texto: String, modifier: Modifier = Modifier, accion: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(texto, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        accion?.invoke()
    }
}

enum class TonoEtiqueta(val fondo: Color, val texto: Color) {
    EXITO(ColorIngresoFondo, ColorIngresoTexto),
    AVISO(ColorOroSuave, Color(0xFF6B4410)),
    ERROR(ColorGastoFondo, ColorGastoTexto),
    NEUTRO(ColorGrisClaro, ColorTexto2),
    OSCURO(ColorTinta, Color.White),
}

/** Etiqueta en forma de píldora (`.etiqueta-estado` del sitio web). */
@Composable
fun Etiqueta(texto: String, tono: TonoEtiqueta, modifier: Modifier = Modifier) {
    Text(
        texto,
        color = tono.texto,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.clip(CircleShape).background(tono.fondo).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Círculo con flecha verde (ingreso) o roja (gasto). */
@Composable
fun IconoMovimiento(esIngreso: Boolean) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(if (esIngreso) ColorIngresoFondo else ColorGastoFondo),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (esIngreso) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
            stringResource(if (esIngreso) R.string.ingreso else R.string.gasto),
            tint = if (esIngreso) ColorIngreso else ColorGasto,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Avatar circular con las iniciales. */
@Composable
fun Avatar(nombre: String, modifier: Modifier = Modifier, tamano: Dp = 40.dp, fondo: Color = ColorGrisClaro, texto: Color = ColorTinta) {
    val iniciales = nombre.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    Box(modifier.size(tamano).clip(CircleShape).background(fondo), contentAlignment = Alignment.Center) {
        Text(iniciales.ifEmpty { "?" }, fontWeight = FontWeight.Bold, color = texto, fontSize = (tamano.value * 0.38f).sp)
    }
}

/** Dato pequeño con etiqueta y valor (`.inicio__balance` del sitio web). */
@Composable
fun Dato(etiqueta: String, valor: String, modifier: Modifier = Modifier, color: Color = ColorTinta) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, ColorLineaSuave, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(etiqueta, color = ColorMuted, fontSize = 12.sp)
        Text(valor, color = color, fontWeight = FontWeight.Bold)
    }
}

/** Logo de la app: cuadro dorado con "FS" y el nombre. */
@Composable
fun Logo(modifier: Modifier = Modifier, sobreOscuro: Boolean = false, tamano: Dp = 34.dp, soloMarca: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(tamano).clip(RoundedCornerShape(tamano * 0.27f)).background(DegradadoOro),
            contentAlignment = Alignment.Center,
        ) {
            Text("FS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (tamano.value * 0.42f).sp)
        }
        if (!soloMarca) {
            Text(
                "FinanzaSmart",
                color = if (sobreOscuro) Color.White else ColorTinta,
                fontWeight = FontWeight.Bold,
                fontSize = (tamano.value * 0.55f).sp,
            )
        }
    }
}

/** Separador horizontal suave para listas dentro de un panel. */
@Composable
fun Separador() {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFEEF1F1)))
}

@Composable
fun DialogoConfirmar(titulo: String, mensaje: String, alConfirmar: () -> Unit, alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Color.White,
        title = { Text(titulo, fontWeight = FontWeight.Bold) },
        text = { Text(mensaje, color = ColorTexto2) },
        confirmButton = { TextButton(onClick = { alConfirmar(); alCerrar() }) { Text(stringResource(R.string.confirmar), color = ColorGasto, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(R.string.cancelar), color = ColorTinta) } },
    )
}
