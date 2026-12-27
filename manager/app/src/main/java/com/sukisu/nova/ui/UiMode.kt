package com.sukisu.nova.ui

import androidx.compose.runtime.staticCompositionLocalOf

enum class UiMode(
    val value: String,
    val displayName: String,
) {
    Miuix("miuix", "MIUIX"),
    KaoriosMiuix("kaorios_miuix", "MIUIX (Kaorios)"),
    Material("material", "Material");

    val isMiuixFamily: Boolean
        get() = this == Miuix || this == KaoriosMiuix

    companion object {
        fun fromValue(value: String): UiMode = when (value) {
            Material.value -> Material
            KaoriosMiuix.value -> KaoriosMiuix
            else -> Miuix
        }

        val DEFAULT_VALUE = Material.value
    }
}

val LocalUiMode = staticCompositionLocalOf { UiMode.Material }
