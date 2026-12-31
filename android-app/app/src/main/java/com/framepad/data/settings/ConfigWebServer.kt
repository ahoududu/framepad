package com.framepad.data.settings

import com.framepad.data.haos.HaosOverview
import com.framepad.data.haos.HaosPickerCategory
import com.framepad.data.photo.PhotoProtocol
import com.framepad.data.photo.PhotoScaleMode
import com.framepad.data.photo.PhotoSortOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.UUID

class ConfigWebServer(
  private val port: Int = 18080,
  private val getConfig: () -> FramePadConfig,
  private val saveConfig: suspend (FramePadConfig) -> Unit,
  private val getHaosOverview: () -> HaosOverview? = { null },
  private val onCommand: ((String, Map<String, String>) -> Unit)? = null
) {
  private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true; encodeDefaults = true }
  private val sessionCsrfToken = UUID.randomUUID().toString()
  private var serverSocket: ServerSocket? = null
  private var job: Job? = null

  val isRunning: Boolean
    get() = serverSocket != null && serverSocket?.isClosed == false

  fun start(scope: CoroutineScope): String {
    stop()
    val socket = runCatching {
      ServerSocket().apply {
        reuseAddress = true
        bind(java.net.InetSocketAddress(port))
      }
    }.getOrNull() ?: return ""
    serverSocket = socket
    job = scope.launch(Dispatchers.IO) {
      while (isActive && !socket.isClosed) {
        try {
          val client = socket.accept()
          launch {
            try {
              handleClient(client)
            } catch (ce: CancellationException) {
              runCatching { client.close() }
              throw ce
            } catch (_: Exception) {
              runCatching { client.close() }
            }
          }
        } catch (_: Exception) {
          break
        }
      }
    }
    return "http://${resolveLocalIpv4() ?: "127.0.0.1"}:$port"
  }

  fun stop() {
    job?.cancel()
    job = null
    try {
      serverSocket?.close()
    } catch (_: Exception) {
    }
    serverSocket = null
  }

  private suspend fun handleClient(client: Socket) {
    client.use { sock ->
      sock.soTimeout = 10000
      val input = BufferedInputStream(sock.getInputStream())
      val headerText = readHeaders(input) ?: return
      val lines = headerText.split("\r\n")
      val requestLine = lines.firstOrNull().orEmpty()
      val contentLengthHdr = lines
        .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
        ?.substringAfter(':')
        ?.trim()
      val contentLength = contentLengthHdr?.toIntOrNull() ?: 0
      val isChunked = lines.any {
        it.startsWith("Transfer-Encoding:", ignoreCase = true) &&
          it.contains("chunked", ignoreCase = true)
      }
      if (isChunked && contentLengthHdr == null) {
        writeJsonResponse(sock, """{"ok":false,"error":"chunked encoding unsupported"}""", 400)
        return
      }

      if (contentLength > 524_288) {
        writeJsonResponse(sock, """{"ok":false,"error":"payload too large"}""", 413)
        return
      }

      if (requestLine.startsWith("GET /favicon.ico")) {
        val out = sock.getOutputStream()
        out.write("HTTP/1.1 204 No Content\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
        out.flush()
      } else if (requestLine.startsWith("POST /api/command")) {
        if (!isAuthorized(lines, null)) {
          writeJsonResponse(sock, """{"ok":false,"error":"unauthorized"}""", 403)
          return
        }
        val body = readBody(input, contentLength)
        runCatching {
          val cmdReq = json.decodeFromString<RemoteCommandBody>(body)
          if (cmdReq.command.isBlank()) error("empty command")
          onCommand?.invoke(cmdReq.command, cmdReq.payload)
          writeJsonResponse(sock, """{"ok":true}""", 200)
        }.onFailure { ex ->
          writeJsonResponse(sock, """{"ok":false,"error":${json.encodeToString(ex.message ?: "invalid command")}}""", 400)
        }
      } else if (requestLine.startsWith("POST /api/config")) {
        if (!isAuthorized(lines, null, requireCsrfWhenAuthed = false)) {
          writeJsonResponse(sock, """{"ok":false,"error":"unauthorized"}""", 403)
          return
        }
        val body = readBody(input, contentLength)
        runCatching {
          val cur = getConfig()
          val parsed = json.decodeFromString<FramePadConfig>(body)
          val merged = parsed.copy(
            haosToken = parsed.haosToken.ifBlank { cur.haosToken },
            pveToken = parsed.pveToken.ifBlank { cur.pveToken },
            photoPassword = parsed.photoPassword.ifBlank { cur.photoPassword },
            photoHiddenUrlsJson = parsed.photoHiddenUrlsJson.takeIf { it.isNotBlank() && it != "[]" } ?: cur.photoHiddenUrlsJson,
            photoFavoritesJson = parsed.photoFavoritesJson.takeIf { it.isNotBlank() && it != "[]" } ?: cur.photoFavoritesJson,
            customEventsJson = parsed.customEventsJson.takeIf { it.isNotBlank() && it != "[]" } ?: cur.customEventsJson,
            applianceRulesJson = parsed.applianceRulesJson.takeIf { it.isNotBlank() && it != "[]" } ?: cur.applianceRulesJson,
            powerTopologyJson = parsed.powerTopologyJson.takeIf { it.isNotBlank() && it != "{}" } ?: cur.powerTopologyJson,
            haosLearnedSchemaJson = parsed.haosLearnedSchemaJson.takeIf { it.isNotBlank() && it != "{}" } ?: cur.haosLearnedSchemaJson,
            serverSyncEnabled = if (cur.serverSyncEnabled && !parsed.serverSyncEnabled && parsed.serverSyncUrl.isBlank()) true else parsed.serverSyncEnabled,
            serverSyncUrl = parsed.serverSyncUrl.ifBlank { cur.serverSyncUrl },
            serverDeviceId = parsed.serverDeviceId.ifBlank { cur.serverDeviceId },
            serverSyncToken = parsed.serverSyncToken.ifBlank { cur.serverSyncToken },
            configRevision = if (parsed.configRevision > 0) maxOf(parsed.configRevision, cur.configRevision) else cur.configRevision
          )
          saveConfig(merged)
          writeJsonResponse(sock, """{"ok":true}""", 200)
        }.onFailure { ex ->
          writeJsonResponse(sock, """{"ok":false,"error":${json.encodeToString(ex.message ?: "invalid json")}}""", 400)
        }
      } else if (requestLine.startsWith("POST /save")) {
        val body = readBody(input, contentLength)
        val params = runCatching { parseForm(body) }.getOrDefault(emptyMap())
        if (!isAuthorized(lines, params["_csrf"], requireCsrfWhenAuthed = true)) {
          writeJsonResponse(sock, """{"ok":false,"error":"unauthorized"}""", 403)
          return
        }
        val cur = getConfig()
        val proto = params["photoProtocol"]?.let { runCatching { PhotoProtocol.valueOf(it) }.getOrNull() } ?: cur.photoProtocol
        val sort = params["photoSortOrder"]?.let { runCatching { PhotoSortOrder.valueOf(it) }.getOrNull() } ?: cur.photoSortOrder
        val scale = params["photoScaleMode"]?.let { runCatching { PhotoScaleMode.valueOf(it) }.getOrNull() } ?: cur.photoScaleMode
        val mode = params["layoutMode"]?.let { runCatching { DashboardLayoutMode.valueOf(it) }.getOrNull() } ?: cur.layoutMode
        val framePos = params["stackedFramePosition"]?.let { runCatching { StackedFramePosition.valueOf(it) }.getOrNull() } ?: cur.stackedFramePosition
        val calView = params["calendarDefaultView"]?.let { runCatching { CalendarDefaultView.valueOf(it) }.getOrNull() } ?: cur.calendarDefaultView

        val updated = cur.copy(
          pcHost = params["pcHost"] ?: cur.pcHost,
          pcPort = params["pcPort"]?.toIntOrNull() ?: cur.pcPort,
          pcMacAddress = params["pcMacAddress"] ?: cur.pcMacAddress,
          omvBaseUrl = params["omvBaseUrl"] ?: cur.omvBaseUrl,
          omvWorkbenchUrl = params["omvWorkbenchUrl"] ?: cur.omvWorkbenchUrl,
          pveBaseUrl = params["pveBaseUrl"] ?: cur.pveBaseUrl,
          pveNode = params["pveNode"] ?: cur.pveNode,
          pveToken = params["pveToken"]?.takeIf { it.isNotBlank() } ?: cur.pveToken,
          pveTrustSelfSigned = params["pveTrustSelfSigned"] == "on",
          photoProtocol = proto,
          photoSortOrder = sort,
          photoScaleMode = scale,
          photoSourceUrl = params["photoSourceUrl"] ?: cur.photoSourceUrl,
          photoUsername = params["photoUsername"] ?: cur.photoUsername,
          photoPassword = params["photoPassword"]?.takeIf { it.isNotBlank() } ?: cur.photoPassword,
          photoIntervalSec = params["photoIntervalSec"]?.toIntOrNull() ?: cur.photoIntervalSec,
          photoIncludeVideos = params["photoIncludeVideos"] == "on",
          photoVideoMuted = params["photoVideoMuted"] == "on",
          photoVideoMaxSec = params["photoVideoMaxSec"]?.toIntOrNull() ?: cur.photoVideoMaxSec,
          photoUseTranscodedVideos = params["photoUseTranscodedVideos"] == "on",
          photoTranscodeMaxHeight = (params["photoTranscodeMaxHeight"]?.toIntOrNull() ?: cur.photoTranscodeMaxHeight).coerceIn(480, 1080),
          photoFilterText = params["photoFilterText"] ?: cur.photoFilterText,
          photoAutoCollage = params["photoAutoCollage"] == "on",
          photoPlayMotion = params["photoPlayMotion"] == "on",
          icsUrl = params["icsUrl"] ?: cur.icsUrl,
          calendarDefaultView = calView,
          haosBaseUrl = params["haosBaseUrl"] ?: cur.haosBaseUrl,
          haosToken = params["haosToken"]?.takeIf { it.isNotBlank() } ?: cur.haosToken,
          haosEntityIds = params["haosEntityIds"] ?: cur.haosEntityIds,
          haosTempEntityId = params["haosTempEntityId"] ?: cur.haosTempEntityId,
          haosHumidityEntityId = params["haosHumidityEntityId"] ?: cur.haosHumidityEntityId,
          haosOutdoorTempEntityId = params["haosOutdoorTempEntityId"] ?: cur.haosOutdoorTempEntityId,
          haosWeatherEntityId = params["haosWeatherEntityId"] ?: cur.haosWeatherEntityId,
          haosOccupancyEntityId = params["haosOccupancyEntityId"] ?: cur.haosOccupancyEntityId,
          haosDoorbellEntityId = params["haosDoorbellEntityId"] ?: cur.haosDoorbellEntityId,
          haosProactiveAlerts = params["haosProactiveAlerts"] == "on",
          haosChargerSwitchId = params["haosChargerSwitchId"] ?: cur.haosChargerSwitchId,
          haosFloorplanYaml = params["haosFloorplanYaml"] ?: cur.haosFloorplanYaml,
          powerTopologyJson = params["powerTopologyJson"]?.takeIf { it.isNotBlank() } ?: cur.powerTopologyJson,
          haosLearnedSchemaJson = params["haosLearnedSchemaJson"]?.takeIf { it.isNotBlank() } ?: cur.haosLearnedSchemaJson,
          autoBrightnessSchedule = params["autoBrightnessSchedule"] == "on",
          autoNightUnoccupiedMinutes = params["autoNightUnoccupiedMinutes"]?.toIntOrNull() ?: cur.autoNightUnoccupiedMinutes,
          batteryProtectionEnabled = params["batteryProtectionEnabled"] == "on",
          batteryMinPct = params["batteryMinPct"]?.toIntOrNull() ?: cur.batteryMinPct,
          batteryMaxPct = params["batteryMaxPct"]?.toIntOrNull() ?: cur.batteryMaxPct,
          pollIntervalSec = params["pollIntervalSec"]?.toIntOrNull() ?: cur.pollIntervalSec,
          cpuAlertThresholdPct = params["cpuAlertThresholdPct"]?.toIntOrNull() ?: cur.cpuAlertThresholdPct,
          tempAlertThresholdC = params["tempAlertThresholdC"]?.toIntOrNull() ?: cur.tempAlertThresholdC,
          diskAlertThresholdPct = params["diskAlertThresholdPct"]?.toIntOrNull() ?: cur.diskAlertThresholdPct,
          layoutMode = mode,
          stackedFramePosition = framePos,
          frameSplitRatio = params["frameSplitRatio"]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: cur.frameSplitRatio,
          stackedWidgetOrderCsv = params["stackedWidgetOrderCsv"] ?: cur.stackedWidgetOrderCsv,
          stackedAutoRotateEnabled = params["stackedAutoRotateEnabled"] == "on",
          stackedPinnedCount = params["stackedPinnedCount"]?.toIntOrNull() ?: cur.stackedPinnedCount,
          stackedRotatePageSize = params["stackedRotatePageSize"]?.toIntOrNull() ?: cur.stackedRotatePageSize,
          widgetRotateIntervalSec = params["widgetRotateIntervalSec"]?.toIntOrNull() ?: cur.widgetRotateIntervalSec,
          floatingTopLeftCsv = params["floatingTopLeftCsv"] ?: cur.floatingTopLeftCsv,
          floatingTopRightCsv = params["floatingTopRightCsv"] ?: cur.floatingTopRightCsv,
          floatingBottomLeftCsv = params["floatingBottomLeftCsv"] ?: cur.floatingBottomLeftCsv,
          floatingBottomRightCsv = params["floatingBottomRightCsv"] ?: cur.floatingBottomRightCsv,
          floatingBgAlpha = params["floatingBgAlpha"]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: cur.floatingBgAlpha,
          floatingCardScale = params["floatingCardScale"]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: cur.floatingCardScale,
          uiScale = params["uiScale"]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: cur.uiScale,
          floatingAutoRotate = params["floatingAutoRotate"] == "on",
          floatingShowPhotoMeta = params["floatingShowPhotoMeta"] == "on",
          guestLockEnabled = params["guestLockEnabled"] == "on",
          serverSyncEnabled = params["serverSyncEnabled"] == "on",
          serverSyncUrl = params["serverSyncUrl"] ?: cur.serverSyncUrl,
          serverDeviceId = params["serverDeviceId"] ?: cur.serverDeviceId,
          serverSyncToken = params["serverSyncToken"]?.takeIf { it.isNotBlank() } ?: cur.serverSyncToken
        )
        saveConfig(updated)
        writeHtmlResponse(sock, renderPage(updated, saved = true))
      } else if (requestLine.startsWith("GET /api/config")) {
        val qParts = requestLine.substringAfter('?', "").substringBefore(' ').split('&')
        val querySession = qParts.firstOrNull { it.startsWith("session=") }?.substringAfter('=')
        val queryTok = qParts.firstOrNull { it.startsWith("token=") }?.substringAfter('=')
          ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
        if (!isAuthorized(lines, querySession, requireCsrfWhenAuthed = false, queryToken = queryTok)) {
          writeJsonResponse(sock, """{"ok":false,"error":"unauthorized"}""", 403)
          return
        }
        writeJsonResponse(sock, json.encodeToString(getConfig()), 200)
      } else if (requestLine.startsWith("POST /login")) {
        val body = readBody(input, contentLength)
        val params = runCatching { parseForm(body) }.getOrDefault(emptyMap())
        val expectedSync = getConfig().serverSyncToken.trim()
        val supplied = params["sync_token"].orEmpty().trim()
        if (expectedSync.isEmpty() || fixedTimeEquals(supplied, expectedSync)) {
          writeHtmlResponse(
            sock,
            renderPage(getConfig(), saved = false),
            extraHeaders = if (expectedSync.isNotEmpty()) listOf("Set-Cookie: framepad_sync=${java.net.URLEncoder.encode(expectedSync, "UTF-8")}; Path=/; HttpOnly; SameSite=Strict") else emptyList()
          )
        } else {
          writeHtmlResponse(sock, renderLoginPage(errorMsg = "sync_token 校验失败，请重试"), statusCode = 401)
        }
      } else {
        val queryToken = requestLine.substringAfter('?', "").substringBefore(' ')
          .split('&').firstOrNull { it.startsWith("token=") }?.substringAfter('=')
          ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
        val expectedSync = getConfig().serverSyncToken.trim()
        if (expectedSync.isNotEmpty() && !hasValidSyncCredential(lines, queryToken)) {
          writeHtmlResponse(sock, renderLoginPage())
        } else {
          val extra = if (expectedSync.isNotEmpty() && !queryToken.isNullOrBlank()) {
            listOf("Set-Cookie: framepad_sync=${java.net.URLEncoder.encode(expectedSync, "UTF-8")}; Path=/; HttpOnly; SameSite=Strict")
          } else emptyList()
          writeHtmlResponse(sock, renderPage(getConfig(), saved = false), extraHeaders = extra)
        }
      }
    }
  }

  private fun extractCookieSyncToken(headerLines: List<String>): String {
    val cookieLine = headerLines.firstOrNull { it.startsWith("Cookie:", ignoreCase = true) }
      ?.substringAfter(':') ?: return ""
    val pair = cookieLine.split(';').map { it.trim() }.firstOrNull { it.startsWith("framepad_sync=") } ?: return ""
    val raw = pair.substringAfter('=')
    return runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw).trim()
  }

  private fun hasValidSyncCredential(headerLines: List<String>, queryToken: String? = null): Boolean {
    val expectedSync = getConfig().serverSyncToken.trim()
    if (expectedSync.isEmpty()) return true
    val providedSync = headerLines
      .firstOrNull { it.startsWith("X-FramePad-Sync-Token:", ignoreCase = true) }
      ?.substringAfter(':')
      ?.trim()
      .orEmpty()
    if (fixedTimeEquals(providedSync, expectedSync)) return true
    if (!queryToken.isNullOrBlank() && fixedTimeEquals(queryToken.trim(), expectedSync)) return true
    val cookieTok = extractCookieSyncToken(headerLines)
    if (fixedTimeEquals(cookieTok, expectedSync)) return true
    return false
  }

  private fun isAuthorized(
    headerLines: List<String>,
    sessionToken: String?,
    requireCsrfWhenAuthed: Boolean = false,
    queryToken: String? = null
  ): Boolean {
    val expectedSync = getConfig().serverSyncToken.trim()
    if (expectedSync.isNotEmpty()) {
      if (!hasValidSyncCredential(headerLines, queryToken)) return false
      if (!requireCsrfWhenAuthed) return true
    }
    val hdrSession = headerLines
      .firstOrNull { it.startsWith("X-FramePad-Session:", ignoreCase = true) }
      ?.substringAfter(':')
      ?.trim()
      .orEmpty()
    if (fixedTimeEquals(hdrSession, sessionCsrfToken)) return true
    if (!sessionToken.isNullOrBlank() && fixedTimeEquals(sessionToken.trim(), sessionCsrfToken)) return true
    return expectedSync.isNotEmpty() && !requireCsrfWhenAuthed
  }

  private fun fixedTimeEquals(a: String, b: String): Boolean {
    if (a.isEmpty() || b.isEmpty()) return false
    return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
  }

  private fun readBody(input: BufferedInputStream, contentLength: Int): String {
    val bodyBytes = ByteArray(contentLength.coerceIn(0, 524_288))
    var offset = 0
    while (offset < bodyBytes.size) {
      val read = input.read(bodyBytes, offset, bodyBytes.size - offset)
      if (read <= 0) break
      offset += read
    }
    return String(bodyBytes, 0, offset, Charsets.UTF_8)
  }

  private fun readHeaders(input: BufferedInputStream): String? {
    val buf = ByteArray(8192)
    var total = 0
    while (total < buf.size) {
      val b = input.read()
      if (b == -1) break
      buf[total++] = b.toByte()
      if (total >= 4 &&
        buf[total - 4] == '\r'.code.toByte() &&
        buf[total - 3] == '\n'.code.toByte() &&
        buf[total - 2] == '\r'.code.toByte() &&
        buf[total - 1] == '\n'.code.toByte()
      ) {
        return String(buf, 0, total, Charsets.UTF_8)
      }
    }
    return null
  }

  private fun parseForm(body: String): Map<String, String> =
    body.split('&')
      .mapNotNull { pair ->
        val idx = pair.indexOf('=')
        if (idx <= 0) null
        else {
          val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
          val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
          k to v
        }
      }
      .toMap()

  private fun writeJsonResponse(sock: Socket, jsonBody: String, status: Int) {
    val bytes = jsonBody.toByteArray(Charsets.UTF_8)
    val out = sock.getOutputStream()
    val statusText = when (status) {
      200 -> "200 OK"
      403 -> "403 Forbidden"
      413 -> "413 Payload Too Large"
      else -> "400 Bad Request"
    }
    out.write(
      ("HTTP/1.1 $statusText\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII)
    )
    out.write(bytes)
    out.flush()
  }

  private fun writeHtmlResponse(sock: Socket, html: String, extraHeaders: List<String> = emptyList(), statusCode: Int = 200) {
    val bytes = html.toByteArray(Charsets.UTF_8)
    val out = sock.getOutputStream()
    val extra = if (extraHeaders.isEmpty()) "" else extraHeaders.joinToString("\r\n", postfix = "\r\n")
    val statusLine = if (statusCode == 401) "401 Unauthorized" else "200 OK"
    out.write(
      ("HTTP/1.1 $statusLine\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\n${extra}Connection: close\r\n\r\n").toByteArray(Charsets.US_ASCII)
    )
    out.write(bytes)
    out.flush()
  }

  private fun renderLoginPage(errorMsg: String = ""): String {
    val errHtml = if (errorMsg.isNotBlank()) "<div style='padding:10px;background:#7f1d1d;color:#fecaca;border-radius:8px;margin-bottom:14px'>$errorMsg</div>" else ""
    return """
      <!doctype html><html lang='zh-CN'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>FramePad 访问认证</title>
      <style>body{font-family:system-ui,sans-serif;background:#0f172a;color:#e2e8f0;max-width:420px;margin:70px auto;padding:0 16px}.box{border:1px solid #334155;border-radius:12px;padding:20px;background:#1e293b}input{width:100%;padding:10px;border-radius:8px;border:1px solid #475569;background:#0f172a;color:#f8fafc;box-sizing:border-box;margin-top:8px}button{margin-top:14px;width:100%;padding:10px;border:0;border-radius:8px;background:#38bdf8;color:#0f172a;font-weight:700;cursor:pointer}</style>
      </head><body><div class='box'><h3 style='margin-top:0'>FramePad 网页配参台认证</h3>$errHtml
      <form method='POST' action='/login'>
        <label>请输入同步密钥 (sync_token)</label>
        <input type='password' name='sync_token' autofocus required>
        <button type='submit'>解锁配参台</button>
      </form></div></body></html>
    """.trimIndent()
  }

  private fun renderPage(cfg: FramePadConfig, saved: Boolean): String {
    fun esc(s: String) = s
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&#39;")
    val banner = if (saved) "<div style='padding:10px;background:#065f46;color:#ecfdf5;border-radius:8px;margin-bottom:16px'>配置已保存到平板 DataStore！</div>" else ""
    val pveChecked = if (cfg.pveTrustSelfSigned) "checked" else ""
    val brightChecked = if (cfg.autoBrightnessSchedule) "checked" else ""
    val battChecked = if (cfg.batteryProtectionEnabled) "checked" else ""
    val protoOptions = PhotoProtocol.entries.joinToString("") {
      "<option value='${it.name}' ${if (it == cfg.photoProtocol) "selected" else ""}>${esc(it.label)}</option>"
    }
    val sortOptions = PhotoSortOrder.entries.joinToString("") {
      "<option value='${it.name}' ${if (it == cfg.photoSortOrder) "selected" else ""}>${esc(it.label)}</option>"
    }
    val scaleOptions = PhotoScaleMode.entries.joinToString("") {
      "<option value='${it.name}' ${if (it == cfg.photoScaleMode) "selected" else ""}>${esc(it.label)}</option>"
    }
    val modeOptions = DashboardLayoutMode.entries.joinToString("") {
      "<option value='${it.name}' ${if (it == cfg.layoutMode) "selected" else ""}>${esc(it.label)}</option>"
    }
    val framePosOptions = StackedFramePosition.entries.joinToString("") {
      "<option value='${it.name}' ${if (it == cfg.stackedFramePosition) "selected" else ""}>${esc(it.label)}</option>"
    }
    val calViewOptions = CalendarDefaultView.entries.joinToString("") {
      "<option value='${it.name}' ${if (it == cfg.calendarDefaultView) "selected" else ""}>${esc(it.label)}</option>"
    }
    val stackRotChecked = if (cfg.stackedAutoRotateEnabled) "checked" else ""
    val floatRotChecked = if (cfg.floatingAutoRotate) "checked" else ""
    val floatMetaChecked = if (cfg.floatingShowPhotoMeta) "checked" else ""
    val guestChecked = if (cfg.guestLockEnabled) "checked" else ""
    val syncChecked = if (cfg.serverSyncEnabled) "checked" else ""
    val haos = getHaosOverview()
    fun buildDatalist(id: String, cat: HaosPickerCategory): String {
      val list = haos?.candidatesFor(cat).orEmpty()
      val opts = list.joinToString("") { ent ->
        val area = ent.areaName?.let { "[$it] " }.orEmpty()
        "<option value='${esc(ent.entityId)}'>${esc(area + ent.friendlyName + " (" + ent.state + ent.unit + ")")}</option>"
      }
      return "<datalist id='$id'>$opts</datalist>"
    }
    val haosDatalists = buildDatalist("dl_temp", HaosPickerCategory.TEMPERATURE) +
      buildDatalist("dl_hum", HaosPickerCategory.HUMIDITY) +
      buildDatalist("dl_weather", HaosPickerCategory.WEATHER) +
      buildDatalist("dl_occ", HaosPickerCategory.OCCUPANCY) +
      buildDatalist("dl_sw", HaosPickerCategory.CHARGER_SWITCH) +
      buildDatalist("dl_ctl", HaosPickerCategory.CONTROLLABLE)
    val vidChecked = if (cfg.photoIncludeVideos) "checked" else ""
    val vidMuteChecked = if (cfg.photoVideoMuted) "checked" else ""
    val vidTranscodeChecked = if (cfg.photoUseTranscodedVideos) "checked" else ""
    val collageChecked = if (cfg.photoAutoCollage) "checked" else ""
    val motionChecked = if (cfg.photoPlayMotion) "checked" else ""
    val alertsChecked = if (cfg.haosProactiveAlerts) "checked" else ""
    val widgetHints = DashboardWidgetType.entries.joinToString(" | ") { "${it.name}(${it.label})" }

    return """
      <!doctype html><html lang='zh-CN'><head><meta charset='utf-8'><title>FramePad 专业配置台</title>
      <style>
        body{font-family:system-ui,sans-serif;background:#0f172a;color:#e2e8f0;max-width:780px;margin:24px auto;padding:0 16px}
        fieldset{border:1px solid #334155;border-radius:10px;padding:12px 16px;margin-top:16px}
        legend{color:#38bdf8;font-weight:700;padding:0 6px}
        label{display:block;margin-top:10px;font-size:13px;color:#94a3b8}
        input[type=text],input[type=password],input[type=number],select{width:100%;padding:8px;border-radius:8px;border:1px solid #334155;background:#1e293b;color:#f8fafc;box-sizing:border-box;margin-top:4px}
        .row{display:flex;gap:12px}.row>div{flex:1}
        button{margin-top:16px;padding:10px 18px;border:0;border-radius:8px;background:#38bdf8;color:#0f172a;font-weight:700;cursor:pointer}
        .sec{background:#1e293b;color:#e2e8f0;border:1px solid #475569}
      </style></head><body>
      <h2>FramePad 局域网专业配参台</h2>$banner
      <div style='display:flex;gap:10px;align-items:center;flex-wrap:wrap'>
        <a href='/api/config?session=${esc(sessionCsrfToken)}' download='framepad-config.json'><button type='button' class='sec'>导出 JSON 备份</button></a>
        <label style='margin:0'><input type='file' id='jsonFile' accept='.json,application/json' style='display:none' onchange='importJsonFile(this.files[0])'><button type='button' class='sec' onclick="document.getElementById('jsonFile').click()">导入 JSON 备份</button></label>
        <span id='impMsg' style='font-size:12px;color:#34d399'></span>
      </div>
      <script>
      async function importJsonFile(file){
        if(!file) return;
        try{
          const text = await file.text();
          JSON.parse(text);
          const res = await fetch('/api/config', {method:'POST', headers:{'Content-Type':'application/json','X-FramePad-Session':'${esc(sessionCsrfToken)}'}, body:text});
          const data = await res.json();
          if(data.ok){ location.reload(); } else { document.getElementById('impMsg').textContent = '导入失败: ' + (data.error||''); }
        }catch(e){ document.getElementById('impMsg').textContent = 'JSON 无效: ' + e.message; }
      }
      </script>
      <form method='POST' action='/save'>
        <input type='hidden' name='_csrf' value='${esc(sessionCsrfToken)}'>
        <fieldset><legend>1. Win PC 与 存储 NAS</legend>
          <div class='row'><div><label>Win PC 主机</label><input type='text' name='pcHost' value='${esc(cfg.pcHost)}'></div>
          <div><label>Win PC 端口</label><input type='number' name='pcPort' value='${cfg.pcPort}'></div></div>
          <label>Win PC MAC 地址（WOL 远程开机，如 AA:BB:CC:DD:EE:FF）</label><input type='text' name='pcMacAddress' value='${esc(cfg.pcMacAddress)}'>
          <div class='row'><div><label>NAS 探针地址 (Glances/SNMP)</label><input type='text' name='omvBaseUrl' value='${esc(cfg.omvBaseUrl)}'></div>
          <div><label>NAS 管理页地址</label><input type='text' name='omvWorkbenchUrl' value='${esc(cfg.omvWorkbenchUrl)}'></div></div>
          <label>状态轮询周期（秒）</label><input type='number' name='pollIntervalSec' value='${cfg.pollIntervalSec}'>
        </fieldset>
        <fieldset><legend>2. Proxmox VE（多节点）</legend>
          <label>PVE API 地址（多台独立 PVE 逗号分隔）</label><input type='text' name='pveBaseUrl' value='${esc(cfg.pveBaseUrl)}'>
          <label>PVE 节点名（留空自动发现，多节点逗号分隔）</label><input type='text' name='pveNode' value='${esc(cfg.pveNode)}'>
          <label>PVE 只读 Token（留空保持不变）</label><input type='password' name='pveToken' value='' placeholder='${if (cfg.pveToken.isNotBlank()) "已设置（留空保留）" else "未设置"}'>
          <label><input type='checkbox' name='pveTrustSelfSigned' $pveChecked> 允许自签名证书</label>
        </fieldset>
        <fieldset><legend>3. 电子相框与日历</legend>
          <div class='row'>
            <div><label>接入协议</label><select name='photoProtocol'>$protoOptions</select></div>
            <div><label>轮播顺序</label><select name='photoSortOrder'>$sortOptions</select></div>
            <div><label>画面填充</label><select name='photoScaleMode'>$scaleOptions</select></div>
          </div>
          <label>照片源 URL</label><input type='text' name='photoSourceUrl' value='${esc(cfg.photoSourceUrl)}'>
          <div class='row'><div><label>用户名</label><input type='text' name='photoUsername' value='${esc(cfg.photoUsername)}'></div>
          <div><label>密码 / API Key（留空保留）</label><input type='password' name='photoPassword' value='' placeholder='${if (cfg.photoPassword.isNotBlank()) "已设置（留空保留）" else "未设置"}'></div></div>
          <div class='row'><div><label>照片轮播间隔（秒）</label><input type='number' name='photoIntervalSec' value='${cfg.photoIntervalSec}'></div>
          <div><label>视频单段上限（秒，0=播完）</label><input type='number' name='photoVideoMaxSec' value='${cfg.photoVideoMaxSec}'></div></div>
          <label><input type='checkbox' name='photoIncludeVideos' $vidChecked> 启用相框视频混播</label>
          <label><input type='checkbox' name='photoVideoMuted' $vidMuteChecked> 视频默认静音播放</label>
          <label><input type='checkbox' name='photoUseTranscodedVideos' $vidTranscodeChecked> 视频优先走服务端 VAAPI 转码流（老平板更流畅）</label>
          <label>转码视频最大高度（480 / 720 / 1080）</label><input type='number' name='photoTranscodeMaxHeight' value='${cfg.photoTranscodeMaxHeight}'>
          <label><input type='checkbox' name='photoAutoCollage' $collageChecked> 两张连续竖图自动双拼同屏</label>
          <label><input type='checkbox' name='photoPlayMotion' $motionChecked> LIVE 动态照片微动播放</label>
          <label>相册过滤关键词（留空显示全部，填 ★ 只看收藏）</label><input type='text' name='photoFilterText' value='${esc(cfg.photoFilterText)}'>
          <div class='row'><div><label>ICS 日程订阅链接</label><input type='text' name='icsUrl' value='${esc(cfg.icsUrl)}'></div>
          <div><label>日历小组件默认视图</label><select name='calendarDefaultView'>$calViewOptions</select></div></div>
        </fieldset>
        <fieldset><legend>4. HAOS、电源与告警阈值</legend>
          $haosDatalists
          <label>HAOS 地址</label><input type='text' name='haosBaseUrl' value='${esc(cfg.haosBaseUrl)}'>
          <label>HAOS Long-Lived Token（留空保持不变）</label><input type='password' name='haosToken' value='' placeholder='${if (cfg.haosToken.isNotBlank()) "已设置（留空保留）" else "未设置"}'>
          <label>快捷控制实体 ID（逗号分隔；支持下拉联想搜索）</label><input type='text' list='dl_ctl' name='haosEntityIds' value='${esc(cfg.haosEntityIds)}'>
          <div class='row'><div><label>室内温度实体</label><input type='text' list='dl_temp' name='haosTempEntityId' value='${esc(cfg.haosTempEntityId)}'></div>
          <div><label>湿度实体</label><input type='text' list='dl_hum' name='haosHumidityEntityId' value='${esc(cfg.haosHumidityEntityId)}'></div></div>
          <div class='row'><div><label>室外温度实体</label><input type='text' list='dl_temp' name='haosOutdoorTempEntityId' value='${esc(cfg.haosOutdoorTempEntityId)}'></div>
          <div><label>天气预报实体</label><input type='text' list='dl_weather' name='haosWeatherEntityId' value='${esc(cfg.haosWeatherEntityId)}'></div></div>
          <div class='row'><div><label>人体传感器</label><input type='text' list='dl_occ' name='haosOccupancyEntityId' value='${esc(cfg.haosOccupancyEntityId)}'></div>
          <div><label>充电插座实体</label><input type='text' list='dl_sw' name='haosChargerSwitchId' value='${esc(cfg.haosChargerSwitchId)}'></div></div>
          <label>门铃 / 玄关触发实体</label><input type='text' list='dl_occ' name='haosDoorbellEntityId' value='${esc(cfg.haosDoorbellEntityId)}'>
          <label><input type='checkbox' name='haosProactiveAlerts' $alertsChecked> 启用家居主动播报告警横幅</label>
          <label>全屋灯光户型图 YAML（HA picture-elements）</label><textarea name='haosFloorplanYaml' rows='4' style='width:100%;padding:8px;border-radius:8px;border:1px solid #334155;background:#1e293b;color:#f8fafc;box-sizing:border-box;margin-top:4px'>${esc(cfg.haosFloorplanYaml)}</textarea>
          <label>全屋功率拓扑防重复规则 JSON</label><input type='text' name='powerTopologyJson' value='${esc(cfg.powerTopologyJson)}'>
          <label>HAOS 插件自学习标注字典 JSON</label><input type='text' name='haosLearnedSchemaJson' value='${esc(cfg.haosLearnedSchemaJson)}'>
          <div class='row'><div><label>CPU 告警 %</label><input type='number' name='cpuAlertThresholdPct' value='${cfg.cpuAlertThresholdPct}'></div>
          <div><label>温度告警 °C</label><input type='number' name='tempAlertThresholdC' value='${cfg.tempAlertThresholdC}'></div>
          <div><label>磁盘告警 %</label><input type='number' name='diskAlertThresholdPct' value='${cfg.diskAlertThresholdPct}'></div></div>
          <div class='row'><div><label>电池下限 %</label><input type='number' name='batteryMinPct' value='${cfg.batteryMinPct}'></div>
          <div><label>电池上限 %</label><input type='number' name='batteryMaxPct' value='${cfg.batteryMaxPct}'></div></div>
          <label><input type='checkbox' name='autoBrightnessSchedule' $brightChecked> 分时段自动调光</label>
          <label>无人持续自动待机分钟数（0=关闭，需人体传感器）</label><input type='number' name='autoNightUnoccupiedMinutes' value='${cfg.autoNightUnoccupiedMinutes}'>
          <label><input type='checkbox' name='batteryProtectionEnabled' $battChecked> 电池防鼓包联动</label>
        </fieldset>
        <fieldset><legend>5. 排布模式与小组件编排</legend>
          <div class='row'>
            <div><label>排布模式</label><select name='layoutMode'>$modeOptions</select></div>
            <div><label>堆叠相框位置</label><select name='stackedFramePosition'>$framePosOptions</select></div>
            <div><label>相框占比 (0.45~0.70)</label><input type='text' name='frameSplitRatio' value='${cfg.frameSplitRatio}'></div>
          </div>
          <label>可选组件 ID：${esc(widgetHints)}</label>
          <label>堆叠组件顺序（逗号分隔）</label><input type='text' name='stackedWidgetOrderCsv' value='${esc(cfg.stackedWidgetOrderCsv)}'>
          <div class='row'>
            <div><label>顶部固定数</label><input type='number' name='stackedPinnedCount' value='${cfg.stackedPinnedCount}'></div>
            <div><label>每组轮换数</label><input type='number' name='stackedRotatePageSize' value='${cfg.stackedRotatePageSize}'></div>
            <div><label>轮换秒数</label><input type='number' name='widgetRotateIntervalSec' value='${cfg.widgetRotateIntervalSec}'></div>
          </div>
          <label><input type='checkbox' name='stackedAutoRotateEnabled' $stackRotChecked> 堆叠模式启用下部自动轮换</label>
          <div class='row'>
            <div><label>浮动左上角组件</label><input type='text' name='floatingTopLeftCsv' value='${esc(cfg.floatingTopLeftCsv)}'></div>
            <div><label>浮动右上角组件</label><input type='text' name='floatingTopRightCsv' value='${esc(cfg.floatingTopRightCsv)}'></div>
          </div>
          <div class='row'>
            <div><label>浮动左下角组件</label><input type='text' name='floatingBottomLeftCsv' value='${esc(cfg.floatingBottomLeftCsv)}'></div>
            <div><label>浮动右下角组件</label><input type='text' name='floatingBottomRightCsv' value='${esc(cfg.floatingBottomRightCsv)}'></div>
          </div>
          <div class='row'><div><label>浮动背景透明度 (0.15~0.80)</label><input type='text' name='floatingBgAlpha' value='${cfg.floatingBgAlpha}'></div>
          <div><label>浮动卡片尺寸缩放 (0.80~1.30)</label><input type='text' name='floatingCardScale' value='${cfg.floatingCardScale}'></div>
          <div><label>全局信息密度缩放 (0.55~1.35)</label><input type='text' name='uiScale' value='${cfg.uiScale}'></div></div>
          <label><input type='checkbox' name='floatingAutoRotate' $floatRotChecked> 浮动多组件角落自动轮换</label>
          <label><input type='checkbox' name='floatingShowPhotoMeta' $floatMetaChecked> 浮动模式显示照片标题与进度</label>
          <label><input type='checkbox' name='guestLockEnabled' $guestChecked> 壁挂访客只读锁（防误删与误改设置）</label>
        </fieldset>
        <fieldset><legend>6. 服务端控制中心同步</legend>
          <label><input type='checkbox' name='serverSyncEnabled' $syncChecked> 启用服务端自动心跳同步</label>
          <div class='row'><div><label>控制中心地址</label><input type='text' name='serverSyncUrl' value='${esc(cfg.serverSyncUrl)}'></div>
          <div><label>设备档案 ID</label><input type='text' name='serverDeviceId' value='${esc(cfg.serverDeviceId)}'></div></div>
          <label>同步鉴权密钥 (sync_token，留空保持不变)</label><input type='password' name='serverSyncToken' value='' placeholder='${if (cfg.serverSyncToken.isNotBlank()) "已设置（留空保留）" else "未设置"}'>
        </fieldset>
        <button type='submit'>保存并应用到平板</button>
      </form></body></html>
    """.trimIndent()
  }

  @Serializable
  private data class RemoteCommandBody(
    val command: String = "",
    val payload: Map<String, String> = emptyMap()
  )

  companion object {
    fun resolveLocalIpv4(): String? {
      return try {
        val ifaces = NetworkInterface.getNetworkInterfaces().toList()
          .filter { it.isUp && !it.isLoopback }
        val sorted = ifaces.sortedByDescending { it.name.startsWith("wlan") }
        sorted
          .asSequence()
          .flatMap { it.inetAddresses.toList().asSequence() }
          .filterIsInstance<Inet4Address>()
          .firstOrNull { !it.isLoopbackAddress }
          ?.hostAddress
      } catch (_: Exception) {
        null
      }
    }
  }
}
