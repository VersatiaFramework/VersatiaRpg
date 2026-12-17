package dev.versatia.rpg.skills.bar

import dev.versatia.di.LocalBean
import dev.versatia.rpg.skills.config.SkillSettings
import dev.versatia.rpg.skills.event.SkillIconShowEvent
import dev.versatia.rpg.skills.registry.Icon
import dev.versatia.rpg.skills.registry.LORE_STYLE
import dev.versatia.rpg.skills.registry.RegisteredSkill
import dev.versatia.text.Text
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers
import io.papermc.paper.datacomponent.item.ItemLore
import kotlin.time.Duration
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.format.Style
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.Plugin

/**
 * The icons of skills on the bar: an item of the skill's look, named and described by its plugin's messages, with the
 * lines listeners of [SkillIconShowEvent] add for its player and the name, the model and the tooltip style they set, and marked in its persistent data with the skill's id.
 * While the skill cools down the icon takes its cooldown look, and its count is the seconds left; a ready skill whose
 * player does not hold what it needs takes its unusable look, and one switched on takes its active look. A skill that
 * charges ([SkillAction.charge][dev.versatia.rpg.skills.SkillAction.charge]) shows its charge as the bar of a damaged
 * tool under its cooldown look, and glints once full. An icon gives no attributes.
 */
@LocalBean
internal class SkillIcons(plugin: Plugin, private val settings: SkillSettings, private val text: Text) {
    private val skillKey = NamespacedKey(plugin, "skill")
    private val coolingKey = NamespacedKey(plugin, "cooling")
    private val unusableKey = NamespacedKey(plugin, "unusable")
    private val activeKey = NamespacedKey(plugin, "active")
    private val chargeKey = NamespacedKey(plugin, "charge")

    /** The id of the skill [item] is the icon of, null for any other item. */
    fun skillOf(item: ItemStack?): String? =
        item?.takeUnless { it.isEmpty }?.persistentDataContainer?.get(skillKey, PersistentDataType.STRING)

    /** The icon of [skill] for the bar of [player], cooling down for [left], or ready when it is null. */
    fun icon(player: Player, skill: RegisteredSkill, left: Duration?): ItemStack {
        val look = skill.look
        val active = isActive(player, skill, left)
        val unusable = !active && isUnusable(player, skill, left)
        val charge = chargeOf(player, skill, left)
        val cooling = left != null || (charge != null && charge < CHARGE_STEPS)
        val shape = when {
            active -> look.activeModel?.let { Icon(look.icon.material, it) } ?: look.icon
            cooling -> look.cooldownModel?.let { Icon(look.icon.material, it) } ?: settings.cooldownIcon
            unusable -> Icon(look.icon.material, look.unusableModel)
            else -> look.icon
        }
        val item = ItemStack.of(shape.material)
        // A stack of more than one item cannot be damaged
        if (item.hasData(DataComponentTypes.MAX_DAMAGE)) item.unsetData(DataComponentTypes.MAX_DAMAGE)
        if (item.hasData(DataComponentTypes.DAMAGE)) item.unsetData(DataComponentTypes.DAMAGE)
        item.setData(DataComponentTypes.MAX_STACK_SIZE, if (charge == null) MOST else 1)
        // A skill that charges shows it as the bar of a damaged tool, which only a stack of one item may have
        if (charge != null && charge < CHARGE_STEPS) {
            item.setData(DataComponentTypes.MAX_DAMAGE, CHARGE_STEPS)
            item.setData(DataComponentTypes.DAMAGE, CHARGE_STEPS - charge)
        }
        if (charge == CHARGE_STEPS) item.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)
        // A goat horn would name its instrument in the tooltip
        if (item.hasData(DataComponentTypes.INSTRUMENT)) item.unsetData(DataComponentTypes.INSTRUMENT)
        val shown = SkillIconShowEvent(player, skill.id, shape.model, skill.name()).also { it.callEvent() }
        item.setData(DataComponentTypes.ITEM_NAME, shown.name)
        val loreLook = if (shown.linesAbove.isEmpty() && shown.lines.isEmpty()) Style.empty() else lookOf(text.parse("<$LORE_STYLE>$PROBE</$LORE_STYLE>"))
        fun List<Component>.inLoreLook() = map { Component.text().style(loreLook).append(it).build() }
        val lore = shown.linesAbove.inLoreLook() + skill.lore() + shown.lines.inLoreLook()
        if (lore.isNotEmpty()) item.setData(DataComponentTypes.LORE, ItemLore.lore(lore))
        shown.model?.let { item.setData(DataComponentTypes.ITEM_MODEL, it) }
        shown.tooltipStyle?.let { item.setData(DataComponentTypes.TOOLTIP_STYLE, it) }
        item.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.itemAttributes().build())
        item.editPersistentDataContainer { data ->
            data.set(skillKey, PersistentDataType.STRING, skill.id)
            if (left != null) data.set(coolingKey, PersistentDataType.BOOLEAN, true)
            if (unusable) data.set(unusableKey, PersistentDataType.BOOLEAN, true)
            if (active) data.set(activeKey, PersistentDataType.BOOLEAN, true)
            if (charge != null) data.set(chargeKey, PersistentDataType.INTEGER, charge)
        }
        item.amount = countOf(left)
        return item
    }

    /** [icon], an icon of [skill] on the bar of [player], as it shows [left] now: a new item for its slot, null when it shows that already. */
    fun update(player: Player, icon: ItemStack, skill: RegisteredSkill, left: Duration?): ItemStack? {
        val data = icon.persistentDataContainer
        val active = isActive(player, skill, left)
        if (data.has(coolingKey) != (left != null) || data.has(activeKey) != active || data.has(unusableKey) != (!active && isUnusable(player, skill, left)) ||
            data.get(chargeKey, PersistentDataType.INTEGER) != chargeOf(player, skill, left))
            return icon(player, skill, left)
        val count = countOf(left)
        return if (icon.amount == count) null else icon.clone().also { it.amount = count }
    }

    /** Whether the icon of [skill] shows that it is switched on for [player]. */
    private fun isActive(player: Player, skill: RegisteredSkill, left: Duration?) = left == null && skill.action.active(player)

    /** Whether the icon of [skill] shows that [player] does not hold what it needs: only a ready skill with a look for it. */
    private fun isUnusable(player: Player, skill: RegisteredSkill, left: Duration?) =
        left == null && skill.look.unusableModel != null && !skill.action.equipped(player)

    /**
     * The charge of [skill] for [player] in steps of the bar under its icon, [CHARGE_STEPS] when full; null for a skill
     * without a charge and while it cools down.
     */
    private fun chargeOf(player: Player, skill: RegisteredSkill, left: Duration?) =
        if (left != null) null else skill.action.charge(player)?.let { (it.coerceIn(0.0, 1.0) * CHARGE_STEPS).toInt() }

    /** The count of an icon: the seconds its cooldown has left, at most [MOST]; 1 for a ready skill. */
    private fun countOf(left: Duration?) = left?.let { secondsOf(it).coerceAtMost(MOST.toLong()).toInt() } ?: 1

    /** The look a text takes from a style's tag: the colour, decorations and font, merged down to the text. */
    private fun lookOf(parsed: Component): Style {
        var part = parsed
        var look = part.style()
        while (part.children().size == 1 && (part as? TextComponent)?.content().isNullOrEmpty()) {
            part = part.children().single()
            look = look.merge(part.style())
        }
        return look
    }

    private companion object {
        /** The most items a stack holds, and so the most seconds an icon counts. */
        const val MOST = 99

        /** How finely the bar under the icon of a charging skill shows its charge: the steps of a full charge. */
        const val CHARGE_STEPS = 100

        /** A text to read a style's look from. */
        const val PROBE = "x"
    }
}

/** The whole seconds a player reads of [left]: rounded up, so that a wait still going on never reads 0. */
internal fun secondsOf(left: Duration) = ((left.inWholeMilliseconds + 999) / 1000).coerceAtLeast(1)
