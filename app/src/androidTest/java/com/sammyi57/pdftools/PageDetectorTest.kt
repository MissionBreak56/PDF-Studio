package com.sammyi57.pdftools

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

@RunWith(AndroidJUnit4::class)
class PageDetectorTest {
  @Before fun setUp() {
    appContext = InstrumentationRegistry.getInstrumentation().targetContext
    assertTrue("OpenCV must load", DocVision.ready())
  }

  @Test fun detectsPageWithOnePartiallyOccludedEdge() {
    val image = Mat.zeros(640, 480, org.opencv.core.CvType.CV_8UC3)
    try {
      image.setTo(Scalar(42.0, 48.0, 52.0))
      val page = org.opencv.core.MatOfPoint(
        Point(72.0, 80.0), Point(410.0, 112.0), Point(382.0, 565.0), Point(48.0, 520.0),
      )
      try { Imgproc.fillConvexPoly(image, page, Scalar(232.0, 232.0, 232.0)) } finally { page.release() }
      // Simulate a hand covering a short section of the left paper boundary.
      Imgproc.ellipse(image, Point(48.0, 300.0), Size(24.0, 72.0), -5.0, 0.0, 360.0, Scalar(70.0, 75.0, 80.0), Imgproc.FILLED)
      val corners = PageDetector.detect(image)
      assertNotNull("detector should retain the page despite one partially hidden edge", corners)
      assertTrue("four normalized corners expected", corners!!.size == 8)
      assertTrue("coordinates must be normalized", corners.all { it in 0.0..1.0 })
      assertCornersNear(corners, doubleArrayOf(72.0 / 480, 80.0 / 640, 410.0 / 480, 112.0 / 640, 382.0 / 480, 565.0 / 640, 48.0 / 480, 520.0 / 640))
    } finally { image.release() }
  }

  @Test fun detectsPageUnderUnevenLightingAndGlare() {
    val image = Mat.zeros(640, 480, org.opencv.core.CvType.CV_8UC3)
    try {
      val pixels = ByteArray(640 * 480 * 3)
      for (y in 0 until 640) for (x in 0 until 480) {
        val shade = (42 + x * 0.12 + y * 0.10).toInt().coerceIn(0, 255)
        val offset = (y * 480 + x) * 3
        pixels[offset] = shade.toByte()
        pixels[offset + 1] = (shade + 4).coerceAtMost(255).toByte()
        pixels[offset + 2] = (shade + 8).coerceAtMost(255).toByte()
      }
      image.put(0, 0, pixels)
      val page = org.opencv.core.MatOfPoint(
        Point(86.0, 58.0), Point(430.0, 142.0), Point(365.0, 594.0), Point(35.0, 510.0),
      )
      try { Imgproc.fillConvexPoly(image, page, Scalar(222.0, 226.0, 230.0)) } finally { page.release() }
      // A bright reflection inside the sheet should not be mistaken for its outer boundary.
      Imgproc.ellipse(image, Point(245.0, 270.0), Size(82.0, 48.0), -18.0, 0.0, 360.0, Scalar(255.0, 255.0, 255.0), Imgproc.FILLED)
      val corners = PageDetector.detect(image)
      assertNotNull("detector should find a strongly perspective-distorted page under uneven light", corners)
      assertTrue("four normalized corners expected", corners!!.size == 8)
      assertTrue("coordinates must be normalized", corners.all { it in 0.0..1.0 })
      assertCornersNear(corners, doubleArrayOf(86.0 / 480, 58.0 / 640, 430.0 / 480, 142.0 / 640, 365.0 / 480, 594.0 / 640, 35.0 / 480, 510.0 / 640))
    } finally { image.release() }
  }

  @Test fun detectsFoldedPageOnTexturedBackground() {
    val image = Mat.zeros(640, 480, org.opencv.core.CvType.CV_8UC3)
    try {
      val background = ByteArray(640 * 480 * 3)
      for (y in 0 until 640) for (x in 0 until 480) {
        val value = if ((x / 9 + y / 9) % 2 == 0) 38 else 76
        val offset = (y * 480 + x) * 3
        background[offset] = value.toByte()
        background[offset + 1] = (value + 3).toByte()
        background[offset + 2] = (value + 6).toByte()
      }
      image.put(0, 0, background)
      val page = org.opencv.core.MatOfPoint(
        Point(66.0, 72.0), Point(416.0, 105.0), Point(390.0, 575.0), Point(42.0, 535.0),
      )
      try { Imgproc.fillConvexPoly(image, page, Scalar(226.0, 226.0, 226.0)) } finally { page.release() }
      // A crease and a broad shadow simulate a folded sheet without changing its outer silhouette.
      Imgproc.line(image, Point(110.0, 280.0), Point(360.0, 315.0), Scalar(172.0, 172.0, 172.0), 3)
      Imgproc.ellipse(image, Point(245.0, 340.0), Size(135.0, 190.0), 8.0, 0.0, 360.0, Scalar(205.0, 205.0, 205.0), Imgproc.FILLED)
      val corners = PageDetector.detect(image)
      assertNotNull("detector should find the outer page boundary over a textured background", corners)
      assertTrue("four normalized corners expected", corners!!.size == 8)
      assertTrue("coordinates must be normalized", corners.all { it in 0.0..1.0 })
      assertCornersNear(corners, doubleArrayOf(66.0 / 480, 72.0 / 640, 416.0 / 480, 105.0 / 640, 390.0 / 480, 575.0 / 640, 42.0 / 480, 535.0 / 640))
    } finally { image.release() }
  }

  @Test fun flattenReducesBroadShadowWithoutWashingOutTableLines() {
    val image = Mat(640, 480, org.opencv.core.CvType.CV_8UC3)
    val before = Mat()
    val after = Mat()
    try {
      val pixels = ByteArray(640 * 480 * 3)
      for (y in 0 until 640) for (x in 0 until 480) {
        val shade = (205 - x * 0.13).toInt().coerceIn(0, 255)
        val offset = (y * 480 + x) * 3
        pixels[offset] = shade.toByte()
        pixels[offset + 1] = shade.toByte()
        pixels[offset + 2] = shade.toByte()
      }
      image.put(0, 0, pixels)
      // Fine table rules and small text must remain dark after shadow compensation.
      Imgproc.line(image, Point(48.0, 300.0), Point(430.0, 300.0), Scalar(32.0, 32.0, 32.0), 3)
      Imgproc.line(image, Point(240.0, 100.0), Point(240.0, 500.0), Scalar(48.0, 48.0, 48.0), 2)
      Imgproc.cvtColor(image, before, Imgproc.COLOR_RGB2GRAY)

      DocVision.flatten(image)
      Imgproc.cvtColor(image, after, Imgproc.COLOR_RGB2GRAY)

      val beforeShadow = kotlin.math.abs(before.get(250, 70)[0] - before.get(250, 410)[0])
      val afterShadow = kotlin.math.abs(after.get(250, 70)[0] - after.get(250, 410)[0])
      val beforeInk = kotlin.math.abs(before.get(300, 180)[0] - before.get(290, 180)[0])
      val afterInk = kotlin.math.abs(after.get(300, 180)[0] - after.get(290, 180)[0])

      assertTrue("broad illumination gradient should be reduced", afterShadow < beforeShadow * 0.9)
      assertTrue("table-line contrast should remain readable", afterInk >= beforeInk * 0.75)
    } finally {
      image.release()
      before.release()
      after.release()
    }
  }


  private fun assertCornersNear(actual: DoubleArray, expected: DoubleArray) {
    assertTrue("detector must return four corners", actual.size == expected.size)
    for (i in expected.indices) {
      assertTrue("corner coordinate $i too far from expected page edge: ${actual[i]} vs ${expected[i]}", kotlin.math.abs(actual[i] - expected[i]) <= 0.12)
    }
  }
}
