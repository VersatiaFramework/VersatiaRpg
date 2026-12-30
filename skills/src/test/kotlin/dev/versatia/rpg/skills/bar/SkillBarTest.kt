package dev.versatia.rpg.skills.bar

import dev.versatia.rpg.skills.CountingSkill
import dev.versatia.rpg.skills.FakeMessages
import dev.versatia.rpg.skills.MemorySkills
import dev.versatia.rpg.skills.config.OutOfCombat
import dev.versatia.rpg.skills.config.SkillSettings
import dev.versatia.rpg.skills.event.SkillIconShowEvent
import dev.versatia.rpg.skills.event.SkillUseEvent
import dev.versatia.rpg.skills.loreText
import dev.versatia.rpg.skills.registeredSkill
import dev.versatia.rpg.skills.registry.SkillRegistry
import dev.versatia.rpg.skills.store.SkillSet
import dev.versatia.rpg.skills.use.Hits
import dev.versatia.rpg.skills.use.SkillUses
import io.papermc.paper.datacomponent.DataComponentTypes
import java.time.Instant
import java.util.logging.Logger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerItemHeldEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.Plugin
import org.mockbukkit.mockbukkit.MockBukkit
import org.mockbukkit.mockbukkit.ServerMock
import org.mockbukkit.mockbukkit.entity.PlayerMock

/** The bar on the hotbar: icons on the places with a skill, items out of their way, and the slots that use them. */
class SkillBarTest {
    private lateinit var server: ServerMock
    private lateinit var player: PlayerMock
    private lateinit var plugin: Plugin
    private lateinit var icons: SkillIcons
    private lateinit var bar: SkillBar
    private val settings = SkillSettings()
    private val registry = SkillRegistry()
    private val skills = MemorySkills()
    private val now = Instant.parse("2026-11-26T10:00:00Z")

    @BeforeTest
    fun mockServer() {
        server = MockBukkit.mock()
        player = server.addPlayer()
        plugin = MockBukkit.createMockPlugin()
        val loadings = Loadings()
        icons = SkillIcons(plugin, settings, loreText, loadings)
        bar = SkillBar(settings, registry, skills.sets, icons, loadings)
        registry.register(listOf(registeredSkill("strike", Material.IRON_SWORD), registeredSkill("dash")))
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun learned(vararg ids: String) = ids.fold(SkillSet()) { set, id -> set.learn(id, now, settings.barSize) }

    @Test
    fun `a cooling icon fills its bar as the cooldown passes, a stack of one`() {
        val skill = registry.require("strike")
        val cooling = icons.icon(player, skill, 4.seconds)
        assertEquals(1, cooling.amount)
        assertEquals(100, cooling.getData(DataComponentTypes.MAX_DAMAGE))
        assertEquals(100, cooling.getData(DataComponentTypes.DAMAGE), "a cooldown shorter than the skill's starts empty")
        assertEquals(50, icons.update(player, cooling, skill, 2.seconds)?.getData(DataComponentTypes.DAMAGE))
        assertEquals(1, cooling.getData(DataComponentTypes.MAX_STACK_SIZE))
        assertEquals(100, icons.icon(player, skill, 150.seconds).getData(DataComponentTypes.DAMAGE), "a cooldown longer than the skill's starts empty")
        val ready = icons.icon(player, skill, null)
        assertEquals(1, ready.amount)
        assertFalse(ready.hasData(DataComponentTypes.DAMAGE))
    }

    @Test
    fun `an icon changes only when what it shows does`() {
        val skill = registry.require("strike")
        val cooling = icons.icon(player, skill, 2300.milliseconds)
        assertNull(icons.update(player, cooling, skill, 2299.milliseconds))
        assertEquals(50, icons.update(player, cooling, skill, 1150.milliseconds)?.getData(DataComponentTypes.DAMAGE))
        assertEquals(Material.IRON_SWORD, icons.update(player, cooling, skill, null)?.type)
        assertEquals(Material.GRAY_DYE, cooling.type)
    }

    @Test
    fun `while its use lasts an icon shows the active look and counts the seconds left, then the bar of its cooldown`() {
        val active = NamespacedKey.fromString("test:active")!!
        val skill = registeredSkill("roar", activeModel = active)
        val action = skill.action as CountingSkill
        action.lastsFor = 2300.milliseconds
        val lasting = icons.icon(player, skill, 4.seconds)
        assertEquals(active, lasting.getData(DataComponentTypes.ITEM_MODEL))
        assertEquals(3, lasting.amount)
        assertFalse(lasting.hasData(DataComponentTypes.DAMAGE))
        assertNull(icons.update(player, lasting, skill, 3900.milliseconds))
        action.lastsFor = 1500.milliseconds
        assertEquals(2, icons.update(player, lasting, skill, 3200.milliseconds)?.amount)
        action.lastsFor = 150.seconds
        assertEquals(99, icons.icon(player, skill, null).amount)
        action.lastsFor = null
        val cooling = icons.update(player, lasting, skill, 2.seconds)!!
        assertEquals(1, cooling.amount)
        assertEquals(100, cooling.getData(DataComponentTypes.DAMAGE), "it starts from empty for what is left")
    }

    @Test
    fun `a ready icon shows the unaffordable look while the player lacks what the skill costs, the unusable one first`() {
        val unaffordable = NamespacedKey.fromString("test:unaffordable")!!
        val unusable = NamespacedKey.fromString("test:unusable")!!
        val skill = registeredSkill("roar", unusableModel = unusable, unaffordableModel = unaffordable)
        val action = skill.action as CountingSkill
        val ready = icons.icon(player, skill, null)
        action.hasWhatItCosts = false
        val poor = icons.update(player, ready, skill, null)!!
        assertEquals(unaffordable, poor.getData(DataComponentTypes.ITEM_MODEL))
        assertNull(icons.update(player, poor, skill, null))
        action.holdsWhatItNeeds = false
        assertEquals(unusable, icons.update(player, poor, skill, null)!!.getData(DataComponentTypes.ITEM_MODEL))
        assertEquals(Material.GRAY_DYE, icons.icon(player, skill, 2.seconds).type, "a cooling skill shows its cooldown")
        action.holdsWhatItNeeds = true
        action.hasWhatItCosts = true
        assertNull(icons.update(player, ready, skill, null))
    }

    @Test
    fun `a ready icon shows the unusable look while the player does not hold what the skill needs`() {
        val unusable = NamespacedKey.fromString("test:unusable")!!
        val skill = registeredSkill("counter", unusableModel = unusable)
        val action = skill.action as CountingSkill
        val ready = icons.icon(player, skill, null)
        action.holdsWhatItNeeds = false
        val red = icons.update(player, ready, skill, null)!!
        assertEquals(unusable, red.getData(DataComponentTypes.ITEM_MODEL))
        assertNull(icons.update(player, red, skill, null))
        assertEquals(Material.GRAY_DYE, icons.icon(player, skill, 2.seconds).type, "a cooling skill shows its cooldown")
        action.holdsWhatItNeeds = true
        assertEquals(ready.getData(DataComponentTypes.ITEM_MODEL), icons.update(player, red, skill, null)!!.getData(DataComponentTypes.ITEM_MODEL))
    }

    @Test
    fun `a skill switched on shows its active look, whatever the player holds`() {
        val active = NamespacedKey.fromString("test:active")!!
        val skill = registeredSkill("stance", unusableModel = NamespacedKey.fromString("test:unusable")!!, activeModel = active)
        val action = skill.action as CountingSkill
        val ready = icons.icon(player, skill, null)
        action.switchedOn = true
        action.holdsWhatItNeeds = false
        val on = icons.update(player, ready, skill, null)!!
        assertEquals(active, on.getData(DataComponentTypes.ITEM_MODEL))
        assertNull(icons.update(player, on, skill, null))
        action.switchedOn = false
        action.holdsWhatItNeeds = true
        assertEquals(ready.getData(DataComponentTypes.ITEM_MODEL), icons.update(player, on, skill, null)!!.getData(DataComponentTypes.ITEM_MODEL))
    }

    @Test
    fun `a listener sees the model of the state and may set another`() {
        val ready = NamespacedKey.fromString("test:ready")!!
        val own = NamespacedKey.fromString("test:ready_master")!!
        val skill = registeredSkill("ranked", unusableModel = NamespacedKey.fromString("test:unusable")!!)
        var offered: NamespacedKey? = null
        server.pluginManager.registerEvents(object : Listener {
            @EventHandler
            fun onShow(event: SkillIconShowEvent) {
                offered = event.model
                event.model = own
            }
        }, MockBukkit.createMockPlugin("ranks"))
        (skill.action as CountingSkill).holdsWhatItNeeds = false
        assertEquals(own, icons.icon(player, skill, null).getData(DataComponentTypes.ITEM_MODEL))
        assertEquals(NamespacedKey.fromString("test:unusable"), offered)
    }

    @Test
    fun `a listener may show another name, made of the skill's own`() {
        val strike = registry.require("strike")
        val own = icons.icon(player, strike, null).getData(DataComponentTypes.ITEM_NAME)
        assertEquals(strike.name(), own)
        server.pluginManager.registerEvents(object : Listener {
            @EventHandler
            fun onShow(event: SkillIconShowEvent) {
                event.name = event.name.color(NamedTextColor.GOLD)
            }
        }, plugin)
        assertEquals(strike.name().color(NamedTextColor.GOLD), icons.icon(player, strike, null).getData(DataComponentTypes.ITEM_NAME))
    }

    @Test
    fun `a listener may show a tooltip style`() {
        val strike = registry.require("strike")
        assertFalse(icons.icon(player, strike, null).hasData(DataComponentTypes.TOOLTIP_STYLE))
        server.pluginManager.registerEvents(object : Listener {
            @EventHandler
            fun onShow(event: SkillIconShowEvent) {
                event.tooltipStyle = NamespacedKey("test", "master")
            }
        }, plugin)
        assertEquals(NamespacedKey("test", "master"), icons.icon(player, strike, null).getData(DataComponentTypes.TOOLTIP_STYLE))
    }

    @Test
    fun `lines a listener adds show above and below the skill's lore, in the lore's look wherever they set none`() {
        val strike = registry.require("strike")
        assertFalse(icons.icon(player, strike, null).hasData(DataComponentTypes.LORE), "a skill without lore and lines has none")
        server.pluginManager.registerEvents(object : Listener {
            @EventHandler
            fun onShow(event: SkillIconShowEvent) {
                event.lines += Component.text("Gold", NamedTextColor.GOLD)
                event.linesAbove += Component.text("Proficiency: A9")
            }
        }, plugin)
        val (plain, gold) = icons.icon(player, strike, null).getData(DataComponentTypes.LORE)!!.lines()
        assertEquals(NamedTextColor.GRAY, plain.color())
        assertEquals(TextDecoration.State.FALSE, plain.decoration(TextDecoration.ITALIC))
        assertEquals(Component.text("Proficiency: A9"), plain.children().single())
        assertEquals(NamedTextColor.GOLD, gold.children().single().color(), "a line's own colour wins")
    }

    @Test
    fun `the skills take their places, and an item in the way goes into the inventory`() {
        val inventory = player.inventory
        inventory.setItem(0, ItemStack.of(Material.BREAD, 5))
        inventory.setItem(1, ItemStack.of(Material.TORCH, 16))
        skills[player] = learned("strike", "lost", "dash")
        bar.refresh(player)
        assertEquals("strike", icons.skillOf(inventory.getItem(0)))
        assertEquals(Material.TORCH, inventory.getItem(1)?.type, "a place whose skill is not registered keeps its item")
        assertEquals("dash", icons.skillOf(inventory.getItem(2)))
        assertTrue(inventory.contains(Material.BREAD, 5), "the bread went into the inventory")
    }

    @Test
    fun `a skill that is not available leaves the bar, the ones after it move up, and it comes back to its place`() {
        registry.register(listOf(registeredSkill("guard")))
        val guard = registry.require("guard").action as CountingSkill
        val inventory = player.inventory
        inventory.setItem(3, ItemStack.of(Material.TORCH, 16))
        skills[player] = learned("strike", "guard", "dash")
        guard.offered = false
        bar.refresh(player)
        assertEquals(listOf("strike", "dash", null), bar.shown(player).take(3))
        assertEquals(Material.TORCH, inventory.getItem(3)?.type, "the slots past the skills stay as they are")
        assertEquals(1, skills[player]?.get("guard")?.place, "the place of the hidden skill is kept")
        guard.offered = true
        bar.refresh(player)
        assertEquals(listOf("strike", "guard", "dash"), bar.shown(player).take(3))
        assertEquals(Material.TORCH, inventory.getItem(3)?.type)
    }

    @Test
    fun `a skill that is not available is not used, also from an icon not yet taken away`() {
        val strike = registry.require("strike").action as CountingSkill
        settings.useUnderwater = true
        settings.useInAir = true
        skills[player] = learned("strike")
        bar.refresh(player)
        val uses = SkillUses(registry, skills.sets, bar, FakeMessages(emptyMap()), Logger.getLogger("test"), Hits(), settings)
        strike.offered = false
        assertFalse(uses.use(player, "strike"))
        assertEquals(0, strike.uses)
        assertNull(bar.shown(player).first())
    }

    @Test
    fun `a cooldown over or taken away is forgotten, so the next one starts from empty`() {
        val fill = { player.inventory.getItem(0)?.persistentDataContainer?.get(NamespacedKey(plugin, "fill"), PersistentDataType.INTEGER) }
        val cooled = { seconds: Long -> skills[player] = learned("strike").cooled("strike", Instant.now().plusSeconds(seconds)); bar.refresh(player) }
        cooled(60)
        cooled(30)
        assertTrue(fill() in 49..51, "half of it has passed, not ${fill()}%")
        skills[player] = learned("strike")
        bar.refresh(player)
        assertNull(fill())
        cooled(20)
        assertEquals(0, fill())
    }

    @Test
    fun `a use denied with an empty reason tells the player nothing, one denied without a reason the plugin's own sentence`() {
        settings.useUnderwater = true
        settings.useInAir = true
        skills[player] = learned("strike")
        val uses = SkillUses(registry, skills.sets, bar, FakeMessages(mapOf("use-denied" to "denied")), Logger.getLogger("test"), Hits(), settings)
        var deny: (SkillUseEvent) -> Unit = { it.deny(Component.empty()) }
        server.pluginManager.registerEvents(object : Listener {
            @EventHandler
            fun onUse(event: SkillUseEvent) = deny(event)
        }, plugin)
        assertFalse(uses.use(player, "strike"))
        assertNull(player.nextComponentMessage())
        deny = { it.isCancelled = true }
        assertFalse(uses.use(player, "strike"))
        assertEquals(Component.text("denied"), player.nextComponentMessage())
    }

    @Test
    fun `a hand on an icon moves to the first slot without one`() {
        player.inventory.heldItemSlot = 0
        skills[player] = learned("strike", "dash")
        bar.refresh(player)
        assertEquals(2, player.inventory.heldItemSlot)
    }

    @Test
    fun `a forgotten skill frees its slot, and a full refresh takes stray icons away`() {
        skills[player] = learned("strike", "dash")
        bar.refresh(player)
        player.inventory.setItem(20, icons.icon(player, registry.require("dash"), null))
        skills[player] = learned("strike", "dash").forget("strike")
        bar.refresh(player, full = true)
        assertTrue(player.inventory.getItem(0)?.isEmpty ?: true)
        assertTrue(player.inventory.getItem(20)?.isEmpty ?: true)
        assertEquals("dash", icons.skillOf(player.inventory.getItem(1)))
    }

    @Test
    fun `clear takes every icon away, and a death drops none`() {
        skills[player] = learned("strike", "dash")
        bar.refresh(player)
        val drops = player.inventory.contents.filterNotNull().toMutableList().also { it += ItemStack.of(Material.STONE) }
        bar.strip(drops)
        assertEquals(listOf(Material.STONE), drops.map { it.type })
        bar.clear(player)
        assertFalse(player.inventory.contents.any { icons.skillOf(it) != null })
    }

    @Test
    fun `a skill is not used under water, while the player's air bar shows`() {
        val strike = registry.require("strike").action as CountingSkill
        skills[player] = learned("strike")
        bar.refresh(player)
        settings.useInAir = true
        player.remainingAir = player.maximumAir - 1
        val uses = SkillUses(registry, skills.sets, bar, FakeMessages(mapOf("underwater" to "under water")), Logger.getLogger("test"), Hits(), settings)
        assertFalse(uses.use(player, "strike"))
        assertEquals(0, strike.uses)
        settings.useUnderwater = true
        assertTrue(uses.use(player, "strike"))
        assertEquals(1, strike.uses)
    }

    @Test
    fun `under out-of-combat sneak, picking a skill's slot out of combat uses it only with Shift held, and never moves the hand`() {
        val strike = registry.require("strike").action as CountingSkill
        settings.outOfCombat = OutOfCombat.SNEAK
        skills[player] = learned("strike")
        bar.refresh(player)
        val messages = FakeMessages(mapOf("cooling-down" to "cooling", "use-denied" to "denied", "sneak-to-use" to "hold Shift"))
        settings.useUnderwater = true
        settings.useInAir = true
        val uses = SkillUses(registry, skills.sets, bar, messages, Logger.getLogger("test"), Hits(), settings)
        val keys = BarKeys(icons, registry, uses, settings, messages)
        val pick = { PlayerItemHeldEvent(player, 8, 0).also(keys::onHeld) }
        assertTrue(pick().isCancelled)
        assertEquals(0, strike.uses)
        player.isSneaking = true
        assertTrue(pick().isCancelled)
        assertEquals(1, strike.uses)
        assertEquals(Material.GRAY_DYE, player.inventory.getItem(0)?.type, "the icon shows the cooldown")
        player.isSneaking = false
        settings.outOfCombat = OutOfCombat.ALWAYS
        skills[player] = learned("strike")
        bar.refresh(player)
        pick()
        assertEquals(2, strike.uses)
        assertFalse(PlayerItemHeldEvent(player, 0, 4).also(keys::onHeld).isCancelled, "a slot without a skill is picked as ever")
    }
}
