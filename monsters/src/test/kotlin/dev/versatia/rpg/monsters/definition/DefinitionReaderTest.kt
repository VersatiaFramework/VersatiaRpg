package dev.versatia.rpg.monsters.definition

import dev.versatia.rpg.monsters.MonsterValue
import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import net.kyori.adventure.text.Component
import org.bukkit.entity.EntityType

/** Monster, pack and attack files read, and every mistake named at its place. */
class DefinitionReaderTest {
    private val kinds = mapOf("leap" to Kind(listOf("strength")) { it["strength"].double() })
    private val traitKinds = mapOf("sprint" to Kind(listOf("boost")) { it["boost"].double() })
    // Material needs a server to tell its items: a few plain items stand for them
    private val reader = DefinitionReader(
        kinds, { it == "wolf_fang" }, { it.startsWith("expowisko") },
        { require("<nope>" !in it) { "<nope> is no tag" }; Component.text(it) },
        { it in setOf("minecraft:bone", "minecraft:leather") },
        traitKinds,
    )

    private fun value(yaml: String) = MonsterValue(DefinitionFiles.parse(yaml.trimIndent()), "")

    private val attacks by lazy { mapOf("leap" to reader.readAttack("leap", value("{type: leap, cooldown-seconds: 5, strength: 1.5}"))) }

    private val traits by lazy { mapOf("sprint" to reader.readTrait("sprint", value("{type: sprint, cooldown-seconds: 3-6, chance: 0.3, boost: 0.4}"))) }

    private val wolfYaml = """
        name: "Spaczony wilk"
        entity: wolf
        aggro-range: 10
        attack-reach: 0.5
        regeneration: 0.1
        rewards: { exp: 4-7, money: 1-3 }
        drops:
          chance: 0.25
          items:
            wolf_fang: 0.7
            minecraft:bone: { weight: 0.5, amount: 1-2 }
        attacks: [leap]
        traits: [sprint]
        levels:
          1: { health: 20, damage: 3 }
          2: { health: 26, damage: 4, defense: 1, rewards: { exp: 6-9 } }
    """

    private fun monster(yaml: String = wolfYaml) = reader.readMonster("corrupted_wolf", value(yaml), attacks, traits)

    private fun failure(block: () -> Unit) = assertFailsWith<ConfigurationValueException> { block() }.message.orEmpty()

    @Test
    fun `a monster file`() {
        val wolf = monster()
        assertEquals(EntityType.WOLF, wolf.entity)
        assertEquals(Behavior.AGGRESSIVE, wolf.behavior)
        assertEquals(10.0, wolf.aggroRange)
        assertNull(wolf.attackCooldownTicks)
        assertEquals(0.5, wolf.attackReach)
        assertNull(monster(wolfYaml.replace("attack-reach: 0.5", "")).attackReach)
        assertEquals(0.1, wolf.regeneration)
        assertNull(monster(wolfYaml.replace("regeneration: 0.1", "")).regeneration)
        assertEquals(0.0, monster(wolfYaml.replace("regeneration: 0.1", "regeneration: 0")).regeneration)
        assertEquals(Rewards(DecimalRange(4.0, 7.0), 1..3), wolf.rewardsAt(1))
        assertEquals(Rewards(DecimalRange(6.0, 9.0), 0..0), wolf.rewardsAt(2))
        assertEquals(DecimalRange(0.2, 0.35), monster(wolfYaml.replace("exp: 4-7", "exp: 0.2-0.35")).rewardsAt(1).exp)
        assertEquals(MonsterLevel(20.0, DecimalRange(3.0, 3.0), 0.0, null), wolf.levels[1])
        assertEquals(listOf(DropEntry("wolf_fang", 0.7, 1..1), DropEntry("minecraft:bone", 0.5, 1..2)), wolf.drops.entries)
        assertEquals(0.25, wolf.drops.chance)
        assertEquals(listOf("leap"), wolf.attacks)
        assertEquals(listOf("sprint"), wolf.traits)
        assertEquals(emptyList(), monster(wolfYaml.replace("traits: [sprint]", "")).traits)
    }

    @Test
    fun `a trait file`() {
        val sprint = traits.getValue("sprint")
        assertEquals(DecimalRange(3.0, 6.0), sprint.cooldown)
        assertEquals(0.3, sprint.chance)
        assertEquals(0.4, sprint.value)
        assertEquals(DecimalRange(10.0, 10.0), reader.readTrait("x", value("{type: sprint, boost: 1}")).cooldown)
        assertEquals(DecimalRange(0.5, 0.5), reader.readTrait("x", value("{type: sprint, boost: 1, cooldown-seconds: 0.5}")).cooldown)
        assertContains(failure { reader.readTrait("x", value("{type: sprint, boost: 1, cooldown-seconds: 6-3}")) }, "whose first number is greater")
        assertContains(failure { reader.readTrait("x", value("{type: dodge}")) }, "\"dodge\", which is no kind of trait; the kinds are: sprint")
        assertContains(failure { reader.readTrait("x", value("{type: sprint, boost: 1, range: 3}")) }, "\"range\" is not a key")
        assertContains(failure { reader.readTrait("x", value("{type: sprint, boost: 1, chance: 1.5}")) }, "is not from 0 to 1")
        assertContains(failure { reader.readTrait("x", value("{type: leap, strength: 1}")) }, "no kind of trait")
    }

    @Test
    fun `an attack file`() {
        val leap = attacks.getValue("leap")
        assertEquals(DecimalRange(5.0, 5.0), leap.cooldown)
        assertEquals(1.0, leap.chance)
        assertEquals(1.5, leap.value)
        assertContains(failure { reader.readAttack("x", value("{type: bite}")) }, "\"bite\", which is no kind of special attack; the kinds are: leap")
        assertContains(failure { reader.readAttack("x", value("{type: leap, strength: 1, power: 2}")) }, "\"power\" is not a key")
    }

    @Test
    fun `mistakes of a monster file`() {
        assertContains(failure { monster(wolfYaml.replace("entity: wolf", "entity: dragon_egg")) }, "names no kind of entity")
        assertContains(failure { monster(wolfYaml.replace("entity: wolf", "entity: armor_stand")) }, "no creature that can be spawned")
        assertContains(failure { monster(wolfYaml.replace("wolf_fang", "dragon_tooth")) }, "\"dragon_tooth\", which names no item")
        assertContains(failure { monster(wolfYaml.replace("minecraft:bone", "minecraft:no_such_thing")) }, "names no item")
        assertContains(failure { monster(wolfYaml.replace("exp: 4-7", "exp: 7-4")) }, "whose first number is greater")
        assertContains(failure { monster(wolfYaml.replace("chance: 0.25", "chance: 2")) }, "is not from 0 to 1")
        assertContains(failure { monster(wolfYaml.replace("attack-reach: 0.5", "attack-reach: 0")) }, "is not more than 0")
        assertContains(failure { monster(wolfYaml.replace("regeneration: 0.1", "regeneration: 5")) }, "is not from 0 to 1, a part")
        assertContains(failure { monster(wolfYaml.replace("[leap]", "[bite]")) }, "names no file of attacks/")
        assertContains(failure { monster(wolfYaml.replace("[sprint]", "[dodge]")) }, "\"dodge\", which names no file of traits/")
        assertContains(failure { monster(wolfYaml.replace("1: { health: 20", "0: { health: 20")) }, "no level")
        assertContains(failure { monster(wolfYaml.replace("health: 20, ", "")) }, "Value at \"levels.1.health\" is missing")
        assertContains(failure { monster(wolfYaml.replace("entity: wolf", "entity: wolf\n        colour: grey")) }, "\"colour\" is not a key of the file")
        assertContains(failure { monster(wolfYaml.replace("Spaczony wilk", "<nope>")) }, "cannot be read: <nope> is no tag")
    }

    @Test
    fun `the damage of a blow`() {
        assertEquals(DecimalRange(2.0, 4.5), monster(wolfYaml.replace("damage: 4", "damage: 2-4.5")).levels[2]?.damage)
        assertEquals(DecimalRange(0.0, 0.0), monster(wolfYaml.replace("damage: 3", "defense: 0")).levels[1]?.damage)
        assertEquals(3.25, DecimalRange(2.0, 4.5).average)
        assertEquals(3.0, DecimalRange(3.0, 3.0).roll())
        assertContains(failure { monster(wolfYaml.replace("damage: 4", "damage: 6-4")) }, "whose first number is greater")
        assertContains(failure { monster(wolfYaml.replace("damage: 4", "damage: -1")) }, "goes below 0")
        assertContains(failure { monster(wolfYaml.replace("damage: 4", "damage: strong")) }, "neither a number nor a range")
    }

    @Test
    fun `a pack file`() {
        val monsters = mapOf("corrupted_wolf" to monster())
        val pack = reader.readPack(
            "corrupted_wolves",
            value(
                """
                members:
                  - { monster: corrupted_wolf, count: 2-3, level: 1-2 }
                respawn-seconds: 60
                max-per-region: 2
                regions:
                  expowisko-1-4lvl: {}
                  expowisko-cave: { y: 20-40 }
                """,
            ),
            monsters,
        )
        assertEquals(listOf(PackMember("corrupted_wolf", 2..3, 1..2)), pack.members)
        assertEquals(60, pack.respawnSeconds)
        assertEquals(2, pack.maxPerRegion)
        assertEquals(null, reader.readPack("p", value("{members: [{monster: corrupted_wolf, level: 1}], regions: {expowisko-1: {}}}"), monsters).maxPerRegion)
        assertContains(failure { reader.readPack("p", value("{members: [{monster: corrupted_wolf, level: 1}], max-per-region: 0, regions: {expowisko-1: {}}}"), monsters) }, "is less than 1")
        assertEquals(PackPlace("expowisko-1-4lvl", null), pack.places["expowisko-1-4lvl"])
        assertEquals(PackPlace("expowisko-cave", 20..40), pack.places["expowisko-cave"])
        val definitions = Definitions(monsters, attacks, mapOf(pack.id to pack))
        assertEquals(listOf(pack), definitions.regions["expowisko-cave"])

        assertContains(failure { reader.readPack("p", value("{members: [{monster: corrupted_wolf, level: 1-3}], regions: {expowisko-1: {}}}"), monsters) }, "holds level 3, which corrupted_wolf lacks")
        assertContains(failure { reader.readPack("p", value("{members: [{monster: wolf, level: 1}], regions: {expowisko-1: {}}}"), monsters) }, "names no file of monsters/")
        assertContains(failure { reader.readPack("p", value("{members: [{monster: corrupted_wolf, level: 1}], regions: {spawn: {}}}"), monsters) }, "\"spawn\", which is no region")
        assertContains(failure { reader.readPack("p", value("{members: [{monster: corrupted_wolf, level: 1}], regions: {}}"), monsters) }, "names no region")
    }

    @Test
    fun `ranges`() {
        assertEquals(4..7, Ranges.read(value("{r: 4-7}")["r"], 0))
        assertEquals(3..3, Ranges.read(value("{r: 3}")["r"], 0))
        assertEquals(-40..-20, Ranges.read(value("{r: \"-40--20\"}")["r"], Int.MIN_VALUE))
        assertContains(failure { Ranges.read(value("{r: 0}")["r"], 1) }, "goes below 1")
        assertContains(failure { Ranges.read(value("{r: some}")["r"], 1) }, "neither a whole number nor a range")
    }
}
