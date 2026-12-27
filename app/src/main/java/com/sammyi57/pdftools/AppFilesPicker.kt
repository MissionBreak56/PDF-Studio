package com.sammyi57.pdftools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private data class Entry(val name: String, val path: String, val size: Long, val modified: Long, val folder: String)

@Composable
fun AppFilesPicker(multi: Boolean, already: List<String>, onClose: () -> Unit, onSelect: (List<Picked>) -> Unit) {
  val scope = rememberCoroutineScope()
  var folder by remember { mutableStateOf<String?>(null) }
  var query by remember { mutableStateOf("") }
  val phone = remember { listAllFiles().filter { it.name.lowercase().endsWith(".pdf") } }
  var selected by remember { mutableStateOf(phone.filter { it.path in already }.associate { it.path to Picked(it.name, it.path, it.size) }) }
  val root = remember { rootFolder().path }
  val all = phone.map { file ->
    Entry(file.name, file.path, file.size, file.modified, java.io.File(file.path).parent?.takeIf { it != root }?.let { java.io.File(it).name } ?: "")
  }
  val folders = listFolders().map { item -> item.name to all.count { it.folder == item.name } }
  val needle = query.trim().lowercase()
  val shown = if (needle.isNotEmpty()) all.filter { it.name.lowercase().contains(needle) }
    else all.filter { it.folder == (folder ?: "") }

  BackHandler {
    when {
      query.isNotEmpty() -> query = ""
      folder != null -> folder = null
      else -> onClose()
    }
  }

  val finish: (List<Picked>) -> Unit = { files -> onSelect(files); onClose() }

  FullSheet(onClose, c.bg) {
    Column(Modifier.fillMaxSize()) {
      Column(Modifier.background(c.surface).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
          if (folder != null && needle.isEmpty()) IconBtn(I.arrowLeft, 24.dp, label = stringResource(R.string.files_back)) { folder = null }
          else Box(Modifier.size(40.dp).background(c.accentSoft, RoundedCornerShape(Radius.control)), contentAlignment = Alignment.Center) { Icon(I.folderOutline, 24.dp, c.accent) }
          Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            T(if (multi) stringResource(R.string.files_select_pdfs) else stringResource(R.string.files_select_pdf), Type.title.copy(fontSize = Type.title.fontSize * 0.72f))
            T(if (needle.isNotEmpty()) stringResource(R.string.files_search_in_app) else folder ?: stringResource(R.string.files_pick_sub_app), Type.small, c.sub, maxLines = 1)
          }
          IconBtn(I.close, 22.dp, label = stringResource(R.string.files_close), onClick = onClose)
        }
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
          SearchField(query, { query = it }, stringResource(R.string.files_search_saved_pdfs))
        }
      }

      Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (needle.isEmpty() && folder == null) Group {
          ListRow(
            stringResource(R.string.files_browse_storage), first = true, lead = { Lead(I.cellphone) },
            subtitle = stringResource(R.string.files_browse_storage_sub), chevron = true,
            onClick = {
              scope.launch {
                val got = pickPdfs(multi)
                if (got.isNotEmpty()) finish(if (multi) selected.values.toList() + got else got)
              }
            },
          )
        }
        if (needle.isEmpty() && folder == null && folders.isNotEmpty()) {
          GroupLabel(stringResource(R.string.files_folders))
          Group {
            folders.forEachIndexed { index, (name, count) ->
              ListRow(name, first = index == 0, lead = { FolderGlyph(32.dp) }, subtitle = pluralStringResource(R.plurals.files_n_pdfs, count, count), chevron = true, onClick = { folder = name })
            }
          }
        }
        if (shown.isNotEmpty()) {
          val allOn = shown.all { it.path in selected }
          GroupLabel(
            when {
              needle.isNotEmpty() -> pluralStringResource(R.plurals.files_n_pdfs_found, shown.size, shown.size)
              folder != null -> folder!!
              folders.isNotEmpty() -> stringResource(R.string.files_in_root)
              else -> stringResource(R.string.files_all_saved_pdfs)
            },
            if (multi) (if (allOn) stringResource(R.string.files_deselect_all) else stringResource(R.string.files_select_all)) else null,
            {
              selected = if (allOn) selected - shown.map { it.path }.toSet()
                else selected + shown.associate { it.path to Picked(it.name, it.path, it.size) }
            },
          )
          Group {
            shown.forEachIndexed { index, item ->
              val on = item.path in selected
              ListRow(
                stem(item.name), first = index == 0, marquee = true, titleColor = if (on) c.accent else null,
                lead = { Row(verticalAlignment = Alignment.CenterVertically) { if (multi) { CheckMark(on); Spacer(Modifier.size(10.dp)) }; DocGlyph() } },
                subtitle = "${fmtSize(item.size)} · ${fmtDate(item.modified)}", chevron = !multi,
                onClick = {
                  val picked = Picked(item.name, item.path, item.size)
                  if (!multi) finish(listOf(picked))
                  else selected = if (on) selected - item.path else selected + (item.path to picked)
                },
              )
            }
          }
        } else {
          Empty(
            { ToolArt("files", 80.dp) },
            when { needle.isNotEmpty() -> stringResource(R.string.files_no_matching_pdfs); folder != null -> stringResource(R.string.files_folder_empty); else -> stringResource(R.string.files_no_saved_pdfs) },
            when { needle.isNotEmpty() -> stringResource(R.string.files_pdfs_none_match, query); folder != null -> stringResource(R.string.files_pdfs_will_appear_folder); else -> stringResource(R.string.files_pdfs_will_appear) },
          )
        }
      }

      if (multi) {
        Row(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            T(if (selected.isNotEmpty()) pluralStringResource(R.plurals.files_n_pdfs_selected, selected.size, selected.size) else stringResource(R.string.files_none_selected), Type.bold)
            if (selected.isNotEmpty()) T(stringResource(R.string.files_clear_all), Type.small, c.accent, Modifier.tap { selected = emptyMap() })
          }
          Btn(if (selected.isNotEmpty()) stringResource(R.string.files_add_n, selected.size) else stringResource(R.string.files_select_pdfs), enabled = selected.isNotEmpty()) { finish(selected.values.toList()) }
        }
      } else Spacer(Modifier.navigationBarsPadding())
    }
  }
}
