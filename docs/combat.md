# VersatiaRpg-Combat

Combat mode for players. A hit puts a player into it, dealt or taken, as `triggers` of `config.yml` say;
every further hit resets its timer to `duration`; it ends when the timer runs out, at death, on quitting, or when
a plugin ends it. In combat mode, health from a full food bar and food from eating come back at the pace
of `regeneration`. A player who presses sneak while holding a movement key dodges: they leap where the keys
point (D and sneak, to the right), in combat mode alone by default. The damage a player deals floats up from what it hit
and fades, in players' fights too. It also sets how long a bow takes to draw and how far
arrows stray, in and out of combat mode (see [Bows](#bows)). VersatiaRpg-Combat computes no damage.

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
  scale-with-speed: true
  lift: 0.25
  cooldown: 1s
bow:
  draw-time: 1.0
  spread: 0.0
  draw-tag: bow_draw_
  full-draw-mark:
    enabled: false
    distance: 6.0
    gap-spread: 3.0
    length: 1.0
    points: 2
indicators:
  enabled: true
  scale: 1.0
  decimals: 0
  lifetime-ticks: 30
  rise: 1.0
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
| `dodge.scale-with-speed` | whether `strength` is multiplied by the player's movement speed over vanilla's 0.1, sprinting left out: 20% slower leaps 20% shorter |
| `dodge.lift` | how high the leap carries, as an upward speed in blocks per tick |
| `dodge.cooldown` | the time before the same player dodges again; `0s` for none |
| `bow.draw-time` | the seconds a full draw takes; vanilla's is 1; rounded to 0.05 and kept within 0.25 to 3 |
| `bow.spread` | the standard deviation in degrees of an arrow's stray along each axis; 0 for none |
| `bow.draw-tag` | what the draw time follows in the custom model data of a held bow |
| `bow.require-full-draw` | whether a bow let go before its full draw shoots nothing; off by default |
| `bow.arrow-pickup` | whether the arrows players shoot may be picked up again; on by default |
| `bow.full-draw-mark.enabled` | whether a player sees four white dashes around their aim while their bow is fully drawn |
| `bow.full-draw-mark.font` | the font of the resource pack with the glyphs of the dashes |
| `bow.full-draw-mark.gap-spread` | where a dash starts, as a multiple of the player's spread; 3 is as far as any arrow strays, 0 at the aim |
| `bow.full-draw-mark.pixels-per-degree` | the pixels of the interface a degree of the view takes |
| `bow.full-draw-mark.max-offset` | the farthest offset, in pixels, the font has a glyph for |
| `indicators.enabled` | whether the damage a player deals floats up from what it hit |
| `indicators.scale` | what the damage is multiplied by before it shows, above 0: with 10, a blow of 4.6 reads `46` (bigger numbers, and finer ones without decimals); 1.0 shows it as it is |
| `indicators.decimals` | the places after the point the damage shows, 0 to 4; with 0, 4.6 reads `5` |
| `indicators.lifetime-ticks` | how long an indicator floats |
| `indicators.rise` | how far, in blocks, it climbs |

## Bows

With `bow.draw-time` other than 1, an arrow's power follows vanilla's curve over that time, and it is critical only at
full power. With `bow.spread` above 0, an arrow strays from the aim by a random angle: most land near it, none beyond 3
times the spread; players in creative mode keep vanilla's aim. At 1 and 0, the defaults, bows are vanilla's. Crossbows,
monsters and arrows that plugins launch are never touched.

**A resource pack is needed for the client to show another draw time.** A held bow carries the string
`<bow.draw-tag><hundredths>` in its custom model data (`bow_draw_150` for 1.5 s); the pack's
`assets/minecraft/items/bow.json` picks the pull speed by it, in steps of 5 from 25 to 300. Without a pack the client
pulls in one second while the server counts the configured time. A bow with custom model data of another kind is left
as it is.

With `bow.full-draw-mark.enabled`, a fully drawn bow shows its player four small white dashes around the aim, starting as
far from it as their arrows may stray (`gap-spread` times their spread, `BowAimEvent` included). **It needs a resource
pack**: the dashes are glyphs of its font `bow.full-draw-mark.font`, shown as a subtitle, which the client centres on
the screen. The font has at U+E000 + n the dashes with their inner ends n pixels of the interface from the middle, for n
from 0 to `max-offset`. A subtitle is drawn at twice the size of the interface, its top 10 pixels below the middle, so
a glyph of 86 units of height with an ascent of 55 sits centred. The angle becomes pixels by `pixels-per-degree`, one
value for everyone, as the server knows neither the window nor the field of view of a client. The mark takes the place
of other titles while the bow stays drawn, and is gone with the draw.

A plugin changes both numbers for a player with [`BowAimEvent`](events.md#bowaimevent) and calls
`Combat.refreshBows(player)` when what it reads changes.

## Damage indicators

From the centre of the hitbox of a creature a player hits (a mob or another player; not an armor stand) the damage floats
up as `4`: the whole damage of the blow, armour taken off, even where it exceeds what the creature had left. Arrows count for the player who
shot them. Everyone near sees it. Health regained shows nothing. The colour tells the blow, by the styles of
`styles.yml` named in `messages/combat.yml`:

| Blow | Text | Style | Colour, like the particles |
|---|---|---|---|
| plain | `indicator.damage` | `indicatorDamage` | light red |
| critical | `indicator.critical` | `indicatorCritical` | gold, a critical hit's |
| ignores armour (a damage type tagged `bypasses_armor`) | `indicator.piercing` | `indicatorPiercing` | light blue, an enchanted weapon's |
| both | `indicator.critical-piercing` | `indicatorCriticalPiercing` | purple, the one they show together |

## API

`Combat`, exposed to the plugins started after VersatiaRpg-Combat: `isInCombat(player)`,
`remaining(player)`, `enter(player, duration)`, `leave(player)`, and `healthRegeneration(player)` and
`foodRegeneration(player)`, the pace now as a multiple of vanilla's (1.0, vanilla's own pace, outside
combat mode), for a plugin that regenerates something itself, and `flagBlow(event, critical, piercing)`, with which a
plugin that works out its own critical and piercing blows tells the damage indicator what a blow was (the event carries
neither: `isCritical` is vanilla's alone), and `refreshBows(player)`, which marks held bows with their draw time again. Events: [events.md](events.md#versatiarpg-combat).

## Corner cases

- **A hit resets the timer** to `duration` and fires no event; it never shortens a longer time a plugin
  gave with `enter`.
- **Only players** enter combat mode; a creature's hit puts the player into it.
- **A cancelled hit** starts nothing.
- **Sneak without a movement key**, or with only opposite ones (A and D), is plain sneaking and never a dodge.
- **No dodge** while flying, gliding, swimming, riding or in a riptide, nor in spectator mode, nor during the
  cooldown; none of these fires `DodgeEvent` or a message.
- **A denied dodge** starts no cooldown; the player still sneaks, as the client lets them.
- **A blow flagged** with `flagBlow` counts for its event alone, and is critical or piercing when the flag or the event
  says so.
- **A blow that deals less** than half of the last place shown, `scale` applied (under 0.5 with `decimals: 0` and `scale: 1.0`), shows no indicator.
- **A reload** keeps the time of players in combat mode; the new `duration` applies from their next hit.
