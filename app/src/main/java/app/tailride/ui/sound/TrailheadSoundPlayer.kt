package app.tailride.ui.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.example.R

enum class TrailheadSound { BLIP, TEAR, CHIME, COIN, THUD, STAMP, WHOOSH }

/**
 * One SoundPool for the whole app, using USAGE_GAME and a small stream count.
 * All seven effects share the same volume so the rendered mix stays intact.
 */
class TrailheadSoundPlayer(context: Context) {
  private val soundPool: SoundPool =
    SoundPool.Builder()
      .setMaxStreams(4)
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_GAME)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build(),
      )
      .build()

  private val soundIds: Map<TrailheadSound, Int> =
    mapOf(
      TrailheadSound.BLIP to soundPool.load(context, R.raw.trailhead_blip, 1),
      TrailheadSound.TEAR to soundPool.load(context, R.raw.trailhead_tear, 1),
      TrailheadSound.CHIME to soundPool.load(context, R.raw.trailhead_chime, 1),
      TrailheadSound.COIN to soundPool.load(context, R.raw.trailhead_coin, 1),
      TrailheadSound.THUD to soundPool.load(context, R.raw.trailhead_thud, 1),
      TrailheadSound.STAMP to soundPool.load(context, R.raw.trailhead_stamp, 1),
      TrailheadSound.WHOOSH to soundPool.load(context, R.raw.trailhead_whoosh, 1),
    )

  fun play(sound: TrailheadSound) {
    val id = soundIds[sound] ?: return
    if (id != 0) {
      soundPool.play(id, VOLUME, VOLUME, 1, 0, 1f)
    }
  }

  fun release() {
    soundPool.release()
  }

  private companion object {
    const val VOLUME = 1f
  }
}

/**
 * UI-layer gate for sound. [play] is a no-op unless the Sound setting is on, except for the
 * deliberate "blip when re-enabling sound" case.
 */
data class TrailheadSoundController(
  val player: TrailheadSoundPlayer,
  val enabled: Boolean,
) {
  fun play(sound: TrailheadSound, force: Boolean = false) {
    if (enabled || force) player.play(sound)
  }
}

val LocalTrailheadSound = staticCompositionLocalOf<TrailheadSoundController?> { null }

@Composable
fun rememberTrailheadSoundPlayer(): TrailheadSoundPlayer {
  val context = LocalContext.current
  val player = remember(context) { TrailheadSoundPlayer(context) }
  DisposableEffect(player) {
    onDispose { player.release() }
  }
  return player
}
