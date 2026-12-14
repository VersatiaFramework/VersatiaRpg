# VersatiaRpg

An RPG engine for Paper 26.3, built on the [Versatia framework](https://versatia.dev/): one plugin per
idea, each a thin layer over vanilla Minecraft that brings its concept, its events, its settings and an
API, and none imposing a server's own formulas. A server's own rules wrap them in a plugin of its own.

| Plugin | What it gives a server |
|---|---|
| [VersatiaRpg-Characters](docs/characters.md) | a character slot per class for every player; each character has its own place, inventories, health, food, effects and experience bar |
| [VersatiaRpg-Combat](docs/combat.md) | combat mode: started by a hit, its timer reset by every further one, with its own pace of health and food regeneration, and the damage players deal floating up from what they hit |
| [VersatiaRpg-Stats](docs/stats.md) | the stats of players and mobs, added up from the parts other plugins give, vanilla attributes included |
| [VersatiaRpg-Items](docs/items.md) | types of items in a file, with the stats they give, what a player needs to wear or hold them, and their lore |
| [VersatiaRpg-Skills](docs/skills.md) | a skill bar on hotbar slots 1–6 for the skills any plugin adds: a slot with a skill shows its icon, and picking it uses the skill; cooldowns go on while a player is away |
| [VersatiaRpg-Economy](docs/economy.md) | money in whole coins, a wallet for every character, or for every player without characters, kept in the database |
| [VersatiaRpg-Quests](docs/quests.md) | quests whose objectives form a state machine, with kills, items and regions to complete them, NPCs to find and a journal, kept in the database |
| [VersatiaRpg-Monsters](docs/monsters.md) | monsters of files, with stats for every level, experience, money and drops for a kill, and a bar of their health, living in packs in the regions of VersatiaRegions |
| [VersatiaRpg-Stealth](docs/stealth.md) | stealth: a player in the dark is hidden from everyone beyond the range of their locator bar dot, until they attack, shoot, are hit or stand up from sneaking |

> In development: VersatiaRpg-Characters, chosen with commands, VersatiaRpg-Combat, VersatiaRpg-Stats, VersatiaRpg-Items, VersatiaRpg-Skills, VersatiaRpg-Economy, VersatiaRpg-Stealth, VersatiaRpg-Quests and VersatiaRpg-Monsters.

Documentation (experimental): [for plugin developers](https://versatia.dev/experimental/plugins/rpg)
and [for server admins](https://versatia.dev/admin/experimental/rpg). Every event the plugins fire:
[docs/events.md](docs/events.md).

## Installing

Each plugin is a JAR of its own; none needs another. Put `VersatiaRpg-Characters.jar` into `plugins/`
and start the server. It needs:

| Plugin | Dependency | What for |
|---|---|---|
| VersatiaCore | required | the framework |
| VersatiaModule-Database | required | the characters' data; a SQLite file in `plugins/VersatiaRpg-Characters/` unless its `database.yml` names another database |
| CommandAPI | optional | `/character` and `/characters`; without it, characters are played through other plugins only |
| VersatiaRpg-Combat | optional | with it, nobody changes or creates a character in combat mode |
| VersatiaNpcs | optional | with it, NPCs may wear the looks of the `skins` folder (`/npcs skin set characters <look> <rank>`), and their dialogues remember per character |

`VersatiaRpg-Combat.jar` and `VersatiaRpg-Stealth.jar` need VersatiaCore only (required), and `VersatiaRpg-Stats.jar` VersatiaCore
(required) and CommandAPI (optional, for `/stats`). `VersatiaRpg-Items.jar` needs:

| Plugin | Dependency | What for |
|---|---|---|
| VersatiaCore | required | the framework |
| CommandAPI | optional | `/items` |
| VersatiaRpg-Stats | optional | the stats items give and require; without it, a type of `items.yml` with stats fails the start |
| VersatiaRpg-Characters | optional | the classes items require; without it, a type requiring classes fails the start |
| VersatiaModule-ItemViews | optional | the lore rendered for each player, with what they miss of an item's requirements marked; without it, the lore is written on the item, the same for everyone |
| VersatiaNpcs | optional | items in its dialogues: the actions `give` and `take` and the condition `item` |
| VersatiaTrade | optional | keeps the items of a type with `tradeable: false` out of trades between players |

`VersatiaRpg-Skills.jar` needs:

| Plugin | Dependency | What for |
|---|---|---|
| VersatiaCore | required | the framework |
| VersatiaModule-Database | required | the skills players know, their places on the bar and their cooldowns; a SQLite file in `plugins/VersatiaRpg-Skills/` unless its `database.yml` names another database |
| VersatiaRpg-Combat | optional | a skill that hurts someone starts combat mode as any hit does; with `out-of-combat: sneak`, a skill needs Shift out of combat mode |
| VersatiaRpg-Characters | optional | the skills belong to the character played; without it, to the player |
| VersatiaRegions | optional | a region of its `regions.yml` may forbid skills with `skills: false` |

`VersatiaRpg-Economy.jar` needs:

| Plugin | Dependency | What for |
|---|---|---|
| VersatiaCore | required | the framework |
| VersatiaModule-Database | required | the wallets; a SQLite file in `plugins/VersatiaRpg-Economy/` unless its `database.yml` names another database |
| CommandAPI | optional | `/money` and `/economy` |
| VersatiaRpg-Characters | optional | a wallet for every character; without it, one for every player |
| VersatiaNpcs | optional | money in its dialogues: the actions `give-money` and `take-money` and the condition `money` |

`VersatiaRpg-Quests.jar` needs:

| Plugin | Dependency | What for |
|---|---|---|
| VersatiaCore | required | the framework |
| VersatiaModule-Database | required | where each player is with their quests; a SQLite file in `plugins/VersatiaRpg-Quests/` unless its `database.yml` names another database |
| CommandAPI | optional | `/quest` and `/quests` |
| VersatiaRpg-Characters | optional | quests for every character; without it, for every player |
| Citizens | optional | objectives completed at an NPC, particles above it and its distance on the action bar |
| VersatiaRegions | optional | the condition `region` |
| VersatiaRpg-Items | optional | its types in the condition `item`; without it, materials only |
| VersatiaNpcs | optional | quests in its dialogues: the action and the condition `quest` |

`VersatiaRpg-Monsters.jar` needs:

| Plugin | Dependency | What for |
|---|---|---|
| VersatiaCore | required | the framework |
| CommandAPI | optional | `/monsters` |
| VersatiaRegions | optional | the regions packs live in; without it no pack appears |
| VersatiaRpg-Combat | optional | a monster regenerates slower while the player it targets is in combat mode |
| VersatiaRpg-Economy | optional | the money of kills |
| VersatiaRpg-Items | optional | its types among the drops; without it, plain items only |

## Configuring

`plugins/VersatiaRpg-Characters/config.yml` lists the classes, one character slot each:

```yaml
classes: [warrior, mage, archer]
```

`plugins/VersatiaRpg-Characters/starts.yml` says where a new character starts, what it carries and its
effects, for every class and, part by part, for one class; the `/characters start` commands write it from
where an admin stands, what they carry and the effects they have. Every new character starts at
experience level 1, with full health and food. `skins/` gives the skin of each class by rank,
`lobby.yml` where players who play no character are sent, and `resume-last-character: false` in
`config.yml` makes every player join in the lobby, their character put away.

The names players read are in `plugins/VersatiaRpg-Characters/messages/characters.yml`, `class.<id>`,
with every other text of the plugin. `/versatia reload characters` applies a change. See
[docs/characters.md](docs/characters.md).

`plugins/VersatiaRpg-Combat/config.yml` says how long combat mode lasts, which hits start it and the
pace of health and food regeneration in it; `/versatia reload combat` applies a change. See
[docs/combat.md](docs/combat.md).

`plugins/VersatiaRpg-Stealth/config.yml` says how dark hides a player and how bright shows them again, the
players' waypoint ranges, how often it is checked, the shortest time between two changes and what reveals a player for how long;
`/versatia reload stealth` applies a change. See [docs/stealth.md](docs/stealth.md).

`plugins/VersatiaRpg-Stats/stats.yml` lists the server's stats besides vanilla's attributes, with their
defaults and bounds, and `messages/stats.yml` their names; `/versatia reload stats` applies a change. See
[docs/stats.md](docs/stats.md).

`plugins/VersatiaRpg-Items/items.yml` lists the types of items, with their material, stats and
requirements, `messages/items.yml` their names and descriptions, and `config.yml` the order of the parts
of every lore; `/versatia reload items` applies a change. See [docs/items.md](docs/items.md).

`plugins/VersatiaRpg-Skills/config.yml` says how many slots of the hotbar the bar takes, whether a skill
needs Shift out of combat (no by default) and the icon of a skill that cools down; each skill's name, lore and icon are in
the files of the plugin that adds it.
`/versatia reload skills` applies a change. See [docs/skills.md](docs/skills.md).

`plugins/VersatiaRpg-Economy/messages/economy.yml` names the currency in the forms its numbers take;
`/versatia reload economy` applies a change. See [docs/economy.md](docs/economy.md).

`plugins/VersatiaRpg-Quests/quests/` holds the quests, a file each, read again whenever one changes; `config.yml` says
how often objectives are checked, the particles above an objective's NPC, the action bar and whether the journal lies
in the inventory's crafting grid. `/versatia reload quests` applies a change. See [docs/quests.md](docs/quests.md).

`plugins/VersatiaRpg-Monsters/` holds the monsters in `monsters/`, their special attacks in `attacks/`, their traits in
`traits/` and their packs in `packs/`, a file each; `config.yml` says how monsters notice and chase players and how packs come back, and the
values `monster-packs` and `monster-spawns` of a region of VersatiaRegions how many packs it holds and where they appear. `/versatia reload monsters` applies a
change. See [docs/monsters.md](docs/monsters.md).

## Commands

| Command | Permission | Default | Does |
|---|---|---|---|
| `/character` | `versatia.characters.command.character` | everyone | lists your slots, with buttons to play or create |
| `/character play <class>` | the same | everyone | plays your character of the class, creating it in its free slot |
| `/characters <player>` | `versatia.characters.command.characters` | operators | lists a player's characters, online or not |
| `/characters delete <player> <class>` | the same | operators | deletes a character |
| `/characters start` | the same | operators | shows what new characters start with |
| `/characters start <location\|inventory\|effects> set [class]` | the same | operators | sets that part from you, for every class or one class |
| `/characters start <location\|inventory\|effects> clear [class]` | the same | operators | removes that part, so that every class's (or vanilla's) applies |
| `/characters lobby` | the same | operators | shows the lobby and the lobby of new accounts, each with a click teleporting there |
| `/characters lobby <set\|clear> [new-accounts]` | the same | operators | sets a place of the lobby where you stand, or removes it |
| `/characters lobby tp [new-accounts]` | the same | operators | teleports you to a place of the lobby |
| `/characters skin refresh <player>` | the same | operators | puts the player's skin on again and says which look and rank they wear |
| `/stats` | `versatia.stats.command.stats` | everyone | shows your stats and what each source gives them |
| `/stats <player>` | `versatia.stats.command.stats.others` | operators | shows the stats of a player online |
| `/items list` | `versatia.items.command.items` | operators | lists the types of `items.yml` |
| `/items give <player> <type> [amount] [name:value...]` | the same | operators | gives items of a type, made with the values of its parameters (`upgradeLevel:8`), what the inventory cannot hold dropped at the player's feet |
| `/money` | `versatia.economy.command.money` | everyone | shows your money |
| `/economy balance\|give\|take\|set <player> [amount]` | `versatia.economy.command.economy` | operators | shows or changes the money of a player online |
| `/quest` | `versatia.quests.command.quest` | everyone | opens your quest journal |
| `/quests start\|next\|back\|complete\|finish\|fail\|remove\|list <player> ...` | `versatia.quests.command.quests` | operators | starts, moves, ends, forgets or lists the quests of a player online |
| `/monsters spawn\|drops\|packs\|respawn ...` | `versatia.monsters.command.monsters` | operators | spawns a monster, shows its drops in percent, lists the packs of the regions or brings back those of a region |

## Other plugins

A plugin injects `Characters` (the character a player plays, their slots, playing one from code) or
`Combat` (whether a player is in combat mode, starting and ending it, the pace of regeneration) or
`Stats` (giving a part of an entity's stats, reading what they add up to) or `Items` (making items of a
type, what an item gives, whether a player may use it, parts of the lore and kinds of requirement of its
own) or `Skills` (granting and revoking skills, the bar, using a skill, setting a cooldown) or `Economy` (the money of a player, adding and taking it) or `Quests` (where a
player is with a quest, starting, moving and ending it, kinds of condition of its own) or `Monsters` (what an
entity is as a monster, spawning one, kinds of special attack and of trait of its own) or `Stealth`
(whether a player is in stealth and from whom they are hidden, revealing them), adds skills
with `@Skill`, and listens to the events of [docs/events.md](docs/events.md): stop a character from being
created or played, hand out a starter kit, follow who plays what, stop combat mode from starting, add a
cost to a skill, keep players out of stealth or let a viewer notice them, deny a quest's start or reward its end, or change what a monster's kill gives.

## Building

Requires JDK 25 and the Versatia artifacts in the local Maven repository (see the
[workspace scripts](https://github.com/VersatiaFramework)):

```bash
./gradlew build -x deployPlugin
./gradlew publishToMavenLocal
```

Each plugin is a subproject named after its directory (`characters` is VersatiaRpg-Characters); its
server JAR is `<directory>/build/libs/<plugin>-<version>-plugin.jar`, which carries the CommandAPI
Kotlin DSL, while the plain JAR is the published artifact. Copy `local.properties.example` to
`local.properties` and set `pluginsDir` to have `./gradlew build` copy every plugin to your server.

## License

Apache License 2.0; see [LICENSE](LICENSE).
