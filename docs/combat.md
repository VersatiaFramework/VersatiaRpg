# VersatiaRpg-Combat

Combat mode for players. A hit puts a player into it, dealt or taken, as `triggers` of `config.yml` say;
every further hit resets its timer to `duration`; it ends when the timer runs out, at death, on quitting, or when
a plugin ends it. In combat mode, health from a full food bar and food from eating come back at the pace
of `regeneration`. A player who presses sneak while holding a movement key dodges: they leap where the keys
point (D and sneak, to the right), in combat mode alone by default. VersatiaRpg-Combat computes no damage.

## Configuration

```yaml title="plugins/VersatiaRpg-Combat/config.yml"
duration: 10s
triggers:
  player-hits-player: true
  player-hits-creature: true
  creature-hits-player: true
regeneration:
  health: 0.3
  food: 0.3
notify: true
dodge:
  enabled: true
  only-in-combat: true
  in-air: false
  strength: 0.9
  lift: 0.25
  cooldown: 1s
```

| Key | What it is |
|---|---|
| `duration` | how long combat mode lasts after the last hit: every hit resets the timer to it |
| `triggers` | which hits start it and reset its timer; a projectile or a primed TNT counts as its source's hit |
| `regeneration` | the pace of health and food regeneration in combat mode, as a multiple of vanilla's: 0.3 by default, 1.0 vanilla's own pace, 0 none |
| `notify` | whether players read `started` and `ended` of `messages/combat.yml` |
| `dodge.enabled` | whether players dodge at all |
| `dodge.only-in-combat` | whether only players in combat mode dodge; out of it, sneak stays vanilla's |
| `dodge.in-air` | whether a player off the ground dodges too |
| `dodge.strength` | the speed of the leap, in blocks per tick |
| `dodge.lift` | how high the leap carries, as an upward speed in blocks per tick |
| `dodge.cooldown` | the time before the same player dodges again; `0s` for none |

## API

`Combat`, exposed to the plugins started after VersatiaRpg-Combat: `isInCombat(player)`,
`remaining(player)`, `enter(player, duration)`, `leave(player)`, and `healthRegeneration(player)` and
`foodRegeneration(player)`, the pace now as a multiple of vanilla's (1.0, vanilla's own pace, outside
combat mode), for a plugin that regenerates something itself. Events: [events.md](events.md#versatiarpg-combat).

## Corner cases

- **A hit resets the timer** to `duration` and fires no event; it never shortens a longer time a plugin
  gave with `enter`.
- **Only players** enter combat mode; a creature's hit puts the player into it.
- **A cancelled hit** starts nothing.
- **Sneak without a movement key**, or with only opposite ones (A and D), is plain sneaking and never a dodge.
- **No dodge** while flying, gliding, swimming, riding or in a riptide, nor in spectator mode, nor during the
  cooldown; none of these fires `DodgeEvent` or a message.
- **A denied dodge** starts no cooldown; the player still sneaks, as the client lets them.
- **A reload** keeps the time of players in combat mode; the new `duration` applies from their next hit.
