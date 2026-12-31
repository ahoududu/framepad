package com.framepad.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.FileProvider
import com.framepad.data.network.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class AppReleaseInfo(
  val tagName: String,
  val versionName: String,
  val releaseNotes: String,
  val apkDownloadUrl: String,
  val apkName: String,
  val apkSizeBytes: Long,
  val hasNewerVersion: Boolean,
  val source: String = "github",
  val fallbackDownloadUrl: String? = null
)

@Serializable
private data class GitHubReleaseDto(
  @SerialName("tag_name") val tagName: String = "",
  val name: String = "",
  val body: String = "",
  val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
private data class GitHubAssetDto(
  val name: String = "",
  val size: Long = 0L,
  @SerialName("browser_download_url") val downloadUrl: String = ""
)

object AppUpdateHelper {
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }
  private const val REPO_LATEST_URL = "https://api.github.com/repos/ahoududu/framepad/releases/latest"

  internal fun buildMirrorLatestUrls(serverSyncUrl: String = "", photoBaseUrl: String = ""): List<String> {
    val out = linkedSetOf<String>()
    fun addFrom(raw: String) {
      val clean = raw.trim().trimEnd('/')
      if (clean.isEmpty()) return
      runCatching {
        val u = java.net.URI(clean)
        val scheme = u.scheme ?: return@runCatching
        val host = u.host ?: return@runCatching
        val portPart = if (u.port > 0) ":${u.port}" else ""
        val origin = "$scheme://$host$portPart"
        val path = (u.path ?: "").trimEnd('/')
        val isPrivateHost = host.startsWith("10.") || host.startsWith("192.168.") || host == "localhost" || host == "127.0.0.1"
        val allow61209 = isPrivateHost || scheme.equals("http", ignoreCase = true)
        when {
          path.endsWith("/framepad-admin") -> {
            out.add("$origin/framepad-photos/updates/latest")
            if (allow61209) out.add("http://$host:61209/updates/latest")
            out.add("$origin/updates/latest")
          }
          path.endsWith("/framepad-photos") -> {
            out.add("$origin/framepad-photos/updates/latest")
            if (allow61209) out.add("http://$host:61209/updates/latest")
          }
          path.endsWith("/updates/latest") -> out.add(clean)
          else -> {
            if (path.isNotEmpty() && !path.endsWith("/feed") && !path.endsWith("/timeline")) {
              out.add("$origin$path/updates/latest")
            }
            out.add("$origin/updates/latest")
            if (u.port <= 0 && allow61209) out.add("http://$host:61209/updates/latest")
          }
        }
      }
    }
    addFrom(serverSyncUrl)
    addFrom(photoBaseUrl)
    return out.toList()
  }

  private fun parseReleaseFromJson(
    body: String,
    currentVersionName: String,
    source: String
  ): AppReleaseInfo {
    val dto = json.decodeFromString<GitHubReleaseDto>(body)
    val remoteVer = dto.tagName.trim().removePrefix("v").removePrefix("V")
    val apkAsset = dto.assets.firstOrNull {
      it.name.endsWith(".apk", true) && "release" in it.name.lowercase()
    } ?: dto.assets.firstOrNull { it.name.endsWith(".apk", true) }
      ?: error("当前 Release 未包含 APK 安装包")

    return AppReleaseInfo(
      tagName = dto.tagName,
      versionName = remoteVer,
      releaseNotes = dto.body,
      apkDownloadUrl = apkAsset.downloadUrl,
      apkName = apkAsset.name,
      apkSizeBytes = apkAsset.size,
      hasNewerVersion = compareSemVer(remoteVer, currentVersionName) > 0,
      source = source
    )
  }

  suspend fun checkLatestRelease(
    currentVersionName: String,
    serverSyncUrl: String = "",
    photoBaseUrl: String = ""
  ): Result<AppReleaseInfo> = withContext(Dispatchers.IO) {
    runCatching {
      val fastClient = HttpClientFactory.shared.newBuilder()
        .connectTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
        .build()

      var mirrorRel: AppReleaseInfo? = null
      for (mUrl in buildMirrorLatestUrls(serverSyncUrl, photoBaseUrl)) {
        val attempt = runCatching {
          val req = Request.Builder()
            .url(mUrl)
            .header("User-Agent", "FramePad-Android/$currentVersionName")
            .header("Accept", "application/json")
            .get()
            .build()
          fastClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Mirror HTTP ${resp.code}")
            parseReleaseFromJson(resp.body?.string().orEmpty(), currentVersionName, source = "server")
          }
        }
        if (attempt.isSuccess) {
          mirrorRel = attempt.getOrNull()
          break
        }
      }

      val ghRel = runCatching {
        val req = Request.Builder()
          .url(REPO_LATEST_URL)
          .header("User-Agent", "FramePad-Android/$currentVersionName")
          .header("Accept", "application/vnd.github+json")
          .get()
          .build()
        HttpClientFactory.shared.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) error("GitHub API HTTP ${resp.code}")
          parseReleaseFromJson(resp.body?.string().orEmpty(), currentVersionName, source = "github")
        }
      }.getOrNull()

      when {
        mirrorRel != null && ghRel != null -> {
          val cmp = compareSemVer(mirrorRel.versionName, ghRel.versionName)
          if (cmp >= 0) {
            // Equal or newer on LAN server mirror: prefer mirror with GitHub as fallback
            mirrorRel.copy(fallbackDownloadUrl = if (cmp == 0) ghRel.apkDownloadUrl else null)
          } else {
            ghRel.copy(fallbackDownloadUrl = null)
          }
        }
        mirrorRel != null -> mirrorRel
        ghRel != null -> ghRel
        else -> error("服务器镜像与 GitHub 均无法访问，请检查网络")
      }
    }
  }

  private fun downloadWithResumeAndRetry(
    url: String,
    tmpFile: File,
    onProgress: (Float) -> Unit,
    maxRetries: Int = 5
  ) {
    var lastErr: Throwable? = null
    for (attempt in 0 until maxRetries) {
      val existing = if (tmpFile.exists()) tmpFile.length() else 0L
      try {
        val reqBuilder = Request.Builder().url(url).get()
        if (existing > 0L) reqBuilder.header("Range", "bytes=$existing-")
        HttpClientFactory.imageClient.newCall(reqBuilder.build()).execute().use { resp ->
          if (resp.code == 416 && existing > 0L) {
            val cr = resp.header("Content-Range").orEmpty()
            val totalStr = cr.substringAfterLast('/', "")
            val total = totalStr.toLongOrNull()
            if (total != null && existing == total) {
              onProgress(1f)
              return
            }
            tmpFile.delete()
            error("HTTP 416 Range invalid, restarting")
          }
          if (!resp.isSuccessful) error("下载失败 HTTP ${resp.code}")
          val body = resp.body ?: error("响应体为空")
          val isPartial = resp.code == 206 && existing > 0L
          val total = if (isPartial) {
            resp.header("Content-Range").orEmpty().substringAfterLast('/', "").toLongOrNull()
              ?: (existing + body.contentLength().coerceAtLeast(0L))
          } else {
            body.contentLength()
          }
          var copied = if (isPartial) existing else 0L
          body.byteStream().use { input ->
            FileOutputStream(tmpFile, isPartial).use { output ->
              val buf = ByteArray(16 * 1024)
              while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                output.write(buf, 0, n)
                copied += n
                if (total > 0L) {
                  onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                }
              }
            }
          }
          if (total > 0L && copied < total) {
            error("下载提前中断 ($copied/$total bytes)")
          }
          return
        }
      } catch (t: Throwable) {
        lastErr = t
        if (attempt + 1 < maxRetries) {
          val delayMs = minOf(8000L, 1200L * (1L shl attempt))
          runCatching { Thread.sleep(delayMs) }
        }
      }
    }
    throw lastErr ?: IllegalStateException("下载失败")
  }

  suspend fun downloadAndInstallApk(
    context: Context,
    downloadUrl: String,
    fallbackUrl: String? = null,
    onProgress: (Float) -> Unit
  ): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      val updDir = File(context.cacheDir, "updates").apply { mkdirs() }
      val apkFile = File(updDir, "framepad-update.apk")
      val urlHash = downloadUrl.hashCode().toUInt().toString(16)
      val tmpFile = File(updDir, "framepad-$urlHash.apk.tmp")

      val candidates = listOfNotNull(downloadUrl, fallbackUrl?.takeIf { it.isNotBlank() && it != downloadUrl })
      var downloaded = false
      var lastErr: Throwable? = null
      for ((idx, url) in candidates.withIndex()) {
        val targetTmp = if (idx == 0) tmpFile else File(updDir, "framepad-fb-${url.hashCode().toUInt().toString(16)}.apk.tmp")
        try {
          downloadWithResumeAndRetry(url, targetTmp, onProgress, maxRetries = if (idx == 0 && candidates.size > 1) 3 else 5)
          if (!targetTmp.renameTo(apkFile)) {
            targetTmp.copyTo(apkFile, overwrite = true)
            targetTmp.delete()
          }
          downloaded = true
          break
        } catch (t: Throwable) {
          lastErr = t
          // Keep targetTmp so subsequent manual retry can resume via Range
        }
      }
      if (!downloaded) {
        throw lastErr ?: IllegalStateException("全部下载渠道均失败（断点已保留，可稍后重试）")
      }
      onProgress(1f)
      val certMismatch = checkSigningMismatchMessage(context, apkFile)
      if (certMismatch != null) {
        error(certMismatch)
      }
      withContext(Dispatchers.Main) {
        launchApkInstaller(context, apkFile)
      }
      apkFile
    }
  }

  private fun checkSigningMismatchMessage(context: Context, apkFile: File): String? {
    val installed = readInstalledSigningDigests(context)
    val candidate = readArchiveSigningDigests(context, apkFile)
    if (candidate.isEmpty()) {
      runCatching { apkFile.delete() }
      return "无法解析新安装包签名证书（文件可能下载不完整或已损坏）"
    }
    if (installed.isEmpty()) return null
    if (signingDigestsMatch(installed, candidate)) return null
    val localTag = installed.first().take(12)
    val remoteTag = candidate.first().take(12)
    runCatching { apkFile.delete() }
    return "安装包签名证书不一致（本机 $localTag / 新包 $remoteTag）：请先确认服务端已同步当前配置，卸载本机旧包后再安装统一签名版本"
  }

  @Suppress("DEPRECATION")
  private fun readInstalledSigningDigests(context: Context): Set<String> = runCatching {
    val pm = context.packageManager
    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      PackageManager.GET_SIGNING_CERTIFICATES
    } else {
      PackageManager.GET_SIGNATURES
    }
    val pkg = pm.getPackageInfo(context.packageName, flags)
    extractSignatureDigests(pkg)
  }.getOrDefault(emptySet())

  @Suppress("DEPRECATION")
  private fun readArchiveSigningDigests(context: Context, apkFile: File): Set<String> = runCatching {
    val pm = context.packageManager
    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      PackageManager.GET_SIGNING_CERTIFICATES
    } else {
      PackageManager.GET_SIGNATURES
    }
    val pkg = pm.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return@runCatching emptySet()
    extractSignatureDigests(pkg)
  }.getOrDefault(emptySet())

  @Suppress("DEPRECATION")
  private fun extractSignatureDigests(pkg: android.content.pm.PackageInfo): Set<String> {
    val sigs: Array<Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      pkg.signingInfo?.apkContentsSigners ?: pkg.signingInfo?.signingCertificateHistory
    } else {
      pkg.signatures
    }
    if (sigs.isNullOrEmpty()) return emptySet()
    return sigs.map { sig ->
      MessageDigest.getInstance("SHA-256")
        .digest(sig.toByteArray())
        .joinToString("") { "%02x".format(it) }
    }.toSet()
  }

  internal fun signingDigestsMatch(installedDigests: Set<String>, candidateDigests: Set<String>): Boolean {
    if (installedDigests.isEmpty() || candidateDigests.isEmpty()) return true
    return installedDigests.any { it in candidateDigests }
  }

  fun launchApkInstaller(context: Context, apkFile: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
    val intent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(intent)
  }

  internal fun compareSemVer(remote: String, local: String): Int {
    val cleanR = remote.trim().removePrefix("v").removePrefix("V").substringBefore('+')
    val cleanL = local.trim().removePrefix("v").removePrefix("V").substringBefore('+')
    val rMain = cleanR.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val lMain = cleanL.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val maxLen = maxOf(rMain.size, lMain.size)
    for (i in 0 until maxLen) {
      val r = rMain.getOrElse(i) { 0 }
      val l = lMain.getOrElse(i) { 0 }
      if (r != l) return r.compareTo(l)
    }
    val rPre = cleanR.substringAfter('-', "")
    val lPre = cleanL.substringAfter('-', "")
    if (rPre.isEmpty() && lPre.isNotEmpty()) return 1
    if (rPre.isNotEmpty() && lPre.isEmpty()) return -1
    if (rPre == lPre) return 0
    val rParts = rPre.split('.')
    val lParts = lPre.split('.')
    for (i in 0 until maxOf(rParts.size, lParts.size)) {
      val rp = rParts.getOrNull(i) ?: return -1
      val lp = lParts.getOrNull(i) ?: return 1
      val ri = rp.toIntOrNull()
      val li = lp.toIntOrNull()
      val cmp = when {
        ri != null && li != null -> ri.compareTo(li)
        ri != null -> -1
        li != null -> 1
        else -> rp.compareTo(lp)
      }
      if (cmp != 0) return cmp
    }
    return 0
  }
}
