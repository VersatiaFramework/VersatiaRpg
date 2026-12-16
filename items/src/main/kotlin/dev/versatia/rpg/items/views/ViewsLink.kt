package dev.versatia.rpg.items.views

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.itemviews.ItemLook
import dev.versatia.itemviews.ItemView
import dev.versatia.itemviews.ItemViews
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.items.ItemType
import dev.versatia.rpg.items.ItemTypes
import dev.versatia.rpg.items.lore.ItemLooks
import dev.versatia.rpg.items.lore.Reader
import dev.versatia.rpg.items.requirement.Requirements
import dev.versatia.rpg.items.requirement.Unmet
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/** What Items needs of VersatiaModule-ItemViews: a bean with that module on the server, [NoViews] without it. */
internal interface ViewsLink {
    /** Whether VersatiaModule-ItemViews is on the server: items carry no lore, which is rendered for each player instead. */
    val onServer: Boolean

    /** Works out again what [player] misses of the requirements of every type, rendering what they see again when that changed. */
    fun update(player: Player)

    /** Renders again what [player] sees, after the lore changed for everyone: a reload, a part added or gone. */
    fun refresh(player: Player)

    fun forget(player: Player)
}

/** Without VersatiaModule-ItemViews on the server: the lore is written on the items, the same for everyone. */
internal object NoViews : ViewsLink {
    override val onServer = false

    override fun update(player: Player) = Unit

    override fun refresh(player: Player) = Unit

    override fun forget(player: Player) = Unit
}

@ConditionalOnPlugin("VersatiaModule-ItemViews")
@LocalBean
internal class ViewsBridge(private val views: ItemViews, private val types: ItemTypes, private val requirements: Requirements) : ViewsLink {
    /** Per player online, what they miss of each type they miss anything of; worked out on the server thread, read on any. */
    private val missed = ConcurrentHashMap<UUID, Map<String, Unmet>>()

    override val onServer = true

    /** What [viewer] misses of the requirements of [type], null for nothing. */
    fun unmetOf(viewer: Player, type: ItemType) = missed[viewer.uniqueId]?.get(type.id)

    override fun update(player: Player) {
        val now = types.all.values.mapNotNull { type -> requirements.unmet(player, type).takeUnless { it.isEmpty }?.let { type.id to it } }.toMap()
        if ((missed.put(player.uniqueId, now) ?: emptyMap()) != now) views.refresh(player)
    }

    override fun refresh(player: Player) = views.refresh(player)

    override fun forget(player: Player) {
        missed.remove(player.uniqueId)
    }
}

/** The items of items.yml as each player sees them, with VersatiaModule-ItemViews: their name, lore and tooltip style rendered for that player. */
@ConditionalOnPlugin("VersatiaModule-ItemViews")
@LocalBean
internal class ItemsView(private val views: ItemViews, private val bridge: ViewsBridge, private val types: ItemTypes, private val looks: ItemLooks) : ItemView {
    override fun look(item: ItemStack, viewer: Player, context: Any?): ItemLook? {
        val type = types.typeOf(item) ?: return null
        val reader = Reader(viewer, context, bridge.unmetOf(viewer, type))
        return ItemLook(looks.nameFor(item, type, reader), looks.loreFor(item, type, reader), looks.tooltipStyleFor(item, reader))
    }

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = views.register(types.typeKey, this)
}
