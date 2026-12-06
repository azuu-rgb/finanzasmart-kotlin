package mx.finanzasmart.app.compartido.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import mx.finanzasmart.app.R

/** Traduce los estados que devuelve el API (ACTIVA, PENDIENTE...); si no se conoce, lo muestra capitalizado. */
@Composable
fun textoEstado(estado: String): String = when (estado.uppercase()) {
    "ACTIVA" -> stringResource(R.string.estado_activa)
    "LOGRADA" -> stringResource(R.string.estado_lograda)
    "PAUSADA" -> stringResource(R.string.estado_pausada)
    "CANCELADA" -> stringResource(R.string.estado_cancelada)
    "PENDIENTE" -> stringResource(R.string.estado_pendiente)
    "ACEPTADA" -> stringResource(R.string.estado_aceptada)
    "EXPIRADA", "VENCIDA" -> stringResource(R.string.estado_expirada)
    "ADMIN", "EDITOR", "LECTOR" -> textoRol(estado)
    else -> estado.lowercase().replaceFirstChar { it.uppercase() }
}

/** Nombre del rol familiar en el idioma del dispositivo. */
@Composable
fun textoRol(rol: String): String = when (rol.uppercase()) {
    "ADMIN" -> stringResource(R.string.rol_admin)
    "EDITOR" -> stringResource(R.string.rol_editor)
    "LECTOR" -> stringResource(R.string.rol_lector)
    else -> rol
}
