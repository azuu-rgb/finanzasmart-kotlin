package mx.finanzasmart.app.notificaciones.services

import mx.finanzasmart.app.notificaciones.entities.Notificacion
import mx.finanzasmart.app.notificaciones.entities.Notificaciones
import mx.finanzasmart.app.notificaciones.repositories.NotificacionesRepository

/** Bandeja de notificaciones: alertas de presupuesto, metas logradas, invitaciones, etc. */
class NotificacionesService(private val repositorio: NotificacionesRepository) {
    suspend fun bandeja(): Notificaciones = repositorio.listar()

    /** Marca la notificación en el servidor y devuelve la bandeja actualizada sin volver a pedirla. */
    suspend fun marcarLeida(bandeja: Notificaciones, n: Notificacion): Notificaciones {
        if (n.leida) return bandeja
        repositorio.marcarLeida(n.id)
        return bandeja.copy(
            items = bandeja.items.map { if (it.id == n.id) it.copy(leida = true) else it },
            noLeidas = (bandeja.noLeidas - 1).coerceAtLeast(0),
        )
    }
}
