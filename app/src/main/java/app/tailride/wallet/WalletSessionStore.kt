package app.tailride.wallet

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.walletSessionDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "tailride_wallet_session")

@Serializable
data class PersistedWalletSession(
  val authToken: String,
  val publicKeyBase58: String,
  val accountLabel: String? = null,
  val isSeekerHolder: Boolean = false,
  val updatedAtMs: Long = 0L,
)

class WalletSessionStore(private val context: Context) {

  private val json = Json { ignoreUnknownKeys = true }

  private object Keys {
    // Separate storage namespace prevents reusing a token created before the Devnet-only policy.
    val ENCRYPTED_SESSION = stringPreferencesKey("encrypted_wallet_session_devnet_v1")
    val LEGACY_ENCRYPTED_SESSION = stringPreferencesKey("encrypted_wallet_session_v1")
  }

  suspend fun load(): PersistedWalletSession? =
    withContext(Dispatchers.IO) {
      // Discard the old cluster-agnostic session. It may have been authorized before the
      // Devnet-only rule, so do not attempt to reuse its auth token.
      context.walletSessionDataStore.edit { prefs ->
        prefs.remove(Keys.LEGACY_ENCRYPTED_SESSION)
      }
      val prefs = context.walletSessionDataStore.data.first()
      val packed = prefs[Keys.ENCRYPTED_SESSION] ?: return@withContext null
      try {
        val plaintext = decrypt(packed) ?: return@withContext null
        json.decodeFromString(PersistedWalletSession.serializer(), plaintext)
      } catch (_: Throwable) {
        clear()
        null
      }
    }

  suspend fun save(session: PersistedWalletSession) {
    withContext(Dispatchers.IO) {
      val serialized = json.encodeToString(PersistedWalletSession.serializer(), session)
      val packed = encrypt(serialized)
      context.walletSessionDataStore.edit { prefs ->
        prefs.remove(Keys.LEGACY_ENCRYPTED_SESSION)
        prefs[Keys.ENCRYPTED_SESSION] = packed
      }
    }
  }

  suspend fun updateSeekerStatus(isSeekerHolder: Boolean) {
    val current = load() ?: return
    if (current.isSeekerHolder == isSeekerHolder) return
    save(current.copy(isSeekerHolder = isSeekerHolder, updatedAtMs = System.currentTimeMillis()))
  }

  suspend fun clear() {
    withContext(Dispatchers.IO) {
      context.walletSessionDataStore.edit { prefs ->
        prefs.remove(Keys.ENCRYPTED_SESSION)
        prefs.remove(Keys.LEGACY_ENCRYPTED_SESSION)
      }
    }
  }

  private fun encrypt(plaintext: String): String {
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
    val iv = cipher.iv
    val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
    val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
    val cipherB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
    return "$ivB64:$cipherB64"
  }

  private fun decrypt(packed: String): String? {
    val parts = packed.split(":", limit = 2)
    if (parts.size != 2) return null
    val iv = Base64.decode(parts[0], Base64.NO_WRAP)
    val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
    val key = getOrCreateAesKey()
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
    val plainBytes = cipher.doFinal(ciphertext)
    return String(plainBytes, StandardCharsets.UTF_8)
  }

  private fun getOrCreateAesKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val keyGenerator =
      KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
        KEYSTORE_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setRandomizedEncryptionRequired(true)
        .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS = "tailride_wallet_session_aes_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
  }
}
