package com.pdfstudio.app

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
  val updateScope = rememberCoroutineScope()
  LaunchedEffect(Unit) { Updates.check() }

  LazyScreen {
    item(key = "settings-header") { LargeTitle(stringResource(R.string.app_settings_title)) }

    item(key = "settings-updates") {
      Column {
        GroupLabel(stringResource(R.string.app_settings_updates))
        Group {
          val update = Updates.latest
          val busy = Updates.phase == UpdatePhase.Checking || Updates.phase == UpdatePhase.Downloading
          val label = when {
            busy && Updates.phase == UpdatePhase.Checking -> stringResource(R.string.app_settings_update_checking)
            busy -> stringResource(R.string.app_settings_update_downloading)
            Updates.readyToInstall -> stringResource(R.string.app_settings_update_install)
            update != null -> stringResource(R.string.app_settings_update_download_install)
            else -> stringResource(R.string.app_settings_update_check)
          }
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T(stringResource(R.string.app_settings_current_version, version), Type.small, c.sub)
            if (update != null) {
              T(stringResource(R.string.app_settings_update_available, update.tag), Type.body, c.ink)
              T(update.asset.name, Type.small, c.sub)
              if (update.notes.isNotBlank()) T(update.notes.take(240), Type.small, c.sub, maxLines = 4)
            }
            val status = when (Updates.phase) {
              UpdatePhase.Idle -> stringResource(R.string.app_settings_update_status_idle)
              UpdatePhase.Checking -> stringResource(R.string.app_settings_update_status_checking)
              UpdatePhase.Available -> stringResource(R.string.app_settings_update_status_available)
              UpdatePhase.UpToDate -> stringResource(R.string.app_settings_update_status_up_to_date)
              UpdatePhase.Unsupported -> stringResource(R.string.app_settings_update_status_unsupported)
              UpdatePhase.Downloading -> stringResource(R.string.app_settings_update_status_downloading, Updates.progress)
              UpdatePhase.ReadyToInstall -> stringResource(R.string.app_settings_update_status_ready)
              UpdatePhase.PermissionRequired -> stringResource(R.string.app_settings_update_status_permission)
              UpdatePhase.InstallerLaunched -> stringResource(R.string.app_settings_update_status_installer)
              UpdatePhase.Error -> stringResource(R.string.app_settings_update_status_error, Updates.lastError.orEmpty())
            }
            T(status, Type.small, c.sub)
            if (Updates.phase == UpdatePhase.Downloading) {
              LinearProgressIndicator(
                progress = { (Updates.progress / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = c.accent,
                trackColor = c.sunken,
              )
            }
            Btn(
              label,
              Modifier.fillMaxWidth(),
              icon = if (Updates.readyToInstall || update != null) I.downloadOutline else I.sync,
              busy = busy,
              enabled = !busy,
            ) {
              when {
                Updates.readyToInstall -> Updates.install()
                update != null -> updateScope.launch {
                  Updates.download()
                  if (Updates.readyToInstall) Updates.install()
                }
                else -> updateScope.launch { Updates.check(force = true) }
              }
            }
          }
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
