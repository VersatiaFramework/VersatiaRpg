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

/** The two places of lobby.yml: the lobby, and the one of players who have no character, new accounts above all. */
internal enum class LobbyPlace(val id: String) {
    LOBBY("location"),
    NEW_ACCOUNTS("new-accounts"),
}

/**
 * lobby.yml of the data folder, read at start and at every reload: where a player who plays no character is sent, when
 * they join and when they lose their character, and where the mannequins of the selection screen stand, one per class.
 * `/characters lobby` changes it here and writes the file back.
 */
@LocalBean
internal class LobbySettings(plugin: CharactersPlugin, private val settings: CharacterSettings) {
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

    /** Sets where the mannequin of [classId] stands and faces, null removing it; nothing changes when lobby.yml cannot be written. */
    fun updateMannequin(classId: String, location: Location?) {
        write("$MANNEQUINS.$classId", location)
        mannequins = mannequins.orEmpty().filterKeys { it != classId } + listOfNotNull(location?.let { classId to it })
    }

    private fun write(path: String, value: Location?) {
        val yaml = if (file.exists()) YamlConfiguration.loadConfiguration(file) else YamlConfiguration()
        yaml.set(path, value)
        yaml.save(file)
    }

    /** A mannequin for a class config.yml does not list is a mistake, most likely a typo: it fails the start or the reload. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun checkClasses() {
        val unknown = mannequins.orEmpty().keys - settings.classes.toSet()
        check(unknown.isEmpty()) {
            "$FILE has mannequins for the classes $unknown, which config.yml does not list (classes: ${settings.classes.joinToString()}); remove them or add the classes"
        }
    }

    companion object {
        const val FILE = "lobby.yml"
        private const val MANNEQUINS = "mannequins"
    }
}

/** `mannequins` of lobby.yml: where the mannequin of each class stands, facing as the location does. */
internal object MannequinPlaces : SectionMapper<Map<String, Location>>() {
    override fun map(section: ConfigurationSection) = section.getKeys(false).associateWith { section.getLocationOrThrow(it) }
}
