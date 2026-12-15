package dev.versatia.rpg.characters.config

import dev.versatia.Phase
import dev.versatia.config.SectionMapper
import dev.versatia.config.Value
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.characters.CharactersPlugin
import dev.versatia.util.config.getLocationOrThrow
import org.bukkit.Location
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import java.util.logging.Logger

/** The two places of lobby.yml: the lobby, and the one of players who have no character, new accounts above all. */
internal enum class LobbyPlace(val id: String) {
    LOBBY("location"),
    NEW_ACCOUNTS("new-accounts"),
}

/**
 * lobby.yml of the data folder, read at start and at every reload: where a player who plays no character is sent, when
 * they join and when they lose their character, and where the mannequins of the selection screen stand, one per slot, keyed by the slot number (the class ids of
 * older files still name the slot of their place in `classes`).
 * `/characters lobby` changes it here and writes the file back.
 */
@LocalBean
internal class LobbySettings(plugin: CharactersPlugin, private val settings: CharacterSettings, private val logger: Logger) {
    @Value("location", file = FILE)
    var lobby: Location? = null

    @Value("new-accounts", file = FILE)
    var newAccounts: Location? = null

    @Value(MANNEQUINS, file = FILE, mapper = MannequinPlaces::class)
    var mannequins: Map<String, Location>? = null

    private val file = plugin.dataFolder.resolve(FILE)

    /** The place of [place] itself, null while it is not set. */
    operator fun get(place: LobbyPlace) = when (place) {
        LobbyPlace.LOBBY -> lobby
        LobbyPlace.NEW_ACCOUNTS -> newAccounts
    }

    /** Where a player who plays no character goes: one without characters to new-accounts, else the lobby; null for nowhere. */
    fun of(hasCharacters: Boolean) = (if (hasCharacters) lobby else newAccounts ?: lobby)?.clone()

    /** Sets [place] to [location], null removing it; nothing changes when lobby.yml cannot be written. */
    fun update(place: LobbyPlace, location: Location?) {
        write(place.id, location)
        when (place) {
            LobbyPlace.LOBBY -> lobby = location
            LobbyPlace.NEW_ACCOUNTS -> newAccounts = location
        }
    }

    /** Where the mannequin of [slot] stands: its own key, else the one of the class that held its place before slots were numbered. */
    fun mannequin(slot: Int): Location? {
        val places = mannequins.orEmpty()
        return places[slot.toString()] ?: settings.classes.getOrNull(slot - 1)?.let(places::get)
    }

    /** Sets where the mannequin of [slot] stands and faces, null removing it; nothing changes when lobby.yml cannot be written. */
    fun updateMannequin(slot: Int, location: Location?) {
        val key = slot.toString()
        val legacy = settings.classes.getOrNull(slot - 1)?.takeIf { it in mannequins.orEmpty() }
        if (legacy != null) write("$MANNEQUINS.$legacy", null)
        write("$MANNEQUINS.$key", location)
        mannequins = mannequins.orEmpty().filterKeys { it != key && it != legacy } + listOfNotNull(location?.let { key to it })
    }

    private fun write(path: String, value: Location?) {
        val yaml = if (file.exists()) YamlConfiguration.loadConfiguration(file) else YamlConfiguration()
        yaml.set(path, value)
        yaml.save(file)
    }

    /**
     * Warns about a mannequin key that is neither a slot of config.yml nor one of its classes: such a mannequin is not shown,
     * and it never stops the start or a reload. The warning says which slot the mannequin would take, by order; nothing changes in the file.
     */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun checkSlots() {
        val unknown = unknownMannequins(mannequins.orEmpty().keys, settings.slots, settings.classes)
        if (unknown.isEmpty()) return
        val hints = unknown.entries.joinToString { (key, slot) -> if (slot == null) "\"$key\" (no free slot)" else "\"$key\" -> \"$slot\"" }
        logger.warning(
            "$FILE: the mannequin keys ${unknown.keys} are no slot of config.yml (1 to ${settings.slots}) and no class of it, so their mannequins are not shown. " +
                "Change each key to the number of its slot: $hints. Nothing in the file changed."
        )
    }

    companion object {
        const val FILE = "lobby.yml"
        private const val MANNEQUINS = "mannequins"
    }
}

/**
 * The mannequin [keys] that name neither a slot 1 to [slots] nor one of [classes], each with the slot it would take: the
 * free slots (those without a key of their own) in order of the keys; null where no slot is free.
 */
internal fun unknownMannequins(keys: Collection<String>, slots: Int, classes: List<String>): Map<String, Int?> {
    val unknown = keys.filter { key -> key.toIntOrNull()?.let { it in 1..slots } != true && key !in classes }
    val free = (1..slots).filter { it.toString() !in keys }
    return unknown.withIndex().associate { (index, key) -> key to free.getOrNull(index) }
}

/** `mannequins` of lobby.yml: where the mannequin of each slot stands, facing as the location does. */
internal object MannequinPlaces : SectionMapper<Map<String, Location>>() {
    override fun map(section: ConfigurationSection) = section.getKeys(false).associateWith { section.getLocationOrThrow(it) }
}
