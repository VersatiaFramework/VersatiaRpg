package dev.versatia.rpg.skills.registry

import dev.versatia.messages.Messages
import dev.versatia.rpg.skills.SkillAction
import dev.versatia.text.Presentable
import dev.versatia.text.Text
import dev.versatia.text.presentation
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.NamespacedKey

/**
 * A skill a plugin registered with `@Skill`: [action] is its bean; its name and lore come from that plugin's
 * [messages], its [look] from the skill's own file or that plugin's config.yml (see [Icons]), read at its start and at
 * each of its reloads.
 */
internal class RegisteredSkill(
    val id: String,
    /** The name of the plugin that registered it. */
    val owner: String,
    val action: SkillAction,
    private val messages: Messages,
    private val text: Text,
    var look: SkillLook,
) {
    val nameKey get() = "skill.$id.name"

    fun hasName() = nameKey in messages

    fun name(): Component = messages[nameKey].get()

    /** The lines of `skill.<id>.lore`, each in the style `skillLore`, so that none shows in vanilla's purple italic. */
    fun lore(): List<Component> = messages.getOrNull("skill.$id.lore")?.raw?.split('\n')?.map { text.parse("<$LORE_STYLE>$it</$LORE_STYLE>") }.orEmpty()
}

/** The style of every line of a skill's lore on its icon. */
internal const val LORE_STYLE = "skillLore"

/**
 * What the top of a skill's file says of it: its [icon] while it is ready, [cooldownModel] of the resource pack while it
 * cools down, if any, [unusableModel] while the player does not hold what it needs, if any, [activeModel] while it is
 * switched on, if any, [unaffordableModel] while the player lacks what it costs, if any, and the [places] it may be
 * used in.
 */
internal class SkillLook(
    val icon: Icon,
    val cooldownModel: NamespacedKey?,
    val places: Places = Places.SERVER,
    val unusableModel: NamespacedKey? = null,
    val activeModel: NamespacedKey? = null,
    val unaffordableModel: NamespacedKey? = null,
)

/**
 * Whether a skill may be used under water and in the air, as `use-underwater` and `use-in-air` at the top of its file
 * say, null where its file names none and the server's config.yml decides.
 */
internal class Places(val underwater: Boolean?, val inAir: Boolean?) {
    companion object {
        /** A skill whose file names neither: config.yml decides both. */
        val SERVER = Places(null, null)
    }
}

/** An item as a config.yml names it: its [material], and the [model] of the server's resource pack it shows, if any. */
internal class Icon(val material: Material, val model: NamespacedKey?)

/** A skill in text: `{skill}` its name, `{skill.id}` its id; it takes the style `skill` where the server defines one. */
internal class SkillArgument(private val skill: RegisteredSkill) : Presentable {
    override fun presentation() = presentation {
        component { skill.name() }
        property("id") { skill.id }
    }

    override val style = "skill"
}
