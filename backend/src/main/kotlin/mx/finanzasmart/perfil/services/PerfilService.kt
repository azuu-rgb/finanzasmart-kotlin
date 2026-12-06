package mx.finanzasmart.perfil.services

import io.ktor.http.HttpStatusCode
import mx.finanzasmart.autenticacion.repositories.AutenticacionRepository
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.errores.validar
import mx.finanzasmart.compartido.seguridad.Contrasenas
import mx.finanzasmart.compartido.validacion.Reglas
import mx.finanzasmart.perfil.entities.ActualizarPerfilPeticion
import mx.finanzasmart.perfil.entities.CambiarContrasenaPeticion
import mx.finanzasmart.perfil.entities.Perfil
import mx.finanzasmart.perfil.repositories.PerfilRepository

class PerfilService(
    private val bd: BaseDatos,
    private val repo: PerfilRepository,
    private val autenticacion: AutenticacionRepository,
    private val contrasenas: Contrasenas,
) {
    suspend fun obtener(usuarioId: String): Perfil = repo.obtener(usuarioId)
        ?: throw ErrorNegocio(HttpStatusCode.NotFound, "PERFIL_NO_ENCONTRADO", "No encontramos tu perfil")

    suspend fun actualizar(usuarioId: String, entrada: ActualizarPerfilPeticion, ip: String?): Perfil {
        val d = entrada.copy(
            nombres = entrada.nombres?.trim(), apellidos = entrada.apellidos?.trim(), telefono = entrada.telefono?.trim(),
            monedaCodigo = entrada.monedaCodigo?.trim()?.uppercase(),
        )
        validar {
            regla(d.nombres == null || d.nombres.length in 1..80, "El nombre es obligatorio (máx. 80 caracteres)")
            regla(d.apellidos == null || d.apellidos.length in 1..80, "Los apellidos son obligatorios (máx. 80 caracteres)")
            regla(d.telefono == null || d.telefono.length in 8..25, "Teléfono inválido")
            regla(d.monedaCodigo == null || Regex("^[A-Z]{3}$").matches(d.monedaCodigo), "Moneda inválida")
        }
        val telefono = d.telefono?.let {
            Reglas.normalizarTelefono(it) ?: throw ErrorNegocio(HttpStatusCode.UnprocessableEntity, "TELEFONO_INVALIDO", "Teléfono inválido")
        }
        if (d.monedaCodigo != null && !repo.monedaActiva(d.monedaCodigo)) {
            throw ErrorNegocio(HttpStatusCode.UnprocessableEntity, "MONEDA_INVALIDA", "La moneda elegida no está disponible")
        }
        val antes = obtener(usuarioId)
        val campos = listOfNotNull(
            d.nombres?.let { "\"nombres\"" }, d.apellidos?.let { "\"apellidos\"" }, d.telefono?.let { "\"telefono\"" },
            d.monedaCodigo?.let { "\"monedaCodigo\"" },
        ).joinToString(",")
        bd.tx(usuarioId) { db ->
            repo.actualizarPerfil(db, usuarioId, d.nombres, d.apellidos, telefono)
            if (d.monedaCodigo != null) repo.guardarMoneda(db, usuarioId, d.monedaCodigo)
            autenticacion.auditar(
                db, usuarioId, "ACTUALIZAR", ip,
                """{"campos":[$campos],"antes":{"monedaCodigo":"${antes.monedaCodigo}"}}""",
            )
        }
        return obtener(usuarioId)
    }

    suspend fun cambiarContrasena(usuarioId: String, sesionId: String?, d: CambiarContrasenaPeticion, ip: String?) {
        validar {
            regla(d.actual.length in 1..200, "Indica tu contraseña actual")
            regla(Reglas.PASSWORD.matches(d.nueva), "La contraseña debe tener entre 8 y 72 caracteres, con mayúscula, minúscula y número")
        }
        val u = autenticacion.buscarPorId(usuarioId)
        if (u == null || !contrasenas.verificar(u.passwordHash, d.actual)) {
            throw ErrorNegocio(HttpStatusCode.Unauthorized, "CONTRASENA_ACTUAL_INCORRECTA", "La contraseña actual es incorrecta")
        }
        if (contrasenas.verificar(u.passwordHash, d.nueva)) {
            throw ErrorNegocio(HttpStatusCode.UnprocessableEntity, "CONTRASENA_REPETIDA", "La nueva contraseña debe ser distinta a la actual")
        }
        val hash = contrasenas.hash(d.nueva)
        // Una sola transacción: o cambia la contraseña y se cierran las demás sesiones, o no pasa nada.
        bd.tx(usuarioId) { db ->
            repo.guardarHash(db, usuarioId, hash)
            repo.revocarOtrasSesiones(db, usuarioId, sesionId)
            autenticacion.auditar(db, usuarioId, "CAMBIO_PASSWORD", ip)
        }
    }
}
