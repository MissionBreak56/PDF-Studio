package com.sammyi57.pdftools

import android.graphics.BitmapFactory
import android.util.Xml
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.zip.ZipFile

@kotlinx.serialization.Serializable
data class DocxRoute(val path: String, val name: String)

internal sealed interface DocxBlock {
  data class Text(val value: String) : DocxBlock
  data class Picture(val path: String) : DocxBlock
}

private const val DOCX_REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

internal fun readDocxBlocks(path: String): List<DocxBlock> {
  val source = File(pathOf(path))
  require(source.isFile && source.length() > 0) { "Arquivo Word vazio ou inexistente." }
  return ZipFile(source).use { zip ->
    val document = zip.getEntry("word/document.xml") ?: error("Documento Word inválido.")
    val relationships = zip.getEntry("word/_rels/document.xml.rels")?.let { entry ->
      zip.getInputStream(entry).use { input ->
        val parser = Xml.newPullParser().apply { setInput(input, "UTF-8") }
        buildMap {
          while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "Relationship") {
              val id = parser.getAttributeValue(null, "Id")
              val target = parser.getAttributeValue(null, "Target")
              if (!id.isNullOrBlank() && !target.isNullOrBlank()) put(id, target)
            }
            parser.next()
          }
        }
      }
    }.orEmpty()
    val cache = File(appContext.cacheDir, "docx-preview/${source.name.hashCode()}-${source.length()}-${source.lastModified()}").apply { mkdirs() }
    val blocks = ArrayList<DocxBlock>()
    val parser = Xml.newPullParser().apply { setInput(zip.getInputStream(document), "UTF-8") }
    val paragraph = StringBuilder()
    var inParagraph = false
    var imageId: String? = null
    while (parser.eventType != XmlPullParser.END_DOCUMENT) {
      when (parser.eventType) {
        XmlPullParser.START_TAG -> when (parser.name) {
          "p" -> { inParagraph = true; paragraph.setLength(0); imageId = null }
          "t" -> if (inParagraph) paragraph.append(parser.nextText())
          "blip" -> if (inParagraph) imageId = parser.getAttributeValue(DOCX_REL_NS, "embed")
        }
        XmlPullParser.END_TAG -> if (parser.name == "p" && inParagraph) {
          paragraph.toString().trim().takeIf { it.isNotEmpty() }?.let { blocks += DocxBlock.Text(it) }
          imageId?.let { id ->
            val target = relationships[id]?.removePrefix("/") ?: return@let
            val entryName = if (target.startsWith("word/")) target else "word/$target"
            zip.getEntry(entryName)?.let { image ->
              val output = File(cache, "${blocks.size}-${image.name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")}")
              zip.getInputStream(image).use { input -> output.outputStream().use { input.copyTo(it) } }
              blocks += DocxBlock.Picture(output.path)
            }
          }
          inParagraph = false
        }
      }
      parser.next()
    }
    blocks
  }
}
@Composable
fun DocxViewerScreen(path: String, name: String) {
  val nav = LocalNav.current
  var blocks by remember { mutableStateOf<List<DocxBlock>?>(null) }
  var failed by remember { mutableStateOf(false) }
  LaunchedEffect(path) {
    try {
      blocks = withContext(Dispatchers.IO) { readDocxBlocks(path) }
    } catch (_: Exception) {
      failed = true
    }
  }
  BackHandler { nav.back() }
  val contents = blocks

  Column(Modifier.fillMaxSize().background(c.bg)) {
    Row(
      Modifier.fillMaxWidth().background(c.surface).statusBarsPadding().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconBtn(I.arrowLeft, label = stringResource(R.string.files_back), onClick = { nav.back() })
      Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
        T(stem(name), Type.bold, maxLines = 1)
        T("DOCX · ${fmtSize(File(path).length())}", Type.small, c.sub, maxLines = 1)
      }
      IconBtn(I.shareVariantOutline, label = stringResource(R.string.files_share), onClick = { share(path, name) })
    }
    when {
      failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        T(stringResource(R.string.files_docx_error), Type.body, c.sub, Modifier.padding(24.dp))
      }
      contents == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner() }
      contents.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        T(stringResource(R.string.files_docx_empty), Type.body, c.sub, Modifier.padding(24.dp))
      }
      else -> LazyColumn(
        Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
      ) {
        items(contents) { block ->
          when (block) {
            is DocxBlock.Text -> T(block.value, Type.body, c.ink, Modifier.fillMaxWidth().padding(vertical = 8.dp))
            is DocxBlock.Picture -> {
              val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = block.path) {
                value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(block.path)?.asImageBitmap() }
              }
              val decoded = bitmap
              if (decoded != null) Image(decoded, null, Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(vertical = 8.dp), contentScale = ContentScale.Fit)
            }
          }
        }
      }
    }
  }
}
