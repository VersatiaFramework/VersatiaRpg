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
 * screen stand (one per slot), each with a click teleporting there, sets a place where the admin stands, facing as they do, or clears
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
        for (slot in 1..settings.slots) {
            val place = lobby.mannequin(slot)?.let { at(it, "lobby mannequin tp $slot") } ?: texts.get("lobby.mannequin-unset")
            texts.send(sender, "lobby.mannequin-slot", arg("slot", slot), arg("place", place))
        }
    }

    fun set(player: Player, place: LobbyPlace) = change(player, "lobby.set.${place.id}") { lobby.update(place, player.location.clone()) }

    fun clear(sender: CommandSender, place: LobbyPlace) = change(sender, "lobby.cleared.${place.id}") { lobby.update(place, null) }

    fun teleport(player: Player, place: LobbyPlace) = teleport(player, lobby[place])

    fun teleportToMannequin(player: Player, slot: Int) {
        if (knows(player, slot)) teleport(player, lobby.mannequin(slot))
    }

    fun setMannequin(player: Player, slot: Int) {
        if (knows(player, slot)) change(player, "lobby.set.mannequin-slot", slot) { lobby.updateMannequin(slot, player.location.clone()) }
    }

    fun clearMannequin(sender: CommandSender, slot: Int) {
        if (knows(sender, slot)) change(sender, "lobby.cleared.mannequin-slot", slot) { lobby.updateMannequin(slot, null) }
    }

    /** Applies [write], then tells [sender] by [key]; the players in the lobby see the screen as it is now. */
    private fun change(sender: CommandSender, key: String, slot: Int? = null, write: () -> Unit) {
        try {
            write()
        } catch (error: IOException) {
            logger.warning("Writing ${LobbySettings.FILE} failed: ${error.message}")
            return texts.send(sender, "lobby.failed", arg("error", error.message ?: error.javaClass.simpleName))
        }
        screen.refresh()
        if (slot == null) texts.send(sender, key) else texts.send(sender, key, arg("slot", slot))
    }

    private fun teleport(player: Player, location: Location?) {
        if (location == null) texts.send(player, "lobby.not-set") else player.teleportAsync(location.clone())
    }

    private fun knows(sender: CommandSender, slot: Int): Boolean {
        if (slot in 1..settings.slots) return true
        texts.send(sender, "play.unknown-slot", arg("slot", slot), arg("slots", settings.slots))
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
