# VersatiaRpg-Skills

A skill bar on the hotbar for the skills any plugin adds with `@Skill`. The first `bar-size` slots of
the hotbar (slots 1–6 by default) are the bar's places: a place with a skill always holds its icon and
never an item, and a place without one is an ordinary slot until a skill takes it. Picking a slot with
an icon, with its key or the mouse wheel, never moves the hand there: it uses the skill. A server may ask
for Shift held out of combat mode (`out-of-combat: sneak`). VersatiaRpg-Skills knows no classes, levels or
costs and deals no damage: a server's own plugin grants skills, and the plugins adding them do what they
do.

## The bar

| What | What happens |
|---|---|
| a skill granted | it takes the first free place; an item in that slot goes into the inventory, what does not fit to the ground |
| picking its slot | cancelled, so the hand keeps what it held, and the skill is used; under `out-of-combat: sneak`, out of combat mode only with Shift held |
| without Shift, under `sneak` | the action bar says to hold Shift (`sneak-to-use`) |
| a hit | a skill's damage is a hit of the player's: with VersatiaRpg-Combat it starts combat mode as any hit does, and a skill that hurts nobody starts none |
| cooldown | the icon takes the cooldown look, with the bar of a damaged tool under it filling as the cooldown passes |
| a use that lasts | while `lasting(player)` answers, the icon takes the active look, its count the seconds left |
| a hand on an icon | moves to the first slot without one |
| a skill that is not available | its icon leaves the bar and the skills after it move up; it comes back to its place once available |

The database is the truth and the icons only show it: they are made as a player joins, respawns or plays
a character, and whenever the skills change, and taken away as the player leaves, before a change of
character and when the plugin stops, so that no saved inventory holds them. A death drops none.

## Configuration

```yaml title="plugins/VersatiaRpg-Skills/config.yml"
bar-size: 6
out-of-combat: always
use-underwater: false
use-in-air: false
cooldown-icon:
  material: gray_dye
```

| Key | What it is |
|---|---|
| `bar-size` | how many slots of the hotbar, from slot 1 on, are the bar: 1 to 8, so that one is always left for items |
| `out-of-combat` | `always`, the default: picking its slot uses a skill; `sneak`: out of combat mode, only with Shift held, so that scrolling through the hotbar uses none by accident. A server without VersatiaRpg-Combat has no combat mode, so `sneak` means Shift every time there |
| `use-underwater` | whether a player may use a skill under water, while their air bar shows: `false`, the default, tells them they cannot |
| `use-in-air` | whether a player may use a skill in the air, standing on nothing while neither swimming, climbing nor riding: `false`, the default, tells them they cannot |
| `cooldown-icon` | the icon of a skill while it cools down, `material` and an optional `model`, unless the skill's icon names a `cooldown-model` |

A skill may decide `use-underwater` and `use-in-air` for itself, next to its icon (Adding a skill); a key its
icon leaves out follows this file.

With VersatiaRegions on the server, a region forbids skills with the value `skills: false` in its
`regions.yml`, and a region inside it allows them again with `skills: true`: the innermost region that sets
`skills` decides, and a place where none does allows them. A player trying one there reads `region`.
VersatiaRpg-Skills denies its own `SkillUseEvent` at the lowest priority, so a server's glue may lift it.

`messages/skills.yml` holds the lines players read: `cooling-down`, `use-denied`, `underwater`, `in-air`,
`region` and `sneak-to-use`.
`styles.yml` ships `skillLore`, the style of every line of a skill's lore on its icon and of the lines
other plugins add above or below it; a skill's name
in a message takes the style `skill` where the server defines one.

## Adding a skill

```kotlin
@Skill("whirlwind")
class WhirlwindSkill : SkillAction {
    override val cooldown = 12.seconds

    override fun use(use: SkillUse) {
        val around = use.player.getNearbyEntities(3.0, 2.0, 3.0).filterIsInstance<LivingEntity>()
        around.forEach { use.hit(it, 4.0 + use.level) }
    }
}
```

The plugin lists VersatiaRpg-Skills under `softdepend`, compiles against it with `compileOnly`, and
describes the skill in its own files: the name, `skill.<id>.name`, required, and the lore,
`skill.<id>.lore`, in its messages; the icon, `material`, required, and the models of the server's
resource pack, `model`, `cooldown-model`, `unusable-model`, `unaffordable-model` and `active-model`, at the top of the skill's own file, `skills/<id>.yml` of its
data folder, when the plugin keeps a file per skill, and under `skills.<id>` of its `config.yml`
otherwise. Next to the icon, `use-underwater` and `use-in-air` may let this skill, or keep it from being, used
there, whatever the server's `config.yml` says; a key left out follows it. A reload of the plugin reads them again. The skill hurts with `use.hit(target, amount)`, as the player, so PvP, protected
regions and VersatiaRpg-Combat treat it as any hit of theirs; the answer says whether the hit landed, its
damage event not cancelled once every plugin had its say.

A skill that needs something in the player's hands says so with `equipped(player)`, `true` by default: while it
answers `false`, the icon of the ready skill shows `unusable-model`, if the skill names one. The icons follow it
within a quarter of a second. It changes the look only: a listener of `SkillUseEvent` keeps the skill from being
used and says why.

A skill that costs something, such as energy, says whether the player has it now with `affordable(player)`, `true` by
default: while it answers `false`, the icon of the ready skill shows `unaffordable-model`, if the skill names one,
unless it shows `unusable-model` already. It follows as `equipped` does and changes the look only.

A skill the player may not have at all for now, such as one of a shield they do not carry, says so with
`available(player)`, `true` by default. While it answers `false` the icon leaves the bar, the skills after it
move up, the slots past the last skill stay as they are, and the skill cannot be used. That the player knows it,
its place and its cooldown stay. The bar follows within a quarter of a second.

A skill that charges as its player plays, by blocking blows or dealing them, instead of cooling down for a while,
answers `charge(player)` from 0 to 1, `null` by default. Below 1 its icon shows `cooldown-model` (or `active-model`
while it is on) with the bar of a damaged tool under it, filling with the charge in steps of 1%; full, the ready
icon glints. Such an icon is a stack of one item. The icons follow it within a quarter of a second. It changes the look
only: a listener of `SkillUseEvent` keeps the skill from being used before it is full and says why.

A cooling icon is a stack of one item too: the same bar fills evenly from the moment its cooldown was set to its end,
whether its use set it or `Skills.cooldown`. A cooldown shortened meanwhile moves the bar ahead, one set to end later
starts it anew. A skill whose use lasts a while, such as a buff, answers `lasting(player)` with the time it still lasts,
`null` by default and once it is over. Meanwhile its icon shows `active-model` (or the ready look) and counts the
seconds left, rounded up and at most 99, without a bar, which a stack of more than one item cannot have; then the bar
shows the rest of the cooldown, from empty.

## API

`Skills`, exposed to the plugins started after VersatiaRpg-Skills: `grant(player, id)` (the skill takes
the first free place of the bar), `revoke(player, id)`, `known(player)`, `loadout(player)` (the places of the bar),
`shown(player)` (the hotbar slots as they are now, with the unavailable skills left out),
`place(player, id, place)`, `use(player, id)` (as picking its slot, Shift or not),
`cooldown(player, id, duration)` and `refresh(player)` (makes the icons of the bar anew, after what a
`SkillIconShowEvent` listener adds to them changed). A passive skill is one the player switches on and off: it has a `cooldown` of zero, answers
`SkillAction.active(player)`, and its icon shows `active-model` of its file while it is on (an animated texture of the
resource pack makes it pulse). `registered` holds the ids of every skill registered now,
and `icon(player, id)` makes the icon of one as the bar shows it ready, for a menu of your own. With VersatiaRpg-Characters the skills, the bar and the cooldowns
belong to the character played, else to the player; all of them are in the database
(`database/migrations`). Events: [events.md](events.md#versatiarpg-skills).

## Corner cases

- **The mouse wheel** uses a skill when it scrolls onto an icon; under `out-of-combat: sneak`, out of
  combat mode without Shift, it stops at the icon.
- **A cooldown goes on while the player is away**: its end is saved, so leaving and joining again ends
  none. One longer than 99 seconds shows 99 until 99 seconds are left, since a stack holds at most 99
  items.
- **An item in a slot a skill takes**, granted or placed there, put there by another plugin or by a start
  kit of VersatiaRpg-Characters, goes into the inventory; what does not fit lands at the player's feet.
- **Icons stay in their slots**: they cannot be clicked, dragged, dropped, swapped or used. A player in
  creative mode sets their slots themselves, so they can make a copy of an icon; it does nothing and goes
  at the next refresh of the bar.
- **A full bar**: a skill learned then has no place, and takes the first place a forgotten skill frees.
- **A skill whose plugin is not on the server** stays known and keeps its place, an ordinary slot until
  the plugin is back.
- **A smaller `bar-size`** leaves the skills past it known, off the bar, until it grows again.
- **Without VersatiaRpg-Characters** the skills belong to the player; a server adding Characters later
  starts every character with none.
