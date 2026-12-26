package com.sukisu.nova.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateSourceConfigTest {

    @Test
    fun defaultSourceReadsTheCodebergReleaseFeed() {
        val source = UpdateSourceDefaults.DEFAULT

        assertEquals(UpdateSourcePlatform.GITHUB, source.platform)
        assertEquals(
            "https://api.github.com/repos/tungtx57-pixel/WaguriSU/releases/latest",
            source.releasesApiUrl(UpdateSourceDefaults.STABLE_ENDPOINT),
        )
        assertEquals(
            "https://api.github.com/repos/tungtx57-pixel/WaguriSU/releases/tags/manager-ci",
            source.releasesApiUrl("tags/${UpdateSourceDefaults.CI_TAG}"),
        )
        assertEquals(
            "https://github.com/tungtx57-pixel/WaguriSU/releases/download/",
            source.downloadUrlPrefix(),
        )
    }

    @Test
    fun devTagReadsItsOwnRelease() {
        assertEquals(
            "https://api.github.com/repos/tungtx57-pixel/WaguriSU/releases/tags/manager-dev",
            UpdateSourceDefaults.DEFAULT.releasesApiUrl("tags/manager-dev"),
        )
    }

    @Test
    fun theBuiltInSourceIsTheDefault() {
        assertEquals(listOf(UpdateSourceDefaults.DEFAULT), UpdateSourceDefaults.BUILTIN_SOURCES)
        assertTrue(UpdateSourceDefaults.isBuiltinId(UpdateSourceDefaults.CODEBERG_ID))
    }
}
