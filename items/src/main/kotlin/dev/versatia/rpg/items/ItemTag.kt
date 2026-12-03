package dev.versatia.rpg.items

import dev.versatia.messages.Messages
import dev.versatia.text.ArgumentTag
import dev.versatia.text.Arguments
import dev.versatia.text.ServerTag
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.Context
import net.kyori.adventure.text.minimessage.tag.Tag
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue
import org.bukkit.Material

/**
 * The tag `<item:friend_sword>` of every plugin's texts: the name of a type of items.yml as players read it, or of a
 * Minecraft item, `<item:minecraft:iron_sword>`, in the player's language.
 */
@ServerTag("item")
internal class ItemTag(private val items: ItemsImpl, private val messages: Messages) : ArgumentTag {
    override fun resolve(arguments: ArgumentQueue, context: Context, values: Arguments): Tag {
        val first = arguments.popOr("<$NAME> names an item: <$NAME:short_sword> or <$NAME:minecraft:iron_sword>").value()
        val id = if (first == MINECRAFT && arguments.hasNext()) "$first:${arguments.pop().value()}" else first
        return Tag.selfClosingInserting(nameOf(id) ?: throw IllegalArgumentException("<$NAME:$id> names no item; $NAMING"))
    }

    private fun nameOf(id: String): Component? = when {
        id.startsWith("$MINECRAFT:") -> Material.matchMaterial(id)?.takeIf { it.isItem && !it.isAir }?.let { Component.translatable(it.translationKey()) }
        id in items.types -> messages["item.$id.name"].get()
        else -> null
    }

    companion object {
        private const val NAME = "item"
        const val MINECRAFT = "minecraft"
        const val NAMING = "an item is a type of items.yml, such as friend_sword, or minecraft: and a Minecraft item, such as minecraft:dirt"
    }
}
