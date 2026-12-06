package app.tailride.data.remote

import com.example.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

sealed interface ApiResult<out T> {
  data class Success<T>(val data: T, val rawBody: String) : ApiResult<T>

  data object Offline : ApiResult<Nothing>

  data object RateLimited : ApiResult<Nothing>

  data object NotFound : ApiResult<Nothing>

  data class ServerError(val code: Int? = null, val message: String) : ApiResult<Nothing>
}

class ProxyApiClient(
  private val baseUrl: String = BuildConfig.PROXY_BASE_URL,
  private val client: OkHttpClient = defaultOkHttpClient(),
) {

  private val json = Json { ignoreUnknownKeys = true }

  private fun baseHttpUrl(): HttpUrl? = baseUrl.trimEnd('/').toHttpUrlOrNull()

  suspend fun search(query: String): ApiResult<SearchResponseDto> {
    val root =
      baseHttpUrl()
        ?: return ApiResult.ServerError(message = "Proxy URL is not configured.")
    val url =
      root
        .newBuilder()
        .addPathSegments("v1/search")
        .addQueryParameter("q", query)
        .build()
    return executeGet(url) { raw -> json.decodeFromString<SearchResponseDto>(raw) }
  }

  suspend fun getFeatured(): ApiResult<SearchResponseDto> {
    val root =
      baseHttpUrl()
        ?: return ApiResult.ServerError(message = "Proxy URL is not configured.")
    val url = root.newBuilder().addPathSegments("v1/featured").build()
    return executeGet(url) { raw -> json.decodeFromString<SearchResponseDto>(raw) }
  }

  suspend fun getDaily(): ApiResult<DailyResponseDto> {
    val root =
      baseHttpUrl()
        ?: return ApiResult.ServerError(message = "Proxy URL is not configured.")
    val url = root.newBuilder().addPathSegments("v1/daily").build()
    return executeGet(url) { raw -> decodeDailyResponse(raw) }
  }

  suspend fun getCourse(key: String, rangeCode: String): ApiResult<CourseResponseDto> {
    val root =
      baseHttpUrl()
        ?: return ApiResult.ServerError(message = "Proxy URL is not configured.")
    val url =
      root
        .newBuilder()
        .addPathSegments("v1/course")
        .addQueryParameter("key", key)
        .addQueryParameter("range", rangeCode)
        .build()
    return executeGet(url) { raw -> decodeCourseResponse(raw) }
  }

  suspend fun getLeaderboard(courseHash: String): ApiResult<LeaderboardResponseDto> {
    val root =
      baseHttpUrl()
        ?: return ApiResult.ServerError(message = "Proxy URL is not configured.")
    val url =
      root
        .newBuilder()
        .addPathSegments("v1/leaderboard")
        .addQueryParameter("course", courseHash)
        .build()
    return executeGet(url) { raw -> json.decodeFromString<LeaderboardResponseDto>(raw) }
  }

  suspend fun postSealedRide(requestDto: SealRideRequestDto): ApiResult<SealRideResponseDto> {
    val root =
      baseHttpUrl()
        ?: return ApiResult.ServerError(message = "Proxy URL is not configured.")
    val url = root.newBuilder().addPathSegments("v1/rides").build()
    val payload = json.encodeToString(SealRideRequestDto.serializer(), requestDto)
    val req =
      Request.Builder()
        .url(url)
        .post(payload.toRequestBody(JSON_MEDIA_TYPE))
        .header("Accept", "application/json")
        .build()
    return executeRequest(req) { raw -> json.decodeFromString<SealRideResponseDto>(raw) }
  }

  suspend fun getPrice(key: String): ApiResult<PriceResponseDto> {
    val root = baseHttpUrl() ?: return ApiResult.ServerError(message = "Proxy URL is not configured.")
    val url = root.newBuilder().addPathSegments("v1/price").addQueryParameter("key", key).build()
    return executeGet(url) { raw -> json.decodeFromString<PriceResponseDto>(raw) }
  }

  suspend fun getSeeker(address: String): ApiResult<SeekerResponseDto> {
    val root = baseHttpUrl() ?: return ApiResult.ServerError(message = "Proxy URL is not configured.")
    val url = root.newBuilder().addPathSegments("v1/seeker").addQueryParameter("address", address).build()
    return executeGet(url) { raw -> json.decodeFromString<SeekerResponseDto>(raw) }
  }

  suspend fun getQuote(key: String, usd: Double): ApiResult<QuoteResponseDto> {
    val root = baseHttpUrl() ?: return ApiResult.ServerError(message = "Proxy URL is not configured.")
    val url = root.newBuilder()
      .addPathSegments("v1/quote")
      .addQueryParameter("key", key)
      .addQueryParameter("usd", usd.toString())
      .build()
    return executeGet(url) { raw -> json.decodeFromString<QuoteResponseDto>(raw) }
  }

  fun parseCourseJson(raw: String): CourseResponseDto? =
    try {
      decodeCourseResponse(raw)
    } catch (_: SerializationException) {
      null
    } catch (_: IllegalArgumentException) {
      null
    }

  fun encodeCourseJson(dto: CourseResponseDto): String =
    json.encodeToString(CourseResponseDto.serializer(), dto)

  private fun decodeCourseResponse(raw: String): CourseResponseDto {
    val element = json.parseToJsonElement(raw)
    val root = element as? kotlinx.serialization.json.JsonObject
      ?: throw SerializationException("Course response must be a JSON object.")
    return if ("asset" in root) {
      json.decodeFromString<CourseResponseDto>(raw)
    } else {
      LegacyProxyPayloadAdapter.decodeCourse(json, element)
    }
  }

  private fun decodeDailyResponse(raw: String): DailyResponseDto {
    val element = json.parseToJsonElement(raw)
    val root = element as? kotlinx.serialization.json.JsonObject
      ?: throw SerializationException("Daily response must be a JSON object.")
    return if ("course" in root) {
      json.decodeFromString<DailyResponseDto>(raw)
    } else {
      LegacyProxyPayloadAdapter.decodeDaily(json, element)
    }
  }

  private suspend fun <T> executeGet(
    url: HttpUrl,
    parser: (String) -> T,
  ): ApiResult<T> {
    val request =
      Request.Builder()
        .url(url)
        .get()
        .header("Accept", "application/json")
        .build()
    return executeRequest(request, parser)
  }

  private suspend fun <T> executeRequest(
    request: Request,
    parser: (String) -> T,
  ): ApiResult<T> =
    withContext(Dispatchers.IO) {
      try {
        client.newCall(request).execute().use { response ->
          val code = response.code
          if (code == 429) {
            return@withContext ApiResult.RateLimited
          }
          if (code == 404) {
            return@withContext ApiResult.NotFound
          }
          if (!response.isSuccessful) {
            return@withContext ApiResult.ServerError(
              code = code,
              message = "Server returned HTTP $code.",
            )
          }
          val bodyString = response.body?.string()
          if (bodyString.isNullOrBlank()) {
            return@withContext ApiResult.ServerError(
              code = code,
              message = "Empty response from server.",
            )
          }
          val parsed = parser(bodyString)
          ApiResult.Success(data = parsed, rawBody = bodyString)
        }
      } catch (_: IOException) {
        ApiResult.Offline
      } catch (_: SerializationException) {
        ApiResult.ServerError(message = "Malformed response from server.")
      } catch (_: IllegalArgumentException) {
        ApiResult.ServerError(message = "Invalid response payload from server.")
      }
    }

  companion object {
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    fun defaultOkHttpClient(): OkHttpClient =
      OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
  }
}
