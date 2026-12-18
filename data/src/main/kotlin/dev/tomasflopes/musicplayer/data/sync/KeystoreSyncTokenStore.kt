package dev.tomasflopes.musicplayer.data.sync

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal val TOKEN_IV = stringPreferencesKey("token_iv")
internal val TOKEN_CIPHERTEXT = stringPreferencesKey("token_ct")

private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val KEY_BITS = 256
private const val TAG_BITS = 128

/**
 * AES-256-GCM with a key that never leaves the AndroidKeyStore. The DataStore holds only the Base64 IV and
 * ciphertext, so a backup of the app's files has no readable token. The token is never logged.
 */
class KeystoreSyncTokenStore(
    private val store: DataStore<Preferences>,
    private val alias: String = DEFAULT_ALIAS,
) : SyncTokenStore {
    override val hasToken: Flow<Boolean> =
        store.data.map { it[TOKEN_CIPHERTEXT] != null && it[TOKEN_IV] != null }.distinctUntilChanged()

    @Suppress("TooGenericExceptionCaught", "SwallowedException", "ReturnCount")
    override suspend fun read(): String? {
        val prefs = store.data.first()
        val iv = prefs[TOKEN_IV] ?: return null
        val ciphertext = prefs[TOKEN_CIPHERTEXT] ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, Base64.decode(iv, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(ciphertext, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (e: Exception) {
            // A restore to another key, a cleared key or corrupt data: the owner pastes the token again.
            null
        }
    }

    override suspend fun save(token: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(token.trim().toByteArray(Charsets.UTF_8))
        store.edit {
            it[TOKEN_IV] = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            it[TOKEN_CIPHERTEXT] = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        }
    }

    /** The key may stay: only the stored value goes. */
    override suspend fun clear() {
        store.edit {
            it.remove(TOKEN_IV)
            it.remove(TOKEN_CIPHERTEXT)
        }
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val spec =
            KeyGenParameterSpec
                .Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .setUserAuthenticationRequired(false)
                .setRandomizedEncryptionRequired(true)
                .build()
        return KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    companion object {
        const val DEFAULT_ALIAS = "library-sync-token"
    }
}
