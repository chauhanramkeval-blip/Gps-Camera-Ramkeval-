package com.example.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.camera.video.MediaStoreOutputOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaStoreRepository(private val context: Context) {

  companion object {
    const val FOLDER_NAME = "GPSCamera"
    private val RELATIVE_PICTURES_PATH = "${Environment.DIRECTORY_PICTURES}/$FOLDER_NAME"
    private val RELATIVE_MOVIES_PATH = "${Environment.DIRECTORY_MOVIES}/$FOLDER_NAME"
  }

  suspend fun saveStampedBitmap(bitmap: Bitmap, timestampMillis: Long): CapturedPhoto? =
    withContext(Dispatchers.IO) {
      val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMillis))
      val fileName = "GEO_$fileStamp.jpg"

      val values =
        ContentValues().apply {
          put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
          put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
          put(MediaStore.Images.Media.DATE_TAKEN, timestampMillis)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, RELATIVE_PICTURES_PATH)
            put(MediaStore.Images.Media.IS_PENDING, 1)
          } else {
            @Suppress("DEPRECATION")
            val dir =
              java.io.File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                FOLDER_NAME,
              )
            if (!dir.exists()) dir.mkdirs()
            @Suppress("DEPRECATION")
            put(MediaStore.Images.Media.DATA, java.io.File(dir, fileName).absolutePath)
          }
        }

      val resolver = context.contentResolver
      val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null

      try {
        resolver.openOutputStream(uri)?.use { out ->
          val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
          if (!ok) {
            throw IOException("Bitmap compression returned false")
          }
        } ?: throw IOException("Failed to open output stream for $uri")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val publishValues = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
          resolver.update(uri, publishValues, null, null)
        }

        val id = ContentUris.parseId(uri)
        CapturedPhoto(
          id = id,
          uri = uri,
          displayName = fileName,
          dateAddedMillis = timestampMillis,
          isVideo = false,
        )
      } catch (_: Exception) {
        resolver.delete(uri, null, null)
        null
      }
    }

  fun createVideoOutputOptions(timestampMillis: Long): MediaStoreOutputOptions {
    val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMillis))
    val fileName = "GEO_VID_$fileStamp"

    val values =
      ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.DATE_TAKEN, timestampMillis)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          put(MediaStore.Video.Media.RELATIVE_PATH, RELATIVE_MOVIES_PATH)
        } else {
          @Suppress("DEPRECATION")
          val dir =
            java.io.File(
              Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
              FOLDER_NAME,
            )
          if (!dir.exists()) dir.mkdirs()
          @Suppress("DEPRECATION")
          put(MediaStore.Video.Media.DATA, java.io.File(dir, "$fileName.mp4").absolutePath)
        }
      }

    return MediaStoreOutputOptions.Builder(
      context.contentResolver,
      MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
    )
      .setContentValues(values)
      .build()
  }

  suspend fun loadCapturedPhotos(limit: Int = 40): List<CapturedPhoto> =
    withContext(Dispatchers.IO) {
      val items = mutableListOf<CapturedPhoto>()
      items.addAll(queryImages(limit))
      items.addAll(queryVideos(limit))
      items.sortedByDescending { it.dateAddedMillis }.take(limit)
    }

  private fun queryImages(limit: Int): List<CapturedPhoto> {
    val photos = mutableListOf<CapturedPhoto>()
    val projection =
      arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.DATE_ADDED,
      )

    val selection: String
    val selectionArgs: Array<String>
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
      selectionArgs = arrayOf("%$FOLDER_NAME%")
    } else {
      @Suppress("DEPRECATION")
      selection = "${MediaStore.Images.Media.DATA} LIKE ?"
      selectionArgs = arrayOf("%/$FOLDER_NAME/%")
    }

    val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC"
    try {
      context.contentResolver
        .query(
          MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
          projection,
          selection,
          selectionArgs,
          sortOrder,
        )
        ?.use { cursor ->
          val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
          val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
          val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
          while (cursor.moveToNext() && photos.size < limit) {
            val id = cursor.getLong(idCol)
            val name = cursor.getString(nameCol) ?: "GEO_photo.jpg"
            val dateSec = cursor.getLong(dateCol)
            val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            photos.add(
              CapturedPhoto(
                id = id,
                uri = uri,
                displayName = name,
                dateAddedMillis = dateSec * 1000L,
                isVideo = false,
              )
            )
          }
        }
    } catch (_: SecurityException) {
      // Android 10+ still returns app-created rows without broad storage permissions.
    }
    return photos
  }

  private fun queryVideos(limit: Int): List<CapturedPhoto> {
    val videos = mutableListOf<CapturedPhoto>()
    val projection =
      arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DATE_ADDED,
        MediaStore.Video.Media.DURATION,
      )

    val selection: String
    val selectionArgs: Array<String>
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
      selectionArgs = arrayOf("%$FOLDER_NAME%")
    } else {
      @Suppress("DEPRECATION")
      selection = "${MediaStore.Video.Media.DATA} LIKE ?"
      selectionArgs = arrayOf("%/$FOLDER_NAME/%")
    }

    val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC, ${MediaStore.Video.Media._ID} DESC"
    try {
      context.contentResolver
        .query(
          MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
          projection,
          selection,
          selectionArgs,
          sortOrder,
        )
        ?.use { cursor ->
          val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
          val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
          val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
          val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
          while (cursor.moveToNext() && videos.size < limit) {
            val id = cursor.getLong(idCol)
            val name = cursor.getString(nameCol) ?: "GEO_VID.mp4"
            val dateSec = cursor.getLong(dateCol)
            val durationMs = if (cursor.isNull(durationCol)) 0L else cursor.getLong(durationCol)
            val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
            videos.add(
              CapturedPhoto(
                id = id,
                uri = uri,
                displayName = name,
                dateAddedMillis = dateSec * 1000L,
                isVideo = true,
                durationMillis = durationMs,
              )
            )
          }
        }
    } catch (_: SecurityException) {
      // Android 10+ still returns app-created rows without broad storage permissions.
    }
    return videos
  }

  suspend fun deletePhoto(uri: Uri): Boolean =
    withContext(Dispatchers.IO) {
      try {
        context.contentResolver.delete(uri, null, null) > 0
      } catch (_: Exception) {
        false
      }
    }
}
