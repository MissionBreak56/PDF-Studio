package com.pdfstudio.app

import android.content.Intent
import android.content.pm.PackageInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateAsset(val name: String, val url: String, val digest: String, val size: Long)
data class AppUpdate(val tag: String, val pageUrl: String, val notes: String, val asset: UpdateAsset)
enum class UpdatePhase { Idle, Checking, Available, UpToDate, Unsupported, Downloading, ReadyToInstall, PermissionRequired, InstallerLaunched, Error }

object Updates {
  var latest by mutableStateOf<AppUpdate?>(null)
    private set
  var phase by mutableStateOf(UpdatePhase.Idle)
    private set
  var progress by mutableIntStateOf(0)
    private set
  var checked by mutableStateOf(false)
    private set
  var readyToInstall by mutableStateOf(false)
    private set
  var lastError by mutableStateOf<String?>(null)
    private set
  private var checking = false
  private var downloading = false
  private val apkFile get() = File(appContext.cacheDir, "pdf-studio-update.apk")
  private val maxApkBytes = 200L * 1024L * 1024L

  suspend fun check(force: Boolean = false) {
    if (checking || (!force && checked)) return
    checking = true
    phase = UpdatePhase.Checking
    lastError = null
    try {
      val current = appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName.orEmpty()
      val release = withContext(Dispatchers.IO) { fetchLatestRelease() }
      val tag = release.optString("tag_name")
      if (!isNewer(tag, current)) {
        latest = null
        readyToInstall = false
        phase = UpdatePhase.UpToDate
        checked = true
        return
      }
      val assetsJson = release.optJSONArray("assets")
        ?: throw IllegalStateException("A release não contém APKs.")
      val assets = buildList {
        for (i in 0 until assetsJson.length()) {
          val item = assetsJson.optJSONObject(i) ?: continue
          val name = item.optString("name")
          val url = item.optString("browser_download_url")
          val digest = parseSha256Digest(item.optString("digest")) ?: continue
          val size = item.optLong("size", -1L)
          if (name.endsWith(".apk", true) && isTrustedReleaseAssetUrl(url) && isAcceptableApkSize(size, maxApkBytes)) {
            add(UpdateAsset(name, url, "sha256:$digest", size))
          }
        }
      }
      val asset = selectApkAsset(Build.SUPPORTED_ABIS.toList(), assets)
      if (asset == null) {
        latest = null
        phase = UpdatePhase.Unsupported
      } else {
        latest = AppUpdate(tag, release.optString("html_url"), release.optString("body"), asset)
        readyToInstall = false
        phase = UpdatePhase.Available
      }
      checked = true
    } catch (error: Exception) {
      lastError = error.message
      phase = UpdatePhase.Error
      checked = false
    } finally {
      checking = false
    }
  }

  private fun fetchLatestRelease(): JSONObject {
    val connection = URL("https://api.github.com/repos/${Star.ACCOUNT}/PDF-Studio/releases/latest")
      .openConnection() as HttpURLConnection
    connection.connectTimeout = 12000
    connection.readTimeout = 12000
    connection.setRequestProperty("Accept", "application/vnd.github+json")
    connection.setRequestProperty("User-Agent", "PDF-Studio-Android-Updater")
    try {
      if (connection.responseCode !in 200..299) error("GitHub respondeu HTTP ${connection.responseCode}.")
      return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
    } finally {
      connection.disconnect()
    }
  }
  suspend fun download() {
    val update = latest ?: return
    if (downloading) return
    downloading = true
    progress = 0
    phase = UpdatePhase.Downloading
    lastError = null
    try {
      withContext(Dispatchers.IO) {
        val partial = File(appContext.cacheDir, "pdf-studio-update.apk.part")
        partial.delete()
        val connection = URL(update.asset.url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "PDF-Studio-Android-Updater")
        try {
          if (connection.responseCode !in 200..299) error("Não foi possível baixar o APK.")
          val declared = update.asset.size
          if (declared > maxApkBytes) error("O APK excede o limite permitido.")
          var received = 0L
          BufferedInputStream(connection.inputStream).use { input ->
            FileOutputStream(partial).use { output ->
              val buffer = ByteArray(64 * 1024)
              while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                received += count
                if (received > maxApkBytes) error("O APK excede o limite permitido.")
                output.write(buffer, 0, count)
                if (declared > 0) progress = ((received * 100L) / declared).toInt().coerceIn(0, 99)
              }
            }
          }
          if (declared > 0 && received != declared) error("O download foi interrompido.")
          val actualDigest = sha256(partial)
          val expectedDigest = update.asset.digest.removePrefix("sha256:")
          if (!actualDigest.equals(expectedDigest, ignoreCase = true)) error("A verificação de integridade do APK falhou.")
          validateDownloadedApk(partial, update.tag)
          if (!partial.renameTo(apkFile)) {
            partial.copyTo(apkFile, overwrite = true)
            partial.delete()
          }
        } finally {
          connection.disconnect()
        }
      }
      progress = 100
      readyToInstall = true
      phase = UpdatePhase.ReadyToInstall
    } catch (error: Exception) {
      File(appContext.cacheDir, "pdf-studio-update.apk.part").delete()
      lastError = error.message
      phase = UpdatePhase.Error
    } finally {
      downloading = false
    }
  }

  fun install() {
    val activity = hostActivity ?: run {
      phase = UpdatePhase.Error
      lastError = "Abra o aplicativo novamente para continuar."
      return
    }
    if (!apkFile.isFile) {
      readyToInstall = false
      phase = UpdatePhase.Available
      return
    }
    try {
      validateDownloadedApk(apkFile, latest?.tag)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
        phase = UpdatePhase.PermissionRequired
        activity.startActivity(
          Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}")),
        )
        return
      }
      val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", apkFile)
      val installer = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      activity.startActivity(installer)
      readyToInstall = false
      phase = UpdatePhase.InstallerLaunched
    } catch (error: Exception) {
      lastError = error.message
      phase = UpdatePhase.Error
    }
  }

  private fun validateDownloadedApk(file: File, expectedTag: String?) {
    val manager = appContext.packageManager
    val archive = manager.getPackageArchiveInfo(file.absolutePath, 0)
      ?: error("O arquivo baixado não é um APK válido.")
    require(archive.packageName == appContext.packageName) { "O APK não pertence ao PDF Studio." }
    val installed = manager.getPackageInfo(appContext.packageName, 0)
    require(versionCode(archive) > versionCode(installed)) { "O APK não é mais novo que a versão instalada." }
    if (!expectedTag.isNullOrBlank()) {
      require(sameVersion(archive.versionName.orEmpty(), expectedTag)) { "A versão do APK não corresponde à release." }
    }
  }

  @Suppress("DEPRECATION")
  private fun versionCode(info: PackageInfo): Long =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
}

internal fun sha256(file: File): String {
  val digest = MessageDigest.getInstance("SHA-256")
  file.inputStream().buffered().use { input ->
    val buffer = ByteArray(64 * 1024)
    while (true) {
      val count = input.read(buffer)
      if (count < 0) break
      digest.update(buffer, 0, count)
    }
  }
  return digest.digest().joinToString("") { "%02x".format(it) }
}

internal fun parseSha256Digest(value: String): String? {
  val digest = value.removePrefix("sha256:")
  return digest.takeIf { value.startsWith("sha256:") && it.matches(Regex("[0-9a-fA-F]{64}")) }
}

internal fun isTrustedReleaseAssetUrl(value: String): Boolean = try {
  val uri = java.net.URI(value)
  uri.scheme.equals("https", ignoreCase = true) &&
    uri.host.equals("github.com", ignoreCase = true) &&
    uri.rawUserInfo == null &&
    uri.port == -1 &&
    uri.path.startsWith("/")
} catch (_: Exception) {
  false
}

internal fun isAcceptableApkSize(size: Long, maximum: Long): Boolean = size in 1..maximum

fun selectApkAsset(abis: List<String>, assets: List<UpdateAsset>): UpdateAsset? {
  for (abi in abis) {
    assets.firstOrNull {
      it.name.endsWith("-$abi.apk", ignoreCase = true) ||
        it.name.endsWith("-$abi-release.apk", ignoreCase = true)
    }?.let { return it }
  }
  return assets.firstOrNull {
    it.name.endsWith("-universal.apk", ignoreCase = true) ||
      it.name.endsWith("-universal-release.apk", ignoreCase = true)
  }
}

/** Compara versões numéricas, ignorando o prefixo v e sufixos de pré-lançamento. */
fun isNewer(tag: String, current: String): Boolean {
  val a = versionParts(tag)
  val b = versionParts(current)
  if (a.isEmpty() || b.isEmpty()) return false
  for (i in 0 until maxOf(a.size, b.size)) {
    val x = a.getOrElse(i) { 0 }
    val y = b.getOrElse(i) { 0 }
    if (x != y) return x > y
  }
  return false
}

fun sameVersion(left: String, right: String): Boolean = versionParts(left) == versionParts(right)

private fun versionParts(value: String): List<Int> {
  val parts = value.trim().trimStart('v', 'V').substringBefore('-').split('.')
  if (parts.isEmpty() || parts.any { it.toIntOrNull() == null }) return emptyList()
  return parts.map { it.toInt() }
}
