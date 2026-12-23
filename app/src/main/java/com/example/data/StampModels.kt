package com.example.data

import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class CaptureMode {
  PHOTO,
  VIDEO,
}

enum class StampStyle(val storageKey: String, val displayName: String) {
  CLASSIC_DARK("classic_dark", "Classic Dark"),
  MINIMAL_TRANSPARENT("minimal_transparent", "Minimal"),
  FIELD_REPORT("field_report", "Field Banner");

  companion object {
    fun fromKey(key: String?): StampStyle =
      entries.firstOrNull { it.storageKey == key } ?: CLASSIC_DARK
  }
}

enum class FlashOption(val storageKey: String, val label: String) {
  OFF("off", "OFF"),
  AUTO("auto", "AUTO"),
  ON("on", "ON");

  fun next(): FlashOption =
    when (this) {
      OFF -> AUTO
      AUTO -> ON
      ON -> OFF
    }

  companion object {
    fun fromKey(key: String?): FlashOption =
      entries.firstOrNull { it.storageKey == key } ?: OFF
  }
}

data class StampSettings(
  val style: StampStyle = StampStyle.CLASSIC_DARK,
  val customTitle: String = "",
  val customNote: String = "",
  val showMapBadge: Boolean = true,
  val showAddress: Boolean = true,
  val showCoordinates: Boolean = true,
  val showAccuracy: Boolean = true,
  val showAltitude: Boolean = false,
  val flashOption: FlashOption = FlashOption.OFF,
  val useManualDateTime: Boolean = false,
  val manualDateTimeMillis: Long = System.currentTimeMillis(),
) {
  fun effectiveTimestampMillis(liveTimestampMillis: Long): Long =
    if (useManualDateTime) manualDateTimeMillis else liveTimestampMillis
}

enum class LocationFixState {
  PERMISSION_NEEDED,
  GPS_DISABLED,
  ACQUIRING,
  LOCKED,
}

data class GpsSnapshot(
  val fixState: LocationFixState = LocationFixState.ACQUIRING,
  val latitude: Double? = null,
  val longitude: Double? = null,
  val altitudeMeters: Double? = null,
  val accuracyMeters: Float? = null,
  val addressLine: String? = null,
  val streetTitle: String? = null,
  val cityRegion: String? = null,
  val isGeocoding: Boolean = false,
  val timestampMillis: Long = System.currentTimeMillis(),
) {
  val hasCoordinates: Boolean
    get() = latitude != null && longitude != null

  val isHighAccuracy: Boolean
    get() = (accuracyMeters ?: Float.MAX_VALUE) <= 15f
}

data class CapturedPhoto(
  val id: Long,
  val uri: Uri,
  val displayName: String,
  val dateAddedMillis: Long,
  val isVideo: Boolean = false,
  val durationMillis: Long = 0L,
)

object StampFormatters {
  fun formatTimestamp(millis: Long, includeSeconds: Boolean = true): String {
    val pattern = if (includeSeconds) "dd MMM yyyy, hh:mm:ss a z" else "dd MMM yyyy, hh:mm a z"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
  }

  fun formatDateShort(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault()).format(Date(millis))

  fun formatCoordinates(latitude: Double?, longitude: Double?): String {
    if (latitude == null || longitude == null) {
      return "Lat: — , Long: —"
    }
    val latDir = if (latitude >= 0) "N" else "S"
    val lonDir = if (longitude >= 0) "E" else "W"
    val latStr = String.format(Locale.US, "%.4f° %s", abs(latitude), latDir)
    val lonStr = String.format(Locale.US, "%.4f° %s", abs(longitude), lonDir)
    return "Lat: $latStr, Long: $lonStr"
  }

  fun formatLatOnly(latitude: Double): String {
    val dir = if (latitude >= 0) "N" else "S"
    return String.format(Locale.US, "%.5f° %s", abs(latitude), dir)
  }

  fun formatLonOnly(longitude: Double): String {
    val dir = if (longitude >= 0) "E" else "W"
    return String.format(Locale.US, "%.5f° %s", abs(longitude), dir)
  }

  fun formatAccuracy(accuracyMeters: Float?): String =
    if (accuracyMeters != null) "±${accuracyMeters.toInt().coerceAtLeast(1)} m" else "±— m"

  fun formatAltitude(altitudeMeters: Double?): String =
    if (altitudeMeters != null) "${altitudeMeters.toInt()} m elev" else "— m"

  fun formatRecordingDuration(elapsedMillis: Long): String {
    val totalSeconds = (elapsedMillis / 1_000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
      String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
  }
}
