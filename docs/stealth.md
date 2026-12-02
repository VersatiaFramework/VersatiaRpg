# VersatiaRpg-Stealth

Stealth for players. A player whose feet are in the dark is in stealth: everyone beyond the range of their
locator bar dot stops seeing them. That range is vanilla's: the smaller of the hidden player's
`waypoint_transmit_range` attribute and the viewer's `waypoint_receive_range`, whose bases the plugin sets to
`range.transmit-base` and `range.receive-base` (vanilla's 60000000 blocks by default, so far that only a range brought to
0 hides anyone; 32 hides a player in the dark from everyone further than 32 blocks away). Vanilla's modifiers of the transmit range count too: a worn carved pumpkin or mob head and invisibility
bring it to 0, so such a player in the dark is hidden from everyone, and so does sneaking, unless
`range.crouch-modifier` makes the crouch modifier weaker. An attack, a shot or a hit taken ends stealth and shows the
player to everyone for `reveal.duration`; every further one starts that time again.

## Configuration

```yaml title="plugins/VersatiaRpg-Stealth/config.yml"
check-interval: 250ms
light:
  hide-at-most: 6
  show-at-least: 8
range:
  transmit-base: 60000000
  receive-base: 60000000
  crouch-modifier: -1.0
min-change-interval: 1s
reveal:
  duration: 3s
  on-attack: true
  on-shot: true
  on-hit: true
```

| Key | What it is |
|---|---|
| `check-interval` | how often the light around every player and the distances between them are checked |
| `light.hide-at-most` | a player enters stealth at this light level (0 to 15, sky light dimmed by the time of day included) or darker |
| `light.show-at-least` | and leaves it only at this level or brighter; a light between the two changes nothing; must be greater than `hide-at-most` |
| `range.transmit-base` | the base of every player's `waypoint_transmit_range`, in blocks, 0 to 60000000 (vanilla's) |
| `range.receive-base` | the base of every player's `waypoint_receive_range`, in blocks, 0 to 60000000 (vanilla's) |
| `range.crouch-modifier` | the amount of vanilla's crouch modifier (`minecraft:waypoint_transmit_range_crouch`), which multiplies the transmit range by (1 + amount) while a player sneaks, -1 to 0: -1, vanilla's, brings it to 0, -0.5 halves it, 0 makes sneaking change nothing |
| `min-change-interval` | the shortest time between two changes of stealth, and between two changes of whether one viewer sees the player |
| `reveal.duration` | how long a revealed player is seen by everyone |
| `reveal.on-attack` | whether a hit the player deals reveals them; a projectile or a primed TNT counts as its source's hit |
| `reveal.on-shot` | whether a shot with a bow or a crossbow, or a thrown trident, reveals them |
| `reveal.on-hit` | whether a hit the player takes from a creature or its projectile reveals them |

`/versatia reload stealth` applies a change; the new `check-interval` from the next check.

## How it is checked

One task runs every `check-interval` on the server thread. For each world it reads every player's position,
both waypoint ranges and game mode once (the transmit range recomputed from its modifiers only while a player
sneaks and `range.crouch-modifier` is not -1), then the light at each player's feet (one block lookup per player).
Only for a player in stealth does it compare the squared distance to every other player of the world with
the squared range, so no square root is taken and the cost of a check grows with the players in stealth
times the players of their world. A change goes through `Player.hidePlayer`/`showPlayer` with
VersatiaRpg-Stealth as the hider, so a player another plugin hides (a vanish plugin) stays hidden.

## API

`Stealth`, exposed to the plugins started after VersatiaRpg-Stealth: `isInStealth(player)`,
`isHidden(player, viewer)`, and `reveal(player, duration)`, which a plugin's own weapon or skill calls to
reveal the player as an attack does (`reveal.duration` when no duration is given). Events:
[events.md](events.md#versatiarpg-stealth).

## Corner cases

- **The tab list**: `hidePlayer` also takes a hidden player off the viewer's tab list until they are seen again.
- **A light between the thresholds** keeps what it was: a player entering a room at level 7 stays seen, one
  leaving the dark into it stays hidden.
- **`min-change-interval`** delays a change driven by the light or the range, never a reveal: an attack, a
  shot or a hit shows the player at once.
- **Sneaking in the dark** hides a player from everyone, however close, while `range.crouch-modifier` is -1, as
  vanilla brings their transmit range to 0; a worn carved pumpkin or mob head (`minecraft:waypoint_transmit_range_hide`)
  and invisibility always do, the invisible player's armour and held items included.
- **The locator bar** keeps vanilla's crouch modifier whatever `range.crouch-modifier` says; a player hidden from a
  viewer is off that viewer's locator bar too.
- **The range bases** are set on joining, at the start and at every reload, and vanilla keeps them over a respawn; they
  are the plugin's, so a base another plugin or `/attribute ... base set` gives is replaced at the next of these (a modifier
  stays). The locator bar follows them. A player keeps the last base in their data when the plugin is removed: set both
  to 60000000 and reload first, then every player who joins before the removal gets vanilla's back.
- **Spectators** are never hidden and see everyone, as on the locator bar.
- **A reload** keeps who is in stealth and from whom they are hidden; the new thresholds apply from the
  next check.
- **Only players** enter stealth; creatures still target a hidden player.
