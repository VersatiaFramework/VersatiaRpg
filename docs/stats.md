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
part, such as the stats an item requires; `stats.nameOf(stat)` is the name players read. A part giving nothing removes the source's part, and a stat that is neither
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

## Corner cases

- **An attribute the entity lacks** takes no part, and the modifier is left out.
- **A change of the same value** fires no `StatsChangedEvent`.
