package mx.finanzasmart.app.movimientos.entities

import kotlinx.serialization.Serializable

@Serializable
data class Cuenta(
    val id: String,
    val nombre: String,
    val tipo: String,
    val monedaCodigo: String,
    val saldoActual: Double,
    val activa: Boolean,
)

@Serializable
data class Categoria(val id: String, val nombre: String, val tipo: String)

@Serializable
data class Movimiento(
    val id: String,
    /** INGRESO, GASTO o TRANSFERENCIA */
    val tipo: String,
    val monto: Double,
    val monedaCodigo: String,
    val fechaOperacion: String,
    val descripcion: String? = null,
    val notas: String? = null,
    val categoriaId: String? = null,
    val categoriaNombre: String? = null,
    val cuentaId: String? = null,
    val cuentaNombre: String? = null,
    val registradoPor: String,
    val integrante: String? = null,
    val version: Int,
    val creadoEn: String,
    val actualizadoEn: String,
    /** Alertas de presupuesto que disparó el gasto (solo en la respuesta al registrarlo). */
    val alertas: List<String>? = null,
) {
    val esIngreso get() = tipo == "INGRESO"
}

@Serializable
data class PaginaMovimientos(val items: List<Movimiento>, val total: Int, val pagina: Int, val limite: Int)

@Serializable
data class CrearMovimientoPeticion(
    val espacioId: String,
    val tipo: String,
    val monto: Double,
    val categoriaId: String,
    val cuentaId: String,
    val fechaOperacion: String? = null,
    val descripcion: String? = null,
    val notas: String? = null,
)

@Serializable
data class ActualizarMovimientoPeticion(
    val version: Int,
    val monto: Double? = null,
    val categoriaId: String? = null,
    val cuentaId: String? = null,
    val fechaOperacion: String? = null,
    val descripcion: String? = null,
)

@Serializable
data class MovimientoEliminado(val id: String, val eliminado: Boolean)

/** Lo que muestra la pantalla de movimientos: la página actual y los saldos de las cuentas. */
data class ResumenMovimientos(val movimientos: List<Movimiento>, val cuentas: List<Cuenta>, val total: Int)
