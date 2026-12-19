package dev.versatia.rpg.shops

/**
 * The title of a shop window: the shop's name at the left, its purse at the right, and the spaces between them. A chest
 * is 176 pixels wide and its title starts 8 pixels in, so the title has [WIDTH] pixels to fill.
 */
internal object ShopTitle {
    const val WIDTH = 160

    /**
     * The spaces that put [purse] at the right edge of the title, after [name] at its left. The spaces come in whole
     * steps of [FontWidths.SPACE], so the purse ends within two pixels of the edge. A title that does not fit keeps
     * one space between the two and runs over the edge.
     */
    fun gap(name: String, purse: String): String {
        val free = WIDTH - FontWidths.of(name) - FontWidths.of(purse)
        val spaces = ((free + FontWidths.SPACE / 2).floorDiv(FontWidths.SPACE)).coerceAtLeast(1)
        return " ".repeat(spaces)
    }
}
