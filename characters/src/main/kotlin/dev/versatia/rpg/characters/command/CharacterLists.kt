package dev.versatia.rpg.characters.command

import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.CharacterTexts
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.session.PlayClock
import dev.versatia.rpg.characters.store.Roster
import dev.versatia.rpg.characters.store.Rosters
import dev.versatia.rpg.characters.store.Slot
import dev.versatia.text.arg
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.toKotlinDuration
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/** The lines of `/character` and `/characters <player>`: one per slot, the slots config.yml no longer has included while they hold a character. */
@LocalBean
internal class CharacterLists(
    private val settings: CharacterSettings,
    private val rosters: Rosters,
    private val clock: PlayClock,
    private val texts: CharacterTexts,
) {
    fun showOwn(player: Player) {
        val roster = rosters[player]
        texts.send(player, "list.heading")
        for (number in 1..maxOf(settings.slots, roster.slots.maxOfOrNull { it.character.slot } ?: 0)) {
            val slot = roster.ofSlot(number)
            if (slot == null) {
                if (number <= settings.slots) texts.send(player, "list.free-slot", arg("slot", number))
                continue
            }
            val arguments = texts.slotArguments(number, slot.character.classId)
            when {
                !isAvailable(slot) -> texts.send(player, "list.unavailable-slot", *arguments)
                isPlayed(player, slot) -> texts.send(player, "list.playing-slot", *arguments, *texts.playTime(timeOf(player, slot)))
                else -> texts.send(player, "list.stashed-slot", *arguments, *texts.playTime(slot.character.playTime))
            }
        }
    }

    /** The characters of the player named [name], read from the database when they are offline. */
    fun showOf(sender: CommandSender, name: String) {
        val target = Bukkit.getOfflinePlayerIfCached(name) ?: return texts.send(sender, "admin.unknown-player", arg("name", name))
        rosters.load(target.uniqueId).thenSync { roster -> showRoster(sender, target, roster) }
            .onFailureSync { texts.send(sender, "admin.failed", arg("player", target.name ?: name), arg("error", it.message ?: it.javaClass.simpleName)) }
    }

    private fun showRoster(sender: CommandSender, target: OfflinePlayer, roster: Roster) {
        val name = arg("player", target.name ?: target.uniqueId.toString())
        if (roster.slots.isEmpty()) return texts.send(sender, "admin.none", name)
        texts.send(sender, "admin.heading", name)
        val online = target.player
        for (slot in roster.slots.sortedBy { it.character.slot }) {
            val arguments = arrayOf(*texts.slotArguments(slot.character.slot, slot.character.classId), texts.date(slot.character.createdAt))
            if (online != null && isPlayed(online, slot)) texts.send(sender, "admin.playing-slot", *arguments, *texts.playTime(timeOf(online, slot)))
            else texts.send(sender, "admin.stashed-slot", *arguments, *texts.playTime(slot.character.playTime))
        }
    }

    /** A character is playable while its slot exists and its class, when it has one, is still listed. */
    private fun isAvailable(slot: Slot) = slot.character.classId.let { it == null || it in settings.classes }

    private fun isPlayed(player: Player, slot: Slot) = clock[player]?.characterId == slot.character.id

    /** The play time of the character [player] plays, the current session included. */
    private fun timeOf(player: Player, slot: Slot): Duration {
        val since = clock[player]?.since ?: return slot.character.playTime
        return slot.character.playTime + java.time.Duration.between(since, Instant.now()).toKotlinDuration()
    }
}
