package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.location.Location
import android.net.Uri
import androidx.camera.video.MediaStoreOutputOptions
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CaptureMode
import com.example.data.CapturedPhoto
import com.example.data.GpsSnapshot
import com.example.data.LocationAddressRepository
import com.example.data.LocationFixState
import com.example.data.MediaStoreRepository
import com.example.data.SettingsRepository
import com.example.data.StampSettings
import com.example.data.StampStyle
import com.example.util.StampRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CameraUiState(
  val gpsSnapshot: GpsSnapshot = GpsSnapshot(),
  val settings: StampSettings = StampSettings(),
  val captureMode: CaptureMode = CaptureMode.PHOTO,
  val isFrontCamera: Boolean = false,
  val isCapturing: Boolean = false,
  val isRecording: Boolean = false,
  val recordingDurationMillis: Long = 0L,
  val recentPhotos: List<CapturedPhoto> = emptyList(),
  val hasLocationPermission: Boolean = false,
  val isGpsEnabled: Boolean = true,
) {
  val latestPhoto: CapturedPhoto?
    get() = recentPhotos.firstOrNull()
}

sealed interface CameraEvent {
  data object PhotoSaved : CameraEvent
  data object PhotoSaveFailed : CameraEvent
  data object VideoSaved : CameraEvent
  data object VideoSaveFailed : CameraEvent
  data object AudioPermissionDeniedSilent : CameraEvent
  data object PhotoDeleted : CameraEvent
}

class CameraViewModel(application: Application) : AndroidViewModel(application) {

  private val locationRepo = LocationAddressRepository(application)
  private val settingsRepo = SettingsRepository(application)
  private val mediaRepo = MediaStoreRepository(application)
  val stampRenderer = StampRenderer(application)

  private val _uiState = MutableStateFlow(
    CameraUiState(
      hasLocationPermission = locationRepo.hasLocationPermission(),
      isGpsEnabled = locationRepo.isLocationEnabled(),
    )
  )
  val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

  private val _events = MutableSharedFlow<CameraEvent>()
  val events: SharedFlow<CameraEvent> = _events.asSharedFlow()

  private var locationJob: Job? = null
  private var geocodeJob: Job? = null
  private var lastGeocodedLocation: Location? = null
  private var lastGeocodedMillis: Long = 0L

  init {
    viewModelScope.launch {
      settingsRepo.settingsFlow.collect { settings ->
        _uiState.update { it.copy(settings = settings) }
      }
    }
    startClockTicker()
    refreshLocationStatus()
    refreshCapturedPhotos()
  }

  private fun startClockTicker() {
    viewModelScope.launch {
      while (isActive) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
          state.copy(gpsSnapshot = state.gpsSnapshot.copy(timestampMillis = now))
        }
        delay(1_000L)
      }
    }
  }

  fun refreshLocationStatus() {
    val hasPerm = locationRepo.hasLocationPermission()
    val gpsEnabled = locationRepo.isLocationEnabled()

    _uiState.update { state ->
      val fixState =
        when {
          !hasPerm -> LocationFixState.PERMISSION_NEEDED
          !gpsEnabled -> LocationFixState.GPS_DISABLED
          state.gpsSnapshot.hasCoordinates -> LocationFixState.LOCKED
          else -> LocationFixState.ACQUIRING
        }
      state.copy(
        hasLocationPermission = hasPerm,
        isGpsEnabled = gpsEnabled,
        gpsSnapshot = state.gpsSnapshot.copy(fixState = fixState),
      )
    }

    if (hasPerm && gpsEnabled) {
      if (locationJob?.isActive != true) {
        startLocationUpdates()
      }
    } else {
      locationJob?.cancel()
      locationJob = null
    }
  }

  private fun startLocationUpdates() {
    locationJob?.cancel()
    locationJob =
      viewModelScope.launch {
        locationRepo.observeLocationUpdates().collect { location ->
          _uiState.update { state ->
            state.copy(
              gpsSnapshot = state.gpsSnapshot.copy(
                fixState = LocationFixState.LOCKED,
                latitude = location.latitude,
                longitude = location.longitude,
                altitudeMeters = if (location.hasAltitude()) location.altitude else state.gpsSnapshot.altitudeMeters,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else state.gpsSnapshot.accuracyMeters,
              )
            )
          }
          maybeReverseGeocode(location)
        }
      }
  }

  private fun maybeReverseGeocode(location: Location) {
    val now = System.currentTimeMillis()
    val prev = lastGeocodedLocation
    val movedEnough = prev == null || prev.distanceTo(location) >= 15f
    val waitedEnough = now - lastGeocodedMillis >= 10_000L
    if (!movedEnough && !waitedEnough) return

    lastGeocodedLocation = Location(location)
    lastGeocodedMillis = now

    geocodeJob?.cancel()
    geocodeJob =
      viewModelScope.launch {
        _uiState.update { it.copy(gpsSnapshot = it.gpsSnapshot.copy(isGeocoding = true)) }
        val resolved = locationRepo.reverseGeocode(location.latitude, location.longitude)
        _uiState.update { state ->
          state.copy(
            gpsSnapshot = state.gpsSnapshot.copy(
              addressLine = resolved?.fullAddress ?: state.gpsSnapshot.addressLine,
              streetTitle = resolved?.streetTitle ?: state.gpsSnapshot.streetTitle,
              cityRegion = resolved?.cityRegion ?: state.gpsSnapshot.cityRegion,
              isGeocoding = false,
            )
          )
        }
      }
  }

  fun retryAddressLookup() {
    val snap = _uiState.value.gpsSnapshot
    val lat = snap.latitude ?: return
    val lon = snap.longitude ?: return
    lastGeocodedMillis = 0L
    val loc = Location("retry").apply {
      latitude = lat
      longitude = lon
    }
    maybeReverseGeocode(loc)
  }

  fun refreshCapturedPhotos() {
    viewModelScope.launch {
      val photos = mediaRepo.loadCapturedPhotos()
      _uiState.update { it.copy(recentPhotos = photos) }
    }
  }

  fun setCaptureMode(mode: CaptureMode) {
    if (_uiState.value.isRecording || _uiState.value.isCapturing) return
    _uiState.update { it.copy(captureMode = mode) }
  }

  fun cycleFlash() {
    val next = _uiState.value.settings.flashOption.next()
    viewModelScope.launch { settingsRepo.setFlashOption(next) }
  }

  fun toggleCameraLens() {
    if (_uiState.value.isRecording) return
    _uiState.update { it.copy(isFrontCamera = !it.isFrontCamera) }
  }

  fun setStyle(style: StampStyle) {
    viewModelScope.launch { settingsRepo.setStyle(style) }
  }

  fun setCustomTitle(title: String) {
    viewModelScope.launch { settingsRepo.setCustomTitle(title) }
  }

  fun setCustomNote(note: String) {
    viewModelScope.launch { settingsRepo.setCustomNote(note) }
  }

  fun setShowMapBadge(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.setShowMapBadge(enabled) }
  }

  fun setShowAddress(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.setShowAddress(enabled) }
  }

  fun setShowCoordinates(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.setShowCoordinates(enabled) }
  }

  fun setShowAccuracy(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.setShowAccuracy(enabled) }
  }

  fun setShowAltitude(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.setShowAltitude(enabled) }
  }

  fun setUseManualDateTime(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.setUseManualDateTime(enabled) }
  }

  fun setManualDateTimeMillis(millis: Long) {
    viewModelScope.launch { settingsRepo.setManualDateTimeMillis(millis) }
  }

  fun setCapturing(capturing: Boolean) {
    _uiState.update { it.copy(isCapturing = capturing) }
  }

  fun setRecordingState(recording: Boolean, durationMillis: Long = 0L) {
    _uiState.update {
      it.copy(
        isRecording = recording,
        recordingDurationMillis = durationMillis,
      )
    }
  }

  fun createVideoOutputOptions(): MediaStoreOutputOptions =
    mediaRepo.createVideoOutputOptions(System.currentTimeMillis())

  fun onVideoSaved() {
    viewModelScope.launch {
      _uiState.update { it.copy(isRecording = false, recordingDurationMillis = 0L) }
      refreshCapturedPhotos()
      _events.emit(CameraEvent.VideoSaved)
    }
  }

  fun onVideoSaveFailed() {
    viewModelScope.launch {
      _uiState.update { it.copy(isRecording = false, recordingDurationMillis = 0L) }
      _events.emit(CameraEvent.VideoSaveFailed)
    }
  }

  fun onAudioPermissionDeniedSilent() {
    viewModelScope.launch {
      _events.emit(CameraEvent.AudioPermissionDeniedSilent)
    }
  }

  fun processAndSaveCapture(
    rawBitmap: Bitmap,
    rotationDegrees: Int,
    mirrorHorizontally: Boolean,
  ) {
    val snapshot = _uiState.value.gpsSnapshot
    val settings = _uiState.value.settings
    val fileTimestamp = System.currentTimeMillis()
    val stampTimestamp = settings.effectiveTimestampMillis(fileTimestamp)

    viewModelScope.launch {
      _uiState.update { it.copy(isCapturing = true) }
      val savedPhoto =
        withContext(Dispatchers.Default) {
          val oriented = stampRenderer.rotateAndMirror(rawBitmap, rotationDegrees, mirrorHorizontally)
          val stamped = stampRenderer.burnStamp(oriented, snapshot, settings, stampTimestamp)
          val saved = mediaRepo.saveStampedBitmap(stamped, fileTimestamp)
          if (stamped !== rawBitmap && !stamped.isRecycled) stamped.recycle()
          if (oriented !== rawBitmap && oriented !== stamped && !oriented.isRecycled) oriented.recycle()
          if (!rawBitmap.isRecycled) rawBitmap.recycle()
          saved
        }

      _uiState.update { state ->
        state.copy(
          isCapturing = false,
          recentPhotos =
            if (savedPhoto != null) {
              listOf(savedPhoto) + state.recentPhotos.filterNot { it.id == savedPhoto.id && it.isVideo == savedPhoto.isVideo }
            } else {
              state.recentPhotos
            },
        )
      }
      _events.emit(if (savedPhoto != null) CameraEvent.PhotoSaved else CameraEvent.PhotoSaveFailed)
    }
  }

  fun deletePhoto(uri: Uri) {
    viewModelScope.launch {
      val deleted = mediaRepo.deletePhoto(uri)
      if (deleted) {
        _uiState.update { state ->
          state.copy(recentPhotos = state.recentPhotos.filterNot { it.uri == uri })
        }
        _events.emit(CameraEvent.PhotoDeleted)
      }
    }
  }

  override fun onCleared() {
    locationJob?.cancel()
    geocodeJob?.cancel()
    super.onCleared()
  }
}
