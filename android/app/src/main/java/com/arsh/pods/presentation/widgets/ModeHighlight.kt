package com.arsh.pods.presentation.widgets

import com.arsh.pods.R
import kotlin.math.pow

enum class ModeHighlight(val color: Int, val label: Int) {
    BLUE(0xFF387AFF.toInt(), R.string.mode_blue),
    MINT(0xFF48D6AD.toInt(), R.string.mode_green),
    PURPLE(0xFF8652CB.toInt(), R.string.mode_purple),
    AMBER(0xFFFFB546.toInt(), R.string.mode_orange),
    CORAL(0xFFFF756D.toInt(), R.string.mode_red),
    NEUTRAL(0xFF93959B.toInt(), R.string.mode_neutral)
}

internal const val LIGHT_INK = -1
internal val DARK_INK = 0xFF171719.toInt()

/** Contrast against the selected fill composited over the chosen light or dark surface. */
internal fun WidgetAppearance.selectedInk(dark: Boolean): Int {
    val alpha = backgroundAlpha(highlightTransparency).toDouble() / 255
    fun channel(shift: Int): Double {
        val source = (highlight.color ushr shift and 255) / 255.0
        val value = source * alpha + (if (dark) 0.0 else 1.0 - alpha)
        return if (value <= .04045) value / 12.92 else ((value + .055) / 1.055).pow(2.4)
    }
    val luminance = .2126 * channel(16) + .7152 * channel(8) + .0722 * channel(0)
    return if (luminance > .20) DARK_INK else LIGHT_INK
}
