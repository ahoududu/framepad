package com.framepad.data.photo

import android.content.ContentUris
import android.content.Context
import android.location.Geocoder
import android.media.ExifInterface
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object LocalPhotoScanner {
  private val geoCache = ConcurrentHashMap<String, String>()

  private data class ExifSummary(
    val capturedAt: String?,
    val cameraModel: String?,
    val locationName: String?
  )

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
      val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)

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
          val capturedAt = exifInfo?.capturedAt ?: if (taken > 0) dateTimeFmt.format(Date(taken)) else ""
          val dateText = capturedAt.take(10)
          val cameraModel = exifInfo?.cameraModel.orEmpty()
          val locationName = exifInfo?.locationName.orEmpty()
          val subtitle = listOfNotNull(
            dateText.ifBlank { null },
            locationName.ifBlank { null },
            cameraModel.ifBlank { null },
            bucket
          ).joinToString(" · ")
          items.add(
            PhotoItem(
              id = uri.toString(),
              url = uri.toString(),
              title = name,
              subtitle = subtitle,
              capturedAt = capturedAt,
              locationName = locationName,
              cameraModel = cameraModel
            )
          )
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

  private fun readExifSummary(context: Context, uri: android.net.Uri): ExifSummary? {
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        val exif = ExifInterface(stream)
        val rawDate = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
          ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
        val capturedAt = rawDate?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
          if (raw.length >= 16) {
            raw.substring(0, 10).replace(':', '-') + " " + raw.substring(11, 16)
          } else {
            raw.take(10).replace(':', '-')
          }
        }
        val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()?.takeIf { it.isNotEmpty() }
        val latLon = FloatArray(2)
        val locationName = if (exif.getLatLong(latLon)) {
          resolveGeoName(context, latLon[0].toDouble(), latLon[1].toDouble())
        } else {
          null
        }
        ExifSummary(capturedAt, model, locationName)
      }
    }.getOrNull()
  }

  @Suppress("DEPRECATION")
  private fun resolveGeoName(context: Context, lat: Double, lon: Double): String? {
    val key = "${(lat * 100).toInt()},${(lon * 100).toInt()}"
    geoCache[key]?.let { return it.ifBlank { null } }
    if (!Geocoder.isPresent()) return null
    val resolved = runCatching {
      val list = Geocoder(context, Locale.SIMPLIFIED_CHINESE).getFromLocation(lat, lon, 1)
      val addr = list?.firstOrNull() ?: return@runCatching ""
      val city = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: ""
      val district = addr.subLocality ?: ""
      listOfNotNull(city.takeIf { it.isNotBlank() }, district.takeIf { it.isNotBlank() && it != city })
        .joinToString(" · ")
    }.getOrDefault("")
    if (resolved.isNotBlank() || !Geocoder.isPresent()) {
      geoCache[key] = resolved
    } else {
      geoCache.putIfAbsent(key, "")
    }
    return resolved.ifBlank { null }
  }
}
