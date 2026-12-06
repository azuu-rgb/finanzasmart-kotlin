package mx.finanzasmart.compartido.seguridad

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Date
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Hash de contraseñas con Argon2id (mismos parámetros que la versión anterior: m=19456, t=2, p=1). */
class Contrasenas {
    private val codificador = Argon2PasswordEncoder(16, 32, 1, 19_456, 2)
    private val relleno: String by lazy { codificador.encode("contraseña-de-relleno")!! }

    fun hash(plano: String): String = codificador.encode(plano)!!

    fun verificar(hash: String, plano: String): Boolean = runCatching { codificador.matches(plano, hash) }.getOrDefault(false)

    /** Gasta el mismo tiempo que una verificación real para no revelar si un correo existe. */
    fun verificarFalso(plano: String) {
        verificar(relleno, plano)
    }
}

/** Emite y valida los tokens de acceso (JWT HS256 con el id de usuario y de sesión). */
class Tokens(secreto: String) {
    private val algoritmo = Algorithm.HMAC256(secreto)
    val verificador = JWT.require(algoritmo).build()!!

    fun emitirAcceso(usuarioId: String, sesionId: String, segundos: Long): String = JWT.create()
        .withSubject(usuarioId)
        .withClaim("sid", sesionId)
        .withIssuedAt(Date())
        .withExpiresAt(Date(System.currentTimeMillis() + segundos * 1000))
        .sign(algoritmo)
}

object Criptografia {
    private val aleatorio = SecureRandom()

    // Sin caracteres ambiguos (0/O, 1/I/L) para que sea fácil de dictar o copiar.
    private const val ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    fun sha256(texto: String): String =
        MessageDigest.getInstance("SHA-256").digest(texto.toByteArray()).joinToString("") { "%02x".format(it) }

    fun tokenAleatorio(bytes: Int): String {
        val b = ByteArray(bytes).also { aleatorio.nextBytes(it) }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    }

    fun cadena(largo: Int): String = buildString { repeat(largo) { append(ALFABETO[aleatorio.nextInt(ALFABETO.length)]) } }

    /** Código de verificación de correo: 8 caracteres alfanuméricos. */
    fun codigoVerificacion(): String = cadena(8)

    /** Código de unión a familia con formato FAM-XXXX-XXXX. */
    fun codigoFamilia(): String = "FAM-${cadena(4)}-${cadena(4)}"

    fun normalizarCodigo(c: String): String = c.trim().uppercase().replace(Regex("\\s+"), "")

    fun normalizarCodigoFamilia(c: String): String {
        val s = normalizarCodigo(c).replace("-", "").removePrefix("FAM")
        return if (s.length == 8) "FAM-${s.substring(0, 4)}-${s.substring(4)}" else normalizarCodigo(c)
    }

    /** HMAC con "pimienta" del servidor y el usuario: un código no sirve para otro usuario y en BD solo queda el hash. */
    fun hashCodigo(pimienta: String, usuarioId: String, codigo: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(pimienta.toByteArray(), "HmacSHA256"))
        return mac.doFinal("$usuarioId:${normalizarCodigo(codigo)}".toByteArray()).joinToString("") { "%02x".format(it) }
    }

    fun iguales(a: String, b: String): Boolean = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
}
