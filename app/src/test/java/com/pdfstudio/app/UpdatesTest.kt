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
    val arm64 = UpdateAsset("app-arm64-v8a-release.apk", "https://github.com/a", "sha256:" + "a".repeat(64), 10)
    val arm32 = UpdateAsset("app-armeabi-v7a-release.apk", "https://github.com/b", "sha256:" + "b".repeat(64), 20)
    val universal = UpdateAsset("app-universal-release.apk", "https://github.com/c", "sha256:" + "c".repeat(64), 30)
    assertEquals(arm64, selectApkAsset(listOf("arm64-v8a", "armeabi-v7a"), listOf(arm64, arm32, universal)))
    assertEquals(arm32, selectApkAsset(listOf("armeabi-v7a", "arm64-v8a"), listOf(arm64, arm32, universal)))
  }

  @Test fun fallsBackToUniversalWhenNoAbiMatches() {
    val universal = UpdateAsset("app-universal-release.apk", "https://github.com/c", "sha256:" + "c".repeat(64), 30)
    assertEquals(universal, selectApkAsset(listOf("riscv64"), listOf(universal)))
    assertNull(selectApkAsset(listOf("riscv64"), emptyList()))
  }

  @Test fun acceptsOnlyWellFormedSha256Digests() {
    val digest = "a".repeat(64)
    assertEquals(digest, parseSha256Digest("sha256:$digest"))
    assertEquals("A".repeat(64), parseSha256Digest("sha256:" + "A".repeat(64)))
    assertNull(parseSha256Digest("sha256:abc"))
    assertNull(parseSha256Digest("sha256:" + "g".repeat(64)))
    assertNull(parseSha256Digest("md5:$digest"))
    assertNull(parseSha256Digest(""))
  }

  @Test fun acceptsOnlyHttpsGithubAssetUrls() {
    assertTrue(isTrustedReleaseAssetUrl("https://github.com/MissionBreak56/PDF-Studio/releases/download/v3.0.6/app.apk"))
    assertFalse(isTrustedReleaseAssetUrl("http://github.com/owner/repo/app.apk"))
    assertFalse(isTrustedReleaseAssetUrl("https://github.com.evil.example/app.apk"))
    assertFalse(isTrustedReleaseAssetUrl("https://evil.example/github.com/app.apk"))
    assertFalse(isTrustedReleaseAssetUrl("https://user@github.com/owner/repo/app.apk"))
    assertFalse(isTrustedReleaseAssetUrl("not-a-url"))
  }

  @Test fun rejectsUnknownEmptyAndOversizedApkAssets() {
    val limit = 200L * 1024L * 1024L
    assertTrue(isAcceptableApkSize(1, limit))
    assertTrue(isAcceptableApkSize(limit, limit))
    assertFalse(isAcceptableApkSize(0, limit))
    assertFalse(isAcceptableApkSize(-1, limit))
    assertFalse(isAcceptableApkSize(limit + 1, limit))
  }

  @Test fun calculatesKnownSha256ForDownloadedFile() {
    val file = java.io.File.createTempFile("pdf-studio-sha256-", ".tmp")
    try {
      file.writeText("abc")
      assertEquals(
        "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
        sha256(file),
      )
    } finally {
      file.delete()
    }
  }
}
