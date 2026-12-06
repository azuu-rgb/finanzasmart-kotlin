package mx.finanzasmart.app.autenticacion.services

import mx.finanzasmart.app.autenticacion.entities.FormularioRegistro
import mx.finanzasmart.app.autenticacion.entities.Plan
import mx.finanzasmart.app.autenticacion.entities.RegistroPeticion
import mx.finanzasmart.app.autenticacion.entities.RegistroRespuesta
import mx.finanzasmart.app.autenticacion.entities.SesionRespuesta
import mx.finanzasmart.app.autenticacion.repositories.AutenticacionRepository
import mx.finanzasmart.app.compartido.validacion.Reglas
import mx.finanzasmart.app.compartido.validacion.regla

/** Reglas de negocio de registro, verificación e inicio de sesión. */
class AutenticacionService(private val repositorio: AutenticacionRepository) {

    suspend fun iniciarSesion(correo: String, password: String): SesionRespuesta {
        regla(correo.isNotBlank() && password.isNotBlank(), "Escribe tu correo y contraseña.")
        return repositorio.login(correo.trim().lowercase(), password)
    }

    fun validarRegistro(f: FormularioRegistro) {
        regla(f.nombres.isNotBlank() && f.apellidos.isNotBlank(), "Escribe tu nombre y apellidos.")
        regla(Reglas.CORREO.matches(f.correo.trim()), "El correo no es válido.")
        regla(f.telefono.count(Char::isDigit) >= 10, "El teléfono debe tener 10 dígitos.")
        regla(Reglas.PASSWORD.matches(f.password), "La contraseña necesita 8 caracteres, una mayúscula, una minúscula y un número.")
        regla(f.password == f.confirmacion, "Las contraseñas no coinciden.")
        regla(f.plan != Plan.CREAR_FAMILIA || f.nombreFamilia.isNotBlank(), "Escribe el nombre de la familia.")
        regla(f.plan != Plan.UNIRSE_FAMILIA || f.codigoFamilia.isNotBlank(), "Escribe el código de la familia.")
    }

    suspend fun registrar(f: FormularioRegistro): RegistroRespuesta {
        validarRegistro(f)
        return repositorio.registrar(
            RegistroPeticion(
                nombres = f.nombres.trim(),
                apellidos = f.apellidos.trim(),
                correo = f.correo.trim().lowercase(),
                telefono = f.telefono.trim(),
                password = f.password,
                plan = f.plan.clave,
                nombreFamilia = f.nombreFamilia.trim().takeIf { f.plan == Plan.CREAR_FAMILIA },
                codigoFamilia = f.codigoFamilia.trim().uppercase().takeIf { f.plan == Plan.UNIRSE_FAMILIA },
            ),
        )
    }

    suspend fun verificar(correo: String, codigo: String): SesionRespuesta {
        val limpio = codigo.trim().uppercase()
        regla(limpio.length == 8, "El código tiene 8 caracteres.")
        return repositorio.verificar(correo, limpio)
    }

    suspend fun reenviarCodigo(correo: String): Unit = repositorio.reenviarCodigo(correo)
}
