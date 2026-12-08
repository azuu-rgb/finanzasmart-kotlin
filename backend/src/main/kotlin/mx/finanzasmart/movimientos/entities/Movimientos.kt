package mx.finanzasmart.movimientos.entities

import kotlinx.serialization.Serializable

@Serializable
data class Movimiento(
    val id: String,
    /** INGRESO, GASTO o TRANSFERENCIA. */
    val tipo: String,
    val monto: Double,
    val monedaCodigo: String,
    /** Fecha de la operación (YYYY-MM-DD). */
    val fechaOperacion: String,
    val descripcion: String? = null,
    val notas: String? = null,
    val categoriaId: String? = null,
    val categoriaNombre: String? = null,
    val cuentaId: String? = null,
    val cuentaNombre: String? = null,
    val registradoPor: String,
    val integrante: String? = null,
    /** Versión para control de concurrencia optimista: se envía al editar. */
    val version: Int,
    val creadoEn: String,
    val actualizadoEn: String,
    /** Solo al crear: saldo de la cuenta después del movimiento. */
    val saldoCuenta: Double? = null,
    /** Solo al crear o editar: alertas de presupuesto que disparó el movimiento (para mostrarlas al momento). */
    val alertas: List<String>? = null,
)

@Serializable
data class PaginaMovimientos(val items: List<Movimiento>, val total: Int, val pagina: Int, val limite: Int)

@Serializable
data class CrearMovimientoPeticion(
    val espacioId: String,
    /** GASTO o INGRESO. */
    val tipo: String,
    val monto: Double,
    val categoriaId: String,
    val cuentaId: String,
    /** YYYY-MM-DD; por defecto, hoy (hora de la Ciudad de México). No puede ser futura. */
    val fechaOperacion: String? = null,
    val descripcion: String? = null,
    val notas: String? = null,
)

@Serializable
data class ActualizarMovimientoPeticion(
    /** Versión que tenía el movimiento al leerlo; si cambió, responde 409 CONFLICTO_VERSION. */
    val version: Int,
    val monto: Double? = null,
    val categoriaId: String? = null,
    val cuentaId: String? = null,
    val fechaOperacion: String? = null,
    val descripcion: String? = null,
    val notas: String? = null,
)

@Serializable
data class MovimientoEliminado(val id: String, val eliminado: Boolean)

data class FiltrosMovimientos(
    val categoria: String?,
    val tipo: String?,
    val cuenta: String?,
    val desde: String?,
    val hasta: String?,
    val pagina: Int,
    val limite: Int,
)

data class EstadoMovimiento(
    val id: String,
    val espacioId: String,
    val tipo: String,
    val version: Int,
    val registradoPor: String,
    val eliminado: Boolean,
)
