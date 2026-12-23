# VersatiaRpg-Characters

Every player has `slots` character slots (4 by default), numbered from 1. A slot is free until the player first
plays it; from then on it holds the character, until an admin deletes it. A character has **no class** when it is
created: the player chooses a slot, not a class, and a plugin gives the character one later with `Characters.assignClass`
(a teacher who talks to the player, say). The classes are those of `classes` in `config.yml`. Each character has its own
vanilla state, and the player plays one at a time.

## What a character keeps

| Data | Each character its own | Shared by the player's characters |
|---|---|---|
| place, respawn point (bed or anchor) | ✓ | |
| inventory with armour and off hand, ender chest | ✓ | |
| health, food, saturation, exhaustion, potion effects | ✓ | |
| experience bar (level, progress, total) | ✓ | |
| game mode, advancements, statistics, recipes | | ✓ |

A plugin that gives the experience bar another meaning, such as RPG levels, keeps it right; the bar
already belongs to the character.

## Playing a character

`/character play <slot>`, or `Characters.play(player, slot)` from code. A player types only the slot: a class in the
command is refused, so that no one is given a class by playing. A player with `versatia.characters.command.character.class`
(operators by default) may add the class with `/character play <slot> <class>`: the character of the slot is played, or
created with that class if the slot is free. `Characters.play(player, slot, classId)` does the same from code, and
`Characters.play(player, classId)` plays the character of that class, or creates one in the first free slot with it,
kept for plugins older than slots:

1. A free slot first fires `CharacterCreateEvent`, which another plugin may deny.
2. `CharacterSelectEvent`, which another plugin may deny too.
3. The state of the character left is captured and saved, with the new character and the mark of the
   one played, in one transaction.
4. Once that is saved, the player gets the target's state: the one it was left with, or, for a new
   character, its start ([The start](#the-start)). The first character of a player starts the same
   way: nothing the player carried before comes along.
5. The events of [events.md](events.md) follow.

While the change is being saved, the player cannot pick up, drop or move items, so that what was
captured stays theirs.

## The start

A new character starts with full health and food, an empty ender chest, at experience level 1, and
with what `starts.yml` gives every class (a character has no class of its own yet, so its start is that of
`every-class`; a class given later changes nothing of the state, which stays as it is):

```yaml title="plugins/VersatiaRpg-Characters/starts.yml"
every-class:
  location:
    ==: org.bukkit.Location
    world_key: minecraft:overworld
    x: 0.5
    y: 64.0
    z: 0.5
    pitch: 0.0
    yaw: 0.0
classes:
  mage:
    effects:
    - ==: PotionEffect
      effect: minecraft:speed
      duration: 600
      amplifier: 0
      ambient: false
      has-particles: true
      has-icon: true
```

The file holds locations, items and effects as Bukkit writes them; items go by slot under `inventory`.

| Part | Without it anywhere |
|---|---|
| `location`, where it starts | the spawn of the first world |
| `inventory`, the items by slot (0-35, armour 36-39, off hand 40) | nothing |
| `effects`, potion effects | none |

Each part comes from the class's own start, else from `every-class`, else from the column above; a part
replaces the one below it whole, so a class's inventory is its whole inventory. `/characters start
<part> set [class]` writes a part from the admin (where they stand, what they carry, the effects they
have), for every class without a class, and `/characters start <part> clear [class]` removes it;
`/versatia reload characters` reads a hand edit.

## Skins

A player wears the skin of their look: the look named after the class of the character they play,
`unclassed-look` of `config.yml` (`novice` by default) while it has none, or `none` while they play none (a character
without a class wears `none` when the folder has no skin of `unclassed-look`, and their own skin when it has neither, so no
skin file is needed for the classless), unless a plugin names another in `CharacterSkinChangeEvent` (a holiday's
look, a server's own variant of a class). The skins live in the `skins/` folder of the data folder: every
`.yml` file of it is read, and their `ranks`, `looks` and `free-slots` add up, so the definitions may be
spread over several files. `skins/players.yml` holds the players' skins, shipped with the plugin. Each look has a skin per rank: the
texture value and signature mineskin.org makes of a PNG file:

```yaml
# skins/players.yml
ranks:
  noble: group.noble
  premium: group.premium
looks:
  warrior:
    default: {value: "ewogICJ0aW1l...", signature: "QDBxAm9v..."}
    noble: {value: "ewogICJ0aW1l...", signature: "kR3fT0aX..."}
```

A look or a rank given in two files fails the start, naming both files; so does a rank a look uses that `ranks` does not
list. A plain `skins.yml` left in the data folder from before the folder fails the start too: move it to
`skins/players.yml`. `/versatia reload characters` reads the folder again.

A plugin reads the looks with `Characters.skin(look, rank)`, which gives the look's skin for the rank, the default one
when it has none for it, and `Characters.skinIds()`, every look with its ranks. Other servers read them through the skin
API below.

### Other plugins and NPCs

A plugin letting a person choose a skin reads `Characters.skinFiles()`, each file with the paths of its skins
(`looks/<look>/<rank>` and `free-slots/<look>/<rank>`), and the chosen one with `Characters.skinAt(path)`. The skins of
NPCs are no part of this folder: their own skins live in `plugins/MaRPG-NPC/skins/npcs.yml`, and MaRPG-NPC offers the
skins of this folder to them through `Characters.skinFiles()` and `Characters.skinAt(path)`. A top-level key other than
`ranks`, `looks` and `free-slots`, in a file of this folder, is skipped with a warning in the log; the rest of the file and
the other files are read as usual.

The server tag `<class>` (`ClassTag`) gives every plugin's texts, dialogues included, the class of the character
the argument `player` plays, as `class.<id>` of the messages names it (`class.unassigned` while it has none), and nothing in the lobby.

### Giving a character its class

```kotlin
characters.assignClass(character, "mage").thenAccept { result -> /* AssignResult */ }
```

`Characters.assignClass(character, classId, admin = false)` gives a character without a class one of `classes`, for a player
online or not; the future completes on the server thread with an `AssignResult`: `ASSIGNED`, `UNKNOWN_CLASS`, `HAS_CLASS`
(a class is only given while there is none, unless `admin` is true, which changes it), `NO_CHARACTER` or `DENIED`.
`CharacterClassAssignEvent` fires first and a plugin may deny it; `CharacterClassAssignedEvent` follows once it is saved.
The skin of the character, if its player plays it, is put on again with the look of the class, and the mannequin in the lobby
follows. `/characters class [player] <slot> <class>` does it for an admin, changing a class too; `none` in its place takes the class away with `Characters.clearClass`, which fires `CharacterClassClearEvent` first. Skills, quests and the like
that a class brings are the business of the plugin that listens to the event: Characters keeps the class and nothing else.

### The skin API

For other servers, `skin-api` in config.yml opens a read-only HTTP API, off by default. `GET /v1/skins` gives every
look with its ranks; `GET /v1/skins/<look>[/<rank>]` gives the skin's `value` and `signature` with the rank it is, or 404
when no file gives the look a skin. Every request carries `Authorization: Bearer <token>`, the token set in config.yml
(or read from `${env:NAME}`), and a request without it gets 401. The API listens on `host:port`, `127.0.0.1:8760` by
default: reach it from another server through a tunnel or a TLS reverse proxy, never straight from the internet. An
enabled API with an empty token fails the start.

A player holds the first rank whose permission they are given (`isPermissionSet` and `hasPermission`,
so an op holds none for being op), or `default`; a rank without a skin of its own wears `default`'s.
A look without a skin for the player wears their own skin, which the plugin keeps from before its first
change. Paper sends a new skin as a respawn of the player, so a skin goes on a tick after a join, and
nothing is sent when the skin stays the same. It goes on when a character becomes the one a player
plays, after a deletion, at every start and reload of the plugin, and on `Characters.refreshSkin` and
`/characters skin refresh [player]`, which also says which look and rank the player wears. A rank
change shows at the next of these; the plugin follows no permission plugin.

## Joining and the lobby

With `resume-last-character: true`, the default, in `config.yml`, a player who left playing a character
plays it on when they join, and `CharacterSelectedEvent` fires. With `false`, the character is put away
as they join, its state saved in the database as at a switch, and they play no character, with nothing,
in the lobby; should the save fail, they play it on where they left it and read `resume.failed`.

A player who plays no character joins in the lobby, if `lobby.yml` has a place for them: `new-accounts`
for a player without characters, `location` for any other, and `location` for both when `new-accounts`
is not set. Without a place, they join where vanilla puts them. `/characters lobby set [new-accounts]`
writes a place from where the admin stands, `/characters lobby clear [new-accounts]` removes it, `/characters lobby tp [new-accounts]` (a click of
`/characters lobby`) teleports there, and `/versatia reload characters` reads a hand edit.

The selection screen: where `lobby.yml` places a mannequin per slot (`mannequins`, keyed by the slot's number, written by
`/characters lobby mannequin set|clear <slot>`, `tp <slot>` teleporting there; a key that is a class id, as older files have,
means the slot of that class's place in `classes`). A key that is neither a slot of `config.yml` nor one of its classes
(a class removed from `classes`, say) is not shown and does not stop the start or a reload: the log warns about it and
names the slot it would take, in order, free slots first; the file is not changed, so change the key to that number
(`/characters lobby mannequin set <slot>` writes it for you). Each player in the lobby sees a mannequin of each of
their slots, theirs alone (entities visible to them only, never saved with the world). A character's
mannequin wears its look and its armour and off hand, with `selection.character` above it (class,
level, play time); a free slot's wears the skin of `free-slots` in `skins/`, with `selection.free`.
`CharacterSlotShowEvent` lets a plugin change the look and the text, or hide a slot; on
`Characters.refreshSkin` and `/characters skin refresh [player]` the player's mannequins take the skins
and texts it gives then, in place. A click, left or right, plays the character as `/character play`
does; players in the lobby are hidden from each other until they play a character. While anyone is in
the lobby, the chunks of the mannequins' places stay loaded.

## Where the state lives

Every character's state is in the database, and so is which character each player plays (the column
`playing`): the player file is never read for it, so a player may join any server of a network sharing
the database. The state of the character a player plays goes into the store every minute, which the
database's autosave writes (`stores.autosave`, 5 minutes by default), when they leave, when the plugin
stops and at every switch; at a join it is given back from the database. Plugins and tools that change
a player in the vanilla way, an inventory editor or a trade, need nothing for characters: what they
change is captured with the rest. A crash loses what changed since the last write; a crash during a
switch leaves the database with the switch done, which the next join applies, and nothing is doubled.
A player who quits while dead is saved as vanilla's respawn would leave them, so that their loot never
drops twice.

## Data

One table, `characters` under the plugin's prefix (`characters_` by default), one row per character:
the id, the player's UUID, the slot (unique per player), the class (empty until given), the times, the play time, its
state and whether its player plays it. The third migration rebuilt the table of the first versions, where the class was the
key: existing characters kept their class and got the slots of the order of their creation. Items are stored
as `ItemStack.serializeItemsAsBytes` writes them, which Paper upgrades when the game version changes.
A player's characters are loaded before they join; when the database cannot be read, the login is
refused, so nobody plays on missing data. Another plugin keeping data per character keys it by
`character.id` in its own tables and deletes it on `CharacterDeletedEvent`.

## Corner cases

- **No class**: the shipped `config.yml` lists none and `messages/characters.yml` names none, so nothing is
  appended to a server's files; characters stay without a class until the server lists its own, and a listed class
  without a name under `class:` fails the start or the reload, naming it.
- **A class removed from `classes`** keeps its characters; `/character` lists them as unavailable and
  nobody can play them until the class is back. A **slot above `slots`** (after the number was lowered)
  keeps its character too, which `/character` lists and the player plays with `/character play <slot>`, but the
  lobby has no mannequin for it and no new character is created there.
- **A class without a name in the messages (`class.<id>`)
  fails the start or the reload, naming it.
- **A character deleted while its player plays it** ends at once: the player goes, with nothing, to the
  lobby, else to the location of every class, and plays no character. Deleted while they are offline,
  the same happens when they join.
- **A world removed** since a character was left sends the character to its class's start location
  when it is played again.
- **A start for a class `config.yml` does not list** fails the start or the reload, naming it: remove
  it or add the class.
- **Combat mode**: with VersatiaRpg-Combat on the server, a player in combat mode cannot change or
  create a character; `CharacterSelectEvent` comes denied with `play.in-combat` and the time left.
- **The player quits during a switch**: the state of the character left is saved; they come back
  playing it, and the switch did not happen.
- **No character played**: a player who never created one plays as on any server, in the lobby of
  new accounts if there is one; the plugin changes nothing else about them. What they carry then is replaced when they create their first character, so on a
  server that installs the plugin late, players lose what they had before choosing a character.
