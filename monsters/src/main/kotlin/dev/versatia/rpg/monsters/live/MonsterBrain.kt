package dev.versatia.rpg.monsters.live

import com.destroystokyo.paper.entity.ai.Goal
import com.destroystokyo.paper.entity.ai.GoalKey
import com.destroystokyo.paper.entity.ai.GoalType
import dev.versatia.di.LocalBean
import dev.versatia.rpg.monsters.MonsterBook
import dev.versatia.rpg.monsters.MonsterSettings
import dev.versatia.rpg.monsters.MonstersPlugin
import dev.versatia.rpg.monsters.definition.Behavior
import dev.versatia.rpg.monsters.definition.DecimalRange
import dev.versatia.rpg.monsters.event.MonsterAttackEvent
import dev.versatia.rpg.monsters.event.MonsterTraitEvent
import dev.versatia.rpg.monsters.kind.KindRegistry
import java.util.EnumSet
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.random.Random
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.HeightMap
import org.bukkit.Location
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
 * uses a special attack of its file; it uses the traits of its file while it fights and as players hurt it. A player another plugin hides, by cancelling the targeting, is not noticed.
 *
 * A monster of a pack may chase out of its region; with no one left to fight, it walks back to where its pack appeared
 * until it stands in the region again. It is never teleported there.
 */
@LocalBean
internal class MonsterBrain(
    plugin: MonstersPlugin,
    private val settings: MonsterSettings,
    private val book: MonsterBook,
    private val kinds: KindRegistry,
    private val live: LiveMonsters,
    private val logger: Logger,
) : Listener {
    private val failed = HashSet<String>()
    private val key = GoalKey.of(Mob::class.java, NamespacedKey(plugin, "monster"))

    private val wanderKey = GoalKey.of(Mob::class.java, NamespacedKey(plugin, "wander"))

    /**
     * Puts [monster] under this brain: its model's targeting and movement go, its goal comes first. What moved the
     * model, its fleeing from players, its panic, its own stroll, gives way to the stroll of a wolf.
     */
    fun take(monster: LiveMonster) {
        val goals = Bukkit.getMobGoals()
        goals.removeGoal(monster.entity, key)
        goals.removeGoal(monster.entity, wanderKey)
        goals.removeAllGoals(monster.entity, GoalType.TARGET)
        goals.removeAllGoals(monster.entity, GoalType.MOVE)
        goals.addGoal(monster.entity, 0, MonsterGoal(monster))
        goals.addGoal(monster.entity, 1, WanderGoal(monster))
    }

    /**
     * What a wolf does with no one to fight: now and then, one tick in [WANDER_INTERVAL] on average, it walks to a spot
     * near it on dry ground and stands again, and it never runs from a player.
     */
    private inner class WanderGoal(private val monster: LiveMonster) : Goal<Mob> {
        override fun shouldActivate(): Boolean {
            val mob = monster.entity
            return mob.isValid && !monster.strayed && mob.target == null && !mob.isInsideVehicle && Random.nextInt(WANDER_INTERVAL) == 0 && wanderTo(monster)
        }

        override fun shouldStayActive(): Boolean = !monster.strayed && monster.entity.target == null && monster.entity.pathfinder.hasPath()

        override fun stop() {
            val mob = monster.entity
            if (mob.isValid) mob.pathfinder.stopPathfinding()
        }

        override fun getKey(): GoalKey<Mob> = wanderKey

        override fun getTypes(): EnumSet<GoalType> = EnumSet.of(GoalType.MOVE)
    }

    /** Sets [monster] walking to a spot of dry, loaded ground within [WANDER_RADIUS] blocks; whether it found one it could walk to. */
    private fun wanderTo(monster: LiveMonster): Boolean {
        val mob = monster.entity
        val world = mob.world
        val from = mob.location
        repeat(WANDER_TRIES) {
            val x = from.blockX + Random.nextInt(-WANDER_RADIUS, WANDER_RADIUS + 1)
            val z = from.blockZ + Random.nextInt(-WANDER_RADIUS, WANDER_RADIUS + 1)
            if (!world.isChunkLoaded(x shr 4, z shr 4)) return@repeat
            val ground = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES)
            if (kotlin.math.abs(ground + 1 - from.blockY) > WANDER_CLIMB || world.getBlockAt(x, ground, z).isLiquid) return@repeat
            if (mob.pathfinder.moveTo(Location(world, x + 0.5, ground + 1.0, z + 0.5), PACE)) return true
        }
        return false
    }

    /** The traits of a monster a player hurts, before the damage; one that keeps the damage off still turns it on them. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onHurtTraits(event: EntityDamageByEntityEvent) {
        val monster = live[event.entity] ?: return
        if (monster.type.traits.isEmpty()) return
        val attacker = attacker(event)?.takeIf(::canAttack) ?: return
        val now = monster.entity.ticksLived
        for (id in monster.type.traits) {
            val trait = book.definitions.traits[id] ?: continue
            if (!kinds.isHurt(trait) || now < (monster.traitsReady[id] ?: 0) || Random.nextDouble() >= trait.chance) continue
            monster.traitsReady[id] = now + ticks(trait.cooldown)
            if (!MonsterTraitEvent(monster.entity, monster.type.id, id, attacker).callEvent()) continue
            guarded(monster, "trait", id) { kinds.useHurt(trait, monster.entity, attacker, event) }
            if (event.isCancelled) break
        }
        if (event.isCancelled) provoke(monster, attacker)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onHurt(event: EntityDamageByEntityEvent) {
        val monster = live[event.entity] ?: return
        val attacker = attacker(event)?.takeIf(::canAttack) ?: return
        provoke(monster, attacker)
    }

    private fun attacker(event: EntityDamageByEntityEvent) = when (val damager = event.damager) {
        is Player -> damager
        is Projectile -> damager.shooter as? Player
        else -> null
    }

    /** Turns [monster], and the rest of its pack, on [attacker], who hit it. */
    private fun provoke(monster: LiveMonster, attacker: Player) {
        if (!isEngaged(monster)) monster.entity.target = attacker
        // The pack stands together: its other members turn on whoever struck one of them
        for (id in monster.pack?.members.orEmpty()) {
            val mate = live[id] ?: continue
            if (mate === monster || mate.entity.world != attacker.world || isEngaged(mate)) continue
            mate.entity.target = attacker
        }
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
        val seen = mob.world.getNearbyPlayers(origin, range) { canAttack(it) && it.uniqueId != monster.gaveUpOn && it.location.distanceSquared(origin) <= range * range && mob.hasLineOfSight(it) }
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
     * Walks [monster] back along its trail, last point first, to where its pack appeared once the trail is gone. Each
     * point it reaches starts afresh the `packs.crumb-seconds` the pack's check allows it to come to the next.
     */
    private fun comeHome(monster: LiveMonster) {
        val mob = monster.entity
        val now = mob.ticksLived
        if (now < monster.nextPath) return
        monster.nextPath = now + PATH_TICKS
        if (monster.trail.dropReached(Crumb.of(mob.location), REACH) > 0) monster.outsideSince = System.currentTimeMillis()
        val target = monster.trail.last ?: monster.pack?.home?.let(Crumb::of) ?: return
        if (target.world != mob.world) return
        mob.pathfinder.moveTo(target.toLocation(), PACE)
    }

    private fun fight(monster: LiveMonster) {
        val mob = monster.entity
        val target = mob.target ?: return
        val now = mob.ticksLived
        if (now >= monster.nextPath) {
            mob.pathfinder.moveTo(target, PACE)
            monster.nextPath = now + PATH_TICKS
        }
        mob.lookAt(target)
        fightingTraits(monster, target, now)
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
            monster.attacksReady[id] = now + ticks(attack.cooldown)
            if (!MonsterAttackEvent(monster.entity, monster.type.id, id, target).callEvent()) continue
            guarded(monster, "special attack", id) { kinds.use(attack, monster.entity, target) }
            monster.nextBlow = now + cooldown(monster)
            return true
        }
        return false
    }

    /** Tries the traits [monster] uses while it fights, each when ready, as likely as its chance; one whose chance failed waits a second. */
    private fun fightingTraits(monster: LiveMonster, target: LivingEntity, now: Int) {
        for (id in monster.type.traits) {
            if (now < (monster.traitsReady[id] ?: 0)) continue
            val trait = book.definitions.traits[id] ?: continue
            if (!kinds.isFighting(trait)) continue
            if (Random.nextDouble() >= trait.chance) {
                monster.traitsReady[id] = now + ROLL_TICKS
                continue
            }
            monster.traitsReady[id] = now + maxOf(ticks(trait.cooldown), ROLL_TICKS)
            if (!MonsterTraitEvent(monster.entity, monster.type.id, id, target).callEvent()) continue
            guarded(monster, "trait", id) { kinds.useFighting(trait, monster.entity, target) }
        }
    }

    /** Runs [use], the special attack or the trait [id] of [monster]; a failure is logged once for each of them of each type, since a broken one fails every time. */
    private inline fun guarded(monster: LiveMonster, what: String, id: String, use: () -> Unit) {
        try {
            use()
        } catch (e: Exception) {
            if (failed.add("${monster.type.id} $what $id")) logger.log(Level.SEVERE, "The $what $id of ${monster.type.id} failed; it is not said again", e)
        }
    }

    /** [seconds] drawn and in ticks. */
    private fun ticks(seconds: DecimalRange) = (seconds.roll() * TICKS_PER_SECOND).toInt()

    private fun aggroRange(monster: LiveMonster) = monster.type.aggroRange ?: settings.aggroRange

    private fun cooldown(monster: LiveMonster) = monster.type.attackCooldownTicks ?: settings.attackCooldownTicks

    private fun canAttack(player: Player) = player.isValid && !player.isDead && (player.gameMode == GameMode.SURVIVAL || player.gameMode == GameMode.ADVENTURE)

    private companion object {
        /** How often, in ticks, a monster finds its way to its target again. */
        const val PATH_TICKS = 10

        /** How near, in blocks, a monster must come to a point of its trail for it to count as reached. */
        const val REACH = 3.0

        const val TICKS_PER_SECOND = 20

        /** A wolf's stroll: on average one tick in this many it sets out, to a spot this many blocks away at most and no more than [WANDER_CLIMB] above or below it. */
        const val WANDER_INTERVAL = 120
        const val WANDER_RADIUS = 10
        const val WANDER_CLIMB = 7

        /** How many spots a monster tries for its stroll before it stays where it is. */
        const val WANDER_TRIES = 5

        /** The pace the pathfinder is asked for: the monster's own movement speed, which its type's `speed` has already scaled. */
        const val PACE = 1.0

        /** How long, in ticks, a special attack or a trait used while fighting whose chance failed waits to be tried again; also the shortest cooldown of such a trait. */
        const val ROLL_TICKS = 20
    }
}
