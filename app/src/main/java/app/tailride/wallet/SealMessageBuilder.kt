package app.tailride.wallet

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

object SealMessageBuilder {

  fun generateNonceHex(random: SecureRandom = SecureRandom()): String {
    val bytes = ByteArray(16)
    random.nextBytes(bytes)
    return bytes.toHexLowercase()
  }

  /**
   * Builds the canonical UTF-8 payload signed by the rider's wallet:
   * tailride:v1|courseHash|assetKey|range|survivalBasisPoints|inputHash|nonce|issuedAtUnix
   */
  fun buildMessage(
    courseHash: String,
    assetKey: String,
    rangeCode: String,
    survivalBasisPoints: Int,
    inputHash: String,
    nonceHex: String,
    issuedAtUnix: Long,
  ): String {
    requireCanonicalField(courseHash, "courseHash")
    requireCanonicalField(assetKey, "assetKey")
    require(rangeCode in setOf("7d", "30d", "90d", "1y", "max")) {
      "rangeCode must be one of 7d, 30d, 90d, 1y, max"
    }
    require(survivalBasisPoints in 0..10_000) { "survivalBasisPoints out of range" }
    requireCanonicalField(inputHash, "inputHash")
    require(nonceHex.length == 32 && nonceHex.all { it in '0'..'9' || it in 'a'..'f' }) {
      "Nonce must be 16 random bytes encoded as 32 lowercase hex chars"
    }
    require(issuedAtUnix > 0L) { "issuedAtUnix must be positive" }

    return buildString {
      append("tailride:v1|")
      append(courseHash)
      append('|')
      append(assetKey)
      append('|')
      append(rangeCode)
      append('|')
      append(survivalBasisPoints)
      append('|')
      append(inputHash)
      append('|')
      append(nonceHex)
      append('|')
      append(issuedAtUnix)
    }
  }

  private fun requireCanonicalField(value: String, label: String) {
    require(value.isNotBlank() && value == value.trim() && '|' !in value) {
      "Invalid $label"
    }
  }

  fun sha256Hex(text: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(StandardCharsets.UTF_8))
    return digest.toHexLowercase()
  }

  private fun ByteArray.toHexLowercase(): String =
    joinToString(separator = "") { b -> String.format(Locale.US, "%02x", b.toInt() and 0xFF) }
}
