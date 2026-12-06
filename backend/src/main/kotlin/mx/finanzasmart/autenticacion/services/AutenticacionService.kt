package mx.finanzasmart.autenticacion.services

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonPrimitive
import mx.finanzasmart.autenticacion.entities.Contexto
import mx.finanzasmart.autenticacion.entities.DatosRegistro
import mx.finanzasmart.autenticacion.entities.LoginPeticion
import mx.finanzasmart.autenticacion.entities.Politicas
import mx.finanzasmart.autenticacion.entities.RegistroPeticion
import mx.finanzasmart.autenticacion.entities.RegistroRespuesta
import mx.finanzasmart.autenticacion.entities.SesionRespuesta
import mx.finanzasmart.autenticacion.entities.Usuario
import mx.finanzasmart.autenticacion.entities.UsuarioResumen
import mx.finanzasmart.autenticacion.entities.VerificarPeticion
import mx.finanzasmart.autenticacion.repositories.AutenticacionRepository
import mx.finanzasmart.compartido.basedatos.BaseDatos
import mx.finanzasmart.compartido.basedatos.Db
import mx.finanzasmart.compartido.correo.Correo
import mx.finanzasmart.compartido.errores.ErrorNegocio
import mx.finanzasmart.compartido.errores.validar
import mx.finanzasmart.compartido.http.Mensaje
import mx.finanzasmart.compartido.http.MetaPeticion
import mx.finanzasmart.compartido.seguridad.Contrasenas
import mx.finanzasmart.compartido.seguridad.Criptografia
import mx.finanzasmart.compartido.seguridad.Tokens
import mx.finanzasmart.compartido.validacion.Reglas
import org.slf4j.LoggerFactory
import java.time.Duration
import java.time.OffsetDateTime

class AutenticacionService(
    private val bd: BaseDatos,
    private val repo: AutenticacionRepository,
    private val contrasenas: Contrasenas,
    private val tokens: Tokens,
    private val correo: Correo,
    private val pimienta: String,
) {
    private val log = LoggerFactory.getLogger(AutenticacionService::class.java)

    // ───────────────────────── Registro ─────────────────────────
    suspend fun registrar(entrada: RegistroPeticion): RegistroRespuesta {
        val p = entrada.copy(
            nombres = entrada.nombres.trim(), apellidos = entrada.apellidos.trim(), correo = entrada.correo.trim().lowercase(),
            telefono = entrada.telefono.trim(), nombreFamilia = entrada.nombreFamilia?.trim()?.ifEmpty { null },
            codigoFamilia = entrada.codigoFamilia?.trim()?.ifEmpty { null },
        )
        validar {
            regla(p.nombres.length in 1..80, "El nombre es obligatorio (máx. 80 caracteres)")
            regla(p.apellidos.length in 1..80, "Los apellidos son obligatorios (máx. 80 caracteres)")
            regla(Reglas.esCorreo(p.correo), "Correo inválido")
            regla(p.telefono.length in 8..25, "Teléfono inválido")
            regla(Reglas.PASSWORD.matches(p.password), "La contraseña debe tener entre 8 y 72 caracteres, con mayúscula, minúscula y número")
            regla(p.plan == "INDIVIDUAL" || p.plan == "FAMILIAR", "El plan debe ser INDIVIDUAL o FAMILIAR")
            regla((p.nombreFamilia?.length ?: 1) in 1..80, "El nombre de la familia admite máximo 80 caracteres")
            regla((p.codigoFamilia?.length ?: 0) <= 20, "El código de familia no es válido")
        }
        val telefono = Reglas.normalizarTelefono(p.telefono)
            ?: throw ErrorNegocio(HttpStatusCode.BadRequest, "TELEFONO_INVALIDO", "El teléfono no es válido")
        if (p.plan == "INDIVIDUAL" && (p.codigoFamilia != null || p.nombreFamilia != null)) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "PLAN_INCOHERENTE", "Los datos de familia solo aplican al plan FAMILIAR")
        }
        if (p.codigoFamilia != null && p.nombreFamilia != null) {
            throw ErrorNegocio(
                HttpStatusCode.BadRequest, "PLAN_INCOHERENTE",
                "Indica el nombre de una familia nueva o el código de una existente, no ambos",
            )
        }

        val codigoFamilia = p.codigoFamilia?.let { Criptografia.normalizarCodigoFamilia(it) }
        if (codigoFamilia != null && repo.familiaPorCodigo(codigoFamilia)?.vigente != true) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "CODIGO_FAMILIA_INVALIDO", "El código de familia no es válido o ya venció")
        }

        val existente = repo.buscarPorCorreo(p.correo)
        if (existente != null && existente.estado != "PENDIENTE") {
            throw ErrorNegocio(
                HttpStatusCode.Conflict, "CORREO_REGISTRADO",
                "Ya existe una cuenta con ese correo. Inicia sesión o recupera tu contraseña",
            )
        }

        val hash = contrasenas.hash(p.password)
        val codigo = Criptografia.codigoVerificacion()
        val datos = DatosRegistro(
            plan = p.plan,
            codigoFamilia = codigoFamilia,
            nombreFamilia = if (p.plan == "FAMILIAR" && codigoFamilia == null) p.nombreFamilia ?: "Familia ${p.apellidos}" else null,
        )
        bd.tx { db ->
            // Una cuenta sin verificar se reemplaza y recibe un código nuevo.
            val id = existente?.id?.also { repo.reemplazarPendiente(db, it, hash, p.nombres, p.apellidos, telefono) }
                ?: repo.crearUsuarioPendiente(db, p.correo, hash, p.nombres, p.apellidos, telefono)
            repo.emitirCodigo(db, id, Criptografia.hashCodigo(pimienta, id, codigo), Politicas.CODIGO_VIGENCIA_MIN, datos)
        }
        enviarCodigo(p.correo, p.nombres, codigo)
        return RegistroRespuesta("Te enviamos un código de verificación a tu correo", p.correo, Politicas.CODIGO_VIGENCIA_MIN)
    }

    suspend fun reenviarCodigo(correoEntrada: String): Mensaje {
        val generica = Mensaje("Si la cuenta está pendiente de verificación, te enviamos un nuevo código")
        val correoNormal = correoEntrada.trim().lowercase()
        validar { regla(Reglas.esCorreo(correoNormal), "Correo inválido") }
        val u = repo.buscarPorCorreo(correoNormal)
        if (u == null || u.estado != "PENDIENTE") return generica
        val ultimo = repo.ultimoCodigo(u.id)
        if (ultimo != null && Duration.between(ultimo.creadoEn, OffsetDateTime.now()).seconds < Politicas.REENVIO_ESPERA_SEG) return generica
        val codigo = Criptografia.codigoVerificacion()
        bd.tx { db ->
            repo.emitirCodigo(db, u.id, Criptografia.hashCodigo(pimienta, u.id, codigo), Politicas.CODIGO_VIGENCIA_MIN, ultimo?.datos)
        }
        enviarCodigo(u.correo, u.nombres, codigo)
        return generica
    }

    // ───────────────────────── Verificación ─────────────────────────
    suspend fun verificar(entrada: VerificarPeticion, meta: MetaPeticion): SesionRespuesta {
        val correoNormal = entrada.correo.trim().lowercase()
        validar {
            regla(Reglas.esCorreo(correoNormal), "Correo inválido")
            regla(entrada.codigo.trim().length in 6..12, "El código debe tener entre 6 y 12 caracteres")
        }
        fun invalido() = ErrorNegocio(HttpStatusCode.BadRequest, "CODIGO_INVALIDO", "El código no es correcto")
        val u = repo.buscarPorCorreo(correoNormal)
        if (u == null || u.estado != "PENDIENTE") throw invalido()
        val t = repo.codigoVigente(u.id) ?: throw invalido()
        if (!t.expiraEn.isAfter(OffsetDateTime.now())) {
            throw ErrorNegocio(HttpStatusCode.BadRequest, "CODIGO_EXPIRADO", "El código venció. Solicita uno nuevo")
        }
        if (t.intentos >= Politicas.CODIGO_MAX_INTENTOS) {
            throw ErrorNegocio(HttpStatusCode.TooManyRequests, "CODIGO_BLOQUEADO", "Demasiados intentos. Solicita un código nuevo")
        }
        if (!Criptografia.iguales(t.tokenHash, Criptografia.hashCodigo(pimienta, u.id, entrada.codigo))) {
            val n = repo.sumarIntentoCodigo(t.id)
            throw ErrorNegocio(
                HttpStatusCode.BadRequest, "CODIGO_INVALIDO", "El código no es correcto",
                mapOf("intentosRestantes" to JsonPrimitive(maxOf(0, Politicas.CODIGO_MAX_INTENTOS - n))),
            )
        }

        val datos = t.datos ?: DatosRegistro()
        var avisoFamilia: String? = null
        val sesion = bd.tx(u.id) { db ->
            repo.consumirCodigo(db, t.id)
            repo.activarUsuario(db, u.id)
            repo.crearEspacioPersonal(db, u.id)
            if (datos.plan == "FAMILIAR") {
                if (datos.codigoFamilia != null) {
                    val f = repo.familiaPorCodigo(db, datos.codigoFamilia, bloquear = true)
                    // La cuenta se activa igual; podrá unirse después con otro código.
                    if (f?.vigente == true) repo.unirAFamilia(db, f.id, u.id, "EDITOR") else avisoFamilia = "CODIGO_FAMILIA_INVALIDO"
                } else {
                    repo.crearFamilia(
                        db, u.id, datos.nombreFamilia ?: "Familia ${u.apellidos}", Criptografia.codigoFamilia(),
                        Politicas.FAMILIA_CODIGO_DIAS,
                    )
                }
            }
            repo.registrarAccesoExitoso(db, u.id)
            repo.auditar(db, u.id, "LOGIN", meta.ip, """{"origen":"verificacion_correo"}""")
            emitirSesion(db, u, meta)
        }
        return sesion.copy(contexto = repo.contexto(u.id), avisoFamilia = avisoFamilia)
    }

    // ───────────────────────── Login ─────────────────────────
    suspend fun login(entrada: LoginPeticion, meta: MetaPeticion): SesionRespuesta {
        val correoNormal = entrada.correo.trim().lowercase()
        validar {
            regla(Reglas.esCorreo(correoNormal), "Correo inválido")
            regla(entrada.password.length in 1..200, "La contraseña es obligatoria")
        }
        fun credenciales() = ErrorNegocio(HttpStatusCode.Unauthorized, "CREDENCIALES_INVALIDAS", "Correo o contraseña incorrectos")
        val u = repo.buscarPorCorreo(correoNormal)
        if (u == null) {
            contrasenas.verificarFalso(entrada.password)
            throw credenciales()
        }
        val bloqueo = u.bloqueadoHasta
        if (bloqueo != null && bloqueo.isAfter(OffsetDateTime.now())) {
            throw ErrorNegocio(
                HttpStatusCode.Locked, "CUENTA_BLOQUEADA", "Cuenta bloqueada temporalmente. Podrás reintentar a las $bloqueo",
                mapOf("bloqueadoHasta" to JsonPrimitive(bloqueo.toString())),
            )
        }
        if (!contrasenas.verificar(u.passwordHash, entrada.password)) {
            repo.registrarFalloLogin(u.id, Politicas.MAX_INTENTOS_LOGIN, Politicas.BLOQUEO_MINUTOS)
            repo.auditar(u.id, "LOGIN_FALLIDO", meta.ip)
            throw credenciales()
        }
        if (u.estado == "PENDIENTE") {
            throw ErrorNegocio(
                HttpStatusCode.Forbidden, "CORREO_NO_VERIFICADO", "Debes verificar tu correo con el código que te enviamos",
            )
        }
        if (u.estado != "ACTIVO") throw ErrorNegocio(HttpStatusCode.Forbidden, "CUENTA_INACTIVA", "La cuenta no está activa")

        val sesion = bd.tx(u.id) { db ->
            repo.registrarAccesoExitoso(db, u.id)
            repo.auditar(db, u.id, "LOGIN", meta.ip)
            emitirSesion(db, u, meta)
        }
        return sesion.copy(contexto = repo.contexto(u.id))
    }

    // ───────────────────────── Sesión ─────────────────────────
    suspend fun refrescar(refreshToken: String?, meta: MetaPeticion): SesionRespuesta {
        fun invalida() = ErrorNegocio(HttpStatusCode.Unauthorized, "SESION_INVALIDA", "Tu sesión expiró. Inicia sesión de nuevo")
        if (refreshToken.isNullOrBlank()) throw invalida()
        val s = repo.sesionPorHash(Criptografia.sha256(refreshToken)) ?: throw invalida()
        if (s.revocadaEn != null) {
            // Reutilizar un token ya rotado se toma como robo: se cierran todas las sesiones.
            if (s.motivoRevocacion == null || s.motivoRevocacion == "ROTADA") repo.revocarSesionesDeUsuario(s.usuarioId)
            throw invalida()
        }
        if (!s.expiraEn.isAfter(OffsetDateTime.now()) || s.estadoUsuario != "ACTIVO") throw invalida()
        val u = repo.buscarPorId(s.usuarioId) ?: throw invalida()
        return bd.tx { db ->
            repo.revocarSesion(db, s.id, "ROTADA")
            emitirSesion(db, u, meta)
        }
    }

    suspend fun cerrarSesion(refreshToken: String?, meta: MetaPeticion) {
        if (refreshToken.isNullOrBlank()) return
        val s = repo.sesionPorHash(Criptografia.sha256(refreshToken)) ?: return
        bd.tx { db ->
            repo.revocarSesion(db, s.id, "LOGOUT")
            repo.auditar(db, s.usuarioId, "LOGOUT", meta.ip)
        }
    }

    suspend fun yo(usuarioId: String): Contexto = repo.contexto(usuarioId)

    // ───────────────────────── Internos ─────────────────────────
    private fun emitirSesion(db: Db, u: Usuario, meta: MetaPeticion): SesionRespuesta {
        val refreshToken = Criptografia.tokenAleatorio(48)
        val sid = repo.crearSesion(db, u.id, Criptografia.sha256(refreshToken), Politicas.REFRESH_TTL_DIAS, meta.dispositivo, meta.ip)
        // sid = sesión a la que pertenece este token; permite cerrar "las otras sesiones" sin cerrar la actual.
        val accessToken = tokens.emitirAcceso(u.id, sid, Politicas.ACCESS_TTL_SEG)
        return SesionRespuesta(accessToken, Politicas.ACCESS_TTL_SEG, refreshToken, UsuarioResumen(u.id, u.correo, u.nombres, u.apellidos))
    }

    private suspend fun enviarCodigo(para: String, nombre: String, codigo: String) {
        try {
            correo.enviarCodigoVerificacion(para, nombre, codigo, Politicas.CODIGO_VIGENCIA_MIN)
        } catch (e: Exception) { // la cuenta ya quedó creada; se puede pedir reenvío
            log.error("No se pudo enviar el código: {}", e.message)
        }
    }
}
