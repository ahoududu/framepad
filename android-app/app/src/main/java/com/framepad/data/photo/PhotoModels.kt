package com.framepad.data.photo

enum class PhotoProtocol(val label: String) {
  WEBDAV("WebDAV"),
  IMMICH("Immich"),
  HTTP_INDEX("HTTP 目录/索引"),
  LOCAL_DEVICE("平板本机相册")
}

enum class PhotoSortOrder(val label: String) {
  SHUFFLE("随机轮播"),
  SEQUENTIAL("按名称顺序")
}

enum class PhotoScaleMode(val label: String) {
  FIT("完整适应 (带衬底)"),
  CROP("铺满屏幕 (裁剪)")
}

enum class MediaType {
  IMAGE,
  VIDEO
}

data class PhotoItem(
  val id: String,
  val url: String,
  val title: String,
  val subtitle: String = "",
  val headers: Map<String, String> = emptyMap(),
  val mediaType: MediaType = MediaType.IMAGE,
  val capturedAt: String = "",
  val locationName: String = "",
  val cameraModel: String = "",
  val motionUrl: String = ""
)

data class CityFootprint(
  val name: String,
  val count: Int
)

data class PhotoLibraryState(
  val items: List<PhotoItem> = emptyList(),
  val sourceLabel: String = "本地预览",
  val statusMessage: String = "未配置照片源，使用内置动态画布"
)
