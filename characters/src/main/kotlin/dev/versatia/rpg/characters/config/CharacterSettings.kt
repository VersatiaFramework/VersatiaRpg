package dev.versatia.rpg.characters.config

import dev.versatia.config.Value
import dev.versatia.config.ValueMapper
import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.skin.SkinSettings
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getStringListOrThrow
import dev.versatia.util.config.pathOf
import org.bukkit.configuration.ConfigurationSection

/** `config.yml` of the data folder, read at start and at every reload; the start of new characters is in [StartSettings]. See docs/characters.md. */
@LocalBean
internal class CharacterSettings {
    /** How many character slots each player has, 1 to [MAX_SLOTS]; a slot holds a character from the first time it is played. */
    @Value("slots", mapper = SlotCount::class)
    var slots = 4

    /** The classes a character may be given, in the order players see them: none of them is chosen when a character is created. */
    @Value("classes", mapper = ClassIds::class)
    var classes = listOf("warrior")

    /** The look of the skins folder a character wears while it has no class, and a free slot's mannequin in the lobby. */
    @Value("unclassed-look", mapper = LookId::class)
    var unclassedLook = "novice"

    /** Whether a player who left playing a character plays it on when they join; false puts it away and sends them to the lobby. */
    @Value("resume-last-character")
    var resumeLastCharacter = true
}

/** `slots`: a whole number from 1 to [MAX_SLOTS]. */
internal object SlotCount : ValueMapper<Int> {
    override fun map(section: ConfigurationSection, key: String): Int {
        val count = section.getInt(key)
        if (count !in 1..MAX_SLOTS) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" is $count; a player has 1 to $MAX_SLOTS character slots")
        return count
    }
}

/** `unclassed-look`: the id of a look, made like a class id and not `none`, the look of no character. */
internal object LookId : ValueMapper<String> {
    override fun map(section: ConfigurationSection, key: String): String {
        val id = section.getString(key).orEmpty()
        if (!ClassIds.ID.matches(id) || id == SkinSettings.NO_CHARACTER) {
            throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" holds \"$id\"; a look is 1 to 64 lower-case letters, digits, _ or -, and not none")
        }
        return id
    }
}

internal const val MAX_SLOTS = 99

/** `classes`: at least one id, each made of lower-case letters, digits, `_` and `-`, none twice and none `none`. */
internal object ClassIds : ValueMapper<List<String>> {
    /** A class id, and the id of a look or a rank of the skins folder. */
    val ID = Regex("[a-z0-9_-]{1,64}")

    override fun map(section: ConfigurationSection, key: String): List<String> {
        val ids = section.getStringListOrThrow(key)
        val path = section.pathOf(key)
        if (ids.isEmpty()) throw ConfigurationValueException("Value at \"$path\" names no class; list at least one, such as [warrior]")
        ids.firstOrNull { !ID.matches(it) }?.let {
            throw ConfigurationValueException("Value at \"$path\" holds \"$it\"; a class id is 1 to 64 lower-case letters, digits, _ or -")
        }
        if (SkinSettings.NO_CHARACTER in ids) {
            throw ConfigurationValueException("Value at \"$path\" holds none, the look of the skins folder for a player who plays no character; give the class another id")
        }
        ids.groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.let {
            throw ConfigurationValueException("Value at \"$path\" names the class ${it.key} twice")
        }
        return ids
    }
}
