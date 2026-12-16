package com.framepad.data.photo

import android.content.ContentUris
import android.content.Context
import android.media.ExifInterface
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LocalPhotoScanner {
  fun scan(context: Context, limit: Int = 200): PhotoLibraryState {
    return runCatching {
      val items = mutableListOf<PhotoItem>()
      val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.DATE_TAKEN,
        MediaStore.Images.Media.BUCKET_DISPLAY_NAME
      )
      val sortOrder = "${MediaStore.Images.Media.DATE_TAKEN} DESC"
      val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)

      context.contentResolver.query(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        projection,
        null,
        null,
        sortOrder
      )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
        val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
        val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)

        while (cursor.moveToNext() && items.size < limit) {
          val id = cursor.getLong(idCol)
          val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
          val name = cursor.getString(nameCol) ?: "IMG_$id"
          val taken = cursor.getLong(dateCol)
          val bucket = cursor.getString(bucketCol) ?: "本机相册"
          val exifInfo = readExifSummary(context, uri)
          val dateText = exifInfo?.first ?: if (taken > 0) dateFmt.format(Date(taken)) else ""
          val cameraModel = exifInfo?.second
          val subtitle = listOfNotNull(dateText.ifBlank { null }, cameraModel, bucket).joinToString(" · ")
          items.add(PhotoItem(id = uri.toString(), url = uri.toString(), title = name, subtitle = subtitle))
        }
      }

      PhotoLibraryState(
        items = items,
        sourceLabel = "本机相册",
        statusMessage = if (items.isEmpty()) "本机相册暂无图片（可在设置授权存储权限）" else "本机已加载 ${items.size} 张照片"
      )
    }.getOrElse { ex ->
      PhotoLibraryState(
        items = emptyList(),
        sourceLabel = "本机相册",
        statusMessage = "本机相册读取受限：${ex.message ?: "请授予读取存储权限"}"
      )
    }
  }

  private fun readExifSummary(context: Context, uri: android.net.Uri): Pair<String?, String?>? {
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        val exif = ExifInterface(stream)
        val rawDate = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
          ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
        val datePart = rawDate?.take(10)?.replace(':', '-')
        val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()?.takeIf { it.isNotEmpty() }
        datePart to model
      }
    }.getOrNull()
  }
}
