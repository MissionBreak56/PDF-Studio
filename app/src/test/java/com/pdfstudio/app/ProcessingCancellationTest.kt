package com.pdfstudio.app

import java.util.concurrent.CancellationException
import org.junit.Assert.assertThrows
import org.junit.Test

class ProcessingCancellationTest {
  @Test fun interruptedWorkStopsBeforeWriting() {
    Thread.currentThread().interrupt()
    try {
      assertThrows(CancellationException::class.java) {
        writeZipFiles(emptyList(), java.io.ByteArrayOutputStream())
      }
    } finally {
      Thread.interrupted()
    }
  }
}
