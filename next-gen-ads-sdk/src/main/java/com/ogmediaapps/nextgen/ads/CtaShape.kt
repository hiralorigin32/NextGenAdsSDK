package com.ogmediaapps.nextgen.ads

/**
 * Shape of the CTA button on native ads and More Apps cards.
 * The button's background and its press (ripple) animation both follow this shape.
 */
enum class CtaShape {
    /** Pill-shaped button (fully rounded ends). Default. */
    ROUND,

    /** Square corners. */
    SQUARE;

    companion object {
        /** Parses a config value such as "round" or "square" (case-insensitive); anything else gives [ROUND]. */
        @JvmStatic
        fun from(value: String?): CtaShape =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: ROUND
    }
}
