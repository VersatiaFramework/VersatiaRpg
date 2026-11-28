package dev.versatia.rpg.stats.sheet

import dev.versatia.rpg.stats.Stat
import dev.versatia.rpg.stats.config.StatDefinition
import dev.versatia.rpg.stats.event.StatChange
import dev.versatia.rpg.stats.event.StatsChangedEvent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import org.bukkit.attribute.Attribute
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.mockbukkit.mockbukkit.MockBukkit
import org.mockbukkit.mockbukkit.ServerMock

/** Parts summed up: stats of stats.yml as vanilla sums attributes, vanilla attributes through their modifiers. */
class SheetsTest {
    private lateinit var server: ServerMock
    private lateinit var sheets: Sheets
    private val crit = Stat.of("rpg:critical_chance")

    @BeforeTest
    fun mockServer() {
        server = MockBukkit.mock()
        sheets = Sheets(MockBukkit.createMockPlugin()) { mapOf(crit to StatDefinition(0.0, 0.0, 100.0)) }
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun part(build: PartBuilder.() -> Unit) = PartBuilder(sheets::knows) { listOf(crit) }.apply(build).amounts

    @Test
    fun `a stat of stats yml sums the parts of every source within its bounds`() {
        val player = server.addPlayer()
        sheets.contribute(player, "items", part { add(crit, 5.0) })
        sheets.contribute(player, "skills", part { add(crit, 10.0) })
        assertEquals(15.0, sheets.value(player, crit))
        sheets.contribute(player, "skills", part { add(crit, 200.0) })
        assertEquals(100.0, sheets.value(player, crit))
        sheets.contribute(player, "skills", emptyMap())
        assertEquals(5.0, sheets.value(player, crit))
    }

    @Test
    fun `a value without a source leaves its part out`() {
        val player = server.addPlayer()
        val maxHealth = Stat.of(Attribute.MAX_HEALTH)
        sheets.contribute(player, "items", part {
            add(crit, 5.0)
            add(maxHealth, 4.0)
        })
        sheets.contribute(player, "skills", part {
            add(crit, 10.0)
            multiply(maxHealth, 0.5)
        })
        assertEquals(10.0, sheets.value(player, crit, setOf("items")))
        assertEquals(0.0, sheets.value(player, crit, setOf("items", "skills")))
        assertEquals(30.0, sheets.value(player, maxHealth, setOf("items")))
        assertEquals(36.0, sheets.value(player, maxHealth))
        assertEquals(36.0, sheets.value(player, maxHealth, setOf("combat")))
    }

    @Test
    fun `the operations sum up as vanilla's`() {
        val definition = StatDefinition(10.0, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY)
        val parts = listOf(Amounts(add = 2.0, multiply = 0.5), Amounts(multiply = 0.5, totalFactor = 1.5), Amounts(totalFactor = 2.0))
        assertEquals((10.0 + 2.0) * (1 + 0.5 + 0.5) * 1.5 * 2.0, definition.sum(parts))
    }

    @Test
    fun `a vanilla attribute takes the part as a modifier, replaced and removed with it`() {
        val player = server.addPlayer()
        val maxHealth = Stat.of(Attribute.MAX_HEALTH)
        sheets.contribute(player, "class", part { add(maxHealth, 4.0) })
        assertEquals(24.0, player.getAttribute(Attribute.MAX_HEALTH)!!.value)
        sheets.contribute(player, "class", part { add(maxHealth, 2.0) })
        assertEquals(22.0, sheets.value(player, maxHealth))
        sheets.contribute(player, "class", emptyMap())
        assertEquals(20.0, sheets.value(player, maxHealth))
    }

    @Test
    fun `a change tells its listeners the old and the new value, an unchanged part tells nothing`() {
        val player = server.addPlayer()
        val heard = mutableListOf<Map<Stat, StatChange>>()
        server.pluginManager.registerEvents(object : Listener {
            @EventHandler
            fun onChange(event: StatsChangedEvent) {
                heard += event.changes
            }
        }, MockBukkit.createMockPlugin())
        sheets.contribute(player, "items", part { add(crit, 5.0) })
        sheets.contribute(player, "items", part { add(crit, 5.0) })
        assertEquals(listOf(mapOf(crit to StatChange(0.0, 5.0))), heard)
    }

    @Test
    fun `a changed definition tells its listeners what it changed`() {
        var definitions = mapOf(crit to StatDefinition(10.0, 0.0, 100.0))
        val redefined = Sheets(MockBukkit.createMockPlugin()) { definitions }
        val player = server.addPlayer()
        val heard = mutableListOf<Map<Stat, StatChange>>()
        server.pluginManager.registerEvents(object : Listener {
            @EventHandler
            fun onChange(event: StatsChangedEvent) {
                heard += event.changes
            }
        }, MockBukkit.createMockPlugin())
        val before = definitions
        definitions = mapOf(crit to StatDefinition(20.0, 0.0, 100.0))
        redefined.redefined(player, before)
        redefined.redefined(player, definitions)
        assertEquals(listOf(mapOf(crit to StatChange(10.0, 20.0))), heard)
    }

    @Test
    fun `a stat neither vanilla nor of stats yml fails naming it`() {
        val unknown = Stat.of("rpg:critcal_chance")
        assertFalse(sheets.knows(unknown))
        assertContains(assertFailsWith<IllegalArgumentException> { part { add(unknown, 1.0) } }.message.orEmpty(), "rpg:critcal_chance")
    }

    @Test
    fun `a source that is no id fails`() =
        assertContains(assertFailsWith<IllegalArgumentException> { sheets.contribute(server.addPlayer(), "My Items", part { add(crit, 1.0) }) }.message.orEmpty(), "My Items")
}
