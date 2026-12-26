# VersatiaRpg-Quests

Quests whose objectives form a state machine: a quest goes from a start objective through stages to a finish, which
completes it, or a fail. With VersatiaRpg-Characters every character runs quests of its own, and a player who plays no
character (in the lobby) has none; without it the quests are the player's. Where each one is lives in the database,
saved at every change.

## A quest file

Every file of `plugins/VersatiaRpg-Quests/quests/` is a quest, its id the path without `.yml` (`town/landfall`):

```yaml title="plugins/VersatiaRpg-Quests/quests/town/landfall.yml"
title: "Landfall"
objectives:
  start:
    type: start
    text: "Dry land at last. Talk to the captain."
    next: find-guard
    branches: [gave-up]
  find-guard:
    text: "The guards pay well. Bring two friend swords to <npc:6>."
    npc: 6
    near-distance: 10
    completion: npc
    next: done
    conditions:
      - item: friend_sword
        amount: 2
        consume: true
      - kill: zombie
        amount: 3
    checklist:
      - text: "Talk to the captain"
        done: true
      - "Find the guard"
  done:
    type: finish
    text: "The guard hired you."
  gave-up:
    type: fail
    text: "You turned the captain down."
```

| Key | Means |
|---|---|
| `title` | the quest's name players read |
| `type` | `start`, `state` (the default), `finish` or `fail`; a quest has at least one start, finish and fail |
| `text` | what the journal and the messages say of the objective; MiniMessage, with `{player}` and the server's tags |
| `next` | where completing the objective leads; the first finish when a stage names none |
| `branches` | other objectives a dialogue or a command may move it to |
| `npc` | the Citizens NPC the player is sent to: particles above it and the distance on the action bar |
| `near-distance` | within so many blocks the action bar says the objective is near (0, the default, never) |
| `completion` | what completes the objective once its conditions are met: `auto` (meeting them), `npc` (a right click on its NPC) or `dialogue` (an action of a dialogue, the default) |
| `conditions` | what the objective asks for, each a kind and its value |
| `checklist` | lines the journal shows under the objective, each ticked with `done: true` |

An ending has no `next`, nothing leads back to a start, and the stages may not loop; a mistake fails the reading
naming its place, and a file changed while the server runs is read again before a quest is next used.

## Conditions

| Kind | Value | Holds when |
|---|---|---|
| `kill: zombie` | a creature (`minecraft:zombie`), with `amount` | the player killed so many while the objective was active; an NPC never counts |
| `item: friend_sword` | a type of VersatiaRpg-Items or a material (`minecraft:carrot`), with `amount` and `consume` | the player carries so many; with `consume: true` they are taken when the objective completes |
| `region: harbour` | a region of VersatiaRegions, in the layer `objectives.region-layer` | the player stands in it |

Other plugins add kinds through `Quests.addCondition`.

## Configuration

`config.yml` says how often `completion: auto` objectives are checked and the markers drawn
(`objectives.check-interval-ticks`), the layer of regions, the particles above an objective's NPC
(`objectives.marker.*`), whether the action bar shows its distance (`objectives.action-bar.enabled`) and whether the
journal lies in the corner of the inventory's crafting grid (`journal.crafting-slot`, off by default).
`messages/quests.yml` holds every text; `styles.yml` ships the style `quest`, a quest's name in every plugin's
messages, and the scope `journal`, darker names for the book's light paper. `/versatia reload quests` applies a change.

## Commands

| Command | Permission | Default | Does |
|---|---|---|---|
| `/quest` | `versatia.quests.command.quest` | everyone | opens your journal |
| `/quests start [player] <quest> [start]` | `versatia.quests.command.quests` | operators | starts a quest anew, at a start objective |
| `/quests next\|back [player] <quest> <objective>` | the same | operators | moves it to an objective it leads to, or back to one leading to where it is |
| `/quests complete\|finish\|fail\|remove [player] <quest>` | the same | operators | completes its objective, ends it, or forgets it |
| `/quests list [player]` | the same | operators | lists the quests of a player online |

A `[player]` left out is you; the console names one.

## API

A plugin injects `Quests`:

| Member | Does |
|---|---|
| `ids` | the ids of the quests read |
| `status(player, quest)`, `objective(player, quest)`, `active(player)` | where a player is with their quests |
| `start(player, quest, entry, anew)` | starts a quest |
| `move(player, quest, objective)` | moves it to an objective it leads to, or any ending |
| `complete(player, quest)` | completes the objective it is at, when its conditions are met |
| `finish(player, quest)`, `fail(player, quest)` | ends it at its first finish or fail |
| `remove(player, quest)` | forgets it |
| `addCondition(plugin, kind, condition)` | adds a kind of condition, an `ObjectiveCondition` |

A change answers a `QuestResult`: `DONE`, or why not (`NO_OWNER`, `UNKNOWN_QUEST`, `CONDITIONS_UNMET`, `DENIED`, ...).
Calls belong on the server thread; every change fires an event ([events](events.md#versatiarpg-quests)).

```kotlin
@ConditionalOnPlugin("VersatiaRpg-Quests")
class LevelCondition : ObjectiveCondition<Int> {
    override fun read(value: QuestValue) = value["level"].int()
    override fun progress(player: Player, value: Int) = ConditionProgress(minOf(player.level, value), value)
    override fun describe(value: Int) = Component.text("Level $value")
}
```

Register it in a `PLUGIN_START_ONLY` function: `quests.addCondition(plugin, "level", LevelCondition())`. `consume` takes
what the condition uses up when the objective completes, and `keys` names the keys its entry holds besides its own.

## Dialogues

With VersatiaNpcs on the server, its dialogues move quests and ask about them:

| Name | Kind | Does |
|---|---|---|
| `quest: {id: landfall, action: start}` | action | `start` (at the start `objective` names), `complete`, `finish`, `fail`, or the id of an objective to move to; a choice holding it shows only while it can be done, with what is missing under it |
| `quest: {id: landfall, status: active, objective: find-guard, conditions-met: true}` | condition | every part given holds; `status` is `not-started`, `active`, `completed` or `failed` |

The quest and objectives a dialogue names are checked when the dialogues are read.

## Corner cases

- **A deleted character** takes its quests along.
- **A quest file changed under a running quest**: a run at an objective the file lost stays where it is, out of the
  journal and the markers, until a command moves it.
- **Kills** count only toward the objective active when they happen; a move to another objective starts the count
  anew.
