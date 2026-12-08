package mx.finanzasmart.app.familia.entities

import kotlinx.serialization.Serializable

@Serializable
data class Miembro(val usuarioId: String, val nombres: String, val apellidos: String, val rol: String, val unidoEn: String)

@Serializable
data class InvitacionPendiente(val id: String, val correo: String, val rol: String, val creadaEn: String, val expiraEn: String)

@Serializable
data class Familia(
    val id: String,
    val nombre: String,
    /** ADMIN, EDITOR o LECTOR */
    val miRol: String,
    val miembros: List<Miembro>,
    val invitacionesPendientes: List<InvitacionPendiente>,
    /** Código para unirse; el API solo lo manda a quien administra la familia. */
    val codigo: CodigoFamilia? = null,
) {
    val soyAdmin get() = miRol == "ADMIN"
    val administradores get() = miembros.filter { it.rol == "ADMIN" }
}

@Serializable
data class CodigoFamilia(val codigo: String, val expiraEn: String, val vigente: Boolean, val usosRestantes: Int)

@Serializable
data class PresupuestoFamiliar(
    val id: String,
    val categoriaId: String,
    val categoriaNombre: String,
    val limite: Double,
    val gastado: Double,
    val porcentajeConsumo: Double,
)

@Serializable
data class ResumenFamiliar(
    val mes: String,
    val monedaCodigo: String,
    val nombre: String,
    val saldo: Double,
    val ingresos: Double,
    val gastos: Double,
    val aportes: Double,
    val presupuestos: List<PresupuestoFamiliar>,
)

@Serializable
data class CrearFamiliaPeticion(val nombre: String)

@Serializable
data class FamiliaCreada(val id: String, val nombre: String)

@Serializable
data class UnirseFamiliaPeticion(val codigo: String)

@Serializable
data class UnionFamilia(val familiaId: String, val familia: String, val rol: String, val yaEraMiembro: Boolean)

@Serializable
data class CrearInvitacionPeticion(val correo: String, val rol: String)

@Serializable
data class InvitacionCreada(val id: String, val correo: String, val rol: String, val expiraEn: String, val correoEnviado: Boolean)

@Serializable
data class ConsultaInvitacion(val familia: String, val rol: String, val correoEnmascarado: String, val estado: String, val expiraEn: String)

/** Lo que muestra la pantalla de familia: detalle e integrantes más el resumen del mes. */
data class PanelFamilia(val familia: Familia, val resumen: ResumenFamiliar)
