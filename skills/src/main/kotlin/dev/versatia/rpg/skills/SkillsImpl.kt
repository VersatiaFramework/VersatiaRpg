package dev.versatia.rpg.skills

import dev.versatia.VersatiaEngine
import dev.versatia.checkPrimaryThread
import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.skills.bar.SkillBar
import dev.versatia.rpg.skills.bar.SkillIcons
import dev.versatia.rpg.skills.event.SkillGrantedEvent
import dev.versatia.rpg.skills.event.SkillRevokedEvent
import dev.versatia.rpg.skills.registry.RegisteredSkill
import dev.versatia.rpg.skills.registry.SkillRegistry
import dev.versatia.rpg.skills.store.SkillSets
import dev.versatia.rpg.skills.use.SkillUses
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.toJavaDuration
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/** The [Skills] of the server, and the door through which the plugins' skills come and go. */
@ExposeSingleton
internal class SkillsImpl(
    private val registry: SkillRegistry,
    private val sets: SkillSets,
    private val bar: SkillBar,
    private val uses: SkillUses,
    private val icons: SkillIcons,
) : Skills {
    override val registered get() = registry.ids

    override fun icon(player: Player, id: String): ItemStack {
        VersatiaEngine.checkPrimaryThread("Skills.icon")
        return icons.icon(player, registry.require(id), null)
    }

    override fun grant(player: Player, id: String): Boolean {
        VersatiaEngine.checkPrimaryThread("Skills.grant")
        registry.require(id)
        val owner = sets.ownerOf(player)
            ?: throw IllegalStateException("${player.name} plays no character, so they know no skills; grant skills to a character once it is played, at CharacterSelectedEvent")
        if (sets.of(player)?.contains(id) == true) return false
        val set = sets.update(player, owner) { it.learn(id, Instant.now(), bar.size) }
        bar.refresh(player)
        SkillGrantedEvent(player, id, set[id]?.place).callEvent()
        return true
    }

    override fun revoke(player: Player, id: String): Boolean {
        VersatiaEngine.checkPrimaryThread("Skills.revoke")
        val owner = sets.ownerOf(player) ?: return false
        if (sets.of(player)?.contains(id) != true) return false
        sets.update(player, owner) { it.forget(id) }
        bar.refresh(player)
        SkillRevokedEvent(player, id).callEvent()
        return true
    }

    override fun known(player: Player) = sets.of(player)?.skills?.map { it.id }.orEmpty()

    override fun loadout(player: Player): List<String?> {
        val set = sets.of(player)
        return (0 until bar.size).map { set?.at(it)?.id }
    }

    override fun shown(player: Player) = bar.shown(player)

    override fun place(player: Player, id: String, place: Int): Boolean {
        VersatiaEngine.checkPrimaryThread("Skills.place")
        require(place in 0 until bar.size) { "$place is no place of the skill bar, whose places are 0 to ${bar.size - 1}" }
        val owner = sets.ownerOf(player) ?: return false
        if (sets.of(player)?.contains(id) != true) return false
        sets.update(player, owner) { it.place(id, place) }
        bar.refresh(player)
        return true
    }

    override fun use(player: Player, id: String): Boolean {
        VersatiaEngine.checkPrimaryThread("Skills.use")
        registry.require(id)
        return uses.use(player, id)
    }

    override fun cooldown(player: Player, id: String, duration: Duration): Boolean {
        VersatiaEngine.checkPrimaryThread("Skills.cooldown")
        val owner = sets.ownerOf(player) ?: return false
        if (sets.of(player)?.contains(id) != true) return false
        val readyAt = if (duration.isPositive()) Instant.now().plus(duration.toJavaDuration()) else null
        sets.update(player, owner) { it.cooled(id, readyAt) }
        bar.refresh(player)
        return true
    }

    override fun refresh(player: Player) {
        VersatiaEngine.checkPrimaryThread("Skills.refresh")
        bar.refresh(player, rebuild = true)
    }

    /** Registers the skills of one plugin; see `SkillEnhancementProcessor`. */
    fun register(skills: List<RegisteredSkill>) {
        registry.register(skills)
        bar.refreshAll()
    }

    /** Withdraws the skills of [owner], which stops: their icons leave the bars. */
    fun withdraw(owner: String) {
        registry.withdraw(owner)
        bar.refreshAll()
    }

    /** The looks of skills were read again: every icon on a bar is made anew. */
    fun restyled() = bar.refreshAll(rebuild = true)
}
