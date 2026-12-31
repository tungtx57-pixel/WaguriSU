package com.sukisu.nova.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WebmWallpaperTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun failedRenameKeepsThePreviousWallpaperForSameAndDifferentFormats() {
        val dir = temporary.newFolder("failed")
        val prefix = "dynamic_wallpaper"
        val saved = File(dir, "$prefix.mp4").apply { writeText("previous") }
        // Lose the staged file between validation and rename. This forces a real filesystem
        // failure without relying on the host's permission model or an Android decoder.
        val pending = File.createTempFile("pending_", ".tmp", dir)
        assertTrue(pending.delete())
        for (kind in listOf(ImageStorage.DynamicWallpaperKind.MP4, ImageStorage.DynamicWallpaperKind.WEBM)) {
            assertNull(ImageStorage.publishDynamicMedia(pending, prefix, kind))
            assertEquals("previous", saved.readText())
            assertEquals(setOf(saved.name), dir.list()?.toSet())
        }
    }

    @Test
    fun reloadPrefersPublishedFormatOverRetainedEqualOrNewerAlternate() {
        val dir = temporary.newFolder("retained")
        val prefix = "dynamic_wallpaper"
        val previous = File(dir, "$prefix.mp4").apply { writeText("previous") }
        val pending = File.createTempFile("pending_", ".tmp", dir).apply { writeText("selected") }
        val selected = requireNotNull(
            ImageStorage.publishDynamicMedia(pending, prefix, ImageStorage.DynamicWallpaperKind.WEBM),
        )
        // Restore the stale file to exercise reload independently of filesystem permissions.
        previous.writeText("previous")
        val timestamp = 1_700_000_000_000L
        assertTrue(selected.setLastModified(timestamp))
        for (offset in listOf(0L, 60_000L)) {
            assertTrue(previous.setLastModified(timestamp + offset))
            assertEquals(selected.lastModified() + offset, previous.lastModified())
            assertEquals(selected, ImageStorage.selectedDynamicMedia(dir, prefix))
        }
        assertTrue(selected.delete())
        assertEquals(previous, ImageStorage.selectedDynamicMedia(dir, prefix))
    }

    @Test
    fun selectorFailurePreservesBothSameAndCrossFormatPreviousMedia() {
        val dir = temporary.newFolder("blocked-selector")
        val prefix = "dynamic_wallpaper"
        val saved = File(dir, "$prefix.mp4").apply { writeText("previous") }
        // A file cannot be renamed over a directory, even on a privileged test runner.
        assertTrue(File(dir, "$prefix.active").mkdir())
        for (kind in listOf(ImageStorage.DynamicWallpaperKind.MP4, ImageStorage.DynamicWallpaperKind.WEBM)) {
            val pending = File.createTempFile("pending_", ".tmp", dir).apply { writeText("new") }
            assertNull(ImageStorage.publishDynamicMedia(pending, prefix, kind))
            assertEquals(saved, ImageStorage.selectedDynamicMedia(dir, prefix))
            assertEquals("previous", saved.readText())
            assertFalse(File(dir, "$prefix.webm").exists())
        }
    }

    @Test
    fun successfulRenameCleansOnlyAlternateFormatsOfTheSelectedSlot() {
        val dir = temporary.newFolder("success")
        val prefix = "dynamic_wallpaper"
        val oldVideo = File(dir, "$prefix.mp4").apply { writeText("previous") }
        val oldImage = File(dir, "$prefix.webp").apply { writeText("stale") }
        val card = File(dir, "dynamic_home_card.mp4").apply { writeText("untouched") }
        val pending = File.createTempFile("pending_", ".tmp", dir).apply { writeText("new bytes") }
        val target = File(dir, "$prefix.webm")

        val result = ImageStorage.publishDynamicMedia(pending, prefix, ImageStorage.DynamicWallpaperKind.WEBM)

        assertEquals(target, result)
        assertEquals("new bytes", target.readText())
        assertFalse(pending.exists())
        assertFalse(oldVideo.exists())
        assertFalse(oldImage.exists())
        assertEquals("untouched", card.readText())
    }

    private fun hex(value: String) = value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    // EBML header and beginning of the segment from an FFmpeg WebM stream.
    private val prefix = hex(
        "1a45dfa39f4286810142f7810142f2810442f381084282847765626d4287810242858102" +
            "1853806701ffffffffffffff11",
    )

    @Test
    fun identifiesDocTypeAndRejectsTruncation() {
        assertTrue(ImageStorage.hasWebmHeader(prefix, prefix.size))
        for (length in prefix.indices) assertFalse(ImageStorage.hasWebmHeader(prefix, length))
        assertFalse(ImageStorage.hasWebmHeader(prefix, prefix.size + 1))
    }

    @Test
    fun rejectsMatroskaFakeDocTypeAndBadSizes() {
        for (ebml in listOf(
            "1a45dfa38b4282886d6174726f736b61", // Matroska
            "1a45dfa389ec874282847765626d", // DocType buried inside Void
            "1a45dfa3874282857765626d", // child larger than the header
            "1a45dfa38e4282847765626d4282847765626d", // repeated DocType
            "1a45dfa3004282847765626d", // invalid size marker
        )) {
            val bytes = hex(ebml + "18538067ff11")
            assertFalse(ImageStorage.hasWebmHeader(bytes, bytes.size))
        }
    }

    @Test
    fun reloadsBothVideoKindsWithoutTreatingWebpAsVideo() {
        for (kind in ImageStorage.DynamicWallpaperKind.entries) {
            assertEquals(kind, ImageStorage.dynamicWallpaperKind("dynamic_wallpaper.${kind.extension.uppercase()}"))
        }
        assertEquals("video/webm", ImageStorage.DynamicWallpaperKind.WEBM.mimeType)
        assertTrue(ImageStorage.DynamicWallpaperKind.WEBM.isVideo)
        assertTrue(ImageStorage.DynamicWallpaperKind.MP4.isVideo)
        assertFalse(ImageStorage.DynamicWallpaperKind.WEBP.isVideo)
    }
}
