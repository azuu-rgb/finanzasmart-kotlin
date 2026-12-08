package mx.finanzasmart.familias.entities

import kotlinx.serialization.Serializable

@Serializable
data class CrearFamiliaPeticion(val nombre: String)

@Serializable
data class FamiliaCreada(val id: String, val nombre: String)

@Serializable
data class UnirseFamiliaPeticion(
    /** Código FAM-XXXX-XXXX que comparte el administrador. */
    val codigo: String,
)

@Serializable
data class UnionFamilia(val familiaId: String, val familia: String, val rol: String, val yaEraMiembro: Boolean = false)

@Serializable
data class Miembro(val usuarioId: String, val nombres: String, val apellidos: String, val rol: String, val unidoEn: String)

@Serializable
data class InvitacionPendiente(val id: String, val correo: String, val rol: String, val creadaEn: String, val expiraEn: String)

@Serializable
data class Familia(
    val id: String,
    val nombre: String,
    val miRol: String,
    val miembros: List<Miembro>,
    /** Solo para quien puede invitar (ADMIN). */
    val invitacionesPendientes: List<InvitacionPendiente>,
    /** Código para unirse; solo para quien puede invitar (ADMIN). */
    val codigo: CodigoFamilia? = null,
)

/** Código compartible para unirse a la familia (FAM-XXXX-XXXX), con su vigencia. */
@Serializable
data class CodigoFamilia(
    val codigo: String,
    val expiraEn: String,
    /** false si ya venció o se agotaron sus usos: hay que generar uno nuevo. */
    val vigente: Boolean,
    val usosRestantes: Int,
)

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
    /** Mes del resumen (YYYY-MM). */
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
data class CrearInvitacionPeticion(
    val correo: String,
    /** EDITOR o LECTOR. */
    val rol: String,
)

@Serializable
data class InvitacionCreada(
    val id: String,
    val correo: String,
    val rol: String,
    val expiraEn: String,
    /** false si la invitación se guardó pero el correo no pudo enviarse. */
    val correoEnviado: Boolean = true,
)

@Serializable
data class ConsultaInvitacion(
    val familia: String,
    val rol: String,
    val correoEnmascarado: String,
    /** PENDIENTE, ACEPTADA, RECHAZADA, EXPIRADA o CANCELADA. */
    val estado: String,
    val expiraEn: String,
)

data class AccesoFamilia(val id: String, val nombre: String, val miRol: String, val puedeInvitar: Boolean)

data class Invitacion(
    val id: String,
    val familiaId: String,
    val familia: String,
    val correoInvitado: String,
    val rol: String,
    var estado: String,
    val expiraEn: java.time.OffsetDateTime,
)
