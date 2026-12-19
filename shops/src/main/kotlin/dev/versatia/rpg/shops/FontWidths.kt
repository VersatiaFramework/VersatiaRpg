package dev.versatia.rpg.shops

/**
 * The advances, in pixels, of the glyphs of Minecraft's default font, which the title of a window is drawn in: a
 * glyph takes its width and one pixel after it. Read from the font files of the client (26.3), so that the spaces
 * a title gets to put its purse at the right add up to the same width the client draws. A character outside the
 * table takes [UNKNOWN], which is a guess.
 */
internal object FontWidths {
    /** A space is four pixels, whatever the font. */
    const val SPACE = 4

    private const val UNKNOWN = 6

    /** The advances of the printable ASCII characters, from ' ' (32) to '~' (126). */
    private val ascii = intArrayOf(
        4, 2, 4, 6, 6, 6, 6, 2, 4, 4, 4, 6, 2, 6, 2, 6,
        6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 2, 2, 5, 6, 5, 6,
        7, 6, 6, 6, 6, 6, 6, 6, 6, 4, 6, 6, 6, 6, 6, 6,
        6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 4, 6, 4, 6, 6,
        3, 6, 6, 6, 6, 6, 5, 6, 6, 2, 6, 5, 3, 6, 6, 6,
        6, 6, 6, 6, 4, 6, 6, 6, 6, 6, 6, 4, 2, 4, 7,
    )

    /** The advances of the Polish letters, which the accented font holds. */
    private val polish = mapOf(
        'ą' to 6, 'ć' to 6, 'ę' to 6, 'ł' to 5, 'ń' to 6, 'ó' to 6, 'ś' to 6, 'ź' to 6, 'ż' to 6,
        'Ą' to 6, 'Ć' to 6, 'Ę' to 6, 'Ł' to 7, 'Ń' to 6, 'Ó' to 6, 'Ś' to 6, 'Ź' to 6, 'Ż' to 6,
    )

    /** The width of [text] in pixels, as the client draws it in the default font, not bold. */
    fun of(text: String): Int = text.sumOf(::advance)

    private fun advance(char: Char): Int = when (char) {
        in ' '..'~' -> ascii[char - ' ']
        else -> polish[char] ?: UNKNOWN
    }
}
