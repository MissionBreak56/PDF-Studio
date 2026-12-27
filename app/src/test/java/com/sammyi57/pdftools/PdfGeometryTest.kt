package com.sammyi57.pdftools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

// The page geometry every tool relies on, with the same cases the Expo app's pdf.check.ts used.
// `./gradlew :app:testDebugUnitTest`
class PdfGeometryTest {
  private fun Placement.r() = listOf(x, y, w, h).map { it.roundToInt() }

  @Test
  fun ranges() {
    assertEquals(listOf(listOf(0, 1), listOf(3), listOf(4, 5)), parseRanges("1-2, 4, 5-", 6))
    assertThrows(UserError::class.java) { parseRanges("9", 6) }
  }

  @Test
  fun placesOnTurnedPages() {
    // The origin is the item's own bottom-left corner, which lands on a different page corner as /Rotate turns it.
    val item = listOf(0.1f, 0.2f, 0.5f, 0.1f)
    assertEquals(listOf(40, 420, 200, 60), placeOnPage(item, 0, 400f, 600f).r())
    assertEquals(listOf(120, 60, 300, 40), placeOnPage(item, 90, 400f, 600f).r())
    assertEquals(listOf(360, 180, 200, 60), placeOnPage(item, 180, 400f, 600f).r())
    assertEquals(listOf(280, 540, 300, 40), placeOnPage(item, 270, 400f, 600f).r())
    // Unturned, placeTurned lands where placeOnPage does on every page rotation.
    for (rot in listOf(0, 90, 180, 270)) {
      val (dw, dh) = if (rot % 180 != 0) 600f to 400f else 400f to 600f
      val t = placeTurned(0.1f, 0.2f, 0.5f * dw, 0.1f * dh, 0f, 0f, rot, 400f, 600f)
      val flat = placeOnPage(item, rot, 400f, 600f)
      assertEquals("rot $rot", listOf(flat.x, flat.y, rot.toFloat()).map { it.roundToInt() }, listOf(t.x, t.y, t.rotate).map { it.roundToInt() })
    }
    // Turned 180° about its centre, the drawing origin moves to the opposite corner.
    val half = placeTurned(0.1f, 0.2f, 100f, 50f, 0f, 180f, 0, 400f, 600f)
    assertEquals(listOf(140, 480, -180), listOf(half.x, half.y, half.rotate).map { it.roundToInt() })
  }

  @Test
  fun cropBoxesTurnBack() {
    // A rect drawn on a page the viewer turns 90° becomes a different rect on the page as stored.
    assertEquals(listOf(0.1f, 0.2f, 0.5f, 0.6f).let { unrotate(it, 0) }, listOf(0.1f, 1 - 0.2f - 0.6f, 0.5f, 0.6f))
    assertEquals(listOf(0.2f, 0.1f, 0.6f, 0.5f), unrotate(listOf(0.1f, 0.2f, 0.5f, 0.6f), 90))
  }

  @Test
  fun scanLayout() {
    val sq = listOf(300 to 300)
    assertEquals(1, layoutScanPage("doc", "fit", sq).size)
    assertEquals(2, layoutScanPage("book", "fit", sq).size) // a book splits into two pages
    assertEquals(Crop(0.5f, 0f, 0.5f, 1f), layoutScanPage("book", "fit", sq)[1].items[0].crop)
    assertEquals(2, layoutScanPage("id", "fit", sq + sq)[0].items.size) // an ID card's front and back share one
    val letter = layoutScanPage("doc", "Letter-portrait", sq)[0]
    assertEquals(612f to 792f, letter.W to letter.H)
  }

  @Test
  fun foldsTextHelveticaCantWrite() {
    assertEquals("Total Rs. 500 - \"ok\" ", winAnsi("Total ₹500 — “ok” ✓"))
  }

  @Test
  fun ocrWordsKeepTableRowsAndColumnsInReadingOrder() {
    fun word(text: String, left: Float, top: Float) = OcrWord(text, left, top, left + 0.1f, top + 0.03f)
    val lines = listOf(
      OcrLine(0.302f, 0.60f, listOf(word("2026", 0.60f, 0.302f))),
      OcrLine(0.105f, 0.60f, listOf(word("Valor", 0.60f, 0.105f))),
      OcrLine(0.300f, 0.10f, listOf(word("R$", 0.10f, 0.300f))),
      OcrLine(0.100f, 0.10f, listOf(word("Data", 0.10f, 0.100f))),
    )
    assertEquals(listOf("Data", "Valor", "R$", "2026"), orderOcrLines(lines).map { it.text })
    val rows = groupOcrTableRows(lines)
    assertEquals(2, rows.size)
    assertEquals(listOf(2, 2), rows.map { it.cells.size })
    assertEquals(listOf("Data", "Valor"), rows[0].cells.map { it.words.joinToString(" ") { w -> w.text } })
    assertEquals(listOf("R$", "2026"), rows[1].cells.map { it.words.joinToString(" ") { w -> w.text } })
  }

  @Test
  fun splitsAdjacentGradeAndTimeWhenMlKitReturnsOneToken() {
    val pieces = splitOcrNumericTimeWord(OcrWord("24.00GG:50", 0.10f, 0.20f, 0.30f, 0.23f))
    assertEquals(listOf("24.00", "GG:50"), pieces.map { it.text })
    assertTrue(pieces[1].left > pieces[0].right)
    val row = groupOcrTableRows(listOf(OcrLine(0.2f, 0.1f, pieces))).single()
    assertEquals(2, row.cells.size)
  }

  @Test
  fun nearbyTimeCellsStaySeparateFromAdjacentGrades() {
    val row = groupOcrTableRows(
      listOf(
        OcrLine(
          0.2f, 0.1f,
          listOf(
            OcrWord("24.00", 0.10f, 0.20f, 0.16f, 0.23f),
            OcrWord("GG:50", 0.165f, 0.20f, 0.23f, 0.23f),
          ),
        ),
      ),
    ).single()
    assertEquals(2, row.cells.size)
    assertEquals(listOf("24.00", "GG:50"), row.cells.map { it.words.joinToString(" ") { word -> word.text } })
  }

  @Test
  fun ocrTableKeepsWordsInsideSameCellTogether() {
    fun word(text: String, left: Float) = OcrWord(text, left, 0.2f, left + 0.06f, 0.23f)
    val lines = listOf(
      OcrLine(0.2f, 0.1f, listOf(word("Total", 0.10f), word("geral", 0.17f), word("R$ 1250", 0.65f))),
    )
    val row = groupOcrTableRows(lines).single()
    assertEquals(2, row.cells.size)
    assertEquals(listOf("Total", "geral"), row.cells[0].words.map { it.text })
    assertEquals("R$ 1250", row.cells[1].words.single().text)
  }

  @Test
  fun classifiesNumericDateTimeAndCurrencyCells() {
    assertEquals(OcrCellKind.NUMBER, classifyOcrCell("1.250,50"))
    assertEquals(OcrCellKind.CURRENCY, classifyOcrCell("R$ 1.250,50"))
    assertEquals(OcrCellKind.DATE, classifyOcrCell("26/12/2026"))
    assertEquals(OcrCellKind.TIME, classifyOcrCell("08:45"))
    assertEquals(OcrCellKind.OTHER, classifyOcrCell("Matemática"))
  }

  @Test
  fun recognizesMalformedNumericLookingCellsForSecondaryOcr() {
    assertEquals(OcrCellKind.TIME, classifyOcrCandidate("C1:40"))
    assertEquals(OcrCellKind.TIME, classifyOcrCandidate("GG:50"))
    assertEquals(OcrCellKind.TIME, classifyOcrCandidate("(:0:50"))
    assertEquals(OcrCellKind.DATE, classifyOcrCandidate("2G/12/2O26"))
    assertEquals(OcrCellKind.TIME, classifyOcrCandidate("C1.40"))
    assertEquals("01:40", normalizeOcrNumericCandidate("C1:40"))
    assertEquals("01:40", normalizeOcrNumericCandidate("C1.40"))
    assertEquals("00:50", normalizeOcrNumericCandidate("GG:50"))
    assertEquals(OcrCellKind.OTHER, classifyOcrCandidate("Matemática"))
  }

  @Test
  fun acceptsOnlyStrictAndDigitConsistentSecondaryReads() {
    assertEquals(true, isPlausibleOcrAlternative("C1:40", "01:40"))
    assertEquals(true, isPlausibleOcrAlternative("GG:50", "00:50"))
    assertEquals(true, isPlausibleOcrAlternative("GG:50", "G:50"))
    assertEquals("00:50", normalizeOcrAlternative("G:50", OcrCellKind.TIME))
    assertEquals(true, isPlausibleOcrAlternative("2G/12/2O26", "20/12/2026"))
    assertEquals(true, isPlausibleOcrAlternative("C1.40", "C1.40"))
    assertEquals(true, isPlausibleOcrAlternative("C1.40", "01.40"))
    assertEquals("01:40", normalizeOcrAlternative("01.40", OcrCellKind.TIME))
    assertEquals(true, isPlausibleOcrAlternative("1.250,50", "1.250,50"))
    assertEquals(false, isPlausibleOcrAlternative("C1:40", "11:40"))
    assertEquals(false, isPlausibleOcrAlternative("Total", "100"))
    assertEquals(false, isPlausibleOcrAlternative("1.250,50", "Matemática"))
  }
}
