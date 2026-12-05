package app.tailride.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tailrideSettingsStore: DataStore<Preferences> by
  preferencesDataStore(name = "tailride_settings")

class SettingsDataStore(private val context: Context) {

  private object Keys {
    val ROOKIE_ASSIST = booleanPreferencesKey("rookie_assist")
    val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
  }

  val rookieAssistFlow: Flow<Boolean> =
    context.tailrideSettingsStore.data.map { prefs -> prefs[Keys.ROOKIE_ASSIST] ?: true }

  val reduceMotionFlow: Flow<Boolean> =
    context.tailrideSettingsStore.data.map { prefs -> prefs[Keys.REDUCE_MOTION] ?: false }

  suspend fun setRookieAssist(enabled: Boolean) {
    context.tailrideSettingsStore.edit { prefs -> prefs[Keys.ROOKIE_ASSIST] = enabled }
  }

  suspend fun setReduceMotion(enabled: Boolean) {
    context.tailrideSettingsStore.edit { prefs -> prefs[Keys.REDUCE_MOTION] = enabled }
  }
}
