package dev.versatia.rpg.items

import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/** Who reads a lore being rendered, and where. */
interface LoreView {
    /** The player the lore is rendered for, null for the lore written on the item, which every player reads. */
    val viewer: Player?

    /**
     * What a plugin attached to the window [viewer] has open, through VersatiaModule-ItemViews (`views.attach`), such
     * as the window of a smith; null for none, and for the lore written on the item.
     */
    val context: Any?
}

/** A part of the lore of items, added with [Items.addPart]; implementations are named after the part and end in `Part`. */
fun interface ItemPart {
    /**
     * The lines of the part for [item], none to leave the part out with its header and the space before it. Called
     * whenever a lore is rendered, on any thread while VersatiaModule-ItemViews renders it for a player: cheap,
     * thread-safe, no I/O, reading only the item and [view].
     */
    fun lines(item: ItemStack, view: LoreView): List<Component>
}

/** A change to the name of items, added with [Items.addNameHook]. */
fun interface ItemNameHook {
    /**
     * The name of [item], where [name] is the type's name or what the hooks added before this one made of it. Called
     * like [ItemPart.lines]: on any thread, cheap, thread-safe.
     */
    fun name(item: ItemStack, name: Component, view: LoreView): Component
}

/**
 * A style around the whole lore of items, added with [Items.addScopeHook], such as their tier's: a scope of the server's
 * styles whose names (heading, label, accent) apply inside it, and whose own style the lines take beneath their own.
 */
fun interface ItemScopeHook {
    /**
     * The name of the style around every line of the lore of [item], null for none. Called like [ItemPart.lines]: on any
     * thread, cheap, thread-safe.
     */
    fun scope(item: ItemStack, view: LoreView): String?
}

/**
 * The tooltip style of items, added with [Items.addTooltipStyleHook], such as their tier's: a frame and a background of the
 * server's resource pack.
 */
fun interface ItemTooltipStyleHook {
    /**
     * The id of the tooltip style of [item], such as `rpg:tier_rare` for the sprites `tooltip/tier_rare_frame` and
     * `tooltip/tier_rare_background` of `rpg`, null for none. Called like [ItemPart.lines]: on any thread, cheap,
     * thread-safe; with no viewer for the style written on the item.
     */
    fun style(item: ItemStack, view: LoreView): Key?
}

/**
 * The model of items, added with [Items.addModelHook], such as a copy of their type's that moves for their tier. Server thread
 * only, for every look at an item: cheap.
 */
fun interface ItemModelHook {
    /**
     * The model of the server's resource pack [item] shows in place of [model], its type's as the hooks before changed it, such
     * as `rpg:sword_rare` for `rpg:sword`; null to leave it.
     */
    fun model(item: ItemStack, model: Key): Key?
}

/**
 * The equipment items show on the body, added with [Items.addEquipmentHook], such as a copy of their type's decorated for
 * their tier. Server thread only, for every look at an item: cheap.
 */
fun interface ItemEquipmentHook {
    /**
     * The equipment of the server's resource pack [item] shows worn in place of [equipment], its type's as the hooks before
     * changed it, such as `rpg:plate_rare` for `rpg:plate`; null to leave it.
     */
    fun equipment(item: ItemStack, equipment: Key): Key?
}

/**
 * A value items may be made with beside the parameters of their type, such as `quality:3` in `/items give`, added with
 * [Items.addParameter]. The plugin keeps it in the item's data itself, so [Items.parametersOf] lacks it. Server thread only.
 * Implementations end in `Parameter`.
 */
interface ItemParameter {
    /** The values it takes, in the order a command suggests them. */
    val values: List<String>

    /** Whether items of [type] may be made with it. */
    fun appliesTo(type: ItemType): Boolean

    /** Gives [item], being made, [value], one of [values]; called before ItemCreateEvent. An item made without it stays untouched. */
    fun apply(item: ItemStack, value: String)
}

/**
 * A kind of requirement written in the `requires` of items.yml beside level, classes and stats, such as `rank: noble`,
 * added with [Items.addRequirement]; [T] is what [read] makes of the value. Implementations end in `Requirement`.
 */
interface Requirement<T : Any> {
    /**
     * Reads the value under [key] of [section], the `requires` of one type; a wrong value throws a
     * ConfigurationValueException naming the fix, which fails the start or the reload that reads it.
     */
    fun read(section: ConfigurationSection, key: String): T

    /** Whether [player] meets [value]; called on the server thread. */
    fun isMet(player: Player, value: T): Boolean

    /** The lines of the requirement in the lore's part `requirements`; called like [ItemPart.lines]: on any thread, cheap, thread-safe. */
    fun lines(value: T, view: LoreView): List<Component>
}
