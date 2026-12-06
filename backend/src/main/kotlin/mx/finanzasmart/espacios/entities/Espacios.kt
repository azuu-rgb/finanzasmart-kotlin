package mx.finanzasmart.espacios.entities

import kotlinx.serialization.Serializable

/** Permisos que define el catálogo rol_permiso. */
object Permisos {
    const val MOVIMIENTO_CREAR = "MOVIMIENTO_CREAR"
    const val MOVIMIENTO_EDITAR_PROPIO = "MOVIMIENTO_EDITAR_PROPIO"
    const val MOVIMIENTO_EDITAR_TODOS = "MOVIMIENTO_EDITAR_TODOS"
    const val MOVIMIENTO_VER_TODOS = "MOVIMIENTO_VER_TODOS"
    const val PRESUPUESTO_GESTIONAR = "PRESUPUESTO_GESTIONAR"
    const val META_GESTIONAR = "META_GESTIONAR"
    const val FAMILIA_INVITAR = "FAMILIA_INVITAR"
}

/** Espacio financiero al que la persona tiene acceso, con sus permisos efectivos. */
data class AccesoEspacio(
    val id: String,
    val tipo: String,
    val monedaCodigo: String,
    val rol: String?,
    val permisos: Set<String>,
) {
    val esPersonal get() = tipo == "PERSONAL"

    fun puede(permiso: String): Boolean = esPersonal || permiso in permisos

    /** En un espacio familiar, sin MOVIMIENTO_VER_TODOS solo se ven los movimientos propios. */
    val soloPropios get() = !esPersonal && !puede(Permisos.MOVIMIENTO_VER_TODOS)
}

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
