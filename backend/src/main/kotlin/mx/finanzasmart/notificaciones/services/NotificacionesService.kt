package mx.finanzasmart.notificaciones.services

import io.ktor.http.HttpStatusCode
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.notificaciones.entities.NotificacionLeida
import mx.finanzasmart.notificaciones.entities.Notificaciones
import mx.finanzasmart.notificaciones.repositories.NotificacionesRepository
import java.math.BigDecimal

class NotificacionesService(private val repo: NotificacionesRepository) {

    /**
     * Evalúa los presupuestos del mes afectados por un GASTO recién registrado y genera alertas y notificaciones.
     * Se ejecuta en la misma transacción del movimiento para ver el consumo actualizado.
     */
    fun evaluarPresupuestos(db: Db, espacioId: String, categoriaId: String, fechaOperacion: String) {
        for (p in repo.presupuestosAfectados(db, espacioId, categoriaId, fechaOperacion)) {
            val consumo = p.porcentajeConsumo
            val (nivel, titulo) = when {
                consumo >= 100 -> "EXCEDIDO" to "Presupuesto excedido"
                consumo >= p.umbralAlertaPct -> "UMBRAL" to "Presupuesto cerca del límite"
                else -> continue
            }
            val alertaId = repo.crearAlerta(db, p.presupuestoId, nivel, consumo, p.gastado) ?: continue
            val pct = BigDecimal.valueOf(consumo).stripTrailingZeros().toPlainString()
            val mensaje = if (nivel == "EXCEDIDO") {
                "El presupuesto de ${p.categoriaNombre} superó el 100 % ($pct %)."
            } else {
                "El presupuesto de ${p.categoriaNombre} alcanzó el $pct % de su límite."
            }
            for (usuarioId in repo.destinatarios(db, espacioId)) {
                repo.crearNotificacion(db, usuarioId, titulo, mensaje, "alerta_presupuesto", alertaId)
            }
        }
    }

    suspend fun listar(usuarioId: String) = Notificaciones(repo.listar(usuarioId), repo.noLeidas(usuarioId))

    suspend fun marcarLeida(usuarioId: String, id: String): NotificacionLeida {
        if (!Reglas.esUuid(id) || !repo.pertenece(usuarioId, id)) {
            throw ErrorNegocio(HttpStatusCode.NotFound, "NOTIFICACION_NO_ENCONTRADA", "No encontramos la notificación")
        }
        repo.marcarLeida(usuarioId, id)
        return NotificacionLeida(id, true)
    }
}
