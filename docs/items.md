# VersatiaRpg-Items

Types of items in `items.yml`: the material an item of a type is made of, the stats it gives in its slot
through VersatiaRpg-Stats, what a player needs to wear or hold it, and the lore that tells it. The
material's own attributes are gone, their effect and their lines alike: an item gives only its type's
stats.

## Types

```yaml
# plugins/VersatiaRpg-Items/items.yml
items:
  short_sword:
    material: iron_sword
    model: rpg:short_sword      # optional, a model of the server's resource pack
    slot: hand                  # hand, off_hand, head, chest, legs or feet; the material's own by default
    stats:
      minecraft:attack_damage: 6
      minecraft:attack_speed: -2.4
      rpg:critical_chance: 5
    multipliers:                # optional, fractions: -0.2 is -20%
      minecraft:movement_speed: -0.05
    requires:
      level: 10
      classes: [warrior, barbarian]
      stats: {rpg:strength: 30}
```

An item keeps its type's id in its data (`versatiarpg-items:type`), beside the values other plugins
write there. Its name (`item.<id>.name` of `messages/items.yml`), lore, model and material follow the
type, given again whenever the item is touched: when it changes in a player's inventory, when they join,
when they open the inventory it lies in, and at a reload of the plugin. The stats are vanilla attributes
and stats of the stats.yml of VersatiaRpg-Stats; a stat the server lacks, a class VersatiaRpg-Characters
does not list and a type without a name fail the start or the reload, naming them.

`stats` are added to what the player has. `multipliers` multiply it: the multipliers of one stat from
all the items a player wears and holds multiply together (-0.2 and -0.15 give 0.8 × 0.85 = 0.68), and
the product multiplies the stat after everything else adds up. The lore shows each as `lore.multiplier-line`
(`{stat}`, `{percent}` with its sign), or a line of its own, `lore.multiplier.<namespace>.<name>`.

`droppable: false` keeps players from dropping the items of a type (`locked.drop` of the messages tells them), a
dispenser from ejecting them, and keeps them in the inventory of a player who dies. `tradeable: false` keeps them out of
the trades of villagers and wandering traders and, with VersatiaTrade, of trades between players (`locked.trade`).
Containers are not restricted. Both are read from the type, so a change applies to the items players hold already.

## Looks and parameters

`model` is an item model of the server's resource pack, `equipment` (a worn type only) an equipment of it,
shown on the body in place of the material's own. Both may name the type's `parameters` as `{name}`: the
values an item is made with, `required` those every item has and `optional` those it may have. They stay in the item's data
(`versatiarpg-items:parameters`), so the item shows the model and equipment of its own values:

```yaml
items:
  shadow_helmet_1:
    material: leather_helmet
    model: shadow:light_1_helmet_{upgradeLevel}
    equipment: shadow:light_1_{upgradeLevel}
    parameters:
      required: [upgradeLevel]
```

`/items give Steve shadow_helmet_1 upgradeLevel:8` makes one with the model `shadow:light_1_helmet_8`
and the equipment `shadow:light_1_8`; `items.create("shadow_helmet_1", 1, mapOf("upgradeLevel" to "8"))`
does the same in code, and `items.parametersOf(item)` reads them (`{upgradeLevel=8}`). A value is 1 to 64 lower-case letters, digits, `_`, `-` or `.`, so that it fits an
id. `parameter-defaults` of `config.yml` (`upgradeLevel: 0`) gives the value of a required parameter left out, in the command and in
`items.create` alike; a required one without a default must be given. A worn type with an equipment keeps its material's equip sound.

A plugin adds a parameter of its own with `items.addParameter(plugin, "quality", QualityParameter())`, an `ItemParameter` naming its
`values` and the types it `appliesTo`. It is given like a type's (`quality:3`), its `apply` writes it to the item's data before
`ItemCreateEvent`, and `parametersOf` leaves it out, since the plugin may change it later.

## Reach

```yaml
items:
  war_hammer:
    material: iron_sword
    attack-range: {min: 2, max: 4.5}   # blocks from the eyes; no hit on what stands closer
```

`attack-range` gives the item the range of attack of vanilla's spears (their margin around the target,
2 blocks more in creative), for an item held in the main hand. Without it the item keeps its material's:
a spear's own, or the player's `minecraft:entity_interaction_range`.

## Sets

```yaml
# plugins/VersatiaRpg-Items/items.yml
sets:
  set_mage: [mage_helmet_1, mage_chestplate_1, mage_leggings_1, mage_boots_1]
```

A set is types `/items give` gives together; its id differs from every type's, and a set that names a type
items.yml lacks fails the start or the reload. `/items give Steve set_mage upgradeLevel:6` gives one of each
type, `/items give Steve set_mage 2 upgradeLevel:6` two. The set takes the parameters of its types: one any
type requires is required of the set, and a name several types share is one parameter whose value goes to every
type that has it (a value for a name no type has is refused). A set is a thing of the command alone: the `Items` API and the dialogues
know types only.

## Requirements

`level` is the vanilla experience level, `classes` the classes of VersatiaRpg-Characters, `stats` the
least values of stats of the stats.yml of VersatiaRpg-Stats, read without what items give, so that no
item can be worn on the strength it gives itself. In survival and adventure a player who misses one can
neither wear nor hold the item: it goes into no armor slot and not into the off hand, the hotbar passes
over its slot in the direction scrolled, and using it does nothing. A worn item that stops being theirs
to use (a level lost) moves into their inventory. In creative and spectator nothing is stopped, but only
the items whose requirements a player meets give stats.

Another plugin adds a kind of its own, written in `requires` under its name, and calls
`items.refresh(player)` when the state it reads changes for a player:

```kotlin
class RankRequirement(private val messages: Messages) : Requirement<String> {
    override fun read(section: ConfigurationSection, key: String) = section.getStringOrThrow(key)

    override fun isMet(player: Player, value: String) = player.hasPermission("group.$value")

    override fun lines(value: String, view: LoreView) = messages["lore.rank"].lines(arg("rank", value))
}

items.addRequirement(plugin, "rank", RankRequirement(messages))
```

## Stats

The items a player wears and holds give their stats as the part `items` of VersatiaRpg-Stats, each in its
type's slot and only while the player meets its requirements. `ItemStatsEvent` lets a plugin change what
an item gives from its data, such as a tier's multiplier or bonuses, in `stats` and in `multipliers`; the lore shows the same numbers.

## Lore

```yaml
# plugins/VersatiaRpg-Items/config.yml
lore:
  order: [description, space, stats, space, requirements, space, shop]
  hidden-stats: [minecraft:attack_speed]
  decimal-separator: ','
  decimals:
    rpg:
      defense: 0
```

The parts of Items are `description` (`item.<id>.lore`, then the item's own, `items.describe(item, lines)`,
kept in its data), `stats` (what the item is, `item.<id>.kind` or
its slot's `lore.kind.<slot>`, then a line per stat, `lore.stat-line` or a line of its own,
`lore.stat.<namespace>.<name>`, with `{value}` and `{percent}`, the value times 100),
`requirements` (`lore.requirement.*`, below) and `unusable` (`lore.unusable-notice`, only for a player who
misses a requirement; in no order by default); the parts of other plugins go under their ids (`items.addPart(plugin, "tier", TierPart())`) and stay empty while no
plugin adds them. A part's header, `lore.header.<part>`, shows only over a part with lines; an empty
text (`""`) is no header, as it is no line of `kind`. `space` is an
empty line only between two parts with lines, and never next to `force-space`, which is an empty line
wherever it stands. Every line takes the style `itemLore`; a line of another plugin keeps its own
formatting, the style filling what it leaves open. `items.addNameHook` changes the name, such as an
upgrade's `+3`, and `items.addScopeHook` puts the whole lore of an item in a style scope, such as its
tier's, whose names (heading, label, accent) apply inside it. `items.addTooltipStyleHook` gives an item
a tooltip style of the resource pack, such as its tier's frame, `rpg:tier_rare`; of several hooks giving
one, the hook added last wins. The style is written on the item and, with VersatiaModule-ItemViews, worked out again for
each player. `items.addEquipmentHook` changes the equipment a worn item of a type with an `equipment` shows, such as a copy
of it decorated for the item's tier, `rpg:plate_rare`; null leaves it, and each hook gets what the one before gave. `items.addModelHook` does the same to the `model` of an item.

**A line of lore is at most 40 characters**, spaces included and the tags of styles not counted. Keep to it in every
text written for the lore, `item.<id>.lore` of the messages first of all: Items does not wrap lines itself, so the
writer breaks them. A word that would take the line past 40 characters starts the next line; a single word longer than
that is broken so that no line passes the limit.

Numbers show up to two decimals after `decimal-separator`; a stat under `decimals` always shows exactly as
many as it says (`rpg.defense: 0` writes 48.73 as `49`).

A requirement has three texts, `lore.requirement.<level|classes|stat>.<state>`: `met` and `unmet` as the
player looking at the item meets it, with VersatiaModule-ItemViews, and `neutral` in the lore written on
the item. `{missing}` is what they miss, 7 levels or 5 of a stat (`{missing-percent}` that times 100),
rounded up, and empty for a class. One text in place of the three (`lore.requirement.level: "..."`) serves
every state.

Without VersatiaModule-ItemViews the lore is written on the item, the same for every player. With it
the item carries none: the module asks Items for the name and lore of every item a player is sent,
worked out for that player and the window they have open (`LoreView.viewer`, `LoreView.context`).
What a player misses of an item's requirements is worked out on the server thread, when what it reads
may have changed (joining, a level, a character, a required stat, `items.refresh`), and shows by
`lore.unusable`: `requirements` puts the lines they miss in the style `unmetRequirement`, `item` the
whole item, name and every line, in `unusableItem`, and `frame` does what `requirements` does and shows
the item in the tooltip style `lore.unusable-tooltip` with `lore.unusable-name-suffix` of the messages after its name,
the rest as it is. Parts, hooks and the lines of kinds of
requirement then run on the threads of players' connections, and so does `ItemStatsEvent`, as an
asynchronous event.

```yaml
# plugins/VersatiaRpg-Items/config.yml
lore:
  order: [description, space, stats, space, requirements, space, unusable]
  unusable: frame
  unusable-tooltip: rpg:unusable   # assets/rpg/textures/gui/sprites/tooltip/unusable_frame.png and unusable_background.png
```

## Dialogues

With VersatiaNpcs on the server, its dialogues give, take and name items. An item is a type of `items.yml`
(`friend_sword`) or `minecraft:` and a Minecraft item (`minecraft:dirt`), a plain one with no data of its own; a number
of them is written `{item: friend_sword, amount: 2}`.

| Name | Kind | Does |
|---|---|---|
| `give` | action | gives the player the items; refuses while their inventory has no room for them (`dialogue.no-room`) |
| `take` | action | takes the items from the player's inventory; refuses while they hold fewer (`dialogue.missing`) |
| `item` | condition | holds while the player has the items in their inventory |
| `<item:friend_sword>` | tag | the item's name, `item.<id>.name` of the messages, or a Minecraft item's in the player's language |

The tag is a server tag (`ItemTag`): it works in every plugin's texts, with or without VersatiaNpcs. A type whose items
need parameters cannot be given by a dialogue. The actions of one list are checked together, in the
order written, on a copy of the inventory (`Talk.plan`): a `take` makes room for a `give` after it, and
two `give` need room together.

## Corner cases

- **An item whose type items.yml no longer has** keeps its look and gives nothing.
- **A model or equipment naming an optional parameter an item was made without** is left out: the item
  shows its material's own.
- **A parameter added to a type later** has no value in the items made before; one made required leaves
  their model or equipment out the same way.
- **A kind of requirement no plugin adds** is met by nobody; once the server started it is logged, and a
  later reload of Items naming it fails.
- **A worn item whose requirements stop being met while the inventory is full** stays on: it gives
  nothing, shows as unusable, and moves into the inventory at the next change there that leaves a free
  slot (storage first, then the hotbar).
- **In creative mode** a player can put on and hold any item, one they cannot use too, which then gives
  nothing. Back in survival or adventure such an item goes from their armour and off hand into the
  inventory at once, where there is room, and the hotbar passes over it again.
