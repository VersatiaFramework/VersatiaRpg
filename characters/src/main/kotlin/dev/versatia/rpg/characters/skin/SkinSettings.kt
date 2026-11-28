package dev.versatia.rpg.characters.skin

import dev.versatia.Phase
import dev.versatia.config.SectionMapper
import dev.versatia.config.Value
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.characters.config.ClassIds
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getConfigurationSectionOrThrow
import dev.versatia.util.config.getStringOrThrow
import dev.versatia.util.config.pathOf
import java.util.Base64
import org.bukkit.configuration.ConfigurationSection

/** A skin as mineskin.org gives it: the texture [value] and Mojang's [signature] of it, both Base64. */
internal data class Skin(val value: String, val signature: String)

/** A rank a skin may depend on, [id] as skins.yml names it, held by the players given [permission]. */
internal data class Rank(val id: String, val permission: String)

/** The skin a look has for [rank], null when it has none for it nor for the default rank. */
internal data class Pick(val rank: String, val skin: Skin?)

/**
 * skins.yml of the data folder, read at start and at every reload: the ranks, each look's skin per rank, and the skin
 * per rank of a look's free slot on the selection screen. See docs/characters.md.
 */
@LocalBean
internal class SkinSettings {
    @Value("ranks", file = FILE, mapper = RanksMapper::class)
    var ranks = emptyList<Rank>()

    @Value("looks", file = FILE, mapper = LooksMapper::class)
    var looks = emptyMap<String, Map<String, Skin>>()

    @Value("free-slots", file = FILE, mapper = LooksMapper::class)
    var freeSlots: Map<String, Map<String, Skin>>? = null

    /**
     * The skin [look] has for the first rank whose permission is [given], else for the default rank: of a character, or
     * of a free slot when [freeSlot].
     */
    fun pick(look: String, freeSlot: Boolean = false, given: (permission: String) -> Boolean): Pick {
        val rank = ranks.firstOrNull { given(it.permission) }?.id ?: DEFAULT_RANK
        val skins = (if (freeSlot) freeSlots.orEmpty() else looks)[look].orEmpty()
        return skins[rank]?.let { Pick(rank, it) } ?: Pick(DEFAULT_RANK, skins[DEFAULT_RANK])
    }

    /** A skin for a rank `ranks` does not list is a mistake, most likely a typo: it fails the start or the reload. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun checkRanks() {
        val known = ranks.map { it.id }.toSet() + DEFAULT_RANK
        for ((look, skins) in looks + freeSlots.orEmpty().mapKeys { "${it.key} (free slot)" }) {
            val unknown = skins.keys - known
            check(unknown.isEmpty()) {
                "$FILE has skins of the look $look for the ranks $unknown, which ranks does not list (ranks: ${known.joinToString()}); add them to ranks or rename them"
            }
        }
    }

    companion object {
        const val FILE = "skins.yml"

        /** The look of a player who plays no character. */
        const val NO_CHARACTER = "none"

        /** The rank of a player given none of `ranks`. */
        const val DEFAULT_RANK = "default"
    }
}

/** `ranks`: an id per rank, each with its permission, in the order they are tried. */
internal object RanksMapper : SectionMapper<List<Rank>>() {
    override fun map(section: ConfigurationSection) = section.getKeys(false).map { id ->
        val path = section.pathOf(id)
        if (!ClassIds.ID.matches(id)) throw ConfigurationValueException("Value at \"$path\" is under $id; a rank id is 1 to 64 lower-case letters, digits, _ or -")
        if (id == SkinSettings.DEFAULT_RANK) {
            throw ConfigurationValueException("Value at \"$path\" names the rank default, the rank of players given none of ranks; give the rank another id")
        }
        val permission = section.getStringOrThrow(id)
        if (permission.isBlank()) throw ConfigurationValueException("Value at \"$path\" is empty; give the permission players of the rank $id hold")
        Rank(id, permission)
    }
}

/** `looks`: per look, a skin per rank, each a `value` and a `signature`. */
internal object LooksMapper : SectionMapper<Map<String, Map<String, Skin>>>() {
    override fun map(section: ConfigurationSection) = section.getKeys(false).associateWith { look ->
        if (!ClassIds.ID.matches(look)) {
            throw ConfigurationValueException("Value at \"${section.pathOf(look)}\" is under $look; a look is named like a class, 1 to 64 lower-case letters, digits, _ or -")
        }
        val skins = section.getConfigurationSectionOrThrow(look)
        skins.getKeys(false).associateWith { rank -> skinOf(skins.getConfigurationSectionOrThrow(rank)) }
    }

    private fun skinOf(section: ConfigurationSection) = Skin(base64(section, "value"), base64(section, "signature"))

    private fun base64(section: ConfigurationSection, key: String): String {
        val text = section.getStringOrThrow(key).trim()
        val bytes = runCatching { Base64.getDecoder().decode(text) }.getOrNull()
        if (bytes == null || bytes.isEmpty()) {
            throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" is not Base64; copy the texture $key of the skin from mineskin.org whole")
        }
        return text
    }
}
