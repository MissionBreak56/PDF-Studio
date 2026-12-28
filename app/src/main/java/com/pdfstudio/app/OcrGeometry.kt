package com.pdfstudio.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal fun ocrText(s: String) = winAnsi(s).trim()

internal data class OcrWord(
  val text: String,
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
  val confidence: Float = 0f,
)

internal fun splitOcrNumericTimeWord(word: OcrWord): List<OcrWord> {
  val match = Regex("^([0-9]{1,2}[.,][0-9]{2})([OQDGCI0-9]{1,2}:\\d{2})$").matchEntire(word.text.trim().uppercase())
    ?: return listOf(word)
  val grade = match.groupValues[1]
  val time = match.groupValues[2]
  val splitX = word.left + (word.right - word.left) * (grade.length.toFloat() / (grade.length + time.length))
  val gap = minOf((word.right - word.left) * 0.06f, 0.006f)
  return listOf(
    word.copy(text = grade, right = splitX - gap / 2f),
    word.copy(text = time, left = splitX + gap / 2f),
  )
}
internal enum class OcrCellKind { NUMBER, CURRENCY, DATE, TIME, OTHER }

internal fun strictOcrCellKind(text: String): OcrCellKind {
  val compact = text.trim().replace("\\s+".toRegex(), "").uppercase()
  if (Regex("^\\d{1,2}[./-]\\d{1,2}[./-]\\d{2,4}$").matches(compact)) return OcrCellKind.DATE
  if (Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$").matches(compact)) return OcrCellKind.TIME
  if (Regex("^(R\\$|US\\$|€|£)?-?\\d[\\d.,/%-]*$").matches(compact)) {
    return if (Regex("^(R\\$|US\\$|€|£)").containsMatchIn(compact)) OcrCellKind.CURRENCY else OcrCellKind.NUMBER
  }
  return OcrCellKind.OTHER
}

/** Normalize common OCR look-alikes only to decide whether a malformed cell deserves a second read. */
internal fun normalizeOcrNumericCandidate(text: String): String {
  val compactSource = text.trim().uppercase().replace(" ", "")
  val timeWithMisreadPrefix = Regex("^[OQDGCI][0-9]?[.,][0-9]{2}$").matches(compactSource)
  val mapped = buildString {
    for (char in text.trim().uppercase()) append(
      when (char) {
        'O', 'Q', 'D', 'G', 'C' -> '0'
        'I', 'L', '|' -> '1'
        'S' -> '5'
        'B' -> '8'
        else -> char
      },
    )
  }
  val sourceAlphaNumeric = mapped.count(Char::isLetterOrDigit)
  val retainedAlphaNumeric = mapped.count { it.isDigit() || it == 'R' }
  if (sourceAlphaNumeric == 0 || retainedAlphaNumeric.toFloat() / sourceAlphaNumeric < 0.65f) return ""
  val allowed = mapped.trim { it !in "0123456789.,:/%+-€£\$R" }
  val cleaned = allowed.trimStart(':', '.', ',', '/').trimEnd(':', '.', ',', '/')
  return if (timeWithMisreadPrefix) cleaned.replace('.', ':').replace(',', ':') else cleaned
}

internal fun classifyOcrCell(text: String): OcrCellKind = strictOcrCellKind(text)

internal fun classifyOcrCandidate(text: String): OcrCellKind {
  val exact = strictOcrCellKind(text)
  return if (exact != OcrCellKind.OTHER) exact else strictOcrCellKind(normalizeOcrNumericCandidate(text))
}

internal fun normalizeOcrAlternative(text: String, expected: OcrCellKind): String {
  val normalized = normalizeOcrNumericCandidate(text)
  if (expected != OcrCellKind.TIME) return normalized
  val withSeparator = if (Regex("^\\d{1,2}[.,]\\d{2}$").matches(normalized)) {
    normalized.replace('.', ':').replace(',', ':')
  } else normalized
  val time = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(withSeparator) ?: return withSeparator
  return time.groupValues[1].padStart(2, '0') + ":" + time.groupValues[2]
}

internal fun isPlausibleOcrAlternative(original: String, alternative: String): Boolean {
  val expected = classifyOcrCandidate(original)
  val normalizedOriginal = normalizeOcrAlternative(original, expected)
  val normalizedAlternative = normalizeOcrAlternative(alternative, expected)
  if (expected == OcrCellKind.OTHER || strictOcrCellKind(normalizedAlternative) != expected) return false
  val oldDigits = normalizedOriginal.filter(Char::isDigit)
  val newDigits = normalizedAlternative.filter(Char::isDigit)
  return oldDigits.isNotEmpty() && oldDigits == newDigits
}
internal data class OcrLine(val top: Float, val left: Float, val words: List<OcrWord>)
internal data class OcrCell(val words: List<OcrWord>, val left: Float, val right: Float)
internal data class OcrTableRow(val cells: List<OcrCell>, val top: Float, val bottom: Float)

/**
 * Reconstruct rows and likely cells from word boxes. A gap substantially wider than normal inter-word spacing
 * marks a cell boundary; coordinates remain untouched for the invisible PDF text layer.
 */
internal fun groupOcrTableRows(lines: List<OcrLine>): List<OcrTableRow> {
  data class MutableRow(val words: MutableList<OcrWord>, var top: Float, var bottom: Float)
  val rows = mutableListOf<MutableRow>()
  for (line in lines.sortedWith(compareBy<OcrLine> { it.top }.thenBy { it.left })) {
    if (line.words.isEmpty()) continue
    for (word in line.words) {
      val height = (word.bottom - word.top).coerceAtLeast(0.001f)
      val row = rows.lastOrNull { existing ->
        val overlap = (minOf(existing.bottom, word.bottom) - maxOf(existing.top, word.top)).coerceAtLeast(0f)
        overlap / minOf((existing.bottom - existing.top).coerceAtLeast(0.001f), height) >= 0.35f
      }
      if (row == null) rows += MutableRow(mutableListOf(word), word.top, word.bottom)
      else {
        row.words += word
        row.top = minOf(row.top, word.top)
        row.bottom = maxOf(row.bottom, word.bottom)
      }
    }
  }
  return rows.sortedBy { it.top }.map { row ->
    val words = row.words.sortedBy { it.left }
    val typicalHeight = words.map { (it.bottom - it.top).coerceAtLeast(0.001f) }.sorted()
      .let { it[it.size / 2] }
    val cellGap = typicalHeight * 0.75f
    val cells = mutableListOf<MutableList<OcrWord>>()
    for (word in words) {
      val current = cells.lastOrNull()
      val currentKind = current?.let { classifyOcrCandidate(it.joinToString(" ") { item -> item.text }) } ?: OcrCellKind.OTHER
      val wordKind = classifyOcrCandidate(word.text)
      val timeOrDateBoundary = currentKind in setOf(OcrCellKind.TIME, OcrCellKind.DATE) ||
        wordKind in setOf(OcrCellKind.TIME, OcrCellKind.DATE)
      if (current == null || word.left - current.last().right > cellGap || timeOrDateBoundary) cells += mutableListOf(word)
      else current += word
    }
    OcrTableRow(
      cells.map { cell -> OcrCell(cell, cell.minOf { it.left }, cell.maxOf { it.right }) },
      row.top,
      row.bottom,
    )
  }
}

/** Reading order for search and copy: rows top-down, cells and words left-right. */
internal fun orderOcrLines(lines: List<OcrLine>): List<OcrWord> =
  groupOcrTableRows(lines).flatMap { row -> row.cells.flatMap { it.words } }

/** Re-read only likely numeric/date/time cells; bounded crops keep older phones within a predictable memory budget. */
internal fun recognizeCellAlternative(source: Bitmap, cell: OcrCell, recognizer: com.google.mlkit.vision.text.TextRecognizer): OcrWord? {
  val originalWords = cell.words
  if (originalWords.isEmpty()) return null
  val original = originalWords.joinToString(" ") { it.text }
  val originalKind = classifyOcrCell(original)
  if (classifyOcrCandidate(original) == OcrCellKind.OTHER) return null
  val left = (originalWords.minOf { it.left } * source.width).toInt().coerceIn(0, source.width - 1)
  val top = (originalWords.minOf { it.top } * source.height).toInt().coerceIn(0, source.height - 1)
  val right = (originalWords.maxOf { it.right } * source.width).toInt().coerceIn(left + 1, source.width)
  val bottom = (originalWords.maxOf { it.bottom } * source.height).toInt().coerceIn(top + 1, source.height)
  val padX = ((right - left) * 0.12f).toInt()
  val padY = ((bottom - top) * 0.35f).toInt()
  val cropLeft = (left - padX).coerceAtLeast(0)
  val cropTop = (top - padY).coerceAtLeast(0)
  val cropRight = (right + padX).coerceAtMost(source.width)
  val cropBottom = (bottom + padY).coerceAtMost(source.height)
  val crop = Bitmap.createBitmap(source, cropLeft, cropTop, cropRight - cropLeft, cropBottom - cropTop)
  var scaled: Bitmap? = null
  try {
    val scale = minOf(3f, 900f / crop.height.coerceAtLeast(1), 1600f / crop.width.coerceAtLeast(1)).coerceAtLeast(1f)
    scaled = if (scale > 1f) Bitmap.createScaledBitmap(crop, (crop.width * scale).toInt(), (crop.height * scale).toInt(), true) else crop
    val result = Tasks.await(recognizer.process(InputImage.fromBitmap(scaled, 0)), 30, TimeUnit.SECONDS)
    val elements = result.textBlocks.flatMap { it.lines }.flatMap { it.elements }
    val alternative = elements.sortedWith(compareBy<com.google.mlkit.vision.text.Text.Element> { it.boundingBox?.top ?: 0 }.thenBy { it.boundingBox?.left ?: 0 })
      .joinToString(" ") { ocrText(it.text) }.trim()
    val confidenceValues = elements.map { it.confidence }.filter { it > 0f }
    val availableConfidence = confidenceValues.isNotEmpty()
    val confidence = confidenceValues.average().takeIf { !it.isNaN() }?.toFloat() ?: 0f
    val baseline = originalWords.map { it.confidence }.average().toFloat()
    // Latin ML Kit may omit confidence. In that case, only replace malformed numeric-looking text with a
    // strictly valid second read; never overwrite an already valid number/date/time without confidence evidence.
    val needsRepair = originalKind == OcrCellKind.OTHER
    val qualityOk = if (availableConfidence) {
      if (needsRepair) confidence >= 0.40f else confidence >= maxOf(0.75f, baseline + 0.08f)
    } else needsRepair
    val plausible = isPlausibleOcrAlternative(original, alternative)
    val acceptedText = normalizeOcrAlternative(alternative, classifyOcrCandidate(original))
    if (alternative.isBlank() || !qualityOk || !plausible || acceptedText.isBlank()) return null
    return OcrWord(
      acceptedText,
      originalWords.minOf { it.left },
      originalWords.minOf { it.top },
      originalWords.maxOf { it.right },
      originalWords.maxOf { it.bottom },
      confidence,
    )
  } finally {
    if (scaled != null && scaled !== crop && !scaled.isRecycled) scaled.recycle()
    if (!crop.isRecycled) crop.recycle()
  }
}
