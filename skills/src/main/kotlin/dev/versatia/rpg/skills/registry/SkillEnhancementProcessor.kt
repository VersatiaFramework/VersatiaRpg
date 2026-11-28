package dev.versatia.rpg.skills.registry

import dev.versatia.EnhancementContext
import dev.versatia.EnhancementProcessor
import dev.versatia.LifecycleEvent
import dev.versatia.StateKey
import dev.versatia.di.BeanResolver
import dev.versatia.engine.descriptor.ClassTarget
import dev.versatia.engine.descriptor.EnhancedElement
import dev.versatia.engine.descriptor.Parameter
import dev.versatia.failure
import dev.versatia.messages.Messages
import dev.versatia.rpg.skills.SkillAction
import dev.versatia.rpg.skills.Skills
import dev.versatia.rpg.skills.SkillsImpl
import dev.versatia.targetAs
import dev.versatia.text.Text
import dev.versatia.util.config.ConfigurationValueException

/**
 * Registers the `@Skill` beans of a plugin with VersatiaRpg-Skills once its beans exist, reads their icons again at
 * every reload of the plugin, and withdraws them when it stops: the registration is an entry of the plugin's state,
 * closed when that state goes, whether the plugin stops or its start fails. Loaded by VersatiaCore through the class
 * loader of the plugin using the annotation, which reaches this class through `softdepend: [VersatiaRpg-Skills]`.
 */
class SkillEnhancementProcessor : EnhancementProcessor {
    override fun process(elements: List<EnhancedElement>, context: EnhancementContext) = when (context.event) {
        LifecycleEvent.START -> context.onPluginEnhanced { register(elements, context) }
        // Once the plugin's messages are reloaded too, which its bean session does when every processor has run
        LifecycleEvent.RELOAD -> context.onPluginEnhanced { context.onPluginEnhanced { reread(context) } }
        LifecycleEvent.STOP -> Unit
    }

    private fun register(elements: List<EnhancedElement>, context: EnhancementContext) {
        val beans = context.state[BeanResolver.KEY]
            ?: throw context.failure("${elements.first().target.className} is a @Skill, but the plugin has no bean container; extend VersatiaPlugin")
        val (skills, messages, text) = beans.resolve("@Skill", listOf(Skills::class, Messages::class, Text::class).map { Parameter(it.java.name) })
        val impl = skills as? SkillsImpl
            ?: throw context.failure("the Skills bean is ${skills.javaClass.name}, not the one of VersatiaRpg-Skills")
        val actions = elements.map { actionOf(it, beans, context) }
        val looks = looksOf(context, actions.map { it.first })
        val registered = actions.map { (id, action) -> RegisteredSkill(id, context.plugin.name, action, messages as Messages, text as Text, looks.getValue(id)) }
        checkNames(registered, context)
        try {
            impl.register(registered)
        } catch (e: IllegalArgumentException) {
            throw context.failure(e.message ?: "its skills conflict with others", e)
        }
        context.state.getOrPut(REGISTERED) { Registered(impl, context.plugin.name, registered) }
    }

    private fun reread(context: EnhancementContext) {
        val registered = context.state[REGISTERED] ?: return
        val looks = looksOf(context, registered.skills.map { it.id })
        checkNames(registered.skills, context)
        registered.skills.forEach { it.look = looks.getValue(it.id) }
        registered.impl.restyled()
    }

    private fun actionOf(element: EnhancedElement, beans: BeanResolver, context: EnhancementContext): Pair<String, SkillAction> {
        val target = element.targetAs<ClassTarget>(this)
        val action = beans.instanceOf(target.className) as? SkillAction
            ?: throw context.failure("${target.className} is a @Skill, but does not implement ${SkillAction::class.java.name}")
        val id = element.annotation.arguments["id"] as? String ?: ""
        if (!ID.matches(id)) throw context.failure("@Skill(\"$id\") on ${target.className}: an id is lower-case letters, digits, _ and -, such as whirlwind")
        return id to action
    }

    private fun looksOf(context: EnhancementContext, ids: List<String>) = try {
        Icons.looksOf(context.plugin, ids)
    } catch (e: ConfigurationValueException) {
        throw context.failure(e.message ?: "the icons of its skills cannot be read", e)
    }

    private fun checkNames(skills: List<RegisteredSkill>, context: EnhancementContext) {
        val nameless = skills.firstOrNull { !it.hasName() } ?: return
        throw context.failure("the plugin's messages have no \"${nameless.nameKey}\" for the skill \"${nameless.id}\"; add its name, such as skill: { ${nameless.id}: { name: \"Whirlwind\" } }")
    }

    /** What a plugin registered, withdrawn when its state goes. */
    private class Registered(val impl: SkillsImpl, private val owner: String, val skills: List<RegisteredSkill>) : AutoCloseable {
        override fun close() = impl.withdraw(owner)
    }

    private companion object {
        val REGISTERED = StateKey<Registered>("skills")
        val ID = Regex("[a-z0-9_-]+")
    }
}
