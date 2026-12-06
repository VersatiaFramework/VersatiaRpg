package dev.versatia.rpg.monsters.live

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent
import dev.versatia.di.LocalBean
import dev.versatia.rpg.monsters.MonstersPlugin
import dev.versatia.util.scheduler.runTask
import org.bukkit.NamespacedKey
import org.bukkit.entity.Mob
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.persistence.PersistentDataType

/**
 * Keeps the entities of monsters in step with the monsters the server runs. An entity that arrives with the UUID of a
 * monster, another than the one it had (the server makes an entity anew when it moves it), becomes its entity, under
 * the brain again. A marked entity that is no monster of this run, such as one a chunk brought back, is removed:
 * no monster outlives its run.
 */
@LocalBean
internal class MonsterTracking(
    private val plugin: MonstersPlugin,
    private val live: LiveMonsters,
    private val brain: MonsterBrain,
    private val nameplates: Nameplates,
) : Listener {
    private val mark = NamespacedKey(plugin, MonsterSpawner.MARK)

    @EventHandler(priority = EventPriority.MONITOR)
    fun onAdd(event: EntityAddToWorldEvent) {
        val mob = event.entity as? Mob ?: return
        val known = live[mob]
        if (known != null) {
            if (known.entity === mob) return
            live.rebind(mob)
            brain.take(known)
            nameplates.update(known)
            return
        }
        if (mob.persistentDataContainer.has(mark, PersistentDataType.STRING)) plugin.runTask { if (mob.isValid) mob.remove() }
    }
}
