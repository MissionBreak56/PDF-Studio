package com.pdfstudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
  @Test fun comparesVersions() {
    assertTrue(isNewer("v2.2.0", "2.1.0"))
    assertTrue(isNewer("v2.10.0", "2.9.3"))
    assertTrue(isNewer("3", "2.9.9"))
    assertFalse(isNewer("v2.1.0", "2.1.0"))
    assertFalse(isNewer("v2.1", "2.1.0"))
    assertFalse(isNewer("v2.0.9", "2.1.0"))
    assertFalse(isNewer("", "2.1.0"))
    assertFalse(isNewer("v3.invalid", "2.1.0"))
  }

  @Test fun recognizesEquivalentVersions() {
    assertTrue(sameVersion("v3.0.4", "3.0.4"))
    assertTrue(sameVersion("3.0.4-beta.1", "3.0.4"))
    assertFalse(sameVersion("3.0.5", "3.0.4"))
  }

  @Test fun choosesTheFirstSupportedAbi() {
    val arm64 = UpdateAsset("pdf-studio-3.0.4-arm64-v8a.apk", "https://github.com/a", "sha256:x", 10)
    val arm32 = UpdateAsset("pdf-studio-3.0.4-armeabi-v7a.apk", "https://github.com/b", "sha256:y", 20)
    val universal = UpdateAsset("pdf-studio-3.0.4-universal.apk", "https://github.com/c", "sha256:z", 30)
    assertEquals(arm64, selectApkAsset(listOf("arm64-v8a", "armeabi-v7a"), listOf(arm64, arm32, universal)))
    assertEquals(arm32, selectApkAsset(listOf("armeabi-v7a", "arm64-v8a"), listOf(arm64, arm32, universal)))
  }

  @Test fun fallsBackToUniversalWhenNoAbiMatches() {
    val universal = UpdateAsset("pdf-studio-3.0.4-universal.apk", "https://github.com/c", "sha256:z", 30)
    assertEquals(universal, selectApkAsset(listOf("riscv64"), listOf(universal)))
    assertNull(selectApkAsset(listOf("riscv64"), emptyList()))
  }
}
