package app.tailride.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tailride.core.Course
import app.tailride.core.EndReason
import app.tailride.core.HazardType
import app.tailride.core.LoadedCourse
import app.tailride.core.RideResult
import app.tailride.core.outcomeHeadline
import app.tailride.core.perfectLandingLabel
import app.tailride.core.pointCountLabel
import app.tailride.core.TailrideConstants
import app.tailride.core.TimeRange
import app.tailride.data.CourseLoadResult
import app.tailride.game.RideSession
import app.tailride.game.RiderSnapshot
import app.tailride.game.Stats
import app.tailride.game.Tuning
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.CourseErrorCard
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.TailrideButton
import app.tailride.ui.components.TrailBackButton
import app.tailride.ui.components.TrailheadButton
import app.tailride.ui.components.TrailheadButtonVariant
import app.tailride.ui.sound.LocalTrailheadSound
import app.tailride.ui.sound.TrailheadSound
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.TrailheadInvariant
import app.tailride.ui.theme.TrailheadRadii
import app.tailride.ui.theme.TrailheadType
import app.tailride.ui.theme.hardOffsetShadow
import app.tailride.ui.theme.Amber
import app.tailride.ui.theme.BrightGreen
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.JetBrainsMonoFontFamily
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.MoonLight
import app.tailride.ui.theme.MoonNight
import app.tailride.ui.theme.MotionTokens
import app.tailride.ui.theme.Pink
import app.tailride.ui.theme.Rust
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.StarDust3
import app.tailride.ui.theme.StarDust7
import app.tailride.ui.theme.StarDust8
import app.tailride.ui.theme.StarDust9
import app.tailride.ui.theme.Yellow
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.tabular
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val CHUNK_BINS = 40
private const val PARTICLE_POOL_SIZE = 60

private class TerrainChunk(
  val startX: Float,
  val endX: Float,
  val fillPath: Path,
  val risingPath: Path,
  val fallingPath: Path,
  val ticksPath: Path,
  val cliffPath: Path,
  val pumpPath: Path,
  val mudX: FloatArray,
  val mudY: FloatArray,
)

private class ChasmVisual(
  val startX: Float,
  val endX: Float,
  val canvasRimY: Float,
  val isEnd: Boolean,
)

private class BoostVisual(
  val x: Float,
  val canvasY: Float,
)

private class CheckpointVisual(
  val x: Float,
  val canvasY: Float,
)

private class CourseRenderCache(course: Course, terrain: app.tailride.game.TerrainLookup) {
  val chunks: List<TerrainChunk>
  val chasms: List<ChasmVisual>
  val boosts: List<BoostVisual>
  val checkpoints: List<CheckpointVisual>
  val startInChasm: Boolean
  val starXNorm: FloatArray
  val starYNorm: FloatArray
  val starRadius: FloatArray
  val hillXNorm: FloatArray
  val hillYNorm: FloatArray

  init {
    val xs = course.x
    val ys = course.y
    val n = xs.size
    var minCanvasY = Float.POSITIVE_INFINITY
    var maxCanvasY = Float.NEGATIVE_INFINITY
    for (i in 0 until n) {
      val cy = -ys[i] // Canvas +y is down, world +y is up
      if (cy < minCanvasY) minCanvasY = cy
      if (cy > maxCanvasY) maxCanvasY = cy
    }
    val bottomY = maxCanvasY + 8000f
    startInChasm = n > 0 && terrain.chasmIndexAt(xs[0]) >= 0

    val cliffBins = BooleanArray(n)
    val pumpBins = BooleanArray(n)
    val mudBins = BooleanArray(n)
    val boostList = ArrayList<BoostVisual>()
    val chasmList = ArrayList<ChasmVisual>()

    for (h in course.hazards) {
      when (h.type) {
        HazardType.CLIFF -> cliffBins[h.binIndex.coerceIn(0, n - 1)] = true
        HazardType.PUMP -> pumpBins[h.binIndex.coerceIn(0, n - 1)] = true
        HazardType.MUD -> {
          val lo = h.binIndex.coerceIn(0, n - 1)
          val hi = h.endBinIndex.coerceIn(lo, n - 1)
          for (k in lo..hi) mudBins[k] = true
        }
        HazardType.BOOST -> {
          val idx = h.binIndex.coerceIn(0, n - 1)
          boostList += BoostVisual(xs[idx], -ys[idx])
        }
        HazardType.CHASM,
        HazardType.END_OF_LINE -> Unit
      }
    }

    for (k in terrain.chasmStartX.indices) {
      val sx = terrain.chasmStartX[k]
      val ex = terrain.chasmEndX[k]
      val ry = -terrain.chasmRimY[k]
      val isEnd = ex >= terrain.maxX - 2f
      chasmList += ChasmVisual(sx, ex, ry, isEnd)
    }

    val chunkList = ArrayList<TerrainChunk>()
    var startBin = 0
    while (startBin < n - 1) {
      val endBin = min(n - 1, startBin + CHUNK_BINS)
      val fillPath = Path()
      val risingPath = Path()
      val fallingPath = Path()
      val ticksPath = Path()
      val cliffPath = Path()
      val pumpPath = Path()
      val mudXs = ArrayList<Float>()
      val mudYs = ArrayList<Float>()

      var fillingSubpath = false
      var subpathStartX = xs[startBin]

      for (i in startBin until endBin) {
        val x0 = xs[i]
        val y0 = -ys[i]
        val x1 = xs[i + 1]
        val y1 = -ys[i + 1]
        val midX = (x0 + x1) * 0.5f
        val inChasm = terrain.chasmIndexAt(midX) >= 0

        if (inChasm) {
          if (fillingSubpath) {
            fillPath.lineTo(x0, bottomY)
            fillPath.lineTo(subpathStartX, bottomY)
            fillPath.close()
            fillingSubpath = false
          }
          continue
        }

        if (!fillingSubpath) {
          if (i == startBin && startBin > 0) {
            val overlapX = x0 - 4f
            subpathStartX = overlapX
            fillPath.moveTo(overlapX, y0)
            fillPath.lineTo(x0, y0)
          } else {
            subpathStartX = x0
            fillPath.moveTo(x0, y0)
          }
          fillingSubpath = true
        }
        fillPath.lineTo(x1, y1)

        val rising = ys[i + 1] >= ys[i]
        val targetStroke = if (rising) risingPath else fallingPath
        targetStroke.moveTo(x0, y0)
        targetStroke.lineTo(x1, y1)

        if (i % 4 == 0) {
          val tickOffset = if (rising) -6f else 6f
          ticksPath.moveTo(x1, y1)
          ticksPath.lineTo(x1, y1 + tickOffset)
        }

        if (cliffBins[i + 1]) {
          cliffPath.moveTo(x0, y0 - 3f)
          cliffPath.lineTo(midX, (y0 + y1) * 0.5f - 10f)
          cliffPath.lineTo(x1, y1 - 3f)
        }

        if (pumpBins[i + 1]) {
          pumpPath.moveTo(x0, y0)
          pumpPath.lineTo(x1, y1 - 6f)
        }

        if (mudBins[i]) {
          mudXs += x0 + 3f
          mudYs += y0 + 5f
          mudXs += midX
          mudYs += (y0 + y1) * 0.5f + 9f
        }
      }

      if (fillingSubpath) {
        fillPath.lineTo(xs[endBin], bottomY)
        fillPath.lineTo(subpathStartX, bottomY)
        fillPath.close()
      }

      chunkList +=
        TerrainChunk(
          startX = xs[startBin],
          endX = xs[endBin],
          fillPath = fillPath,
          risingPath = risingPath,
          fallingPath = fallingPath,
          ticksPath = ticksPath,
          cliffPath = cliffPath,
          pumpPath = pumpPath,
          mudX = mudXs.toFloatArray(),
          mudY = mudYs.toFloatArray(),
        )
      startBin = endBin
    }

    chunks = chunkList
    chasms = chasmList
    boosts = boostList
    checkpoints =
      course.checkpoints.map { cpBin ->
        val idx = cpBin.coerceIn(0, n - 1)
        CheckpointVisual(xs[idx], -ys[idx])
      }

    // Deterministic parallax starfield and distant ridges
    starXNorm = FloatArray(28) { idx -> ((idx * 37 + 11) % 100) / 100f }
    starYNorm = FloatArray(28) { idx -> ((idx * 53 + 7) % 62) / 100f }
    starRadius = FloatArray(28) { idx -> if (idx % 3 == 0) 2.5f else 1.5f }
    hillXNorm = FloatArray(14) { idx -> idx / 13f }
    hillYNorm = FloatArray(14) { idx -> 0.62f + ((idx * 19) % 14) / 100f }
  }
}

private class Particle {
  var active: Boolean = false
  var x: Float = 0f
  var y: Float = 0f
  var vx: Float = 0f
  var vy: Float = 0f
  var life: Float = 0f
  var maxLife: Float = 0.5f
  var radius: Float = 4f
  var kind: Int = 0 // 0=dust(StarDust3), 1=perfectStar(Yellow/Pink), 2=speedLine(Sky)
}

private class RideVisualState {
  val snapshot = RiderSnapshot()
  val particles = Array(PARTICLE_POOL_SIZE) { Particle() }
  var particleCursor = 0
  var squashTimer = 0f
  var perfectPulseTimer = 0f
  var perfectPulseX = 0f
  var perfectPulseY = 0f
  var crashFlashTimer = 0f
  var crashTumbleTimer = 0f
  var rookieBannerTimer = 0f
  var lastProcessedNormalTick = -1
  var lastProcessedPerfectTick = -1
  var lastProcessedBoostTick = -1
  var lastProcessedRookieTick = -1
  var lastProcessedCrashTick = -1

  fun spawnParticle(x: Float, y: Float, vx: Float, vy: Float, life: Float, radius: Float, kind: Int) {
    val p = particles[particleCursor]
    particleCursor = (particleCursor + 1) % PARTICLE_POOL_SIZE
    p.active = true
    p.x = x
    p.y = y
    p.vx = vx
    p.vy = vy
    p.life = life
    p.maxLife = life
    p.radius = radius
    p.kind = kind
  }

  fun updateParticles(dt: Float) {
    for (i in particles.indices) {
      val p = particles[i]
      if (!p.active) continue
      p.life -= dt
      if (p.life <= 0f) {
        p.active = false
      } else {
        p.x += p.vx * dt
        p.y += p.vy * dt
        if (p.kind == 3) p.vy += 240f * dt
      }
    }
    if (squashTimer > 0f) squashTimer = (squashTimer - dt).coerceAtLeast(0f)
    if (perfectPulseTimer > 0f) perfectPulseTimer = (perfectPulseTimer - dt).coerceAtLeast(0f)
    if (crashFlashTimer > 0f) crashFlashTimer = (crashFlashTimer - dt).coerceAtLeast(0f)
    if (crashTumbleTimer > 0f) crashTumbleTimer = (crashTumbleTimer - dt).coerceAtLeast(0f)
    if (rookieBannerTimer > 0f) rookieBannerTimer = (rookieBannerTimer - dt).coerceAtLeast(0f)
  }
}

@Composable
fun RideScreen(
  assetKey: String,
  rangeCode: String,
  rookieAssist: Boolean,
  isMystery: Boolean = false,
  hasGoldenRiderUnlocked: Boolean,
  loadCourse: suspend (String, TimeRange, Boolean) -> CourseLoadResult,
  onBack: () -> Unit,
  onRideCompleted: (RideResult) -> Unit,
  onRideAgain: () -> Unit,
  onRidePersisted: (RideResult) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val range = remember(rangeCode) { TimeRange.fromCode(rangeCode) }
  var retryNonce by remember { mutableIntStateOf(0) }
  var loadResult by remember { mutableStateOf<CourseLoadResult?>(null) }

  // The ride canvas is always dark, even when the app shell is light.
  app.tailride.ui.theme.DarkSystemBars(enabled = true)

  LaunchedEffect(assetKey, range, isMystery, retryNonce) {
    loadResult = loadCourse(assetKey, range, isMystery)
  }

  val successLoaded = (loadResult as? CourseLoadResult.Success)?.loaded

  Column(modifier = modifier.fillMaxSize().background(MoonNight)) {
    when (val res = loadResult) {
      null -> {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = GeckoGreen)
        }
      }
      is CourseLoadResult.Empty,
      is CourseLoadResult.Offline,
      is CourseLoadResult.RateLimited,
      is CourseLoadResult.ServerError -> {
        Column(
          modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          CourseErrorCard(
            result = res,
            onRetry = {
              loadResult = null
              retryNonce++
            },
          )
          Spacer(modifier = Modifier.height(16.dp))
          TailrideButton(text = "Back to Garage", onClick = onBack)
        }
      }
      is CourseLoadResult.Success -> {
        RidePlayfield(
          loaded = res.loaded,
          rookieAssist = rookieAssist,
          hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
          onBack = onBack,
          onRideAgain = onRideAgain,
          onRideCompleted = onRideCompleted,
          onRidePersisted = onRidePersisted,
          modifier = Modifier.weight(1f).fillMaxWidth(),
        )
      }
    }

    // Solid Moon Night attribution footer below terrain canvas (never over art)
    AttributionFooter(
      showGeckoTerminal = successLoaded?.onchainDataPresent == true,
      attributionText = successLoaded?.attributionText ?: TailrideConstants.DEFAULT_COINGECKO_ATTRIBUTION,
      onchainAttributionText =
        successLoaded?.onchainAttributionText ?: TailrideConstants.DEFAULT_GECKOTERMINAL_ATTRIBUTION,
    )
  }
}

@Composable
private fun RidePlayfield(
  loaded: LoadedCourse,
  rookieAssist: Boolean,
  hasGoldenRiderUnlocked: Boolean,
  onBack: () -> Unit,
  onRideAgain: () -> Unit,
  onRideCompleted: (RideResult) -> Unit,
  onRidePersisted: (RideResult) -> Unit,
  modifier: Modifier = Modifier,
) {
  val course = loaded.course
  val session = remember(course.courseHash, rookieAssist) { RideSession(course, rookieAssist) }
  val renderCache = remember(course.courseHash) { CourseRenderCache(course, session.terrain) }
  val visualState = remember(course.courseHash, rookieAssist) { RideVisualState() }
  val reduceMotion = LocalReduceMotion.current

  val accent = assetAccentForKey(loaded.asset.assetKey)
  val riderBodyColor = if (hasGoldenRiderUnlocked) Lambo else accent
  val tokens = TailColors.tokens
  val isDusk = TailColors.isDark
  val sound = LocalTrailheadSound.current

  var frameTick by remember { mutableIntStateOf(0) }
  var hudProgress by remember { mutableFloatStateOf(0f) }
  var hudSpeed by remember { mutableIntStateOf(Tuning.START_SPEED.toInt()) }
  var hudCombo by remember { mutableIntStateOf(1) }
  var hudPoints by remember { mutableIntStateOf(0) }
  var hudBin by remember { mutableIntStateOf(0) }
  var hudDistance by remember { mutableIntStateOf(0) }
  var hudRookieSaved by remember { mutableStateOf(false) }
  var upcomingHazardLabel by remember { mutableStateOf<String?>(null) }

  var debugTapCount by remember { mutableIntStateOf(0) }
  var showDebugOverlay by remember { mutableStateOf(false) }
  var debugTick by remember { mutableIntStateOf(0) }
  var debugAngle by remember { mutableIntStateOf(0) }
  var debugGrounded by remember { mutableStateOf(true) }

  var finishedResult by remember { mutableStateOf<RideResult?>(null) }
  // Ready frame + owner-approved pause gate. The loop below only steps while the ride is live.
  var awaitingPress by remember { mutableStateOf(true) }
  var paused by remember { mutableStateOf(false) }
  var hintVisible by remember { mutableStateOf(true) }
  var firstPressHandled by remember { mutableStateOf(false) }

  val zoomLevels = remember { floatArrayOf(1.0f, 0.75f, 0.5f, 0.36f) }
  var zoomStep by rememberSaveable(course.courseHash) { mutableStateOf(0) }
  val userZoom by
    animateFloatAsState(
      targetValue = zoomLevels[zoomStep.coerceIn(0, zoomLevels.lastIndex)],
      animationSpec = tween(durationMillis = if (reduceMotion) 0 else 200),
      label = "ride_zoom",
    )

  LaunchedEffect(firstPressHandled) {
    if (firstPressHandled) {
      kotlinx.coroutines.delay(app.tailride.ui.theme.TrailheadMotion.HINT_HIDE_DELAY_MS)
      hintVisible = false
    }
  }

  // Fixed-timestep 1/120s simulation loop driven by display vsync
  LaunchedEffect(session) {
    var lastNanos = 0L
    var accumulator = 0f

    while (true) {
      withFrameNanos { frameNanos ->
        if (lastNanos == 0L) {
          lastNanos = frameNanos
        }
        val frameDt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastNanos = frameNanos

        if (paused || awaitingPress) {
          // Owner-approved pause guard: no stepFixed while paused or waiting for the first press.
          // Resetting the baseline prevents catch-up substeps on resume.
          lastNanos = frameNanos
          accumulator = 0f
        } else if (!session.isFinished) {
          accumulator += frameDt
          var substeps = 0
          while (accumulator >= Tuning.FIXED_DT && substeps < Tuning.MAX_SUBSTEPS_PER_FRAME) {
            session.stepFixed()
            accumulator -= Tuning.FIXED_DT
            substeps++
          }
          if (substeps == Tuning.MAX_SUBSTEPS_PER_FRAME && accumulator > Tuning.FIXED_DT) {
            accumulator = Tuning.FIXED_DT
          }
        }

        val alpha = if (session.isFinished) 1f else (accumulator / Tuning.FIXED_DT).coerceIn(0f, 1f)
        session.readInterpolated(alpha, visualState.snapshot)

        // Check transient session events without per-frame allocations
        if (session.lastNormalLandingTick != visualState.lastProcessedNormalTick) {
          visualState.lastProcessedNormalTick = session.lastNormalLandingTick
          visualState.squashTimer = 0.16f
          if (!reduceMotion) {
            repeat(5) { idx ->
              visualState.spawnParticle(
                x = visualState.snapshot.px - idx * 3f,
                y = -visualState.snapshot.py,
                vx = -45f - idx * 14f,
                vy = -25f - (idx % 3) * 18f,
                life = 0.35f,
                radius = 4f,
                kind = 0,
              )
            }
          }
        }
        if (session.lastPerfectLandingTick != visualState.lastProcessedPerfectTick) {
          visualState.lastProcessedPerfectTick = session.lastPerfectLandingTick
          visualState.squashTimer = 0.16f
          visualState.perfectPulseTimer = 0.45f
          visualState.perfectPulseX = visualState.snapshot.px
          visualState.perfectPulseY = -visualState.snapshot.py
          if (!reduceMotion) {
            repeat(8) { idx ->
              val angle = idx * 0.785f
              visualState.spawnParticle(
                x = visualState.snapshot.px,
                y = -visualState.snapshot.py,
                vx = kotlin.math.cos(angle) * 110f,
                vy = kotlin.math.sin(angle) * 110f,
                life = 0.45f,
                radius = 4.5f,
                kind = 1,
              )
            }
          }
        }
        if (session.lastBoostTick != visualState.lastProcessedBoostTick) {
          visualState.lastProcessedBoostTick = session.lastBoostTick
          if (!reduceMotion) {
            repeat(4) { idx ->
              visualState.spawnParticle(
                x = visualState.snapshot.px - 10f,
                y = -visualState.snapshot.py - 12f + idx * 8f,
                vx = -220f,
                vy = 0f,
                life = 0.28f,
                radius = 3f,
                kind = 2,
              )
            }
          }
        }
        if (session.lastRookieSaveTick != visualState.lastProcessedRookieTick) {
          visualState.lastProcessedRookieTick = session.lastRookieSaveTick
          visualState.rookieBannerTimer = 1.6f
          hudRookieSaved = true
        }
        if (session.lastCrashTick != visualState.lastProcessedCrashTick) {
          visualState.lastProcessedCrashTick = session.lastCrashTick
          visualState.crashFlashTimer = 0.25f
          visualState.crashTumbleTimer = 0.16f
        }

        visualState.updateParticles(frameDt)
        frameTick++

        // Throttled HUD updates (~15 Hz or on change)
        if (frameTick % 4 == 0 || session.isFinished) {
          val maxX = max(1f, session.terrain.maxX)
          hudProgress = (visualState.snapshot.px / maxX).coerceIn(0f, 1f)
          hudSpeed = visualState.snapshot.speed.roundToInt()
          hudCombo = visualState.snapshot.combo
          hudPoints = visualState.snapshot.points
          hudBin = session.terrain.binForX(visualState.snapshot.px)
          hudDistance = (session.distance / 10f).roundToInt()
          debugTick = session.tick
          debugAngle = session.angleDeg.roundToInt()
          debugGrounded = session.grounded
          if (visualState.rookieBannerTimer <= 0f && hudRookieSaved) {
            hudRookieSaved = false
          }

          // Plain-English approaching hazard label
          val px = visualState.snapshot.px
          var foundLabel: String? = null
          for (h in course.hazards) {
            val hx = course.x[h.binIndex.coerceIn(0, course.x.lastIndex)]
            val dist = hx - px
            if (dist in 20f..360f) {
              foundLabel =
                when (h.type) {
                  HazardType.CLIFF -> "Sharp drop ahead"
                  HazardType.CHASM -> "Liquidity drop ahead"
                  HazardType.END_OF_LINE -> "The end ahead"
                  HazardType.PUMP -> "Launch ramp ahead"
                  HazardType.BOOST -> "Volume boost ahead"
                  HazardType.MUD -> "Sticky flat ahead"
                }
              break
            }
          }
          upcomingHazardLabel = foundLabel
        }

        if (session.isFinished && finishedResult == null) {
          val reason = session.endReason ?: EndReason.FINISHED
          if (reason == EndReason.FINISHED && !reduceMotion) {
            val originX = visualState.snapshot.px
            val originY = -visualState.snapshot.py - 28f
            repeat(60) { index ->
              val angle = (index / 60f) * (2f * Math.PI.toFloat())
              val spread = 90f + (index % 5) * 28f
              visualState.spawnParticle(
                x = originX,
                y = originY,
                vx = cos(angle) * spread,
                vy = sin(angle) * 150f - 150f,
                life = 1.4f,
                radius = 3f + (index % 3),
                kind = 3,
              )
            }
          }
          val endBin =
            if (reason == EndReason.FINISHED) {
              (course.x.size - 1).coerceAtLeast(0)
            } else {
              session.terrain.binForX(visualState.snapshot.px)
            }
          // Pattern and market statistics describe the entire selected chart range.
          val fullRangeStats = course.stats
          val verdict = Stats.computeVerdict(course, fullRangeStats, reason)
          // Hazard progress remains tied to the portion of the course the rider reached.
          val hazardRecap = Stats.computeHazardRecap(course, endBin, reason)
          val completedRide =
            RideResult(
              rideId = "${course.courseId}_${System.currentTimeMillis()}",
              asset = loaded.asset,
              range = loaded.course.range,
              rookieAssist = rookieAssist,
              survivalPct = session.survivalPct,
              verdict = verdict,
              maxDropPct = fullRangeStats.maxDrawdownPct,
              riddenReturnPct = fullRangeStats.returnPct,
              daysUnderwaterPct = fullRangeStats.daysUnderwaterPct,
              bestMovePct = fullRangeStats.bestBinMovePct,
              hazardsCleared = hazardRecap.cleared,
              hazardsTotal = hazardRecap.total,
              hasLiquidityDrops = hazardRecap.hasLiquidityDrops,
              endBinIndex = endBin,
              perfectLandings = session.perfectLandings,
              crashes = session.crashes,
              durationSec = session.durationSeconds,
              distanceMeters = (session.distance / 10f).roundToInt(),
              airtimeSeconds = session.airtimeSeconds,
              bestCombo = session.bestCombo,
              points = session.points,
              endReason = reason,
              endMessage = session.endMessage,
              inputHash = session.inputHash,
              courseHash = session.courseHash,
              completedAtMs = System.currentTimeMillis(),
              isSampleSnapshot = loaded.isSampleSnapshot,
              isSavedSnapshot = loaded.isSavedSnapshot,
              snapshotDateLabel = loaded.snapshotDateLabel,
              onchainDataPresent = loaded.onchainDataPresent,
              terrainX = course.x,
              terrainY = course.y,
              worstFromStartPct = fullRangeStats.worstFromStartPct,
            )
          onRidePersisted(completedRide)
          finishedResult = completedRide
        }
      }
    }
  }

  val comboScale by
    animateFloatAsState(
      targetValue = if (hudCombo > 1 && !reduceMotion) 1.08f else 1f,
      animationSpec = MotionTokens.playfulSpring(),
      label = "combo_pop",
    )

  // Edge-triggered UI sounds read session/HUD values; the engine never plays audio.
  LaunchedEffect(hudCombo) {
    if (hudCombo > 1) sound?.play(TrailheadSound.COIN)
  }
  LaunchedEffect(finishedResult) {
    finishedResult?.let { result ->
      sound?.play(if (result.endReason == EndReason.FINISHED) TrailheadSound.CHIME else TrailheadSound.THUD)
    }
  }

  Box(modifier = modifier) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .pointerInput(session) {
          awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            if (!paused) {
              awaitingPress = false
              if (!firstPressHandled) {
                firstPressHandled = true
                sound?.play(TrailheadSound.WHOOSH)
              }
              session.setHeld(true)
            }
            try {
              while (true) {
                val event = awaitPointerEvent()
                if (event.changes.none { it.pressed }) {
                  break
                }
              }
            } finally {
              if (!paused) session.setHeld(false)
            }
          }
        }
        .testTag("ride_playfield"),
    ) {
    // 60 fps Terrain & Rider Canvas (zero per-frame allocations)
    Canvas(modifier = Modifier.fillMaxSize()) {
      // Read frameTick so ONLY Canvas redraws at 60 fps
      val tickRead = frameTick
      val rx = visualState.snapshot.px
      val ryCanvas = -visualState.snapshot.py

      // Trailhead sky: warm day or dusk trail, with sun, birds and a decorative grid.
      drawRect(
        brush =
          Brush.verticalGradient(
            listOf(tokens.rideSky1, tokens.rideSky2, tokens.rideSky3, tokens.rideSky4),
          ),
        size = size,
      )
      val sunCenter = Offset(size.width * 0.82f, size.height * 0.15f)
      drawCircle(color = tokens.rideSun.copy(alpha = 0.20f), radius = 46.dp.toPx(), center = sunCenter)
      drawCircle(color = tokens.rideSun.copy(alpha = 0.45f), radius = 36.dp.toPx(), center = sunCenter)
      drawCircle(color = tokens.rideSun, radius = 29.dp.toPx(), center = sunCenter)
      if (!isDusk && !reduceMotion) {
        drawBird(Offset(size.width * 0.18f, size.height * 0.22f), tokens.lineStrong)
        drawBird(Offset(size.width * 0.28f, size.height * 0.16f), tokens.lineStrong)
      }

      // 3 Parallax layers (stars 0.6, clouds 0.4, distant hills 0.2), frozen if reduceMotion
      val parallaxBase = if (reduceMotion) 0f else rx
      drawParallaxLayers(
        cache = renderCache,
        cameraX = parallaxBase,
        showStars = isDusk && !reduceMotion,
        starColor = TrailheadInvariant.star,
        cloudColor = if (isDusk) TrailheadInvariant.cloudDusk else TrailheadInvariant.cloudDay,
        hillColor = tokens.hillsBack,
      )

      // Decorative altitude grid. No price labels: the lines must not imply a scale.
      val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
      listOf(110.dp, 78.dp, 46.dp).forEach { fromBottom ->
        val gy = size.height - fromBottom.toPx()
        drawLine(
          color = tokens.gridLine,
          start = Offset(0f, gy),
          end = Offset(size.width, gy),
          strokeWidth = 1.5.dp.toPx(),
          pathEffect = dash,
        )
      }

      // Camera: 35% look-ahead and slight zoom-out with speed & altitude.
      // The user zoom control only scales the render camera; physics stays untouched.
      val speedRatio = ((visualState.snapshot.speed - 140f) / 450f).coerceIn(0f, 1f)
      val altRatio = (visualState.snapshot.py / 600f).coerceIn(0f, 1f)
      val baseZoom = (1.0f - speedRatio * 0.18f - altRatio * 0.10f).coerceIn(0.68f, 1.0f)
      val zoom = (baseZoom * userZoom).coerceIn(0.22f, 1.0f)

      val shakeOffsetX =
        if (!reduceMotion && visualState.crashFlashTimer > 0f) {
          val phase = if (tickRead % 2 == 0) 1f else -1f
          phase * MotionTokens.MaxCrashShakeDp.dp.toPx() * (visualState.crashFlashTimer / 0.25f)
        } else {
          0f
        }

      val riderScreenX = size.width * 0.35f // Rider stays 35% into the viewport for look-ahead
      val riderScreenY = size.height * 0.58f
      val cameraWorldX = rx - (riderScreenX / zoom)
      val cameraWorldY = ryCanvas - (riderScreenY / zoom)
      val visibleMinX = cameraWorldX - 80f
      val visibleMaxX = cameraWorldX + (size.width / zoom) + 80f

      withTransform({
        translate(left = shakeOffsetX, top = 0f)
        scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
        translate(left = -cameraWorldX, top = -cameraWorldY)
      }) {
        // Draw-only extension so zooming out never exposes empty space left of the course start.
        val firstChunk = renderCache.chunks.firstOrNull()
        if (firstChunk != null && firstChunk.startX > visibleMinX && !renderCache.startInChasm) {
          val surfaceY = -course.y[0]
          val leftX = visibleMinX - 120f
          drawRect(
            color = tokens.hills,
            topLeft = Offset(leftX, surfaceY),
            size = Size(firstChunk.startX - leftX, 8000f),
          )
          val firstRising = course.y.getOrElse(1) { course.y[0] } >= course.y[0]
          drawLine(
            color = if (firstRising) tokens.moss else tokens.clay,
            start = Offset(leftX, surfaceY),
            end = Offset(firstChunk.startX, surfaceY),
            strokeWidth = 5f,
            cap = StrokeCap.Round,
          )
        }

        // Draw visible precomputed terrain chunks ONLY
        val chunks = renderCache.chunks
        for (i in chunks.indices) {
          val c = chunks[i]
          if (c.endX < visibleMinX || c.startX > visibleMaxX) continue
          drawPath(c.fillPath, color = tokens.hills)
          drawPath(
            c.risingPath,
            color = tokens.moss,
            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
          drawPath(
            c.fallingPath,
            color = tokens.clay,
            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
          drawPath(
            c.ticksPath,
            color = tokens.rideInk.copy(alpha = 0.45f),
            style = Stroke(width = 2f, cap = StrokeCap.Round),
          )
          drawPath(
            c.cliffPath,
            color = tokens.clay,
            style = Stroke(width = 6f, cap = StrokeCap.Round),
          )
          drawPath(
            c.pumpPath,
            color = tokens.sun.copy(alpha = 0.45f),
            style = Stroke(width = 10f, cap = StrokeCap.Round),
          )
          drawPath(
            c.pumpPath,
            color = tokens.sun,
            style = Stroke(width = 5f, cap = StrokeCap.Round),
          )
          for (mIdx in c.mudX.indices) {
            drawCircle(
              color = if (mIdx % 2 == 0) tokens.clay else tokens.sun,
              radius = 3f,
              center = Offset(c.mudX[mIdx], c.mudY[mIdx]),
            )
          }
        }

        // Draw visible Chasms
        for (i in renderCache.chasms.indices) {
          val ch = renderCache.chasms[i]
          if (ch.endX < visibleMinX || ch.startX > visibleMaxX) continue
          val w = (ch.endX - ch.startX).coerceAtLeast(4f)
          drawRect(
            color = tokens.forest,
            topLeft = Offset(ch.startX, ch.canvasRimY),
            size = Size(w, 8000f),
          )
          drawLine(
            color = tokens.clay,
            start = Offset(ch.startX, ch.canvasRimY),
            end = Offset(ch.startX, ch.canvasRimY + 120f),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = tokens.clay,
            start = Offset(ch.endX, ch.canvasRimY),
            end = Offset(ch.endX, ch.canvasRimY + 120f),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
          )
        }

        // Draw visible Boost chevrons
        for (i in renderCache.boosts.indices) {
          val b = renderCache.boosts[i]
          if (b.x < visibleMinX || b.x > visibleMaxX) continue
          drawLine(
            color = tokens.sky,
            start = Offset(b.x - 6f, b.canvasY - 12f),
            end = Offset(b.x + 2f, b.canvasY - 6f),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = tokens.sky,
            start = Offset(b.x + 2f, b.canvasY - 6f),
            end = Offset(b.x - 6f, b.canvasY),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
          )
        }

        // Draw visible checkpoint flags
        for (i in renderCache.checkpoints.indices) {
          val cp = renderCache.checkpoints[i]
          if (cp.x < visibleMinX || cp.x > visibleMaxX) continue
          drawLine(
            color = tokens.rideInk,
            start = Offset(cp.x, cp.canvasY),
            end = Offset(cp.x, cp.canvasY - 36f),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
          )
          drawRect(
            color = tokens.sun,
            topLeft = Offset(cp.x, cp.canvasY - 36f),
            size = Size(16f, 11f),
          )
        }

        // Perfect landing ring pulse
        if (visualState.perfectPulseTimer > 0f && !reduceMotion) {
          val pulseProgress = 1f - (visualState.perfectPulseTimer / 0.45f)
          drawCircle(
            color = tokens.moss.copy(alpha = (1f - pulseProgress) * 0.85f),
            radius = 18f + pulseProgress * 48f,
            center = Offset(visualState.perfectPulseX, visualState.perfectPulseY),
            style = Stroke(width = 4f),
          )
        }

        // Particle pool
        for (i in visualState.particles.indices) {
          val p = visualState.particles[i]
          if (!p.active) continue
          val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
          when (p.kind) {
            0 -> drawCircle(tokens.rideInk.copy(alpha = alpha * 0.6f), p.radius, Offset(p.x, p.y))
            1 ->
              drawCircle(
                (if (i % 2 == 0) tokens.sun else tokens.clay).copy(alpha = alpha),
                p.radius,
                Offset(p.x, p.y),
              )
            2 ->
              drawLine(
                tokens.sky.copy(alpha = alpha),
                Offset(p.x, p.y),
                Offset(p.x - 24f, p.y),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
              )
            3 -> {
              val confettiColor =
                when (i % 6) {
                  0 -> tokens.moss
                  1 -> tokens.sun
                  2 -> tokens.sky
                  3 -> tokens.clay
                  4 -> tokens.sticky1
                  else -> tokens.sticky3
                }
              drawRect(
                color = confettiColor.copy(alpha = alpha),
                topLeft = Offset(p.x, p.y),
                size = Size(p.radius * 1.2f, p.radius * 2.2f),
              )
            }
          }
        }

        // Rider: pose comes from the simulation snapshot, never from terrain maths.
        val squashAmt =
          if (!reduceMotion && visualState.squashTimer > 0f) {
            visualState.squashTimer / 0.16f
          } else {
            0f
          }
        val sx = 1f + (MotionTokens.LandingSquashX - 1f) * squashAmt
        val sy = 1f + (MotionTokens.LandingSquashY - 1f) * squashAmt
        val tumbleProgress =
          if (visualState.crashTumbleTimer > 0f) {
            1f - (visualState.crashTumbleTimer / 0.16f)
          } else {
            0f
          }
        val airborne = !visualState.snapshot.grounded
        val crashed = finishedResult != null && finishedResult?.endReason != EndReason.FINISHED
        val poseTilt =
          when {
            crashed -> 18f
            airborne -> -10f
            else -> 0f
          }
        val tiltDeg =
          -visualState.snapshot.angleDeg.coerceIn(-70f, 70f) - (tumbleProgress * 135f) + poseTilt
        val riderHelmet = tokens.sun
        val riderBoard = tokens.lineStrong
        val riderScarf = tokens.clay

        withTransform({
          translate(left = rx, top = ryCanvas)
          rotate(degrees = tiltDeg, pivot = Offset.Zero)
          scale(scaleX = sx, scaleY = sy, pivot = Offset(0f, 0f))
        }) {
          rotate(
            degrees =
              when {
                crashed -> 28f
                airborne -> -14f
                else -> 0f
              },
            pivot = Offset.Zero,
          ) {
            // Board and wheels
            drawLine(
              color = riderBoard,
              start = Offset(-18f, 3f),
              end = Offset(18f, 1f),
              strokeWidth = 4.5f,
              cap = StrokeCap.Round,
            )
            drawLine(
              color = riderHelmet,
              start = Offset(-14f, 1.5f),
              end = Offset(14f, 0f),
              strokeWidth = 1.5f,
              cap = StrokeCap.Round,
            )
            drawCircle(color = riderHelmet, radius = 4f, center = Offset(-12f, 7f))
            drawCircle(color = riderHelmet, radius = 4f, center = Offset(13f, 5f))
            drawCircle(
              color = riderBoard,
              radius = 4f,
              center = Offset(-12f, 7f),
              style = Stroke(width = 1.5f),
            )
            drawCircle(
              color = riderBoard,
              radius = 4f,
              center = Offset(13f, 5f),
              style = Stroke(width = 1.5f),
            )
          }
          // Leg: tucked while airborne
          drawLine(
            color = riderBodyColor,
            start = Offset(-2f, -5f),
            end = if (airborne) Offset(-5f, -1f) else Offset(-9f, 4f),
            strokeWidth = 3.5f,
            cap = StrokeCap.Round,
          )
          // Torso
          drawLine(
            color = riderBodyColor,
            start = Offset(0f, -5f),
            end = Offset(-5f, -15f),
            strokeWidth = 8f,
            cap = StrokeCap.Round,
          )
          // Arm
          drawLine(
            color = riderBodyColor,
            start = Offset(-3f, -11f),
            end = Offset(9f, -8f),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
          )
          // Helmet
          drawCircle(color = riderHelmet, radius = 6f, center = Offset(3f, -20f))
          drawCircle(
            color = riderBoard,
            radius = 6f,
            center = Offset(3f, -20f),
            style = Stroke(width = 2f),
          )
          // Scarf
          drawLine(
            color = riderScarf,
            start = Offset(-6f, -14f),
            end = Offset(-16f, -16f),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
          )
          // Eye
          drawCircle(color = tokens.rideInk, radius = 1.4f, center = Offset(5f, -20f))
        }
      }

      // Crash tint flash
      if (visualState.crashFlashTimer > 0f) {
        drawRect(color = tokens.clay.copy(alpha = 0.12f), size = size)
      }
    }
    }

    // HUD top bar (5 taps toggles debug overlay)
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (loaded.isSavedSnapshot || loaded.isSampleSnapshot) {
        SampleSnapshotBanner(
          dateLabel = loaded.snapshotDateLabel,
          isSavedSnapshot = loaded.isSavedSnapshot,
        )
      }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) {
              debugTapCount++
              if (debugTapCount >= 5) {
                showDebugOverlay = !showDebugOverlay
                debugTapCount = 0
              }
            }
            .testTag("ride_hud_bar"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val price = course.binPrices.getOrNull(hudBin) ?: course.stats.startPrice
        val hudTitleSymbol = if (loaded.isMystery) "MYSTERY" else loaded.asset.symbol

        TrailBackButton(
          onClick = { paused = true },
          contentDescription = "Pause ride",
          testTag = "ride_back_button",
        )

        Column(
          modifier =
            Modifier
              .weight(1f)
              .hardOffsetShadow(
                color = TrailheadInvariant.signShadow,
                cornerRadius = 10.dp,
                offsetX = 2.dp,
                offsetY = 3.dp,
              )
              .clip(RoundedCornerShape(10.dp))
              .background(TrailheadInvariant.signSurface)
              .border(2.dp, TrailheadInvariant.signInk, RoundedCornerShape(10.dp))
              .padding(horizontal = 9.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
              "$hudTitleSymbol · ${course.range.label}",
              style = TrailheadType.rideSign,
              color = TrailheadInvariant.signInk,
              maxLines = 1,
            )
            Text(
              "${(hudProgress * 100).roundToInt()}%",
              style = TrailheadType.rideSign,
              color = TrailheadInvariant.signInk,
            )
          }
          RideProgressBar(
            progress = hudProgress,
            checkpointFractions = Tuning.CHECKPOINT_FRACTIONS,
            modifier = Modifier.fillMaxWidth().height(6.dp),
          )
          if (!loaded.isMystery) {
            Text(
              formatHudPrice(price),
              style = TrailheadType.rideSign,
              color = tokens.ink2,
              maxLines = 1,
            )
          }
        }

        Column(
          modifier =
            Modifier
              .widthIn(min = 58.dp)
              .hardOffsetShadow(
                color = TrailheadInvariant.nearBlack,
                cornerRadius = 10.dp,
                offsetX = 0.dp,
                offsetY = 2.dp,
              )
              .clip(RoundedCornerShape(10.dp))
              .background(tokens.forest)
              .border(2.dp, TrailheadInvariant.nearBlack, RoundedCornerShape(10.dp))
              .padding(horizontal = 8.dp, vertical = 5.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text("$hudPoints", style = TrailheadType.scoreValue, color = tokens.sun)
          Text(
            "x$hudCombo combo",
            style = TrailheadType.scoreMeta,
            color = TrailheadInvariant.scoreMuted,
            modifier = Modifier.scale(if (hudCombo > 1) comboScale else 1f),
          )
        }
      }

      // Approaching hazard callout, styled as a trail sign
      AnimatedVisibility(
        visible = upcomingHazardLabel != null && finishedResult == null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.CenterHorizontally),
      ) {
        upcomingHazardLabel?.let { label ->
          Box(
            modifier =
              Modifier
                .rotate(-1.5f)
                .hardOffsetShadow(
                  color = TrailheadInvariant.woodShadow,
                  cornerRadius = 8.dp,
                  offsetX = 2.dp,
                  offsetY = 3.dp,
                )
                .clip(RoundedCornerShape(8.dp))
                .background(TrailheadInvariant.signSurface)
                .border(2.dp, TrailheadInvariant.signInk, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp),
          ) {
            Text(label, style = TrailheadType.woodSign, color = TailColors.tokens.clay)
          }
        }
      }

      AnimatedVisibility(
        visible = hudRookieSaved,
        modifier = Modifier.align(Alignment.CenterHorizontally),
      ) {
        Row(
          modifier =
            Modifier
              .clip(RoundedCornerShape(20.dp))
              .background(TailColors.tokens.moss)
              .padding(horizontal = 14.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            "Rookie assist saved you at the last checkpoint",
            style = TrailheadType.stampStatus,
            color = TrailheadInvariant.cream,
          )
        }
      }

      if (showDebugOverlay) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MoonNight.copy(alpha = 0.90f),
          border = BorderStroke(1.dp, StarDust7),
          modifier = Modifier.testTag("ride_debug_overlay"),
        ) {
          Text(
            text =
              "tick=$debugTick  spd=$hudSpeed  ang=${debugAngle}°  grounded=$debugGrounded",
            style =
              MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
              ).tabular,
            color = BrightGreen,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }
    }

    if (finishedResult == null) {
      Column(
        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        RideHudCircleButton(
          icon = Icons.Rounded.Add,
          contentDescription = "Zoom in",
          enabled = zoomStep > 0,
          onClick = { zoomStep = (zoomStep - 1).coerceAtLeast(0) },
          testTag = "ride_zoom_in",
        )
        RideHudCircleButton(
          icon = Icons.Rounded.Remove,
          contentDescription = "Zoom out",
          enabled = zoomStep < zoomLevels.lastIndex,
          onClick = { zoomStep = (zoomStep + 1).coerceAtMost(zoomLevels.lastIndex) },
          testTag = "ride_zoom_out",
        )
      }
    }

    val bottomTokens = TailColors.tokens
    Row(
      modifier =
        Modifier
          .align(Alignment.BottomStart)
          .fillMaxWidth()
          .padding(horizontal = 14.dp)
          .padding(bottom = 16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Bottom,
    ) {
      Column(
        modifier =
          Modifier
            .hardOffsetShadow(
              color = TrailheadInvariant.signShadow,
              cornerRadius = 14.dp,
              offsetX = 2.dp,
              offsetY = 3.dp,
            )
            .clip(RoundedCornerShape(14.dp))
            .background(TrailheadInvariant.signSurface.copy(alpha = 0.92f))
            .border(2.dp, TrailheadInvariant.signInk, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
      ) {
        Text(
          "${if (awaitingPress) 0 else hudSpeed}",
          style = TrailheadType.speedValue.tabular,
          color = TrailheadInvariant.signInk,
        )
        Text("speed", style = TrailheadType.speedLabel, color = bottomTokens.ink2)
      }
      Column(horizontalAlignment = Alignment.End) {
        Text(
          "camps ${session.nextCheckpointIdx} of ${course.checkpoints.size}",
          style = TrailheadType.rideSide.tabular,
          color = bottomTokens.rideInk,
          textAlign = TextAlign.End,
        )
        Text(
          "$hudDistance m travelled",
          style = TrailheadType.rideSide.tabular,
          color = bottomTokens.rideInk,
          textAlign = TextAlign.End,
        )
      }
    }

    // Bottom hint while riding
    if (hintVisible && finishedResult == null && !paused) {
      Box(
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 92.dp),
      ) {
        Text(
          "hold to dive · release to float",
          style = TrailheadType.rideHint,
          color = TailColors.tokens.rideInk,
        )
      }
    }

    finishedResult?.let { result ->
      Column(
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(16.dp)
            .hardOffsetShadow(
              color = bottomTokens.shadow,
              cornerRadius = 20.dp,
              offsetX = 0.dp,
              offsetY = 4.dp,
            )
            .clip(RoundedCornerShape(20.dp))
            .background(bottomTokens.surf)
            .border(2.dp, bottomTokens.lineStrong, RoundedCornerShape(20.dp))
            .padding(18.dp)
            .testTag("ride_end_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (result.survivalPct < 3) {
          Text(
            text = "That one ended at the start. Try again.",
            style = TrailheadType.postcardHeadline,
            color = bottomTokens.ink,
          )
          TailrideButton(
            text = "Ride again",
            onClick = {
              sound?.play(TrailheadSound.WHOOSH)
              onRideAgain()
            },
            testTag = "ride_again_after_early_end_button",
          )
        } else {
          if (reduceMotion && result.endReason == EndReason.FINISHED) {
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(20.dp))
                  .border(1.5.dp, bottomTokens.moss, RoundedCornerShape(20.dp))
                  .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
              Text("Ride complete", style = TrailheadType.stampStatus, color = bottomTokens.moss)
            }
          }
          Text(
            text = result.outcomeHeadline(),
            style = TrailheadType.postcardHeadline,
            color = if (result.endReason == EndReason.FINISHED) bottomTokens.moss else bottomTokens.clay,
          )
          Text(
            text = result.verdict.title,
            style = TrailheadType.verdictStamp,
            color = bottomTokens.ink2,
          )
          Text(
            text = result.endMessage ?: result.verdict.summary,
            style = TrailheadType.postcardMessage,
            color = bottomTokens.handInk,
          )
          Text(
            text = "You rode ${result.survivalPct}% of it. ${pointCountLabel(result.points)}. ${perfectLandingLabel(result.perfectLandings)}.",
            style = TrailheadType.figureCaption.tabular,
            color = bottomTokens.ink2,
          )
          Spacer(modifier = Modifier.height(4.dp))
          TailrideButton(
            text = "See ride report",
            onClick = { onRideCompleted(result) },
            testTag = "ride_view_report_button",
          )
        }
      }
    }

    if (paused && finishedResult == null) {
      PauseOverlay(
        onResume = {
          paused = false
          awaitingPress = true
        },
        onQuit = onBack,
      )
    }
  }
}

@Composable
private fun PauseOverlay(onResume: () -> Unit, onQuit: () -> Unit) {
  val tokens = TailColors.tokens
  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(TrailheadInvariant.nearBlack.copy(alpha = 0.55f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) {},
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(24.dp)
          .hardOffsetShadow(
            color = tokens.shadow,
            cornerRadius = 20.dp,
            offsetX = 0.dp,
            offsetY = 4.dp,
          )
          .clip(RoundedCornerShape(20.dp))
          .background(tokens.surf)
          .border(2.dp, tokens.lineStrong, RoundedCornerShape(20.dp))
          .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Paused", style = TrailheadType.postcardHeadline, color = tokens.ink)
      Text("The trail waits.", style = TrailheadType.handNote, color = tokens.handInk)
      TrailheadButton(
        text = "Resume",
        onClick = onResume,
        testTag = "ride_resume_button",
      )
      TrailheadButton(
        text = "Quit ride",
        onClick = onQuit,
        variant = TrailheadButtonVariant.GHOST,
        testTag = "ride_quit_button",
      )
    }
  }
}

@Composable
private fun RideProgressBar(
  progress: Float,
  checkpointFractions: DoubleArray,
  modifier: Modifier = Modifier,
) {
  val fill = TailColors.tokens.clay
  Canvas(modifier = modifier) {
    val cy = size.height * 0.5f
    drawLine(
      color = TrailheadInvariant.progressTrack,
      start = Offset(0f, cy),
      end = Offset(size.width, cy),
      strokeWidth = size.height,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = fill,
      start = Offset(0f, cy),
      end = Offset(size.width * progress, cy),
      strokeWidth = size.height,
      cap = StrokeCap.Round,
    )
    for (frac in checkpointFractions) {
      val x = size.width * frac.toFloat()
      drawLine(
        color = TrailheadInvariant.progressTick,
        start = Offset(x, 0f),
        end = Offset(x, size.height),
        strokeWidth = 1.5.dp.toPx(),
      )
    }
  }
}

@Composable
private fun RideHudCircleButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  Box(
    modifier =
      modifier
        .size(48.dp)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          enabled = enabled,
          role = androidx.compose.ui.semantics.Role.Button,
          onClickLabel = contentDescription,
          onClick = onClick,
        )
        .testTag(testTag)
        .semantics { this.contentDescription = contentDescription },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(44.dp)
          .hardOffsetShadow(
            color = TrailheadInvariant.signShadow,
            cornerRadius = 999.dp,
            offsetX = 2.dp,
            offsetY = 3.dp,
          )
          .clip(CircleShape)
          .background(
            if (enabled) {
              TrailheadInvariant.signSurface
            } else {
              TrailheadInvariant.signSurface.copy(alpha = 0.55f)
            },
          )
          .border(
            2.dp,
            if (enabled) {
              TrailheadInvariant.signInk
            } else {
              TrailheadInvariant.signInk.copy(alpha = 0.4f)
            },
            CircleShape,
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint =
          if (enabled) {
            TrailheadInvariant.signInk
          } else {
            TrailheadInvariant.signInk.copy(alpha = 0.35f)
          },
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

private fun DrawScope.drawParallaxLayers(
  cache: CourseRenderCache,
  cameraX: Float,
  showStars: Boolean,
  starColor: Color,
  cloudColor: Color,
  hillColor: Color,
) {
  // Layer 1: Stars (0.6x), dusk only
  if (showStars) {
    val starShift = (cameraX * MotionTokens.ParallaxSpeedRatios[2]) % size.width
    for (i in cache.starXNorm.indices) {
      var sx = cache.starXNorm[i] * size.width - starShift
      if (sx < 0f) sx += size.width
      val sy = cache.starYNorm[i] * size.height
      drawCircle(
        color = starColor.copy(alpha = 0.55f),
        radius = cache.starRadius[i],
        center = Offset(sx, sy),
      )
    }
  }

  // Layer 2: Soft clouds (0.4x)
  val cloudShift = (cameraX * MotionTokens.ParallaxSpeedRatios[1]) % (size.width + 200f)
  for (i in 0..3) {
    var cx = (i * size.width * 0.35f) - cloudShift
    if (cx < -160f) cx += size.width + 200f
    val cy = size.height * (0.22f + (i % 2) * 0.09f)
    drawCircle(color = cloudColor, radius = 48f, center = Offset(cx, cy))
    drawCircle(color = cloudColor, radius = 36f, center = Offset(cx + 38f, cy + 6f))
  }

  // Layer 3: Distant hills (0.2x)
  val hillShift = (cameraX * MotionTokens.ParallaxSpeedRatios[0]) % (size.width * 0.5f)
  for (i in cache.hillXNorm.indices) {
    val hx = cache.hillXNorm[i] * size.width * 1.4f - hillShift
    val hy = cache.hillYNorm[i] * size.height
    drawCircle(color = hillColor, radius = 150f, center = Offset(hx, hy + 110f))
  }
}

private fun DrawScope.drawBird(position: Offset, color: Color) {
  val wing = 5.dp.toPx()
  val path =
    Path().apply {
      moveTo(position.x, position.y)
      quadraticTo(position.x + wing * 0.5f, position.y - wing * 0.6f, position.x + wing, position.y)
      moveTo(position.x + wing, position.y)
      quadraticTo(position.x + wing * 1.5f, position.y - wing * 0.6f, position.x + wing * 2f, position.y)
    }
  drawPath(
    path,
    color = color.copy(alpha = 0.65f),
    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
  )
}

private fun formatHudPrice(price: Double): String =
  when {
    price >= 1000.0 -> String.format(Locale.US, "$%,.0f", price)
    price >= 1.0 -> String.format(Locale.US, "$%.2f", price)
    else -> String.format(Locale.US, "$%.4f", price)
  }
