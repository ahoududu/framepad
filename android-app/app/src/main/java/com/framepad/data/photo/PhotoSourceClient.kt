package com.framepad.data.photo

import com.framepad.data.network.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory

class PhotoSourceClient(
  private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true },
  private val client: OkHttpClient = HttpClientFactory.shared
) {
  private val imageExts = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic")
  private val videoExts = setOf("mp4", "mov", "m4v", "webm", "3gp")

  suspend fun loadCatalog(
    protocol: PhotoProtocol,
    baseUrl: String,
    username: String,
    passwordOrApiKey: String,
    sortOrder: PhotoSortOrder = PhotoSortOrder.SHUFFLE,
    includeVideos: Boolean = true,
    filterText: String = "",
    clientId: String = "",
    localScanner: (() -> PhotoLibraryState)? = null
  ): PhotoLibraryState = withContext(Dispatchers.IO) {
    if (protocol == PhotoProtocol.LOCAL_DEVICE) {
      val scanned = localScanner?.invoke() ?: PhotoLibraryState(
        sourceLabel = protocol.label,
        statusMessage = "未授权访问平板本机相册"
      )
      return@withContext applySort(scanned, sortOrder)
    }

    val rawUrl = baseUrl.trim().trimEnd('/')
    if (rawUrl.isEmpty()) {
      return@withContext PhotoLibraryState()
    }
    val normalized = if (rawUrl.startsWith("http://", true) || rawUrl.startsWith("https://", true)) {
      rawUrl
    } else {
      "http://$rawUrl"
    }

    return@withContext runCatching {
      val state = when (protocol) {
        PhotoProtocol.WEBDAV -> scanWebDav(normalized, username, passwordOrApiKey, includeVideos)
        PhotoProtocol.IMMICH -> loadImmichRandom(normalized, passwordOrApiKey, includeVideos)
        PhotoProtocol.HTTP_INDEX -> loadHttpIndex(normalized, username, passwordOrApiKey, includeVideos, filterText, clientId)
        PhotoProtocol.LOCAL_DEVICE -> PhotoLibraryState()
      }
      applySort(state, sortOrder)
    }.getOrElse { ex ->
      PhotoLibraryState(
        items = emptyList(),
        sourceLabel = protocol.label,
        statusMessage = "照片源加载失败：${ex.message ?: "未知错误"}"
      )
    }
  }

  private fun applySort(state: PhotoLibraryState, sortOrder: PhotoSortOrder): PhotoLibraryState {
    if (state.items.isEmpty()) return state
    val sorted = when (sortOrder) {
      PhotoSortOrder.SHUFFLE -> state.items.shuffled()
      PhotoSortOrder.SEQUENTIAL -> state.items.sortedBy { it.title.lowercase() }
    }
    return state.copy(items = sorted)
  }

  private fun scanWebDav(baseUrl: String, user: String, pass: String, includeVideos: Boolean): PhotoLibraryState {
    val auth = if (user.isNotBlank() || pass.isNotBlank()) Credentials.basic(user, pass) else null
    val headers = auth?.let { mapOf("Authorization" to it) } ?: emptyMap()
    val queue = ArrayDeque<Pair<String, Int>>()
    queue.add(baseUrl to 0)
    val visited = mutableSetOf<String>()
    val found = mutableListOf<PhotoItem>()
    val propBody = """<?xml version="1.0" encoding="utf-8" ?><D:propfind xmlns:D="DAV:"><D:prop><D:resourcetype/><D:displayname/><D:getcontenttype/></D:prop></D:propfind>"""
      .toRequestBody("application/xml; charset=utf-8".toMediaType())

    while (queue.isNotEmpty() && found.size < 300 && visited.size < 40) {
      val (dirUrl, depth) = queue.removeFirst()
      val dirKey = dirUrl.trimEnd('/')
      if (!visited.add(dirKey)) continue

      val reqBuilder = Request.Builder()
        .url("$dirKey/")
        .method("PROPFIND", propBody)
        .header("Depth", "1")
      auth?.let { reqBuilder.header("Authorization", it) }

      client.newCall(reqBuilder.build()).execute().use { resp ->
        if (!resp.isSuccessful && resp.code != 207) error("WebDAV HTTP ${resp.code}")
        val xml = resp.body?.string().orEmpty()
        val entries = parseWebDavXml(xml, dirKey)
        for (entry in entries) {
          val resolved = resolveUrl(dirKey, entry.href) ?: continue
          if (resolved.trimEnd('/') == dirKey) continue
          if (entry.isCollection) {
            if (depth < 2) queue.add(resolved to (depth + 1))
          } else {
            val mediaType = detectMediaType(resolved, entry.contentType, includeVideos)
            if (mediaType != null) {
              val fileName = decodeLastSegment(resolved)
              found.add(
                PhotoItem(
                  id = resolved,
                  url = resolved,
                  title = fileName,
                  subtitle = extractFolderLabel(resolved),
                  headers = headers,
                  mediaType = mediaType,
                  capturedAt = parseFilenameCaptureTime(fileName)
                )
              )
            }
          }
        }
      }
    }

    return PhotoLibraryState(
      items = found.shuffled(),
      sourceLabel = "WebDAV",
      statusMessage = if (found.isEmpty()) "WebDAV 未扫描到媒体文件" else "WebDAV 已索引 ${found.size} 项媒体"
    )
  }

  private fun loadImmichRandom(baseUrl: String, apiKey: String, includeVideos: Boolean = false): PhotoLibraryState {
    val headers = if (apiKey.isNotBlank()) mapOf("x-api-key" to apiKey.trim()) else emptyMap()
    val reqBuilder = Request.Builder().url("$baseUrl/api/assets/random?count=40").get()
    headers.forEach { (k, v) -> reqBuilder.header(k, v) }

    client.newCall(reqBuilder.build()).execute().use { resp ->
      if (!resp.isSuccessful) error("Immich HTTP ${resp.code}")
      val body = resp.body?.string().orEmpty()
      val dtos = json.decodeFromString<List<ImmichAssetDto>>(body)
      val items = dtos.filter {
        it.type.equals("IMAGE", ignoreCase = true) ||
          it.type.isBlank() ||
          (includeVideos && it.type.equals("VIDEO", ignoreCase = true))
      }
        .map { dto ->
          val isVideo = dto.type.equals("VIDEO", ignoreCase = true)
          val mediaUrl = if (isVideo) "$baseUrl/api/assets/${dto.id}/video/playback" else "$baseUrl/api/assets/${dto.id}/thumbnail?size=preview"
          val datePart = dto.fileCreatedAt.take(10)
          val timePart = if (dto.fileCreatedAt.length >= 16) dto.fileCreatedAt.substring(11, 16) else ""
          val capturedAt = listOfNotNull(datePart.ifBlank { null }, timePart.ifBlank { null }).joinToString(" ")
          val city = dto.exifInfo?.city?.takeIf { it.isNotBlank() }
          val state = dto.exifInfo?.state?.takeIf { it.isNotBlank() && it != city }
          val locationName = listOfNotNull(state, city).joinToString(" · ")
          val sub = listOfNotNull(datePart.ifBlank { null }, city).joinToString(" · ")
          PhotoItem(
            id = dto.id,
            url = mediaUrl,
            title = dto.originalFileName.ifBlank { dto.id },
            subtitle = sub.ifBlank { "Immich 相册" },
            headers = headers,
            mediaType = if (isVideo) MediaType.VIDEO else MediaType.IMAGE,
            capturedAt = capturedAt,
            locationName = locationName.ifBlank { city.orEmpty() },
            cameraModel = dto.exifInfo?.model?.trim().orEmpty()
          )
        }
      return PhotoLibraryState(
        items = items,
        sourceLabel = "Immich",
        statusMessage = if (items.isEmpty()) "Immich 返回空相册" else "Immich 已加载 ${items.size} 张预览图"
      )
    }
  }

  private fun loadHttpIndex(
    url: String,
    user: String,
    pass: String,
    includeVideos: Boolean,
    filterText: String = "",
    clientId: String = ""
  ): PhotoLibraryState {
    val auth = if (user.isNotBlank() || pass.isNotBlank()) Credentials.basic(user, pass) else null
    val headers = auth?.let { mapOf("Authorization" to it) } ?: emptyMap()
    detectMediaType(url, null, includeVideos)?.let { singleType ->
      val title = decodeLastSegment(url)
      return PhotoLibraryState(
        items = listOf(
          PhotoItem(
            id = url,
            url = url,
            title = title,
            subtitle = if (singleType == MediaType.VIDEO) "直连视频" else "直连图片",
            headers = headers,
            mediaType = singleType,
            capturedAt = parseFilenameCaptureTime(title)
          )
        ),
        sourceLabel = if (singleType == MediaType.VIDEO) "HTTP 视频" else "HTTP 图片",
        statusMessage = "已加载单个 HTTP 媒体"
      )
    }

    val reqUrl = buildFilteredHttpIndexUrl(url, filterText, clientId)
    val reqBuilder = Request.Builder().url(reqUrl).get()
    auth?.let { reqBuilder.header("Authorization", it) }
    client.newCall(reqBuilder.build()).execute().use { resp ->
      if (!resp.isSuccessful) error("HTTP ${resp.code}")
      val contentType = resp.header("Content-Type").orEmpty()
      val totalPhotosHdr = resp.header("X-FramePad-Total-Photos")?.toIntOrNull()
      val deckProgHdr = resp.header("X-FramePad-Deck-Progress").orEmpty()
      val body = resp.body?.string().orEmpty()
      val items = mutableListOf<PhotoItem>()
      val parsedUri = runCatching { URI(url) }.getOrNull()
      val rawPath = parsedUri?.path.orEmpty()
      val baseDir = when {
        rawPath.isEmpty() || rawPath == "/" -> url.trimEnd('/')
        rawPath.endsWith("/") -> url.trimEnd('/')
        rawPath.substringAfterLast('/').contains('.') -> url.substringBeforeLast('/')
        else -> url.trimEnd('/')
      }

      if (contentType.contains("text/html", ignoreCase = true) || body.contains("<a ", ignoreCase = true)) {
        val hrefRegex = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        hrefRegex.findAll(body).forEach { match ->
          val href = match.groupValues[1]
          if (href.startsWith("?") || href == "../") return@forEach
          val resolved = resolveUrl(baseDir, href) ?: return@forEach
          val mediaType = detectMediaType(resolved, null, includeVideos)
          if (mediaType != null) {
            val title = decodeLastSegment(resolved)
            items.add(
              PhotoItem(
                id = resolved,
                url = resolved,
                title = title,
                subtitle = extractFolderLabel(resolved),
                headers = headers,
                mediaType = mediaType,
                capturedAt = parseFilenameCaptureTime(title)
              )
            )
          }
        }
      } else {
        body.lineSequence()
          .map { it.trim() }
          .filter { it.isNotEmpty() && !it.startsWith("#") }
          .take(500)
          .forEach { line ->
            val resolved = if (line.startsWith("http://", true) || line.startsWith("https://", true)) {
              line
            } else {
              "$baseDir/${line.trimStart('/')}"
            }
            val mediaType = detectMediaType(resolved, null, includeVideos)
            if (mediaType != null) {
              val title = decodeLastSegment(resolved)
              items.add(
                PhotoItem(
                  id = resolved,
                  url = resolved,
                  title = title,
                  subtitle = extractFolderLabel(resolved),
                  headers = headers,
                  mediaType = mediaType,
                  capturedAt = parseFilenameCaptureTime(title)
                )
              )
            }
          }
      }

      val distinct = items.distinctBy { it.url }.take(1000)
      val vidCnt = distinct.count { it.mediaType == MediaType.VIDEO }
      val imgCnt = distinct.size - vidCnt
      val totalSuffix = when {
        totalPhotosHdr != null && deckProgHdr.isNotBlank() -> " · 全库 $totalPhotosHdr 照 (进度 $deckProgHdr)"
        totalPhotosHdr != null -> " · 全库 $totalPhotosHdr 照"
        else -> ""
      }
      val msg = when {
        distinct.isEmpty() -> "未在 HTTP 索引中发现媒体文件"
        vidCnt > 0 -> "已抽选 $imgCnt 照 · $vidCnt 视频$totalSuffix"
        else -> "已抽选 $imgCnt 张照片$totalSuffix"
      }
      return PhotoLibraryState(
        items = distinct,
        sourceLabel = if (vidCnt > 0) "照片与视频" else "HTTP 索引",
        statusMessage = msg
      )
    }
  }

  internal fun parseWebDavXml(xml: String, baseDir: String): List<WebDavEntry> {
    if (xml.isBlank()) return emptyList()
    val results = mutableListOf<WebDavEntry>()
    val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
    val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(xml)))
    val responses = doc.getElementsByTagNameNS("*", "response")
    val fallbackResponses = if (responses.length == 0) doc.getElementsByTagName("response") else responses

    for (i in 0 until fallbackResponses.length) {
      val respElem = fallbackResponses.item(i) as? org.w3c.dom.Element ?: continue
      val href = findFirstTagText(respElem, "href")
      if (href.isBlank() || href.trimEnd('/') == baseDir.trimEnd('/')) continue
      val hasCollection = respElem.getElementsByTagNameNS("*", "collection").length > 0 ||
        respElem.getElementsByTagName("collection").length > 0
      val contentType = findFirstTagText(respElem, "getcontenttype")
      results.add(WebDavEntry(href, hasCollection, contentType))
    }
    return results
  }

  private fun findFirstTagText(parent: org.w3c.dom.Element, localName: String): String {
    val nsList = parent.getElementsByTagNameNS("*", localName)
    if (nsList.length > 0) return nsList.item(0)?.textContent?.trim().orEmpty()
    val plainList = parent.getElementsByTagName(localName)
    if (plainList.length > 0) return plainList.item(0)?.textContent?.trim().orEmpty()
    return ""
  }

  private fun resolveUrl(baseUrl: String, href: String): String? {
    return runCatching {
      val base = URI(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
      val safeHref = href.trim().replace(" ", "%20").replace("[", "%5B").replace("]", "%5D")
      base.resolve(safeHref).toString()
    }.getOrNull()
  }

  private fun detectMediaType(url: String, contentType: String?, includeVideos: Boolean): MediaType? {
    if (contentType != null) {
      if (contentType.startsWith("image/", ignoreCase = true)) return MediaType.IMAGE
      if (includeVideos && contentType.startsWith("video/", ignoreCase = true)) return MediaType.VIDEO
    }
    val cleanPath = url.substringBefore('?').substringBefore('#')
    val ext = cleanPath.substringAfterLast('.', "").lowercase()
    return when {
      ext in imageExts -> MediaType.IMAGE
      includeVideos && ext in videoExts -> MediaType.VIDEO
      else -> null
    }
  }

  private fun decodeLastSegment(url: String): String {
    val seg = url.substringBefore('?').trimEnd('/').substringAfterLast('/')
    return runCatching { URLDecoder.decode(seg, "UTF-8") }.getOrDefault(seg)
  }

  private fun extractFolderLabel(url: String): String {
    val path = runCatching { URI(url).path }.getOrNull().orEmpty().trim('/')
    val parts = path.split('/').filter { it.isNotBlank() }
    return if (parts.size >= 2) {
      runCatching { URLDecoder.decode(parts[parts.size - 2], "UTF-8") }.getOrDefault(parts[parts.size - 2])
    } else {
      "网络相册"
    }
  }

  suspend fun fetchMediaMeta(
    sourceBaseUrl: String,
    mediaUrl: String,
    headers: Map<String, String> = emptyMap()
  ): PhotoMetaDto? = withContext(Dispatchers.IO) {
    val encodedMedia = URLEncoder.encode(mediaUrl, "UTF-8")
    val candidates = buildMetaEndpointCandidates(sourceBaseUrl, mediaUrl)
    for (endpoint in candidates) {
      val reqBuilder = Request.Builder().url("$endpoint?url=$encodedMedia").get()
      headers.forEach { (k, v) -> reqBuilder.header(k, v) }
      val parsed = runCatching {
        client.newCall(reqBuilder.build()).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          val body = resp.body?.string().orEmpty()
          if (body.isBlank() || !body.trimStart().startsWith("{")) return@use null
          json.decodeFromString<PhotoMetaDto>(body)
        }
      }.getOrNull()
      if (parsed != null) return@withContext parsed
    }
    null
  }

  private fun buildMetaEndpointCandidates(sourceBaseUrl: String, mediaUrl: String): List<String> {
    val candidates = linkedSetOf<String>()
    val cleanSource = sourceBaseUrl.trim().trimEnd('/')
    if (cleanSource.startsWith("http://", true) || cleanSource.startsWith("https://", true)) {
      val base = when {
        cleanSource.endsWith("/photos.txt", true) ||
          cleanSource.endsWith("/photos.json", true) ||
          cleanSource.endsWith("/index.json", true) -> cleanSource.substringBeforeLast('/')
        else -> cleanSource
      }
      if (base.isNotBlank()) candidates.add("$base/meta")
    }
    runCatching {
      val uri = URI(mediaUrl)
      val scheme = uri.scheme
      val authority = uri.rawAuthority
      if (!scheme.isNullOrBlank() && !authority.isNullOrBlank()) {
        val mediaIdx = uri.rawPath.orEmpty().indexOf("/media/")
        if (mediaIdx > 0) {
          val prefix = uri.rawPath.substring(0, mediaIdx)
          candidates.add("$scheme://$authority$prefix/meta")
        }
        candidates.add("$scheme://$authority/meta")
      }
    }
    return candidates.toList()
  }

  private fun buildFilteredHttpIndexUrl(baseUrl: String, filterText: String, clientId: String = ""): String {
    val cleanFilter = filterText.trim()
    val lower = baseUrl.substringBefore('?').lowercase()
    val supportsQuery = lower.endsWith("photos.txt") || lower.endsWith("/framepad-photos")
    if (!supportsQuery) return baseUrl
    val params = mutableListOf<String>()
    val cleanClient = clientId.trim().take(40)
    if (cleanClient.isNotEmpty()) {
      params.add("client=${URLEncoder.encode(cleanClient, "UTF-8")}")
    }
    val hasExplicitFilter = cleanFilter.isNotEmpty() &&
      cleanFilter != "★" && cleanFilter != "⭐" && cleanFilter != "收藏" &&
      !cleanFilter.equals("fav", ignoreCase = true) &&
      !cleanFilter.equals("type:video", ignoreCase = true) && cleanFilter != "仅视频"
    if (hasExplicitFilter) {
      when {
        isOnThisDayFilter(cleanFilter) -> {
          val mmdd = LocalDate.now().format(DateTimeFormatter.ofPattern("MMdd"))
          params.add("mmdd=$mmdd")
        }
        cleanFilter.startsWith("loc:", ignoreCase = true) -> {
          val loc = cleanFilter.substring(4).trim()
          params.add("loc=${URLEncoder.encode(loc, "UTF-8")}")
        }
        else -> {
          params.add("q=${URLEncoder.encode(cleanFilter, "UTF-8")}")
        }
      }
    }
    if (params.isEmpty()) return baseUrl
    val sep = if ('?' in baseUrl) '&' else '?'
    return "$baseUrl$sep${params.joinToString("&")}"
  }

  suspend fun fetchCachedCities(sourceBaseUrl: String, headers: Map<String, String> = emptyMap()): List<CityFootprint> =
    withContext(Dispatchers.IO) {
      val endpoints = buildEndpointCandidatesFor(sourceBaseUrl, "", "cities")
      for (ep in endpoints) {
        val reqBuilder = Request.Builder().url(ep).get()
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        val parsed = runCatching {
          client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            json.decodeFromString<CitiesResponseDto>(body).cities.map { CityFootprint(it.name, it.count) }
          }
        }.getOrNull()
        if (parsed != null) return@withContext parsed
      }
      emptyList()
    }

  private fun buildEndpointCandidatesFor(sourceBaseUrl: String, mediaUrl: String, suffixPath: String): List<String> {
    val candidates = linkedSetOf<String>()
    val cleanSource = sourceBaseUrl.trim().trimEnd('/')
    if (cleanSource.startsWith("http://", true) || cleanSource.startsWith("https://", true)) {
      val base = when {
        cleanSource.endsWith("/photos.txt", true) ||
          cleanSource.endsWith("/photos.json", true) ||
          cleanSource.endsWith("/index.json", true) -> cleanSource.substringBeforeLast('/')
        else -> cleanSource
      }
      if (base.isNotBlank()) candidates.add("$base/$suffixPath")
    }
    if (mediaUrl.isNotBlank()) {
      runCatching {
        val uri = URI(mediaUrl)
        val scheme = uri.scheme
        val authority = uri.rawAuthority
        if (!scheme.isNullOrBlank() && !authority.isNullOrBlank()) {
          val mediaIdx = uri.rawPath.orEmpty().indexOf("/media/")
          if (mediaIdx > 0) {
            val prefix = uri.rawPath.substring(0, mediaIdx)
            candidates.add("$scheme://$authority$prefix/$suffixPath")
          }
          candidates.add("$scheme://$authority/$suffixPath")
        }
      }
    }
    return candidates.toList()
  }

  private fun parseFilenameCaptureTimeOrBlank(nameOrUrl: String): String = parseFilenameCaptureTime(nameOrUrl)

  @Serializable
  data class PhotoMetaDto(
    val capturedAt: String = "",
    val locationName: String = "",
    val cameraModel: String = "",
    val lat: Double? = null,
    val lon: Double? = null,
    val hasMotion: Boolean = false
  )

  @Serializable
  private data class CityDto(val name: String = "", val count: Int = 0)

  @Serializable
  private data class CitiesResponseDto(val ok: Boolean = false, val cities: List<CityDto> = emptyList())

  internal data class WebDavEntry(
    val href: String,
    val isCollection: Boolean,
    val contentType: String
  )

  @Serializable
  private data class ImmichAssetDto(
    val id: String = "",
    val type: String = "",
    val originalFileName: String = "",
    val fileCreatedAt: String = "",
    val exifInfo: ImmichExifDto? = null
  )

  @Serializable
  private data class ImmichExifDto(
    val city: String? = null,
    val state: String? = null,
    val model: String? = null
  )

  companion object {
    private val COMPACT_TS_REGEX = Regex("""(?:IMG|VID|PXL|MVIMG|Screenshot|WXWorkCapture|mmexport)[_-]?(20\d{2}|19\d{2})(\d{2})(\d{2})[_-](\d{2})(\d{2})\d{0,2}""", RegexOption.IGNORE_CASE)
    private val DASHED_TS_REGEX = Regex("""(20\d{2}|19\d{2})[-_.](\d{2})[-_.](\d{2})[T _-](\d{2})[:.-](\d{2})""")
    private val DATE_ONLY_REGEX = Regex("""\b(20\d{2}|19\d{2})[-_.]?(0[1-9]|1[0-2])[-_.]?(0[1-9]|[12]\d|3[01])\b""")

    fun buildMotionUrl(mediaUrl: String): String {
      return when {
        "/thumb/media/" in mediaUrl -> mediaUrl.replaceFirst("/thumb/media/", "/motion/media/")
        "/media/" in mediaUrl -> mediaUrl.replaceFirst("/media/", "/motion/media/")
        else -> ""
      }
    }

    fun isOnThisDayFilter(raw: String): Boolean {
      val norm = raw.trim()
      return norm.equals("on_this_day", ignoreCase = true) || norm == "那年今日" || norm == "🕰"
    }

    fun parseFilenameCaptureTime(nameOrUrl: String): String {
      val clean = nameOrUrl.substringBefore('?').substringAfterLast('/')
      COMPACT_TS_REGEX.find(clean)?.let { m ->
        val (y, mo, d, h, mi) = m.destructured
        return "$y-$mo-$d $h:$mi"
      }
      DASHED_TS_REGEX.find(clean)?.let { m ->
        val (y, mo, d, h, mi) = m.destructured
        return "$y-$mo-$d $h:$mi"
      }
      DATE_ONLY_REGEX.find(clean)?.let { m ->
        val (y, mo, d) = m.destructured
        return "$y-$mo-$d"
      }
      return ""
    }
  }
}
