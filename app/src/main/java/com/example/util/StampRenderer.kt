package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.GpsSnapshot
import com.example.data.StampFormatters
import com.example.data.StampSettings
import com.example.data.StampStyle
import kotlin.math.abs
import kotlin.math.min

object MiniMapCanvasPainter {

  fun draw(
    canvas: Canvas,
    bounds: RectF,
    cornerRadius: Float,
    latitude: Double?,
    longitude: Double?,
    hasLock: Boolean,
    isHighAccuracy: Boolean,
    accentColor: Int = Color.parseColor("#F5A623"),
    lockColor: Int = Color.parseColor("#2ECC71"),
  ) {
    val w = bounds.width()
    val h = bounds.height()
    if (w <= 2f || h <= 2f) return

    val clipPath = Path().apply {
      addRoundRect(bounds, cornerRadius, cornerRadius, Path.Direction.CW)
    }

    canvas.save()
    canvas.clipPath(clipPath)

    // Base dark cartographic terrain fill
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        bounds.left,
        bounds.top,
        bounds.right,
        bounds.bottom,
        Color.parseColor("#18212B"),
        Color.parseColor("#0F151D"),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawRect(bounds, bgPaint)

    // Deterministic subtle map offset derived from coordinates
    val seedLat = latitude ?: 18.5204
    val seedLon = longitude ?: 73.8567
    val fracX = ((abs(seedLon * 1000.0) % 1.0)).toFloat()
    val fracY = ((abs(seedLat * 1000.0) % 1.0)).toFloat()

    // Subtle green park blocks
    val parkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1C3128")
      style = Paint.Style.FILL
    }
    val parkShiftX = (fracX - 0.5f) * w * 0.28f
    val parkShiftY = (fracY - 0.5f) * h * 0.28f
    canvas.drawRoundRect(
      RectF(
        bounds.left + w * 0.08f + parkShiftX,
        bounds.top + h * 0.14f + parkShiftY,
        bounds.left + w * 0.38f + parkShiftX,
        bounds.top + h * 0.42f + parkShiftY,
      ),
      w * 0.06f,
      w * 0.06f,
      parkPaint,
    )
    canvas.drawRoundRect(
      RectF(
        bounds.left + w * 0.62f - parkShiftX * 0.6f,
        bounds.top + h * 0.58f - parkShiftY * 0.6f,
        bounds.left + w * 0.94f - parkShiftX * 0.6f,
        bounds.top + h * 0.88f - parkShiftY * 0.6f,
      ),
      w * 0.06f,
      w * 0.06f,
      parkPaint,
    )

    // Secondary street grid
    val minorRoadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#2A3644")
      strokeWidth = (min(w, h) * 0.022f).coerceAtLeast(1f)
      style = Paint.Style.STROKE
    }
    val step = min(w, h) / 4.2f
    val ox = fracX * step
    val oy = fracY * step
    var x = bounds.left - step + ox
    while (x < bounds.right + step) {
      canvas.drawLine(x, bounds.top, x, bounds.bottom, minorRoadPaint)
      x += step
    }
    var y = bounds.top - step + oy
    while (y < bounds.bottom + step) {
      canvas.drawLine(bounds.left, y, bounds.right, y, minorRoadPaint)
      y += step
    }

    // Major arterial diagonal road
    val majorRoadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#3D4E61")
      strokeWidth = (min(w, h) * 0.055f).coerceAtLeast(2f)
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
    }
    canvas.drawLine(
      bounds.left - w * 0.1f,
      bounds.top + h * (0.28f + fracY * 0.18f),
      bounds.right + w * 0.1f,
      bounds.top + h * (0.72f - fracY * 0.14f),
      majorRoadPaint,
    )
    canvas.drawLine(
      bounds.left + w * (0.30f + fracX * 0.25f),
      bounds.top - h * 0.1f,
      bounds.left + w * (0.68f - fracX * 0.18f),
      bounds.bottom + h * 0.1f,
      majorRoadPaint,
    )

    val cx = bounds.centerX()
    val cy = bounds.centerY()
    val pinColor = if (hasLock && isHighAccuracy) lockColor else accentColor

    // Radar / accuracy halo rings
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = pinColor
      alpha = 46
      style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, min(w, h) * 0.26f, haloPaint)

    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = pinColor
      alpha = 140
      strokeWidth = (min(w, h) * 0.018f).coerceAtLeast(1f)
      style = Paint.Style.STROKE
    }
    canvas.drawCircle(cx, cy, min(w, h) * 0.26f, ringPaint)

    // Classic teardrop GPS pin anchored slightly above center
    val pinRadius = min(w, h) * 0.145f
    val tipY = cy + pinRadius * 0.45f
    val headCenterY = tipY - pinRadius * 1.95f
    val pinPath = Path().apply {
      moveTo(cx, tipY)
      cubicTo(
        cx - pinRadius * 1.35f,
        tipY - pinRadius * 0.85f,
        cx - pinRadius * 1.25f,
        headCenterY - pinRadius * 1.05f,
        cx,
        headCenterY - pinRadius * 1.05f,
      )
      cubicTo(
        cx + pinRadius * 1.25f,
        headCenterY - pinRadius * 1.05f,
        cx + pinRadius * 1.35f,
        tipY - pinRadius * 0.85f,
        cx,
        tipY,
      )
      close()
    }
    val pinShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(120, 0, 0, 0)
      style = Paint.Style.FILL
    }
    canvas.drawOval(
      RectF(
        cx - pinRadius * 0.55f,
        tipY - pinRadius * 0.15f,
        cx + pinRadius * 0.55f,
        tipY + pinRadius * 0.20f,
      ),
      pinShadow,
    )
    val pinFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = pinColor
      style = Paint.Style.FILL
    }
    canvas.drawPath(pinPath, pinFill)

    val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0F151D")
      style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, headCenterY, pinRadius * 0.42f, holePaint)

    // North compass chip in top-right corner
    val northPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#DCE3EC")
      textSize = (min(w, h) * 0.135f).coerceAtLeast(8f)
      textAlign = Paint.Align.RIGHT
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    canvas.drawText(
      "N",
      bounds.right - w * 0.08f,
      bounds.top + h * 0.18f,
      northPaint,
    )

    canvas.restore()

    // Crisp outer border
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(115, 255, 255, 255)
      strokeWidth = (min(w, h) * 0.02f).coerceAtLeast(1f)
      style = Paint.Style.STROKE
    }
    canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, borderPaint)
  }
}

class StampRenderer(private val context: Context) {

  private val sansRegular: Typeface by lazy {
    ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF
  }
  private val sansBold: Typeface by lazy {
    Typeface.create(sansRegular, Typeface.BOLD)
  }
  private val monoRegular: Typeface by lazy {
    ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
  }
  private val monoMedium: Typeface by lazy {
    Typeface.create(monoRegular, Typeface.BOLD)
  }

  fun rotateAndMirror(source: Bitmap, rotationDegrees: Int, mirrorHorizontally: Boolean): Bitmap {
    if (rotationDegrees == 0 && !mirrorHorizontally) {
      return if (source.isMutable) source else source.copy(Bitmap.Config.ARGB_8888, true)
    }
    val matrix = Matrix().apply {
      if (rotationDegrees != 0) {
        postRotate(rotationDegrees.toFloat())
      }
      if (mirrorHorizontally) {
        postScale(-1f, 1f)
      }
    }
    val transformed =
      Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    return if (transformed.isMutable) transformed else transformed.copy(Bitmap.Config.ARGB_8888, true)
  }

  fun burnStamp(
    baseBitmap: Bitmap,
    snapshot: GpsSnapshot,
    settings: StampSettings,
    captureTimestampMillis: Long,
  ): Bitmap {
    val output =
      if (baseBitmap.isMutable && baseBitmap.config == Bitmap.Config.ARGB_8888) {
        baseBitmap
      } else {
        baseBitmap.copy(Bitmap.Config.ARGB_8888, true)
      }
    val canvas = Canvas(output)
    val w = output.width.toFloat()
    val h = output.height.toFloat()
    val unit = min(w, h)

    when (settings.style) {
      StampStyle.CLASSIC_DARK -> drawClassicDark(canvas, w, h, unit, snapshot, settings, captureTimestampMillis)
      StampStyle.MINIMAL_TRANSPARENT -> drawMinimalTransparent(canvas, w, h, unit, snapshot, settings, captureTimestampMillis)
      StampStyle.FIELD_REPORT -> drawFieldBanner(canvas, w, h, unit, snapshot, settings, captureTimestampMillis)
    }
    return output
  }

  private fun buildLines(
    snapshot: GpsSnapshot,
    settings: StampSettings,
    timestampMillis: Long,
  ): StampContent {
    val address =
      snapshot.addressLine?.takeIf { it.isNotBlank() }
        ?: if (snapshot.hasCoordinates) {
          "GPS Fix Recorded (Address offline)"
        } else {
          "Location unavailable"
        }

    val metaParts = mutableListOf<String>()
    if (settings.showAccuracy && snapshot.accuracyMeters != null) {
      metaParts.add(StampFormatters.formatAccuracy(snapshot.accuracyMeters))
    }
    if (settings.showAltitude && snapshot.altitudeMeters != null) {
      metaParts.add(StampFormatters.formatAltitude(snapshot.altitudeMeters))
    }

    return StampContent(
      customTitle = settings.customTitle.trim().takeIf { it.isNotEmpty() },
      customNote = settings.customNote.trim().takeIf { it.isNotEmpty() },
      addressLine = if (settings.showAddress) address else null,
      coordinatesLine = if (settings.showCoordinates) StampFormatters.formatCoordinates(snapshot.latitude, snapshot.longitude) else null,
      timestampLine = StampFormatters.formatTimestamp(timestampMillis),
      metaLine = metaParts.joinToString("  •  ").takeIf { it.isNotEmpty() },
    )
  }

  private fun drawClassicDark(
    canvas: Canvas,
    w: Float,
    h: Float,
    unit: Float,
    snapshot: GpsSnapshot,
    settings: StampSettings,
    timestampMillis: Long,
  ) {
    val content = buildLines(snapshot, settings, timestampMillis)
    val outerMargin = unit * 0.036f
    val pad = unit * 0.028f
    val cardWidth = w - outerMargin * 2f
    val mapSize = if (settings.showMapBadge) (unit * 0.195f) else 0f
    val mapGap = if (settings.showMapBadge) unit * 0.028f else 0f
    val textWidth = (cardWidth - pad * 2f - mapSize - mapGap).coerceAtLeast(unit * 0.3f).toInt()

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = sansBold
      color = Color.parseColor("#F5A623")
      textSize = unit * 0.030f
      letterSpacing = 0.06f
    }
    val addressPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = sansBold
      color = Color.parseColor("#F4F6F8")
      textSize = unit * 0.033f
    }
    val coordPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = monoMedium
      color = Color.parseColor("#E3E8EF")
      textSize = unit * 0.025f
    }
    val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = monoRegular
      color = Color.parseColor("#B8C2CE")
      textSize = unit * 0.024f
    }
    val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = sansRegular
      color = Color.parseColor("#DCE3EC")
      textSize = unit * 0.025f
    }
    val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = monoMedium
      color = Color.parseColor("#2ECC71")
      textSize = unit * 0.021f
    }

    val blocks = mutableListOf<Pair<StaticLayout, Float>>()
    content.customTitle?.let {
      blocks.add(makeLayout(it.uppercase(), titlePaint, textWidth, 1) to unit * 0.008f)
    }
    content.addressLine?.let {
      blocks.add(makeLayout(it, addressPaint, textWidth, 2) to unit * 0.010f)
    }
    content.coordinatesLine?.let {
      blocks.add(makeLayout(it, coordPaint, textWidth, 1) to unit * 0.006f)
    }
    blocks.add(makeLayout(content.timestampLine, timePaint, textWidth, 1) to unit * 0.006f)
    content.customNote?.let {
      blocks.add(makeLayout(it, notePaint, textWidth, 2) to unit * 0.006f)
    }
    content.metaLine?.let {
      blocks.add(makeLayout(it, metaPaint, textWidth, 1) to 0f)
    }

    val totalTextHeight = blocks.sumOf { (layout, gap) -> (layout.height + gap).toDouble() }.toFloat()
    val cardHeight = maxOf(totalTextHeight, mapSize) + pad * 2f
    val cardTop = h - outerMargin - cardHeight
    val cardRect = RectF(outerMargin, cardTop, w - outerMargin, h - outerMargin)
    val cardRadius = unit * 0.032f

    // Card background
    val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(198, 11, 13, 16)
      style = Paint.Style.FILL
    }
    canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBg)

    val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(72, 255, 255, 255)
      strokeWidth = (unit * 0.0025f).coerceAtLeast(1.5f)
      style = Paint.Style.STROKE
    }
    canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBorder)

    // Left mini-map thumbnail
    if (settings.showMapBadge) {
      val mapTop = cardRect.centerY() - mapSize / 2f
      val mapRect = RectF(cardRect.left + pad, mapTop, cardRect.left + pad + mapSize, mapTop + mapSize)
      MiniMapCanvasPainter.draw(
        canvas = canvas,
        bounds = mapRect,
        cornerRadius = unit * 0.022f,
        latitude = snapshot.latitude,
        longitude = snapshot.longitude,
        hasLock = snapshot.hasCoordinates,
        isHighAccuracy = snapshot.isHighAccuracy,
      )
    }

    // Text stack
    val textLeft = cardRect.left + pad + mapSize + mapGap
    var yCursor = cardRect.centerY() - totalTextHeight / 2f
    for ((layout, gap) in blocks) {
      canvas.save()
      canvas.translate(textLeft, yCursor)
      layout.draw(canvas)
      canvas.restore()
      yCursor += layout.height + gap
    }
  }

  private fun drawMinimalTransparent(
    canvas: Canvas,
    w: Float,
    h: Float,
    unit: Float,
    snapshot: GpsSnapshot,
    settings: StampSettings,
    timestampMillis: Long,
  ) {
    val content = buildLines(snapshot, settings, timestampMillis)
    val outerMargin = unit * 0.044f
    val barWidth = (unit * 0.009f).coerceAtLeast(3f)
    val barGap = unit * 0.024f
    val textWidth = (w - outerMargin * 2f - barWidth - barGap).toInt().coerceAtLeast(200)

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = sansBold
      color = Color.parseColor("#F5A623")
      textSize = unit * 0.032f
      letterSpacing = 0.06f
      setShadowLayer(unit * 0.01f, 0f, unit * 0.003f, Color.argb(200, 0, 0, 0))
    }
    val addressPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = sansBold
      color = Color.WHITE
      textSize = unit * 0.036f
      setShadowLayer(unit * 0.012f, 0f, unit * 0.003f, Color.argb(220, 0, 0, 0))
    }
    val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = monoMedium
      color = Color.parseColor("#EEF2F6")
      textSize = unit * 0.026f
      setShadowLayer(unit * 0.01f, 0f, unit * 0.003f, Color.argb(210, 0, 0, 0))
    }
    val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = sansRegular
      color = Color.parseColor("#E3E8EF")
      textSize = unit * 0.026f
      setShadowLayer(unit * 0.01f, 0f, unit * 0.003f, Color.argb(200, 0, 0, 0))
    }

    val blocks = mutableListOf<Pair<StaticLayout, Float>>()
    content.customTitle?.let {
      blocks.add(makeLayout(it.uppercase(), titlePaint, textWidth, 1) to unit * 0.008f)
    }
    content.addressLine?.let {
      blocks.add(makeLayout(it, addressPaint, textWidth, 2) to unit * 0.010f)
    }
    val coordMeta = listOfNotNull(content.coordinatesLine, content.metaLine).joinToString("  •  ")
    if (coordMeta.isNotEmpty()) {
      blocks.add(makeLayout(coordMeta, monoPaint, textWidth, 1) to unit * 0.006f)
    }
    blocks.add(makeLayout(content.timestampLine, monoPaint, textWidth, 1) to unit * 0.006f)
    content.customNote?.let {
      blocks.add(makeLayout(it, notePaint, textWidth, 2) to 0f)
    }

    val totalHeight = blocks.sumOf { (layout, gap) -> (layout.height + gap).toDouble() }.toFloat()

    // Subtle bottom gradient scrim for guaranteed legibility
    val scrimTop = h - totalHeight - outerMargin * 3.0f
    val scrimPaint = Paint().apply {
      shader = LinearGradient(
        0f,
        scrimTop,
        0f,
        h,
        Color.TRANSPARENT,
        Color.argb(195, 0, 0, 0),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawRect(0f, scrimTop, w, h, scrimPaint)

    val topY = h - outerMargin - totalHeight
    // Vertical amber accent bar
    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#F5A623")
      style = Paint.Style.FILL
    }
    canvas.drawRoundRect(
      RectF(outerMargin, topY + unit * 0.004f, outerMargin + barWidth, topY + totalHeight - unit * 0.004f),
      barWidth / 2f,
      barWidth / 2f,
      barPaint,
    )

    val textLeft = outerMargin + barWidth + barGap
    var yCursor = topY
    for ((layout, gap) in blocks) {
      canvas.save()
      canvas.translate(textLeft, yCursor)
      layout.draw(canvas)
      canvas.restore()
      yCursor += layout.height + gap
    }
  }

  private fun drawFieldBanner(
    canvas: Canvas,
    w: Float,
    h: Float,
    unit: Float,
    snapshot: GpsSnapshot,
    settings: StampSettings,
    timestampMillis: Long,
  ) {
    val content = buildLines(snapshot, settings, timestampMillis)
    val padH = unit * 0.036f
    val padV = unit * 0.028f
    val mapSize = if (settings.showMapBadge) unit * 0.19f else 0f
    val mapGap = if (settings.showMapBadge) unit * 0.028f else 0f
    val textWidth = (w - padH * 2f - mapSize - mapGap).toInt().coerceAtLeast(200)

    val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = sansBold
      color = Color.parseColor("#0B0D10")
      textSize = unit * 0.026f
      letterSpacing = 0.08f
    }
    val addressPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = sansBold
      color = Color.WHITE
      textSize = unit * 0.032f
    }
    val coordPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = monoMedium
      color = Color.parseColor("#F5A623")
      textSize = unit * 0.025f
    }
    val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = monoRegular
      color = Color.parseColor("#CBD5E1")
      textSize = unit * 0.023f
    }
    val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = sansRegular
      color = Color.parseColor("#DCE3EC")
      textSize = unit * 0.024f
    }

    val blocks = mutableListOf<Pair<StaticLayout, Float>>()
    content.addressLine?.let {
      blocks.add(makeLayout(it, addressPaint, textWidth, 2) to unit * 0.008f)
    }
    content.coordinatesLine?.let {
      val line = if (content.metaLine != null) "$it  •  ${content.metaLine}" else it
      blocks.add(makeLayout(line, coordPaint, textWidth, 1) to unit * 0.006f)
    }
    blocks.add(makeLayout(content.timestampLine, timePaint, textWidth, 1) to unit * 0.005f)
    content.customNote?.let {
      blocks.add(makeLayout(it, notePaint, textWidth, 2) to 0f)
    }

    val bodyTextHeight = blocks.sumOf { (layout, gap) -> (layout.height + gap).toDouble() }.toFloat()
    val bodyHeight = maxOf(bodyTextHeight, mapSize) + padV * 2f
    val headerText = content.customTitle?.uppercase() ?: "GEOSTAMP FIELD RECORD"
    val headerHeight = unit * 0.056f
    val totalHeight = bodyHeight + headerHeight
    val stripTop = h - totalHeight

    // Body dark bar
    val bgPaint = Paint().apply {
      color = Color.argb(232, 11, 13, 16)
      style = Paint.Style.FILL
    }
    canvas.drawRect(0f, stripTop + headerHeight, w, h, bgPaint)

    // Amber top header band
    val headerPaintBg = Paint().apply {
      color = Color.parseColor("#F5A623")
      style = Paint.Style.FILL
    }
    canvas.drawRect(0f, stripTop, w, stripTop + headerHeight, headerPaintBg)

    val headerBaseline = stripTop + headerHeight / 2f - (headerPaint.descent() + headerPaint.ascent()) / 2f
    canvas.drawText(headerText, padH, headerBaseline, headerPaint)

    val brandText = "GPS VERIFIED"
    headerPaint.textAlign = Paint.Align.RIGHT
    canvas.drawText(brandText, w - padH, headerBaseline, headerPaint)

    val bodyTop = stripTop + headerHeight
    if (settings.showMapBadge) {
      val mapTop = bodyTop + (bodyHeight - mapSize) / 2f
      MiniMapCanvasPainter.draw(
        canvas = canvas,
        bounds = RectF(padH, mapTop, padH + mapSize, mapTop + mapSize),
        cornerRadius = unit * 0.016f,
        latitude = snapshot.latitude,
        longitude = snapshot.longitude,
        hasLock = snapshot.hasCoordinates,
        isHighAccuracy = snapshot.isHighAccuracy,
      )
    }

    val textLeft = padH + mapSize + mapGap
    var yCursor = bodyTop + (bodyHeight - bodyTextHeight) / 2f
    for ((layout, gap) in blocks) {
      canvas.save()
      canvas.translate(textLeft, yCursor)
      layout.draw(canvas)
      canvas.restore()
      yCursor += layout.height + gap
    }
  }

  private fun makeLayout(
    text: String,
    paint: TextPaint,
    widthPx: Int,
    maxLines: Int,
  ): StaticLayout {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(false)
        .setMaxLines(maxLines)
        .setEllipsize(android.text.TextUtils.TruncateAt.END)
        .build()
    } else {
      @Suppress("DEPRECATION")
      StaticLayout(text, paint, widthPx, Layout.Alignment.ALIGN_NORMAL, 1.0f, 0.0f, false)
    }
  }

  private data class StampContent(
    val customTitle: String?,
    val customNote: String?,
    val addressLine: String?,
    val coordinatesLine: String?,
    val timestampLine: String,
    val metaLine: String?,
  )
}
