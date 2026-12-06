package mx.finanzasmart.app.movimientos.services

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import mx.finanzasmart.app.compartido.validacion.Reglas
import mx.finanzasmart.app.compartido.validacion.regla
import mx.finanzasmart.app.movimientos.entities.Categoria
import mx.finanzasmart.app.movimientos.entities.CrearMovimientoPeticion
import mx.finanzasmart.app.movimientos.entities.Cuenta
import mx.finanzasmart.app.movimientos.entities.Movimiento
import mx.finanzasmart.app.movimientos.entities.ResumenMovimientos
import mx.finanzasmart.app.movimientos.repositories.MovimientosRepository
import java.time.LocalDate

/** Reglas de negocio de ingresos y gastos. */
class MovimientosService(private val repositorio: MovimientosRepository) {

    /** Carga en paralelo los movimientos (filtrados por tipo) y los saldos de las cuentas. */
    suspend fun resumen(espacioId: String, tipo: String?): ResumenMovimientos = coroutineScope {
        val pagina = async { repositorio.listar(espacioId, tipo) }
        val cuentas = async { repositorio.cuentas(espacioId) }
        val p = pagina.await()
        ResumenMovimientos(p.items, cuentas.await().filter { it.activa }, p.total)
    }

    suspend fun categorias(espacioId: String, tipo: String): List<Categoria> = repositorio.categorias(espacioId, tipo)

    suspend fun registrar(
        espacioId: String,
        tipo: String,
        montoTexto: String,
        categoria: Categoria?,
        cuenta: Cuenta?,
        fechaTexto: String,
        descripcion: String,
    ): Movimiento {
        val monto = Reglas.monto(montoTexto)
        val fecha = Reglas.fecha(fechaTexto)
        regla(tipo == "INGRESO" || tipo == "GASTO", "Elige si es ingreso o gasto.")
        regla(monto != null, "Escribe un monto mayor a cero, con máximo 2 decimales.")
        regla(categoria != null, "Elige una categoría.")
        regla(cuenta != null, "Elige una cuenta.")
        regla(fecha != null && !fecha.isAfter(LocalDate.now()), "La fecha debe tener el formato AAAA-MM-DD y no puede ser futura.")
        return repositorio.crear(
            CrearMovimientoPeticion(
                espacioId = espacioId,
                tipo = tipo,
                monto = monto!!,
                categoriaId = categoria!!.id,
                cuentaId = cuenta!!.id,
                fechaOperacion = fecha.toString(),
                descripcion = descripcion.trim().ifEmpty { null },
            ),
        )
    }

    suspend fun eliminar(movimiento: Movimiento) {
        repositorio.eliminar(movimiento.id)
    }
}
