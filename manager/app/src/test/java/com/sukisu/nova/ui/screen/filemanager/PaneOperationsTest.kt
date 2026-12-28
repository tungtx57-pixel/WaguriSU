package com.sukisu.nova.ui.screen.filemanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaneOperationsTest {
    @Test fun homesRemainIndependentAfterSwappingAndRestarting() {
        val prefs = mutableMapOf("home_dir" to "/legacy")
        fun home(side: PaneSide, root: Boolean = true) = prefs[side.homeKey] ?: side.defaultHome(root)
        assertEquals("/legacy", home(PaneSide.LEFT))
        assertEquals("/data/adb", home(PaneSide.RIGHT))
        assertEquals("/sdcard/Download", home(PaneSide.RIGHT, false))
        prefs[PaneSide.RIGHT.homeKey] = "/data/local/tmp"
        prefs[PaneSide.LEFT.homeKey] = "/sdcard/Documents"
        val swapped = PaneState(PaneSide.RIGHT, "/data/local/tmp").copy(side = PaneSide.LEFT)
        assertEquals("/sdcard/Documents", home(swapped.side))
        assertEquals("/data/local/tmp", home(PaneSide.RIGHT))
    }

    @Test fun selectedMenuUsesExactlyThosePathsInListingOrder() {
        val files = (1..6).map { FileEntry("file$it", "/file$it", false) }
        val selection = files.takeLast(4)
        val pane = PaneState(PaneSide.LEFT, "/", files, selectedPaths = selection.map { it.path }.toSet())
        assertEquals(selection, pane.menuEntries(files[3]))
        assertEquals(listOf(files.first()), pane.menuEntries(files.first()))
    }

    @Test fun specialBitsAndOctalStayInSync() {
        assertEquals("rwxrwxrwx", permissionText(511))
        assertEquals("rwSr-Sr-T", permissionText(parseMode("7644")!!))
        assertEquals("rwsr-sr-t", permissionText(parseMode("7755")!!))
        for (mode in 0..4095) {
            assertEquals(mode, parseMode(mode.toString(8).padStart(3, '0')))
        }
        for (invalid in listOf("", "08", "7777x", "0888", "-11", " 77")) assertNull(parseMode(invalid))
    }
}
