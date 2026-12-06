package mx.finanzasmart.app.autenticacion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import mx.finanzasmart.app.compartido.ui.ColorMenta
import mx.finanzasmart.app.compartido.ui.ColorOroTexto
import mx.finanzasmart.app.compartido.ui.ColorTinta
import mx.finanzasmart.app.compartido.ui.DegradadoTinta
import mx.finanzasmart.app.compartido.ui.Logo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.autenticacion.viewmodels.AutenticacionViewModel
import mx.finanzasmart.app.autenticacion.entities.Plan
import mx.finanzasmart.app.compartido.ui.BotonPrincipal
import mx.finanzasmart.app.compartido.ui.CampoTexto
import mx.finanzasmart.app.compartido.ui.TextoError

/** Fondo oscuro con degradado y tarjeta blanca centrada, como las pantallas de acceso del sitio web. */
@Composable
private fun Marco(titulo: String, subtitulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(DegradadoTinta)) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Logo(sobreOscuro = true, tamano = 44.dp)
            Text(
                "Tus finanzas personales y familiares, en orden.",
                color = ColorMenta,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp, bottom = 24.dp),
            )
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .shadow(24.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(titulo, style = MaterialTheme.typography.headlineSmall, color = ColorTinta)
                Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                contenido()
            }
        }
    }
}

@Composable
private fun Enlace(texto: String, modifier: Modifier = Modifier, habilitado: Boolean = true, alPulsar: () -> Unit) {
    TextButton(onClick = alPulsar, enabled = habilitado, modifier = modifier) {
        Text(texto, color = ColorOroTexto, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PantallaLogin(vm: AutenticacionViewModel, alIrARegistro: () -> Unit, alIrAVerificar: () -> Unit) {
    var correo by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    Marco("Inicia sesión", "Controla tus gastos, presupuestos y metas, solo o en familia.") {
        CampoTexto(correo, { correo = it }, "Correo", teclado = KeyboardType.Email)
        CampoTexto(password, { password = it }, "Contraseña", contrasena = true)
        TextoError(vm.error)
        BotonPrincipal("Entrar", vm.enviando, { vm.iniciarSesion(correo, password) })
        Enlace("¿No tienes cuenta? Regístrate", Modifier.align(Alignment.CenterHorizontally)) { vm.limpiarMensajes(); alIrARegistro() }
        if (vm.error?.contains("verific", ignoreCase = true) == true) {
            Enlace("Verificar mi correo", Modifier.align(Alignment.CenterHorizontally)) {
                vm.verificarOtroCorreo(correo); vm.limpiarMensajes(); alIrAVerificar()
            }
        }
    }
}

@Composable
fun PantallaRegistro(vm: AutenticacionViewModel, alVolver: () -> Unit) {
    val f = vm.registro
    Marco("Crea tu cuenta", "Te enviaremos un código para verificar tu correo.") {
        CampoTexto(f.nombres, { v -> vm.actualizarRegistro { copy(nombres = v) } }, "Nombre(s)")
        CampoTexto(f.apellidos, { v -> vm.actualizarRegistro { copy(apellidos = v) } }, "Apellidos")
        CampoTexto(f.correo, { v -> vm.actualizarRegistro { copy(correo = v) } }, "Correo", teclado = KeyboardType.Email)
        CampoTexto(f.telefono, { v -> vm.actualizarRegistro { copy(telefono = v) } }, "Teléfono (10 dígitos)", teclado = KeyboardType.Phone)
        CampoTexto(f.password, { v -> vm.actualizarRegistro { copy(password = v) } }, "Contraseña", contrasena = true)
        CampoTexto(f.confirmacion, { v -> vm.actualizarRegistro { copy(confirmacion = v) } }, "Confirmar contraseña", contrasena = true)
        Text("¿Cómo usarás FinanzaSmart?", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Plan.entries.forEach { plan ->
                FilterChip(selected = f.plan == plan, onClick = { vm.actualizarRegistro { copy(plan = plan) } }, label = { Text(plan.texto) })
            }
        }
        when (f.plan) {
            Plan.CREAR_FAMILIA -> CampoTexto(f.nombreFamilia, { v -> vm.actualizarRegistro { copy(nombreFamilia = v) } }, "Nombre de la familia")
            Plan.UNIRSE_FAMILIA -> CampoTexto(f.codigoFamilia, { v -> vm.actualizarRegistro { copy(codigoFamilia = v.uppercase()) } }, "Código (FAM-XXXX-XXXX)")
            Plan.INDIVIDUAL -> Unit
        }
        TextoError(vm.error)
        BotonPrincipal("Registrarme", vm.enviando, vm::registrar)
        Enlace("Ya tengo cuenta", Modifier.align(Alignment.CenterHorizontally)) { vm.limpiarMensajes(); alVolver() }
    }
}

@Composable
fun PantallaVerificar(vm: AutenticacionViewModel, alVolver: () -> Unit) {
    var codigo by rememberSaveable { mutableStateOf("") }
    Marco("Verifica tu correo", vm.aviso ?: "Escribe el código de 8 caracteres que enviamos a ${vm.correoPorVerificar.orEmpty()}.") {
        CampoTexto(codigo, { codigo = it.uppercase().filter(Char::isLetterOrDigit).take(8) }, "Código")
        TextoError(vm.error)
        BotonPrincipal("Verificar", vm.enviando, { vm.verificar(codigo) })
        Enlace("Reenviar código", Modifier.align(Alignment.CenterHorizontally), habilitado = !vm.enviando) { vm.reenviarCodigo() }
        Enlace("Volver", Modifier.align(Alignment.CenterHorizontally)) { vm.volverAlRegistro(); alVolver() }
    }
}
