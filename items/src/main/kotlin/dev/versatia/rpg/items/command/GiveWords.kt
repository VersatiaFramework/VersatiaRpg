package dev.versatia.rpg.items.command

/** What the words of `/items give [player] <type> [options]` name; without a [player], the sender is meant. */
internal data class GiveWords(val player: String?, val type: String, val options: String) {
    companion object {
        /** The [first] word is a player when a type follows it, or when it names no type itself and another word follows. */
        fun of(first: String, rest: String, isType: (String) -> Boolean): GiveWords {
            val typed = rest.trim()
            val next = typed.substringBefore(' ')
            return if (next.isNotEmpty() && (isType(next) || !isType(first))) GiveWords(first, next, typed.substringAfter(' ', "").trim())
            else GiveWords(null, first, typed)
        }
    }
}
