package com.framepad

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File

class FramePadApp : Application(), ImageLoaderFactory {
  override fun newImageLoader(): ImageLoader {
    return ImageLoader.Builder(this)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(0.18)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(File(cacheDir, "framepad_image_cache"))
          .maxSizeBytes(1024L * 1024L * 1024L)
          .build()
      }
      .respectCacheHeaders(false)
      .build()
  }
}
