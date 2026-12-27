package com.sammyi57.pdftools

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun SettingsTab() {
  val settingsData by produceState(initialValue = emptyList<Saved>() to "", key1 = Store.version) {
    value = withContext(Dispatchers.IO) {
      val saved = listAllFiles()
      val appVersion = runCatching { appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName }.getOrNull() ?: ""
      saved to appVersion
    }
  }
  val files = settingsData.first
  val version = settingsData.second
  var clearConfirm by remember { mutableStateOf(false) }

  LazyScreen {
    item(key = "settings-header") { LargeTitle(stringResource(R.string.app_settings_title)) }

    Updates.latest?.let { (tag, url) ->
      item(key = "settings-update") {
        val shape = RoundedCornerShape(Radius.group)
        Row(
          Modifier.padding(bottom = 6.dp).fillMaxWidth().tap(shape = shape, scaleTo = 0.98f, label = stringResource(R.string.app_settings_download, tag)) { openUrl(url) }
            .background(c.accentSoft, shape).padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(I.downloadOutline, 24.dp, c.accentInk)
          Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            T(stringResource(R.string.app_settings_update_title, tag), Type.bold, c.accentInk)
            T(stringResource(R.string.app_settings_update_message, version), Type.small, c.accentInk.copy(alpha = 0.8f))
          }
          Icon(I.openInNew, 18.dp, c.accentInk)
        }
      }
    }

    item(key = "settings-storage") {
      Column {
        GroupLabel(stringResource(R.string.app_settings_storage))
        Group {
          ListRow(stringResource(R.string.app_settings_saved_files), first = true, lead = { Lead(I.folderOutline) }, value = files.size.toString())
          ListRow(stringResource(R.string.app_settings_space_used), lead = { Lead(I.harddisk) }, value = fmtSize(files.sumOf { it.size }))
          ListRow(
            stringResource(R.string.app_settings_delete_all), lead = { Lead(I.trashCanOutline, true) }, danger = true, value = null,
            onClick = if (files.isEmpty()) null else ({ clearConfirm = true }),
          )
        }
      }
    }

    if (Viewer.supported) item(key = "settings-pdf") {
      Column {
        GroupLabel(stringResource(R.string.app_settings_opening_pdfs))
        Group { DefaultPdfRow() }
      }
    }

    item(key = "settings-scanning") {
      Column {
        GroupLabel(stringResource(R.string.app_settings_scanning))
        Group {
          ListRow(
            stringResource(R.string.app_settings_searchable), first = true, lead = { Lead(I.textRecognition) },
            subtitle = stringResource(R.string.app_settings_searchable_sub),
            onClick = { ScanPrefs.save(!ScanPrefs.searchable) },
          ) { Toggle(ScanPrefs.searchable) { ScanPrefs.save(it) } }
        }
      }
    }
  }

  if (clearConfirm) {
    ConfirmDialog(
      stringResource(R.string.app_settings_delete_title), pluralStringResource(R.plurals.app_settings_delete_message, files.size, files.size),
      stringResource(R.string.app_settings_delete_action), danger = true, requireTyping = stringResource(R.string.app_confirm_word), onDismiss = { clearConfirm = false },
    ) { clearFiles() }
  }
}

@Composable
fun Lead(glyph: Int, danger: Boolean = false) {
  Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { Icon(glyph, 20.dp, if (danger) c.accent else c.sub) }
}

/**
 * The interface is fixed to Brazilian Portuguese. On Android 13+ this also overrides any previous per-app
 * language choice and prevents the app from following the phone's language.
 */
object AppLanguage {
  private const val TAG = "pt-BR"
  private val appLocale = Locale.forLanguageTag(TAG)

  fun wrap(base: Context): Context {
    Locale.setDefault(appLocale)
    if (Build.VERSION.SDK_INT >= 33) {
      runCatching {
        val manager = base.getSystemService(LocaleManager::class.java)
        if (manager.applicationLocales.toLanguageTags() != TAG) {
          manager.applicationLocales = LocaleList.forLanguageTags(TAG)
        }
      }
    }
    val configuration = Configuration(base.resources.configuration).apply {
      setLocale(appLocale)
      setLocales(LocaleList(appLocale))
    }
    return base.createConfigurationContext(configuration)
  }
}

// A newer release on GitHub: checked once per launch with one request to GitHub's public API (no account, nothing
// about the user sent). `latest` is set only when that release is newer than this build.
object Updates {
  var latest by mutableStateOf<Pair<String, String>?>(null) // tag, release page
    private set
  var checked by mutableStateOf(false)
    private set

  suspend fun check() {
    if (checked) return
    val found = withContext(Dispatchers.IO) {
      runCatching {
        val conn = URL("https://api.github.com/repos/${Star.ACCOUNT}/pdf-tools/releases/latest").openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        try { JSONObject(conn.inputStream.bufferedReader().use { it.readText() }) } finally { conn.disconnect() }
      }.getOrNull()
    } ?: return // offline or rate-limited: try again next launch
    val current = runCatching { appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName }.getOrNull() ?: return
    val tag = found.optString("tag_name")
    if (isNewer(tag, current)) latest = tag to found.optString("html_url", "${Star.REPO}/releases")
    checked = true
  }
}

/** "v2.2.0" against "2.1.0": numeric part by part, a missing part counts as 0, a "v" prefix is ignored. */
fun isNewer(tag: String, current: String): Boolean {
  fun parts(s: String) = s.trim().trimStart('v', 'V').substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
  val a = parts(tag)
  val b = parts(current)
  for (i in 0 until maxOf(a.size, b.size)) {
    val x = a.getOrElse(i) { 0 }
    val y = b.getOrElse(i) { 0 }
    if (x != y) return x > y
  }
  return false
}
