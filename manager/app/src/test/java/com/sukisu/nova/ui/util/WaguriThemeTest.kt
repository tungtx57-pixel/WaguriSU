package com.sukisu.nova.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaguriThemeTest {
    private val palette = WaguriIconPalette(-1, -2, -3, -4, -5)
    private val legacy = ThemePackageData(keyColor = -1234, themeMode = 2)
    private val waguri = legacy.copy(waguriPalette = palette)

    @Test
    fun bothManifestsRoundTripWithoutChangingLegacyShape() {
        assertEquals("theme.json", ThemePackageStorage.manifestName(legacy))
        assertEquals("waguri.json", ThemePackageStorage.manifestName(waguri))
        for (data in listOf(legacy, waguri)) {
            val text = ThemePackageStorage.encodeManifest(data).decodeToString()
            val name = ThemePackageStorage.manifestName(data)
            assertEquals(data, ThemePackageStorage.decodeManifest(name, text))
            if (data == legacy) assertFalse(text.contains("waguri", ignoreCase = true))
        }
        assertEquals(palette, WaguriIconPalette.decode(palette.encode()))
    }

    @Test
    fun rejectsInvalidColorsMissingRolesAndUnsupportedVersions() {
        val valid = WaguriManifest.encode(waguri)
        for (bad in listOf(
            "{}",
            WaguriManifest.encode(waguri.copy(version = 999)),
            valid.replaceFirst("\"version\":1", "\"version\":999"),
            valid.replace("waguri", "unknown"),
            valid.replace("\"device\":-2", "\"device\":0"),
            valid.replace("\"tiles\":-4,", ""),
        )) {
            assertTrue(runCatching { ThemePackageStorage.decodeManifest("waguri.json", bad) }.isFailure)
        }
    }

    @Test
    fun documentTypesRemainDistinct() {
        assertTrue(ThemePackageStorage.packageFileName().endsWith(".sukisu"))
        assertTrue(ThemePackageStorage.packageFileName(waguri = true).endsWith(".waguri"))
        assertTrue(ThemePackageStorage.isThemeFileName("my.blue.WAGURI"))
        assertTrue(ThemePackageStorage.isThemeFileName("old.SUKISU"))
        assertFalse(ThemePackageStorage.isThemeFileName("not.waguri.zip"))
        assertTrue(ThemePackageStorage.isThemeMimeType("application/x-waguri-theme"))
        assertTrue(ThemePackageStorage.isThemeMimeType("application/x-sukisu-theme"))
        assertFalse(ThemePackageStorage.isThemeMimeType("application/zip"))
    }
}
