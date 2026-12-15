package dev.versatia.rpg.characters.skin

import com.destroystokyo.paper.profile.ProfileProperty
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.characters.CharactersPlugin
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.event.CharacterClassAssignedEvent
import dev.versatia.rpg.characters.event.CharacterDeletedEvent
import dev.versatia.rpg.characters.event.CharacterSelectedEvent
import dev.versatia.rpg.characters.event.CharacterSkinChangeEvent
import dev.versatia.rpg.characters.session.CharacterSessions
import dev.versatia.util.scheduler.runTaskLater
import java.util.UUID
import java.util.logging.Logger
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

/** What a player wears after [Skins.refresh]. */
internal sealed interface Dressed {
    /** The skin [look] has for [rank]. */
    data class Look(val look: String, val rank: String) : Dressed

    /** Their own skin: the skins folder has no skin of [look] for them. */
    data class Own(val look: String) : Dressed

    /** The skin they had: a plugin cancelled [CharacterSkinChangeEvent]. */
    data object Kept : Dressed
}

/**
 * Puts on each player the skin of their look: the class of the character they play, `unclassed-look` while it has none,
 * or `none` while they play none,
 * unless a plugin names another look in [CharacterSkinChangeEvent]; their rank picks the look's skin. A player whose
 * look has no skin in the skins folder wears their own. A rank is held only by a player given its permission, so an op holds
 * none by being op. The skin goes on a tick after a player joins, since Paper sends a new skin as a respawn.
 */
@LocalBean
internal class Skins(
    private val plugin: CharactersPlugin,
    private val settings: SkinSettings,
    private val sessions: CharacterSessions,
    private val characterSettings: CharacterSettings,
    private val logger: Logger,
) : Listener {
    /** The textures each player had before their first change, null for none: what they wear when no look applies. */
    private val own = HashMap<UUID, ProfileProperty?>()
    private val joining = HashSet<UUID>()
    private val unknownLooks = HashSet<String>()

    /** The look of a character without a class, or of a free slot's mannequin: `unclassed-look`, else `none`, else their own skin. */
    fun unclassedLook(freeSlot: Boolean = false) = settings.catalog.unclassedLook(characterSettings.unclassedLook, freeSlot)

    /** Puts on [player] the skin of their look; nothing is sent when it is the one they wear. */
    fun refresh(player: Player): Dressed {
        val character = sessions.active(player)
        val usual = character?.let { it.classId ?: unclassedLook() } ?: SkinSettings.NO_CHARACTER
        val event = CharacterSkinChangeEvent(player, character, usual)
        if (!event.callEvent()) return Dressed.Kept
        val look = event.look
        if (look != usual && look !in settings.catalog.looks && unknownLooks.add(look)) {
            logger.warning("A plugin gave ${player.name} the look $look, which the skins folder does not have; whoever is given it wears their own skin")
        }
        val pick = settings.pick(look) { player.isPermissionSet(it) && player.hasPermission(it) }
        wear(player, pick.skin)
        return if (pick.skin == null) Dressed.Own(look) else Dressed.Look(look, pick.rank)
    }

    /** The skin of [look] for [player]'s rank, of a free slot when [freeSlot]; null when the skins folder has none for it. */
    fun skinFor(player: Player, look: String, freeSlot: Boolean) = settings.pick(look, freeSlot) { player.isPermissionSet(it) && player.hasPermission(it) }.skin

    private fun wear(player: Player, skin: Skin?) {
        val current = texturesOf(player)
        val target = when {
            skin != null -> ProfileProperty(TEXTURES, skin.value, skin.signature)
            player.uniqueId in own -> own[player.uniqueId]
            else -> current
        }
        if (target == current) return
        if (player.uniqueId !in own) own[player.uniqueId] = current
        val profile = player.playerProfile
        profile.removeProperty(TEXTURES)
        target?.let(profile::setProperty)
        player.playerProfile = profile
    }

    private fun texturesOf(player: Player) = player.playerProfile.properties.firstOrNull { it.name == TEXTURES }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onJoin(event: PlayerJoinEvent) {
        val player = event.player
        joining += player.uniqueId
        plugin.runTaskLater(1) {
            joining -= player.uniqueId
            if (player.isOnline) refresh(player)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onSelected(event: CharacterSelectedEvent) {
        if (event.player.uniqueId !in joining) refresh(event.player)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onDeleted(event: CharacterDeletedEvent) {
        VersatiaEngine.playerOrNull(event.character.account)?.let(::refresh)
    }

    /** A class given to the character a player plays changes their look. */
    @EventHandler(priority = EventPriority.MONITOR)
    fun onClassAssigned(event: CharacterClassAssignedEvent) {
        val player = event.player ?: return
        if (sessions.active(player)?.id == event.character.id) refresh(player)
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        own -= event.player.uniqueId
    }

    /** The skins folder may have changed: every player online wears what it gives now. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun refreshOnline() {
        unknownLooks.clear()
        VersatiaEngine.onlinePlayers.forEach { refresh(it) }
    }

    private companion object {
        const val TEXTURES = "textures"
    }
}
