package mx.finanzasmart.movimientos.services

import io.ktor.http.HttpStatusCode
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.esViolacion
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.errores.validar
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.espacios.entities.AccesoEspacio
import mx.finanzasmart.espacios.entities.Permisos
import mx.finanzasmart.espacios.repositories.EspaciosRepository
import mx.finanzasmart.espacios.services.errorEspacio
import mx.finanzasmart.movimientos.entities.ActualizarMovimientoPeticion
import mx.finanzasmart.movimientos.entities.CrearMovimientoPeticion
import mx.finanzasmart.movimientos.entities.FiltrosMovimientos
import mx.finanzasmart.movimientos.entities.Movimiento
import mx.finanzasmart.movimientos.entities.MovimientoEliminado
import mx.finanzasmart.movimientos.entities.PaginaMovimientos
import mx.finanzasmart.movimientos.repositories.MovimientosRepository
import mx.finanzasmart.notificaciones.services.NotificacionesService
import mx.finanzasmart.tiemporeal.services.TiempoRealService

private fun errorPermiso() = ErrorNegocio(HttpStatusCode.Forbidden, "SIN_PERMISO", "No tienes permiso para registrar movimientos en este espacio")
private fun errorPermisoEdicion() = ErrorNegocio(HttpStatusCode.Forbidden, "SIN_PERMISO", "No tienes permiso para editar o eliminar este movimiento")
private fun errorCategoria() = ErrorNegocio(HttpStatusCode.UnprocessableEntity, "CATEGORIA_INVALIDA", "La categoría no es válida para este movimiento")
private fun errorCuenta() = ErrorNegocio(HttpStatusCode.UnprocessableEntity, "CUENTA_INVALIDA", "La cuenta no pertenece al espacio o no está activa")
private fun errorMovimiento() = ErrorNegocio(HttpStatusCode.NotFound, "MOVIMIENTO_NO_ENCONTRADO", "No encontramos el movimiento")
private fun errorEliminado() = ErrorNegocio(HttpStatusCode.Conflict, "MOVIMIENTO_ELIMINADO", "El movimiento ya fue eliminado")
private fun errorConflicto() = ErrorNegocio(HttpStatusCode.Conflict, "CONFLICTO_VERSION", "El movimiento fue modificado por otra persona; recarga e intenta de nuevo")

class MovimientosService(
    private val bd: BaseDatos,
    private val repo: MovimientosRepository,
    private val espacios: EspaciosRepository,
    private val notificaciones: NotificacionesService,
    private val tiempoReal: TiempoRealService,
) {
    suspend fun crear(usuarioId: String, entrada: CrearMovimientoPeticion): Movimiento {
        val p = entrada.copy(descripcion = entrada.descripcion?.trim(), notas = entrada.notas?.trim())
        validar {
            regla(Reglas.esUuid(p.espacioId), "espacioId debe ser un UUID")
            regla(p.tipo == "GASTO" || p.tipo == "INGRESO", "tipo debe ser GASTO o INGRESO")
            regla(Reglas.esUuid(p.categoriaId), "categoriaId debe ser un UUID")
            regla(Reglas.esUuid(p.cuentaId), "cuentaId debe ser un UUID")
            regla((p.descripcion?.length ?: 0) <= 200, "La descripción no puede exceder 200 caracteres")
            regla((p.notas?.length ?: 0) <= 1000, "Las notas no pueden exceder 1000 caracteres")
        }
        validarMonto(p.monto)
        val fecha = p.fechaOperacion ?: Reglas.hoyMexico().toString()
        validarFecha(fecha)

        try {
            return bd.tx(usuarioId) { db ->
                val espacio = espacios.acceso(db, usuarioId, p.espacioId) ?: throw errorEspacio()
                if (!espacio.puede(Permisos.MOVIMIENTO_CREAR)) throw errorPermiso()
                if (!repo.categoriaExiste(db, espacio.id, p.categoriaId, p.tipo)) throw errorCategoria()
                if (!repo.cuentaExiste(db, espacio.id, p.cuentaId, espacio.monedaCodigo)) throw errorCuenta()
                val id = repo.crear(
                    db, espacio.id, p.tipo, p.monto, espacio.monedaCodigo, fecha, p.descripcion, p.notas, p.categoriaId, p.cuentaId, usuarioId,
                )
                val movimiento = repo.obtener(db, id) ?: throw errorMovimiento()
                val alertas = if (p.tipo == "GASTO") notificaciones.evaluarPresupuestos(db, espacio.id, listOf(fecha)) else emptyList()
                tiempoReal.publicar(db, espacio.id, TiempoRealService.MOVIMIENTOS, usuarioId)
                movimiento.copy(saldoCuenta = repo.saldoCuenta(db, p.cuentaId), alertas = alertas.ifEmpty { null })
            }
        } catch (e: Exception) {
            if (e.esViolacion("23503", "fk_mov_categoria_espacio", "fk_mov_categoria_tipo")) throw errorCategoria()
            if (e.esViolacion("23503", "fk_mov_origen_espacio", "fk_mov_origen_moneda", "fk_mov_destino_espacio", "fk_mov_destino_moneda")) {
                throw errorCuenta()
            }
            throw e
        }
    }

    suspend fun listar(
        usuarioId: String, espacioId: String?, categoria: String?, tipo: String?, cuenta: String?, desde: String?, hasta: String?,
        pagina: String?, limite: String?,
    ): PaginaMovimientos {
        val numPagina = pagina?.toIntOrNull()
        val numLimite = limite?.toIntOrNull()
        validar {
            regla(Reglas.esUuid(espacioId), "espacioId debe ser un UUID")
            regla(categoria == null || Reglas.esUuid(categoria), "categoria debe ser un UUID")
            regla(cuenta == null || Reglas.esUuid(cuenta), "cuenta debe ser un UUID")
            regla(tipo == null || tipo == "GASTO" || tipo == "INGRESO", "tipo debe ser GASTO o INGRESO")
            regla(desde == null || Reglas.esFecha(desde), "desde debe tener formato YYYY-MM-DD")
            regla(hasta == null || Reglas.esFecha(hasta), "hasta debe tener formato YYYY-MM-DD")
            regla(pagina == null || (numPagina != null && numPagina >= 1), "pagina debe ser un entero mayor a 0")
            regla(limite == null || (numLimite != null && numLimite in 1..100), "limite debe estar entre 1 y 100")
        }
        val espacio = espacios.acceso(usuarioId, espacioId!!) ?: throw errorEspacio()
        if (desde != null && hasta != null && desde > hasta) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "RANGO_FECHAS_INVALIDO", "La fecha inicial no puede ser posterior a la fecha final")
        }
        val filtros = FiltrosMovimientos(categoria, tipo, cuenta, desde, hasta, numPagina ?: 1, numLimite ?: 20)
        val (items, total) = repo.listar(espacio.id, filtros, espacio.soloPropios, usuarioId)
        return PaginaMovimientos(items, total, filtros.pagina, filtros.limite)
    }

    suspend fun actualizar(usuarioId: String, id: String, entrada: ActualizarMovimientoPeticion): Movimiento {
        val p = entrada.copy(descripcion = entrada.descripcion?.trim(), notas = entrada.notas?.trim())
        validar {
            regla(Reglas.esUuid(id), "El id del movimiento debe ser un UUID")
            regla(p.version >= 1, "version debe ser un entero mayor a 0")
            regla(p.categoriaId == null || Reglas.esUuid(p.categoriaId), "categoriaId debe ser un UUID")
            regla(p.cuentaId == null || Reglas.esUuid(p.cuentaId), "cuentaId debe ser un UUID")
            regla((p.descripcion?.length ?: 0) <= 200, "La descripción no puede exceder 200 caracteres")
            regla((p.notas?.length ?: 0) <= 1000, "Las notas no pueden exceder 1000 caracteres")
        }
        val hayCambios = p.monto != null || p.categoriaId != null || p.cuentaId != null || p.fechaOperacion != null ||
            p.descripcion != null || p.notas != null
        if (!hayCambios) throw ErrorNegocio(HttpStatusCode.BadRequest, "DATOS_INVALIDOS", "Indica al menos un campo para actualizar")
        p.monto?.let(::validarMonto)
        p.fechaOperacion?.let(::validarFecha)

        return bd.tx(usuarioId) { db ->
            val actual = repo.estado(db, id) ?: throw errorMovimiento()
            if (actual.eliminado) throw errorEliminado()
            val espacio = espacios.acceso(db, usuarioId, actual.espacioId) ?: throw errorEspacio()
            verificarEdicion(espacio, actual.registradoPor == usuarioId)
            if (actual.version != p.version) throw errorConflicto()
            if (actual.tipo == "TRANSFERENCIA") {
                throw ErrorNegocio(HttpStatusCode.BadRequest, "TIPO_NO_SOPORTADO", "Las transferencias no se pueden editar en esta versión")
            }
            if (p.categoriaId != null && !repo.categoriaExiste(db, actual.espacioId, p.categoriaId, actual.tipo)) throw errorCategoria()
            if (p.cuentaId != null && !repo.cuentaExiste(db, actual.espacioId, p.cuentaId, espacio.monedaCodigo)) throw errorCuenta()
            val anterior = repo.obtener(db, id) ?: throw errorMovimiento()
            val ok = repo.actualizar(db, id, p.version, actual.tipo, p.monto, p.categoriaId, p.cuentaId, p.fechaOperacion, p.descripcion, p.notas)
            if (!ok) throw errorConflicto()
            val nuevo = repo.obtener(db, id) ?: throw errorMovimiento()
            // Cambiar monto, categoría o fecha de un gasto mueve el consumo de los presupuestos (incluso del mes anterior).
            val alertas = if (actual.tipo == "GASTO") {
                notificaciones.evaluarPresupuestos(db, actual.espacioId, listOf(anterior.fechaOperacion, nuevo.fechaOperacion))
            } else {
                emptyList()
            }
            tiempoReal.publicar(db, actual.espacioId, TiempoRealService.MOVIMIENTOS, usuarioId)
            nuevo.copy(alertas = alertas.ifEmpty { null })
        }
    }

    suspend fun eliminar(usuarioId: String, id: String): MovimientoEliminado {
        validar { regla(Reglas.esUuid(id), "El id del movimiento debe ser un UUID") }
        return bd.tx(usuarioId) { db ->
            val actual = repo.estado(db, id) ?: throw errorMovimiento()
            if (actual.eliminado) throw errorEliminado()
            val espacio = espacios.acceso(db, usuarioId, actual.espacioId) ?: throw errorEspacio()
            verificarEdicion(espacio, actual.registradoPor == usuarioId)
            val anterior = repo.obtener(db, id) ?: throw errorMovimiento()
            if (!repo.eliminar(db, id, usuarioId)) throw errorEliminado()
            // Al quitar un gasto baja el consumo: se retiran las alertas que ya no aplican.
            if (actual.tipo == "GASTO") notificaciones.evaluarPresupuestos(db, actual.espacioId, listOf(anterior.fechaOperacion))
            tiempoReal.publicar(db, actual.espacioId, TiempoRealService.MOVIMIENTOS, usuarioId)
            MovimientoEliminado(id, true)
        }
    }

    private fun verificarEdicion(espacio: AccesoEspacio, esPropio: Boolean) {
        val permiso = if (esPropio) Permisos.MOVIMIENTO_EDITAR_PROPIO else Permisos.MOVIMIENTO_EDITAR_TODOS
        if (!espacio.puede(permiso)) throw errorPermisoEdicion()
    }

    private fun validarMonto(monto: Double) {
        if (!Reglas.esMontoValido(monto)) {
            val mensaje = when {
                monto <= 0 || !monto.isFinite() -> "El monto debe ser mayor a cero"
                monto > Reglas.MONTO_MAXIMO -> "El monto no puede exceder 999999999999.99"
                else -> "El monto debe tener máximo dos decimales"
            }
            throw ErrorNegocio(HttpStatusCode.BadRequest, "MONTO_INVALIDO", mensaje)
        }
    }

    private fun validarFecha(fecha: String) {
        if (!Reglas.esFecha(fecha)) throw ErrorNegocio(HttpStatusCode.BadRequest, "FECHA_INVALIDA", "La fecha de operación no es válida")
        if (fecha > Reglas.hoyMexico().toString()) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "FECHA_INVALIDA", "La fecha de operación no puede ser futura")
        }
    }
}
