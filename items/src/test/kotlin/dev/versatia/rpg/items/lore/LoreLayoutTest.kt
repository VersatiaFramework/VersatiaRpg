package dev.versatia.rpg.items.lore

import dev.versatia.rpg.items.config.LoreEntry
import dev.versatia.rpg.items.config.LoreOrder
import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import net.kyori.adventure.text.Component
import org.bukkit.configuration.file.YamlConfiguration

/** The lore laid out: headers only over parts with lines, a space only between two such parts, a force-space always. */
class LoreLayoutTest {
    private val empty = Component.empty()

    private fun order(vararg names: String) = LoreOrder.map(YamlConfiguration().apply { set("order", names.toList()) }, "order")

    /** Lays out [names] with the parts in [lines], each line its part's name, and a header only for `stats`. */
    private fun layOut(lines: Map<String, Int>, vararg names: String) = layOut(
        order(*names),
        { id -> if (id == "stats") listOf(Component.text("header")) else emptyList() },
        { id -> List(lines[id] ?: 0) { Component.text(id) } },
    )

    @Test
    fun `an empty part between two spaces leaves one empty line`() = assertEquals(
        listOf(Component.text("header"), Component.text("stats"), empty, Component.text("requirements")),
        layOut(mapOf("stats" to 1, "requirements" to 1), "stats", "space", "bonuses", "space", "requirements"),
    )

    @Test
    fun `a force-space shows at the end, the space before it nothing`() = assertEquals(
        listOf(Component.text("requirements"), empty),
        layOut(mapOf("requirements" to 1), "requirements", "space", "upgrade", "force-space"),
    )

    @Test
    fun `a space adds nothing over the first lines`() = assertEquals(
        listOf(Component.text("header"), Component.text("stats")),
        layOut(mapOf("stats" to 1), "description", "space", "stats"),
    )

    @Test
    fun `a space next to a force-space adds nothing`() = assertEquals(
        listOf(Component.text("header"), Component.text("stats"), empty, Component.text("requirements")),
        layOut(mapOf("stats" to 1, "requirements" to 1), "stats", "force-space", "space", "requirements"),
    )

    @Test
    fun `a part without lines leaves out its header`() = assertEquals(
        listOf(Component.text("requirements")),
        layOut(mapOf("requirements" to 1), "stats", "space", "requirements"),
    )

    @Test
    fun `the default order is Items' own parts with spaces`() = assertEquals(
        listOf(LoreEntry.Part("description"), LoreEntry.Space, LoreEntry.Part("stats"), LoreEntry.Space, LoreEntry.Part("requirements")),
        order("description", "space", "stats", "space", "requirements"),
    )

    @Test
    fun `a part named twice fails`() = assertContains(assertFailsWith<ConfigurationValueException> { order("stats", "space", "stats") }.message.orEmpty(), "twice")
}
