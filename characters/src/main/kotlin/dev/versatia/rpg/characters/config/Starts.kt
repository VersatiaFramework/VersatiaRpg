package dev.versatia.rpg.characters.config

import dev.versatia.config.SectionMapper
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getConfigurationSectionOrThrow
import dev.versatia.util.config.getItemStackOrThrow
import dev.versatia.util.config.getLocationOrThrow
import dev.versatia.util.config.pathOf
import org.bukkit.Location
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect

/**
 * What a new character starts with, as starts.yml writes it for every class or for one class: a part that is null is
 * not set there, so the next level gives it (the class's, then every class's, then vanilla's).
 */
internal data class Start(
    val location: Location? = null,
    /** The slots of the player's inventory, as `PlayerInventory.contents` numbers them: 0-35, armour 36-39, off hand 40. */
    val inventory: Map<Int, ItemStack>? = null,
    val effects: List<PotionEffect>? = null,
) {
    fun without(part: StartPart) = when (part) {
        StartPart.LOCATION -> copy(location = null)
        StartPart.INVENTORY -> copy(inventory = null)
        StartPart.EFFECTS -> copy(effects = null)
    }

    val isEmpty get() = location == null && inventory == null && effects == null
}

/** The parts of a start, each set and cleared on its own; [id] is its key in starts.yml and in `/characters start`. */
internal enum class StartPart(val id: String) {
    LOCATION("location"),
    INVENTORY("inventory"),
    EFFECTS("effects"),
}

/** The start a new character of one class gets, every part given. */
internal data class ResolvedStart(val location: Location, val inventory: Map<Int, ItemStack>, val effects: List<PotionEffect>)

/** Each part from [own], else from [every], else vanilla's: [spawn], nothing, no effects. */
internal fun resolve(own: Start?, every: Start?, spawn: () -> Location) = ResolvedStart(
    location = (own?.location ?: every?.location)?.clone() ?: spawn(),
    inventory = own?.inventory ?: every?.inventory ?: emptyMap(),
    effects = own?.effects ?: every?.effects ?: emptyList(),
)

/** One start of starts.yml: `location`, `inventory` (items by slot) and `effects`, each optional; written back by [write]. */
internal object StartMapper : SectionMapper<Start>() {
    private const val SLOTS = 41

    fun write(section: ConfigurationSection, start: Start) {
        start.location?.let { section.set(StartPart.LOCATION.id, it) }
        start.inventory?.let { items ->
            val inventory = section.createSection(StartPart.INVENTORY.id)
            items.toSortedMap().forEach { (slot, item) -> inventory.set(slot.toString(), item) }
        }
        start.effects?.let { section.set(StartPart.EFFECTS.id, it) }
    }

    override fun map(section: ConfigurationSection) = Start(
        location = if (section.contains(StartPart.LOCATION.id)) section.getLocationOrThrow(StartPart.LOCATION.id) else null,
        inventory = if (section.contains(StartPart.INVENTORY.id)) inventoryOf(section.getConfigurationSectionOrThrow(StartPart.INVENTORY.id)) else null,
        effects = if (section.contains(StartPart.EFFECTS.id)) effectsOf(section) else null,
    )

    private fun inventoryOf(section: ConfigurationSection) = section.getKeys(false).associate { key ->
        val slot = key.toIntOrNull()?.takeIf { it in 0..<SLOTS }
            ?: throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" is not under a slot; a slot is a number from 0 to ${SLOTS - 1}")
        slot to section.getItemStackOrThrow(key)
    }

    private fun effectsOf(section: ConfigurationSection): List<PotionEffect> {
        val key = StartPart.EFFECTS.id
        val effects = section.getList(key)
            ?: throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" is not a list of effects")
        return effects.map {
            it as? PotionEffect ?: throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" holds $it, which is not an effect; set effects with /characters start effects set")
        }
    }
}

/** `classes` of starts.yml: a start per class id. */
internal object ClassStartsMapper : SectionMapper<Map<String, Start>>() {
    override fun map(section: ConfigurationSection) = section.getKeys(false).associateWith { StartMapper.map(section.getConfigurationSectionOrThrow(it)) }
}
