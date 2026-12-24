package com.framepad.data.haos

import com.framepad.data.network.HttpClientFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

object HaosAuthHelper {
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }
  private val jsonMedia = "application/json; charset=utf-8".toMediaType()

  fun normalizeHttpBase(rawUrl: String): String {
    val clean = rawUrl.trim().trimEnd('/')
    if (clean.isEmpty()) return ""
    return when {
      clean.startsWith("http://", true) || clean.startsWith("https://", true) -> clean
      clean.startsWith("ws://", true) -> "http://${clean.drop(5)}"
      clean.startsWith("wss://", true) -> "https://${clean.drop(6)}"
      else -> "http://$clean"
    }
  }

  /**
   * Signs in to Home Assistant with username/password via /auth/login_flow and mints
   * a 10-year Long-Lived Access Token over WebSocket so users never need to copy-paste tokens manually.
   */
  suspend fun createLongLivedToken(
    baseUrl: String,
    username: String,
    password: String,
    clientName: String = "FramePad-Tablet"
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val base = normalizeHttpBase(baseUrl)
      require(base.isNotEmpty()) { "请先填写 HAOS 地址" }
      require(username.isNotBlank() && password.isNotEmpty()) { "请输入 HAOS 用户名与密码" }

      val client = HttpClientFactory.createClient(trustSelfSigned = true)
      val clientId = "$base/"

      // 1. Start login flow
      val flowPayload = """{"client_id":${json.encodeToString(clientId)},"handler":["homeassistant",null],"redirect_uri":${json.encodeToString("$clientId?auth_callback=1")}}"""
      val flowReq = Request.Builder()
        .url("$base/auth/login_flow")
        .post(flowPayload.toRequestBody(jsonMedia))
        .build()
      val flowId = client.newCall(flowReq).execute().use { resp ->
        val body = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw IllegalStateException("HAOS 登录初始化失败 (${resp.code})")
        json.parseToJsonElement(body).jsonObject["flow_id"]?.jsonPrimitive?.contentOrNull
          ?: throw IllegalStateException("未获取到 flow_id")
      }

      // 2. Submit credentials
      val submitPayload = """{"client_id":${json.encodeToString(clientId)},"username":${json.encodeToString(username.trim())},"password":${json.encodeToString(password)}}"""
      val submitReq = Request.Builder()
        .url("$base/auth/login_flow/$flowId")
        .post(submitPayload.toRequestBody(jsonMedia))
        .build()
      val authCode = client.newCall(submitReq).execute().use { resp ->
        val body = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw IllegalStateException("HAOS 登录验证失败 (${resp.code})")
        val obj = json.parseToJsonElement(body).jsonObject
        val type = obj["type"]?.jsonPrimitive?.contentOrNull
        if (type != "create_entry") {
          throw IllegalStateException("用户名或密码错误（HAOS 返回 $type）")
        }
        obj["result"]?.jsonPrimitive?.contentOrNull
          ?: throw IllegalStateException("未获取到授权码")
      }

      // 3. Exchange auth code for short-lived access token
      val formBody = FormBody.Builder()
        .add("grant_type", "authorization_code")
        .add("code", authCode)
        .add("client_id", clientId)
        .build()
      val tokenReq = Request.Builder()
        .url("$base/auth/token")
        .post(formBody)
        .build()
      val accessToken = client.newCall(tokenReq).execute().use { resp ->
        val body = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw IllegalStateException("换取访问令牌失败 (${resp.code})")
        json.parseToJsonElement(body).jsonObject["access_token"]?.jsonPrimitive?.contentOrNull
          ?: throw IllegalStateException("未获取到 access_token")
      }

      // 4. Mint long-lived access token via WebSocket
      val wsBase = base
        .replaceFirst("https://", "wss://", ignoreCase = true)
        .replaceFirst("http://", "ws://", ignoreCase = true)
      val wsUrl = if (wsBase.endsWith("/api/websocket")) wsBase else "$wsBase/api/websocket"
      val deferred = CompletableDeferred<String>()
      val safeClientName = json.encodeToString("${clientName.trim()}-${System.currentTimeMillis() % 10000}")
      val ws = client.newWebSocket(
        Request.Builder().url(wsUrl).build(),
        object : WebSocketListener() {
          override fun onMessage(webSocket: WebSocket, text: String) {
            runCatching {
              val obj: JsonObject = json.parseToJsonElement(text).jsonObject
              when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                "auth_required" -> {
                  webSocket.send("""{"type":"auth","access_token":${json.encodeToString(accessToken)}}""")
                }
                "auth_ok" -> {
                  webSocket.send("""{"id":99,"type":"auth/long_lived_access_token","client_name":$safeClientName,"lifespan":3650}""")
                }
                "auth_invalid" -> {
                  deferred.completeExceptionally(IllegalStateException("WebSocket 鉴权失败"))
                }
                "result" -> {
                  if (obj["id"]?.jsonPrimitive?.contentOrNull == "99") {
                    val ok = obj["success"]?.jsonPrimitive?.booleanOrNull == true
                    val res = obj["result"]?.jsonPrimitive?.contentOrNull
                    if (ok && !res.isNullOrBlank()) {
                      deferred.complete(res)
                    } else {
                      deferred.completeExceptionally(IllegalStateException("生成长效令牌失败"))
                    }
                  }
                }
              }
            }
          }

          override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (!deferred.isCompleted) {
              deferred.completeExceptionally(t)
            }
          }
        }
      )
      try {
        withTimeout(12_000L) { deferred.await() }
      } finally {
        ws.close(1000, "done")
      }
    }
  }
}
