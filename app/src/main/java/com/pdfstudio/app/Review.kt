package com.pdfstudio.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as Pen
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Adobe Scan's review screen: swipe through pages, a thumbnail strip with long-press multi-select, and the edit toolbar
// (Add, Retake, Crop, Rotate, Filters, Adjust, Cleanup, Markup, Resize, Reorder, Reset, Delete) before Save PDF.

@Composable
fun Review(
  doc: ScanDoc,
  setDoc: ((ScanDoc) -> ScanDoc) -> Unit,
  onClose: () -> Unit,
  onSave: suspend () -> Unit,
  onAddMore: () -> Unit,
  onRetake: (ScanPage) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val pages = doc.pages
  val count = androidx.compose.runtime.rememberUpdatedState(pages.size)
  val pager = rememberPagerState { count.value }
  val index = pager.currentPage.coerceIn(0, max(0, pages.size - 1))
  val current = pages.getOrNull(index) ?: return
  var selected by remember { mutableStateOf<List<String>>(emptyList()) }
  var sheet by remember { mutableStateOf("") } // filters | adjust | resize
  var modal by remember { mutableStateOf("") } // crop | cleanup | markup | reorder | delete | rename | reset
  var saving by remember { mutableStateOf(false) }
  var filterAll by remember { mutableStateOf(false) } // Filters: every pick goes to all pages
  val selecting = selected.isNotEmpty()
  val targets = if (selecting) selected else listOf(current.id)

  BackHandler(selecting) { selected = emptyList() }
  BackHandler(sheet.isNotEmpty() && !selecting) { sheet = "" }

  // Unchanged shots keep their render; edited ones get a new rev and render again.
  val editShots = { ids: List<String>, fn: (Shot, ScanPage) -> Shot? ->
    setDoc { d ->
      d.copy(pages = d.pages.map { p ->
        if (p.id !in ids) p else p.copy(shots = p.shots.map { s -> fn(s, p)?.takeIf { it != s }?.copy(rev = s.rev + 1) ?: s })
      })
    }
  }
  val editPages = { ids: List<String>, fn: (ScanPage) -> ScanPage -> setDoc { d -> d.copy(pages = d.pages.map { if (it.id in ids) fn(it) else it }) } }
  val toggle = { id: String -> selected = if (id in selected) selected - id else selected + id }
  val removePages = {
    val gone = targets.size >= pages.size // photos stay on disk until saved or discarded, so Discard can bring them back
    setDoc { d -> d.copy(pages = d.pages.filter { it.id !in targets }) }
    selected = emptyList()
    if (gone) onAddMore() // nothing left: back to the camera, like Adobe
  }

  Column(Modifier.fillMaxSize().background(ScanUi.bg).statusBarsPadding().navigationBarsPadding()) {
    AnimatedContent(selecting, label = "bar", transitionSpec = { fadeIn(tween(75)) togetherWith fadeOut(tween(75)) }) { sel ->
      Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (sel) {
          Tap(I.close, stringResource(R.string.scan_cancel_selection)) { selected = emptyList() }
          T(stringResource(R.string.scan_selected, selected.size), Type.bold.copy(fontSize = 16.sp), ScanUi.text, Modifier.weight(1f))
          T(stringResource(R.string.scan_select_all), Type.bold, ScanUi.accent, Modifier.tap { selected = pages.map { it.id } }.padding(horizontal = 12.dp, vertical = 12.dp))
        } else {
          Tap(I.arrowLeft, stringResource(R.string.scan_back), onClick = onClose)
          Row(Modifier.weight(1f).tap(scaleTo = 0.97f, label = stringResource(R.string.scan_rename)) { modal = "rename" }.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            T(doc.name, Type.bold.copy(fontSize = 16.sp), ScanUi.text, Modifier.weight(1f, fill = false), maxLines = 1)
            Spacer(Modifier.size(6.dp))
            Icon(I.pencilOutline, 15.dp, ScanUi.dim)
          }
          val ready = doc.isRendered && !saving
          Row(
            Modifier.padding(end = 4.dp).tap(enabled = ready, shape = CircleShape, scaleTo = 0.94f) { scope.launch { saving = true; try { onSave() } finally { saving = false } } }
              .graphicsLayer { alpha = if (ready) 1f else 0.6f }.background(ScanUi.accent, CircleShape).padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (!ready) Spinner(ScanUi.onAccent, 16.dp) else Icon(I.filePdfBox, 18.dp, ScanUi.onAccent)
            Spacer(Modifier.size(6.dp))
            T(if (doc.pdf != null) stringResource(R.string.scan_update_pdf) else stringResource(R.string.scan_save_pdf), Type.bold, ScanUi.onAccent)
          }
        }
      }
    }

    Box(Modifier.weight(1f).fillMaxWidth()) {
      HorizontalPager(pager, Modifier.fillMaxSize(), key = { pages.getOrNull(it)?.id ?: it }) { i ->
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          pages.getOrNull(i)?.let { PagePreview(it, maxWidth - 40.dp, maxHeight - 40.dp, flat = false) }
        }
      }
      T("${index + 1} / ${pages.size}", Type.num, ScanUi.text, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).background(ScanUi.raised, CircleShape).border(0.6.dp, ScanUi.line, CircleShape).padding(horizontal = 12.dp, vertical = 4.dp))
    }

    val strip = rememberLazyListState()
    LaunchedEffect(index) { runCatching { strip.animateScrollToItem(max(0, index - 2)) } }
    LazyRow(state = strip, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
      itemsIndexed(pages, key = { _, p -> p.id }) { i, p ->
        val on = if (selecting) p.id in selected else i == index
        val border by animateColorAsState(if (on) ScanUi.accent else Color.Transparent, label = "thumb")
        Box(
          Modifier.animateItem().size(62.dp, 76.dp).clip(RoundedCornerShape(8.dp)).background(ScanUi.panel).border(2.dp, border, RoundedCornerShape(8.dp))
            .pointerInput(p.id, selecting) {
              detectTapGestures(onLongPress = { toggle(p.id) }) { if (selecting) toggle(p.id) else scope.launch { pager.animateScrollToPage(i) } }
            },
          contentAlignment = Alignment.Center,
        ) {
          PagePreview(p, 48.dp, 62.dp, flat = true)
          if (selecting) {
            Box(
              Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp).background(if (p.id in selected) ScanUi.accent else ScanUi.scrim, CircleShape).border(2.dp, Color.White, CircleShape),
              contentAlignment = Alignment.Center,
            ) { if (p.id in selected) Icon(I.check, 13.dp, ScanUi.onAccent) }
          }
        }
      }
      if (!selecting) item {
        Box(
          Modifier.size(62.dp, 76.dp).tap(scaleTo = 0.92f, label = stringResource(R.string.scan_add_pages), onClick = onAddMore).border(2.dp, ScanUi.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
          contentAlignment = Alignment.Center,
        ) { Icon(I.plus, 24.dp, ScanUi.accent) }
      }
    }

    AnimatedVisibility(sheet.isNotEmpty(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
      Column(Modifier.fillMaxWidth().background(ScanUi.panel)) {
        Box(Modifier.fillMaxWidth().height(0.6.dp).background(ScanUi.line))
        when (sheet) {
          "filters" -> FiltersSheet(current.shots[0], filterAll,
            onPick = { f -> editShots(if (filterAll) pages.map { it.id } else targets) { s, _ -> s.copy(filter = f) } },
            onToggleAll = {
              if (!filterAll) editShots(pages.map { it.id }) { s, _ -> s.copy(filter = current.shots[0].filter) }
              filterAll = !filterAll
            },
          )
          "adjust" -> AdjustSheet(current.shots[0], { b, k -> editShots(targets) { s, _ -> s.copy(brightness = b, contrast = k) } }) {
            editShots(pages.map { it.id }) { s, _ -> s.copy(brightness = current.shots[0].brightness, contrast = current.shots[0].contrast) }
          }
          "resize" -> Column {
            SheetHead(stringResource(R.string.scan_page_size)) { ApplyAll(current.size) { editPages(pages.map { it.id }) { it.copy(size = current.size) } } }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              PAGE_SIZES.forEach { (size, label) -> DarkChip(stringResource(label), current.size == size) { editPages(targets) { it.copy(size = size) } } }
            }
          }
        }
      }
    }

    val tools = listOf(
      Triple(I.plusBoxMultipleOutline, R.string.scan_tool_add, selecting) to onAddMore,
      Triple(I.cameraRetakeOutline, R.string.scan_retake, selecting) to { onRetake(current) },
      Triple(I.crop, R.string.scan_tool_crop, selecting) to { modal = "crop" },
      // ponytail: rotating clears that page's cleanup/markup strokes; transform the strokes instead if people mind.
      Triple(I.rotateRight, R.string.scan_tool_rotate, false) to { editShots(targets) { s, _ -> s.copy(rotation = (s.rotation + 90) % 360, strokes = emptyList()) } },
      Triple(I.imageFilterBlackWhite, R.string.scan_tool_filters, false) to { sheet = if (sheet == "filters") "" else "filters" },
      Triple(I.tuneVariant, R.string.scan_tool_adjust, false) to { sheet = if (sheet == "adjust") "" else "adjust" },
      Triple(I.eraser, R.string.scan_tool_cleanup, selecting) to { modal = "cleanup" },
      Triple(I.draw, R.string.scan_tool_markup, selecting) to { modal = "markup" },
      Triple(I.resize, R.string.scan_tool_resize, false) to { sheet = if (sheet == "resize") "" else "resize" },
      Triple(I.swapHorizontal, R.string.scan_tool_reorder, pages.size < 2) to { modal = "reorder" },
      Triple(I.restore, R.string.scan_reset, false) to { modal = "reset" },
      Triple(I.deleteOutline, R.string.scan_tool_delete, false) to { modal = "delete" },
    )
    Box(Modifier.fillMaxWidth().height(0.6.dp).background(ScanUi.line))
    Row(Modifier.fillMaxWidth().background(ScanUi.panel).horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 8.dp)) {
      tools.forEach { (spec, press) ->
        val (glyph, label, disabled) = spec
        val active = mapOf(R.string.scan_tool_filters to "filters", R.string.scan_tool_adjust to "adjust", R.string.scan_tool_resize to "resize")[label] == sheet
        val tint by animateColorAsState(if (active) ScanUi.accent else ScanUi.text, label = "tool")
        Column(
          Modifier.width(70.dp).graphicsLayer { alpha = if (disabled) 0.3f else 1f }.tap(enabled = !disabled, scaleTo = 0.88f, onClick = press).padding(vertical = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          val pill by animateColorAsState(if (active) ScanUi.accentSoft else Color.Transparent, label = "toolPill")
          Box(Modifier.size(48.dp, 30.dp).background(pill, CircleShape), contentAlignment = Alignment.Center) { Icon(glyph, 24.dp, tint) }
          T(stringResource(label), Type.med.copy(fontSize = 11.5.sp), tint, Modifier.padding(top = 3.dp))
        }
      }
    }
  }

  when (modal) {
    "crop" -> CropEditor(current, { modal = "" }) { corners ->
      editShots(listOf(current.id)) { sh, p -> val next = corners[p.shots.indexOf(sh)]; if (next == sh.corners) null else sh.copy(corners = next, strokes = emptyList()) }
      modal = ""
    }
    "cleanup", "markup" -> DrawEditor(current, modal, { modal = "" }) { strokes ->
      editShots(listOf(current.id)) { sh, p -> sh.copy(strokes = strokes[p.shots.indexOf(sh)]) }
      modal = ""
    }
    "reorder" -> FullSheet({ modal = "" }, ScanUi.bg) {
      Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
          Spacer(Modifier.size(48.dp))
          T(stringResource(R.string.scan_reorder_title), Type.bold.copy(fontSize = 16.sp), ScanUi.text, Modifier.weight(1f), align = TextAlign.Center)
          T(stringResource(R.string.scan_done), Type.bold, ScanUi.accent, Modifier.tap { modal = "" }.padding(12.dp))
        }
        T(stringResource(R.string.scan_reorder_hint), Type.small, ScanUi.dim, Modifier.fillMaxWidth(), align = TextAlign.Center)
        val scroll = rememberScrollState()
        val holder = remember { ScreenScroll(scroll) }
        androidx.compose.runtime.CompositionLocalProvider(LocalScreenScroll provides holder) {
          Column(Modifier.fillMaxSize().onGloballyPositioned { holder.window = it.boundsInWindow() }.verticalScroll(scroll).padding(16.dp)) {
            BoxWithConstraints {
              val cell = (maxWidth - 28.dp) / 3
              Reorderable(pages, { it.id }, { next -> setDoc { d -> d.copy(pages = next) } }, columns = 3, gap = 14.dp) { p, i, _ ->
                Column(Modifier.background(ScanUi.panel, RoundedCornerShape(8.dp)).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                  PagePreview(p, cell - 12.dp, 150.dp, flat = true)
                  T("${i + 1}", Type.label.copy(fontSize = 12.sp), ScanUi.text, Modifier.padding(top = 6.dp))
                }
              }
            }
          }
        }
      }
    }
    "delete" -> ConfirmDialog(
      if (targets.size > 1) pluralStringResource(R.plurals.scan_delete_pages_title, targets.size, targets.size) else stringResource(R.string.scan_delete_page_title),
      stringResource(R.string.scan_delete_page_msg), stringResource(R.string.scan_delete),
      danger = true, onDismiss = { modal = "" }, onConfirm = removePages,
    )
    "reset" -> ConfirmDialog(
      if (targets.size > 1) pluralStringResource(R.plurals.scan_reset_pages_title, targets.size, targets.size) else stringResource(R.string.scan_reset_page_title),
      stringResource(R.string.scan_reset_msg), stringResource(R.string.scan_reset), onDismiss = { modal = "" },
    ) {
      editShots(targets) { sh, p -> sh.withDefaults(p.kind, sh.detected) }
      selected = emptyList()
    }
    "rename" -> PromptDialog(stringResource(R.string.scan_rename_title), doc.name, onClose = { modal = "" }) { name -> setDoc { it.copy(name = name) } }
  }
}
