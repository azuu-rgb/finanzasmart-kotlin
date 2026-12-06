package mx.finanzasmart.actividad.services

import mx.finanzasmart.actividad.entities.ActividadRespuesta
import mx.finanzasmart.actividad.entities.EventoActividad
import mx.finanzasmart.actividad.repositories.ActividadDeshabilitada
import mx.finanzasmart.actividad.repositories.ActividadMongoRepository
import mx.finanzasmart.actividad.repositories.ActividadRepository
import org.slf4j.LoggerFactory
import java.time.Instant
import java.util.UUID

/**
 * Bitácora de actividad orientada a eventos:
 * petición exitosa -> se publica un evento en la cola -> el consumidor lo guarda en MongoDB.
 * Publicar nunca bloquea ni hace fallar la petición del usuario.
 */
class ActividadService(
    private val cola: ColaEventos,
    private val repositorio: ActividadRepository,
    private val reloj: () -> Instant = Instant::now,
) {
    private val log = LoggerFactory.getLogger(ActividadService::class.java)

    /** Conecta el consumidor de la cola con el almacén NoSQL. */
    suspend fun iniciar() {
        runCatching { repositorio.preparar() }.onFailure { log.warn("No se pudieron crear los índices de MongoDB", it) }
        cola.consumir { evento -> repositorio.guardar(evento) }
        log.info("Bitácora de actividad: cola={}, almacén={}", cola.nombre, repositorio.nombre)
    }

    /** Publica la acción si corresponde a una operación conocida del API; devuelve el evento publicado. */
    fun registrar(usuarioId: String, metodo: String, ruta: String, estado: Int): EventoActividad? {
        val (accion, descripcion) = describir(metodo, ruta) ?: return null
        val ahora = reloj()
        val evento = EventoActividad(
            id = UUID.randomUUID().toString(),
            usuarioId = usuarioId,
            accion = accion,
            descripcion = descripcion,
            metodo = metodo,
            ruta = ruta,
            estado = estado,
            marcaTiempo = ahora.toEpochMilli(),
            fecha = ahora.toString(),
        )
        try {
            cola.publicar(evento)
        } catch (e: Exception) {
            log.warn("No se pudo publicar el evento {} en la cola", accion, e)
        }
        return evento
    }

    suspend fun listar(usuarioId: String, limite: Int): ActividadRespuesta =
        ActividadRespuesta(cola.nombre, repositorio.nombre, repositorio.listar(usuarioId, limite.coerceIn(1, 100)))

    fun cerrar() {
        cola.cerrar()
        repositorio.cerrar()
    }

    companion object {
        private val logFabrica = LoggerFactory.getLogger(ActividadService::class.java)

        /**
         * Crea la cola y el almacén según las variables de entorno. Si RabbitMQ o MongoDB no están
         * configurados o no responden al arrancar, se usa la alternativa local y el API arranca igual.
         */
        fun crear(amqpUrl: String?, mongodbUri: String?, mongodbBaseDatos: String): ActividadService {
            val cola: ColaEventos = amqpUrl?.let { url ->
                runCatching { ColaRabbitMq(url) }
                    .onFailure { logFabrica.warn("No se pudo conectar a RabbitMQ; se usa la cola en memoria", it) }
                    .getOrNull()
            } ?: ColaEnMemoria()
            val repositorio: ActividadRepository = mongodbUri?.let { uri ->
                runCatching { ActividadMongoRepository(uri, mongodbBaseDatos) }
                    .onFailure { logFabrica.warn("No se pudo configurar MongoDB; bitácora deshabilitada", it) }
                    .getOrNull()
            } ?: ActividadDeshabilitada()
            return ActividadService(cola, repositorio)
        }

        private val ID = Regex("^[0-9a-fA-F-]{8,}$")

        /** Plantilla de la ruta: los ids (UUID) se reemplazan por {id}. */
        fun plantilla(ruta: String): String =
            ruta.trimEnd('/').split('/').joinToString("/") { if (ID.matches(it)) "{id}" else it }

        private val ACCIONES = mapOf(
            "POST /api/movimientos" to ("MOVIMIENTO_CREADO" to "Registró un movimiento"),
            "PATCH /api/movimientos/{id}" to ("MOVIMIENTO_EDITADO" to "Editó un movimiento"),
            "DELETE /api/movimientos/{id}" to ("MOVIMIENTO_ELIMINADO" to "Eliminó un movimiento"),
            "POST /api/presupuestos" to ("PRESUPUESTO_CREADO" to "Creó un presupuesto"),
            "PATCH /api/presupuestos/{id}" to ("PRESUPUESTO_EDITADO" to "Editó un presupuesto"),
            "POST /api/metas" to ("META_CREADA" to "Creó una meta de ahorro"),
            "PATCH /api/metas/{id}" to ("META_EDITADA" to "Editó una meta de ahorro"),
            "POST /api/metas/{id}/aportes" to ("APORTE_REGISTRADO" to "Aportó a una meta de ahorro"),
            "POST /api/familias" to ("FAMILIA_CREADA" to "Creó una familia"),
            "POST /api/familias/unirse" to ("FAMILIA_UNION" to "Se unió a una familia con código"),
            "POST /api/familias/{id}/invitaciones" to ("INVITACION_ENVIADA" to "Envió una invitación familiar"),
            "POST /api/familias/{id}/invitaciones/{id}/cancelar" to ("INVITACION_CANCELADA" to "Canceló una invitación familiar"),
            "POST /api/invitaciones/{token}/aceptar" to ("INVITACION_ACEPTADA" to "Aceptó una invitación familiar"),
            "PATCH /api/perfil" to ("PERFIL_EDITADO" to "Actualizó su perfil"),
            "POST /api/perfil/contrasena" to ("CONTRASENA_CAMBIADA" to "Cambió su contraseña"),
            "POST /api/reportes/exportar" to ("REPORTE_EXPORTADO" to "Exportó un reporte CSV"),
            "PATCH /api/analisis/recomendaciones/{id}/descartar" to ("RECOMENDACION_DESCARTADA" to "Descartó una recomendación"),
            "PATCH /api/notificaciones/{id}/leida" to ("NOTIFICACION_LEIDA" to "Leyó una notificación"),
        )

        fun describir(metodo: String, ruta: String): Pair<String, String>? {
            val clave = "${metodo.uppercase()} ${plantilla(ruta)}"
            ACCIONES[clave]?.let { return it }
            // El token de invitación no es UUID: se normaliza aparte.
            if (metodo.equals("POST", true) && Regex("^/api/invitaciones/[^/]+/aceptar$").matches(ruta)) {
                return ACCIONES.getValue("POST /api/invitaciones/{token}/aceptar")
            }
            return null
        }
    }
}
