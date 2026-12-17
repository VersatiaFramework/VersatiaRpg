package dev.versatia.rpg.skills

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.VersatiaEnhancement
import dev.versatia.di.LocalBean

/**
 * Adds a skill to the skill bar of VersatiaRpg-Skills: `@Skill("whirlwind") class Whirlwind(...) : SkillAction`. The
 * class implements [SkillAction] and is a local bean of its plugin, so its constructor is injected. VersatiaRpg-Skills
 * owns everything around it: its icon on the bar, skill mode, the key that uses it, its cooldown and the events; which
 * players know it is up to the plugins calling [Skills.grant], such as a server's glue.
 *
 * The annotation carries `@ConditionalOnPlugin("VersatiaRpg-Skills")`: on a server without VersatiaRpg-Skills the
 * class is skipped and never loaded, so the plugin lists VersatiaRpg-Skills under `softdepend:` and compiles against
 * it with `compileOnly`.
 *
 * [id] names the skill on the server: lower-case letters, digits, `_` and `-`, one plugin per id. The plugin's own
 * files describe it: its messages hold the name, `skill.<id>.name`, required, and the lore, `skill.<id>.lore`; the
 * icon, `material`, required, and the models of the server's resource pack, `model`, `cooldown-model` and
 * `unusable-model` (see [SkillAction.equipped]), `unaffordable-model` (see [SkillAction.affordable]) and `active-model` (see [SkillAction.active]), is at the top of the skill's own file, `skills/<id>.yml` of the plugin's data folder, when the plugin keeps a file per skill, and
 * under `skills.<id>` of its config.yml otherwise. Both are read again at every reload of the plugin.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@ConditionalOnPlugin("VersatiaRpg-Skills")
@LocalBean
@VersatiaEnhancement(SkillProcessors.SKILL, enhancementPhase = Phase.PLUGIN_RELOAD_OR_START)
annotation class Skill(val id: String)

/** The processors of VersatiaRpg-Skills, by name: the descriptor of a contributing plugin names them. */
object SkillProcessors {
    const val SKILL = "dev.versatia.rpg.skills.registry.SkillEnhancementProcessor"
}
