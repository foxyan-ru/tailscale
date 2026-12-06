package app.tailride.wallet

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Read-only Solana Mainnet check verifying ownership of a Seeker Genesis Token (SGT).
 * Never prompts the wallet or initiates transactions on mainnet.
 *
 * Docs: https://docs.solanamobile.com/marketing/engaging-seeker-users
 */
class SeekerGenesisChecker(
  private val okHttpClient: OkHttpClient,
  private val mainnetRpcUrl: String = SeekerConstants.RPC_MAINNET_URL,
) {

  private val json = Json { ignoreUnknownKeys = true }

  suspend fun checkOwnsSeekerGenesisToken(ownerAddressBase58: String): Boolean =
    withContext(Dispatchers.IO) {
      if (ownerAddressBase58.isBlank()) return@withContext false
      try {
        val candidateMints = fetchToken2022NonZeroMints(ownerAddressBase58)
        if (candidateMints.isEmpty()) return@withContext false
        verifyAnyMintInSeekerGroup(candidateMints)
      } catch (_: Throwable) {
        false
      }
    }

  private fun fetchToken2022NonZeroMints(ownerAddressBase58: String): List<String> {
    val payload =
      buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", 1)
        put("method", "getTokenAccountsByOwner")
        put(
          "params",
          buildJsonArray {
            add(kotlinx.serialization.json.JsonPrimitive(ownerAddressBase58))
            add(
              buildJsonObject {
                put("programId", SeekerConstants.TOKEN_2022_PROGRAM_ID)
              },
            )
            add(
              buildJsonObject {
                put("encoding", "jsonParsed")
              },
            )
          },
        )
      }

    val root = executeRpc(payload) ?: return emptyList()
    val accounts = root["result"]?.jsonObject?.get("value")?.jsonArray ?: return emptyList()
    val mints = mutableListOf<String>()
    for (entry in accounts) {
      val info =
        entry.jsonObject["account"]
          ?.jsonObject
          ?.get("data")
          ?.jsonObject
          ?.get("parsed")
          ?.jsonObject
          ?.get("info")
          ?.jsonObject ?: continue
      val tokenAmount = info["tokenAmount"]?.jsonObject ?: continue
      val uiAmount = tokenAmount["uiAmount"]?.jsonPrimitive?.doubleOrNull ?: 0.0
      val rawAmount = tokenAmount["amount"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
      if (uiAmount >= 1.0 || rawAmount >= 1L) {
        val mint = info["mint"]?.jsonPrimitive?.contentOrNull
        if (!mint.isNullOrBlank()) {
          mints.add(mint)
        }
      }
    }
    return mints
  }

  private fun verifyAnyMintInSeekerGroup(mints: List<String>): Boolean {
    val batch = mints.take(25)
    val payload =
      buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", 2)
        put("method", "getMultipleAccounts")
        put(
          "params",
          buildJsonArray {
            add(
              buildJsonArray {
                batch.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
              },
            )
            add(
              buildJsonObject {
                put("encoding", "jsonParsed")
              },
            )
          },
        )
      }

    val root = executeRpc(payload) ?: return false
    val values = root["result"]?.jsonObject?.get("value")?.jsonArray ?: return false
    for (account in values) {
      val obj = account as? JsonObject ?: continue
      val parsedInfo =
        obj["data"]
          ?.jsonObject
          ?.get("parsed")
          ?.jsonObject
          ?.get("info")
          ?.jsonObject ?: continue
      if (isVerifiedSeekerMintInfo(parsedInfo)) {
        return true
      }
    }
    return false
  }

  internal fun isVerifiedSeekerMintInfo(info: JsonObject): Boolean {
    val extensions = info["extensions"] as? JsonArray ?: return false
    var matchesGroup = false
    for (extElement in extensions) {
      val extObj = extElement as? JsonObject ?: continue
      val extName = extObj["extension"]?.jsonPrimitive?.contentOrNull ?: continue
      val state = extObj["state"] as? JsonObject ?: continue
      when (extName) {
        "tokenGroupMember" -> {
          val group = state["group"]?.jsonPrimitive?.contentOrNull
          if (group == SeekerConstants.SGT_GROUP_ADDRESS) {
            matchesGroup = true
          }
        }
        "metadataPointer" -> {
          val metadataAddress = state["metadataAddress"]?.jsonPrimitive?.contentOrNull
          if (metadataAddress == SeekerConstants.SGT_METADATA_ADDRESS) {
            matchesGroup = true
          }
        }
      }
    }
    return matchesGroup
  }

  private fun executeRpc(payload: JsonObject): JsonObject? {
    val request =
      Request.Builder()
        .url(mainnetRpcUrl)
        .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
        .header("Accept", "application/json")
        .build()
    return try {
      okHttpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return null
        val body = response.body?.string() ?: return null
        json.parseToJsonElement(body).jsonObject
      }
    } catch (_: IOException) {
      null
    }
  }

  companion object {
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  }
}
