package com.example.ui.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.FlashAuto
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.FlashOption
import com.example.data.GpsSnapshot
import com.example.data.LocationFixState
import com.example.data.StampFormatters
import com.example.data.StampSettings
import com.example.data.StampStyle
import com.example.ui.CameraUiState
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SurveyAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
  uiState: CameraUiState,
  snackbarHostState: SnackbarHostState,
  onCycleFlash: () -> Unit,
  onToggleCameraLens: () -> Unit,
  onOpenGallery: () -> Unit,
  onRequestLocationPermission: () -> Unit,
  onOpenLocationSettings: () -> Unit,
  onRetryAddress: () -> Unit,
  onPhotoCaptured: (Bitmap, Int, Boolean) -> Unit,
  onCaptureError: (String) -> Unit,
  onSelectStyle: (StampStyle) -> Unit,
  onCustomTitleChange: (String) -> Unit,
  onCustomNoteChange: (String) -> Unit,
  onToggleMapBadge: (Boolean) -> Unit,
  onToggleAddress: (Boolean) -> Unit,
  onToggleCoordinates: (Boolean) -> Unit,
  onToggleAccuracy: (Boolean) -> Unit,
  onToggleAltitude: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val view = LocalView.current
  val haptics = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val cameraInitErrorText = stringResource(R.string.camera_init_error)
  val photoSaveFailedText = stringResource(R.string.photo_save_failed)

  var showSettingsSheet by remember { mutableStateOf(false) }
  var cameraErrorMessage by remember { mutableStateOf<String?>(null) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }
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
    onDispose { captureExecutor.shutdown() }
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

  // Keep flash mode synchronized without rebinding camera
  LaunchedEffect(uiState.settings.flashOption, uiState.isFrontCamera) {
    imageCapture.flashMode =
      when (uiState.settings.flashOption) {
        FlashOption.OFF -> ImageCapture.FLASH_MODE_OFF
        FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
        FlashOption.ON -> ImageCapture.FLASH_MODE_ON
      }
  }

  // Rebind CameraX whenever front/rear lens changes
  LaunchedEffect(uiState.isFrontCamera, lifecycleOwner) {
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
          boundCamera = cameraProvider.bindToLifecycle(
            lifecycleOwner,
            selector,
            preview,
            imageCapture,
          )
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
    if (!uiState.isCapturing) {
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

  val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    // Full-screen CameraX viewfinder with tap-to-focus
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

    // Subtle top edge gradient so HUD controls are always crisp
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

    // Bottom chrome gradient backing behind shutter bar
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(180.dp)
        .align(Alignment.BottomCenter)
        .background(
          Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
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

    // Camera error fallback message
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
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.48f))
              .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
              .testTag("stamp_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Tune,
              contentDescription = stringResource(R.string.cd_stamp_settings),
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      // Non-blocking banner if location permission is denied or GPS is off
      AnimatedVisibility(
        visible = uiState.gpsSnapshot.fixState == LocationFixState.PERMISSION_NEEDED ||
          uiState.gpsSnapshot.fixState == LocationFixState.GPS_DISABLED,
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

    // Bottom Stack: Live GPS Stamp Overlay + Shutter Bar
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .align(Alignment.BottomCenter)
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(bottom = 18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
      )

      LiveStampOverlay(
        snapshot = uiState.gpsSnapshot,
        settings = uiState.settings,
        modifier = Modifier.clickable { showSettingsSheet = true },
      )

      Spacer(modifier = Modifier.height(18.dp))

      // Camera Control Row: Gallery Thumbnail | Shutter | Switch Lens
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 28.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        GalleryThumbnailButton(
          photoUri = uiState.latestPhoto?.uri,
          onClick = onOpenGallery,
        )

        ShutterButton(
          isCapturing = uiState.isCapturing,
          onClick = takePhoto,
        )

        IconButton(
          onClick = {
            flipRotationTarget += 180f
            onToggleCameraLens()
          },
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
            tint = Color.White,
            modifier = Modifier
              .size(26.dp)
              .rotate(flipRotation),
          )
        }
      }
    }

    // Shutter flash effect overlay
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
      onDismiss = { showSettingsSheet = false },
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
  photoUri: android.net.Uri?,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .size(56.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(Color.Black.copy(alpha = 0.52f))
      .border(1.5.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .testTag("gallery_thumbnail_button"),
    contentAlignment = Alignment.Center,
  ) {
    if (photoUri != null) {
      AsyncImage(
        model = photoUri,
        contentDescription = stringResource(R.string.cd_gallery_preview),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Icon(
        imageVector = Icons.Outlined.PhotoLibrary,
        contentDescription = stringResource(R.string.cd_gallery_preview),
        tint = Color.White,
        modifier = Modifier.size(24.dp),
      )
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
