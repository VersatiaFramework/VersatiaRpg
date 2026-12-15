package dev.versatia.rpg.characters.session

import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.database.DatabaseFuture
import dev.versatia.database.store.get
import dev.versatia.database.store.update
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.rpg.characters.AssignResult
import dev.versatia.rpg.characters.ClearResult
import dev.versatia.rpg.characters.Character
import dev.versatia.rpg.characters.CharacterTexts
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.config.LobbySettings
import dev.versatia.rpg.characters.config.StartSettings
import dev.versatia.rpg.characters.event.CharacterClassAssignEvent
import dev.versatia.rpg.characters.event.CharacterClassAssignedEvent
import dev.versatia.rpg.characters.event.CharacterClassClearEvent
import dev.versatia.rpg.characters.event.CharacterCreateEvent
import dev.versatia.rpg.characters.event.CharacterCreatedEvent
import dev.versatia.rpg.characters.event.CharacterDeletedEvent
import dev.versatia.rpg.characters.event.CharacterDeselectedEvent
import dev.versatia.rpg.characters.event.CharacterSelectEvent
import dev.versatia.rpg.characters.event.CharacterSelectedEvent
import dev.versatia.rpg.characters.event.LobbyEnteredEvent
import dev.versatia.rpg.characters.state.PlayerStates
import dev.versatia.rpg.characters.store.Rosters
import dev.versatia.rpg.characters.store.Session
import dev.versatia.rpg.characters.store.Slot
import dev.versatia.text.Argument
import dev.versatia.text.arg
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.logging.Logger
import kotlin.time.Duration
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityPickupItemEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.event.player.PlayerJoinEvent

/**
 * Who plays which character, and the switch between characters. The database holds the state of every character, and
 * which one each player plays: the player file is never read for it, so a player may join any server of a network. A
 * switch saves the state of the character left and the mark of the new one in one transaction, then gives the player
 * the new one's state; a crash in between leaves the database with the switch done, which the next join applies.
 */
@LocalBean
internal class CharacterSessions(
    private val rosters: Rosters,
    private val clock: PlayClock,
    private val live: LiveStates,
    private val settings: CharacterSettings,
    private val starts: StartSettings,
    private val lobby: LobbySettings,
    private val texts: CharacterTexts,
    private val logger: Logger,
) : Listener {
    /** The character [player] plays, null while they play none. */
    fun active(player: Player) = clock[player]?.let { rosters[player][it.characterId]?.character }

    @EventHandler(priority = EventPriority.LOW)
    fun onJoin(event: PlayerJoinEvent) = resume(event.player)

    /** The players already online when the plugin starts play on as if they had just joined. */
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun resumeOnline() = VersatiaEngine.onlinePlayers.forEach(::resume)

    /**
     * A player joins with the state of the character the database says they play; with `resume-last-character: false`
     * that character is put away, its state the one saved when they left, and they join in the lobby with nothing, as
     * does a player who has characters and plays none. A new account keeps what it has, in the lobby of new accounts.
     */
    private fun resume(player: Player) {
        val roster = rosters[player]
        val slot = roster.active?.let(roster::get)
        when {
            slot != null && settings.resumeLastCharacter -> playOn(player, slot)
            slot != null -> {
                rosters.update(player) { it.copy(active = null) }
                leave(player)
            }
            roster.slots.isNotEmpty() -> leave(player)
            else -> {
                lobby.of(false)?.let(player::teleport)
                LobbyEnteredEvent(player).callEvent()
            }
        }
    }

    private fun playOn(player: Player, slot: Slot) {
        val start = starts.of(slot.character.classId)
        slot.stash?.let { PlayerStates.apply(player, it, start.location) } ?: PlayerStates.reset(player, start)
        clock.start(player, slot.character.id)
        CharacterSelectedEvent(player, slot.character).callEvent()
        PlayerStates.settleHealth(player, slot.stash)
    }

    /** [player] plays no character from now on: nothing, in the lobby, else at the place of every class. */
    private fun leave(player: Player) {
        PlayerStates.reset(player, starts.blank(lobby.of(rosters[player].slots.isNotEmpty())))
        LobbyEnteredEvent(player).callEvent()
    }

    /** `/character play <slot>`: checks, events and messages, then the switch, which completes once it is saved. */
    fun play(player: Player, slot: Int) = playSlot(player, slot, null)

    /**
     * `/character play <class>`, kept for code: the character of [classId] the player has, else one created in their first
     * free slot with that class from the start.
     */
    fun play(player: Player, classId: String) {
        if (classId !in settings.classes) return texts.send(player, "play.unknown-class", arg("id", classId), arg("classes", settings.classes.joinToString()))
        val roster = rosters[player]
        val slot = roster.ofClass(classId)?.character?.slot ?: roster.freeSlot(settings.slots) ?: return texts.send(player, "play.no-free-slot", arg("slots", settings.slots))
        playSlot(player, slot, classId)
    }

    /** `/character play <slot> <class>`, for an admin: plays the character of [slot], created with [classId] if the slot is free. */
    fun play(player: Player, slot: Int, classId: String) {
        if (classId !in settings.classes) return texts.send(player, "play.unknown-class", arg("id", classId), arg("classes", settings.classes.joinToString()))
        playSlot(player, slot, classId)
    }

    private fun playSlot(player: Player, slot: Int, classId: String?) {
        if (player.uniqueId in live.switching) return texts.send(player, "play.busy")
        if (player.isDead) return texts.send(player, "play.dead")
        val roster = rosters[player]
        val existing = roster.ofSlot(slot)
        if (existing == null && slot !in 1..settings.slots) return texts.send(player, "play.unknown-slot", arg("slot", slot), arg("slots", settings.slots))
        val existingClass = existing?.character?.classId
        if (existingClass != null && existingClass !in settings.classes) return texts.send(player, "play.unavailable", *texts.slotArguments(slot, existingClass))
        val session = clock[player]
        val current = session?.let { roster[it.characterId] }
        val arguments = texts.slotArguments(slot, existing?.character?.classId ?: classId)
        if (existing != null && existing.character.id == current?.character?.id) return texts.send(player, "play.already-slot", *arguments)
        val target = existing?.character ?: run {
            val create = CharacterCreateEvent(player, slot, classId)
            if (!create.callEvent()) return deny(player, create.reason, "play.create-denied-slot", arguments)
            Character(UUID.randomUUID(), player.uniqueId, slot, classId, Instant.now(), null, Duration.ZERO)
        }
        val select = CharacterSelectEvent(player, current?.character, target)
        if (!select.callEvent()) return deny(player, select.reason, "play.select-denied-slot", arguments)
        switchTo(player, Switch(session, current, existing, target), arguments)
    }

    /**
     * Saves the state of the character left, the new one and its mark in one transaction, then gives the player the
     * state of [Switch.target]: its stash, or a fresh start for a character never saved, the first of a player included.
     */
    private fun switchTo(player: Player, switch: Switch, arguments: Array<Argument>) {
        val (session, current, existing, target) = switch
        val stash = current?.let { PlayerStates.capture(player) }
        clock.stop(player)
        live.switching += player.uniqueId
        rosters.transaction(player) {
            update(player) { roster ->
                val left = if (current != null && session != null) roster.played(session).update(current.character.id) { it.copy(stash = stash) } else roster
                (if (existing == null) left.with(Slot(target, null)) else left).copy(active = target.id)
            }
        }.thenSync { roster ->
            live.switching -= player.uniqueId
            if (!player.isOnline) return@thenSync
            val targetStash = existing?.stash
            val start = starts.of(target.classId)
            if (targetStash != null) PlayerStates.apply(player, targetStash, start.location) else PlayerStates.reset(player, start)
            clock.start(player, target.id)
            current?.let { CharacterDeselectedEvent(player, roster[it.character.id]?.character ?: it.character).callEvent() }
            if (existing == null) CharacterCreatedEvent(player, target).callEvent()
            CharacterSelectedEvent(player, target).callEvent()
            PlayerStates.settleHealth(player, targetStash)
            texts.send(player, if (existing == null) "play.created-slot" else "play.switched-slot", *arguments)
        }.onFailureSync { error ->
            live.switching -= player.uniqueId
            session?.let { clock.restore(player, it) }
            logger.warning("${player.name} could not switch to their character in slot ${target.slot}, nothing changed: ${error.message}")
            if (player.isOnline) texts.send(player, "play.failed")
        }
    }

    /**
     * Deletes the character of [target] in [slot]; the future holds it, or null when there was none. A player online
     * who plays it plays none from then on, with nothing, in the lobby; one offline joins there.
     */
    fun delete(target: OfflinePlayer, slot: Int): DatabaseFuture<Character?> = rosters.transaction(target) {
        val found = this[target].ofSlot(slot) ?: return@transaction null
        update(target) { it.without(found.character.id) }
        found.character
    }.thenSync { deleted ->
        if (deleted != null) {
            target.player?.takeIf { clock[it]?.characterId == deleted.id }?.let { leaveDeleted(it, deleted) }
            CharacterDeletedEvent(deleted).callEvent()
        }
        deleted
    }

    /** Gives [character] the class [classId]; see [dev.versatia.rpg.characters.Characters.assignClass]. */
    fun assignClass(character: Character, classId: String, admin: Boolean): CompletableFuture<AssignResult> {
        if (classId !in settings.classes) return CompletableFuture.completedFuture(AssignResult.UNKNOWN_CLASS)
        if (character.classId != null && !admin) return CompletableFuture.completedFuture(AssignResult.HAS_CLASS)
        val owner = Bukkit.getOfflinePlayer(character.account)
        val event = CharacterClassAssignEvent(owner.player, character, classId, admin)
        if (!event.callEvent()) {
            event.reason?.let { owner.player?.sendMessage(it) }
            return CompletableFuture.completedFuture(AssignResult.DENIED)
        }
        val result = CompletableFuture<AssignResult>()
        rosters.transaction(owner) {
            val found = this[owner][character.id] ?: return@transaction Assigned(AssignResult.NO_CHARACTER, null, null)
            if (found.character.classId != null && !admin) return@transaction Assigned(AssignResult.HAS_CLASS, null, null)
            val changed = found.character.copy(classId = classId)
            update(owner) { it.update(changed.id) { slot -> slot.copy(character = changed) } }
            Assigned(AssignResult.ASSIGNED, changed, found.character.classId)
        }.thenSync { assigned ->
            if (assigned.character != null) CharacterClassAssignedEvent(owner.player, assigned.character, assigned.previous).callEvent()
            result.complete(assigned.result)
        }.onFailureSync { error ->
            logger.warning("The class $classId could not be given to the character in slot ${character.slot} of ${character.account}: ${error.message}")
            result.completeExceptionally(error)
        }
        return result
    }

    private data class Assigned(val result: AssignResult, val character: Character?, val previous: String?)

    /** Takes the class away from [character]; see [dev.versatia.rpg.characters.Characters.clearClass]. */
    fun clearClass(character: Character): CompletableFuture<ClearResult> {
        if (character.classId == null) return CompletableFuture.completedFuture(ClearResult.NO_CLASS)
        val owner = Bukkit.getOfflinePlayer(character.account)
        val event = CharacterClassClearEvent(owner.player, character)
        if (!event.callEvent()) {
            event.reason?.let { owner.player?.sendMessage(it) }
            return CompletableFuture.completedFuture(ClearResult.DENIED)
        }
        val result = CompletableFuture<ClearResult>()
        rosters.transaction(owner) {
            val found = this[owner][character.id] ?: return@transaction Cleared(ClearResult.NO_CHARACTER, null, null)
            val previous = found.character.classId ?: return@transaction Cleared(ClearResult.NO_CLASS, null, null)
            val changed = found.character.copy(classId = null)
            update(owner) { it.update(changed.id) { slot -> slot.copy(character = changed) } }
            Cleared(ClearResult.CLEARED, changed, previous)
        }.thenSync { cleared ->
            if (cleared.character != null) CharacterClassAssignedEvent(owner.player, cleared.character, cleared.previous).callEvent()
            result.complete(cleared.result)
        }.onFailureSync { error ->
            logger.warning("The class of the character in slot ${character.slot} of ${character.account} could not be taken away: ${error.message}")
            result.completeExceptionally(error)
        }
        return result
    }

    private data class Cleared(val result: ClearResult, val character: Character?, val previous: String?)

    private fun leaveDeleted(player: Player, deleted: Character) {
        clock.stop(player)
        leave(player)
        texts.send(player, "deleted-slot", *texts.slotArguments(deleted.slot, deleted.classId))
    }

    private fun deny(player: Player, reason: Component?, fallbackKey: String, arguments: Array<Argument>) =
        if (reason != null) player.sendMessage(reason) else texts.send(player, fallbackKey, *arguments)

    // While a switch is being saved, the player's inventory must stay as it was captured

    @EventHandler(ignoreCancelled = true)
    fun onPickup(event: EntityPickupItemEvent) {
        if (event.entity.uniqueId in live.switching) event.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onDrop(event: PlayerDropItemEvent) {
        if (event.player.uniqueId in live.switching) event.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onClick(event: InventoryClickEvent) {
        if (event.whoClicked.uniqueId in live.switching) event.isCancelled = true
    }

    private data class Switch(val session: Session?, val current: Slot?, val existing: Slot?, val target: Character)
}
