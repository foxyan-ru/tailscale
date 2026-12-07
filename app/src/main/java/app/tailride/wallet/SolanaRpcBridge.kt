package app.tailride.wallet

import com.example.BuildConfig
import com.funkatronics.encoders.Base58
import com.solana.networking.HttpNetworkDriver
import com.solana.networking.HttpRequest
import com.solana.publickey.SolanaPublicKey
import com.solana.rpc.SolanaRpcClient
import com.solana.transaction.AccountMeta
import com.solana.transaction.Message
import com.solana.transaction.Transaction
import com.solana.transaction.TransactionInstruction
import java.io.IOException
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class OkHttpSolanaNetworkDriver(
  private val okHttpClient: OkHttpClient,
) : HttpNetworkDriver {

  override suspend fun makeHttpRequest(request: HttpRequest): String =
    withContext(Dispatchers.IO) {
      val builder = Request.Builder().url(request.url)
      request.properties.forEach { (k, v) -> builder.header(k, v) }
      val body = request.body
      if (request.method.equals("POST", ignoreCase = true) || body != null) {
        builder.post((body ?: "").toRequestBody(JSON_MEDIA_TYPE))
      } else {
        builder.get()
      }
      okHttpClient.newCall(builder.build()).execute().use { response ->
        val text = response.body?.string().orEmpty()
        if (!response.isSuccessful && text.isBlank()) {
          throw IOException("Solana RPC HTTP ${response.code}")
        }
        text
      }
    }

  companion object {
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  }
}

sealed interface DevnetMemoPrepResult {
  data class Ready(val serializedTx: ByteArray) : DevnetMemoPrepResult

  data object InsufficientDevnetSol : DevnetMemoPrepResult

  data class RpcFailed(val reason: String) : DevnetMemoPrepResult
}

sealed interface DevnetAirdropResult {
  data object Confirmed : DevnetAirdropResult
  data class Failed(val message: String) : DevnetAirdropResult
}

/**
 * Builds unsigned Solana devnet Memo transactions using com.solanamobile:rpc-core and web3-solana.
 */
class SolanaRpcBridge(
  private val okHttpClient: OkHttpClient,
  private val devnetRpcUrl: String = BuildConfig.SOLANA_RPC_URL,
) {

  private val json = Json { ignoreUnknownKeys = true }
  private val rpcClient =
    SolanaRpcClient(
      url = devnetRpcUrl,
      networkDriver = OkHttpSolanaNetworkDriver(okHttpClient),
    )

  suspend fun prepareDevnetMemoTransaction(
    payerAddressBase58: String,
    sealMessageHashHex: String,
  ): DevnetMemoPrepResult =
    prepareDevnetMemoPayload(
      payerAddressBase58,
      "tailride:seal:$sealMessageHashHex".toByteArray(StandardCharsets.UTF_8),
    )

  suspend fun prepareDevnetPaperMemoTransaction(
    payerAddressBase58: String,
    compactJsonMessage: String,
  ): DevnetMemoPrepResult =
    prepareDevnetMemoPayload(
      payerAddressBase58,
      compactJsonMessage.toByteArray(StandardCharsets.UTF_8),
    )

  private suspend fun prepareDevnetMemoPayload(
    payerAddressBase58: String,
    memoPayload: ByteArray,
  ): DevnetMemoPrepResult =
    withContext(Dispatchers.IO) {
      val lamports = fetchBalanceLamports(payerAddressBase58)
      if (lamports == null) {
        return@withContext DevnetMemoPrepResult.RpcFailed("Could not read the Devnet wallet balance.")
      }
      if (lamports < MIN_LAMPORTS_FOR_MEMO_FEE) {
        return@withContext DevnetMemoPrepResult.InsufficientDevnetSol
      }

      val blockhash: String? =
        try {
          val response = rpcClient.getLatestBlockhash()
          response.result?.blockhash
        } catch (t: Throwable) {
          return@withContext DevnetMemoPrepResult.RpcFailed(
            t.message ?: "Could not fetch devnet blockhash",
          )
        }

      if (blockhash.isNullOrBlank()) {
        return@withContext DevnetMemoPrepResult.RpcFailed("Missing devnet recent blockhash")
      }

      val payerKey = SolanaPublicKey(Base58.decode(payerAddressBase58))
      val memoProgramKey = SolanaPublicKey(Base58.decode(SeekerConstants.MEMO_PROGRAM_ID))
      val instruction =
        TransactionInstruction(
          programId = memoProgramKey,
          accounts =
            listOf(
              AccountMeta(
                publicKey = payerKey,
                isSigner = true,
                isWritable = true,
              ),
            ),
          data = memoPayload,
        )

      val message =
        Message.Builder()
          .addInstruction(instruction)
          .setRecentBlockhash(blockhash)
          .build()

      val transaction = Transaction(message)
      DevnetMemoPrepResult.Ready(transaction.serialize())
    }

  suspend fun getBalanceLamports(addressBase58: String): Long? =
    withContext(Dispatchers.IO) { fetchBalanceLamports(addressBase58) }

  suspend fun requestDevnetAirdrop(addressBase58: String): DevnetAirdropResult =
    withContext(Dispatchers.IO) {
      if (addressBase58.isBlank()) {
        return@withContext DevnetAirdropResult.Failed("The connected wallet address is missing.")
      }
      try {
        val payload =
          buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", 3)
            put("method", "requestAirdrop")
            put(
              "params",
              buildJsonArray {
                add(JsonPrimitive(addressBase58))
                add(JsonPrimitive(DEVNET_AIRDROP_LAMPORTS))
                add(buildJsonObject { put("commitment", "confirmed") })
              },
            )
          }
        val responseData =
          okHttpClient.newCall(
            Request.Builder()
              .url(devnetRpcUrl)
              .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
              .header("Accept", "application/json")
              .build(),
          ).execute().use { response ->
            response.code to response.body?.string().orEmpty()
          }
        val (statusCode, body) = responseData
        if (statusCode !in 200..299) {
          val reason =
            when (statusCode) {
              410 -> "The Devnet RPC faucet is closed. Use the Solana faucet below."
              429 -> "Devnet airdrops are rate limited. Use the Solana faucet below."
              else -> "The Devnet RPC returned HTTP $statusCode. Use the Solana faucet below."
            }
          return@withContext DevnetAirdropResult.Failed(reason)
        }

        val document =
          try {
            json.parseToJsonElement(body).jsonObject
          } catch (_: IllegalArgumentException) {
            return@withContext DevnetAirdropResult.Failed(
              "The Devnet RPC returned an unreadable airdrop response. Use the Solana faucet below.",
            )
          }
        val rpcError =
          document["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
        if (!rpcError.isNullOrBlank()) {
          return@withContext DevnetAirdropResult.Failed(
            "Devnet airdrop failed: $rpcError. Use the Solana faucet below.",
          )
        }
        val signature =
          document["result"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return@withContext DevnetAirdropResult.Failed(
              "Devnet did not return an airdrop signature. Use the Solana faucet below.",
            )

        val statusRequest =
          buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", 4)
            put("method", "getSignatureStatuses")
            put(
              "params",
              buildJsonArray {
                add(buildJsonArray { add(JsonPrimitive(signature)) })
                add(buildJsonObject { put("searchTransactionHistory", true) })
              },
            )
          }

        repeat(AIRDROP_CONFIRM_ATTEMPTS) {
          delay(AIRDROP_CONFIRM_INTERVAL_MS)
          val status =
            executeRpc(statusRequest)
              ?.get("result")
              ?.jsonObject
              ?.get("value")
              ?.jsonArray
              ?.firstOrNull()
          if (status == null || status is kotlinx.serialization.json.JsonNull) {
            return@repeat
          }
          val row = status.jsonObject
          if (row["err"] != null && row["err"] !is kotlinx.serialization.json.JsonNull) {
            return@withContext DevnetAirdropResult.Failed(
              "The 1 SOL airdrop transaction failed on Devnet. Use the Solana faucet below.",
            )
          }
          val confirmation = row["confirmationStatus"]?.jsonPrimitive?.contentOrNull
          if (confirmation == "confirmed" || confirmation == "finalized") {
            return@withContext DevnetAirdropResult.Confirmed
          }
        }
        DevnetAirdropResult.Failed(
          "The airdrop was submitted but is not confirmed yet. Refresh your balance or use the Solana faucet below.",
        )
      } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
      } catch (error: Throwable) {
        DevnetAirdropResult.Failed(
          error.message?.takeIf { it.isNotBlank() }
            ?: "Could not request Devnet SOL. Use the Solana faucet below.",
        )
      }
    }

  private fun fetchBalanceLamports(addressBase58: String): Long? {
    val payload =
      buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", 1)
        put("method", "getBalance")
        put(
          "params",
          buildJsonArray {
            add(JsonPrimitive(addressBase58))
            add(buildJsonObject { put("commitment", "confirmed") })
          },
        )
      }
    return executeRpc(payload)
      ?.get("result")
      ?.jsonObject
      ?.get("value")
      ?.jsonPrimitive
      ?.longOrNull
  }

  private fun executeRpc(payload: JsonObject): JsonObject? {
    val request =
      Request.Builder()
        .url(devnetRpcUrl)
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
    } catch (_: IllegalArgumentException) {
      null
    }
  }

  companion object {
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private const val MIN_LAMPORTS_FOR_MEMO_FEE = 5_000L
    private const val DEVNET_AIRDROP_LAMPORTS = 1_000_000_000L
    private const val AIRDROP_CONFIRM_ATTEMPTS = 30
    private const val AIRDROP_CONFIRM_INTERVAL_MS = 1_000L
  }
}
