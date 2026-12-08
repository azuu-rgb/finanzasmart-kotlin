package mx.finanzasmart.app.familia.services

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import mx.finanzasmart.app.compartido.validacion.Reglas
import mx.finanzasmart.app.compartido.validacion.regla
import mx.finanzasmart.app.familia.entities.ConsultaInvitacion
import mx.finanzasmart.app.familia.entities.PanelFamilia
import mx.finanzasmart.app.familia.repositories.FamiliaRepository

/** Reglas de negocio de la familia: creación, unión con código, invitaciones y roles. */
class FamiliaService(private val repositorio: FamiliaRepository) {

    suspend fun panel(familiaId: String): PanelFamilia = coroutineScope {
        val familia = async { repositorio.detalle(familiaId) }
        val resumen = async { repositorio.resumen(familiaId) }
        PanelFamilia(familia.await(), resumen.await())
    }

    suspend fun crear(nombre: String): String {
        regla(nombre.trim().length in 1..80, "Escribe el nombre de la familia (máximo 80 caracteres).")
        val f = repositorio.crear(nombre.trim())
        return "Se creó la familia «${f.nombre}». Cámbiate a su espacio desde el menú superior."
    }

    suspend fun unirse(codigo: String): String {
        val limpio = codigo.trim().uppercase()
        regla(limpio.length in 8..20, "El código tiene el formato FAM-XXXX-XXXX.")
        val u = repositorio.unirse(limpio)
        return if (u.yaEraMiembro) "Ya eras parte de «${u.familia}»." else "Te uniste a «${u.familia}» como ${nombreRol(u.rol).lowercase()}."
    }

    suspend fun invitar(familiaId: String, correo: String, rol: String): String {
        val limpio = correo.trim().lowercase()
        regla(Reglas.CORREO.matches(limpio), "El correo no es válido.")
        regla(rol == "EDITOR" || rol == "LECTOR", "Elige el rol de la persona invitada.")
        val i = repositorio.invitar(familiaId, limpio, rol)
        return if (i.correoEnviado) "Invitación enviada a ${i.correo}." else "Invitación creada, pero no se pudo enviar el correo."
    }

    suspend fun regenerarCodigo(familiaId: String): String {
        val c = repositorio.regenerarCodigo(familiaId)
        return "Nuevo código: ${c.codigo}. El anterior ya no sirve."
    }

    suspend fun cancelarInvitacion(familiaId: String, invitacionId: String): String {
        repositorio.cancelarInvitacion(familiaId, invitacionId)
        return "Invitación cancelada."
    }

    suspend fun consultarInvitacion(token: String): ConsultaInvitacion = repositorio.consultarInvitacion(token)

    suspend fun aceptarInvitacion(token: String): String {
        val u = repositorio.aceptarInvitacion(token)
        return "Ahora formas parte de «${u.familia}»."
    }

    companion object {
        fun nombreRol(rol: String): String = when (rol) {
            "ADMIN" -> "Administrador"
            "EDITOR" -> "Editor"
            "LECTOR" -> "Lector"
            else -> rol
        }
    }
}
