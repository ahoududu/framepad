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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.xml.XMLConstants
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
    preferRichFeed: Boolean = false,
    filterNonScenic: Boolean = true,
    collapseBursts: Boolean = true,
    onThisDayWindowDays: Int = 3,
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
      var skipResort = false
      val state = when (protocol) {
        PhotoProtocol.WEBDAV -> scanWebDav(normalized, username, passwordOrApiKey, includeVideos)
        PhotoProtocol.IMMICH -> loadImmichRandom(normalized, passwordOrApiKey, includeVideos)
        PhotoProtocol.HTTP_INDEX -> {
          val rich = if (preferRichFeed) {
            tryLoadRichFeed(normalized, username, passwordOrApiKey, includeVideos, filterText, clientId, filterNonScenic, collapseBursts, onThisDayWindowDays, sortOrder)
          } else null
          if (rich != null) {
            skipResort = true
            rich
          } else {
            loadHttpIndex(normalized, username, passwordOrApiKey, includeVideos, filterText, clientId, filterNonScenic, collapseBursts, onThisDayWindowDays)
          }
        }
        PhotoProtocol.LOCAL_DEVICE -> PhotoLibraryState()
      }
      if (skipResort) state else applySort(state, sortOrder)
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
      val dirKey = dirUrl.substringBefore('?').trimEnd('/')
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
          val localDt = runCatching {
            Instant.parse(dto.fileCreatedAt)
              .atZone(ZoneId.systemDefault())
              .toLocalDateTime()
          }.getOrNull()
          val datePart = localDt?.toLocalDate()?.toString() ?: dto.fileCreatedAt.take(10)
          val timePart = localDt?.let { String.format("%02d:%02d", it.hour, it.minute) }
            ?: if (dto.fileCreatedAt.length >= 16) dto.fileCreatedAt.substring(11, 16) else ""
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

  private fun tryLoadRichFeed(
    url: String,
    user: String,
    pass: String,
    includeVideos: Boolean,
    filterText: String,
    clientId: String,
    filterNonScenic: Boolean,
    collapseBursts: Boolean,
    onThisDayWindowDays: Int,
    sortOrder: PhotoSortOrder
  ): PhotoLibraryState? {
    val cleanUrl = url.substringBefore('?')
    val lower = cleanUrl.lowercase()
    val feedBase = when {
      lower.endsWith("/feed") -> cleanUrl
      lower.endsWith("/photos.txt") -> cleanUrl.substringBeforeLast('/') + "/feed"
      lower.endsWith("/framepad-photos") -> "$cleanUrl/feed"
      else -> return null
    }
    val auth = if (user.isNotBlank() || pass.isNotBlank()) Credentials.basic(user, pass) else null
    val headers = auth?.let { mapOf("Authorization" to it) } ?: emptyMap()
    val reqUrl = buildFeedQueryUrl(
      feedBase,
      filterText = filterText,
      clientId = clientId,
      includeVideos = includeVideos,
      filterNonScenic = filterNonScenic,
      collapseBursts = collapseBursts,
      onThisDayWindowDays = onThisDayWindowDays,
      sortOrder = sortOrder
    )
    return runCatching {
      val reqBuilder = Request.Builder().url(reqUrl).get()
      auth?.let { reqBuilder.header("Authorization", it) }
      client.newCall(reqBuilder.build()).execute().use { resp ->
        if (!resp.isSuccessful) return@use null
        val body = resp.body?.string().orEmpty()
        if (!body.trimStart().startsWith("{")) return@use null
        val dto = json.decodeFromString<FeedResponseDto>(body)
        if (!dto.ok) return@use null
        val mapped = dto.items.mapNotNull { it.toPhotoItem(headers, includeVideos) }
        val vidCnt = mapped.count { it.mediaType == MediaType.VIDEO }
        val imgCnt = mapped.size - vidCnt
        val prog = if (dto.deckProgress.isNotBlank()) " · 全库 ${dto.totalPhotos} 照 (进度 ${dto.deckProgress})" else if (dto.totalPhotos > 0) " · 全库 ${dto.totalPhotos} 照" else ""
        val msg = when {
          mapped.isEmpty() -> "当前过滤条件下暂无匹配媒体"
          vidCnt > 0 -> "已抽选 $imgCnt 照 · $vidCnt 视频$prog"
          else -> "已抽选 $imgCnt 张照片$prog"
        }
        PhotoLibraryState(
          items = mapped,
          sourceLabel = if (vidCnt > 0) "照片与视频" else "智能相册",
          statusMessage = msg,
          pinned = dto.pinned?.toModel()
        )
      }
    }.getOrNull()
  }

  private fun loadHttpIndex(
    url: String,
    user: String,
    pass: String,
    includeVideos: Boolean,
    filterText: String = "",
    clientId: String = "",
    filterNonScenic: Boolean = true,
    collapseBursts: Boolean = true,
    onThisDayWindowDays: Int = 3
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

    val reqUrl = buildFilteredHttpIndexUrl(url, filterText, clientId, filterNonScenic, collapseBursts, onThisDayWindowDays)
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
      val lastSeg = rawPath.substringAfterLast('/')
      val lastExt = lastSeg.substringAfterLast('.', "").lowercase()
      val isFileUrl = lastSeg.contains('.') && lastExt in (imageExts + videoExts + setOf("txt", "json", "html", "htm"))
      val baseNoQuery = url.substringBefore('?')
      val baseDir = when {
        rawPath.isEmpty() || rawPath == "/" -> baseNoQuery.trimEnd('/')
        rawPath.endsWith("/") -> baseNoQuery.trimEnd('/')
        isFileUrl -> baseNoQuery.substringBeforeLast('/')
        else -> baseNoQuery.trimEnd('/')
      }

      if (contentType.contains("text/html", ignoreCase = true) || body.contains("<a ", ignoreCase = true)) {
        val hrefRegex = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        hrefRegex.findAll(body).forEach { match ->
          val href = match.groupValues[1]
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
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
          .mapNotNull { line ->
            val resolved = if (line.startsWith("http://", true) || line.startsWith("https://", true)) {
              line
            } else {
              "$baseDir/${line.trimStart('/')}"
            }
            val mediaType = detectMediaType(resolved, null, includeVideos) ?: return@mapNotNull null
            val title = decodeLastSegment(resolved)
            PhotoItem(
              id = resolved,
              url = resolved,
              title = title,
              subtitle = extractFolderLabel(resolved),
              headers = headers,
              mediaType = mediaType,
              capturedAt = parseFilenameCaptureTime(title)
            )
          }
          .distinctBy { it.url }
          .take(1000)
          .forEach { items.add(it) }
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
    val dbf = DocumentBuilderFactory.newInstance().apply {
      isNamespaceAware = true
      runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
      runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
      runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
      runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
      isExpandEntityReferences = false
    }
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
      val safeHref = href.trim()
        .replace(" ", "%20")
        .replace("[", "%5B")
        .replace("]", "%5D")
        .replace("#", "%23")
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
    val cleanSource = sourceBaseUrl.trim().substringBefore('?').trimEnd('/')
    if (cleanSource.startsWith("http://", true) || cleanSource.startsWith("https://", true)) {
      val base = when {
        cleanSource.endsWith("/photos.txt", true) ||
          cleanSource.endsWith("/photos.json", true) ||
          cleanSource.endsWith("/index.json", true) ||
          cleanSource.endsWith("/feed", true) -> cleanSource.substringBeforeLast('/')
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

  private fun buildFeedQueryUrl(
    feedBase: String,
    filterText: String,
    clientId: String,
    includeVideos: Boolean,
    filterNonScenic: Boolean,
    collapseBursts: Boolean,
    onThisDayWindowDays: Int,
    sortOrder: PhotoSortOrder
  ): String {
    val params = buildFilterQueryParams(filterText, clientId, filterNonScenic, collapseBursts, onThisDayWindowDays)
    params.add("video=${if (includeVideos) 1 else 0}")
    params.add("order=${if (sortOrder == PhotoSortOrder.SEQUENTIAL) "seq" else "shuffle"}")
    val sep = if ('?' in feedBase) '&' else '?'
    return "$feedBase$sep${params.joinToString("&")}"
  }

  private fun buildFilterQueryParams(
    filterText: String,
    clientId: String,
    filterNonScenic: Boolean,
    collapseBursts: Boolean,
    onThisDayWindowDays: Int
  ): MutableList<String> {
    val cleanFilter = filterText.trim()
    val params = mutableListOf<String>()
    val cleanClient = clientId.trim().take(40)
    if (cleanClient.isNotEmpty()) {
      params.add("client=${URLEncoder.encode(cleanClient, "UTF-8")}")
    }
    if (!filterNonScenic) params.add("include_non_scenic=1")
    if (!collapseBursts) params.add("collapse_bursts=0")
    val isFavFilter = cleanFilter == "★" || cleanFilter == "⭐" || cleanFilter == "收藏" || cleanFilter.equals("fav", ignoreCase = true)
    if (isFavFilter) params.add("fav=1")
    val hasExplicitFilter = cleanFilter.isNotEmpty() &&
      !isFavFilter &&
      !cleanFilter.equals("type:video", ignoreCase = true) && cleanFilter != "仅视频"
    if (hasExplicitFilter) {
      when {
        isOnThisDayFilter(cleanFilter) -> {
          val mmdd = LocalDate.now().format(DateTimeFormatter.ofPattern("MMdd"))
          params.add("mmdd=$mmdd")
          params.add("window=${onThisDayWindowDays.coerceIn(0, 15)}")
        }
        cleanFilter.startsWith("ym:", ignoreCase = true) -> {
          val body = cleanFilter.substring(3).trim()
          if ("|loc:" in body) {
            val ym = body.substringBefore("|loc:").trim()
            val loc = body.substringAfter("|loc:").trim()
            if (ym.isNotEmpty()) params.add("ym=${URLEncoder.encode(ym, "UTF-8")}")
            if (loc.isNotEmpty()) params.add("loc=${URLEncoder.encode(loc, "UTF-8")}")
          } else {
            params.add("ym=${URLEncoder.encode(body, "UTF-8")}")
          }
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
    return params
  }

  private fun buildFilteredHttpIndexUrl(
    baseUrl: String,
    filterText: String,
    clientId: String = "",
    filterNonScenic: Boolean = true,
    collapseBursts: Boolean = true,
    onThisDayWindowDays: Int = 3
  ): String {
    val lower = baseUrl.substringBefore('?').lowercase()
    val supportsQuery = lower.endsWith("photos.txt") || lower.endsWith("/framepad-photos")
    if (!supportsQuery) return baseUrl
    val params = buildFilterQueryParams(filterText, clientId, filterNonScenic, collapseBursts, onThisDayWindowDays)
    if (params.isEmpty()) return baseUrl
    val sep = if ('?' in baseUrl) '&' else '?'
    return "$baseUrl$sep${params.joinToString("&")}"
  }

  suspend fun fetchStories(sourceBaseUrl: String, headers: Map<String, String> = emptyMap()): Pair<List<PhotoStoryItem>, List<PhotoTimelineBucket>> =
    withContext(Dispatchers.IO) {
      for (ep in buildEndpointCandidatesFor(sourceBaseUrl, "", "stories")) {
        val reqBuilder = Request.Builder().url(ep).get()
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        val res = runCatching {
          client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val parsed = json.decodeFromString<StoriesResponseDto>(resp.body?.string().orEmpty())
            val stories = parsed.stories.map {
              PhotoStoryItem(it.id, it.title, it.subtitle, it.yearMonth, it.locationName, it.count, it.coverUrl, it.filterExpr)
            }
            val buckets = parsed.buckets.map { PhotoTimelineBucket(it.ym, it.count) }
            stories to buckets
          }
        }.getOrNull()
        if (res != null) return@withContext res
      }
      emptyList<PhotoStoryItem>() to emptyList()
    }

  suspend fun fetchTimeline(
    sourceBaseUrl: String,
    ym: String = "",
    q: String = "",
    loc: String = "",
    favOnly: Boolean = false,
    offset: Int = 0,
    limit: Int = 60,
    headers: Map<String, String> = emptyMap()
  ): Triple<Int, List<PhotoTimelineBucket>, List<PhotoItem>> = withContext(Dispatchers.IO) {
    val params = buildList {
      add("offset=${offset.coerceAtLeast(0)}")
      add("limit=${limit.coerceIn(1, 120)}")
      if (ym.isNotBlank()) add("ym=${URLEncoder.encode(ym.trim(), "UTF-8")}")
      if (q.isNotBlank()) add("q=${URLEncoder.encode(q.trim(), "UTF-8")}")
      if (loc.isNotBlank()) add("loc=${URLEncoder.encode(loc.trim(), "UTF-8")}")
      if (favOnly) add("fav=1")
    }.joinToString("&")
    for (ep in buildEndpointCandidatesFor(sourceBaseUrl, "", "timeline")) {
      val reqBuilder = Request.Builder().url("$ep?$params").get()
      headers.forEach { (k, v) -> reqBuilder.header(k, v) }
      val res = runCatching {
        client.newCall(reqBuilder.build()).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          val parsed = json.decodeFromString<TimelineResponseDto>(resp.body?.string().orEmpty())
          val buckets = parsed.buckets.map { PhotoTimelineBucket(it.ym, it.count) }
          val items = parsed.items.mapNotNull { it.toPhotoItem(headers, includeVideos = false) }
          Triple(parsed.total, buckets, items)
        }
      }.getOrNull()
      if (res != null) return@withContext res
    }
    Triple(0, emptyList(), emptyList())
  }

  suspend fun fetchSharedState(
    sourceBaseUrl: String,
    clientId: String = "",
    headers: Map<String, String> = emptyMap()
  ): PhotoSharedState? = withContext(Dispatchers.IO) {
    val suffix = if (clientId.isNotBlank()) "state?client=${URLEncoder.encode(clientId, "UTF-8")}" else "state"
    for (ep in buildEndpointCandidatesFor(sourceBaseUrl, "", suffix)) {
      val reqBuilder = Request.Builder().url(ep).get()
      headers.forEach { (k, v) -> reqBuilder.header(k, v) }
      val res = runCatching {
        client.newCall(reqBuilder.build()).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          val dto = json.decodeFromString<SharedStateResponseDto>(resp.body?.string().orEmpty())
          if (!dto.ok) return@use null
          PhotoSharedState(
            favorites = dto.favorites,
            favoriteUrls = dto.favoriteUrls,
            hidden = dto.hidden,
            hiddenUrls = dto.hiddenUrls,
            captions = dto.captions,
            flaggedNonScenic = dto.flaggedNonScenic.map { PhotoFlaggedItem(it.rel, it.reason, it.thumbUrl) },
            pinned = dto.pinned?.toModel()
          )
        }
      }.getOrNull()
      if (res != null) return@withContext res
    }
    null
  }

  suspend fun postSharedState(
    sourceBaseUrl: String,
    payloadJson: String,
    headers: Map<String, String> = emptyMap()
  ): Boolean = withContext(Dispatchers.IO) {
    for (ep in buildEndpointCandidatesFor(sourceBaseUrl, "", "state")) {
      val reqBuilder = Request.Builder()
        .url(ep)
        .post(payloadJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
      headers.forEach { (k, v) -> reqBuilder.header(k, v) }
      val ok = runCatching {
        client.newCall(reqBuilder.build()).execute().use { resp -> resp.isSuccessful }
      }.getOrDefault(false)
      if (ok) return@withContext true
    }
    false
  }

  suspend fun fetchBgmTracks(
    sourceBaseUrl: String,
    headers: Map<String, String> = emptyMap()
  ): List<BgmTrack> = withContext(Dispatchers.IO) {
    for (ep in buildEndpointCandidatesFor(sourceBaseUrl, "", "bgm")) {
      val reqBuilder = Request.Builder().url(ep).get()
      headers.forEach { (k, v) -> reqBuilder.header(k, v) }
      val tracks = runCatching {
        client.newCall(reqBuilder.build()).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          json.decodeFromString<BgmResponseDto>(resp.body?.string().orEmpty()).tracks.map { BgmTrack(it.name, it.url, headers) }
        }
      }.getOrNull()
      if (tracks != null) return@withContext tracks
    }
    emptyList()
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
    val cleanSource = sourceBaseUrl.trim().substringBefore('?').trimEnd('/')
    if (cleanSource.startsWith("http://", true) || cleanSource.startsWith("https://", true)) {
      val base = when {
        cleanSource.endsWith("/photos.txt", true) ||
          cleanSource.endsWith("/photos.json", true) ||
          cleanSource.endsWith("/index.json", true) ||
          cleanSource.endsWith("/feed", true) -> cleanSource.substringBeforeLast('/')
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
    val hasMotion: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val isPortrait: Boolean = false,
    val focusX: Float = 0.5f,
    val focusY: Float = 0.42f,
    val caption: String = "",
    val isFavorite: Boolean = false
  )

  @Serializable
  private data class FeedItemDto(
    val rel: String = "",
    val url: String = "",
    val thumbUrl: String = "",
    val transcodeUrl: String = "",
    val title: String = "",
    val subtitle: String = "",
    val mediaType: String = "IMAGE",
    val capturedAt: String = "",
    val locationName: String = "",
    val cameraModel: String = "",
    val hasMotion: Boolean = false,
    val motionUrl: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val isPortrait: Boolean = false,
    val focusX: Float = 0.5f,
    val focusY: Float = 0.42f,
    val caption: String = "",
    val isFavorite: Boolean = false,
    val burstGroup: String = ""
  ) {
    fun toPhotoItem(headers: Map<String, String>, includeVideos: Boolean): PhotoItem? {
      val mt = if (mediaType.equals("VIDEO", true)) MediaType.VIDEO else MediaType.IMAGE
      if (mt == MediaType.VIDEO && !includeVideos) return null
      if (url.isBlank()) return null
      return PhotoItem(
        id = url,
        url = url,
        title = title.ifBlank { url.substringAfterLast('/') },
        subtitle = subtitle,
        headers = headers,
        mediaType = mt,
        capturedAt = capturedAt,
        locationName = locationName,
        cameraModel = cameraModel,
        motionUrl = motionUrl,
        width = width,
        height = height,
        isPortrait = isPortrait || (height > width && width > 0),
        focusX = focusX,
        focusY = focusY,
        caption = caption,
        isFavorite = isFavorite,
        burstGroup = burstGroup,
        thumbUrl = thumbUrl,
        transcodeUrl = transcodeUrl,
        relPath = rel
      )
    }
  }

  @Serializable
  private data class PinDto(
    val targetClient: String = "",
    val mediaRel: String = "",
    val mediaUrl: String = "",
    val caption: String = "",
    val sender: String = "",
    val expiresAt: Double = 0.0
  ) {
    fun toModel() = PhotoPinNotice(targetClient, mediaRel, mediaUrl, caption, sender, expiresAt)
  }

  @Serializable
  private data class FeedResponseDto(
    val ok: Boolean = false,
    @kotlinx.serialization.SerialName("total_photos") val totalPhotos: Int = 0,
    @kotlinx.serialization.SerialName("total_videos") val totalVideos: Int = 0,
    @kotlinx.serialization.SerialName("deck_progress") val deckProgress: String = "",
    val pinned: PinDto? = null,
    val items: List<FeedItemDto> = emptyList()
  )

  @Serializable
  private data class StoryDto(
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val yearMonth: String = "",
    val locationName: String = "",
    val count: Int = 0,
    val coverUrl: String = "",
    val filterExpr: String = ""
  )

  @Serializable
  private data class BucketDto(val ym: String = "", val count: Int = 0)

  @Serializable
  private data class StoriesResponseDto(
    val ok: Boolean = false,
    val stories: List<StoryDto> = emptyList(),
    val buckets: List<BucketDto> = emptyList()
  )

  @Serializable
  private data class TimelineResponseDto(
    val ok: Boolean = false,
    val total: Int = 0,
    val buckets: List<BucketDto> = emptyList(),
    val items: List<FeedItemDto> = emptyList()
  )

  @Serializable
  private data class FlaggedDto(val rel: String = "", val reason: String = "", val thumbUrl: String = "")

  @Serializable
  private data class SharedStateResponseDto(
    val ok: Boolean = false,
    val favorites: List<String> = emptyList(),
    val favoriteUrls: List<String> = emptyList(),
    val hidden: List<String> = emptyList(),
    val hiddenUrls: List<String> = emptyList(),
    val captions: Map<String, String> = emptyMap(),
    val flaggedNonScenic: List<FlaggedDto> = emptyList(),
    val pinned: PinDto? = null
  )

  @Serializable
  private data class BgmDto(val name: String = "", val url: String = "")

  @Serializable
  private data class BgmResponseDto(val ok: Boolean = false, val tracks: List<BgmDto> = emptyList())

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
    private val DATE_ONLY_REGEX = Regex("""(?:^|[^0-9])(20\d{2}|19\d{2})[-_.]?(0[1-9]|1[0-2])[-_.]?(0[1-9]|[12]\d|3[01])(?:[^0-9]|$)""")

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

    fun isOnThisDayMatch(capturedAt: String, today: LocalDate = LocalDate.now(), windowDays: Int = 3): Boolean {
      val m = Regex("""(?:19|20)\d{2}[-_.](\d{2})[-_.](\d{2})""").find(capturedAt) ?: return false
      val mo = m.groupValues[1].toIntOrNull() ?: return false
      val day = m.groupValues[2].toIntOrNull() ?: return false
      val win = windowDays.coerceIn(0, 15).toLong()
      // Check current, previous, and next year so Dec/Jan boundaries match, plus Feb 28 fallback for non-leap years
      for (yr in (today.year - 1)..(today.year + 1)) {
        val cand = runCatching { LocalDate.of(yr, mo, day) }
          .recoverCatching { if (mo == 2 && day == 29) LocalDate.of(yr, 2, 28) else error("invalid") }
          .getOrNull() ?: continue
        if (kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(today, cand)) <= win) {
          return true
        }
      }
      return false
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
        if (runCatching { LocalDate.of(y.toInt(), mo.toInt(), d.toInt()) }.isSuccess) {
          return "$y-$mo-$d"
        }
      }
      return ""
    }
  }
}
