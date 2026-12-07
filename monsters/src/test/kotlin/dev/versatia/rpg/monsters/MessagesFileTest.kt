package dev.versatia.rpg.monsters

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The default messages are checked by the server when the plugin starts, and a tag that is neither MiniMessage's nor a
 * style keeps the plugin from enabling: a usage line must not write `<monster>` for an argument.
 */
class MessagesFileTest {
    private val styles = setOf("positive", "negative", "warning", "neutral", "accent", "hint", "monster", "monsterLevel", "monsterHealth", "monsterHealthLost", "popupDamage", "popupHeal", "bold", "newline")

    @Test
    fun `every tag of the default messages is a style`() {
        val file = File("src/main/resources/resources/messages/monsters.yml")
        val unknown = file.readLines()
            .filterNot { it.trimStart().startsWith("#") }
            .flatMap { line -> Regex("</?([A-Za-z_]+)/?>").findAll(line).map { it.groupValues[1] }.toList() }
            .filterNot { it in styles }
        assertEquals(emptyList(), unknown, "tags that are no style: write an argument as [name], not <name>")
    }
}
