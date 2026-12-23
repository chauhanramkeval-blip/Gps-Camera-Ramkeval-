package com.example.ui.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PorterDuff
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.effects.OverlayEffect
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.FlashAuto
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.withSave
import androidx.core.util.Consumer
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CaptureMode
import com.example.data.CapturedPhoto
import com.example.data.FlashOption
import com.example.data.GpsSnapshot
import com.example.data.LocationFixState
import com.example.data.StampFormatters
import com.example.data.StampStyle
import com.example.ui.CameraUiState
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SurveyAmber
import com.example.util.StampRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@Composable
fun CameraScreen(
  uiState: CameraUiState,
  stampRenderer: StampRenderer,
  snackbarHostState: SnackbarHostState,
  onSelectCaptureMode: (CaptureMode) -> Unit,
  onCycleFlash: () -> Unit,
  onToggleCameraLens: () -> Unit,
  onOpenGallery: () -> Unit,
  onRequestLocationPermission: () -> Unit,
  onOpenLocationSettings: () -> Unit,
  onRetryAddress: () -> Unit,
  onPhotoCaptured: (Bitmap, Int, Boolean) -> Unit,
  onCaptureError: (String) -> Unit,
  onCreateVideoOutputOptions: () -> MediaStoreOutputOptions,
  onRecordingStateChange: (Boolean, Long) -> Unit,
  onVideoSaved: () -> Unit,
  onVideoSaveFailed: () -> Unit,
  onAudioPermissionDeniedSilent: () -> Unit,
  onSelectStyle: (StampStyle) -> Unit,
  onCustomTitleChange: (String) -> Unit,
  onCustomNoteChange: (String) -> Unit,
  onToggleMapBadge: (Boolean) -> Unit,
  onToggleAddress: (Boolean) -> Unit,
  onToggleCoordinates: (Boolean) -> Unit,
  onToggleAccuracy: (Boolean) -> Unit,
  onToggleAltitude: (Boolean) -> Unit,
  onToggleManualDateTime: (Boolean) -> Unit,
  onManualDateTimeChange: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val view = LocalView.current
  val haptics = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val cameraInitErrorText = stringResource(R.string.camera_init_error)
  val photoSaveFailedText = stringResource(R.string.photo_save_failed)

  val latestSnapshot by rememberUpdatedState(uiState.gpsSnapshot)
  val latestSettings by rememberUpdatedState(uiState.settings)

  var showSettingsSheet by remember { mutableStateOf(false) }
  var cameraErrorMessage by remember { mutableStateOf<String?>(null) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var activeRecording by remember { mutableStateOf<Recording?>(null) }
  var flipRotationTarget by remember { mutableFloatStateOf(0f) }
  val flipRotation by animateFloatAsState(
    targetValue = flipRotationTarget,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "flip_rotation",
  )

  var focusPoint by remember { mutableStateOf<Offset?>(null) }
  val shutterFlashAlpha = remember { Animatable(0f) }

  val captureExecutor = remember { Executors.newSingleThreadExecutor() }
  DisposableEffect(Unit) {
    onDispose {
      activeRecording?.stop()
      activeRecording = null
      captureExecutor.shutdown()
    }
  }

  val previewView = remember {
    PreviewView(context).apply {
      scaleType = PreviewView.ScaleType.FILL_CENTER
      implementationMode = PreviewView.ImplementationMode.COMPATIBLE
    }
  }

  val imageCapture = remember {
    ImageCapture.Builder()
      .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
      .build()
  }

  val videoCapture = remember {
    val qualitySelector = QualitySelector.fromOrderedList(
      listOf(Quality.FHD, Quality.HD, Quality.SD),
      FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
    )
    val recorder = Recorder.Builder()
      .setQualitySelector(qualitySelector)
      .build()
    VideoCapture.withOutput(recorder)
  }

  val overlayEffect = remember(stampRenderer) {
    OverlayEffect(
      CameraEffect.VIDEO_CAPTURE,
      0,
      Handler(Looper.getMainLooper()),
      Consumer { _ ->
        // Non-fatal overlay error: keep recording/preview alive
      },
    ).apply {
      setOnDrawListener { frame ->
        val canvas = frame.overlayCanvas
        val cw = canvas.width.toFloat()
        val ch = canvas.height.toFloat()
        canvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val snap = latestSnapshot
        val settings = latestSettings
        val stampMillis = settings.effectiveTimestampMillis(System.currentTimeMillis())
        val rot = frame.rotationDegrees

        canvas.withSave {
          when (rot) {
            90, 270 -> {
              translate(cw / 2f, ch / 2f)
              rotate(-rot.toFloat())
              translate(-ch / 2f, -cw / 2f)
              stampRenderer.drawStampOnCanvas(this, ch, cw, snap, settings, stampMillis)
            }
            180 -> {
              rotate(180f, cw / 2f, ch / 2f)
              stampRenderer.drawStampOnCanvas(this, cw, ch, snap, settings, stampMillis)
            }
            else -> {
              stampRenderer.drawStampOnCanvas(this, cw, ch, snap, settings, stampMillis)
            }
          }
        }
        true
      }
    }
  }

  DisposableEffect(overlayEffect) {
    onDispose {
      try {
        overlayEffect.close()
      } catch (_: Exception) {
        // Ignore if already closed by CameraX
      }
    }
  }

  // Sync flash (photo) and torch (video) modes without rebinding camera
  LaunchedEffect(uiState.settings.flashOption, uiState.isFrontCamera, uiState.captureMode, boundCamera) {
    imageCapture.flashMode =
      when (uiState.settings.flashOption) {
        FlashOption.OFF -> ImageCapture.FLASH_MODE_OFF
        FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
        FlashOption.ON -> ImageCapture.FLASH_MODE_ON
      }
    val torchOn = uiState.captureMode == CaptureMode.VIDEO &&
      !uiState.isFrontCamera &&
      uiState.settings.flashOption == FlashOption.ON
    if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
      boundCamera?.cameraControl?.enableTorch(torchOn)
    }
  }

  // Rebind CameraX whenever front/rear lens or Photo/Video mode changes
  LaunchedEffect(uiState.isFrontCamera, uiState.captureMode, lifecycleOwner) {
    val providerFuture = ProcessCameraProvider.getInstance(context)
    providerFuture.addListener(
      {
        try {
          val cameraProvider = providerFuture.get()
          val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
          }
          val hasBack = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
          val hasFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
          val selector =
            when {
              uiState.isFrontCamera && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
              hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
              hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
              else -> throw IllegalStateException(cameraInitErrorText)
            }
          cameraProvider.unbindAll()

          boundCamera =
            if (uiState.captureMode == CaptureMode.VIDEO) {
              try {
                val useCaseGroup = UseCaseGroup.Builder()
                  .addUseCase(preview)
                  .addUseCase(videoCapture)
                  .addEffect(overlayEffect)
                  .build()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, useCaseGroup)
              } catch (_: Exception) {
                // Fallback without GL overlay if device encoder refuses surface effect
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
              }
            } else {
              cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            }
          cameraErrorMessage = null
        } catch (e: Exception) {
          cameraErrorMessage = e.localizedMessage ?: cameraInitErrorText
        }
      },
      ContextCompat.getMainExecutor(context),
    )
  }

  // Clear focus ring after 1.1s
  LaunchedEffect(focusPoint) {
    if (focusPoint != null) {
      delay(1_100L)
      focusPoint = null
    }
  }

  val takePhoto = {
    if (!uiState.isCapturing && !uiState.isRecording) {
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
      scope.launch {
        shutterFlashAlpha.snapTo(0.75f)
        shutterFlashAlpha.animateTo(0f, tween(220))
      }
      val displayRotation = view.display?.rotation ?: Surface.ROTATION_0
      imageCapture.targetRotation = displayRotation
      val isFront = uiState.isFrontCamera

      imageCapture.takePicture(
        captureExecutor,
        object : ImageCapture.OnImageCapturedCallback() {
          override fun onCaptureSuccess(image: ImageProxy) {
            try {
              val bitmap = imageProxyToBitmap(image)
              val rotation = image.imageInfo.rotationDegrees
              if (bitmap != null) {
                onPhotoCaptured(bitmap, rotation, isFront)
              } else {
                onCaptureError(photoSaveFailedText)
              }
            } finally {
              image.close()
            }
          }

          override fun onError(exception: ImageCaptureException) {
            onCaptureError(exception.localizedMessage ?: photoSaveFailedText)
          }
        },
      )
    }
  }

  @SuppressLint("MissingPermission")
  val toggleVideoRecording = {
    val existing = activeRecording
    if (existing != null) {
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
      existing.stop()
      activeRecording = null
    } else {
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
      val displayRotation = view.display?.rotation ?: Surface.ROTATION_0
      videoCapture.targetRotation = displayRotation
      val outputOptions = onCreateVideoOutputOptions()
      val hasAudioPerm = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO,
      ) == PackageManager.PERMISSION_GRANTED

      var pending = videoCapture.output.prepareRecording(context, outputOptions)
      if (hasAudioPerm) {
        pending = pending.withAudioEnabled()
      } else {
        onAudioPermissionDeniedSilent()
      }

      activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
        when (event) {
          is VideoRecordEvent.Start -> {
            onRecordingStateChange(true, 0L)
          }
          is VideoRecordEvent.Status -> {
            val durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
            onRecordingStateChange(true, durationMs)
          }
          is VideoRecordEvent.Finalize -> {
            activeRecording = null
            if (!event.hasError()) {
              onVideoSaved()
            } else {
              onVideoSaveFailed()
            }
          }
        }
      }
    }
  }

  val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    AndroidView(
      factory = { previewView },
      modifier = Modifier
        .fillMaxSize()
        .pointerInput(boundCamera) {
          detectTapGestures { offset ->
            focusPoint = offset
            val camera = boundCamera ?: return@detectTapGestures
            val point = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
            val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
              .setAutoCancelDuration(3, TimeUnit.SECONDS)
              .build()
            camera.cameraControl.startFocusAndMetering(action)
          }
        },
    )

    // Subtle top edge gradient
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(120.dp)
        .align(Alignment.TopCenter)
        .background(
          Brush.verticalGradient(
            colors = listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent)
          )
        )
    )

    // Bottom chrome gradient backing
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(210.dp)
        .align(Alignment.BottomCenter)
        .background(
          Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f))
          )
        )
    )

    // Tap-to-focus reticle
    focusPoint?.let { pt ->
      val ringPx = with(LocalDensity.current) { 30.dp.toPx() }
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
          color = SurveyAmber,
          radius = ringPx,
          center = pt,
          style = Stroke(width = 4f),
        )
        drawCircle(
          color = SurveyAmber,
          radius = 5f,
          center = pt,
        )
      }
    }

    cameraErrorMessage?.let { msg ->
      Box(
        modifier = Modifier
          .align(Alignment.Center)
          .padding(32.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
          .padding(20.dp),
      ) {
        Text(
          text = msg,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }

    // Top HUD Bar
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .align(Alignment.TopCenter)
        .windowInsetsPadding(topInsets)
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        if (uiState.isRecording) {
          RecordingTimerPill(elapsedMillis = uiState.recordingDurationMillis)
        } else {
          GpsStatusPill(
            snapshot = uiState.gpsSnapshot,
            onClick = {
              when (uiState.gpsSnapshot.fixState) {
                LocationFixState.PERMISSION_NEEDED -> onRequestLocationPermission()
                LocationFixState.GPS_DISABLED -> onOpenLocationSettings()
                else -> onRetryAddress()
              }
            },
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FlashModeChip(
            flashOption = uiState.settings.flashOption,
            enabled = !uiState.isFrontCamera,
            onClick = onCycleFlash,
          )

          IconButton(
            onClick = { showSettingsSheet = true },
            enabled = !uiState.isRecording,
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.48f))
              .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
              .testTag("stamp_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Tune,
              contentDescription = stringResource(R.string.cd_stamp_settings),
              tint = if (uiState.isRecording) Color.White.copy(alpha = 0.4f) else Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      AnimatedVisibility(
        visible = !uiState.isRecording && (
          uiState.gpsSnapshot.fixState == LocationFixState.PERMISSION_NEEDED ||
            uiState.gpsSnapshot.fixState == LocationFixState.GPS_DISABLED
          ),
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.82f))
            .border(1.dp, SurveyAmber.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.LocationOff,
            contentDescription = null,
            tint = SurveyAmber,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.gps_no_fix_banner),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            modifier = Modifier.weight(1f),
          )
          TextButton(
            onClick = {
              if (uiState.gpsSnapshot.fixState == LocationFixState.PERMISSION_NEEDED) {
                onRequestLocationPermission()
              } else {
                onOpenLocationSettings()
              }
            },
            modifier = Modifier.testTag("enable_location_banner_button"),
          ) {
            Text(
              text = stringResource(R.string.action_enable_location),
              color = SurveyAmber,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }

    // Bottom Stack: Live GPS Stamp Overlay + Mode Switch + Shutter Bar
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .align(Alignment.BottomCenter)
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(bottom = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
      )

      LiveStampOverlay(
        snapshot = uiState.gpsSnapshot,
        settings = uiState.settings,
        modifier = Modifier.clickable(enabled = !uiState.isRecording) { showSettingsSheet = true },
      )

      Spacer(modifier = Modifier.height(12.dp))

      // Photo / Video Mode Switch
      CaptureModeSwitch(
        selectedMode = uiState.captureMode,
        enabled = !uiState.isRecording && !uiState.isCapturing,
        onSelectMode = onSelectCaptureMode,
      )

      Spacer(modifier = Modifier.height(12.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 28.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        GalleryThumbnailButton(
          latestMedia = uiState.latestPhoto,
          enabled = !uiState.isRecording,
          onClick = onOpenGallery,
        )

        if (uiState.captureMode == CaptureMode.VIDEO) {
          RecordButton(
            isRecording = uiState.isRecording,
            onClick = toggleVideoRecording,
          )
        } else {
          ShutterButton(
            isCapturing = uiState.isCapturing,
            onClick = takePhoto,
          )
        }

        IconButton(
          onClick = {
            flipRotationTarget += 180f
            onToggleCameraLens()
          },
          enabled = !uiState.isRecording,
          modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.50f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .testTag("switch_camera_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Cameraswitch,
            contentDescription = stringResource(R.string.cd_switch_camera),
            tint = if (uiState.isRecording) Color.White.copy(alpha = 0.35f) else Color.White,
            modifier = Modifier
              .size(26.dp)
              .rotate(flipRotation),
          )
        }
      }
    }

    if (shutterFlashAlpha.value > 0.01f) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.White.copy(alpha = shutterFlashAlpha.value))
      )
    }
  }

  if (showSettingsSheet) {
    StampSettingsSheet(
      settings = uiState.settings,
      onSelectStyle = onSelectStyle,
      onCustomTitleChange = onCustomTitleChange,
      onCustomNoteChange = onCustomNoteChange,
      onToggleMapBadge = onToggleMapBadge,
      onToggleAddress = onToggleAddress,
      onToggleCoordinates = onToggleCoordinates,
      onToggleAccuracy = onToggleAccuracy,
      onToggleAltitude = onToggleAltitude,
      onToggleManualDateTime = onToggleManualDateTime,
      onManualDateTimeChange = onManualDateTimeChange,
      onDismiss = { showSettingsSheet = false },
    )
  }
}

@Composable
private fun RecordingTimerPill(elapsedMillis: Long) {
  val infiniteTransition = rememberInfiniteTransition(label = "rec_pulse")
  val dotAlpha by infiniteTransition.animateFloat(
    initialValue = 1f,
    targetValue = 0.25f,
    animationSpec = infiniteRepeatable(
      animation = tween(650),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "rec_dot_alpha",
  )

  Row(
    modifier = Modifier
      .height(40.dp)
      .clip(CircleShape)
      .background(AlertCoral.copy(alpha = 0.90f))
      .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
      .padding(horizontal = 14.dp)
      .testTag("recording_timer_pill"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(9.dp)
        .alpha(dotAlpha)
        .clip(CircleShape)
        .background(Color.White)
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = StampFormatters.formatRecordingDuration(elapsedMillis),
      style = MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
      ),
      color = Color.White,
    )
  }
}

@Composable
private fun CaptureModeSwitch(
  selectedMode: CaptureMode,
  enabled: Boolean,
  onSelectMode: (CaptureMode) -> Unit,
) {
  Row(
    modifier = Modifier
      .clip(CircleShape)
      .background(Color.Black.copy(alpha = 0.56f))
      .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
      .padding(3.dp)
      .testTag("capture_mode_switch"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    ModeTab(
      label = stringResource(R.string.mode_photo),
      selected = selectedMode == CaptureMode.PHOTO,
      enabled = enabled,
      onClick = { onSelectMode(CaptureMode.PHOTO) },
      testTag = "mode_photo_tab",
    )
    ModeTab(
      label = stringResource(R.string.mode_video),
      selected = selectedMode == CaptureMode.VIDEO,
      enabled = enabled,
      onClick = { onSelectMode(CaptureMode.VIDEO) },
      testTag = "mode_video_tab",
    )
  }
}

@Composable
private fun ModeTab(
  label: String,
  selected: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  val bgColor by animateColorAsState(
    targetValue = if (selected) SurveyAmber else Color.Transparent,
    animationSpec = tween(180),
    label = "mode_bg",
  )
  val textColor = when {
    selected -> MaterialTheme.colorScheme.onPrimary
    enabled -> Color.White.copy(alpha = 0.85f)
    else -> Color.White.copy(alpha = 0.35f)
  }

  Box(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .height(36.dp)
      .clip(CircleShape)
      .background(bgColor)
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = 18.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 0.9.sp,
      ),
      color = textColor,
    )
  }
}

@Composable
private fun GpsStatusPill(
  snapshot: GpsSnapshot,
  onClick: () -> Unit,
) {
  val (dotColor, label) =
    when (snapshot.fixState) {
      LocationFixState.PERMISSION_NEEDED -> SurveyAmber to stringResource(R.string.gps_permission_needed)
      LocationFixState.GPS_DISABLED -> SurveyAmber to stringResource(R.string.gps_disabled)
      LocationFixState.ACQUIRING -> SurveyAmber to stringResource(R.string.gps_acquiring)
      LocationFixState.LOCKED -> {
        val acc = StampFormatters.formatAccuracy(snapshot.accuracyMeters)
        val color = if (snapshot.isHighAccuracy) SignalEmerald else SurveyAmber
        color to "GPS $acc"
      }
    }

  Row(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .height(40.dp)
      .clip(CircleShape)
      .background(Color.Black.copy(alpha = 0.52f))
      .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
      .clickable(onClick = onClick)
      .padding(horizontal = 13.dp)
      .testTag("gps_status_pill"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(9.dp)
        .clip(CircleShape)
        .background(dotColor)
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontSize = 11.5.sp,
      color = Color.White,
    )
  }
}

@Composable
private fun FlashModeChip(
  flashOption: FlashOption,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  val icon =
    when (flashOption) {
      FlashOption.OFF -> Icons.Outlined.FlashOff
      FlashOption.AUTO -> Icons.Outlined.FlashAuto
      FlashOption.ON -> Icons.Outlined.FlashOn
    }
  val tint =
    when {
      !enabled -> Color.White.copy(alpha = 0.35f)
      flashOption == FlashOption.ON -> SurveyAmber
      flashOption == FlashOption.AUTO -> Color.White
      else -> Color.White.copy(alpha = 0.85f)
    }

  Row(
    modifier = Modifier
      .height(48.dp)
      .clip(CircleShape)
      .background(Color.Black.copy(alpha = 0.48f))
      .border(
        1.dp,
        if (enabled && flashOption == FlashOption.ON) SurveyAmber.copy(alpha = 0.7f)
        else Color.White.copy(alpha = 0.22f),
        CircleShape,
      )
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = 12.dp)
      .testTag("flash_toggle_button"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = stringResource(R.string.cd_flash_toggle),
      tint = tint,
      modifier = Modifier.size(19.dp),
    )
    Spacer(modifier = Modifier.width(5.dp))
    Text(
      text = flashOption.label,
      style = MaterialTheme.typography.labelSmall,
      color = tint,
    )
  }
}

@Composable
private fun GalleryThumbnailButton(
  latestMedia: CapturedPhoto?,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  val context = LocalContext.current
  val videoThumb by produceState<Bitmap?>(initialValue = null, latestMedia?.uri, latestMedia?.isVideo) {
    value = if (latestMedia != null && latestMedia.isVideo) {
      loadVideoThumbnail(context.contentResolver, latestMedia.uri)
    } else {
      null
    }
  }

  Box(
    modifier = Modifier
      .size(56.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(Color.Black.copy(alpha = 0.52f))
      .border(1.5.dp, Color.White.copy(alpha = if (enabled) 0.65f else 0.3f), RoundedCornerShape(14.dp))
      .clickable(enabled = enabled, onClick = onClick)
      .testTag("gallery_thumbnail_button"),
    contentAlignment = Alignment.Center,
  ) {
    when {
      latestMedia == null -> {
        Icon(
          imageVector = Icons.Outlined.PhotoLibrary,
          contentDescription = stringResource(R.string.cd_gallery_preview),
          tint = Color.White,
          modifier = Modifier.size(24.dp),
        )
      }
      latestMedia.isVideo -> {
        if (videoThumb != null) {
          Image(
            bitmap = videoThumb!!.asImageBitmap(),
            contentDescription = stringResource(R.string.cd_gallery_preview),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = Icons.Outlined.Videocam,
            contentDescription = stringResource(R.string.cd_gallery_preview),
            tint = Color.White,
            modifier = Modifier.size(24.dp),
          )
        }
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(3.dp)
            .size(18.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.72f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(12.dp),
          )
        }
      }
      else -> {
        AsyncImage(
          model = latestMedia.uri,
          contentDescription = stringResource(R.string.cd_gallery_preview),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun ShutterButton(
  isCapturing: Boolean,
  onClick: () -> Unit,
) {
  val shutterDesc = stringResource(R.string.cd_shutter_button)
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.89f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessHigh),
    label = "shutter_scale",
  )

  Box(
    modifier = Modifier
      .size(82.dp)
      .scale(scale)
      .clip(CircleShape)
      .border(4.dp, Color.White, CircleShape)
      .semantics { contentDescription = shutterDesc }
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = !isCapturing,
        onClick = onClick,
      )
      .testTag("shutter_button"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .size(66.dp)
        .clip(CircleShape)
        .background(if (isCapturing) SurveyAmber else Color.White),
      contentAlignment = Alignment.Center,
    ) {
      if (isCapturing) {
        CircularProgressIndicator(
          color = Color.Black,
          strokeWidth = 3.dp,
          modifier = Modifier.size(28.dp),
        )
      }
    }
  }
}

@Composable
private fun RecordButton(
  isRecording: Boolean,
  onClick: () -> Unit,
) {
  val desc = stringResource(if (isRecording) R.string.cd_stop_video else R.string.cd_record_video)
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.90f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessHigh),
    label = "record_scale",
  )
  val innerSize by animateDpAsState(
    targetValue = if (isRecording) 30.dp else 62.dp,
    animationSpec = spring(stiffness = Spring.StiffnessMedium),
    label = "record_inner_size",
  )
  val innerCorner by animateDpAsState(
    targetValue = if (isRecording) 8.dp else 31.dp,
    animationSpec = spring(stiffness = Spring.StiffnessMedium),
    label = "record_inner_corner",
  )

  Box(
    modifier = Modifier
      .size(82.dp)
      .scale(scale)
      .clip(CircleShape)
      .border(4.dp, Color.White, CircleShape)
      .semantics { contentDescription = desc }
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
      )
      .testTag("record_button"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .size(innerSize)
        .clip(RoundedCornerShape(innerCorner))
        .background(AlertCoral),
    )
  }
}

private const val MAX_OUTPUT_DIMENSION = 4096

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
  val buffer: ByteBuffer = image.planes.firstOrNull()?.buffer ?: return null
  val bytes = ByteArray(buffer.remaining())
  buffer.get(bytes)

  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
  var sampleSize = 1
  var maxDim = maxOf(bounds.outWidth, bounds.outHeight)
  while (maxDim > MAX_OUTPUT_DIMENSION) {
    sampleSize *= 2
    maxDim /= 2
  }
  val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
  return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

private suspend fun loadVideoThumbnail(
  resolver: android.content.ContentResolver,
  uri: Uri,
): Bitmap? = withContext(Dispatchers.IO) {
  val retriever = MediaMetadataRetriever()
  try {
    resolver.openFileDescriptor(uri, "r")?.use { pfd ->
      retriever.setDataSource(pfd.fileDescriptor)
      retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    }
  } catch (_: Exception) {
    null
  } finally {
    try {
      retriever.release()
    } catch (_: Exception) {
      // ignore
    }
  }
}
