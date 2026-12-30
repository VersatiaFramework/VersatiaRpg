# VersatiaRpg-Stats

The stats of living entities, players and mobs, added up from the parts sources give. A stat is a vanilla
attribute (`minecraft:max_health`), whose effect vanilla gives, or one of the server's `stats.yml`
(`rpg:critical_chance`), whose meaning the plugin reading it gives. The plugin computes no damage and
no critical hit.

## Parts

A source, such as `items`, sets its whole part of an entity whenever it changes, and the new part
replaces the old one:

```kotlin
stats.contribute(player, source = "items") {
    add(ATTACK_DAMAGE, 6.0)
    add(CRITICAL_CHANCE, 5.0)
    multiply(MOVEMENT_SPEED, 0.10)
}
val critical = stats[player][CRITICAL_CHANCE]
```

The operations are vanilla's: (base + adds) × (1 + fractions) × the total factors. A stat of
`stats.yml` starts at its `default` and stays within its `min` and `max`. A vanilla attribute takes each
source's part as transient modifiers, one per operation, keyed `versatiarpg-stats:<source>/<operation>`,
so that vanilla gives the effect and nothing goes into a save; reading it gives the attribute's value
with every modifier. `stats[player].without("items")` reads the stats as they would be without a source's
part, such as the stats an item requires; `stats.nameOf(stat)` is the name players read. `stats.maxOf(stat)` is the `max` of stats.yml, infinity without one. A part giving nothing removes the source's part, and a stat that is neither
vanilla's nor in `stats.yml` fails `contribute`, naming it.

## When parts go

Parts live in memory: a mob's go when it leaves the world, a player's when they leave the server, and
sources set them again when the entity comes back. Vanilla drops transient modifiers at a respawn, so
the plugin puts them on again, at full health after a death. Vanilla also cuts the health a player
joins with to the maximum without parts; the plugin keeps the health a player leaves with in their
file (`versatiarpg-stats:health`) and gives it back while parts raise the maximum, for five seconds
after the join.

## Configuration

`plugins/VersatiaRpg-Stats/stats.yml` lists the server's stats, each `namespace:name` outside the
`minecraft` namespace, with `default` (0 when left out) and optional `min` and `max`. Each needs a name
in `messages/stats.yml` (`stat.<namespace>.<name>`), or the start fails, naming it; a vanilla attribute
takes its name from each player's game language, unless the file names it too (`stat.minecraft.armor`). `/stats` shows one's own stats, `/stats <player>` anyone's.

## Character points

With VersatiaRpg-Characters on the server, a character also holds points of five stats (`dexterity`, `agility`,
`constitution`, `strength`, `intelligence`), saved per character in `{prefix}character_stats` and given to its player
as the `character` part, beside what items and bonuses give. They are loaded while the character is played and gone
when it is left, deleted or its player leaves. A load that fails is logged as an error and tried again when the player
opens their stats or `/charstats` asks for them, which say so. The pool left to give out is never stored: it is `points.starting`
(a character begins with 30) plus `points.per-level` (default 1) for every experience level beyond the
first, minus all points already given out, each of the five stats naming in stats.yml the stat its points add to.
The pool is therefore always in step with the character's level, however the level changed; it can go negative when
a character holds more than its level earned, such as after a lost level. `StatPoints` is the API other plugins
read and set them by; `set` is absolute per stat, `save` refuses points beyond what the level earned. Each of the five
stats must also be defined in the `stats` of stats.yml, or the plugin fails to start naming its `points` key.

`/charstats [player]` shows a character's points and the pool; `/charstats [player] <stat> <points>` sets a stat
(`+N` adds, `-N` takes away). It is not held to the pool: points beyond what the level earned leave it negative,
and the distribution window then lets the player take the deficit from any stat. Points taken away return to the
pool. Permission `versatia.stats.command.charstats` (operators).

## The distribution window

A character's player carries a stats icon pinned in the bottom-right slot of the crafting grid (under the quest
journal's slot, if one sits there), an enchanted book while there are points to give out and a plain book otherwise
(the exact pool is in its lore); there is none in creative and spectator mode. Clicking it,
left or right, opens a dialog listing the five stats with their points: `+` stages a point while the pool is above
zero, `-` takes a staged point back, and only going below the points saved at opening is refused — unless the pool
is below zero, where `-` may take points below the saved ones by the deficit to even it out. `Zatwierdź` saves the
staged points for good and refuses below zero; the window then shows the saved points. A click redraws the window
with the new staged points, so nothing is ever saved by accident. Without the pool (no character, points still
loading) the window says so instead of opening.

## Corner cases

- **An attribute the entity lacks** takes no part, and the modifier is left out.
- **A change of the same value** fires no `StatsChangedEvent`.
