package com.example.ui.gallery

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CapturedPhoto
import com.example.data.StampFormatters
import com.example.ui.theme.SurveyAmber

@Composable
fun PhotoViewerScreen(
  photos: List<CapturedPhoto>,
  onBack: () -> Unit,
  onDeletePhoto: (Uri) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  var pickedUri by remember { mutableStateOf<Uri?>(null) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var showInfoDialog by remember { mutableStateOf(false) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = { uri -> if (uri != null) pickedUri = uri },
  )

  val pagerState = rememberPagerState(pageCount = { photos.size.coerceAtLeast(1) })
  val currentItem = photos.getOrNull(pagerState.currentPage.coerceIn(0, (photos.size - 1).coerceAtLeast(0)))

  val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    when {
      pickedUri != null -> {
        ZoomablePhotoPage(uri = pickedUri!!, contentDescription = stringResource(R.string.viewer_title_media))
      }
      photos.isEmpty() -> {
        EmptyGalleryState(
          onBrowseGallery = {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
          },
          modifier = Modifier.align(Alignment.Center),
        )
      }
      else -> {
        HorizontalPager(
          state = pagerState,
          key = { page ->
            val item = photos.getOrNull(page)
            if (item != null) "${item.isVideo}_${item.id}" else page
          },
          modifier = Modifier.fillMaxSize(),
        ) { page ->
          val item = photos[page]
          if (item.isVideo) {
            VideoPlayerPage(uri = item.uri)
          } else {
            ZoomablePhotoPage(
              uri = item.uri,
              contentDescription = item.displayName,
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .align(Alignment.TopCenter)
        .background(Color.Black.copy(alpha = 0.65f))
        .windowInsetsPadding(topInsets)
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = {
          if (pickedUri != null) {
            pickedUri = null
          } else {
            onBack()
          }
        },
        modifier = Modifier.testTag("viewer_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
          contentDescription = stringResource(R.string.cd_close_viewer),
          tint = Color.White,
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = if (pickedUri != null) {
              stringResource(R.string.viewer_browse_gallery)
            } else {
              stringResource(R.string.viewer_title_media)
            },
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
          )
          if (pickedUri == null && currentItem?.isVideo == true) {
            Text(
              text = stringResource(R.string.video_badge),
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
              ),
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(SurveyAmber)
                .padding(horizontal = 5.dp, vertical = 2.dp),
            )
          }
        }
        if (pickedUri == null && currentItem != null) {
          val extra = if (currentItem.isVideo && currentItem.durationMillis > 0L) {
            "  •  ${StampFormatters.formatRecordingDuration(currentItem.durationMillis)}"
          } else {
            ""
          }
          Text(
            text = "${pagerState.currentPage + 1} / ${photos.size}  •  ${StampFormatters.formatDateShort(currentItem.dateAddedMillis)}$extra",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      IconButton(
        onClick = {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
          )
        },
        modifier = Modifier.testTag("open_photo_picker_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.PhotoLibrary,
          contentDescription = stringResource(R.string.cd_open_photo_picker),
          tint = Color.White,
        )
      }
    }

    val activeUri = pickedUri ?: currentItem?.uri
    val activeMime = if (pickedUri == null && currentItem?.isVideo == true) "video/mp4" else "image/jpeg"
    if (activeUri != null) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.BottomCenter)
          .background(Color.Black.copy(alpha = 0.72f))
          .windowInsetsPadding(WindowInsets.navigationBars)
          .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ViewerActionButton(
          icon = Icons.Outlined.Share,
          label = stringResource(R.string.action_share),
          onClick = { shareMedia(context, activeUri, activeMime) },
          testTag = "share_photo_button",
        )
        if (pickedUri == null && currentItem != null) {
          ViewerActionButton(
            icon = Icons.Outlined.Info,
            label = stringResource(R.string.action_info),
            onClick = { showInfoDialog = true },
            testTag = "info_photo_button",
          )
          ViewerActionButton(
            icon = Icons.Outlined.DeleteOutline,
            label = stringResource(R.string.action_delete),
            onClick = { showDeleteDialog = true },
            tint = MaterialTheme.colorScheme.error,
            testTag = "delete_photo_button",
          )
        }
      }
    }
  }

  if (showDeleteDialog && currentItem != null) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(stringResource(if (currentItem.isVideo) R.string.delete_video_dialog_title else R.string.delete_dialog_title))
      },
      text = {
        Text(stringResource(if (currentItem.isVideo) R.string.delete_video_dialog_body else R.string.delete_dialog_body))
      },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteDialog = false
            onDeletePhoto(currentItem.uri)
          },
          modifier = Modifier.testTag("confirm_delete_button"),
        ) {
          Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  if (showInfoDialog && currentItem != null) {
    AlertDialog(
      onDismissRequest = { showInfoDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text(stringResource(R.string.photo_info_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          InfoLine(stringResource(R.string.info_filename), currentItem.displayName)
          InfoLine(
            stringResource(R.string.info_folder),
            stringResource(if (currentItem.isVideo) R.string.info_video_folder_value else R.string.info_folder_value),
          )
          InfoLine(stringResource(R.string.info_captured), StampFormatters.formatTimestamp(currentItem.dateAddedMillis))
        }
      },
      confirmButton = {
        TextButton(onClick = { showInfoDialog = false }) {
          Text(stringResource(R.string.action_done))
        }
      },
    )
  }
}

@Composable
private fun VideoPlayerPage(uri: Uri) {
  var isPlaying by remember(uri) { mutableStateOf(false) }
  var videoViewRef by remember(uri) { mutableStateOf<VideoView?>(null) }

  DisposableEffect(uri) {
    onDispose {
      videoViewRef?.stopPlayback()
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .clickable {
        val vv = videoViewRef ?: return@clickable
        if (vv.isPlaying) {
          vv.pause()
          isPlaying = false
        } else {
          vv.start()
          isPlaying = true
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    AndroidView(
      factory = { ctx ->
        VideoView(ctx).apply {
          setVideoURI(uri)
          setOnPreparedListener { mp ->
            mp.isLooping = true
            seekTo(1)
          }
          setOnCompletionListener { isPlaying = false }
          videoViewRef = this
        }
      },
      modifier = Modifier.fillMaxSize(),
    )

    if (!isPlaying) {
      Box(
        modifier = Modifier
          .size(68.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.PlayArrow,
          contentDescription = stringResource(R.string.video_badge),
          tint = Color.White,
          modifier = Modifier.size(38.dp),
        )
      }
    } else {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 88.dp, end = 16.dp)
          .size(36.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Pause,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun ZoomablePhotoPage(
  uri: Uri,
  contentDescription: String,
) {
  var scale by remember(uri) { mutableFloatStateOf(1f) }
  var offset by remember(uri) { mutableStateOf(Offset.Zero) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .pointerInput(uri) {
        detectTransformGestures { _, pan, zoom, _ ->
          val newScale = (scale * zoom).coerceIn(1f, 4f)
          scale = newScale
          offset = if (newScale > 1f) offset + pan else Offset.Zero
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    AsyncImage(
      model = uri,
      contentDescription = contentDescription,
      contentScale = ContentScale.Fit,
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer(
          scaleX = scale,
          scaleY = scale,
          translationX = offset.x,
          translationY = offset.y,
        ),
    )
  }
}

@Composable
private fun ViewerActionButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
  tint: Color = Color.White,
  testTag: String,
) {
  Column(
    modifier = Modifier
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 8.dp)
      .testTag(testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
    Spacer(modifier = Modifier.height(4.dp))
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
  }
}

@Composable
private fun EmptyGalleryState(
  onBrowseGallery: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .size(72.dp)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceVariant),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Outlined.PhotoLibrary,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(34.dp),
      )
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = stringResource(R.string.viewer_empty_title),
      style = MaterialTheme.typography.titleLarge,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = stringResource(R.string.viewer_empty_body),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(20.dp))
    Button(
      onClick = onBrowseGallery,
      colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ),
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.testTag("empty_browse_gallery_button"),
    ) {
      Icon(imageVector = Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text(stringResource(R.string.viewer_browse_gallery))
    }
  }
}

@Composable
private fun InfoLine(label: String, value: String) {
  Column {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

private fun shareMedia(context: Context, uri: Uri, mimeType: String) {
  val intent = Intent(Intent.ACTION_SEND).apply {
    type = mimeType
    putExtra(Intent.EXTRA_STREAM, uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
  context.startActivity(Intent.createChooser(intent, context.getString(R.string.action_share)))
}
