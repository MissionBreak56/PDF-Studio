package com.sammyi57.pdftools

import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

// Tokenized search: every word in the query must appear somewhere in the target. "split text" finds "Split PDF by Text".
private fun matches(target: String, tokens: List<String>) = target.lowercase().let { t -> tokens.all { it in t } }

@Composable
fun Home() {
  val nav = LocalNav.current
  var q by rememberSaveable { mutableStateOf("") }
  val files by produceState(initialValue = emptyList<Saved>(), key1 = Store.version) {
    value = withContext(Dispatchers.IO) { listAllFiles() }
  }
  val tokens = q.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
  val searching = tokens.isNotEmpty()
  val tools = if (searching) TOOLS.filter { matches("${it.title} ${it.desc}", tokens) } else TOOLS
  val found = if (searching) files.filter { matches(it.name, tokens) } else emptyList()
  val sections = remember { SECTIONS.indices.filter { si -> TOOLS.any { it.section == si && it.id != "scan" } } }
  var section by rememberSaveable { mutableStateOf(-1) }

  LazyScreen {
    item(key = "home-header") {
      Column {
        LargeTitle(stringResource(R.string.app_home_title), stringResource(R.string.app_home_subtitle, TOOLS.size))
        SearchField(q, { q = it }, stringResource(R.string.app_home_search))
      }
    }

    if (!searching) {
      item(key = "home-hero") { Hero { nav.scan() } }
      if (files.isNotEmpty()) item(key = "home-recent") {
        RecentPanel(files.take(3)) { nav.show(Tab.Files) }
      }
      item(key = "home-filters") {
        Row(
          Modifier.padding(top = 22.dp).horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Chip(stringResource(R.string.app_home_all_tools), section == -1) { section = -1 }
          sections.forEach { si -> Chip(SECTIONS[si], section == si) { section = si } }
        }
      }
    }

    if (found.isNotEmpty()) {
      item(key = "home-found-title") {
        GroupLabel(stringResource(R.string.app_files_title), stringResource(R.string.app_all_files), { nav.show(Tab.Files) })
      }
      item(key = "home-found-files") {
        Group {
          found.take(5).forEachIndexed { i, f ->
            ListRow(
              stem(f.name), first = i == 0, lead = { DocGlyph(kindOf(f.name)) }, marquee = true,
              subtitle = "${fmtSize(f.size)} · ${fmtDate(f.modified)}", onClick = { openFile(f.path, f.name) },
            ) { IconBtn(I.shareVariantOutline, 18.dp, c.sub, stringResource(R.string.app_share)) { share(f.path, f.name) } }
          }
        }
      }
    }

    SECTIONS.forEachIndexed { si, name ->
      if (!searching && section != -1 && section != si) return@forEachIndexed
      val sectionTools = tools.filter { it.section == si && (searching || it.id != "scan") }
      if (sectionTools.isEmpty()) return@forEachIndexed
      item(key = "home-section-$si") {
        GroupLabel(stringResource(R.string.app_home_section_count, name, sectionTools.size))
      }
      items(sectionTools, key = { "home-tool-${it.id}" }) { tool ->
        HomeToolRow(tool) { nav.tool(tool.id) }
      }
    }

    if (tools.isEmpty() && found.isEmpty()) {
      item(key = "home-empty") {
        Empty(
          { Illustration(R.drawable.illo_file_searching, Modifier.fillMaxWidth(0.6f)) },
          stringResource(R.string.app_home_empty_title, q.trim()), stringResource(R.string.app_home_empty_message),
        )
      }
    }
  }
}

@Composable
private fun greeting(): String = stringResource(
  when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> R.string.app_greeting_morning
    in 12..16 -> R.string.app_greeting_afternoon
    else -> R.string.app_greeting_evening
  },
)

// Lightweight camera shortcut. Keep the large decorative typography out of the scrolling catalogue.
@Composable
private fun Hero(onScan: () -> Unit) {
  val shape = RoundedCornerShape(Radius.hero)
  Column(
    Modifier.padding(top = 14.dp).fillMaxWidth()
      .tap(shape = shape, label = stringResource(R.string.app_nav_scan), onClick = onScan)
      .clip(shape).background(c.accent, shape).padding(horizontal = 18.dp, vertical = 16.dp),
  ) {
    T(greeting(), Type.hero, c.onAccent)
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
      T(stringResource(R.string.app_hero_open_camera), Type.label, c.onAccent, Modifier.weight(1f))
      Icon(I.cameraOutline, 22.dp, c.onAccent)
      Spacer(Modifier.size(8.dp))
      Icon(I.arrowRight, 18.dp, c.onAccent)
    }
  }
}

// Minimal catalogue row: one label and one simple accent marker, with no nested controls or animation.
@Composable
private fun HomeToolRow(tool: Tool, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().tap(label = tool.title, onClick = onClick)
      .padding(start = 12.dp, end = 8.dp, top = 13.dp, bottom = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(5.dp).background(c.accent, CircleShape))
    T(tool.title, Type.med, modifier = Modifier.padding(start = 14.dp), maxLines = 1)
  }
}

// The quiet card under the loud one: Cool Blue with Black Cherry type, kept compact: small label, one line per file,
// a small round share button.
@Composable
private fun RecentPanel(recent: List<Saved>, onAll: () -> Unit) {
  val shape = RoundedCornerShape(Radius.card)
  val ink = c.onQuiet
  val dim = ink.copy(alpha = 0.62f)
  Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(shape).background(c.quiet, shape).padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 6.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      T(stringResource(R.string.app_home_recent), Type.caption, dim, Modifier.weight(1f))
      T(stringResource(R.string.app_all_files), Type.small, dim, Modifier.tap(scaleTo = 0.92f, onClick = onAll).padding(horizontal = 6.dp, vertical = 2.dp))
    }
    recent.forEach { f ->
      Row(
        Modifier.fillMaxWidth().tap(scaleTo = 0.98f, label = stringResource(R.string.app_home_open_named, stem(f.name))) { openFile(f.path, f.name) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(Modifier.weight(1f)) {
          Marquee(stem(f.name), Type.item, ink)
          T("${kindOf(f.name).name.uppercase()} · ${fmtSize(f.size)} · ${fmtDate(f.modified)}", Type.small.copy(fontSize = 11.5.sp, lineHeight = 15.sp), dim, maxLines = 1)
        }
        Spacer(Modifier.size(8.dp))
        RoundBtn(I.shareVariantOutline, ink, c.quiet, 34.dp, stringResource(R.string.app_share)) { share(f.path, f.name) }
      }
    }
  }
}
