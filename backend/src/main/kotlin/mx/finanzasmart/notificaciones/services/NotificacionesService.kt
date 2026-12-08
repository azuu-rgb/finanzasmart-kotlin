package mx.finanzasmart.notificaciones.services

import io.ktor.http.HttpStatusCode
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.notificaciones.entities.NotificacionLeida
import mx.finanzasmart.notificaciones.entities.Notificaciones
import mx.finanzasmart.notificaciones.entities.PresupuestoAfectado
import mx.finanzasmart.notificaciones.repositories.NotificacionesRepository
import java.math.BigDecimal

class NotificacionesService(private val repo: NotificacionesRepository) {

    /**
     * Recalcula las alertas de los presupuestos del espacio en los meses de [fechas] después de registrar, editar
     * o eliminar un gasto. Se ejecuta en la misma transacción del movimiento para ver el consumo actualizado.
     */
    fun evaluarPresupuestos(db: Db, espacioId: String, fechas: Collection<String>) {
        if (fechas.isEmpty()) return
        repo.presupuestosDelPeriodo(db, espacioId, fechas.distinct()).forEach { evaluar(db, espacioId, it) }
    }

    /** Recalcula las alertas de un presupuesto recién creado o editado (cambió el límite o el umbral). */
    fun evaluarPresupuesto(db: Db, espacioId: String, presupuestoId: String) {
        repo.presupuesto(db, presupuestoId).forEach { evaluar(db, espacioId, it) }
    }

    private fun evaluar(db: Db, espacioId: String, p: PresupuestoAfectado) {
        val consumo = p.porcentajeConsumo
        // Si el consumo bajó (se eliminó o editó un gasto, o se subió el límite), la alerta deja de estar vigente
        // y se borra; así se vuelve a avisar cuando se alcance de nuevo.
        repo.retirarAlertas(
            db, p.presupuestoId,
            buildList {
                if (consumo < 100) add("EXCEDIDO")
                if (consumo < p.umbralAlertaPct) add("UMBRAL")
            },
        )
        val (nivel, titulo) = when {
            consumo >= 100 -> "EXCEDIDO" to "Presupuesto excedido"
            consumo >= p.umbralAlertaPct -> "UMBRAL" to "Presupuesto cerca del límite"
            else -> return
        }
        val alertaId = repo.crearAlerta(db, p.presupuestoId, nivel, consumo, p.gastado) ?: return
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

    suspend fun listar(usuarioId: String) = Notificaciones(repo.listar(usuarioId), repo.noLeidas(usuarioId))

    suspend fun marcarLeida(usuarioId: String, id: String): NotificacionLeida {
        if (!Reglas.esUuid(id) || !repo.pertenece(usuarioId, id)) {
            throw ErrorNegocio(HttpStatusCode.NotFound, "NOTIFICACION_NO_ENCONTRADA", "No encontramos la notificación")
        }
        repo.marcarLeida(usuarioId, id)
        return NotificacionLeida(id, true)
    }
}
