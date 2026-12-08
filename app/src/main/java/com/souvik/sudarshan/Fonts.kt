package com.souvik.sudarshan

import android.content.Context
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * Builds the app font from the files you put in <project>/fonts (packed into assets/fonts at build).
 * Weight and italic come from the file name; a variable font (e.g. Inter[wght].ttf) covers every weight.
 * Bengali or other text the font can't draw automatically falls back to the phone's own font.
 */
object AppFonts {

    private fun weightOf(n: String) = when {
        "thin" in n || "hairline" in n -> 100
        "extralight" in n || "ultralight" in n -> 200
        "light" in n -> 300
        "semibold" in n || "demibold" in n -> 600
        "extrabold" in n || "ultrabold" in n -> 800
        "black" in n || "heavy" in n -> 900
        "bold" in n -> 700
        "medium" in n -> 500
        else -> 400
    }

    @OptIn(ExperimentalTextApi::class)
    fun load(ctx: Context): FontFamily {
        val files = runCatching { ctx.assets.list("fonts")?.toList() }.getOrNull().orEmpty()
            .filter { it.endsWith(".ttf", true) || it.endsWith(".otf", true) }
            .sorted()
            .filter { f ->
                // skip files Android can't read instead of crashing later
                runCatching { android.graphics.Typeface.createFromAsset(ctx.assets, "fonts/$f") }.isSuccess
            }
        if (files.isEmpty()) return FontFamily.Default

        val fonts = files.flatMap { f ->
            val n = f.lowercase().replace(Regex("[^a-z]"), "")
            val style = if ("italic" in n || "oblique" in n) FontStyle.Italic else FontStyle.Normal
            val variable = '[' in f || "variable" in n || "wght" in n
            val weights = if (variable) (100..900 step 100).toList() else listOf(weightOf(n))
            weights.map { w -> Triple(f, w, style) }
        }.distinctBy { it.second to it.third }
            .map { (f, w, style) -> Font("fonts/$f", ctx.assets, FontWeight(w), style) }

        return runCatching { FontFamily(fonts) }.getOrDefault(FontFamily.Default)
    }
}
