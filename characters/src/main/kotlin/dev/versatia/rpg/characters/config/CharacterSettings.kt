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
    @Value("classes", mapper = ClassIds::class)
    var classes = listOf("warrior")

    /** Whether a player who left playing a character plays it on when they join; false puts it away and sends them to the lobby. */
    @Value("resume-last-character")
    var resumeLastCharacter = true
}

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
            throw ConfigurationValueException("Value at \"$path\" names the class ${it.key} twice; each class has one slot")
        }
        return ids
    }
}
