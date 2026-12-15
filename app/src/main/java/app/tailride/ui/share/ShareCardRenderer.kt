package app.tailride.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.tailride.core.RideResult
import app.tailride.core.RideVerdict
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ShareCardRenderer {

  private const val WIDTH = 1080
  private const val HEIGHT = 1350
  private const val FOOTER_HEIGHT = 136f

  suspend fun renderAndShare(context: Context, result: RideResult) {
    val uri = renderToUri(context, result)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(
          Intent.EXTRA_TEXT,
          "I rode ${result.asset.name} (${result.asset.symbol}) on Tailride — ${result.verdict.title} (${result.survivalPct}% survived).",
        )
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    val chooser =
      Intent.createChooser(intent, "Share ride report").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(chooser)
  }

  suspend fun renderToUri(context: Context, result: RideResult): Uri =
    withContext(Dispatchers.IO) {
      val bitmap = renderBitmap(context, result)
      val sharesDir = File(context.cacheDir, "shares").apply { mkdirs() }
      val safeId = result.rideId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
      val outFile = File(sharesDir, "tailride_$safeId.png")
      FileOutputStream(outFile).use { stream ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
      }
      bitmap.recycle()
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

  fun renderBitmap(context: Context, result: RideResult): Bitmap {
    val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val (bgColor, accentColor) = verdictColors(result.verdict)
    val moonNight = 0xFF0D1217.toInt()
    val moonLight = 0xFFFFFFFF.toInt()
    val starDust3 = 0xFF8EA3BE.toInt()
    val starDust7 = 0xFF384A61.toInt()
    val starDust9 = 0xFF1B232D.toInt()
    val brightGreen = 0xFFA6EF5F.toInt()
    val tongue = 0xFFFF7761.toInt()

    val baseTypeface =
      ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.DEFAULT
    val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
    val semiBoldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

    // 1. Full-bleed verdict background
    canvas.drawColor(bgColor)

    val titlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = moonLight
        typeface = boldTypeface
        textSize = 68f
      }
    val subtitlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = starDust3
        typeface = baseTypeface
        textSize = 34f
      }
    val bodyPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = moonLight
        typeface = baseTypeface
        textSize = 32f
      }
    val labelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = starDust3
        typeface = semiBoldTypeface
        textSize = 28f
      }

    // Header: Asset name + date
    val dateLabel =
      result.snapshotDateLabel
        ?: SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(result.completedAtMs))
    canvas.drawText("TAILRIDE · ${result.asset.symbol} · ${result.range.label}", 72f, 108f, labelPaint)
    canvas.drawText(dateLabel, 72f, 154f, subtitlePaint)
    canvas.drawText(result.asset.name.take(26), 72f, 236f, titlePaint)

    // Verdict title + summary
    val verdictPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        typeface = boldTypeface
        textSize = 54f
      }
    canvas.drawText(result.verdict.title, 72f, 324f, verdictPaint)
    drawWrappedText(canvas, result.verdict.summary, 72f, 380f, WIDTH - 144f, bodyPaint, 42f)

    // Survival ring
    val ringCx = WIDTH / 2f
    val ringCy = 610f
    val ringR = 135f
    val ringRect = RectF(ringCx - ringR, ringCy - ringR, ringCx + ringR, ringCy + ringR)
    val trackPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 24f
        color = starDust7
      }
    val arcPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 24f
        strokeCap = Paint.Cap.ROUND
        color = accentColor
      }
    canvas.drawOval(ringRect, trackPaint)
    canvas.drawArc(ringRect, -90f, 360f * (result.survivalPct / 100f), false, arcPaint)

    val ringValuePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = moonLight
        typeface = boldTypeface
        textSize = 72f
        textAlign = Paint.Align.CENTER
        fontFeatureSettings = "tnum"
      }
    val ringSubPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = starDust3
        typeface = baseTypeface
        textSize = 26f
        textAlign = Paint.Align.CENTER
      }
    canvas.drawText("${result.survivalPct}%", ringCx, ringCy + 20f, ringValuePaint)
    canvas.drawText("survived", ringCx, ringCy + 58f, ringSubPaint)

    // Three Stat boxes
    val statTop = 805f
    val statW = (WIDTH - 144f - 32f) / 3f
    val statH = 156f
    val cardPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = starDust9
      }
    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = starDust7
      }
    val statValuePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = moonLight
        typeface = boldTypeface
        textSize = 44f
        fontFeatureSettings = "tnum"
      }

    val stats =
      listOf(
        "Worst drop" to "-${result.maxDropPct.roundToInt()}%",
        "Underwater" to "${result.daysUnderwaterPct.roundToInt()}%",
        "Return" to "${if (result.riddenReturnPct >= 0) "+" else ""}${result.riddenReturnPct.roundToInt()}%",
      )
    stats.forEachIndexed { idx, (lbl, valText) ->
      val left = 72f + idx * (statW + 16f)
      val rect = RectF(left, statTop, left + statW, statTop + statH)
      canvas.drawRoundRect(rect, 24f, 24f, cardPaint)
      canvas.drawRoundRect(rect, 24f, 24f, borderPaint)
      canvas.drawText(lbl, left + 24f, statTop + 52f, labelPaint)
      canvas.drawText(valText, left + 24f, statTop + 116f, statValuePaint)
    }

    // Mini terrain line
    val miniRect = RectF(72f, 992f, WIDTH - 72f, 1144f)
    canvas.drawRoundRect(miniRect, 24f, 24f, cardPaint)
    canvas.drawRoundRect(miniRect, 24f, 24f, borderPaint)
    drawMiniTerrain(canvas, miniRect, result.terrainX, result.terrainY, brightGreen, tongue)

    // Disclaimer line above footer
    val disclaimerPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = starDust3
        typeface = baseTypeface
        textSize = 24f
      }
    canvas.drawText(
      "Not financial advice. Past rides do not predict future prices.",
      72f,
      HEIGHT - FOOTER_HEIGHT - 26f,
      disclaimerPaint,
    )

    // Solid Moon Night bottom bar with unmodified CoinGecko logo + attribution text
    val footerPaint = Paint().apply { color = moonNight }
    canvas.drawRect(0f, HEIGHT - FOOTER_HEIGHT, WIDTH.toFloat(), HEIGHT.toFloat(), footerPaint)
    canvas.drawLine(
      0f,
      HEIGHT - FOOTER_HEIGHT,
      WIDTH.toFloat(),
      HEIGHT - FOOTER_HEIGHT,
      borderPaint,
    )

    val logoDrawable = ContextCompat.getDrawable(context, R.drawable.cg_logo)
    if (logoDrawable != null) {
      val logoSize = 56
      val lx = 72
      val ly = (HEIGHT - FOOTER_HEIGHT / 2f - logoSize / 2f).roundToInt()
      logoDrawable.setBounds(lx, ly, lx + logoSize, ly + logoSize)
      logoDrawable.draw(canvas)
    }

    var attributionX = 148f
    if (result.onchainDataPresent) {
      val gtDrawable = ContextCompat.getDrawable(context, R.drawable.gt_logo)
      if (gtDrawable != null) {
        val logoSize = 56
        val gx = 72 + logoSize + 16
        val gy = (HEIGHT - FOOTER_HEIGHT / 2f - logoSize / 2f).roundToInt()
        gtDrawable.setBounds(gx, gy, gx + logoSize, gy + logoSize)
        gtDrawable.draw(canvas)
        attributionX = (gx + logoSize + 20).toFloat()
      }
    }

    val attrPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = starDust3
        typeface = baseTypeface
        textSize = 30f
      }
    canvas.drawText(
      if (result.onchainDataPresent) "CoinGecko · GeckoTerminal" else "Powered by CoinGecko API",
      attributionX,
      HEIGHT - FOOTER_HEIGHT / 2f + 11f,
      attrPaint,
    )

    return bitmap
  }

  private fun drawMiniTerrain(
    canvas: Canvas,
    rect: RectF,
    xs: FloatArray,
    ys: FloatArray,
    brightGreen: Int,
    tongue: Int,
  ) {
    if (xs.size < 2 || ys.size < 2) return
    val padX = 28f
    val padY = 24f
    val w = rect.width() - padX * 2f
    val h = rect.height() - padY * 2f
    val maxX = max(1f, xs.last())
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (v in ys) {
      if (v < minY) minY = v
      if (v > maxY) maxY = v
    }
    val spanY = max(1f, maxY - minY)

    val linePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
      }

    for (i in 1 until xs.size) {
      val x0 = rect.left + padX + (xs[i - 1] / maxX) * w
      val y0 = rect.top + padY + (1f - (ys[i - 1] - minY) / spanY) * h
      val x1 = rect.left + padX + (xs[i] / maxX) * w
      val y1 = rect.top + padY + (1f - (ys[i] - minY) / spanY) * h
      linePaint.color = if (ys[i] >= ys[i - 1]) brightGreen else tongue
      canvas.drawLine(x0, y0, x1, y1, linePaint)
    }
  }

  private fun drawWrappedText(
    canvas: Canvas,
    text: String,
    x: Float,
    startY: Float,
    maxWidth: Float,
    paint: Paint,
    lineHeight: Float,
  ) {
    val words = text.split(' ')
    var line = ""
    var y = startY
    for (word in words) {
      val candidate = if (line.isEmpty()) word else "$line $word"
      if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
        canvas.drawText(line, x, y, paint)
        line = word
        y += lineHeight
      } else {
        line = candidate
      }
    }
    if (line.isNotEmpty()) {
      canvas.drawText(line, x, y, paint)
    }
  }

  private fun verdictColors(verdict: RideVerdict): Pair<Int, Int> =
    when (verdict) {
      RideVerdict.SMOOTH_CRUISER -> 0xFF19412D.toInt() to 0xFFA6EF5F.toInt()
      RideVerdict.BUMPY -> 0xFF032030.toInt() to 0xFF2FB3FC.toInt()
      RideVerdict.ROLLERCOASTER -> 0xFF272053.toInt() to 0xFFF29FE3.toInt()
      RideVerdict.CLIFF_DIVER -> 0xFF4C0F23.toInt() to 0xFFFF7761.toInt()
      RideVerdict.RUG_SHAPED -> 0xFF530F47.toInt() to 0xFFF29FE3.toInt()
    }
}
