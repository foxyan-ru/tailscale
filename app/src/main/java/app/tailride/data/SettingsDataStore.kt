package app.tailride.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tailrideSettingsStore: DataStore<Preferences> by
  preferencesDataStore(name = "tailride_settings")

data class DailyStreak(
  val count: Int = 0,
  val lastCompletedDate: String? = null,
)

class SettingsDataStore(private val context: Context) {

  private object Keys {
    val ROOKIE_ASSIST = booleanPreferencesKey("rookie_assist")
    val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
    val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
    val APPEARANCE = stringPreferencesKey("appearance")
    val DAILY_STREAK_COUNT = intPreferencesKey("daily_streak_count")
    val DAILY_LAST_COMPLETED = stringPreferencesKey("daily_last_completed")
  }

  val rookieAssistFlow: Flow<Boolean> =
    context.tailrideSettingsStore.data.map { prefs -> prefs[Keys.ROOKIE_ASSIST] ?: true }

  val reduceMotionFlow: Flow<Boolean> =
    context.tailrideSettingsStore.data.map { prefs -> prefs[Keys.REDUCE_MOTION] ?: false }

  val soundEnabledFlow: Flow<Boolean> =
    context.tailrideSettingsStore.data.map { prefs -> prefs[Keys.SOUND_ENABLED] ?: true }

  /** "light" (default), "dark" or "system". */
  val appearanceFlow: Flow<String> =
    context.tailrideSettingsStore.data.map { prefs -> prefs[Keys.APPEARANCE] ?: APPEARANCE_LIGHT }

  suspend fun setAppearance(value: String) {
    context.tailrideSettingsStore.edit { prefs -> prefs[Keys.APPEARANCE] = value }
  }

  val dailyStreakFlow: Flow<DailyStreak> =
    context.tailrideSettingsStore.data.map { prefs ->
      DailyStreak(
        count = prefs[Keys.DAILY_STREAK_COUNT] ?: 0,
        lastCompletedDate = prefs[Keys.DAILY_LAST_COMPLETED],
      )
    }

  suspend fun setRookieAssist(enabled: Boolean) {
    context.tailrideSettingsStore.edit { prefs -> prefs[Keys.ROOKIE_ASSIST] = enabled }
  }

  suspend fun setReduceMotion(enabled: Boolean) {
    context.tailrideSettingsStore.edit { prefs -> prefs[Keys.REDUCE_MOTION] = enabled }
  }

  suspend fun setSoundEnabled(enabled: Boolean) {
    context.tailrideSettingsStore.edit { prefs -> prefs[Keys.SOUND_ENABLED] = enabled }
  }

  /** Records one completion per UTC daily course date. Replaying the same date never increments twice. */
  suspend fun recordDailyCompletion(date: String) {
    val formatter =
      SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
        isLenient = false
      }
    val completedAt = runCatching { formatter.parse(date)?.time }.getOrNull() ?: return
    val previousDate = formatter.format(Date(completedAt - DAY_MS))
    context.tailrideSettingsStore.edit { prefs ->
      val last = prefs[Keys.DAILY_LAST_COMPLETED]
      if (last != date) {
        val current = prefs[Keys.DAILY_STREAK_COUNT] ?: 0
        prefs[Keys.DAILY_STREAK_COUNT] = if (last == previousDate) current + 1 else 1
        prefs[Keys.DAILY_LAST_COMPLETED] = date
      }
    }
  }

  private companion object {
    const val DAY_MS = 86_400_000L
  }
}

const val APPEARANCE_LIGHT = "light"
const val APPEARANCE_DARK = "dark"
const val APPEARANCE_SYSTEM = "system"
