package dev.versatia.rpg.characters

import dev.versatia.rpg.characters.session.CharacterSessions
import dev.versatia.text.ArgumentTag
import dev.versatia.text.Arguments
import dev.versatia.text.ServerTag
import dev.versatia.text.require
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.Context
import net.kyori.adventure.text.minimessage.tag.Tag
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue
import org.bukkit.entity.Player

/** The tag `<class>` of every plugin's texts: the class of the character the argument `player` plays, as players read it (`class.unassigned` while it has none); nothing in the lobby. */
@ServerTag("class")
internal class ClassTag(private val sessions: CharacterSessions, private val texts: CharacterTexts) : ArgumentTag {
    override fun resolve(arguments: ArgumentQueue, context: Context, values: Arguments): Tag =
        Tag.selfClosingInserting(sessions.active(values.require<Player>("player"))?.let { texts.className(it.classId) } ?: Component.empty())
}
