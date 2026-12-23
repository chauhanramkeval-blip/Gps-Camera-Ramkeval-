package com.example.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
        )
      } catch (_: Exception) {
        resolver.delete(uri, null, null)
        null
      }
    }

  suspend fun loadCapturedPhotos(limit: Int = 40): List<CapturedPhoto> =
    withContext(Dispatchers.IO) {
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
              val uri =
                ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
              photos.add(
                CapturedPhoto(
                  id = id,
                  uri = uri,
                  displayName = name,
                  dateAddedMillis = dateSec * 1000L,
                )
              )
            }
          }
      } catch (_: SecurityException) {
        // Without broad storage permission, Android 10+ still returns app-created rows.
      }
      photos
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
