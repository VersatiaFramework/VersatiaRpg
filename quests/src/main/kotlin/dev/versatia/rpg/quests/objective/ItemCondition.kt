package dev.versatia.rpg.quests.objective

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.items.Items
import dev.versatia.rpg.quests.ConditionProgress
import dev.versatia.rpg.quests.ObjectiveCondition
import dev.versatia.rpg.quests.QuestValue
import dev.versatia.rpg.quests.QuestsPlugin
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/** Items an objective asks for: [amount] of the type [typeId] of VersatiaRpg-Items, or plain ones of [material]; taken when [consume]. */
internal data class ItemTarget(val typeId: String?, val material: Material?, val amount: Int, val consume: Boolean)

/** What the condition `item` needs of VersatiaRpg-Items: a bean with that plugin on the server, [NoItems] without it. */
internal interface ItemsLink {
    fun exists(typeId: String): Boolean

    fun isOf(item: ItemStack, typeId: String): Boolean

    fun nameOf(typeId: String): Component
}

/** Without VersatiaRpg-Items on the server: plain items alone. */
internal object NoItems : ItemsLink {
    override fun exists(typeId: String) = false

    override fun isOf(item: ItemStack, typeId: String) = false

    override fun nameOf(typeId: String): Component = Component.text(typeId)
}

@ConditionalOnPlugin("VersatiaRpg-Items")
@LocalBean
internal class ItemsBridge(private val items: Items) : ItemsLink {
    override fun exists(typeId: String) = typeId in items.types

    override fun isOf(item: ItemStack, typeId: String) = items.typeOf(item)?.id == typeId

    override fun nameOf(typeId: String) = items.create(typeId).effectiveName()
}

/**
 * The condition `item: friend_sword` (a type of VersatiaRpg-Items' items.yml) or `item: minecraft:carrot` (plain items,
 * with no data of their own), with `amount` and `consume`: the items in the player's inventory without the armour.
 */
@LocalBean
internal class ItemCondition(private val items: ItemsLink = NoItems) : ObjectiveCondition<ItemTarget> {
    override val keys = listOf(AMOUNT, CONSUME)

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: QuestsPlugin, registry: ConditionRegistry) = registry.add(plugin, NAME, this)

    override fun read(value: QuestValue): ItemTarget {
        val item = value[NAME]
        val id = item.string()
        val consume = value[CONSUME].takeUnless { it.isAbsent }?.boolean() ?: false
        if (id.startsWith("minecraft:")) {
            val material = Material.matchMaterial(id)?.takeIf { it.isItem && !it.isAir } ?: item.fail("is \"$id\", which names no item")
            return ItemTarget(null, material, amountOf(value), consume)
        }
        if (!items.exists(id)) item.fail("is \"$id\", which names no item: write a plain one as minecraft:carrot, or a type of VersatiaRpg-Items")
        return ItemTarget(id, null, amountOf(value), consume)
    }

    override fun progress(player: Player, value: ItemTarget) =
        ConditionProgress(player.inventory.storageContents.filterNotNull().filter { matches(it, value) }.sumOf { it.amount }, value.amount)

    override fun consume(player: Player, value: ItemTarget) {
        if (!value.consume) return
        var left = value.amount
        val inventory = player.inventory
        for ((slot, item) in inventory.storageContents.withIndex()) {
            if (left == 0) break
            if (item == null || !matches(item, value)) continue
            val taken = minOf(left, item.amount)
            inventory.setItem(slot, item.subtract(taken).takeUnless { it.isEmpty })
            left -= taken
        }
    }

    override fun describe(value: ItemTarget) = value.typeId?.let(items::nameOf) ?: Component.translatable(requireNotNull(value.material).translationKey())

    private fun matches(item: ItemStack, value: ItemTarget) = !item.isEmpty &&
        if (value.typeId != null) items.isOf(item, value.typeId) else item.isSimilar(ItemStack.of(requireNotNull(value.material)))

    private companion object {
        const val NAME = "item"
        const val CONSUME = "consume"
    }
}
