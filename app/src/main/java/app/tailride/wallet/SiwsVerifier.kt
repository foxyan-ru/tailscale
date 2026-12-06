package app.tailride.wallet

import com.funkatronics.encoders.Base58
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import net.i2p.crypto.eddsa.EdDSAEngine
import net.i2p.crypto.eddsa.EdDSAPublicKey
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable
import net.i2p.crypto.eddsa.spec.EdDSAPublicKeySpec

/**
 * Pure-Kotlin Ed25519 and Sign-In With Solana (SIWS) verification compatible with Android API 24+
 * and JVM unit tests.
 */
object SiwsVerifier {

  private val ed25519Spec = EdDSANamedCurveTable.getByName("Ed25519")

  fun verifyEd25519(
    publicKey32: ByteArray,
    message: ByteArray,
    signature64: ByteArray,
  ): Boolean {
    if (publicKey32.size != 32 || signature64.size != 64) return false
    return try {
      val pubKey = EdDSAPublicKey(EdDSAPublicKeySpec(publicKey32, ed25519Spec))
      val verifier = EdDSAEngine(MessageDigest.getInstance(ed25519Spec.hashAlgorithm))
      verifier.initVerify(pubKey)
      verifier.update(message)
      verifier.verify(signature64)
    } catch (_: Throwable) {
      false
    }
  }

  fun verifySignInResult(
    publicKey32: ByteArray,
    signedMessage: ByteArray,
    signature64: ByteArray,
    expectedDomain: String,
    expectedNonce: String? = null,
    expectedAddress: String? = null,
    expectedStatement: String? = null,
    expectedChain: String? = null,
  ): Boolean {
    if (!verifyEd25519(publicKey32, signedMessage, signature64)) return false
    val text = String(signedMessage, StandardCharsets.UTF_8)
    val addressFromKey = Base58.encodeToString(publicKey32)
    if (expectedAddress != null && addressFromKey != expectedAddress) return false
    if (!text.startsWith(expectedDomain)) return false
    if (!text.contains(addressFromKey)) return false
    if (!expectedNonce.isNullOrBlank() && !text.contains("Nonce: $expectedNonce")) return false
    if (!expectedStatement.isNullOrBlank() && !text.contains("\n$expectedStatement\n")) return false
    if (!expectedChain.isNullOrBlank() && !text.contains("Chain ID: $expectedChain")) return false
    return true
  }
}
