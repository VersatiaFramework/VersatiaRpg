# VersatiaRpg-Monsters

Monsters of files: each type has a model, a vanilla creature, the stats of every level, and what a kill by a player
gives, experience points, money and sometimes an item. Monsters live in packs, which appear in the regions of
VersatiaRegions and come back somewhere else in their region a while after their last monster died. Above every
monster stand its level, its name and a bar of its health. No monster is saved with the world: they live as long as
the server runs them.

The files are read once the server has started, so that every plugin has added its items, regions and kinds of
special attacks and traits, and again at every `/versatia reload monsters`; a mistake in any file keeps all of them from being
read and is named with its file and its place. A successful reading removes every monster and lets the packs appear
anew.

## A monster file

Every file of `plugins/VersatiaRpg-Monsters/monsters/` is a type of monster, its id the path without `.yml`
(`forest/wolf`):

```yaml title="plugins/VersatiaRpg-Monsters/monsters/corrupted_wolf.yml"
name: "Corrupted wolf"
entity: wolf
behavior: aggressive
aggro-range: 12
attack-reach: 0.5
rewards:
  exp: 4-7
  money: 1-3
drops:
  chance: 0.25
  items:
    wolf_fang: 0.7
    minecraft:bone: { weight: 0.5, amount: 1-2 }
    corrupted_pelt: 1.0
attacks: []
traits: []
levels:
  1: { health: 20, damage: 2-4 }
  2: { health: 26, damage: 3-5, defense: 1 }
  3: { health: 32, damage: 4-6.5, defense: 2, rewards: { exp: 6-9, money: 2-4 } }
```

| Key | |
|---|---|
| `name` | the name above it, MiniMessage with the server's styles, without arguments |
| `entity` | its model, a creature that can be spawned: `wolf`, `sheep`, `zombie`, `skeleton`... |
| `behavior` | `aggressive` (the default) attacks every player it sees within `aggro-range`; `neutral` only one who hits it |
| `aggro-range` | in blocks; `monsters.aggro-range` of `config.yml` without it |
| `speed` | how fast it moves, as a multiple of its model's own pace, 1.0 by default: it scales the model's movement speed, and its flying speed where it has one, so it holds for wandering, chasing and walking back alike |
| `attack-reach` | how near, in blocks, it must be to strike, besides half its width; `monsters.attack-reach` of `config.yml` without it |
| `attack-cooldown-ticks` | the ticks between two blows; `monsters.attack-cooldown-ticks` without it |
| `regeneration` | the part of its maximum health it regains every `regeneration.interval`, from 0 to 1 (0.05 is 5%); `regeneration.fraction` of `config.yml` without it, 0 for none |
| `rewards` | `exp` and `money` of a kill, each a number or a range such as `4-7` drawn evenly; none without it. `exp` may be a part of a point, `0.2-0.35`; `money` is whole |
| `drops` | `chance`, from 0 to 1 (1 by default), that a kill drops anything; then one line of `items`, each as likely as its weight against the sum of the weights |
| `attacks` | the ids of files of `attacks/` it uses besides its blows |
| `traits` | the ids of files of `traits/` it uses while it fights or as players hurt it |
| `levels` | every level it may have, from 1: `health` (required), `damage` (a number or a range such as `2-4.5`) and `defense` (0 by default), and `rewards` of its own in place of the file's |

A line of `items` is a type of VersatiaRpg-Items or a plain item, `minecraft:bone`, with its weight, or with
`weight` and `amount`, a number or a range. The weights need not add up to anything: `/monsters drops <monster>`
shows each line's share of what drops, rounded half up to three decimals. Weights 0.7, 0.5 and 1.0 make 31.818%,
22.727% and 45.455%.

The stats of a level go to the model's attributes: `health` to its maximum health, `defense` to its armour (vanilla
caps armour at 30, and maximum health at 1024 unless Paper's configuration raises it), and `damage` is what each of
its blows deals, whatever its model would deal: a number, or a range drawn evenly for each blow, `2-4.5`, decimals
included. A range's first number may not be greater than its second, and none goes below 0.

A monster fights in place of its model: its model's own targeting goes. It goes after the nearest player in survival or
adventure it sees within its aggro range (an aggressive one) or a player who hits it, with a blow or an arrow; it chases
them until they die, leave survival and adventure, or get `monsters.forget-range-multiplier` times its aggro range
away. It strikes from `monsters.attack-reach` blocks, besides half its width. A player another plugin hides, such as
VersatiaRpg-Stealth, is not noticed: the monster asks first with the event of its model's own targeting, which that
plugin cancels.

## Popups and regeneration

From the centre of a monster's hitbox the damage a player deals it floats up and fades, as `-0.43`: red for a blow, bold red for a critical
blow or one that ignores armour (a damage type tagged `bypasses_armor`). What a blow deals is what the monster loses,
armour taken off, and no more than it had left. Everyone near sees it. Arrows count for the player who shot them.

Every `regeneration.interval` (2 s) each hurt monster regains its file's `regeneration` of its maximum health, or
`regeneration.fraction` (0.05) without it, in or out of a fight; a monster with 15 maximum health regains `+0.75`, shown
in green, and never more than it lacks. The nameplate follows. The texts are `popup.damage`, `popup.damage-special`
and `popup.heal` of `messages/monsters.yml`, in the styles `popupDamage` and `popupHeal` of `styles.yml`.

## Special attacks

A file of `plugins/VersatiaRpg-Monsters/attacks/` is a special attack, which monsters name in `attacks`. Its `type`
is a kind of special attack another plugin adds with `Monsters.addAttack`; VersatiaRpg-Monsters adds none.

```yaml title="plugins/VersatiaRpg-Monsters/attacks/leap.yml"
type: leap
cooldown-seconds: 8
chance: 0.5
range: 6
strength: 1.2
```

| Key | |
|---|---|
| `type` | the kind of special attack |
| `cooldown-seconds` | how long a monster waits to use it again: a number, or a range such as `3-6` drawn anew each time; 10 by default |
| `chance` | how likely a monster uses it, when it may, from 0 to 1; 1 by default. A failed chance is tried again a second later |
| `range` | how near, in blocks, its target must be; 3 by default |

The kind reads every other key. A monster ready to strike that sees its target tries its special attacks first, in
a random order; one it uses takes the place of its blow.

## Traits

A file of `plugins/VersatiaRpg-Monsters/traits/` is a trait, which monsters name in `traits`: something a monster does
besides its blows, such as a burst of speed or a dodge. Its `type` is a kind of trait another plugin adds with
`Monsters.addTrait`; VersatiaRpg-Monsters adds none.

```yaml title="plugins/VersatiaRpg-Monsters/traits/sprint.yml"
type: sprint
cooldown-seconds: 3-6
boost: 0.4
```

| Key | |
|---|---|
| `type` | the kind of trait |
| `cooldown-seconds` | how long a monster waits to use it again: a number, or a range such as `3-6` drawn anew each time; 10 by default |
| `chance` | how likely a monster uses it, when it may, from 0 to 1; 1 by default |

The kind reads every other key, and decides when the trait is tried:

- **while the monster fights**, every second, whether or not it strikes; a failed chance is tried again a second
  later, and a trait is used at most once a second. The file above gives a fighting monster a burst every 3 to 6 seconds, which
  reads better to a player than a chance every second, whose bursts come in streaks;
- **as a player hurts it**, at every blow or arrow, before the damage, so the trait may keep the damage off or change
  it. A monster that keeps a blow off still turns on the player who struck.

## A pack file

Every file of `plugins/VersatiaRpg-Monsters/packs/` is a pack: the monsters it is made of and the regions it lives
in. A type of monster may be in any number of packs.

```yaml title="plugins/VersatiaRpg-Monsters/packs/corrupted_wolves.yml"
members:
  - monster: corrupted_wolf
    count: 2-3
    level: 1-3
respawn-seconds: 90
weight: 1.0
max-per-region: 2
regions:
  expowisko-1-4lvl: {}
  wolf-cave: { y: 20-40 }
```

| Key | |
|---|---|
| `members` | the monsters: `monster` an id of `monsters/`, `count` how many (1 by default) and `level`, a number or a range of levels the monster has, drawn for each |
| `respawn-seconds` | how long after its last monster died it comes back; `packs.respawn-seconds` without it |
| `weight` | how likely a place in a region holds this pack rather than another living there; 1 by default |
| `max-per-region` | how many packs of this file may stand in one region at once, from 1; no limit without it. A region whose places are all taken by packs at their limit holds fewer packs than its `monster-packs`, said once in the log |
| `regions` | the ids of the regions of VersatiaRegions it lives in, each with `{}` for the surface, or `y` for the first ground from the top of that range of heights, as in a cave |

Every region some pack names holds as many packs as its value `monster-packs` of VersatiaRegions, set with
`/regions set <region> monster-packs 3`, or `packs.default-region-packs` (1) without it. Each place picks a pack, by
weight, when it opens, and keeps it.

A region may name the blocks its packs appear at, with its value `monster-spawns` in regions.yml: a text `x y z`
(`/regions set <region> monster-spawns 120 64 -35` sets one), or a list of them, each a text or a map of `x`, `y` and
`z`; the numbers may carry decimals, as the debug screen shows them.

```yaml title="plugins/VersatiaRegions/regions.yml"
expowisko-1-4lvl:
  monster-packs: 3
  monster-spawns:
    - "120 64 -35"
    - "154 66 -12"
    - "98 63 -60"
```

A pack then appears around a random one of them that lies in the region and in a loaded chunk, preferably one no other
pack of the region stands at; its monsters stand within `packs.spread` blocks of it, within three blocks of its height.
A point outside the region, or a value that is none of these shapes, is named once in the log, and a region left with no
point has its packs appear as below. A pack's `y` is of no use at a point.

Without `monster-spawns` a pack appears on a random column of its region, only where the chunk is already loaded: a
monster never loads a chunk, so a region nobody is near stays empty. Ground is a solid block with `monsters.min-headroom` (2) passable blocks
free of water and lava above it, so that no monster appears in a hole it could not stand up in; a spawn point is moved to
such ground within three blocks of it, or given up. No monster appears anywhere that has less room, `/monsters spawn`
at your feet included. A pack waits for a loaded chunk of its region, looking
again at every check; when at least eight of the `packs.spawn-tries` columns it tries lie in loaded chunks and none has ground (or
every spawn point lacks it), there is none: the pack does not try again, and the log says so once, naming the region
and the pack. Change the pack's file and read the files again, or `/monsters respawn <region>`, to try again. Its monsters stand within `packs.spread` blocks of its middle.

When the last monster of a pack dies, the pack comes back after its respawn time, at a point of its region, or on a
random column. A monster may chase a player out of its region. It leaves a hidden trail while it does: a point where it
left the region, then a point every time it gets `packs.breadcrumb-distance` blocks (30) from the last one, as long as it
has a target. It lets the player it chases go instead of leaving the `packs.give-up-breadcrumb`th point (3: the one after the one at
the region's edge and one more) and walks home. Until it stands in its region again it does not go after that player of its
own accord, but it fights whoever hits it, that player too, and an aggressive one whom else it meets on the way. Once it has no one to fight it walks back along the points, last first, and stops when it stands in the
region again; when its trail is gone it walks to where its pack appeared. On its way it attacks a player it notices, and
chases on. A trail lasts as long as the monster stays outside its region; it is not saved.

A monster is never teleported on its way back, unless it does not get on: one that has walked back for
`packs.crumb-seconds` (60) without reaching the point of its trail it goes to, the first count starting with its way back,
is teleported to where it last stood inside its region; its trail and target are forgotten. Every point it reaches starts
the count afresh. The checks run every `packs.check-interval`, so it may be a second late.

## Configuration

`plugins/VersatiaRpg-Monsters/config.yml`:

| Key | Default | |
|---|---|---|
| `monsters.aggro-range` | `12.0` | how near an aggressive monster notices a player, unless its file sets `aggro-range` |
| `monsters.forget-range-multiplier` | `2.0` | how many times its aggro range away a monster gives up its target |
| `monsters.min-headroom` | `2` | how many blocks of free vertical space, from its feet up, a monster needs to appear |
| `monsters.attack-reach` | `2.0` | how near, besides half its width, a monster strikes from |
| `monsters.attack-cooldown-ticks` | `20` | the ticks between two blows, unless a file sets `attack-cooldown-ticks` |
| `monsters.retarget-ticks` | `10` | how often an aggressive monster without a target looks for one |
| `nameplate.bar-length` | `20` | the segments of the health bar |
| `nameplate.full`, `nameplate.lost` | `"\|"`, `":"` | the text of a segment left and of one lost |
| `nameplate.offset` | `0.5` | how far, in blocks, above the point where its model carries a rider the text floats; models differ by a few tenths |
| `regeneration.fraction` | `0.05` | the part of its maximum health a monster regains each time, unless its file sets `regeneration` |
| `regeneration.interval` | `2s` | how often monsters regain health |
| `popups.enabled` | `true` | whether damage and regained health float up from monsters |
| `popups.lifetime-ticks` | `30` | how long a popup floats |
| `popups.rise` | `1.0` | how far, in blocks, it rises |
| `rewards.notify` | `true` | whether the killer reads what a kill gave them on the action bar |
| `packs.check-interval` | `1s` | how often packs due come back and monsters outside their region are marked to walk home |
| `packs.default-region-packs` | `1` | the packs of a region without `monster-packs` |
| `packs.respawn-seconds` | `90` | the respawn of a pack whose file sets none |
| `packs.retry-seconds` | `10` | how long a pack whose monsters vanished unkilled, or none of which could appear, waits |
| `packs.spawn-tries` | `32` | the columns a pack tries to find a place |
| `packs.spread` | `4` | how far from its middle the monsters of a pack stand |
| `packs.breadcrumb-distance` | `30.0` | how far a monster chasing out of its region goes before it leaves another point of its way back |
| `packs.give-up-breadcrumb` | `3` | which point of its way back, the first being where it left its region, a chasing monster lets its player go at |
| `packs.crumb-seconds` | `60` | how long a monster walking back may take to reach the point of its trail it goes to, afresh at each one, before it is teleported back in |

`messages/monsters.yml` holds the text above a monster, `nameplate` (`{level}`, `{name}`, `{bar}`; `<newline>` makes its two lines, `1lv Spaczony wilk` over `[|||||||||:::::::::::]`) and
`nameplate-bar` (`{full}`, `{lost}`), what the killer reads, `reward.exp`, `reward.money` and `reward.exp-money` (an
empty text shows nothing), and the texts of `/monsters`. `styles.yml` gives `monster`, `monsterLevel`,
`monsterHealth`, `monsterHealthLost`, `popupDamage` and `popupHeal`.

## Commands

| Command | Does |
|---|---|
| `/monsters spawn <monster> <level>` | spawns a monster beside you, in no pack |
| `/monsters drops <monster>` | what a monster drops, and each line's share in percent |
| `/monsters packs` | the places of every region: the pack each holds, how many of its monsters live, or when it comes back |
| `/monsters respawn <region>` | brings back the packs of a region that wait, at once |

All need `versatia.monsters.command.monsters`, operators by default.

## API

A plugin injects `Monsters`:

```kotlin
monsters.of(entity)                    // MonsterInfo(type, level, pack), null for any other entity
monsters.spawn("corrupted_wolf", 2, location)
monsters.addAttack(plugin, "leap", LeapAttack)
monsters.addTrait(plugin, "sprint", SprintTrait)
```

A kind of special attack implements `MonsterAttack<T>`: `keys` it takes besides those of every attack, `read` makes
a `T` of a file, failing through `MonsterValue.fail`, and `use(monster, target, value)` does the attack. A kind added
once the server has started has the files read again; a kind goes with the plugin that added it.

A kind of trait implements `FightingTrait<T>`, whose `use(monster, target, value)` runs while the monster fights, or
`HurtTrait<T>`, whose `use(monster, attacker, event, value)` runs as a player hurts it, with the
`EntityDamageByEntityEvent` it may cancel or whose damage it may change; `keys` and `read` are those of an attack. A
trait that lasts, such as a sprint, puts on what lasts itself (a potion effect, an attribute modifier) and takes it
off when it ends. Kinds of special attack end in `Attack`, kinds of trait in `Trait`; a plugin adds both in a
`PLUGIN_START_ONLY` function.

The events, in `dev.versatia.rpg.monsters.event`, are in [events.md](events.md): `MonsterSpawnEvent`,
`MonsterKillEvent`, where a server's glue sets what a kill gives, `PackWipedEvent`, `MonsterAttackEvent` and
`MonsterTraitEvent`.

## Other plugins

- VersatiaRegions (optional) holds the regions packs live in; without it no pack appears, and `/monsters spawn` and
  `Monsters.spawn` still do.
- VersatiaRpg-Economy (optional) keeps the money of kills; without it kills give none.
- VersatiaRpg-Items (optional) gives its types to the drops; without it a drop is a plain item, `minecraft:<item>`.
- A quest's `kill` condition counts monsters by their model: `kill: wolf` counts corrupted wolves too.

## Corner cases

- A kill without a player, such as a fall, gives nothing, and the model's own drops and experience never fall.
- A monster that vanishes with its chunk counts as gone, not killed: a pack all of whose monsters vanished comes back
  after `packs.retry-seconds`, without `PackWipedEvent`.
- A region given fewer packs keeps its living ones until they die; they do not come back.
- No monster goes through a portal.
- The text above a monster is a text display riding it, since a name tag shows one line only; it goes with the monster, and a teleport that throws it off is mended by the next update of the text.
- A monster is marked in its entity's data. One the server makes anew when it moves it keeps its place among the
  monsters; a marked entity that no monster of this run owns, such as one a chunk brought back, is removed.
- A part of an experience point is added to the progress of the vanilla experience bar, and a bar that fills is a level up; the whole points go the usual way. The experience of a kill goes to the vanilla experience bar, which VersatiaRpg-Characters keeps for every character.
