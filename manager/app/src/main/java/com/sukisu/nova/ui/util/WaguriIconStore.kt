package com.sukisu.nova.ui.util

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** No preference means that Kaorios should use its original per-icon tints. */
internal object WaguriIconStore {
    private const val PALETTE = "palette_v1"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("waguri_home_icons", Context.MODE_PRIVATE)

    fun read(context: Context): WaguriIconPalette? = runCatching {
        prefs(context).getString(PALETTE, null)?.let { WaguriIconPalette.decode(it) }
    }.getOrNull()

    fun save(context: Context, palette: WaguriIconPalette?) {
        prefs(context).edit().putString(PALETTE, palette?.encode()).apply()
    }

    @Composable
    fun observe(): WaguriIconPalette? {
        val context = LocalContext.current.applicationContext
        var palette by remember(context) { mutableStateOf(read(context)) }
        DisposableEffect(context) {
            val prefs = prefs(context)
            val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == null || key == PALETTE) palette = read(context)
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            palette = read(context)
            onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        return palette
    }
}
