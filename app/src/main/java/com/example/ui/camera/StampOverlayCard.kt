package com.example.ui.camera

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GpsSnapshot
import com.example.data.LocationFixState
import com.example.data.StampFormatters
import com.example.data.StampSettings
import com.example.data.StampStyle
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SurveyAmber
import com.example.util.MiniMapCanvasPainter

@Composable
fun MiniMapBadge(
  snapshot: GpsSnapshot,
  size: Dp,
  cornerRadius: Dp,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape(cornerRadius))
  ) {
    val radiusPx = cornerRadius.toPx()
    drawIntoCanvas { canvas ->
      MiniMapCanvasPainter.draw(
        canvas = canvas.nativeCanvas,
        bounds = RectF(0f, 0f, this.size.width, this.size.height),
        cornerRadius = radiusPx,
        latitude = snapshot.latitude,
        longitude = snapshot.longitude,
        hasLock = snapshot.hasCoordinates,
        isHighAccuracy = snapshot.isHighAccuracy,
      )
    }
  }
}

@Composable
fun LiveStampOverlay(
  snapshot: GpsSnapshot,
  settings: StampSettings,
  modifier: Modifier = Modifier,
) {
  when (settings.style) {
    StampStyle.CLASSIC_DARK -> ClassicDarkStampCard(snapshot, settings, modifier)
    StampStyle.MINIMAL_TRANSPARENT -> MinimalStampOverlay(snapshot, settings, modifier)
    StampStyle.FIELD_REPORT -> FieldBannerStampCard(snapshot, settings, modifier)
  }
}

@Composable
private fun resolveDisplayAddress(snapshot: GpsSnapshot): String {
  return when {
    !snapshot.addressLine.isNullOrBlank() -> snapshot.addressLine
    snapshot.fixState == LocationFixState.PERMISSION_NEEDED -> stringResource(R.string.gps_permission_needed)
    snapshot.fixState == LocationFixState.GPS_DISABLED -> stringResource(R.string.gps_disabled)
    snapshot.isGeocoding -> stringResource(R.string.gps_searching_address)
    snapshot.hasCoordinates -> stringResource(R.string.gps_address_unavailable)
    else -> stringResource(R.string.gps_acquiring)
  }
}

@Composable
private fun buildMetaLine(snapshot: GpsSnapshot, settings: StampSettings): String? {
  val parts = mutableListOf<String>()
  if (settings.showAccuracy && snapshot.accuracyMeters != null) {
    parts.add(StampFormatters.formatAccuracy(snapshot.accuracyMeters))
  }
  if (settings.showAltitude && snapshot.altitudeMeters != null) {
    parts.add(StampFormatters.formatAltitude(snapshot.altitudeMeters))
  }
  return parts.joinToString("  •  ").takeIf { it.isNotEmpty() }
}

@Composable
private fun ClassicDarkStampCard(
  snapshot: GpsSnapshot,
  settings: StampSettings,
  modifier: Modifier = Modifier,
) {
  val address = resolveDisplayAddress(snapshot)
  val metaLine = buildMetaLine(snapshot, settings)
  val customTitle = settings.customTitle.trim()
  val customNote = settings.customNote.trim()

  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(MaterialTheme.colorScheme.background.copy(alpha = 0.78f))
      .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
      .padding(12.dp)
      .testTag("live_stamp_card"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (settings.showMapBadge) {
      MiniMapBadge(
        snapshot = snapshot,
        size = 76.dp,
        cornerRadius = 10.dp,
      )
      Spacer(modifier = Modifier.width(12.dp))
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      if (customTitle.isNotEmpty()) {
        Text(
          text = customTitle.uppercase(),
          fontFamily = PlusJakartaSans,
          fontWeight = FontWeight.Bold,
          fontSize = 10.sp,
          letterSpacing = 0.8.sp,
          color = SurveyAmber,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (settings.showAddress) {
        Text(
          text = address,
          fontFamily = PlusJakartaSans,
          fontWeight = FontWeight.Bold,
          fontSize = 12.5.sp,
          lineHeight = 16.sp,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (settings.showCoordinates) {
        Text(
          text = StampFormatters.formatCoordinates(snapshot.latitude, snapshot.longitude),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      val displayTime = settings.effectiveTimestampMillis(snapshot.timestampMillis)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = StampFormatters.formatTimestamp(displayTime),
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
          ),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (settings.useManualDateTime) {
          Text(
            text = stringResource(R.string.manual_badge),
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 8.5.sp,
            ),
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(SurveyAmber)
              .padding(horizontal = 4.dp, vertical = 1.dp),
          )
        }
      }

      if (customNote.isNotEmpty()) {
        Text(
          text = customNote,
          fontFamily = PlusJakartaSans,
          fontSize = 11.sp,
          color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (metaLine != null) {
        Text(
          text = metaLine,
          style = MaterialTheme.typography.labelSmall,
          color = if (snapshot.isHighAccuracy) SignalEmerald else SurveyAmber,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun MinimalStampOverlay(
  snapshot: GpsSnapshot,
  settings: StampSettings,
  modifier: Modifier = Modifier,
) {
  val address = resolveDisplayAddress(snapshot)
  val metaLine = buildMetaLine(snapshot, settings)
  val customTitle = settings.customTitle.trim()
  val customNote = settings.customNote.trim()
  val textShadow = Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 2f), blurRadius = 8f)

  Box(
    modifier = modifier
      .fillMaxWidth()
      .background(
        Brush.verticalGradient(
          colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
        )
      )
      .padding(horizontal = 18.dp, vertical = 14.dp)
      .testTag("live_stamp_card"),
  ) {
    Row(
      modifier = Modifier.height(IntrinsicSize.Min),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .width(3.5.dp)
          .fillMaxHeight()
          .padding(vertical = 2.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(SurveyAmber)
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (customTitle.isNotEmpty()) {
          Text(
            text = customTitle.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
              color = SurveyAmber,
              fontFamily = PlusJakartaSans,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.8.sp,
              shadow = textShadow,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (settings.showAddress) {
          Text(
            text = address,
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        val coordLine = listOfNotNull(
          if (settings.showCoordinates) StampFormatters.formatCoordinates(snapshot.latitude, snapshot.longitude) else null,
          metaLine,
        ).joinToString("  •  ")
        if (coordLine.isNotEmpty()) {
          Text(
            text = coordLine,
            style = MaterialTheme.typography.labelMedium.copy(
              color = Color.White.copy(alpha = 0.94f),
              shadow = textShadow,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        val displayTime = settings.effectiveTimestampMillis(snapshot.timestampMillis)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = StampFormatters.formatTimestamp(displayTime),
            style = MaterialTheme.typography.labelSmall.copy(
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 11.sp,
              shadow = textShadow,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (settings.useManualDateTime) {
            Text(
              text = stringResource(R.string.manual_badge),
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
              ),
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(SurveyAmber)
                .padding(horizontal = 4.dp, vertical = 1.dp),
            )
          }
        }
        if (customNote.isNotEmpty()) {
          Text(
            text = customNote,
            fontFamily = PlusJakartaSans,
            fontSize = 11.5.sp,
            color = Color.White.copy(alpha = 0.90f),
            style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun FieldBannerStampCard(
  snapshot: GpsSnapshot,
  settings: StampSettings,
  modifier: Modifier = Modifier,
) {
  val address = resolveDisplayAddress(snapshot)
  val metaLine = buildMetaLine(snapshot, settings)
  val customTitle = settings.customTitle.trim()
  val customNote = settings.customNote.trim()

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("live_stamp_card"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(SurveyAmber)
        .padding(horizontal = 14.dp, vertical = 5.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = customTitle.ifEmpty { "GEOSTAMP FIELD RECORD" }.uppercase(),
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        letterSpacing = 0.9.sp,
        color = MaterialTheme.colorScheme.onPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "GPS VERIFIED",
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 9.5.sp,
        color = MaterialTheme.colorScheme.onPrimary,
      )
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.90f))
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (settings.showMapBadge) {
        MiniMapBadge(
          snapshot = snapshot,
          size = 72.dp,
          cornerRadius = 8.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        if (settings.showAddress) {
          Text(
            text = address,
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        val line = listOfNotNull(
          if (settings.showCoordinates) StampFormatters.formatCoordinates(snapshot.latitude, snapshot.longitude) else null,
          metaLine,
        ).joinToString("  •  ")
        if (line.isNotEmpty()) {
          Text(
            text = line,
            style = MaterialTheme.typography.labelMedium,
            color = SurveyAmber,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        val displayTime = settings.effectiveTimestampMillis(snapshot.timestampMillis)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = StampFormatters.formatTimestamp(displayTime),
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 10.5.sp,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (settings.useManualDateTime) {
            Text(
              text = stringResource(R.string.manual_badge),
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
              ),
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(SurveyAmber)
                .padding(horizontal = 4.dp, vertical = 1.dp),
            )
          }
        }
        if (customNote.isNotEmpty()) {
          Text(
            text = customNote,
            fontFamily = PlusJakartaSans,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
