package mx.finanzasmart.familias.services

import io.ktor.http.HttpStatusCode
import mx.finanzasmart.autenticacion.entities.Politicas
import mx.finanzasmart.autenticacion.repositories.AutenticacionRepository
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.basedatos.esViolacion
import mx.finanzasmart.compartido.correo.Correo
import mx.finanzasmart.compartido.correo.DatosInvitacion
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.errores.validar
import mx.finanzasmart.compartido.seguridad.Criptografia
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.familias.entities.AccesoFamilia
import mx.finanzasmart.familias.entities.CodigoFamilia
import mx.finanzasmart.familias.entities.ConsultaInvitacion
import mx.finanzasmart.familias.entities.CrearFamiliaPeticion
import mx.finanzasmart.familias.entities.CrearInvitacionPeticion
import mx.finanzasmart.familias.entities.Familia
import mx.finanzasmart.familias.entities.FamiliaCreada
import mx.finanzasmart.familias.entities.InvitacionCreada
import mx.finanzasmart.familias.entities.ResumenFamiliar
import mx.finanzasmart.familias.entities.UnionFamilia
import mx.finanzasmart.familias.repositories.FamiliasRepository
import mx.finanzasmart.tiemporeal.services.TiempoRealService
import org.slf4j.LoggerFactory
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private const val INVITACION_DIAS = 7

private fun errorFamilia() = ErrorNegocio(HttpStatusCode.NotFound, "FAMILIA_NO_ENCONTRADA", "No encontramos la familia")
private fun errorPermiso() = ErrorNegocio(HttpStatusCode.Forbidden, "SIN_PERMISO", "No tienes permiso para gestionar invitaciones de esta familia")
private fun errorNoVigente() = ErrorNegocio(HttpStatusCode.Conflict, "INVITACION_NO_VIGENTE", "La invitación ya no está vigente")
private fun errorInvitacion() = ErrorNegocio(HttpStatusCode.NotFound, "INVITACION_NO_ENCONTRADA", "No encontramos la invitación")

private fun iso(fecha: OffsetDateTime) = fecha.withOffsetSameInstant(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'"))

class FamiliasService(
    private val bd: BaseDatos,
    private val repo: FamiliasRepository,
    private val autenticacion: AutenticacionRepository,
    private val correo: Correo,
    private val urlBase: String,
    private val tiempoReal: TiempoRealService,
) {
    private val log = LoggerFactory.getLogger(FamiliasService::class.java)

    suspend fun crear(usuarioId: String, entrada: CrearFamiliaPeticion): FamiliaCreada {
        val nombre = entrada.nombre.trim()
        validar { regla(nombre.length in 1..80, "El nombre de la familia debe tener entre 1 y 80 caracteres") }
        return bd.tx(usuarioId) { db ->
            repo.bloquearUsuario(db, usuarioId)
            if (repo.yaEsAdminActivo(db, usuarioId)) {
                throw ErrorNegocio(HttpStatusCode.Conflict, "YA_TIENE_FAMILIA", "Ya eres administrador de una familia activa")
            }
            val (familiaId, _) = autenticacion.crearFamilia(db, usuarioId, nombre, Criptografia.codigoFamilia(), Politicas.FAMILIA_CODIGO_DIAS)
            FamiliaCreada(familiaId, nombre)
        }
    }

    suspend fun unirse(usuarioId: String, codigo: String): UnionFamilia {
        validar { regla(codigo.trim().length in 8..20, "El código debe tener el formato FAM-XXXX-XXXX") }
        val normal = Criptografia.normalizarCodigoFamilia(codigo)
        return bd.tx(usuarioId) { db ->
            val familia = autenticacion.familiaPorCodigo(db, normal, bloquear = true)
            if (familia?.vigente != true) {
                throw ErrorNegocio(HttpStatusCode.BadRequest, "CODIGO_FAMILIA_INVALIDO", "El código de familia no es válido o ya venció")
            }
            val actual = repo.buscarFamilia(db, usuarioId, familia.id)
            if (actual != null) return@tx UnionFamilia(familia.id, familia.nombre, actual.miRol, yaEraMiembro = true)
            if (repo.familiaDelMiembro(db, usuarioId) != null) {
                throw ErrorNegocio(HttpStatusCode.Conflict, "YA_TIENE_FAMILIA", "Ya perteneces a una familia")
            }
            repo.unirMiembro(db, familia.id, usuarioId, "EDITOR")
            repo.incrementarUsosCodigo(db, familia.id)
            avisarFamilia(db, familia.id, usuarioId)
            UnionFamilia(familia.id, familia.nombre, "EDITOR")
        }
    }

    suspend fun obtener(usuarioId: String, familiaId: String): Familia {
        if (!Reglas.esUuid(familiaId)) throw errorFamilia()
        val familia = repo.buscarFamilia(usuarioId, familiaId) ?: throw errorFamilia()
        val invitaciones = if (familia.puedeInvitar) repo.invitacionesPendientes(familiaId) else emptyList()
        val codigo = if (familia.puedeInvitar) repo.codigo(familiaId) else null
        return Familia(familia.id, familia.nombre, familia.miRol, repo.miembros(familiaId), invitaciones, codigo)
    }

    /** Genera un código nuevo para unirse (el anterior deja de servir). Solo quien puede invitar. */
    suspend fun regenerarCodigo(usuarioId: String, familiaId: String): CodigoFamilia {
        if (!Reglas.esUuid(familiaId)) throw errorFamilia()
        repeat(5) {
            try {
                return bd.tx(usuarioId) { db ->
                    exigirPermiso(db, usuarioId, familiaId)
                    repo.regenerarCodigo(db, familiaId, Criptografia.codigoFamilia(), Politicas.FAMILIA_CODIGO_DIAS)
                }
            } catch (e: Exception) {
                // Choque improbable con el código de otra familia: se intenta con otro.
                if (!e.esViolacion("23505")) throw e
            }
        }
        throw ErrorNegocio(HttpStatusCode.Conflict, "CODIGO_NO_GENERADO", "No pudimos generar el código; intenta de nuevo")
    }

    suspend fun resumen(usuarioId: String, familiaId: String): ResumenFamiliar {
        if (!Reglas.esUuid(familiaId)) throw errorFamilia()
        val familia = repo.buscarFamilia(usuarioId, familiaId) ?: throw errorFamilia()
        val (espacioId, moneda) = repo.espacioFamiliar(familiaId) ?: throw errorFamilia()
        val mes = Reglas.hoyMexico().toString().substring(0, 7)
        val d = repo.resumen(espacioId, "$mes-01")
        return ResumenFamiliar(mes, moneda, familia.nombre, d.saldo, d.ingresos, d.gastos, d.aportes, d.presupuestos)
    }

    suspend fun invitar(usuarioId: String, familiaId: String, entrada: CrearInvitacionPeticion): InvitacionCreada {
        val correoInvitado = entrada.correo.trim().lowercase()
        validar {
            regla(Reglas.esCorreo(correoInvitado), "El correo no es válido")
            regla(entrada.rol == "EDITOR" || entrada.rol == "LECTOR", "El rol debe ser EDITOR o LECTOR")
        }
        if (!Reglas.esUuid(familiaId)) throw errorFamilia()
        val token = Criptografia.tokenAleatorio(32)
        data class Resultado(val id: String, val correo: String, val rol: String, val expiraEn: String, val familia: String, val invitador: String)
        val r = try {
            bd.tx(usuarioId) { db ->
                val familia = exigirPermiso(db, usuarioId, familiaId)
                if (repo.correoEsMiembroActivo(db, familiaId, correoInvitado)) {
                    throw ErrorNegocio(HttpStatusCode.Conflict, "YA_ES_MIEMBRO", "Esa persona ya es integrante de la familia")
                }
                repo.expirarPendientePorCorreo(db, familiaId, correoInvitado)
                val f = repo.crearInvitacion(db, familiaId, correoInvitado, entrada.rol, Criptografia.sha256(token), usuarioId, INVITACION_DIAS)
                Resultado(
                    f.texto("id"), f.texto("correo_invitado"), f.texto("rol_codigo"), f.texto("expira_en"), familia.nombre,
                    repo.nombreInvitador(db, usuarioId),
                )
            }
        } catch (e: Exception) {
            if (e.esViolacion("23505", "ux_invitacion_pendiente")) {
                throw ErrorNegocio(HttpStatusCode.Conflict, "INVITACION_PENDIENTE", "Ya hay una invitación pendiente para ese correo")
            }
            throw e
        }
        val enviado = try {
            correo.enviarInvitacion(r.correo, DatosInvitacion(r.invitador, r.familia, r.rol, "$urlBase/invitaciones/$token", INVITACION_DIAS))
            true
        } catch (e: Exception) {
            log.warn("No se pudo enviar el correo de invitación {}", r.id)
            false
        }
        return InvitacionCreada(r.id, r.correo, r.rol, r.expiraEn, enviado)
    }

    suspend fun cancelar(usuarioId: String, familiaId: String, invitacionId: String) {
        if (!Reglas.esUuid(familiaId) || !Reglas.esUuid(invitacionId)) throw errorInvitacion()
        bd.tx(usuarioId) { db ->
            exigirPermiso(db, usuarioId, familiaId)
            if (!repo.cancelarInvitacion(db, familiaId, invitacionId)) throw errorNoVigente()
        }
    }

    suspend fun consultarInvitacion(token: String): ConsultaInvitacion {
        val invitacion = bd.tx { db ->
            val i = repo.invitacionPorHash(db, Criptografia.sha256(token)) ?: return@tx null
            if (i.estado == "PENDIENTE" && !i.expiraEn.isAfter(OffsetDateTime.now())) {
                repo.actualizarEstado(db, i.id, "EXPIRADA")
                i.estado = "EXPIRADA"
            }
            i
        } ?: throw errorInvitacion()
        val (local, dominio) = invitacion.correoInvitado.split("@", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        return ConsultaInvitacion(invitacion.familia, invitacion.rol, "${local.firstOrNull() ?: '*'}***@$dominio", invitacion.estado, iso(invitacion.expiraEn))
    }

    suspend fun aceptar(usuarioId: String, token: String): UnionFamilia {
        // Los errores se deciden fuera de la transacción para que el cambio a EXPIRADA sí se guarde.
        var error: ErrorNegocio? = null
        val union = bd.tx(usuarioId) { db ->
            val i = repo.invitacionPorHash(db, Criptografia.sha256(token))
            when {
                i == null -> { error = errorInvitacion(); null }
                i.estado != "PENDIENTE" -> {
                    error = if (i.estado == "EXPIRADA") errorExpirada() else errorNoVigente()
                    null
                }
                !i.expiraEn.isAfter(OffsetDateTime.now()) -> {
                    repo.actualizarEstado(db, i.id, "EXPIRADA")
                    error = errorExpirada()
                    null
                }
                repo.correoUsuario(db, usuarioId)?.lowercase() != i.correoInvitado.lowercase() -> {
                    error = ErrorNegocio(HttpStatusCode.Forbidden, "INVITACION_OTRO_CORREO", "Esta invitación es para otro correo")
                    null
                }
                else -> {
                    repo.unirMiembro(db, i.familiaId, usuarioId, i.rol)
                    repo.actualizarEstado(db, i.id, "ACEPTADA")
                    avisarFamilia(db, i.familiaId, usuarioId)
                    UnionFamilia(i.familiaId, i.familia, i.rol)
                }
            }
        }
        return union ?: throw error!!
    }

    /** Un integrante nuevo cambia la lista de la familia: avisa a quienes la tienen abierta. */
    private fun avisarFamilia(db: Db, familiaId: String, usuarioId: String) {
        repo.espacioFamiliar(db, familiaId)?.let { tiempoReal.publicar(db, it, TiempoRealService.FAMILIA, usuarioId) }
    }

    private fun errorExpirada() = ErrorNegocio(HttpStatusCode.Gone, "INVITACION_EXPIRADA", "La invitación expiró")

    private fun exigirPermiso(db: Db, usuarioId: String, familiaId: String): AccesoFamilia {
        val familia = repo.buscarFamilia(db, usuarioId, familiaId) ?: throw errorFamilia()
        if (!familia.puedeInvitar) throw errorPermiso()
        return familia
    }
}
