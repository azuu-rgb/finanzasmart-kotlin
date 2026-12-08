package mx.finanzasmart.presupuestos.services

import io.ktor.http.HttpStatusCode
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.esViolacion
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.errores.validar
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.espacios.entities.Permisos
import mx.finanzasmart.espacios.repositories.EspaciosRepository
import mx.finanzasmart.espacios.services.errorEspacio
import mx.finanzasmart.notificaciones.services.NotificacionesService
import mx.finanzasmart.tiemporeal.services.TiempoRealService
import mx.finanzasmart.presupuestos.entities.ActualizarPresupuestoPeticion
import mx.finanzasmart.presupuestos.entities.CrearPresupuestoPeticion
import mx.finanzasmart.presupuestos.entities.Presupuesto
import mx.finanzasmart.presupuestos.repositories.PresupuestosRepository

private fun errorPermiso() = ErrorNegocio(HttpStatusCode.Forbidden, "SIN_PERMISO", "No tienes permiso para gestionar presupuestos en este espacio")
private fun errorCategoria() = ErrorNegocio(HttpStatusCode.UnprocessableEntity, "CATEGORIA_INVALIDA", "La categoría debe ser de gasto y pertenecer al espacio")
private fun errorDuplicado() = ErrorNegocio(HttpStatusCode.Conflict, "PRESUPUESTO_DUPLICADO", "Ya existe un presupuesto para esa categoría y mes")
private fun errorNoEncontrado() = ErrorNegocio(HttpStatusCode.NotFound, "PRESUPUESTO_NO_ENCONTRADO", "No encontramos el presupuesto")

class PresupuestosService(
    private val bd: BaseDatos,
    private val repo: PresupuestosRepository,
    private val espacios: EspaciosRepository,
    private val notificaciones: NotificacionesService,
    private val tiempoReal: TiempoRealService,
) {
    suspend fun listar(usuarioId: String, espacioId: String?, periodo: String?): List<Presupuesto> {
        validar {
            regla(Reglas.esUuid(espacioId), "espacioId debe ser un UUID")
            regla(periodo == null || Reglas.esPeriodo(periodo), "El periodo debe tener formato YYYY-MM")
        }
        val espacio = espacios.acceso(usuarioId, espacioId!!) ?: throw errorEspacio()
        return repo.listar(espacio.id, periodo)
    }

    suspend fun crear(usuarioId: String, p: CrearPresupuestoPeticion): Presupuesto {
        validar {
            regla(Reglas.esUuid(p.espacioId), "espacioId debe ser un UUID")
            regla(Reglas.esUuid(p.categoriaId), "categoriaId debe ser un UUID")
            regla(Reglas.esPeriodo(p.periodo), "El periodo debe tener formato YYYY-MM")
            regla(p.umbralAlertaPct == null || p.umbralAlertaPct in 1..100, "El umbral debe estar entre 1 y 100")
        }
        validarLimite(p.limite)
        val periodoInicio = "${p.periodo}-01"
        try {
            val id = bd.tx(usuarioId) { db ->
                val espacio = espacios.acceso(db, usuarioId, p.espacioId) ?: throw errorEspacio()
                if (!espacio.puede(Permisos.PRESUPUESTO_GESTIONAR)) throw errorPermiso()
                if (!repo.categoriaGastoExiste(db, espacio.id, p.categoriaId)) throw errorCategoria()
                if (repo.duplicadoActivo(db, espacio.id, p.categoriaId, periodoInicio)) throw errorDuplicado()
                val nuevo = repo.crear(db, espacio.id, p.categoriaId, periodoInicio, p.limite, p.umbralAlertaPct ?: 90, espacio.monedaCodigo, usuarioId)
                // Si ya había gastos en el mes, el presupuesto puede nacer cerca del límite o excedido.
                notificaciones.evaluarPresupuesto(db, espacio.id, nuevo)
                tiempoReal.publicar(db, espacio.id, TiempoRealService.PRESUPUESTOS, usuarioId)
                nuevo
            }
            return repo.obtener(id)?.presupuesto ?: throw errorNoEncontrado()
        } catch (e: Exception) {
            if (e.esViolacion("23505", "ux_presupuesto_periodo")) throw errorDuplicado()
            throw e
        }
    }

    suspend fun actualizar(usuarioId: String, id: String, p: ActualizarPresupuestoPeticion): Presupuesto {
        validar {
            regla(Reglas.esUuid(id), "El id del presupuesto debe ser un UUID")
            regla(p.umbralAlertaPct == null || p.umbralAlertaPct in 1..100, "El umbral debe estar entre 1 y 100")
        }
        if (p.limite == null && p.umbralAlertaPct == null && p.activo == null) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "DATOS_INVALIDOS", "Indica al menos un campo para actualizar")
        }
        p.limite?.let(::validarLimite)
        try {
            bd.tx(usuarioId) { db ->
                val actual = repo.obtener(db, id) ?: throw errorNoEncontrado()
                val espacio = espacios.acceso(db, usuarioId, actual.espacioId) ?: throw errorNoEncontrado()
                if (!espacio.puede(Permisos.PRESUPUESTO_GESTIONAR)) throw errorPermiso()
                if (p.activo == true && !actual.presupuesto.activo &&
                    repo.duplicadoActivo(db, espacio.id, actual.presupuesto.categoriaId, "${actual.presupuesto.periodo}-01", id)
                ) {
                    throw errorDuplicado()
                }
                repo.actualizar(db, id, p.limite, p.umbralAlertaPct, p.activo)
                // Cambiar el límite o el umbral cambia el nivel de alerta.
                notificaciones.evaluarPresupuesto(db, espacio.id, id)
                tiempoReal.publicar(db, espacio.id, TiempoRealService.PRESUPUESTOS, usuarioId)
            }
            return repo.obtener(id)?.presupuesto ?: throw errorNoEncontrado()
        } catch (e: Exception) {
            if (e.esViolacion("23505", "ux_presupuesto_periodo")) throw errorDuplicado()
            throw e
        }
    }

    private fun validarLimite(limite: Double) {
        if (!Reglas.esMontoValido(limite)) {
            val mensaje = when {
                limite <= 0 || !limite.isFinite() -> "El límite debe ser mayor a cero"
                limite > Reglas.MONTO_MAXIMO -> "El límite no puede exceder 999999999999.99"
                else -> "El límite debe tener máximo dos decimales"
            }
            throw ErrorNegocio(HttpStatusCode.BadRequest, "LIMITE_INVALIDO", mensaje)
        }
    }
}
