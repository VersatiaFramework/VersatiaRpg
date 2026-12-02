package dev.versatia.rpg.characters.skin

import dev.versatia.util.config.ConfigurationValueException
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.bukkit.configuration.file.YamlConfiguration

/** The skins folder read, and which skin of a look a player's rank picks. */
class SkinSettingsTest {
    private val value = Base64.getEncoder().encodeToString("""{"textures":{"SKIN":{"url":"http://textures.minecraft.net/texture/1"}}}""".toByteArray())
    private val signature = Base64.getEncoder().encodeToString(ByteArray(16) { it.toByte() })

    private fun section(yaml: String, key: String) = YamlConfiguration().apply { loadFromString(yaml) }.getConfigurationSection(key)!!

    private fun skin(rank: String) = "    $rank:\n      value: \"$value\"\n      signature: \"$signature\"\n"

    /** A catalog read from files named a.yml, b.yml, ... holding the given texts. */
    private fun catalog(vararg files: String) = SkinCatalog.read(
        files.mapIndexed { index, text -> "${'a' + index}.yml" to YamlConfiguration().apply { loadFromString(text) } },
    )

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
        val players = catalog("ranks:\n  noble: group.noble\n  premium: group.premium\nlooks:\n  warrior:\n${skin("default")}${skin("premium")}${skin("noble")}")
        assertEquals("noble", players.pick("warrior") { true }.rank)
        assertEquals("premium", players.pick("warrior") { it == "group.premium" }.rank)
        assertEquals("default", players.pick("warrior") { false }.rank)
    }

    @Test
    fun `a rank without a skin of its own wears the default one`() {
        val players = catalog("ranks:\n  premium: group.premium\nlooks:\n  warrior:\n${skin("default")}")
        assertEquals(Pick("default", Skin(value, signature)), players.pick("warrior") { true })
    }

    @Test
    fun `a free slot takes the skin of free-slots, by the same rank`() {
        val players = catalog("ranks:\n  premium: group.premium\nlooks:\n  warrior:\n${skin("default")}\nfree-slots:\n  warrior:\n${skin("premium")}")
        assertEquals("premium", players.pick("warrior", freeSlot = true) { true }.rank)
        assertEquals(Pick("default", null), players.pick("warrior", freeSlot = true) { false })
    }

    @Test
    fun `a look no file gives has no skin`() {
        assertEquals(Pick("default", null), SkinCatalog.EMPTY.pick("warrior") { true })
        assertEquals(null, catalog("ranks: {}\n").skin("warrior", "default"))
    }

    @Test
    fun `a skin for a rank ranks does not list fails`() {
        val failure = assertFailsWith<IllegalStateException> { catalog("ranks:\n  premium: group.premium\nlooks:\n  warrior:\n${skin("vip")}") }
        assertContains(failure.message.orEmpty(), "[vip]")
        assertContains(failure.message.orEmpty(), "skins/a.yml")
    }

    @Test
    fun `definitions spread over files add up`() {
        val merged = catalog(
            "ranks:\n  premium: group.premium\n",
            "looks:\n  warrior:\n${skin("default")}${skin("premium")}\n",
            "looks:\n  merchant:\n${skin("default")}\n",
        )
        assertEquals(listOf(Rank("premium", "group.premium")), merged.ranks)
        assertEquals(setOf("warrior", "merchant"), merged.skinIds().keys)
        assertEquals(setOf("default", "premium"), merged.skinIds()["warrior"])
    }

    @Test
    fun `a look given in two files fails, naming both`() {
        val failure = assertFailsWith<IllegalStateException> { catalog("looks:\n  warrior:\n${skin("default")}", "looks:\n  warrior:\n${skin("default")}") }
        assertContains(failure.message.orEmpty(), "skins/a.yml")
        assertContains(failure.message.orEmpty(), "skins/b.yml")
    }

    @Test
    fun `a rank given in two files fails`() =
        assertContains(assertFailsWith<IllegalStateException> { catalog("ranks:\n  premium: group.premium\n", "ranks:\n  premium: group.other\n") }.message.orEmpty(), "premium")

    @Test
    fun `a rank of a look in one file may be listed in another`() {
        val merged = catalog("looks:\n  warrior:\n${skin("default")}${skin("premium")}", "ranks:\n  premium: group.premium\n")
        assertEquals("premium", merged.pick("warrior") { it == "group.premium" }.rank)
    }

    @Test
    fun `skin gives the rank's skin, else the default one, else nothing`() {
        val merged = catalog("looks:\n  warrior:\n${skin("default")}")
        assertEquals(Skin(value, signature), merged.skin("warrior", "premium"))
        assertEquals(null, merged.skin("mage", "default"))
    }

    private fun entry() = "{value: \"$value\", signature: \"$signature\"}"

    private fun failure(vararg files: String) = assertFailsWith<IllegalStateException> { catalog(*files) }.message.orEmpty()

    @Test
    fun `own groups give their skins by path, in the order of the file`() {
        val npcs = catalog("village:\n  smith: ${entry()}\n  guards:\n    captain: ${entry()}\n  empty: {}\nbandits:\n  chief: ${entry()}\n")
        assertEquals(listOf("village/smith", "village/guards/captain", "bandits/chief"), npcs.groups.keys.toList())
        assertEquals(listOf("village/guards/captain"), npcs.groupSkins("village/guards").keys.toList())
        assertEquals(setOf("village/smith", "village/guards/captain"), npcs.groupSkins("village").keys)
        assertEquals(emptySet(), npcs.groupSkins("vill").keys)
        assertEquals(emptySet(), npcs.looks.keys)
    }

    @Test
    fun `ranks, looks and free-slots are not groups`() {
        val players = catalog("ranks:\n  premium: group.premium\nlooks:\n  warrior:\n${skin("default")}free-slots:\n  warrior:\n${skin("premium")}")
        assertEquals(emptyMap(), players.groups)
        assertEquals(setOf("warrior"), players.looks.keys)
        assertEquals(setOf("warrior"), players.freeSlots.keys)
    }

    @Test
    fun `groups of the same name add up over files`() {
        val merged = catalog("village:\n  smith: ${entry()}\n", "village:\n  baker: ${entry()}\n")
        assertEquals(listOf("village/smith", "village/baker"), merged.groups.keys.toList())
    }

    @Test
    fun `a skin of a group given in two files fails, naming both`() {
        val message = failure("village:\n  smith: ${entry()}\n", "village:\n  smith: ${entry()}\n")
        assertContains(message, "village/smith")
        assertContains(message, "skins/a.yml")
        assertContains(message, "skins/b.yml")
    }

    @Test
    fun `a path that is a skin in one file and a group in another fails`() {
        val skinFirst = failure("village:\n  smith: ${entry()}\n", "village:\n  smith: {}\n")
        val groupFirst = failure("village:\n  smith: {}\n", "village:\n  smith: ${entry()}\n")
        for (message in listOf(skinFirst, groupFirst)) {
            assertContains(message, "village/smith")
            assertContains(message, "skins/a.yml")
            assertContains(message, "skins/b.yml")
        }
    }

    @Test
    fun `a broken group or skin fails naming the file and the place`() {
        val cases = mapOf(
            "version: 1\n" to "version",
            "village:\n  smith: text\n" to "village.smith",
            "village:\n  Smith: ${entry()}\n" to "village.Smith",
            "village:\n  smith: {value: \"$value\"}\n" to "village.smith",
            "village:\n  smith: {value: \"not base64!\", signature: \"$signature\"}\n" to "village.smith.value",
            "smith: ${entry()}\n" to "outside a group",
            "village:\n  smith:\n    value: \"$value\"\n    signature: \"$signature\"\n    more: {}\n" to "village.smith",
        )
        for ((yaml, place) in cases) {
            val message = failure(yaml)
            assertContains(message, "skins/a.yml")
            assertContains(message, place)
        }
    }

    @Test
    fun `each file gives the paths of its skins, which skinAt reads`() {
        val read = catalog(
            "ranks:\n  premium: group.premium\nlooks:\n  warrior:\n${skin("default")}${skin("premium")}free-slots:\n  warrior:\n${skin("default")}",
            "village:\n  guards:\n    captain: ${entry()}\n",
            "ranks: {}\n",
        )
        assertEquals(
            mapOf(
                "a" to listOf("looks/warrior/default", "looks/warrior/premium", "free-slots/warrior/default"),
                "b" to listOf("village/guards/captain"),
            ),
            read.files,
        )
        for (path in read.files.values.flatten()) assertEquals(Skin(value, signature), read.skinAt(path), path)
        for (path in listOf("looks/warrior", "looks/warrior/vip", "looks/mage/default", "village/guards", "")) {
            assertEquals(null, read.skinAt(path), path)
        }
    }
}

