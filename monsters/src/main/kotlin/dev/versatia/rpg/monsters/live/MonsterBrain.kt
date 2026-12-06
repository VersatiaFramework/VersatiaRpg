package dev.versatia.rpg.monsters.live

import com.destroystokyo.paper.entity.ai.Goal
import com.destroystokyo.paper.entity.ai.GoalKey
import com.destroystokyo.paper.entity.ai.GoalType
import dev.versatia.di.LocalBean
import dev.versatia.rpg.monsters.MonsterBook
import dev.versatia.rpg.monsters.MonsterSettings
import dev.versatia.rpg.monsters.MonstersPlugin
import dev.versatia.rpg.monsters.attack.AttackRegistry
import dev.versatia.rpg.monsters.definition.Behavior
import dev.versatia.rpg.monsters.event.MonsterAttackEvent
import java.util.EnumSet
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.random.Random
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.NamespacedKey
import org.bukkit.damage.DamageSource
import org.bukkit.damage.DamageType
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Mob
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityTargetEvent
import org.bukkit.event.entity.EntityTargetLivingEntityEvent

/**
 * How monsters fight, in place of their model's own targeting: an aggressive one goes after the nearest player it sees
 * within its aggro range, every monster after a player who hits it; it chases them until they are dead, out of
 * survival and adventure, or its aggro range times `forget-range-multiplier` away, and strikes when near enough, or
 * uses a special attack of its file. A player another plugin hides, by cancelling the targeting, is not noticed.
 *
 * A monster of a pack may chase out of its region; with no one left to fight, it walks back to where its pack appeared
 * until it stands in the region again. It is never teleported there.
 */
@LocalBean
internal class MonsterBrain(
    plugin: MonstersPlugin,
    private val settings: MonsterSettings,
    private val book: MonsterBook,
    private val attacks: AttackRegistry,
    private val live: LiveMonsters,
    private val logger: Logger,
) : Listener {
    private val failedAttacks = HashSet<String>()
    private val key = GoalKey.of(Mob::class.java, NamespacedKey(plugin, "monster"))

    /** Puts [monster] under this brain: its model's targeting goes, its goal comes first. */
    fun take(monster: LiveMonster) {
        val goals = Bukkit.getMobGoals()
        goals.removeGoal(monster.entity, key)
        goals.removeAllGoals(monster.entity, GoalType.TARGET)
        goals.addGoal(monster.entity, 0, MonsterGoal(monster))
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onHurt(event: EntityDamageByEntityEvent) {
        val monster = live[event.entity] ?: return
        val attacker = when (val damager = event.damager) {
            is Player -> damager
            is Projectile -> damager.shooter as? Player
            else -> null
        } ?: return
        if (canAttack(attacker) && !isEngaged(monster)) monster.entity.target = attacker
    }

    private inner class MonsterGoal(private val monster: LiveMonster) : Goal<Mob> {
        override fun shouldActivate(): Boolean = engage(monster) || monster.strayed

        override fun shouldStayActive(): Boolean = isEngaged(monster) || monster.strayed

        override fun stop() = disengage(monster)

        // On its way home a monster still takes the chance to fight whoever it sees
        override fun tick() = if (engage(monster)) fight(monster) else if (monster.strayed) comeHome(monster) else Unit

        override fun getKey(): GoalKey<Mob> = key

        override fun getTypes(): EnumSet<GoalType> = EnumSet.of(GoalType.MOVE, GoalType.LOOK)
    }

    /** Whether [monster] has someone to fight, after looking for them when it is aggressive. */
    private fun engage(monster: LiveMonster): Boolean {
        if (isEngaged(monster)) return true
        val mob = monster.entity
        if (mob.target != null) mob.target = null
        val now = mob.ticksLived
        if (monster.type.behavior != Behavior.AGGRESSIVE || now < monster.nextSearch) return false
        monster.nextSearch = now + settings.retargetTicks
        val range = aggroRange(monster)
        val origin = mob.location
        val seen = mob.world.getNearbyPlayers(origin, range) { canAttack(it) && it.location.distanceSquared(origin) <= range * range && mob.hasLineOfSight(it) }
        for (player in seen.sortedBy { it.location.distanceSquared(origin) }) {
            // Asked first as the model's own targeting would, so that a plugin hiding the player refuses it
            val event = EntityTargetLivingEntityEvent(mob, player, EntityTargetEvent.TargetReason.CLOSEST_PLAYER)
            if (!event.callEvent() || event.target != player) continue
            mob.target = player
            if (mob.target == player) return true
        }
        return false
    }

    private fun isEngaged(monster: LiveMonster): Boolean {
        val mob = monster.entity
        val target = mob.target ?: return false
        if (!target.isValid || target.isDead || target.world != mob.world) return false
        if (target is Player && !canAttack(target)) return false
        val forget = aggroRange(monster) * settings.forgetRangeMultiplier
        return target.location.distanceSquared(mob.location) <= forget * forget
    }

    private fun disengage(monster: LiveMonster) {
        val mob = monster.entity
        if (!mob.isValid) return
        mob.target = null
        mob.pathfinder.stopPathfinding()
    }

    /**
     * Walks [monster] back along its trail, last point first, to where its pack appeared once the trail is gone. A
     * monster that makes no headway toward the point it walks to for `packs.stuck-seconds` is teleported to it.
     */
    private fun comeHome(monster: LiveMonster) {
        val mob = monster.entity
        val now = mob.ticksLived
        if (now < monster.nextPath) return
        monster.nextPath = now + PATH_TICKS
        monster.trail.dropReached(Crumb.of(mob.location), REACH)
        val target = monster.trail.last ?: monster.pack?.home?.let(Crumb::of) ?: return
        if (target.world != mob.world) return
        val distance = mob.location.distance(target.toLocation())
        if (monster.walkingTo != target || distance < monster.bestDistance - HEADWAY) {
            monster.walkingTo = target
            monster.bestDistance = distance
            monster.stuckAt = now + settings.stuckSeconds * TICKS_PER_SECOND
        } else if (now >= monster.stuckAt) {
            mob.moveTo(target.toLocation())
            monster.trail.dropLast()
            monster.walkingTo = null
            monster.bestDistance = Double.MAX_VALUE
            monster.nextPath = now + TICKS_PER_SECOND
            return
        }
        mob.pathfinder.moveTo(target.toLocation(), PACE)
    }

    private fun fight(monster: LiveMonster) {
        val mob = monster.entity
        // Its way back starts over once it has chased on
        monster.walkingTo = null
        val target = mob.target ?: return
        val now = mob.ticksLived
        if (now >= monster.nextPath) {
            mob.pathfinder.moveTo(target, PACE)
            monster.nextPath = now + PATH_TICKS
        }
        mob.lookAt(target)
        if (now < monster.nextBlow) return
        val distance = mob.location.distance(target.location)
        if (!mob.hasLineOfSight(target)) return
        if (special(monster, target, distance, now)) return
        if (distance > (monster.type.attackReach ?: settings.attackReach) + mob.width / 2) return
        val damage = monster.stats.damage.roll()
        if (damage > 0) target.damage(damage, DamageSource.builder(DamageType.MOB_ATTACK).withCausingEntity(mob).withDirectEntity(mob).build())
        mob.swingMainHand()
        monster.nextBlow = now + cooldown(monster)
    }

    /** Whether [monster] used one of its special attacks, each tried when ready and near enough, as likely as its chance. */
    private fun special(monster: LiveMonster, target: LivingEntity, distance: Double, now: Int): Boolean {
        if (monster.type.attacks.isEmpty()) return false
        val definitions = book.definitions.attacks
        for (id in monster.type.attacks.shuffled()) {
            val attack = definitions[id] ?: continue
            if (now < (monster.attacksReady[id] ?: 0) || distance > attack.range) continue
            if (Random.nextDouble() >= attack.chance) {
                monster.attacksReady[id] = now + ROLL_TICKS
                continue
            }
            monster.attacksReady[id] = now + attack.cooldownTicks
            if (!MonsterAttackEvent(monster.entity, monster.type.id, id, target).callEvent()) continue
            try {
                attacks.use(attack, monster.entity, target)
            } catch (e: Exception) {
                // Once for each attack of each type: a broken one fails at every blow of every monster
                if (failedAttacks.add("${monster.type.id} $id")) logger.log(Level.SEVERE, "The special attack $id of ${monster.type.id} failed; it is not said again", e)
            }
            monster.nextBlow = now + cooldown(monster)
            return true
        }
        return false
    }

    private fun aggroRange(monster: LiveMonster) = monster.type.aggroRange ?: settings.aggroRange

    private fun cooldown(monster: LiveMonster) = monster.type.attackCooldownTicks ?: settings.attackCooldownTicks

    private fun canAttack(player: Player) = player.isValid && !player.isDead && (player.gameMode == GameMode.SURVIVAL || player.gameMode == GameMode.ADVENTURE)

    private companion object {
        /** How often, in ticks, a monster finds its way to its target again. */
        const val PATH_TICKS = 10

        /** How near, in blocks, a monster must come to a point of its trail for it to count as reached. */
        const val REACH = 3.0

        /** How much nearer, in blocks, to its point a monster must come to have made headway. */
        const val HEADWAY = 0.5

        const val TICKS_PER_SECOND = 20

        /** The pace the pathfinder is asked for: the monster's own movement speed, which its type's `speed` has already scaled. */
        const val PACE = 1.0

        /** How long, in ticks, a special attack whose chance failed waits to be tried again. */
        const val ROLL_TICKS = 20
    }
}
