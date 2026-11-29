package com.shiwanju.app.xingtu.overlay

import android.graphics.Typeface

/** Typeface adapter for the original overlay renderer. Full downloadable/custom font store is ported separately. */
object OverlayFonts {
    class Resolved(val typeface: Typeface, val weight: Int)
    fun resolve(id: String): Resolved {
        val family = when {
            id.contains("serif", ignoreCase = true) -> "serif"
            id.contains("mono", ignoreCase = true) -> "monospace"
            else -> "sans-serif"
        }
        val weight = when {
            id.contains("black", ignoreCase = true) -> 900
            id.contains("light", ignoreCase = true) -> 300
            else -> 600
        }
        return Resolved(Typeface.create(family, weight), weight)
    }
}
