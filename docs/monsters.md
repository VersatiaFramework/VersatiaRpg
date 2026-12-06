# VersatiaRpg-Monsters

Monsters of files: each type has a model, a vanilla creature, the stats of every level, and what a kill by a player
gives, experience points, money and sometimes an item. Monsters live in packs, which appear in the regions of
VersatiaRegions and come back somewhere else in their region a while after their last monster died. Above every
monster stand its level, its name and a bar of its health. No monster is saved with the world: they live as long as
the server runs them.

The files are read once the server has started, so that every plugin has added its items, regions and kinds of
special attacks, and again at every `/versatia reload monsters`; a mistake in any file keeps all of them from being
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
levels:
  1: { health: 20, damage: 3 }
  2: { health: 26, damage: 4, defense: 1 }
  3: { health: 32, damage: 5, defense: 2, rewards: { exp: 6-9, money: 2-4 } }
```

| Key | |
|---|---|
| `name` | the name above it, MiniMessage with the server's styles, without arguments |
| `entity` | its model, a creature that can be spawned: `wolf`, `sheep`, `zombie`, `skeleton`... |
| `behavior` | `aggressive` (the default) attacks every player it sees within `aggro-range`; `neutral` only one who hits it |
| `aggro-range` | in blocks; `monsters.aggro-range` of `config.yml` without it |
| `speed` | how fast it chases, 1.0 (the default) being its model's pace |
| `attack-cooldown-ticks` | the ticks between two blows; `monsters.attack-cooldown-ticks` without it |
| `rewards` | `exp` and `money` of a kill, each a number or a range such as `4-7` drawn evenly; none without it |
| `drops` | `chance`, from 0 to 1 (1 by default), that a kill drops anything; then one line of `items`, each as likely as its weight against the sum of the weights |
| `attacks` | the ids of files of `attacks/` it uses besides its blows |
| `levels` | every level it may have, from 1: `health` (required), `damage` and `defense` (0 by default), and `rewards` of its own in place of the file's |

A line of `items` is a type of VersatiaRpg-Items or a plain item, `minecraft:bone`, with its weight, or with
`weight` and `amount`, a number or a range. The weights need not add up to anything: `/monsters drops <monster>`
shows each line's share of what drops, rounded half up to three decimals. Weights 0.7, 0.5 and 1.0 make 31.818%,
22.727% and 45.455%.

The stats of a level go to the model's attributes: `health` to its maximum health, `defense` to its armour (vanilla
caps armour at 30, and maximum health at 1024 unless Paper's configuration raises it), and `damage` is what each of
its blows deals, whatever its model would deal.

A monster fights in place of its model: its model's own targeting goes. It goes after the nearest player in survival or
adventure it sees within its aggro range (an aggressive one) or a player who hits it, with a blow or an arrow; it chases
them until they die, leave survival and adventure, or get `monsters.forget-range-multiplier` times its aggro range
away. It strikes from `monsters.attack-reach` blocks, besides half its width. A player another plugin hides, such as
VersatiaRpg-Stealth, is not noticed: the monster asks first with the event of its model's own targeting, which that
plugin cancels.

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
| `cooldown-seconds` | how long a monster waits to use it again; 10 by default |
| `chance` | how likely a monster uses it, when it may, from 0 to 1; 1 by default. A failed chance is tried again a second later |
| `range` | how near, in blocks, its target must be; 3 by default |

The kind reads every other key. A monster ready to strike that sees its target tries its special attacks first, in
a random order; one it uses takes the place of its blow.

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
regions:
  expowisko-1-4lvl: {}
  wolf-cave: { y: 20-40 }
```

| Key | |
|---|---|
| `members` | the monsters: `monster` an id of `monsters/`, `count` how many (1 by default) and `level`, a number or a range of levels the monster has, drawn for each |
| `respawn-seconds` | how long after its last monster died it comes back; `packs.respawn-seconds` without it |
| `weight` | how likely a place in a region holds this pack rather than another living there; 1 by default |
| `regions` | the ids of the regions of VersatiaRegions it lives in, each with `{}` for the surface, or `y` for the first ground from the top of that range of heights, as in a cave |

Every region some pack names holds as many packs as its value `monster-packs` of VersatiaRegions, set with
`/regions set <region> monster-packs 3`, or `packs.default-region-packs` (1) without it. Each place picks a pack, by
weight, when it opens, and keeps it.

A pack appears on a random column of its region, only where the chunk is already loaded: a monster never loads a
chunk, so a region nobody is near stays empty. Ground is a solid block with two passable blocks free of water and lava
above it. When no column of `packs.spawn-tries` has any, the pack tries again after `packs.retry-seconds`. Its monsters
stand within `packs.spread` blocks of its middle.

When the last monster of a pack dies, the pack comes back after its respawn time, somewhere else in the region. A
monster that leaves its region, or gets `packs.leash-distance` blocks from where its pack appeared, is brought back
there, its target forgotten.

## Configuration

`plugins/VersatiaRpg-Monsters/config.yml`:

| Key | Default | |
|---|---|---|
| `monsters.aggro-range` | `12.0` | how near an aggressive monster notices a player, unless its file sets `aggro-range` |
| `monsters.forget-range-multiplier` | `2.0` | how many times its aggro range away a monster gives up its target |
| `monsters.attack-reach` | `2.0` | how near, besides half its width, a monster strikes from |
| `monsters.attack-cooldown-ticks` | `20` | the ticks between two blows, unless a file sets `attack-cooldown-ticks` |
| `monsters.retarget-ticks` | `10` | how often an aggressive monster without a target looks for one |
| `nameplate.bar-length` | `10` | the segments of the health bar |
| `nameplate.full`, `nameplate.lost` | `"\|"`, `"."` | the text of a segment left and of one lost |
| `rewards.notify` | `true` | whether the killer reads what a kill gave them on the action bar |
| `packs.check-interval` | `1s` | how often packs due come back and strayed monsters are brought home |
| `packs.default-region-packs` | `1` | the packs of a region without `monster-packs` |
| `packs.respawn-seconds` | `90` | the respawn of a pack whose file sets none |
| `packs.retry-seconds` | `10` | how long a pack that found no place, or whose monsters vanished unkilled, waits |
| `packs.spawn-tries` | `32` | the columns a pack tries to find a place |
| `packs.spread` | `4` | how far from its middle the monsters of a pack stand |
| `packs.leash-distance` | `48.0` | how far from where its pack appeared a monster may go |

`messages/monsters.yml` holds the name above a monster, `nameplate` (`{level}`, `{name}`, `{bar}`) and
`nameplate-bar` (`{full}`, `{lost}`), what the killer reads, `reward.exp`, `reward.money` and `reward.exp-money` (an
empty text shows nothing), and the texts of `/monsters`. `styles.yml` gives `monster`, `monsterLevel`,
`monsterHealth` and `monsterHealthLost`.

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
```

A kind of special attack implements `MonsterAttack<T>`: `keys` it takes besides those of every attack, `read` makes
a `T` of a file, failing through `MonsterValue.fail`, and `use(monster, target, value)` does the attack. A kind added
once the server has started has the files read again; a kind goes with the plugin that added it.

The events, in `dev.versatia.rpg.monsters.event`, are in [events.md](events.md): `MonsterSpawnEvent`,
`MonsterKillEvent`, where a server's glue sets what a kill gives, `PackWipedEvent` and `MonsterAttackEvent`.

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
- The experience of a kill goes to the vanilla experience bar, which VersatiaRpg-Characters keeps for every character.
