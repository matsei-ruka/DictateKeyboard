package dev.patrickgold.florisboard.dictate.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UpdateSourcesTest {
    @Test
    fun theThreeSourcesAreTriedInOrderWithoutAStampForABackgroundCheck() {
        assertEquals(
            listOf(
                "https://raw.githubusercontent.com/matsei-ruka/dictate-personal/main/voice-update.json",
                "https://cdn.jsdelivr.net/gh/matsei-ruka/dictate-personal@main/voice-update.json",
                "https://github.com/matsei-ruka/dictate-personal/raw/main/voice-update.json",
            ),
            UpdateSources.manifestUrls(manual = false, stamp = 5L),
        )
    }

    @Test
    fun aManualCheckAddsACacheBustingStampToEverySource() {
        val urls = UpdateSources.manifestUrls(manual = true, stamp = 1234L)
        assertEquals(3, urls.size)
        assertTrue(urls.all { it.endsWith("?dv=1234") })
    }

    @Test
    fun aLocalOverrideReplacesTheSources() {
        assertEquals(
            listOf("https://example.com/m.json"),
            UpdateSources.manifestUrls(manual = false, stamp = 1L, override = " https://example.com/m.json "),
        )
        assertEquals(
            listOf("https://example.com/m.json?x=1&dv=9"),
            UpdateSources.manifestUrls(manual = true, stamp = 9L, override = "https://example.com/m.json?x=1"),
        )
    }

    @Test
    fun everySourceIsHttpsOnAnAllowedHost() {
        for (url in UpdateSources.manifestUrls(manual = false, stamp = 0L)) {
            assertNotNull(UpdateUrls.httpsOrNull(url))
            assertTrue(UpdateUrls.allowedDownloadHost(UpdateUrls.hostOf(url).orEmpty()))
        }
    }

    @Test
    fun theManifestWeActuallyPublishIsReadable() {
        val text = """
            {
              "versionCode": 2,
              "versionName": "0.1.0-voicepill2",
              "apkUrl": "https://github.com/matsei-ruka/dictate-personal/releases/download/v0.1.0-voicepill2/dictate-voice-0.1.0-voicepill2-arm64.apk",
              "sha256": "1f7d116f4b0a95fffb861a5e658a7150e5cf71447738b07f910ad02fa79b5902",
              "minSdk": 26,
              "releaseNotes": "Custom dictionary and self-update.",
              "mandatory": false
            }
        """.trimIndent()
        val parsed = UpdateManifestJson.parse(text)
        assertNotNull(parsed)
        assertEquals(2, parsed.versionCode)
        assertTrue(UpdateOffer.decide(parsed, installedVersionCode = 1, deviceSdk = 36, skippedVersionCode = 0) is UpdateDecision.Available)
        assertEquals(UpdateDecision.None, UpdateOffer.decide(parsed, installedVersionCode = 2, deviceSdk = 36, skippedVersionCode = 0))
    }

    @Test
    fun theApkLimitCoversTheRealApk() {
        assertTrue(UpdateSources.MAX_APK_BYTES > 100L * 1024L * 1024L)
    }
}
