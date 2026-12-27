package com.sammyi57.pdftools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Filter {
  All, Pdf, Zip, Recent;

  val label get() = when (this) { All -> str(R.string.files_filter_all); Pdf -> "PDF"; Zip -> "ZIP"; Recent -> str(R.string.files_filter_recent) }
}

/** Saved: files created by the app. Phone: PDFs available on the device. */
private enum class Place { Saved, Phone }

private sealed interface Menu {
  data class OfFile(val f: Saved) : Menu
  data class OfFolder(val f: Folder, val count: Int) : Menu
}

@Composable
fun FilesTab() {
  val nav = LocalNav.current
  val scope = rememberCoroutineScope()
  var folderPath by rememberSaveable { mutableStateOf<String?>(null) }
  var place by rememberSaveable { mutableStateOf(Place.Saved) }
  var filter by rememberSaveable { mutableStateOf(Filter.All) }
  var query by rememberSaveable { mutableStateOf("") }

  val version = Store.version
  val phoneFiles = rememberPhoneFiles(query, active = place == Place.Phone)
  val index by produceState<SavedFilesIndex?>(initialValue = null, key1 = version) {
    value = withContext(Dispatchers.IO) { listSavedFilesIndex() }
  }
  val folders = index?.folders?.map { (folder, contents) -> folder to contents.size }.orEmpty()
  val folder = folders.firstOrNull { it.first.path == folderPath }?.first
  val files = index?.filesIn(folderPath).orEmpty()
  val all = index?.all.orEmpty()
  val scans by produceState(initialValue = emptyMap<String, String>(), key1 = version) {
    value = withContext(Dispatchers.IO) { listDocs().mapNotNull { d -> d.pdf?.let { it.name to d.id } }.toMap() }
  }


  val folderName = if (place == Place.Saved) folder?.name else null
  val goBack = { folderPath = null; query = ""; filter = Filter.All }
  BackHandler(folderName != null) { goBack() }

  var prompt by remember { mutableStateOf<PromptSpec?>(null) }
  var confirm by remember { mutableStateOf<ConfirmSpec?>(null) }
  var menu by remember { mutableStateOf<Menu?>(null) }
  var moving by remember { mutableStateOf<Saved?>(null) }
  var deviceSaveMessage by remember { mutableStateOf<String?>(null) }
  var exporting by remember { mutableStateOf<Pair<Saved, Boolean>?>(null) }

  val needle = query.trim().lowercase()
  val filtered = remember(files, filter, needle) {
    files.filter {
      when (filter) {
        Filter.Pdf -> it.name.endsWith(".pdf", ignoreCase = true)
        Filter.Zip -> it.name.endsWith(".zip", ignoreCase = true)
        Filter.Recent -> System.currentTimeMillis() - it.modified < 7 * 86_400_000L
        Filter.All -> true
      } && (needle.isEmpty() || it.name.contains(needle, ignoreCase = true))
    }
  }
  val filteredBytes = remember(filtered) { filtered.sumOf { it.size } }
  val fileGroups = remember(filtered) { byDay(filtered) { it.modified } }
  val subtitle = when {
    needle.isNotEmpty() || filter != Filter.All -> if (filtered.isNotEmpty()) stringResource(R.string.files_sub_count_size, pluralStringResource(R.plurals.files_n_files, filtered.size, filtered.size), fmtSize(filteredBytes)) else stringResource(R.string.files_sub_none_match)
    folder != null -> if (files.isNotEmpty()) stringResource(R.string.files_sub_count_size, pluralStringResource(R.plurals.files_n_files, files.size, files.size), fmtSize(filteredBytes)) else stringResource(R.string.files_sub_empty_folder)
    all.isNotEmpty() && folders.isNotEmpty() -> stringResource(R.string.files_sub_across, pluralStringResource(R.plurals.files_n_files, all.size, all.size), pluralStringResource(R.plurals.files_n_folders, folders.size, folders.size), fmtSize(all.sumOf { it.size }))
    all.isNotEmpty() -> stringResource(R.string.files_sub_on_phone, pluralStringResource(R.plurals.files_n_files, all.size, all.size), fmtSize(all.sumOf { it.size }))
    folders.isNotEmpty() -> pluralStringResource(R.plurals.files_n_folders, folders.size, folders.size)
    else -> null
  }

  val newFolder = { prompt = PromptSpec(str(R.string.files_new_folder_title), str(R.string.files_new_folder_msg), str(R.string.files_folder_name), "", str(R.string.files_create)) { createFolder(it) } }
  val deleteFile = { f: Saved ->
    confirm = ConfirmSpec(str(R.string.files_delete_file_q), str(R.string.files_delete_file_msg, f.name)) { removeFile(f.path) }
  }
  val deleteFolder = { f: Folder, count: Int ->
    confirm = ConfirmSpec(
      str(R.string.files_delete_folder_q),
      if (count == 0) str(R.string.files_delete_folder_msg_empty, f.name)
      else str(R.string.files_delete_folder_msg, f.name, plurals(R.plurals.files_n_files, count)),
    ) { removeFolder(f.path) }
  }


  LazyScreen {
    item(key = "files-header") {
      Column {
        if (folderName != null) {
          Row(Modifier.padding(top = 4.dp).tap(scaleTo = 0.95f, onClick = goBack).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(I.arrowLeft, 20.dp)
            Spacer(Modifier.size(6.dp))
            T(stringResource(R.string.files_all_files), Type.med, c.sub)
          }
          LargeTitle(folderName, subtitle)
        } else {
          LargeTitle(stringResource(R.string.files_title), if (place == Place.Phone) stringResource(R.string.files_sub_phone) else subtitle)
          Segmented(
            listOf(Place.Saved to stringResource(R.string.files_place_saved), Place.Phone to stringResource(R.string.files_place_phone)),
            place,
            icons = listOf(I.folderOutline, I.cellphone),
          ) { place = it; query = "" }
          Spacer(Modifier.height(12.dp))
        }
        SearchField(query, { query = it }, if (place == Place.Phone) stringResource(R.string.files_search_phone) else stringResource(R.string.files_search))
      }
    }

    if (place == Place.Phone) {
      PhoneFiles(phoneFiles)
    } else {
      val showFolders = folder == null && needle.isEmpty() && (folders.isNotEmpty() || files.isNotEmpty())
      if (showFolders) item(key = "saved-folders") {
        Column {
          GroupLabel(if (folders.isEmpty()) stringResource(R.string.files_folders) else stringResource(R.string.files_folders_n, folders.size), first = true)
          Row(Modifier.padding(top = 4.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NewFolderCard(newFolder)
            folders.forEach { (f, n) ->
              FolderCard(f.name, n, onOpen = { folderPath = f.path; query = ""; filter = Filter.All }) { menu = Menu.OfFolder(f, n) }
            }
          }
        }
      }
      when {
        files.isEmpty() && needle.isEmpty() && showFolders -> item(key = "files-outside-folder") {
          T(stringResource(R.string.files_outside_folder), Type.small, c.sub, Modifier.fillMaxWidth().padding(top = 28.dp), align = TextAlign.Center)
        }
        files.isEmpty() && needle.isEmpty() -> item(key = "files-empty") {
          Empty(
            { Illustration(R.drawable.illo_add_files, Modifier.fillMaxWidth(0.56f)) },
            if (folder != null) stringResource(R.string.files_folder_empty) else stringResource(R.string.files_no_files_yet),
            if (folder != null) stringResource(R.string.files_folder_empty_hint) else stringResource(R.string.files_no_files_hint),
          ) {
            if (folder != null) Btn(stringResource(R.string.files_back_to_all), Modifier.fillMaxWidth(), kind = BtnKind.Secondary, onClick = goBack)
            else {
              Btn(stringResource(R.string.files_create_folder), Modifier.fillMaxWidth(), I.folderPlusOutline, onClick = newFolder)
              Btn(stringResource(R.string.files_scan_document), Modifier.fillMaxWidth(), I.cameraOutline, BtnKind.Secondary) { nav.scan() }
              Btn(stringResource(R.string.files_browse_tools), Modifier.fillMaxWidth(), kind = BtnKind.Secondary) { nav.show(Tab.Tools) }
            }
          }
        }
        else -> {
          item(key = "files-filters") {
            Row(
              Modifier.padding(top = if (showFolders) 22.dp else 12.dp, bottom = 14.dp).horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Filter.entries.forEach { f -> Chip(f.label, filter == f) { filter = f } }
            }
          }
          if (filtered.isEmpty()) item(key = "files-no-match") {
            T(stringResource(R.string.files_no_match, needle.ifEmpty { filter.label }), Type.body, c.sub, Modifier.fillMaxWidth().padding(top = 28.dp), align = TextAlign.Center)
          }
          fileGroups.forEachIndexed { gi, group ->
            val (label, dayFiles) = group
            item(key = "files-day-$gi-$label") { GroupLabel(label, first = gi == 0) }
            items(dayFiles, key = { it.path }) { f ->
              LazyFileRow(f, onMenu = { menu = Menu.OfFile(f) })
            }
          }
        }
      }
    }
  }


  menu?.let { m ->
    ModalBottomSheet({ menu = null }, containerColor = c.surface) {
      Column(Modifier.padding(horizontal = 14.dp).padding(bottom = 18.dp).navigationBarsPadding()) {
        val title = when (m) { is Menu.OfFile -> m.f.name; is Menu.OfFolder -> m.f.name }
        T(title, Type.bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), maxLines = 1)
        val pick = { run: () -> Unit -> { menu = null; run() } }
        when (m) {
          is Menu.OfFile -> {
            val f = m.f
            scans[f.name]?.let { id -> MenuRow(I.fileDocumentEditOutline, stringResource(R.string.files_edit_scan), onClick = pick { nav.scan(id) }) }
            MenuRow(I.shareVariantOutline, stringResource(R.string.files_share), onClick = pick { share(f.path, f.name) })
            MenuRow(I.cellphoneArrowDown, stringResource(R.string.files_save_device), onClick = pick {
              scope.launch {
                try {
                  val folder = saveToDevice(f)
                  if (folder.isNotEmpty()) deviceSaveMessage = str(R.string.files_saved_to, folder)
                } catch (e: Exception) {
                  deviceSaveMessage = e.message?.takeIf { it.isNotBlank() } ?: str(R.string.files_something_wrong)
                }
              }
            })
            if (kindOf(f.name) == DocKind.Pdf) {
              MenuRow(I.fileWordOutline, stringResource(R.string.files_save_word), onClick = pick { exporting = f to true })
              MenuRow(I.fileImageOutline, stringResource(R.string.files_save_jpeg), onClick = pick { exporting = f to false })
            }
            MenuRow(I.pencilOutline, stringResource(R.string.files_rename), onClick = pick {
              prompt = PromptSpec(str(R.string.files_rename_file_title), str(R.string.files_rename_quoted, f.name), str(R.string.files_file_name), stem(f.name), str(R.string.files_save)) { relinkPdf(f.path, renameFile(f, it)) }
            })
            MenuRow(I.folderMoveOutline, stringResource(R.string.files_move_to_folder), onClick = pick { moving = f })
            MenuRow(I.deleteOutline, stringResource(R.string.files_delete), color = c.accent, onClick = pick { deleteFile(f) })
          }
          is Menu.OfFolder -> {
            MenuRow(I.pencilOutline, stringResource(R.string.files_rename), onClick = pick {
              prompt = PromptSpec(str(R.string.files_rename_folder_title), str(R.string.files_rename_quoted, m.f.name), str(R.string.files_folder_name), m.f.name, str(R.string.files_save)) { renameFolder(m.f.path, it) }
            })
            MenuRow(I.deleteOutline, stringResource(R.string.files_delete), color = c.accent, onClick = pick { deleteFolder(m.f, m.count) })
          }
        }
      }
    }
  }

  prompt?.let { p -> PromptDialog(p.title, p.initial, p.subtitle, p.placeholder, p.submit, onClose = { prompt = null }, onSubmit = p.run) }
  confirm?.let { cf -> ConfirmDialog(cf.title, cf.message, stringResource(R.string.files_delete), danger = true, onDismiss = { confirm = null }, onConfirm = cf.run) }



  moving?.let { f ->
    AppDialog({ moving = null }, stringResource(R.string.files_move_file), f.name) {
      Column(Modifier.padding(top = 12.dp, bottom = 16.dp)) {
        if (folder != null) {
          MenuRow(I.homeOutline, stringResource(R.string.files_move_root), stringResource(R.string.files_move_out), c.accent, trailing = { Icon(I.chevronRight, 20.dp, c.faint) }) { moveFileToRoot(f.path); moving = null }
        }
        val targets = folders.filter { it.first.path != folder?.path }
        targets.forEach { (t, n) ->
          Row(
            Modifier.fillMaxWidth().tap(pressed = c.sunken, shape = RoundedCornerShape(Radius.tile)) { moveFile(f.path, t.path); moving = null }.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FolderGlyph(28.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
              T(t.name, Type.item)
              T(pluralStringResource(R.plurals.files_n_files, n, n), Type.small, c.sub)
            }
            Icon(I.chevronRight, 20.dp, c.faint)
          }
        }
        if (targets.isEmpty() && folder == null) {
          T(stringResource(R.string.files_no_folders), Type.small, c.sub, Modifier.fillMaxWidth().padding(vertical = 16.dp), align = TextAlign.Center)
        }
      }
      Btn(stringResource(R.string.files_cancel), Modifier.fillMaxWidth(), kind = BtnKind.Secondary) { moving = null }
    }
  }

  deviceSaveMessage?.let { message ->
    AppDialog({ deviceSaveMessage = null }, stringResource(R.string.files_save_device), message) {
      Btn(stringResource(R.string.files_ok), Modifier.fillMaxWidth().padding(top = 18.dp), kind = BtnKind.Secondary) { deviceSaveMessage = null }
    }
  }
  exporting?.let { (pdf, word) -> ExportDialog(pdf, word) { exporting = null } }
}

@Composable
private fun LazyFileRow(file: Saved, onMenu: () -> Unit) {
  Group(Modifier.padding(bottom = 4.dp)) {
    ListRow(
      stem(file.name), first = true, lead = { DocGlyph(kindOf(file.name)) }, marquee = true,
      subtitle = "${fmtSize(file.size)} · ${fmtTime(file.modified)}",
      onClick = { openFile(file.path, file.name) }, onLongClick = onMenu,
    ) {
      IconBtn(I.dotsVertical, color = c.sub, label = stringResource(R.string.files_more), onClick = onMenu)
    }
  }
}

private val FOLDER_CARD = 128.dp

@Composable
private fun NewFolderCard(onClick: () -> Unit) {
  val shape = RoundedCornerShape(Radius.group)
  Column(
    Modifier.width(FOLDER_CARD).height(112.dp).tap(shape = shape, scaleTo = 0.95f, label = stringResource(R.string.files_new_folder_card), onClick = onClick)
      .background(c.accentSoft, shape).padding(14.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Box(Modifier.size(38.dp).background(c.surface, CircleShape), contentAlignment = Alignment.Center) { Icon(I.plus, 20.dp, c.accent) }
    T(stringResource(R.string.files_new_folder_card), Type.bold, c.accent, maxLines = 1)
  }
}

@Composable
private fun FolderCard(name: String, count: Int, onOpen: () -> Unit, onMore: () -> Unit) {
  val shape = RoundedCornerShape(Radius.group)
  Box(
    Modifier.width(FOLDER_CARD).height(112.dp).tap(shape = shape, scaleTo = 0.95f, label = stringResource(R.string.files_open_folder, name), onLongClick = onMore, onClick = onOpen)
      .background(c.surface, shape).border(0.6.dp, c.lineStrong, shape),
  ) {
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
      FolderGlyph(40.dp)
      Column {
        T(name, Type.bold, maxLines = 1)
        T(pluralStringResource(R.plurals.files_n_files, count, count), Type.small, c.sub, maxLines = 1)
      }
    }
    Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { IconBtn(I.dotsVertical, 18.dp, c.sub, stringResource(R.string.files_more), onClick = onMore) }
  }
}

private class PromptSpec(val title: String, val subtitle: String, val placeholder: String, val initial: String, val submit: String, val run: (String) -> Unit)
private class ConfirmSpec(val title: String, val message: String, val run: () -> Unit)

// Files → Save as Word doc / Save as JPEG: converts, then offers where else the result should go.
@Composable
private fun ExportDialog(pdf: Saved, word: Boolean, onClose: () -> Unit) {
  val scope = rememberCoroutineScope()
  var file by remember { mutableStateOf<Saved?>(null) }
  var failed by remember { mutableStateOf(false) }
  var busy by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf(mapOf<String, String>()) }
  LaunchedEffect(pdf) {
    // Closing while it converts only hides the dialog: the file still lands in Files.
    try { file = withContext(Dispatchers.IO) { exportAs(pdf, word) } } catch (_: Exception) { failed = true }
  }
  val f = file
  when {
    failed -> AppDialog(onClose, stringResource(R.string.files_export_failed), stringResource(R.string.files_export_failed_hint)) {
      Btn(stringResource(R.string.files_ok), Modifier.fillMaxWidth().padding(top = 18.dp), kind = BtnKind.Secondary, onClick = onClose)
    }
    f == null -> AppDialog(onClose, if (word) stringResource(R.string.files_saving_word) else stringResource(R.string.files_saving_jpeg), stringResource(R.string.files_saving_hint)) {
      Spinner(modifier = Modifier.padding(vertical = 20.dp).align(Alignment.CenterHorizontally))
    }
    else -> {
      val many = f.name.lowercase().endsWith(".zip")
      val run = { key: String, fn: suspend () -> String? ->
        if (busy.isEmpty()) scope.launch {
          busy = key
          try { fn()?.let { notes = notes + (key to it) } } catch (e: Exception) { notes = notes + (key to (e.message ?: str(R.string.files_something_wrong))) }
          busy = ""
        }
        Unit
      }
      AppDialog(onClose, if (word) stringResource(R.string.files_word_saved) else if (many) stringResource(R.string.files_jpegs_saved) else stringResource(R.string.files_jpeg_saved), stringResource(R.string.files_saved_sub, f.name, fmtSize(f.size))) {
        Column(Modifier.padding(top = 10.dp)) {
          val option = @Composable { key: String, glyph: Int, title: String, sub: String, fn: suspend () -> String? ->
            MenuRow(glyph, title, notes[key] ?: sub, trailing = { if (busy == key) Spinner() }) { run(key, fn) }
          }
          option("open", I.openInNew, stringResource(R.string.files_open), if (word) stringResource(R.string.files_open_word_sub) else if (many) stringResource(R.string.files_open_zip_sub) else stringResource(R.string.files_open_jpeg_sub)) { openFile(f.path, f.name); null }
          option("device", I.cellphoneArrowDown, stringResource(R.string.files_save_device), stringResource(R.string.files_save_device_sub)) { saveToDevice(f).takeIf { it.isNotEmpty() }?.let { str(R.string.files_saved_to, it) } }
          option("share", I.shareVariantOutline, stringResource(R.string.files_share), stringResource(R.string.files_share_sub)) { share(f.path, f.name); null }
        }
      }
    }
  }
}
