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

enum class PhotoTransitionStyle(val label: String) {
  CROSSFADE("柔和淡入"),
  KEN_BURNS_PAN("推拉运镜"),
  ZOOM_DISSOLVE("缩放叠化"),
  SLIDE_PUSH("画册翻页")
}

enum class PhotoFrameStyle(val label: String) {
  AMBIENT_BLUR("模糊流光"),
  GALLERY_MATTE("画廊白框"),
  FILM_DARK("胶片暗房")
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
  val motionUrl: String = "",
  val width: Int = 0,
  val height: Int = 0,
  val isPortrait: Boolean = false,
  val focusX: Float = 0.5f,
  val focusY: Float = 0.42f,
  val caption: String = "",
  val isFavorite: Boolean = false,
  val burstGroup: String = "",
  val thumbUrl: String = "",
  val transcodeUrl: String = "",
  val relPath: String = ""
)

data class CityFootprint(
  val name: String,
  val count: Int
)

data class PhotoStoryItem(
  val id: String,
  val title: String,
  val subtitle: String = "",
  val yearMonth: String = "",
  val locationName: String = "",
  val count: Int = 0,
  val coverUrl: String = "",
  val filterExpr: String = ""
)

data class PhotoTimelineBucket(
  val ym: String,
  val count: Int
)

data class PhotoPinNotice(
  val targetClient: String = "",
  val mediaRel: String = "",
  val mediaUrl: String = "",
  val caption: String = "",
  val sender: String = "",
  val expiresAtSec: Double = 0.0
)

data class PhotoFlaggedItem(
  val rel: String,
  val reason: String,
  val thumbUrl: String
)

data class PhotoSharedState(
  val favorites: List<String> = emptyList(),
  val favoriteUrls: List<String> = emptyList(),
  val hidden: List<String> = emptyList(),
  val hiddenUrls: List<String> = emptyList(),
  val captions: Map<String, String> = emptyMap(),
  val flaggedNonScenic: List<PhotoFlaggedItem> = emptyList(),
  val pinned: PhotoPinNotice? = null
)

data class BgmTrack(
  val name: String,
  val url: String,
  val headers: Map<String, String> = emptyMap()
)

data class PhotoLibraryState(
  val items: List<PhotoItem> = emptyList(),
  val sourceLabel: String = "本地预览",
  val statusMessage: String = "未配置照片源，使用内置动态画布",
  val pinned: PhotoPinNotice? = null
)
