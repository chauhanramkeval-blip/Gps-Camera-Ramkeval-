package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CaptureMode
import com.example.ui.CameraEvent
import com.example.ui.CameraViewModel
import com.example.ui.camera.CameraScreen
import com.example.ui.camera.PermissionScreen
import com.example.ui.gallery.PhotoViewerScreen
import com.example.ui.theme.GeoStampTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

  private val viewModel: CameraViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )

    setContent {
      GeoStampTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val lifecycleOwner = LocalLifecycleOwner.current
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        var hasCameraPermission by remember {
          mutableStateOf(
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
              PackageManager.PERMISSION_GRANTED
          )
        }
        var deniedOnce by remember { mutableStateOf(false) }
        var showGallery by remember { mutableStateOf(false) }

        val multiPermissionLauncher = rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
          val camGranted = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
          hasCameraPermission = camGranted
          if (!camGranted) {
            deniedOnce = true
          }
          viewModel.refreshLocationStatus()
        }

        val locationPermissionLauncher = rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestMultiplePermissions()
        ) {
          viewModel.refreshLocationStatus()
        }

        val audioPermissionLauncher = rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
          if (!granted) {
            viewModel.onAudioPermissionDeniedSilent()
          }
        }

        DisposableEffect(lifecycleOwner) {
          val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
              hasCameraPermission =
                ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) ==
                  PackageManager.PERMISSION_GRANTED
              viewModel.refreshLocationStatus()
              viewModel.refreshCapturedPhotos()
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        LaunchedEffect(Unit) {
          viewModel.events.collect { event ->
            val message =
              when (event) {
                CameraEvent.PhotoSaved -> getString(R.string.photo_saved_toast)
                CameraEvent.PhotoSaveFailed -> getString(R.string.photo_save_failed)
                CameraEvent.VideoSaved -> getString(R.string.video_saved_toast)
                CameraEvent.VideoSaveFailed -> getString(R.string.video_save_failed)
                CameraEvent.AudioPermissionDeniedSilent -> getString(R.string.audio_denied_silent_toast)
                CameraEvent.PhotoDeleted -> getString(R.string.photo_deleted_toast)
              }
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
          }
        }

        when {
          !hasCameraPermission -> {
            val showSettings = deniedOnce &&
              !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
            PermissionScreen(
              showSettingsFallback = showSettings,
              onGrantPermissions = {
                multiPermissionLauncher.launch(
                  arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                  )
                )
              },
              onOpenSettings = {
                startActivity(
                  Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", packageName, null)
                  }
                )
              },
            )
          }

          showGallery -> {
            PhotoViewerScreen(
              photos = uiState.recentPhotos,
              onBack = { showGallery = false },
              onDeletePhoto = { uri -> viewModel.deletePhoto(uri) },
            )
          }

          else -> {
            CameraScreen(
              uiState = uiState,
              stampRenderer = viewModel.stampRenderer,
              snackbarHostState = snackbarHostState,
              onSelectCaptureMode = { mode ->
                viewModel.setCaptureMode(mode)
                if (mode == CaptureMode.VIDEO) {
                  val hasAudio = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.RECORD_AUDIO,
                  ) == PackageManager.PERMISSION_GRANTED
                  if (!hasAudio) {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                  }
                }
              },
              onCycleFlash = viewModel::cycleFlash,
              onToggleCameraLens = viewModel::toggleCameraLens,
              onOpenGallery = {
                viewModel.refreshCapturedPhotos()
                showGallery = true
              },
              onRequestLocationPermission = {
                locationPermissionLauncher.launch(
                  arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                  )
                )
              },
              onOpenLocationSettings = {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
              },
              onRetryAddress = viewModel::retryAddressLookup,
              onPhotoCaptured = { bitmap, rotation, mirror ->
                viewModel.processAndSaveCapture(bitmap, rotation, mirror)
              },
              onCaptureError = { msg ->
                viewModel.setCapturing(false)
                scope.launch {
                  snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                }
              },
              onCreateVideoOutputOptions = viewModel::createVideoOutputOptions,
              onRecordingStateChange = viewModel::setRecordingState,
              onVideoSaved = viewModel::onVideoSaved,
              onVideoSaveFailed = viewModel::onVideoSaveFailed,
              onAudioPermissionDeniedSilent = viewModel::onAudioPermissionDeniedSilent,
              onSelectStyle = viewModel::setStyle,
              onCustomTitleChange = viewModel::setCustomTitle,
              onCustomNoteChange = viewModel::setCustomNote,
              onToggleMapBadge = viewModel::setShowMapBadge,
              onToggleAddress = viewModel::setShowAddress,
              onToggleCoordinates = viewModel::setShowCoordinates,
              onToggleAccuracy = viewModel::setShowAccuracy,
              onToggleAltitude = viewModel::setShowAltitude,
              onToggleManualDateTime = viewModel::setUseManualDateTime,
              onManualDateTimeChange = viewModel::setManualDateTimeMillis,
            )
          }
        }
      }
    }
  }
}
