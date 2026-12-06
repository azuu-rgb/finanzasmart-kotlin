package mx.finanzasmart.app.presupuestos.services

import mx.finanzasmart.app.compartido.validacion.Reglas
import mx.finanzasmart.app.compartido.validacion.regla
import mx.finanzasmart.app.movimientos.entities.Categoria
import mx.finanzasmart.app.movimientos.repositories.MovimientosRepository
import mx.finanzasmart.app.presupuestos.entities.ActualizarPresupuestoPeticion
import mx.finanzasmart.app.presupuestos.entities.CrearPresupuestoPeticion
import mx.finanzasmart.app.presupuestos.entities.FormularioPresupuesto
import mx.finanzasmart.app.presupuestos.entities.Presupuesto
import mx.finanzasmart.app.presupuestos.repositories.PresupuestosRepository
import java.math.BigDecimal
import java.time.YearMonth

/** Reglas de negocio de los presupuestos mensuales por categoría. */
class PresupuestosService(
    private val repositorio: PresupuestosRepository,
    private val catalogos: MovimientosRepository,
) {
    suspend fun delPeriodo(espacioId: String, periodo: String): List<Presupuesto> =
        repositorio.listar(espacioId, periodo).sortedByDescending { it.porcentajeConsumo }

    /** Solo se presupuestan gastos. */
    suspend fun categoriasDeGasto(espacioId: String): List<Categoria> = catalogos.categorias(espacioId, "GASTO")

    fun desplazarPeriodo(periodo: String, meses: Long): String = YearMonth.parse(periodo).plusMonths(meses).toString()

    fun formularioEdicion(p: Presupuesto): FormularioPresupuesto =
        FormularioPresupuesto(
            editando = p,
            limite = BigDecimal.valueOf(p.limite).stripTrailingZeros().toPlainString(),
            umbral = p.umbralAlertaPct.toString(),
        )

    suspend fun guardar(espacioId: String, periodo: String, f: FormularioPresupuesto): Presupuesto {
        val limite = Reglas.monto(f.limite)
        val umbral = f.umbral.trim().toIntOrNull()
        regla(limite != null, "Escribe un límite mayor a cero, con máximo 2 decimales.")
        regla(umbral != null && umbral in 1..100, "El aviso va de 1 a 100 %.")
        val editando = f.editando
        return if (editando != null) {
            repositorio.actualizar(editando.id, ActualizarPresupuestoPeticion(limite = limite, umbralAlertaPct = umbral))
        } else {
            val categoria = f.categoria
            regla(categoria != null, "Elige una categoría.")
            repositorio.crear(CrearPresupuestoPeticion(espacioId, categoria!!.id, periodo, limite!!, umbral))
        }
    }
}
