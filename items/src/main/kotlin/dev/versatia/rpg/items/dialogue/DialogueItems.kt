package dev.versatia.rpg.items.dialogue

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.npcs.dialogue.DialogueValue
import dev.versatia.npcs.dialogue.Talk
import dev.versatia.rpg.items.ItemTag.Companion.MINECRAFT
import dev.versatia.rpg.items.ItemTag.Companion.NAMING
import dev.versatia.rpg.items.ItemsImpl
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/** Items a dialogue gives, takes or asks for: [amount] of the type [typeId] of items.yml, or plain ones of [material]. */
internal data class WantedItems(val typeId: String?, val material: Material?, val amount: Int)

/** The inventory slots without the armour as the actions checked so far of one list leave them: `take` and `give` plan on it. */
internal class PlannedSlots(var slots: List<ItemStack?>)

/**
 * The items of the dialogues of VersatiaNpcs, written `friend_sword`, `minecraft:dirt` or `{item: friend_sword, amount: 2}`
 * in the actions `give` and `take` and the condition `item`; their texts name them with the server tag `<item:friend_sword>`.
 * A plain item is one of the material with no data of its own, such as a stack of dirt.
 */
@ConditionalOnPlugin("VersatiaNpcs")
@LocalBean
internal class DialogueItems(private val items: ItemsImpl, private val messages: Messages) {
    /** What [value] names, failing at its place for anything else. */
    fun read(value: DialogueValue): WantedItems {
        if (!value.isMap) return find(value.string(), 1) ?: value.fail("names no item; $NAMING")
        (value.keys - KEYS).firstOrNull()?.let { value[it].fail("is a key items do not have; they have: ${KEYS.joinToString()}") }
        val amount = value[AMOUNT].takeUnless { it.isAbsent }?.let { amount -> amount.int().also { if (it < 1) amount.fail("is not a number above 0") } } ?: 1
        val item = value[ITEM]
        return find(item.string(), amount) ?: item.fail("names no item; $NAMING")
    }

    fun nameOf(wanted: WantedItems): Component =
        wanted.typeId?.let { messages["item.$it.name"].get() } ?: Component.translatable(requireNotNull(wanted.material).translationKey())

    /** How many items [player] holds of [wanted], in their inventory without the armour. */
    fun count(player: Player, wanted: WantedItems) = player.inventory.storageContents.filterNotNull().filter { matches(it, wanted) }.sumOf { it.amount }

    /** The slots the checks of [talk]'s actions share, starting as the player's. */
    fun plannedOf(talk: Talk) = talk.plan(PlannedSlots::class) { PlannedSlots(talk.player.inventory.storageContents.map { it?.takeUnless(ItemStack::isEmpty)?.clone() }) }

    /** [slots] once [wanted] is taken out of them, or null while they hold fewer. */
    fun without(slots: List<ItemStack?>, wanted: WantedItems): List<ItemStack?>? {
        var left = wanted.amount
        val after = slots.map { item ->
            if (item == null || left == 0 || !matches(item, wanted)) return@map item
            val taken = minOf(left, item.amount)
            left -= taken
            item.asQuantity(item.amount - taken).takeUnless { it.isEmpty }
        }
        return after.takeIf { left == 0 }
    }

    /** The stacks giving [wanted], none fuller than its kind of item holds. */
    fun stacksOf(wanted: WantedItems): List<ItemStack> {
        val one = wanted.typeId?.let { items.create(it) } ?: ItemStack.of(requireNotNull(wanted.material))
        return (0 until wanted.amount step one.maxStackSize).map { given -> one.asQuantity(minOf(one.maxStackSize, wanted.amount - given)) }
    }

    /** Takes [wanted] out of the inventory of [player], who holds it. */
    fun take(player: Player, wanted: WantedItems) {
        var left = wanted.amount
        val inventory = player.inventory
        for ((slot, item) in inventory.storageContents.withIndex()) {
            if (left == 0) break
            if (item == null || !matches(item, wanted)) continue
            val taken = minOf(left, item.amount)
            inventory.setItem(slot, item.subtract(taken).takeUnless { it.isEmpty })
            left -= taken
        }
    }

    private fun matches(item: ItemStack, wanted: WantedItems) = !item.isEmpty &&
        if (wanted.typeId != null) items.typeOf(item)?.id == wanted.typeId else item.isSimilar(ItemStack.of(requireNotNull(wanted.material)))

    private fun find(id: String, amount: Int) = when {
        id.startsWith("$MINECRAFT:") -> Material.matchMaterial(id)?.takeIf { it.isItem && !it.isAir }?.let { WantedItems(null, it, amount) }
        id in items.types -> WantedItems(id, null, amount)
        else -> null
    }

    private companion object {
        const val ITEM = "item"
        const val AMOUNT = "amount"
        val KEYS = listOf(ITEM, AMOUNT)
    }
}

/**
 * The inventory slots [contents] once [stacks] are put into them as Inventory.addItem puts them, onto similar items, then
 * into empty slots; null when they do not fit.
 */
internal fun placed(contents: List<ItemStack?>, stacks: List<ItemStack>): List<ItemStack?>? {
    val slots = contents.map { it?.takeUnless(ItemStack::isEmpty)?.clone() }.toMutableList()
    for (stack in stacks) {
        var left = stack.amount
        for (slot in slots) {
            if (slot == null || !slot.isSimilar(stack)) continue
            val added = minOf(left, slot.maxStackSize - slot.amount).coerceAtLeast(0)
            slot.amount += added
            left -= added
        }
        for (index in slots.indices) {
            if (left == 0) break
            if (slots[index] != null) continue
            val put = minOf(left, stack.maxStackSize)
            slots[index] = stack.asQuantity(put)
            left -= put
        }
        if (left > 0) return null
    }
    return slots
}
