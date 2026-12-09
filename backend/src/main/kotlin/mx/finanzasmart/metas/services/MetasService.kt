package mx.finanzasmart.metas.services

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonObject
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.esViolacion
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.errores.validar
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.espacios.entities.Permisos
import mx.finanzasmart.espacios.repositories.EspaciosRepository
import mx.finanzasmart.espacios.services.errorEspacio
import mx.finanzasmart.metas.entities.ActualizarMetaPeticion
import mx.finanzasmart.metas.entities.AportePeticion
import mx.finanzasmart.metas.entities.AporteRegistrado
import mx.finanzasmart.metas.entities.CrearMetaPeticion
import mx.finanzasmart.metas.entities.EventoMeta
import mx.finanzasmart.metas.entities.Meta
import mx.finanzasmart.metas.entities.MetaDetalle
import mx.finanzasmart.metas.entities.ReporteMeta
import mx.finanzasmart.metas.entities.ResumenMeta
import mx.finanzasmart.metas.repositories.MetasRepository
import mx.finanzasmart.notificaciones.services.NotificacionesService
import mx.finanzasmart.tiemporeal.services.TiempoRealService

private fun errorMeta() = ErrorNegocio(HttpStatusCode.NotFound, "META_NO_ENCONTRADA", "No encontramos la meta")
private fun errorPermiso() = ErrorNegocio(HttpStatusCode.Forbidden, "SIN_PERMISO", "No tienes permiso para gestionar metas en este espacio")
private fun errorDuplicada() = ErrorNegocio(HttpStatusCode.Conflict, "META_DUPLICADA", "Ya tienes una meta con ese nombre")
private fun errorCerrada() = ErrorNegocio(HttpStatusCode.Conflict, "META_CERRADA", "No se puede editar una meta cancelada o lograda")
private fun errorNoActiva() = ErrorNegocio(HttpStatusCode.Conflict, "META_NO_ACTIVA", "Solo puedes aportar a metas activas")

private val CAMPOS_AUDITADOS = listOf("nombre", "descripcion", "monto_objetivo", "fecha_limite", "estado")

class MetasService(
    private val bd: BaseDatos,
    private val repo: MetasRepository,
    private val espacios: EspaciosRepository,
    private val notificaciones: NotificacionesService,
    private val tiempoReal: TiempoRealService,
) {
    suspend fun listar(usuarioId: String, espacioId: String?): List<Meta> {
        validar { regla(Reglas.esUuid(espacioId), "espacioId debe ser un UUID") }
        val espacio = espacios.acceso(usuarioId, espacioId!!) ?: throw errorEspacio()
        return repo.listar(espacio.id)
    }

    suspend fun detalle(usuarioId: String, id: String): MetaDetalle {
        if (!Reglas.esUuid(id)) throw errorMeta()
        val guardada = repo.obtener(id) ?: throw errorMeta()
        espacios.acceso(usuarioId, guardada.espacioId) ?: throw errorMeta()
        return MetaDetalle(guardada.meta, repo.aportes(id))
    }

    suspend fun reportes(
        usuarioId: String, espacioId: String?, metaId: String?, desde: String?, hasta: String?, estado: String?, limite: String?,
    ): List<ReporteMeta> {
        val numLimite = limite?.toIntOrNull()
        validar {
            regla(Reglas.esUuid(espacioId), "espacioId debe ser un UUID")
            regla(metaId == null || Reglas.esUuid(metaId), "metaId debe ser un UUID")
            regla(desde == null || Reglas.esFecha(desde), "desde debe tener formato YYYY-MM-DD")
            regla(hasta == null || Reglas.esFecha(hasta), "hasta debe tener formato YYYY-MM-DD")
            regla(estado == null || estado in setOf("ACTIVAS", "LOGRADAS", "TODAS"), "estado debe ser ACTIVAS, LOGRADAS o TODAS")
            regla(limite == null || (numLimite != null && numLimite in 1..200), "limite debe estar entre 1 y 200")
        }
        val espacio = espacios.acceso(usuarioId, espacioId!!) ?: throw errorEspacio()
        if (desde != null && hasta != null && desde > hasta) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "RANGO_FECHAS_INVALIDO", "La fecha inicial no puede ser posterior a la fecha final")
        }
        val filas = repo.reportes(espacio.id, metaId, desde, hasta, estado ?: "TODAS", numLimite ?: 20)
        return filas.groupBy { it.meta.id }.values.map { grupo ->
            val primera = grupo.first()
            ReporteMeta(
                meta = primera.meta,
                creadaEn = primera.creadaEn,
                resumen = ResumenMeta(primera.totalAportado, primera.cantidadAportes, primera.promedioAporte, primera.ultimoAporte),
                eventos = grupo.filter { it.eventoId != null }.map { f ->
                    EventoMeta(
                        id = f.eventoId!!, tipo = f.eventoTipo!!, fecha = f.eventoFecha!!, monto = f.eventoMonto,
                        integrante = f.integrante, acumuladoDespues = f.acumuladoDespues,
                        cambios = cambios(f.datosAntes, f.datosDespues),
                    )
                },
                eventosTotal = primera.eventosTotal,
                serieAportes = primera.serie,
            )
        }
    }

    private fun cambios(antes: JsonObject?, despues: JsonObject?): List<String> =
        (despues ?: return emptyList()).keys.filter { it in CAMPOS_AUDITADOS && antes?.get(it) != despues[it] }

    suspend fun crear(usuarioId: String, entrada: CrearMetaPeticion): Meta {
        val p = entrada.copy(nombre = entrada.nombre.trim(), descripcion = entrada.descripcion?.trim())
        validar {
            regla(Reglas.esUuid(p.espacioId), "espacioId debe ser un UUID")
            regla(p.nombre.length in 1..80, "El nombre es obligatorio")
            regla((p.descripcion?.length ?: 0) <= 200, "La descripción no puede exceder 200 caracteres")
        }
        validarObjetivo(p.montoObjetivo)
        validarFechaLimite(p.fechaLimite)
        try {
            val id = bd.tx(usuarioId) { db ->
                val espacio = espacios.acceso(db, usuarioId, p.espacioId) ?: throw errorEspacio()
                if (!espacio.puede(Permisos.META_GESTIONAR)) throw errorPermiso()
                if (repo.nombreDuplicado(db, espacio.id, p.nombre)) throw errorDuplicada()
                tiempoReal.publicar(db, espacio.id, TiempoRealService.METAS, usuarioId)
                repo.crear(db, espacio.id, p.nombre, p.descripcion, p.montoObjetivo, espacio.monedaCodigo, p.fechaLimite, usuarioId)
            }
            return repo.obtener(id)?.meta ?: throw errorMeta()
        } catch (e: Exception) {
            if (e.esViolacion("23505", "ux_meta_nombre")) throw errorDuplicada()
            throw e
        }
    }

    suspend fun actualizar(usuarioId: String, id: String, entrada: ActualizarMetaPeticion): Meta {
        val p = entrada.copy(nombre = entrada.nombre?.trim(), descripcion = entrada.descripcion?.trim())
        validar {
            regla(Reglas.esUuid(id), "El id de la meta debe ser un UUID")
            regla(p.nombre == null || p.nombre.length in 1..80, "El nombre es obligatorio")
            regla((p.descripcion?.length ?: 0) <= 200, "La descripción no puede exceder 200 caracteres")
            regla(p.estado == null || p.estado in setOf("ACTIVA", "PAUSADA", "CANCELADA"), "El estado de la meta no es válido")
        }
        p.montoObjetivo?.let(::validarObjetivo)
        p.fechaLimite?.let(::validarFechaLimite)
        if (listOf(p.nombre, p.descripcion, p.montoObjetivo, p.fechaLimite, p.estado).all { it == null }) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "DATOS_INVALIDOS", "Indica al menos un campo para actualizar")
        }
        try {
            bd.tx(usuarioId) { db ->
                val actual = repo.obtener(db, id) ?: throw errorMeta()
                val espacio = espacios.acceso(db, usuarioId, actual.espacioId) ?: throw errorMeta()
                if (!espacio.puede(Permisos.META_GESTIONAR)) throw errorPermiso()
                if (actual.meta.estado == "CANCELADA" || actual.meta.estado == "LOGRADA") throw errorCerrada()
                if (p.nombre != null && repo.nombreDuplicado(db, espacio.id, p.nombre, id)) throw errorDuplicada()
                repo.actualizar(db, id, p.nombre, p.descripcion, p.montoObjetivo, p.fechaLimite, p.estado)
                tiempoReal.publicar(db, actual.espacioId, TiempoRealService.METAS, usuarioId)
                // Si se bajó el objetivo (o se reactivó) y lo aportado ya lo cubre, la meta queda lograda.
                val meta = repo.obtener(db, id)?.meta ?: throw errorMeta()
                if (meta.estado == "ACTIVA" && meta.aportado >= meta.montoObjetivo) {
                    repo.marcarLograda(db, id)
                    notificaciones.metaLograda(db, actual.espacioId, id, meta.nombre)
                }
            }
            return repo.obtener(id)?.meta ?: throw errorMeta()
        } catch (e: Exception) {
            if (e.esViolacion("23505", "ux_meta_nombre")) throw errorDuplicada()
            throw e
        }
    }

    suspend fun registrarAporte(usuarioId: String, id: String, entrada: AportePeticion): AporteRegistrado {
        val p = entrada.copy(nota = entrada.nota?.trim())
        validar {
            regla(Reglas.esUuid(id), "El id de la meta debe ser un UUID")
            regla((p.nota?.length ?: 0) <= 200, "La nota no puede exceder 200 caracteres")
        }
        if (!Reglas.esMontoValido(p.monto)) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "MONTO_APORTE_INVALIDO", "El monto debe ser mayor a cero")
        }
        val fecha = p.fechaAporte ?: Reglas.hoyMexico().toString()
        if (!Reglas.esFecha(fecha) || fecha > Reglas.hoyMexico().toString()) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "FECHA_APORTE_INVALIDA", "La fecha del aporte no puede ser futura")
        }
        return bd.tx(usuarioId) { db ->
            val (guardada, estabaBloqueada) = repo.bloquearParaAporte(db, id)
            if (guardada == null) throw errorMeta()
            val espacio = espacios.acceso(db, usuarioId, guardada.espacioId) ?: throw errorMeta()
            if (!espacio.puede(Permisos.META_GESTIONAR)) throw errorPermiso()
            val estado = guardada.meta.estado
            if (estado != "ACTIVA" && !(estabaBloqueada && estado == "LOGRADA")) throw errorNoActiva()

            val aporte = repo.registrarAporte(db, id, p.monto, fecha, p.nota, usuarioId)
            var meta = repo.obtener(db, id)?.meta ?: throw errorMeta()
            val lograda = meta.aportado >= meta.montoObjetivo
            if (lograda && meta.estado != "LOGRADA") {
                repo.marcarLograda(db, id)
                notificaciones.metaLograda(db, guardada.espacioId, id, meta.nombre)
                meta = repo.obtener(db, id)?.meta ?: throw errorMeta()
            }
            tiempoReal.publicar(db, guardada.espacioId, TiempoRealService.METAS, usuarioId)
            AporteRegistrado(aporte, meta, lograda)
        }
    }

    private fun validarObjetivo(monto: Double) {
        if (!Reglas.esMontoValido(monto)) {
            val mensaje = when {
                monto <= 0 || !monto.isFinite() -> "El objetivo debe ser mayor a cero"
                monto > Reglas.MONTO_MAXIMO -> "El objetivo no puede exceder 999999999999.99"
                else -> "El objetivo debe tener máximo dos decimales"
            }
            throw ErrorNegocio(HttpStatusCode.BadRequest, "MONTO_OBJETIVO_INVALIDO", mensaje)
        }
    }

    private fun validarFechaLimite(fecha: String) {
        if (!Reglas.esFecha(fecha) || fecha <= Reglas.hoyMexico().toString()) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "FECHA_LIMITE_INVALIDA", "La fecha límite debe ser futura")
        }
    }
}
