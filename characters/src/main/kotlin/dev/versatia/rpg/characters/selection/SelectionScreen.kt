package dev.versatia.rpg.characters.selection

import com.destroystokyo.paper.profile.ProfileProperty
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.playerOrNull
import dev.versatia.rpg.characters.CharacterTexts
import dev.versatia.rpg.characters.CharactersPlugin
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.config.LobbySettings
import dev.versatia.rpg.characters.event.CharacterClassAssignedEvent
import dev.versatia.rpg.characters.event.CharacterSelectedEvent
import dev.versatia.rpg.characters.event.CharacterSlotShowEvent
import dev.versatia.rpg.characters.event.LobbyEnteredEvent
import dev.versatia.rpg.characters.session.CharacterSessions
import dev.versatia.rpg.characters.skin.Skin
import dev.versatia.rpg.characters.skin.Skins
import dev.versatia.rpg.characters.state.PlayerStates
import dev.versatia.rpg.characters.store.Rosters
import dev.versatia.rpg.characters.store.Slot
import dev.versatia.rpg.characters.store.Stash
import dev.versatia.text.arg
import io.papermc.paper.datacomponent.item.ResolvableProfile
import java.util.UUID
import net.kyori.adventure.text.Component
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.entity.Display
import org.bukkit.entity.Mannequin
import org.bukkit.entity.Player
import org.bukkit.entity.TextDisplay
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack

/**
 * The selection screen: a player in the lobby sees a mannequin of each of their slots where lobby.yml places that slot,
 * visible to them alone. A character's mannequin wears its look and its armour, with its level and play time above; a
 * free slot's wears the grey skin of the look of a character without a class. A click on a mannequin plays that character, creating it in a free
 * slot. Players at the selection screen see none of the others there. The entities are never saved with the world, so
 * the chunks of their places are held loaded while anyone is in the lobby: a player teleported there as they join is
 * still loading them, and an entity spawned in a chunk nothing holds is gone when that chunk unloads a tick later.
 */
@LocalBean
internal class SelectionScreen(
    private val plugin: CharactersPlugin,
    private val settings: CharacterSettings,
    private val lobby: LobbySettings,
    private val rosters: Rosters,
    private val sessions: CharacterSessions,
    private val skins: Skins,
    private val texts: CharacterTexts,
) : Listener {
    /** The players in the lobby, who play no character. */
    private val inLobby = LinkedHashSet<UUID>()

    /** The slots each player in the lobby sees. */
    private val shown = HashMap<UUID, List<ShownSlot>>()

    /** Each mannequin's player and slot. */
    private val mannequins = HashMap<UUID, Pair<UUID, Int>>()

    /** The chunks of the mannequins' places this plugin holds loaded. */
    private var held = emptySet<HeldChunk>()

    @EventHandler
    fun onLobby(event: LobbyEnteredEvent) = show(event.player)

    @EventHandler(priority = EventPriority.MONITOR)
    fun onSelected(event: CharacterSelectedEvent) = close(event.player)

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) = close(event.player)

    /** A class given to a character of a player in the lobby shows on its mannequin. */
    @EventHandler(priority = EventPriority.MONITOR)
    fun onClassAssigned(event: CharacterClassAssignedEvent) {
        event.player?.takeIf { it.uniqueId in inLobby }?.let(::refreshLooks)
    }

    @EventHandler(ignoreCancelled = true)
    fun onInteract(event: PlayerInteractEntityEvent) {
        val (owner, slot) = mannequins[event.rightClicked.uniqueId] ?: return
        event.isCancelled = true
        if (event.hand == EquipmentSlot.HAND && owner == event.player.uniqueId) sessions.play(event.player, slot)
    }

    @EventHandler(ignoreCancelled = true)
    fun onHit(event: EntityDamageByEntityEvent) {
        val (owner, slot) = mannequins[event.entity.uniqueId] ?: return
        event.isCancelled = true
        val player = event.damager as? Player ?: return
        if (owner == player.uniqueId) sessions.play(player, slot)
    }

    /** The places, texts and skins may have changed: every player in the lobby sees the screen anew. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_ONLY)
    fun refresh() = inLobby.toList().mapNotNull { VersatiaEngine.playerOrNull(it) }.forEach(::show)

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun closeAll() = inLobby.toList().mapNotNull { VersatiaEngine.playerOrNull(it) }.forEach(::close)

    /** Shows [player] the mannequins of their slots, if lobby.yml places any, and hides the others in the lobby from them. */
    fun show(player: Player) {
        clear(player)
        inLobby += player.uniqueId
        holdChunks()
        if (lobby.mannequins.isNullOrEmpty()) return
        shown[player.uniqueId] = visibleSlots(player).map { spawn(player, it) }
        for (other in othersInLobby(player)) {
            player.hidePlayer(plugin, other)
            other.hidePlayer(plugin, player)
        }
    }

    /**
     * [player]'s gender or rank, or what a plugin names in [CharacterSlotShowEvent], may have changed: the mannequins
     * they see take the skins and texts their slots give now, in place; a slot shown or hidden since shows the screen anew.
     */
    fun refreshLooks(player: Player) {
        val current = shown[player.uniqueId] ?: return
        val visible = visibleSlots(player)
        if (visible.map { it.slotNumber } != current.map { it.slotNumber }) return show(player)
        for ((slot, now) in current.zip(visible)) {
            if (slot.skin != now.skin) {
                slot.mannequin.profile = profileOf(now.skin)
                slot.skin = now.skin
            }
            slot.text.text(now.text)
        }
    }

    /** The slots lobby.yml places and [CharacterSlotShowEvent] lets [player] see, in the order of the slots. */
    private fun visibleSlots(player: Player): List<VisibleSlot> {
        val roster = rosters[player]
        return (1..settings.slots).mapNotNull { number ->
            val place = lobby.mannequin(number) ?: return@mapNotNull null
            val slot = roster.ofSlot(number)
            val look = slot?.character?.classId ?: skins.unclassedLook(freeSlot = slot == null)
            val event = CharacterSlotShowEvent(player, number, slot?.character, look, textOf(number, slot))
            if (!event.callEvent()) return@mapNotNull null
            VisibleSlot(number, place, slot, skins.skinFor(player, event.look, freeSlot = slot == null), event.text)
        }
    }

    private fun close(player: Player) {
        clear(player)
        if (!inLobby.remove(player.uniqueId)) return
        holdChunks()
        for (other in othersInLobby(player)) {
            player.showPlayer(plugin, other)
            other.showPlayer(plugin, player)
        }
    }

    /** Holds loaded the chunks of the mannequins' places while anyone is in the lobby, and releases them otherwise. */
    private fun holdChunks() {
        val wanted = if (inLobby.isEmpty()) emptySet() else lobby.mannequins.orEmpty().values.mapTo(HashSet(), HeldChunk::of)
        (held - wanted).forEach { it.world.removePluginChunkTicket(it.x, it.z, plugin) }
        (wanted - held).forEach { it.world.addPluginChunkTicket(it.x, it.z, plugin) }
        held = wanted
    }

    private fun clear(player: Player) {
        shown.remove(player.uniqueId)?.forEach { slot ->
            mannequins -= slot.mannequin.uniqueId
            slot.mannequin.remove()
            slot.text.remove()
        }
    }

    private fun othersInLobby(player: Player) = inLobby.filter { it != player.uniqueId }.mapNotNull { VersatiaEngine.playerOrNull(it) }

    private fun textOf(number: Int, slot: Slot?): Component {
        val character = slot?.character ?: return texts.get("selection.free-slot", arg("slot", number))
        val level = arg("level", slot.stash?.experienceLevel ?: PlayerStates.START_LEVEL)
        return texts.get("selection.character-slot", *texts.slotArguments(number, character.classId), level, *texts.playTime(character.playTime))
    }

    private fun spawn(player: Player, visible: VisibleSlot): ShownSlot {
        val (number, place, slot, skin) = visible
        val mannequin = place.world.spawn(place, Mannequin::class.java) {
            it.isVisibleByDefault = false
            it.isPersistent = false
            it.isInvulnerable = true
            it.isImmovable = true
            it.isSilent = true
            it.setGravity(false)
            it.description = null
            it.profile = profileOf(skin)
            slot?.stash?.let { stash -> dress(it, stash) }
        }
        val text = place.world.spawn(place.clone().add(0.0, TEXT_HEIGHT, 0.0), TextDisplay::class.java) {
            it.isVisibleByDefault = false
            it.isPersistent = false
            it.billboard = Display.Billboard.CENTER
            it.text(visible.text)
        }
        mannequins[mannequin.uniqueId] = player.uniqueId to number
        player.showEntity(plugin, mannequin)
        player.showEntity(plugin, text)
        return ShownSlot(number, mannequin, text, skin)
    }

    /** A profile wearing [skin], the default skin for null. */
    private fun profileOf(skin: Skin?) = ResolvableProfile.resolvableProfile().apply {
        if (skin != null) addProperty(ProfileProperty(TEXTURES, skin.value, skin.signature))
    }.build()

    /** The armour and the off hand of the character, by their slots of `PlayerInventory.contents`. */
    private fun dress(mannequin: Mannequin, stash: Stash) {
        val items = ItemStack.deserializeItemsFromBytes(stash.inventory)
        for ((slot, index) in WORN) mannequin.equipment.setItem(slot, items.getOrNull(index)?.takeUnless { it.isEmpty })
    }

    /** A slot a player may see: the place of its mannequin, the slot itself (null when free), its skin and its text. */
    private data class VisibleSlot(val slotNumber: Int, val place: Location, val slot: Slot?, val skin: Skin?, val text: Component)

    /** A slot a player sees: its mannequin, the text above it and the skin the mannequin wears. */
    private class ShownSlot(val slotNumber: Int, val mannequin: Mannequin, val text: TextDisplay, var skin: Skin?)

    private data class HeldChunk(val world: World, val x: Int, val z: Int) {
        companion object {
            fun of(place: Location) = HeldChunk(place.world, place.blockX shr 4, place.blockZ shr 4)
        }
    }

    private companion object {
        const val TEXTURES = "textures"

        /** How far above a mannequin's feet its text begins: just over its head. */
        const val TEXT_HEIGHT = 2.05

        val WORN = mapOf(EquipmentSlot.FEET to 36, EquipmentSlot.LEGS to 37, EquipmentSlot.CHEST to 38, EquipmentSlot.HEAD to 39, EquipmentSlot.OFF_HAND to 40)
    }
}
