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
                "https://raw.githubusercontent.com/matsei-ruka/dictate-personal/main/arianne-update.json",
                "https://cdn.jsdelivr.net/gh/matsei-ruka/dictate-personal@main/arianne-update.json",
                "https://github.com/matsei-ruka/dictate-personal/raw/main/arianne-update.json",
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
              "versionCode": 1,
              "versionName": "0.1.0-arianne1",
              "apkUrl": "https://github.com/matsei-ruka/dictate-personal/releases/download/v0.1.0-arianne1/arianne-0.1.0-arm64.apk",
              "sha256": "1f7d116f4b0a95fffb861a5e658a7150e5cf71447738b07f910ad02fa79b5902",
              "minSdk": 26,
              "releaseNotes": "Arianne v0.1.0.",
              "mandatory": false
            }
        """.trimIndent()
        val parsed = UpdateManifestJson.parse(text)
        assertNotNull(parsed)
        assertEquals(1, parsed.versionCode)
        assertEquals(UpdateDecision.None, UpdateOffer.decide(parsed, installedVersionCode = 1, deviceSdk = 36, skippedVersionCode = 0))
    }

    @Test
    fun theApkLimitCoversTheRealApk() {
        assertTrue(UpdateSources.MAX_APK_BYTES > 100L * 1024L * 1024L)
    }

    @Test
    fun liteReadsItsOwnManifestOnTheSameThreeSources() {
        assertEquals(
            listOf(
                "https://raw.githubusercontent.com/matsei-ruka/dictate-personal/main/arianne-lite-update.json",
                "https://cdn.jsdelivr.net/gh/matsei-ruka/dictate-personal@main/arianne-lite-update.json",
                "https://github.com/matsei-ruka/dictate-personal/raw/main/arianne-lite-update.json",
            ),
            UpdateSources.manifestUrls(manual = false, stamp = 5L, manifestFile = UpdateSources.LITE_MANIFEST_FILE),
        )
        val manual = UpdateSources.manifestUrls(manual = true, stamp = 7L, manifestFile = UpdateSources.LITE_MANIFEST_FILE)
        assertTrue(manual.all { it.contains("arianne-lite-update.json?dv=7") })
        for (url in manual) {
            assertNotNull(UpdateUrls.httpsOrNull(url))
            assertTrue(UpdateUrls.allowedDownloadHost(UpdateUrls.hostOf(url).orEmpty()))
        }
    }

    @Test
    fun anEmptyManifestFileFallsBackToTheFullChannel() {
        assertEquals(UpdateSources.manifestUrls(manual = false, stamp = 0L), UpdateSources.manifestUrls(manual = false, stamp = 0L, manifestFile = " "))
    }
}
