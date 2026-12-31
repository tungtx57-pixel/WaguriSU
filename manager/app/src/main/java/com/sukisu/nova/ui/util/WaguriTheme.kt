package com.sukisu.nova.ui.util

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Opaque sRGB colors, encoded as signed Android ARGB ints (like the theme key color). */
@Serializable
data class WaguriIconPalette(
    val actions: Int,
    val device: Int,
    val storage: Int,
    val tiles: Int,
    val links: Int,
) {
    init {
        require(listOf(actions, device, storage, tiles, links).all { it ushr 24 == 255 }) {
            "Waguri icon colors must be opaque"
        }
    }

    fun encode(): String = Json.encodeToString(serializer(), this)

    companion object {
        fun decode(text: String): WaguriIconPalette = Json.decodeFromString(serializer(), text)
    }
}

/** A separate manifest, not a renamed SukiSU archive. The embedded theme keeps its own version. */
@Serializable
internal data class WaguriManifest(
    val format: String,
    val version: Int,
    val palette: WaguriIconPalette,
    val theme: ThemePackageData,
) {
    init {
        require(format == FORMAT && version == VERSION) { "Unsupported Waguri theme" }
    }

    companion object {
        const val FORMAT = "waguri"
        const val VERSION = 1
        const val ENTRY = "waguri.json"
        private val json = Json {
            encodeDefaults = true
            explicitNulls = false
        }

        fun encode(data: ThemePackageData): String {
            val manifest = WaguriManifest(FORMAT, VERSION, requireNotNull(data.waguriPalette), data)
            return json.encodeToString(serializer(), manifest)
        }

        fun decode(text: String): ThemePackageData {
            val manifest = json.decodeFromString(serializer(), text)
            return manifest.theme.copy(waguriPalette = manifest.palette)
        }
    }
}
