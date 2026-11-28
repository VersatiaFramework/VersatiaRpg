package dev.versatia.rpg.characters.skin

import dev.versatia.util.config.ConfigurationValueException
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.bukkit.configuration.file.YamlConfiguration

/** skins.yml read, and which skin of a look a player's rank picks. */
class SkinSettingsTest {
    private val value = Base64.getEncoder().encodeToString("""{"textures":{"SKIN":{"url":"http://textures.minecraft.net/texture/1"}}}""".toByteArray())
    private val signature = Base64.getEncoder().encodeToString(ByteArray(16) { it.toByte() })

    private fun section(yaml: String, key: String) = YamlConfiguration().apply { loadFromString(yaml) }.getConfigurationSection(key)!!

    private fun skin(rank: String) = "    $rank:\n      value: \"$value\"\n      signature: \"$signature\"\n"

    private fun settings(ranks: String, looks: String) = SkinSettings().apply {
        this.ranks = RanksMapper.map(section(ranks, "ranks"))
        this.looks = LooksMapper.map(section(looks, "looks"))
    }

    @Test
    fun `the ranks are read in order`() = assertEquals(
        listOf(Rank("noble", "group.noble"), Rank("premium", "group.premium")),
        RanksMapper.map(section("ranks:\n  noble: group.noble\n  premium: group.premium\n", "ranks")),
    )

    @Test
    fun `a rank named default fails`() =
        assertContains(assertFailsWith<ConfigurationValueException> { RanksMapper.map(section("ranks:\n  default: group.x\n", "ranks")) }.message.orEmpty(), "ranks.default")

    @Test
    fun `a skin reads its value and signature`() =
        assertEquals(mapOf("warrior" to mapOf("default" to Skin(value, signature))), LooksMapper.map(section("looks:\n  warrior:\n${skin("default")}", "looks")))

    @Test
    fun `a value that is not Base64 fails naming the place`() {
        val yaml = "looks:\n  warrior:\n    default:\n      value: \"not base64!\"\n      signature: \"$signature\"\n"
        assertContains(assertFailsWith<ConfigurationValueException> { LooksMapper.map(section(yaml, "looks")) }.message.orEmpty(), "looks.warrior.default.value")
    }

    @Test
    fun `the first rank given picks its skin`() {
        val settings = settings("ranks:\n  noble: group.noble\n  premium: group.premium\n", "looks:\n  warrior:\n${skin("default")}${skin("premium")}${skin("noble")}")
        assertEquals("noble", settings.pick("warrior") { true }.rank)
        assertEquals("premium", settings.pick("warrior") { it == "group.premium" }.rank)
        assertEquals("default", settings.pick("warrior") { false }.rank)
    }

    @Test
    fun `a rank without a skin of its own wears the default one`() {
        val settings = settings("ranks:\n  premium: group.premium\n", "looks:\n  warrior:\n${skin("default")}")
        assertEquals(Pick("default", Skin(value, signature)), settings.pick("warrior") { true })
    }

    @Test
    fun `a free slot takes the skin of free-slots, by the same rank`() {
        val settings = settings("ranks:\n  premium: group.premium\n", "looks:\n  warrior:\n${skin("default")}")
        settings.freeSlots = LooksMapper.map(section("free-slots:\n  warrior:\n${skin("premium")}", "free-slots"))
        assertEquals("premium", settings.pick("warrior", freeSlot = true) { true }.rank)
        assertEquals(Pick("default", null), settings.pick("warrior", freeSlot = true) { false })
    }

    @Test
    fun `a look skins yml lacks has no skin`() = assertEquals(Pick("default", null), settings("ranks: {}\n", "looks: {}\n").pick("warrior") { true })

    @Test
    fun `a skin for a rank ranks does not list fails`() {
        val settings = settings("ranks:\n  premium: group.premium\n", "looks:\n  warrior:\n${skin("vip")}")
        assertContains(assertFailsWith<IllegalStateException> { settings.checkRanks() }.message.orEmpty(), "[vip]")
    }
}
