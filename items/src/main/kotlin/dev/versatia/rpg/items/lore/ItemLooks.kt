package dev.versatia.rpg.items.lore

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Message
import dev.versatia.messages.Messages
import dev.versatia.rpg.items.ItemType
import dev.versatia.rpg.items.ItemTypes
import dev.versatia.rpg.items.LoreView
import dev.versatia.rpg.items.characters.CharactersLink
import dev.versatia.rpg.items.characters.NoCharacters
import dev.versatia.rpg.items.config.CatalogMapper
import dev.versatia.rpg.items.config.ItemSettings
import dev.versatia.rpg.items.config.LoreOrder
import dev.versatia.rpg.items.config.LoreSettings
import dev.versatia.rpg.items.config.Unusable
import dev.versatia.rpg.items.requirement.Requirements
import dev.versatia.rpg.items.requirement.Unmet
import dev.versatia.rpg.items.stats.NoStats
import dev.versatia.rpg.items.stats.StatsLink
import dev.versatia.rpg.items.views.NoViews
import dev.versatia.rpg.items.views.ViewsLink
import dev.versatia.text.Argument
import dev.versatia.text.Text
import dev.versatia.text.arg
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.AttackRange
import io.papermc.paper.datacomponent.item.Equippable
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers
import io.papermc.paper.datacomponent.item.ItemLore
import java.math.BigDecimal
import java.math.RoundingMode
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.JoinConfiguration
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.format.Style
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/** Who a lore is rendered for, the window they see it in, and what they miss of the item's requirements (null for nothing). */
internal class Reader(override val viewer: Player?, override val context: Any?, val unmet: Unmet?) : LoreView

/**
 * How items of items.yml look: the name of their type and the hooks of other plugins, the model of items.yml, and the
 * lore laid out by config.yml from Items' parts and those of other plugins, every line in the style `itemLore` and in
 * the scopes other plugins' scope hooks give the item; no attribute of their material is left, nor its effect. Without
 * VersatiaModule-ItemViews the lore is written on the item, the same for every player. With it the item carries none:
 * [nameFor] and [loreFor] render both for each player, in the variant `lore.unusable` names for a player who misses a
 * requirement.
 */
@LocalBean
internal class ItemLooks(
    private val types: ItemTypes,
    private val settings: ItemSettings,
    private val lore: LoreSettings,
    private val extensions: LoreExtensions,
    private val requirements: Requirements,
    private val messages: Messages,
    private val text: Text,
    private val characters: CharactersLink = NoCharacters,
    private val stats: StatsLink = NoStats,
    private val views: ViewsLink = NoViews,
) {
    /** [item] as its type makes it look now, null when it looks so already or is of no type. */
    fun refreshed(item: ItemStack?): ItemStack? {
        if (item == null) return null
        val type = types.typeOf(item) ?: return null
        val refreshed = if (item.type == type.material) item.clone() else item.withType(type.material)
        dress(refreshed, type)
        return refreshed.takeUnless { it.type == item.type && it.isSimilar(item) }
    }

    /** The name of [item], of [type], as [reader] sees it; on any thread. */
    fun nameFor(item: ItemStack, type: ItemType, reader: Reader): Component {
        val name = extensions.nameHooks.fold(messages["item.${type.id}.name"].get()) { name, hook -> hook.name(item, name, reader) }
        return wholeScopeOf(reader)?.let { text.parse("<$it>{name}</$it>", arg("name", name)) } ?: name
    }

    /** The lore of [item], of [type], as [reader] sees it; on any thread. */
    fun loreFor(item: ItemStack, type: ItemType, reader: Reader): List<Component> {
        val frame = Frame(extensions.scopeHooks.mapNotNull { hook -> hook.scope(item, reader)?.also(::checkScope) }, wholeScopeOf(reader))
        return layOut(lore.order, { id -> messages.getOrNull("lore.header.$id")?.let { frame.lines(it) }.orEmpty() }) { id ->
            when (id) {
                LoreOrder.DESCRIPTION -> messages.getOrNull("item.${type.id}.lore")?.let { frame.lines(it) }.orEmpty() + types.descriptionOf(item).map { frame.line(it) }
                LoreOrder.STATS -> kindLines(type, frame) + statLines(item, type, frame)
                LoreOrder.REQUIREMENTS -> requirementLines(type, reader, frame)
                else -> extensions.part(id)?.lines(item, reader)?.map { frame.line(it) }.orEmpty()
            }
        }
    }

    private fun dress(item: ItemStack, type: ItemType) {
        item.setData(DataComponentTypes.ITEM_NAME, nameFor(item, type, WRITTEN))
        if (views.onServer) item.resetData(DataComponentTypes.LORE) else item.setData(DataComponentTypes.LORE, ItemLore.lore(loreFor(item, type, WRITTEN)))
        val model = types.idOf(type.model, item)
        if (model != null) item.setData(DataComponentTypes.ITEM_MODEL, model) else item.resetData(DataComponentTypes.ITEM_MODEL)
        item.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.itemAttributes().build())
        val equippable = equippableOf(type, types.idOf(type.equipment, item))
        if (equippable != null) item.setData(DataComponentTypes.EQUIPPABLE, equippable) else item.resetData(DataComponentTypes.EQUIPPABLE)
        val range = type.attackRange
        if (range != null) item.setData(DataComponentTypes.ATTACK_RANGE, attackRangeOf(range)) else item.resetData(DataComponentTypes.ATTACK_RANGE)
    }

    /** [range] with the margin and the creative reach of vanilla's spears. */
    private fun attackRangeOf(range: ClosedFloatingPointRange<Double>) = AttackRange.attackRange()
        .minReach(range.start.toFloat())
        .maxReach(range.endInclusive.toFloat())
        .minCreativeReach(range.start.toFloat())
        .maxCreativeReach((range.endInclusive + CREATIVE_REACH).toFloat().coerceAtMost(64f))
        .hitboxMargin(0.125f)
        .mobFactor(0.5f)
        .build()

    /**
     * How an item of [type] is worn: in the type's slot when its material is worn elsewhere or not at all, showing
     * [equipment] with its material's equip sound; null for its material's own way.
     */
    private fun equippableOf(type: ItemType, equipment: NamespacedKey?): Equippable? {
        if (equipment == null && (type.slot !in WORN || type.material.equipmentSlot == type.slot)) return null
        val equippable = Equippable.equippable(type.slot)
        equipment?.let { equippable.assetId(it) }
        ItemStack.of(type.material).getData(DataComponentTypes.EQUIPPABLE)?.takeIf { it.slot() == type.slot }?.let { equippable.equipSound(it.equipSound()) }
        return equippable.build()
    }

    /** The scope of the whole item's variant, for a reader who misses a requirement while `lore.unusable` is `item`. */
    private fun wholeScopeOf(reader: Reader) = UNUSABLE_ITEM.takeIf { lore.unusable == Unusable.ITEM && reader.unmet?.isEmpty == false }

    /** What the item is, the first lines of the part stats: the type's own `item.<id>.kind`, else its slot's `lore.kind.<slot>`. */
    private fun kindLines(type: ItemType, frame: Frame) =
        (messages.getOrNull("item.${type.id}.kind") ?: messages.getOrNull("lore.kind.${type.slot.name.lowercase()}"))?.let { frame.lines(it) }.orEmpty()

    private fun statLines(item: ItemStack, type: ItemType, frame: Frame): List<Component> {
        if (!stats.onServer) return emptyList()
        val given = types.statsOf(item, type)
        val added = given.add
            .filter { (stat, amount) -> amount != 0.0 && stat !in lore.hiddenStats && stats.knows(stat) }
            .flatMap { (stat, amount) ->
                val message = messages.getOrNull("lore.stat.${stat.namespace}.${stat.key}") ?: messages["lore.stat-line"]
                frame.lines(message, arguments = arrayOf(arg("stat", stats.nameOf(stat)), arg("value", plain(amount)), arg("percent", plain(amount * 100))))
            }
        val multiplied = given.multipliers
            .filter { (stat, fraction) -> fraction != 0.0 && stat !in lore.hiddenStats && stats.knows(stat) }
            .flatMap { (stat, fraction) ->
                val message = messages.getOrNull("lore.multiplier.${stat.namespace}.${stat.key}") ?: messages["lore.multiplier-line"]
                val percent = (if (fraction > 0) "+" else "") + plain(fraction * 100)
                frame.lines(message, arguments = arrayOf(arg("stat", stats.nameOf(stat)), arg("percent", percent)))
            }
        return added + multiplied
    }

    /** The requirements of [type], those [reader] misses in the style `unmetRequirement` while `lore.unusable` is `requirements`. */
    private fun requirementLines(type: ItemType, reader: Reader, frame: Frame): List<Component> {
        val required = type.requirements
        val unmet = reader.unmet ?: Unmet()
        fun variantOf(missed: Boolean) = UNMET_REQUIREMENT.takeIf { missed && lore.unusable == Unusable.REQUIREMENTS }
        return buildList {
            required.level?.let { addAll(frame.lines(messages["lore.requirement.level"], variantOf(unmet.level), arrayOf(arg("level", it)))) }
            if (required.classes.isNotEmpty()) {
                val classes = Component.join(JoinConfiguration.commas(true), required.classes.map(characters::className))
                addAll(frame.lines(messages["lore.requirement.classes"], variantOf(unmet.classes), arrayOf(arg("classes", classes))))
            }
            for ((stat, least) in required.stats) {
                val arguments = arrayOf(arg("stat", stats.nameOf(stat)), arg("amount", plain(least)), arg("percent", plain(least * 100)))
                addAll(frame.lines(messages["lore.requirement.stat"], variantOf(stat in unmet.stats), arguments))
            }
            for ((kind, lines) in requirements.otherLines(type, reader)) addAll(lines.map { frame.line(it, variantOf(kind in unmet.kinds)) })
        }
    }

    /**
     * The scopes the lines of one lore stand in, outermost first: the lore's own style, the [item]'s scopes from the
     * scope hooks, then a variant: the [whole] item's, or a line's own when the whole item has none.
     */
    private inner class Frame(private val item: List<String>, private val whole: String?) {
        /** The look of the lore's style and the item's scopes, which a line of another plugin takes beneath its own formatting. */
        private val look by lazy { lookOf(template(PROBE, null)) }

        /** The lines of [message], each in this frame. */
        fun lines(message: Message, variant: String? = null, arguments: Array<Argument> = emptyArray()) =
            message.raw.split('\n').map { text.parse(template(it, variant), *arguments) }

        /**
         * A line of another plugin: its own formatting wins, and the frame's look fills only what it leaves open, as a
         * parent does in Adventure; in a variant the variant's look wins, as a style holding a value alone does.
         */
        fun line(line: Component, variant: String? = null) =
            if ((whole ?: variant) == null) Component.text().style(look).append(line).build() else text.parse(template("{line}", variant), arg("line", line))

        private fun template(line: String, variant: String?): String {
            val scopes = listOf(STYLE) + item + listOfNotNull(whole ?: variant)
            return scopes.joinToString("") { "<$it>" } + line + scopes.asReversed().joinToString("") { "</$it>" }
        }
    }

    /** The look a text takes from [template]: the colour, decorations and font its tags give, merged down to the text. */
    private fun lookOf(template: String): Style {
        var part = text.parse(template)
        var look = part.style()
        while (part.children().size == 1 && (part as? TextComponent)?.content().isNullOrEmpty()) {
            part = part.children().single()
            look = look.merge(part.style())
        }
        return look
    }

    private fun checkScope(scope: String) = require(SCOPE.matches(scope)) { "A scope hook gave \"$scope\", which is not a name of a style; a style's name is letters, digits, _ or -, such as tier4" }

    /** Every type needs its name, so a missing one fails the start or the reload instead of an item. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun checkNames() {
        val missing = settings.catalog.types.keys.filter { "item.$it.name" !in messages }
        check(missing.isEmpty()) { "messages/items.yml has no name for the types $missing of items.yml; add item.${missing.first()}.name: \"...\" under item:" }
    }

    private companion object {
        /** The style of every line of the lore, VersatiaRpg-Items' own, so that no line shows in vanilla's purple italic. */
        const val STYLE = "itemLore"

        /** The style of an item a player misses a requirement of, with `lore.unusable: item`: its name and every line. */
        const val UNUSABLE_ITEM = "unusableItem"

        /** The style of a requirement a player misses, with `lore.unusable: requirements`. */
        const val UNMET_REQUIREMENT = "unmetRequirement"

        /** A text to read a style's look from. */
        const val PROBE = "x"

        /** How much further a player in creative mode reaches with an item of a range of its own, as with a spear. */
        const val CREATIVE_REACH = 2.0

        val SCOPE = Regex("[A-Za-z0-9_-]+")

        val WORN = CatalogMapper.WORN

        /** The lore written on the item: it has no viewer, every player reads it. */
        val WRITTEN = Reader(null, null, null)

        fun plain(number: Double): String = BigDecimal.valueOf(number).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
}
