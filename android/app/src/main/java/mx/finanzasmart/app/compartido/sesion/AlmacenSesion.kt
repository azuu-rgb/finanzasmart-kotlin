package mx.finanzasmart.app.compartido.sesion

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.dataStore by preferencesDataStore(name = "sesion")

/**
 * Guarda el refresh token cifrado con una llave AES del Android Keystore
 * (la llave nunca sale del dispositivo). El access token solo vive en memoria.
 */
class AlmacenSesion(private val context: Context) {
    @Volatile
    var accessToken: String? = null
        private set

    private val claveRefresh = stringPreferencesKey("refresh_token")
    private val claveEspacio = stringPreferencesKey("espacio_activo")

    suspend fun refreshToken(): String? =
        context.dataStore.data.first()[claveRefresh]?.let { runCatching { descifrar(it) }.getOrNull() }

    suspend fun guardar(access: String, refresh: String) {
        accessToken = access
        context.dataStore.edit { it[claveRefresh] = cifrar(refresh) }
    }

    suspend fun espacioActivo(): String? = context.dataStore.data.first()[claveEspacio]

    suspend fun guardarEspacioActivo(id: String) {
        context.dataStore.edit { it[claveEspacio] = id }
    }

    suspend fun limpiar() {
        accessToken = null
        context.dataStore.edit { it.clear() }
    }

    private fun llave(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generador.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generador.generateKey()
    }

    private fun cifrar(texto: String): String {
        val cipher = Cipher.getInstance(TRANSFORMACION).apply { init(Cipher.ENCRYPT_MODE, llave()) }
        val cifrado = cipher.doFinal(texto.toByteArray())
        return Base64.encodeToString(cipher.iv + cifrado, Base64.NO_WRAP)
    }

    private fun descifrar(valor: String): String {
        val bytes = Base64.decode(valor, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMACION)
        cipher.init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(128, bytes, 0, 12))
        return String(cipher.doFinal(bytes, 12, bytes.size - 12))
    }

    private companion object {
        const val ALIAS = "finanzasmart_sesion"
        const val TRANSFORMACION = "AES/GCM/NoPadding"
    }
}
