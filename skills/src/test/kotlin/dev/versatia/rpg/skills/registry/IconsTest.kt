package dev.versatia.rpg.skills.registry

import dev.versatia.util.config.ConfigurationValueException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.configuration.file.YamlConfiguration
import org.mockbukkit.mockbukkit.MockBukkit

/** The icon of a skill as its own file or the config.yml of its plugin writes it, every mistake reported with its place. */
class IconsTest {
    @BeforeTest
    fun mockServer() {
        MockBukkit.mock()
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun config(yaml: String) = YamlConfiguration().apply { loadFromString(yaml) }

    private fun failure(yaml: String, id: String = "whirlwind") = assertFailsWith<ConfigurationValueException> { Icons.lookOf(config(yaml), id) }.message.orEmpty()

    @Test
    fun `a skill's icon has a material and may have models for ready and cooling down`() {
        val look = Icons.lookOf(config("skills: {whirlwind: {material: iron_axe, model: 'rpg:skills/whirlwind', cooldown-model: 'rpg:skills/whirlwind_off'}}"), "whirlwind")
        assertEquals(Material.IRON_AXE, look.icon.material)
        assertEquals(NamespacedKey.fromString("rpg:skills/whirlwind"), look.icon.model)
        assertEquals(NamespacedKey.fromString("rpg:skills/whirlwind_off"), look.cooldownModel)
        val red = Icons.ownLookOf(config("material: iron_axe\nunusable-model: 'rpg:skills/whirlwind_unusable'"), "whirlwind")
        assertEquals(NamespacedKey.fromString("rpg:skills/whirlwind_unusable"), red.unusableModel)
        val poor = Icons.ownLookOf(config("material: iron_axe\nunaffordable-model: 'rpg:skills/whirlwind_unaffordable'"), "whirlwind")
        assertEquals(NamespacedKey.fromString("rpg:skills/whirlwind_unaffordable"), poor.unaffordableModel)
        val plain = Icons.lookOf(config("skills: {whirlwind: {material: blaze_powder}}"), "whirlwind")
        assertNull(plain.unusableModel)
        assertNull(plain.unaffordableModel)
        assertNull(plain.icon.model)
        assertNull(plain.cooldownModel)
    }

    @Test
    fun `a skill's own file holds its icon at the top, and a mistake in it names the file`() {
        val look = Icons.ownLookOf(config("material: iron_axe\ncooldown-model: 'rpg:skills/whirlwind_off'\ndamage: 4.0"), "whirlwind")
        assertEquals(Material.IRON_AXE, look.icon.material)
        assertEquals(NamespacedKey.fromString("rpg:skills/whirlwind_off"), look.cooldownModel)
        assertEquals(
            "The skill \"whirlwind\" could not be read from skills/whirlwind.yml: Value at \"material\" is \"iron_axx\", " +
                "which is no item; write the id of a Minecraft item, such as blaze_powder",
            assertFailsWith<ConfigurationValueException> { Icons.ownLookOf(config("material: iron_axx"), "whirlwind") }.message,
        )
    }

    @Test
    fun `a skill's file may say where it is used, else the server's config yml does`() {
        val own = Icons.ownLookOf(config("material: goat_horn\nuse-in-air: true\nuse-underwater: false"), "roar")
        assertEquals(true, own.places.inAir)
        assertEquals(false, own.places.underwater)
        val plain = Icons.ownLookOf(config("material: goat_horn"), "roar")
        assertNull(plain.places.inAir)
        assertNull(plain.places.underwater)
        assertEquals(
            "The skill \"roar\" could not be read from skills/roar.yml: Value at \"use-in-air\" is not a boolean: \"often\"",
            assertFailsWith<ConfigurationValueException> { Icons.ownLookOf(config("material: goat_horn\nuse-in-air: often"), "roar") }.message,
        )
    }

    @Test
    fun `a skill's own file comes before config yml, which is read only for the skills without one`() {
        val data = createTempDirectory("icons").toFile()
        data.resolve("skills").mkdirs()
        data.resolve("skills/whirlwind.yml").writeText("material: iron_axe\n")
        data.resolve("config.yml").writeText("skills: {whirlwind: {material: stick}, dash: {material: feather}}\n")
        val looks = Icons.looksOf(data, listOf("whirlwind", "dash"))
        assertEquals(Material.IRON_AXE, looks.getValue("whirlwind").icon.material)
        assertEquals(Material.FEATHER, looks.getValue("dash").icon.material)
        data.resolve("config.yml").delete()
        assertEquals(Material.IRON_AXE, Icons.looksOf(data, listOf("whirlwind")).getValue("whirlwind").icon.material)
        data.deleteRecursively()
    }

    @Test
    fun `a missing icon, a material that is no item and a malformed model say where`() {
        assertEquals(
            "config.yml has no section \"skills.dash\" for the icon of the skill, nor is there a file skills/dash.yml; add one such as " +
                "skills: { dash: { material: blaze_powder } }, or ship skills/dash.yml with material: blaze_powder",
            failure("skills: {whirlwind: {material: iron_axe}}", "dash"),
        )
        assertEquals(
            "Value at \"skills.whirlwind.material\" is \"iron_axx\", which is no item; write the id of a Minecraft item, such as blaze_powder",
            failure("skills: {whirlwind: {material: iron_axx}}"),
        )
        assertEquals(
            "Value at \"skills.whirlwind.model\" is \"Bad Model\", which is not a model id; a model id is namespace:path, such as rpg:skills/whirlwind",
            failure("skills: {whirlwind: {material: iron_axe, model: Bad Model}}"),
        )
    }
}
