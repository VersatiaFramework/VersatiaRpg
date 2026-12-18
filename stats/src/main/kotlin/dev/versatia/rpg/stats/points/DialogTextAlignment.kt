package dev.versatia.rpg.stats.points

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer

/**
 * Left-aligned text in a dialog, ported from the quest journal's alignment in MaRPG-Quests without its wrapping:
 * the client centres every line of every dialog text, so each line is padded on the right with spaces up to one
 * common width in GUI pixels — lines of equal width are centred at the same x, which is aligning them to the left.
 */
internal object DialogTextAlignment {
    /** Room added to the widest line, so every line's padding is at least [MIN_PADDING] and can be made exactly. */
    private const val MIN_PADDING = 12

    /** The client's margin on each side of a dialog text: text wraps at the body's width minus twice this. */
    const val TEXT_INSET = 4

    /** The width a dialog text body of [bodyWidth] wraps at. */
    fun innerWidth(bodyWidth: Int): Int = bodyWidth - 2 * TEXT_INSET

    /**
     * [lines] padded to one width, at least [minWidth]. Returns the lines and that width, which the dialog text must
     * be at least as wide as, or the client wraps the lines and centres the pieces.
     */
    fun pad(lines: List<Component>, minWidth: Int = 0): Pair<List<Component>, Int> {
        val width = maxOf((lines.maxOfOrNull(::width) ?: 0) + MIN_PADDING, minWidth)
        return lines.map { it.append(padding(width - width(it))) } to width
    }

    /**
     * Spaces of [pixels]: a space is 4 px, a bold one 5 px, and any sum from 12 px up is made of them exactly; below
     * that, the nearest smaller sum. The zero-width non-joiner keeps them from being trailing spaces (after a line)
     * or leading spaces (before it, with [leading]) that a line could lose.
     */
    fun padding(pixels: Int, leading: Boolean = false): Component {
        var boldCount = pixels % 4
        while (boldCount > 0 && 5 * boldCount > pixels) boldCount--
        val plainCount = ((pixels - 5 * boldCount) / 4).coerceAtLeast(0)
        val guard = Component.text(ZERO_WIDTH).decoration(TextDecoration.BOLD, false)
        val spaces = listOf(
            Component.text(" ".repeat(plainCount)).decoration(TextDecoration.BOLD, false),
            Component.text(" ".repeat(boldCount)).decoration(TextDecoration.BOLD, true),
        )
        return Component.text().append(if (leading) listOf(guard) + spaces else spaces + guard).build()
    }

    /** How many GUI pixels [component] takes in the default font, the way the client adds up glyph advances. */
    fun width(component: Component): Int = width(component, inheritedBold = false)

    private fun width(component: Component, inheritedBold: Boolean): Int {
        val bold = when (component.decoration(TextDecoration.BOLD)) {
            TextDecoration.State.TRUE -> true
            TextDecoration.State.FALSE -> false
            TextDecoration.State.NOT_SET -> inheritedBold
        }
        // Text the server cannot see, such as a translated name, is measured by its plain form: an estimate.
        val own = if (component is TextComponent) {
            component.content()
        } else {
            PlainTextComponentSerializer.plainText().serialize(component.children(emptyList()))
        }
        return own.sumOf { MinecraftFontWidths.advance(it, bold) } + component.children().sumOf { width(it, bold) }
    }

    private const val ZERO_WIDTH = "\u200C"
}

/**
 * Glyph advances of the vanilla default font in GUI pixels, computed from `assets/minecraft/font/include/default.json`
 * and its bitmaps in the 26.3 client (rightmost non-empty column + 1, then + 1 for spacing; bold adds 1). Characters
 * outside the table count as 6 px, the most common width; a resource pack with another font breaks the alignment.
 * The same table as the quest journal's in MaRPG-Quests; keep the two in step.
 */
internal object MinecraftFontWidths {
    private const val DEFAULT = 6
    private const val SPACE = 4

    private val advances: Map<Char, Int> = buildMap {
        mapOf(
            2 to "!',.:;i|¡¦·ı",
            3 to "`l´ìíįĺļ‘’‚•",
            4 to "\"()*I[]t{}¨­¹ÌÍÎÏîïĪīĮİľŀţŧſ‐‑",
            5 to "<>fkª°²³ºĨĩĬĭĳķĸłť“”„",
            7 to "@~«¶»ÐĐđħŁ–✔",
            8 to "¤©®¼½¾ďĦŉ…‰",
            9 to "—",
            10 to "ÆæŒœ",
        ).forEach { (advance, chars) -> chars.forEach { put(it, advance) } }
        put(' ', SPACE)
        put('\u200C', 0)
    }

    fun advance(char: Char, bold: Boolean): Int {
        // The zero-width non-joiner would get the bold offset too, but padding never makes it bold.
        return (advances[char] ?: DEFAULT) + if (bold) 1 else 0
    }
}
