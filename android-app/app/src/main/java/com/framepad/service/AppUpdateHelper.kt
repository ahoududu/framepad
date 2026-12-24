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
  val hasNewerVersion: Boolean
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

  suspend fun checkLatestRelease(currentVersionName: String): Result<AppReleaseInfo> = withContext(Dispatchers.IO) {
    runCatching {
      val req = Request.Builder()
        .url(REPO_LATEST_URL)
        .header("User-Agent", "FramePad-Android/$currentVersionName")
        .header("Accept", "application/vnd.github+json")
        .get()
        .build()

      HttpClientFactory.shared.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("GitHub API HTTP ${resp.code}")
        val body = resp.body?.string().orEmpty()
        val dto = json.decodeFromString<GitHubReleaseDto>(body)
        val remoteVer = dto.tagName.trim().removePrefix("v").removePrefix("V")
        val apkAsset = dto.assets.firstOrNull {
          it.name.endsWith(".apk", true) && "release" in it.name.lowercase()
        } ?: dto.assets.firstOrNull { it.name.endsWith(".apk", true) }
          ?: error("当前 Release 未包含 APK 安装包")

        AppReleaseInfo(
          tagName = dto.tagName,
          versionName = remoteVer,
          releaseNotes = dto.body,
          apkDownloadUrl = apkAsset.downloadUrl,
          apkName = apkAsset.name,
          apkSizeBytes = apkAsset.size,
          hasNewerVersion = compareSemVer(remoteVer, currentVersionName) > 0
        )
      }
    }
  }

  suspend fun downloadAndInstallApk(
    context: Context,
    downloadUrl: String,
    onProgress: (Float) -> Unit
  ): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      val updDir = File(context.cacheDir, "updates").apply { mkdirs() }
      val apkFile = File(updDir, "framepad-update.apk")
      val tmpFile = File(updDir, "framepad-update.apk.tmp")

      try {
        val req = Request.Builder().url(downloadUrl).get().build()
        HttpClientFactory.imageClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) error("下载失败 HTTP ${resp.code}")
          val body = resp.body ?: error("响应体为空")
          val total = body.contentLength()
          body.byteStream().use { input ->
            FileOutputStream(tmpFile).use { output ->
              val buf = ByteArray(16 * 1024)
              var copied = 0L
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
        }
        if (!tmpFile.renameTo(apkFile)) {
          tmpFile.copyTo(apkFile, overwrite = true)
          tmpFile.delete()
        }
      } catch (t: Throwable) {
        tmpFile.delete()
        throw t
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
