package mx.finanzasmart.app.compartido.navegacion

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.res.stringResource
import mx.finanzasmart.app.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mx.finanzasmart.app.compartido.ui.ColorMenta
import mx.finanzasmart.app.compartido.ui.ColorOroSuave
import mx.finanzasmart.app.compartido.ui.ColorTexto2
import mx.finanzasmart.app.compartido.ui.ColorTinta
import mx.finanzasmart.app.compartido.ui.ColorTintaMedia
import mx.finanzasmart.app.compartido.ui.DegradadoTinta
import mx.finanzasmart.app.compartido.ui.EstiloEtiqueta
import mx.finanzasmart.app.compartido.ui.Logo
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import mx.finanzasmart.app.Contenedor
import mx.finanzasmart.app.analisis.ui.PantallaAnalisis
import mx.finanzasmart.app.analisis.viewmodels.AnalisisViewModel
import mx.finanzasmart.app.autenticacion.ui.PantallaLogin
import mx.finanzasmart.app.autenticacion.ui.PantallaRegistro
import mx.finanzasmart.app.autenticacion.ui.PantallaVerificar
import mx.finanzasmart.app.autenticacion.viewmodels.AutenticacionViewModel
import mx.finanzasmart.app.compartido.ui.AlVolverAPantalla
import mx.finanzasmart.app.compartido.sesion.EstadoSesion
import mx.finanzasmart.app.compartido.ui.Cargando
import mx.finanzasmart.app.compartido.ui.PantallaError
import mx.finanzasmart.app.consejos.viewmodels.ConsejosViewModel
import mx.finanzasmart.app.familia.ui.PantallaFamilia
import mx.finanzasmart.app.familia.ui.PantallaInvitacion
import mx.finanzasmart.app.familia.viewmodels.FamiliaViewModel
import mx.finanzasmart.app.familia.viewmodels.InvitacionViewModel
import mx.finanzasmart.app.metas.ui.PantallaMetas
import mx.finanzasmart.app.metas.viewmodels.MetasViewModel
import mx.finanzasmart.app.movimientos.ui.PantallaMovimientos
import mx.finanzasmart.app.movimientos.viewmodels.MovimientosViewModel
import mx.finanzasmart.app.notificaciones.ui.PantallaNotificaciones
import mx.finanzasmart.app.notificaciones.viewmodels.NotificacionesViewModel
import mx.finanzasmart.app.perfil.ui.PantallaPerfil
import mx.finanzasmart.app.perfil.viewmodels.PerfilViewModel
import mx.finanzasmart.app.presupuestos.ui.PantallaPresupuestos
import mx.finanzasmart.app.presupuestos.viewmodels.PresupuestosViewModel

private enum class Seccion(val ruta: String, @StringRes val titulo: Int, val icono: ImageVector) {
    MOVIMIENTOS("movimientos", R.string.seccion_movimientos, Icons.AutoMirrored.Filled.ReceiptLong),
    PRESUPUESTOS("presupuestos", R.string.seccion_presupuestos, Icons.Filled.Savings),
    METAS("metas", R.string.seccion_metas, Icons.Filled.Flag),
    ANALISIS("analisis", R.string.seccion_analisis, Icons.Filled.Insights),
    FAMILIA("familia", R.string.seccion_familia, Icons.Filled.Groups),
}

/** Raíz de la app: decide entre el flujo de autenticación y la app principal. */
@Composable
fun Aplicacion(c: Contenedor, invitacion: MutableStateFlow<String?>) {
    val estado by c.gestorSesion.estado.collectAsState()
    val alcance = rememberCoroutineScope()
    LaunchedEffect(Unit) { c.gestorSesion.iniciar() }

    when (val e = estado) {
        EstadoSesion.Cargando -> Cargando()
        is EstadoSesion.SinConexion -> PantallaError(e.mensaje) { alcance.launch { c.gestorSesion.iniciar() } }
        EstadoSesion.SinSesion -> FlujoAutenticacion(c)
        is EstadoSesion.Activa -> AppPrincipal(c, e, invitacion)
    }
}

@Composable
private fun FlujoAutenticacion(c: Contenedor) {
    val nav = rememberNavController()
    val vm: AutenticacionViewModel = viewModel { AutenticacionViewModel(c.autenticacion, c.gestorSesion) }
    LaunchedEffect(vm.correoPorVerificar) {
        if (vm.correoPorVerificar != null && nav.currentDestination?.route != "verificar") nav.navigate("verificar")
    }
    NavHost(nav, startDestination = "login") {
        composable("login") { PantallaLogin(vm, alIrARegistro = { nav.navigate("registro") }, alIrAVerificar = { nav.navigate("verificar") }) }
        composable("registro") { PantallaRegistro(vm, alVolver = { nav.popBackStack() }) }
        composable("verificar") { PantallaVerificar(vm, alVolver = { nav.popBackStack() }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppPrincipal(c: Contenedor, sesion: EstadoSesion.Activa, invitacion: MutableStateFlow<String?>) {
    val nav = rememberNavController()
    val alcance = rememberCoroutineScope()
    val espacio = sesion.espacio
    val puedeEditar = !espacio.esFamiliar || espacio.rol != "LECTOR"
    val entrada by nav.currentBackStackEntryAsState()
    val rutaActual = entrada?.destination?.route
    val tokenInvitacion by invitacion.collectAsState()

    // Mientras la app está en primer plano escucha los avisos del servidor de todos los espacios del usuario
    // (personal y familiar), para que Familia, Análisis y las demás pestañas se actualicen al instante.
    val ciclo = LocalLifecycleOwner.current
    val espaciosUsuario = sesion.contexto.espacios.map { it.id }
    LaunchedEffect(espaciosUsuario, sesion.contexto.usuario.id) {
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) { c.tiempoReal.escuchar(espaciosUsuario, sesion.contexto.usuario.id) }
    }

    LaunchedEffect(tokenInvitacion) {
        tokenInvitacion?.let {
            nav.navigate("invitacion/$it")
            invitacion.value = null
        }
    }

    Scaffold(
        topBar = {
            // Encabezado oscuro con degradado y esquinas inferiores redondeadas, como en el sitio web.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                    .background(DegradadoTinta),
            ) {
                TopAppBar(
                    title = { SelectorEspacio(sesion) { id -> alcance.launch { c.gestorSesion.cambiarEspacio(id) } } },
                    navigationIcon = { Logo(Modifier.padding(start = 12.dp, end = 4.dp), tamano = 30.dp, soloMarca = true) },
                    actions = {
                        BotonCircular(Icons.Filled.Notifications, stringResource(R.string.notificaciones)) { nav.navigate("notificaciones") }
                        BotonCircular(Icons.Filled.Person, stringResource(R.string.perfil)) { nav.navigate("perfil") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White,
                    ),
                )
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                Seccion.entries.forEach { s ->
                    NavigationBarItem(
                        selected = rutaActual == s.ruta,
                        onClick = {
                            nav.navigate(s.ruta) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(s.icono, null) },
                        label = { Text(stringResource(s.titulo), maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ColorTinta,
                            selectedTextColor = ColorTinta,
                            indicatorColor = ColorOroSuave,
                            unselectedIconColor = ColorTexto2,
                            unselectedTextColor = ColorTexto2,
                        ),
                    )
                }
            }
        },
    ) { relleno ->
        NavHost(nav, startDestination = Seccion.MOVIMIENTOS.ruta, modifier = Modifier.padding(relleno)) {
            // Los ViewModels se crean por espacio: al cambiar de espacio se recargan los datos.
            composable(Seccion.MOVIMIENTOS.ruta) {
                val vm = viewModel(key = "mov-${espacio.id}") { MovimientosViewModel(c.movimientos, espacio.id, c.cambios) }
                AlVolverAPantalla(vm::refrescar)
                PantallaMovimientos(vm, puedeEditar)
            }
            composable(Seccion.PRESUPUESTOS.ruta) {
                val vm = viewModel(key = "pre-${espacio.id}") { PresupuestosViewModel(c.presupuestos, espacio.id, c.cambios) }
                AlVolverAPantalla(vm::refrescar)
                PantallaPresupuestos(vm, puedeEditar && espacio.rol != "EDITOR", espacio.moneda)
            }
            composable(Seccion.METAS.ruta) {
                val vm = viewModel(key = "met-${espacio.id}") { MetasViewModel(c.metas, espacio.id, c.cambios) }
                AlVolverAPantalla(vm::refrescar)
                PantallaMetas(vm, puedeEditar)
            }
            composable(Seccion.ANALISIS.ruta) {
                val vm = viewModel(key = "ana-${espacio.id}") { AnalisisViewModel(c.analisis, espacio.id, c.cambios) }
                val consejos = viewModel(key = "con-${espacio.id}") { ConsejosViewModel(c.consejos, espacio.id) }
                AlVolverAPantalla(vm::refrescar)
                PantallaAnalisis(vm, consejos, espacio.moneda)
            }
            composable(Seccion.FAMILIA.ruta) {
                val familiar = if (espacio.esFamiliar) espacio else sesion.contexto.espacios.firstOrNull { it.esFamiliar }
                val vm = viewModel(key = "fam-${familiar?.familiaId}") {
                    FamiliaViewModel(c.familia, c.gestorSesion, familiar?.familiaId, familiar?.id, c.cambios)
                }
                // Si la persona está en su espacio personal, sus movimientos no cuentan para la familia: se lo avisamos.
                val cambiarAFamilia: (() -> Unit)? = familiar?.takeIf { !espacio.esFamiliar }?.let { f ->
                    { alcance.launch { c.gestorSesion.cambiarEspacio(f.id) } }
                }
                PantallaFamilia(vm, familiar ?: espacio, cambiarAFamilia)
            }
            composable("notificaciones") {
                val vm = viewModel { NotificacionesViewModel(c.notificaciones, c.cambios) }
                AlVolverAPantalla(vm::recargar)
                PantallaNotificaciones(vm)
            }
            composable("perfil") {
                val vm = viewModel { PerfilViewModel(c.perfil, c.gestorSesion) }
                PantallaPerfil(vm)
            }
            composable("invitacion/{token}") { e ->
                val token = e.arguments?.getString("token").orEmpty()
                val vm = viewModel(key = "inv-$token") { InvitacionViewModel(c.familia, c.gestorSesion, token) }
                PantallaInvitacion(vm) { nav.popBackStack() }
            }
        }
    }
}

@Composable
private fun SelectorEspacio(sesion: EstadoSesion.Activa, alElegir: (String) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    TextButton(onClick = { abierto = true }) {
        Column {
            Text(
                stringResource(if (sesion.espacio.esFamiliar) R.string.espacio_familiar else R.string.espacio_personal),
                style = EstiloEtiqueta,
                color = ColorMenta,
            )
            Text(sesion.espacio.nombre, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Filled.ArrowDropDown, stringResource(R.string.cambiar_espacio), tint = Color.White)
    }
    DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
        sesion.contexto.espacios.forEach { e ->
            DropdownMenuItem(
                text = { Text(if (e.esFamiliar) stringResource(R.string.espacio_familia_nombre, e.nombre) else stringResource(R.string.espacio_personal_opcion)) },
                onClick = { abierto = false; alElegir(e.id) },
            )
        }
    }
}

/** Botón redondo semitransparente del encabezado (`.campana` del sitio web). */
@Composable
private fun BotonCircular(icono: ImageVector, descripcion: String, alPulsar: () -> Unit) {
    IconButton(
        onClick = alPulsar,
        modifier = Modifier.padding(horizontal = 2.dp).size(44.dp).clip(CircleShape).background(ColorTintaMedia),
    ) { Icon(icono, descripcion, tint = Color.White) }
}
