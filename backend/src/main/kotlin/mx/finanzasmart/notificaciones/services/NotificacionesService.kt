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
     * Devuelve los mensajes de las alertas nuevas para mostrarlos a quien registró el gasto.
     */
    fun evaluarPresupuestos(db: Db, espacioId: String, fechas: Collection<String>): List<String> {
        if (fechas.isEmpty()) return emptyList()
        return repo.presupuestosDelPeriodo(db, espacioId, fechas.distinct()).mapNotNull { evaluar(db, espacioId, it) }
    }

    /** Recalcula las alertas de un presupuesto recién creado o editado (cambió el límite o el umbral). */
    fun evaluarPresupuesto(db: Db, espacioId: String, presupuestoId: String) {
        repo.presupuesto(db, presupuestoId).forEach { evaluar(db, espacioId, it) }
    }

    /** Devuelve el mensaje si se generó una alerta nueva. */
    private fun evaluar(db: Db, espacioId: String, p: PresupuestoAfectado): String? {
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
            else -> return null
        }
        val alertaId = repo.crearAlerta(db, p.presupuestoId, nivel, consumo, p.gastado) ?: return null
        val pct = BigDecimal.valueOf(consumo).stripTrailingZeros().toPlainString()
        val mensaje = if (nivel == "EXCEDIDO") {
            "El presupuesto de ${p.categoriaNombre} superó el 100 % ($pct %)."
        } else {
            "El presupuesto de ${p.categoriaNombre} alcanzó el $pct % de su límite."
        }
        for (usuarioId in repo.destinatarios(db, espacioId, "notif_alerta_presupuesto")) {
            repo.crearNotificacion(db, usuarioId, "ALERTA_PRESUPUESTO", titulo, mensaje, "alerta_presupuesto", alertaId)
        }
        return mensaje
    }

    /** Avisa a los integrantes del espacio que una meta se logró (respeta la preferencia notif_meta). */
    fun metaLograda(db: Db, espacioId: String, metaId: String, nombre: String) {
        for (usuarioId in repo.destinatarios(db, espacioId, "notif_meta")) {
            repo.crearNotificacion(db, usuarioId, "META_LOGRADA", "Meta lograda", "¡Lograste la meta «$nombre»!", "meta_ahorro", metaId)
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
