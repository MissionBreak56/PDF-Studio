package com.sammyi57.pdftools

import android.content.Context
import android.graphics.Bitmap
import android.view.MotionEvent
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.core.content.ContextCompat
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// The live 3:4 camera: preview, page-edge detection on the analysis stream, QR reading, and full-resolution capture.
// Results arrive on the analysis thread; the screen posts them to its own state.
class DocCamera(context: Context) {
  val preview = PreviewView(context).apply {
    scaleType = PreviewView.ScaleType.FILL_CENTER // fills the space like a camera app; the photo keeps the full frame
    implementationMode = PreviewView.ImplementationMode.COMPATIBLE // TextureView: composites correctly under Compose
  }
  private val worker = Executors.newSingleThreadExecutor()
  private var provider: ProcessCameraProvider? = null
  private var boundCamera: Camera? = null
  private var capture: ImageCapture? = null
  private var frame = 0
  private var lastQr = ""

  init {
    preview.setOnTouchListener { view, event ->
      if (event.action == MotionEvent.ACTION_UP) {
        focusAt(event.x, event.y)
        view.performClick()
      }
      true
    }
  }

  @Volatile var detecting = true
  @Volatile var qr = false
  var onDetect: (List<Float>?) -> Unit = {}
  var onQr: (String) -> Unit = {}

  var flash = "off"
    set(value) {
      field = value
      capture?.flashMode = flashMode()
    }

  private fun flashMode() = when (flash) {
    "on" -> ImageCapture.FLASH_MODE_ON
    "auto" -> ImageCapture.FLASH_MODE_AUTO
    else -> ImageCapture.FLASH_MODE_OFF
  }

  /** Binds preview, capture and analysis to the back camera, or the front one when `front`. Rebinding switches lens. */
  suspend fun bind(owner: LifecycleOwner, front: Boolean = false) {
    val p = ProcessCameraProvider.awaitInstance(preview.context)
    val ratio = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
    val previewCase = Preview.Builder().setResolutionSelector(ratio).build().also { it.surfaceProvider = preview.surfaceProvider }
    val captureCase = ImageCapture.Builder().setResolutionSelector(ratio).setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setFlashMode(flashMode()).build()
    val analysis = ImageAnalysis.Builder().setResolutionSelector(ratio).setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
      .also { it.setAnalyzer(worker, ::analyze) }
    p.unbindAll()
    boundCamera = p.bindToLifecycle(owner, if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA, UseCaseGroup.Builder().addUseCase(previewCase).addUseCase(captureCase).addUseCase(analysis).build())
    provider = p
    capture = captureCase
  }

  /** Tap-to-focus and meter exposure at the point selected in the live preview. */
  private fun focusAt(x: Float, y: Float) {
    val camera = boundCamera ?: return
    if (preview.width <= 0 || preview.height <= 0) return
    val point = preview.meteringPointFactory.createPoint(x, y)
    val action = FocusMeteringAction.Builder(point)
      .setAutoCancelDuration(2, TimeUnit.SECONDS)
      .build()
    runCatching { camera.cameraControl.startFocusAndMetering(action) }
  }

  /** Gives the camera a short AF/AE metering window before a still capture. */
  private suspend fun focusCenter() {
    val camera = boundCamera ?: return
    if (preview.width <= 0 || preview.height <= 0) return
    val point = preview.meteringPointFactory.createPoint(preview.width / 2f, preview.height / 2f)
    val action = FocusMeteringAction.Builder(point)
      .setAutoCancelDuration(2, TimeUnit.SECONDS)
      .build()
    // The camera may not expose autofocus (some front lenses are fixed-focus); keep capture usable either way.
    val future = runCatching { camera.cameraControl.startFocusAndMetering(action) }.getOrNull() ?: return
    withTimeoutOrNull(900) {
      suspendCancellableCoroutine { continuation ->
        future.addListener({
          if (continuation.isActive) continuation.resume(runCatching { future.get().isFocusSuccessful }.getOrDefault(false))
        }, ContextCompat.getMainExecutor(preview.context))
      }
    }
  }

  fun release() {
    provider?.unbindAll()
    provider = null
    boundCamera = null
    capture = null
    worker.shutdown()
  }

  private fun analyze(image: ImageProxy) {
    image.use {
      frame++
      if (qr && frame % 4 == 0) {
        val plane = it.planes[0]
        val w = it.width
        val h = it.height
        val bytes = ByteArray(w * h)
        val buf = plane.buffer
        for (row in 0 until h) { // copy luminance row by row; rowStride can exceed width
          buf.position(row * plane.rowStride)
          buf.get(bytes, row * w, w)
        }
        val text = try {
          QRCodeReader().decode(BinaryBitmap(HybridBinarizer(PlanarYUVLuminanceSource(bytes, w, h, 0, 0, w, h, false)))).text
        } catch (_: Exception) {
          null
        }
        if (text != null && text != lastQr) {
          lastQr = text
          onQr(text)
        }
      }
      if (!detecting || frame % 2 != 0 || !DocVision.ready()) return
      // Color, not just luminance: many page/table edges are a color change more than a brightness change.
      val bmp = it.toBitmap()
      val rgb = Mat()
      try {
        Utils.bitmapToMat(bmp, rgb)
        Imgproc.cvtColor(rgb, rgb, Imgproc.COLOR_RGBA2RGB)
        when (it.imageInfo.rotationDegrees) { // analysis frames arrive sensor-rotated; detect on the upright view
          90 -> Core.rotate(rgb, rgb, Core.ROTATE_90_CLOCKWISE)
          180 -> Core.rotate(rgb, rgb, Core.ROTATE_180)
          270 -> Core.rotate(rgb, rgb, Core.ROTATE_90_COUNTERCLOCKWISE)
        }
        val corners = runCatching { PageDetector.detect(rgb) }.getOrNull()
        onDetect(corners?.map { c -> c.toFloat() })
      } finally {
        bmp.recycle()
        rgb.release()
      }
    }
  }

  /** A full-resolution photo, upright, saved as a JPEG in the cache with the page found in it. */
  suspend fun takePicture(): Photo {
    val c = capture ?: throw IllegalStateException("Camera is not ready yet.")
    // Wait briefly for centre autofocus and exposure metering; unsupported cameras continue normally.
    focusCenter()
    return suspendCancellableCoroutine { cont ->
    c.takePicture(worker, object : ImageCapture.OnImageCapturedCallback() {
      override fun onCaptureSuccess(image: ImageProxy) {
        var bmp: Bitmap? = null
        var file: File? = null
        try {
          val degrees = image.imageInfo.rotationDegrees.toFloat()
          val upright = DocVision.rotate(image.toBitmap(), degrees)
          bmp = upright
          val output = DocVision.newFile(File(appContext.cacheDir, "doc-scans"))
          file = output
          FileOutputStream(output).use { upright.compress(Bitmap.CompressFormat.JPEG, 92, it) }
          val corners = DocVision.detectBitmap(upright)?.map { it.toFloat() }
          cont.resume(Photo(output.path, upright.width, upright.height, corners))
        } catch (e: Exception) {
          file?.delete()
          cont.resumeWithException(e)
        } finally {
          image.close()
          bmp?.recycle()
        }
      }

      override fun onError(e: ImageCaptureException) = cont.resumeWithException(e)
    })
    }
  }
}
