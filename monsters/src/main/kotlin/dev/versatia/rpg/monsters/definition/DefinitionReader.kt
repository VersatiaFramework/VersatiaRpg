package dev.versatia.rpg.monsters.definition

import dev.versatia.rpg.monsters.MonsterValue
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.entity.EntityType
import org.bukkit.entity.Mob

/** What a kind of special attack or of trait reads of its files: the keys it takes and how it reads them. */
internal class Kind(val keys: List<String>, val read: (MonsterValue) -> Any)

/**
 * Reads the files of VersatiaRpg-Monsters, one at a time, checking what each names against what was read before it:
 * the attacks and the traits first, then the monsters naming them, then the packs naming monsters. [itemExists] tells whether a type of
 * VersatiaRpg-Items exists, [regionExists] whether a region of VersatiaRegions does (null without VersatiaRegions, when
 * regions are not checked), [name] reads a monster's name, failing on a mistake, and [materialIsItem] tells whether a
 * plain item, `minecraft:bone`, exists.
 */
internal class DefinitionReader(
    private val kinds: Map<String, Kind>,
    private val itemExists: (String) -> Boolean,
    private val regionExists: ((String) -> Boolean)?,
    private val name: (String) -> Component,
    private val materialIsItem: (String) -> Boolean = { id -> Material.matchMaterial(id)?.let { it.isItem && !it.isAir } == true },
    private val traitKinds: Map<String, Kind> = emptyMap(),
) {
    fun readAttack(id: String, value: MonsterValue): AttackDefinition {
        val (kindName, kind) = kind(value, kinds, "special attack")
        value.only(ATTACK_KEYS + kind.keys)
        return AttackDefinition(id, kindName, cooldown(value), chance(value[CHANCE]) ?: 1.0, positive(value[RANGE]) ?: 3.0, kind.read(value))
    }

    fun readTrait(id: String, value: MonsterValue): TraitDefinition {
        val (kindName, kind) = kind(value, traitKinds, "trait")
        value.only(TRAIT_KEYS + kind.keys)
        return TraitDefinition(id, kindName, cooldown(value), chance(value[CHANCE]) ?: 1.0, kind.read(value))
    }

    private fun kind(value: MonsterValue, kinds: Map<String, Kind>, what: String): Pair<String, Kind> {
        val type = value[TYPE]
        val name = type.string()
        val kind = kinds[name] ?: type.fail(
            "is \"$name\", which is no kind of $what; " + if (kinds.isEmpty()) "no plugin has added any" else "the kinds are: ${kinds.keys.joinToString()}",
        )
        return name to kind
    }

    /** Seconds: a number, or a range such as `3-6` drawn anew each time; 10 without it. */
    private fun cooldown(value: MonsterValue) = optional(value[COOLDOWN])?.let(Ranges::readDecimal) ?: DEFAULT_COOLDOWN

    fun readMonster(id: String, value: MonsterValue, attacks: Map<String, AttackDefinition>, traits: Map<String, TraitDefinition> = emptyMap()): MonsterType {
        value.only(MONSTER_KEYS)
        val nameValue = value["name"]
        val name = try {
            name(nameValue.string())
        } catch (e: RuntimeException) {
            nameValue.fail("cannot be read: ${e.message}")
        }
        val entityValue = value["entity"]
        val entityName = entityValue.string()
        val entity = EntityType.entries.firstOrNull { it != EntityType.UNKNOWN && it.name.equals(entityName.removePrefix("minecraft:"), ignoreCase = true) }
            ?: entityValue.fail("is \"$entityName\", which names no kind of entity")
        val entityClass = entity.entityClass
        if (entityClass == null || !Mob::class.java.isAssignableFrom(entityClass) || !entity.isSpawnable) {
            entityValue.fail("is \"$entityName\", which is no creature that can be spawned")
        }
        val behaviorValue = value["behavior"]
        val behavior = optional(behaviorValue)?.string()?.let { text -> Behavior.entries.firstOrNull { it.name.equals(text, ignoreCase = true) } ?: behaviorValue.fail("is \"$text\", neither aggressive nor neutral") }
        val attackList = optional(value["attacks"])?.list().orEmpty().map { item ->
            item.string().also { if (it !in attacks) item.fail("is \"$it\", which names no file of attacks/") }
        }
        val traitList = optional(value["traits"])?.list().orEmpty().map { item ->
            item.string().also { if (it !in traits) item.fail("is \"$it\", which names no file of traits/") }
        }
        val levelsValue = value["levels"]
        if (levelsValue.keys.isEmpty()) levelsValue.fail("names no level")
        val levels = levelsValue.keys.associate { key ->
            val level = key.toIntOrNull()?.takeIf { it >= 1 } ?: levelsValue[key].fail("is under \"$key\", which is no level: a level is a whole number from 1")
            level to readLevel(levelsValue[key])
        }
        val cooldownValue = value["attack-cooldown-ticks"]
        val regenerationValue = value["regeneration"]
        return MonsterType(
            id, name, entity, behavior ?: Behavior.AGGRESSIVE, positive(value["aggro-range"]), positive(value["speed"]) ?: 1.0,
            optional(cooldownValue)?.int()?.also { if (it < 1) cooldownValue.fail("is less than 1") },
            positive(value["attack-reach"]),
            optional(regenerationValue)?.double()?.also { if (it < 0.0 || it > 1.0) regenerationValue.fail("is not from 0 to 1, a part of the monster's maximum health") },
            optional(value["rewards"])?.let(::readRewards) ?: Rewards.NONE,
            optional(value["drops"])?.let(::readDrops) ?: DropTable.NONE,
            attackList, levels.toSortedMap(), traitList,
        )
    }

    fun readPack(id: String, value: MonsterValue, monsters: Map<String, MonsterType>): PackType {
        value.only(PACK_KEYS)
        val membersValue = value["members"]
        val members = membersValue.list().map { member ->
            member.only(MEMBER_KEYS)
            val monsterValue = member["monster"]
            val monster = monsters[monsterValue.string()] ?: monsterValue.fail("is \"${monsterValue.string()}\", which names no file of monsters/")
            val levelValue = member["level"]
            val level = Ranges.read(levelValue, min = 1)
            level.firstOrNull { it !in monster.levels }?.let { levelValue.fail("holds level $it, which ${monster.id} lacks; its levels: ${monster.levels.keys.joinToString()}") }
            PackMember(monster.id, optional(member["count"])?.let { Ranges.read(it, min = 1) } ?: 1..1, level)
        }
        if (members.isEmpty()) membersValue.fail("names no monster")
        val regionsValue = value["regions"]
        if (regionsValue.keys.isEmpty()) regionsValue.fail("names no region")
        val places = regionsValue.keys.associateWith { region ->
            val place = regionsValue[region]
            if (regionExists != null && !regionExists(region)) place.fail("is under \"$region\", which is no region of VersatiaRegions")
            if (place.isAbsent) return@associateWith PackPlace(region, null)
            place.only(PLACE_KEYS)
            PackPlace(region, optional(place["y"])?.let { Ranges.read(it, min = Int.MIN_VALUE) })
        }
        val respawn = value["respawn-seconds"]
        val maxValue = value["max-per-region"]
        return PackType(
            id, members, optional(respawn)?.int()?.also { if (it < 0) respawn.fail("is less than 0") },
            positive(value["weight"]) ?: 1.0, places,
            optional(maxValue)?.int()?.also { if (it < 1) maxValue.fail("is less than 1") },
        )
    }

    private fun readLevel(value: MonsterValue): MonsterLevel {
        value.only(LEVEL_KEYS)
        return MonsterLevel(
            positive(value["health"]) ?: value["health"].fail("is missing"),
            optional(value["damage"])?.let(Ranges::readDecimal) ?: DecimalRange.NONE,
            notNegative(value["defense"]) ?: 0.0,
            optional(value["rewards"])?.let(::readRewards),
        )
    }

    private fun readRewards(value: MonsterValue): Rewards {
        value.only(REWARD_KEYS)
        return Rewards(optional(value["exp"])?.let(Ranges::readDecimal) ?: DecimalRange.NONE, optional(value["money"])?.let { Ranges.read(it, min = 0) } ?: 0..0)
    }

    private fun readDrops(value: MonsterValue): DropTable {
        value.only(DROP_KEYS)
        val items = value["items"]
        val entries = if (items.isAbsent) emptyList() else items.keys.map { item ->
            val line = items[item]
            checkItem(item, line)
            if (line.isMap) {
                line.only(ENTRY_KEYS)
                DropEntry(item, positive(line["weight"]) ?: line["weight"].fail("is missing"), optional(line["amount"])?.let { Ranges.read(it, min = 1) } ?: 1..1)
            } else {
                DropEntry(item, positive(line) ?: line.fail("is missing"), 1..1)
            }
        }
        return DropTable(chance(value["chance"]) ?: 1.0, entries)
    }

    private fun checkItem(item: String, value: MonsterValue) {
        if (item.startsWith("minecraft:")) {
            if (!materialIsItem(item)) value.fail("is under \"$item\", which names no item")
        } else if (!itemExists(item)) {
            value.fail("is under \"$item\", which names no item: write a plain one as minecraft:bone, or a type of VersatiaRpg-Items")
        }
    }

    private fun optional(value: MonsterValue) = value.takeUnless { it.isAbsent }

    private fun positive(value: MonsterValue) = optional(value)?.double()?.also { if (it <= 0) value.fail("is not more than 0") }

    private fun notNegative(value: MonsterValue) = optional(value)?.double()?.also { if (it < 0) value.fail("is less than 0") }

    private fun chance(value: MonsterValue) = optional(value)?.double()?.also { if (it < 0 || it > 1) value.fail("is not from 0 to 1") }

    companion object {
        const val TYPE = "type"
        const val COOLDOWN = "cooldown-seconds"
        const val CHANCE = "chance"
        const val RANGE = "range"
        val ATTACK_KEYS = listOf(TYPE, COOLDOWN, CHANCE, RANGE)
        val TRAIT_KEYS = listOf(TYPE, COOLDOWN, CHANCE)
        val DEFAULT_COOLDOWN = DecimalRange(10.0, 10.0)
        val MONSTER_KEYS = listOf(
            "name", "entity", "behavior", "aggro-range", "speed", "attack-cooldown-ticks", "attack-reach", "regeneration", "rewards", "drops", "attacks",
            "traits", "levels",
        )
        val LEVEL_KEYS = listOf("health", "damage", "defense", "rewards")
        val REWARD_KEYS = listOf("exp", "money")
        val DROP_KEYS = listOf("chance", "items")
        val ENTRY_KEYS = listOf("weight", "amount")
        val PACK_KEYS = listOf("members", "regions", "respawn-seconds", "weight", "max-per-region")
        val MEMBER_KEYS = listOf("monster", "count", "level")
        val PLACE_KEYS = listOf("y")
    }
}

/** A range of whole numbers, written `4-7` or as one number. */
internal object Ranges {
    private val RANGE = Regex("""\s*(-?\d+)\s*-\s*(-?\d+)\s*""")
    private val DECIMAL_RANGE = Regex("""\s*(\d+(?:\.\d+)?)\s*-\s*(\d+(?:\.\d+)?)\s*""")

    /** A number, or a range such as `2-4.5`, neither below 0: the damage of a blow, the experience of a kill. */
    fun readDecimal(value: MonsterValue): DecimalRange {
        val text = value.string()
        val number = text.toDoubleOrNull()
        val range = if (number != null) {
            DecimalRange(number, number)
        } else {
            DECIMAL_RANGE.matchEntire(text)?.destructured?.let { (from, to) -> DecimalRange(from.toDouble(), to.toDouble()) }
                ?: value.fail("is \"$text\", neither a number nor a range such as 2-4.5")
        }
        if (range.min < 0.0 || !range.max.isFinite()) value.fail("is \"$text\", which goes below 0")
        if (range.min > range.max) value.fail("is \"$text\", whose first number is greater than its second")
        return range
    }

    fun read(value: MonsterValue, min: Int): IntRange {
        val text = value.string()
        val range = text.toIntOrNull()?.let { it..it } ?: RANGE.matchEntire(text)?.let { match ->
            val (from, to) = match.destructured
            (from.toIntOrNull() ?: value.fail("is \"$text\", whose numbers are too large"))..(to.toIntOrNull() ?: value.fail("is \"$text\", whose numbers are too large"))
        } ?: value.fail("is \"$text\", neither a whole number nor a range such as 4-7")
        if (range.isEmpty()) value.fail("is \"$text\", whose first number is greater than its second")
        if (range.first < min) value.fail("is \"$text\", which goes below $min")
        return range
    }
}
