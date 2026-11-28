package dev.versatia.rpg.characters.command

import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.CharacterTexts
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.config.LobbyPlace
import dev.versatia.rpg.characters.config.LobbySettings
import dev.versatia.rpg.characters.selection.SelectionScreen
import dev.versatia.text.arg
import java.io.IOException
import java.util.logging.Logger
import org.bukkit.Location
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/**
 * `/characters lobby`: shows where players who play no character are sent and where the mannequins of the selection
 * screen stand, each with a click teleporting there, sets a place where the admin stands, facing as they do, or clears
 * it.
 */
@LocalBean
internal class LobbyEditor(
    private val lobby: LobbySettings,
    private val settings: CharacterSettings,
    private val screen: SelectionScreen,
    private val texts: CharacterTexts,
    private val logger: Logger,
) {
    fun show(sender: CommandSender) {
        texts.send(sender, "lobby.heading")
        for (place in LobbyPlace.entries) texts.send(sender, "lobby.${place.id}", where(place))
        val mannequins = lobby.mannequins.orEmpty()
        for (classId in settings.classes) {
            val place = mannequins[classId]?.let { at(it, "lobby mannequin tp $classId") } ?: texts.get("lobby.mannequin-unset")
            texts.send(sender, "lobby.mannequin", texts.classArgument(classId), arg("place", place))
        }
    }

    fun set(player: Player, place: LobbyPlace) = change(player, "lobby.set.${place.id}") { lobby.update(place, player.location.clone()) }

    fun clear(sender: CommandSender, place: LobbyPlace) = change(sender, "lobby.cleared.${place.id}") { lobby.update(place, null) }

    fun teleport(player: Player, place: LobbyPlace) = teleport(player, lobby[place])

    fun teleportToMannequin(player: Player, classId: String) {
        if (knows(player, classId)) teleport(player, lobby.mannequins?.get(classId))
    }

    fun setMannequin(player: Player, classId: String) {
        if (knows(player, classId)) change(player, "lobby.set.mannequin", classId) { lobby.updateMannequin(classId, player.location.clone()) }
    }

    fun clearMannequin(sender: CommandSender, classId: String) {
        if (knows(sender, classId)) change(sender, "lobby.cleared.mannequin", classId) { lobby.updateMannequin(classId, null) }
    }

    /** Applies [write], then tells [sender] by [key]; the players in the lobby see the screen as it is now. */
    private fun change(sender: CommandSender, key: String, classId: String? = null, write: () -> Unit) {
        try {
            write()
        } catch (error: IOException) {
            logger.warning("Writing ${LobbySettings.FILE} failed: ${error.message}")
            return texts.send(sender, "lobby.failed", arg("error", error.message ?: error.javaClass.simpleName))
        }
        screen.refresh()
        if (classId == null) texts.send(sender, key) else texts.send(sender, key, texts.classArgument(classId))
    }

    private fun teleport(player: Player, location: Location?) {
        if (location == null) texts.send(player, "lobby.not-set") else player.teleportAsync(location.clone())
    }

    private fun knows(sender: CommandSender, classId: String): Boolean {
        if (classId in settings.classes) return true
        texts.send(sender, "play.unknown-class", arg("id", classId), arg("classes", settings.classes.joinToString()))
        return false
    }

    /** `{place}` of a line of `/characters lobby`: the place itself, the lobby that stands in for it, or none. */
    private fun where(place: LobbyPlace) = arg(
        "place",
        lobby[place]?.let { at(it, if (place == LobbyPlace.LOBBY) "lobby tp" else "lobby tp ${place.id}") }
            ?: texts.get(if (place == LobbyPlace.NEW_ACCOUNTS && lobby.lobby != null) "lobby.same" else "lobby.unset"),
    )

    /** A place of `/characters lobby` that is set, with a click running `/characters [teleport]`. */
    private fun at(location: Location, teleport: String) = texts.get("lobby.at", arg("location", location), arg("teleport", teleport))
}
