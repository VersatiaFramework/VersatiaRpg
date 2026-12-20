# Events

Every event the plugins of VersatiaRpg fire, all on the server thread. An event fired before something
happens is named in the present and may be denied; one fired after it is named in the past and only
informs.

## VersatiaRpg-Characters

Package `dev.versatia.rpg.characters.event`.

| Event | When | A listener can |
|---|---|---|
| [`CharacterCreateEvent`](#charactercreateevent) | before a character is created in a free slot | deny it, with a reason the player reads |
| [`CharacterSelectEvent`](#characterselectevent) | before a player starts playing a character | deny it, with a reason the player reads |
| [`CharacterCreatedEvent`](#charactercreatedevent) | after a character was created | hand out a starter kit |
| [`CharacterSelectedEvent`](#characterselectedevent) | after a player started playing a character, at a join too | apply its own data of that character |
| [`CharacterDeselectedEvent`](#characterdeselectedevent) | after a player stopped playing a character without leaving | put away its own data of that character |
| [`CharacterDeletedEvent`](#characterdeletedevent) | after an admin deleted a character | delete its own data of that character |
| [`CharacterSkinChangeEvent`](#characterskinchangeevent) | before a player takes the skin of their look | name another look, or cancel it to keep the skin they have |
| [`LobbyEnteredEvent`](#lobbyenteredevent) | after a player came to play no character, at a join too | give what a player in the lobby has |
| [`CharacterSlotShowEvent`](#characterslotshowevent) | before a player in the lobby is shown the mannequin of a slot | name another look, change its text, or cancel it to hide the slot |

Playing a character that does not exist yet fires, in this order: `CharacterCreateEvent`,
`CharacterSelectEvent`, then, once the change is saved, `CharacterDeselectedEvent` for the character
left (if any), `CharacterCreatedEvent` and `CharacterSelectedEvent`. Switching to an existing
character fires the same without the two creation events. Leaving the server fires none: a plugin
reads `characters[player]` (the injected `Characters`) in its own `PlayerQuitEvent` handler, which runs
before the session ends.

### Listening

A plugin listening to these events compiles against the plugin
(`compileOnly("dev.versatia:VersatiaRpg-Characters:<version>")`) and names it in `plugin.yml`: under
`depend` when it needs it, under `softdepend` when it runs without it too. A Versatia plugin of the
second kind marks the listener `@ConditionalOnPlugin("VersatiaRpg-Characters")`.

A deniable event takes a whole sentence from the denying plugin's messages; one cancelled without
a reason shows the plugin's own sentence, `play.create-denied` or `play.select-denied` of its messages.

```kotlin
class CharacterRules(private val combat: CombatTags, private val messages: Messages) : Listener {
    @EventHandler
    fun onSelect(event: CharacterSelectEvent) {
        if (combat.isTagged(event.player)) event.deny(messages["combat.no-switch"].get())
    }
}
```

### CharacterCreateEvent

Before `player` gets a character in its free `slot`, as the first step of playing it. The character has no class
(a teacher gives it one later, see `CharacterClassAssignEvent`), unless a plugin created it by class with
`Characters.play(player, classId)`. Denied, nothing is created and the player reads the reason.

| Property | |
|---|---|
| `player` | who would play it |
| `slot` | the slot it is created in, from 1 |
| `classId` | the class it is created with, null for a character without one |

### CharacterSelectEvent

Before `player` starts playing `target` instead of `current`. Denied, nothing changes and the player
reads the reason. A `target` that `CharacterCreateEvent` has just allowed is not saved yet.

| Property | |
|---|---|
| `player` | who switches |
| `current` | the character played now, null while they play none |
| `target` | the character to play |

### CharacterCreatedEvent

After `character` was created for `player`, who plays it by then; `CharacterSelectedEvent` follows.
A plugin gives a starter kit of its own here: by then the character has the start of its class (of every class
while it has none) from `starts.yml` ([characters.md](characters.md#the-start)), at experience level 1.

| Property | |
|---|---|
| `player` | who plays it |
| `character` | the new character |

### CharacterSelectedEvent

After `character` became the one `player` plays: they joined the server playing it, or switched to it.
A plugin that keeps data of its own per character applies it here. A listener may raise the player's
maximum health, a class's bonus: the character's health follows, full for a new character.

| Property | |
|---|---|
| `player` | who plays it |
| `character` | the character |

### CharacterDeselectedEvent

After `player` stopped playing `character` without leaving the server, its state put away; another
character follows. A plugin that keeps data of its own per character puts it away here.

| Property | |
|---|---|
| `player` | who played it |
| `character` | the character left, its play time counting the session that ended |

### CharacterDeletedEvent

After an admin deleted `character`, whose player may be offline. A plugin that keeps data of its own
per character deletes it here, by `character.id`.

| Property | |
|---|---|
| `character` | the deleted character; `character.account` is its player's UUID |

### CharacterClassAssignEvent

Before `character` is given the class `classId`, by `Characters.assignClass` or `/characters class`. Denied, nothing
changes: a teacher's plugin refuses a class whose quest is not done. Fires for a player offline too.

| Property | |
|---|---|
| `player` | its player, null while they are offline |
| `character` | the character, as it is before |
| `classId` | the class it would get |
| `admin` | true when an admin changes a class the character has already |

### CharacterClassClearEvent

Before `character` loses its class, by `Characters.clearClass` or `/characters class <player> <slot> none`. Denied, nothing
changes. Fires for a player offline too.

| Property | |
|---|---|
| `player` | its player, null while they are offline |
| `character` | the character, as it is before |

### CharacterClassAssignedEvent

After `character` was given its class and it is saved, or lost it (`classId` null) in `Characters.clearClass`. The skin of a character its player plays is put on again
(the look is its class now), and a mannequin in the lobby follows, after this event. A plugin that grants the
skills of a class does it here.

| Property | |
|---|---|
| `player` | its player, null while they are offline |
| `character` | the character with its class |
| `previous` | the class it had, null for a character that had none |

### CharacterSkinChangeEvent

Before `player` takes the skin of `look`, a look of `skins/`: the class of `character`, `unclassed-look`
of config.yml (`novice`) while it has none, or `none` while they play no character. It fires when a character becomes the one a player plays, a tick after a
player joins, at every start and reload of the plugin, and on `Characters.refreshSkin` and
`/characters skin refresh`. A listener may set `look` to another look, one per season for example; a
look `skins/` lacks leaves the player their own skin, and the console names it once. Cancelled, the
player keeps the skin they have.

| Property | |
|---|---|
| `player` | who takes the skin |
| `character` | the character they play, null while they play none |
| `look` | the look whose skin they take, which a listener may change |

### LobbyEnteredEvent

After `player` came to play no character: they joined without one, their character was put away as
they joined (`resume-last-character: false`) or deleted. They stand in the lobby if `lobby.yml` has one
for them, at the selection screen if it places mannequins; `CharacterSelectedEvent` tells when they
leave it. A plugin gives here what a player in the lobby has: music, an item, a scoreboard.

| Property | |
|---|---|
| `player` | who plays no character now |

### CharacterSlotShowEvent

Before `player`, in the lobby, is shown the mannequin of their `slot`: when they come to the
lobby, at every reload of the plugin, and again on `Characters.refreshSkin` and `/characters skin
refresh`, after which the mannequin takes the look and text the event gives then. A listener may set
`look` to another look (one per gender of the server's own, say), change `text`, or cancel the event,
which shows no mannequin for that slot.

| Property | |
|---|---|
| `player` | who sees the mannequin, they alone |
| `slot` | the slot, from 1 |
| `classId` | the class of the character in the slot, null for a free slot or a character without one |
| `character` | the character in the slot, null for a free slot |
| `look` | the look whose skin the mannequin wears, of `looks` (its class, else `unclassed-look`) or, for a free slot, of `free-slots` (`unclassed-look`) |
| `text` | the text above the mannequin, `selection.character` or `selection.free` of the messages |

## VersatiaRpg-Stats

Package `dev.versatia.rpg.stats.event`.

| Event | When | A listener can |
|---|---|---|
| [`StatsChangedEvent`](#statschangedevent) | after a part changed an entity's stats | follow each stat changed, with its old and new value |

### StatsChangedEvent

After a source's part, given or removed, changed stats of `entity`, and after a reload of `stats.yml`
changed the values of its stats on a player online or an entity with parts. A vanilla attribute
changed by anything else, such as vanilla's own equipment, fires none.

| Property | |
|---|---|
| `entity` | the living entity, a player or a mob |
| `changes` | each stat changed, with its `old` and `new` value |

## VersatiaRpg-Items

Package `dev.versatia.rpg.items.event`.

| Event | When | A listener can |
|---|---|---|
| [`ItemCreateEvent`](#itemcreateevent) | while new items of a type are made, before anyone gets them | write values of its own into the item's data, such as a tier rolled for it |
| [`ItemStatsEvent`](#itemstatsevent) | whenever the stats of an item are read, for what it gives and for its lore | change what the item gives from its data |

### ItemCreateEvent

While `item`, new items of `type`, is made by `items.create` or `/items give`, before its look is given
and before anyone gets it; the values of the type's parameters are in its data already.

| Property | |
|---|---|
| `item` | the new stack, to write values of the listener's own into its data |
| `type` | its type of `items.yml` |

### ItemStatsEvent

Whenever the stats of `item` are read: for the part `items` of VersatiaRpg-Stats and for the lore, so
both show the same numbers. While VersatiaModule-ItemViews renders a lore for a player, it fires on
the thread of their connection, as an asynchronous event: a listener reads only the item and the
event.

| Property | |
|---|---|
| `item` | a copy of the item, to read its data |
| `type` | its type of `items.yml` |
| `stats` | what the item adds to stats, starting as its type's; the listener changes it |
| `multipliers` | what the item multiplies stats by, as fractions (-0.2 is -20%), starting as its type's; the listener changes it |

## VersatiaRpg-Combat

Package `dev.versatia.rpg.combat.event`.

| Event | When | A listener can |
|---|---|---|
| [`CombatStartEvent`](#combatstartevent) | before a player enters combat mode | cancel it |
| [`CombatStartedEvent`](#combatstartedevent) | after a player entered combat mode | follow it |
| [`CombatEndedEvent`](#combatendedevent) | after a player left combat mode | follow it, by its cause |
| [`BowAimEvent`](#bowaimevent) | when how a player aims a bow is needed | change the draw time and the spread |
| [`DodgeEvent`](#dodgeevent) | before a player dodges | change its direction, strength or lift, or deny it, with a reason the player reads |
| [`DodgedEvent`](#dodgedevent) | after a player dodged | take a cost, play an effect |

A hit that only resets the timer of combat mode fires none of them.

### BowAimEvent

How `player` aims a bow now. Fired when what they hold changes, at `Combat.refreshBows`, at every shot and, with
`bow.full-draw-mark.enabled`, every tick a bow is being drawn.

| Property | What it is |
|---|---|
| `player` | whose bow |
| `drawTime` | the seconds a full draw takes, `bow.draw-time` before any handler; changeable |
| `spread` | the standard deviation in degrees of an arrow's stray, `bow.spread` before any handler; changeable |

### CombatStartEvent

Before `player` enters combat mode. Cancelled, the player stays out of combat mode; the hit itself is not
affected, so a plugin that protects players cancels the hit (`EntityDamageByEntityEvent`) instead.

| Property | |
|---|---|
| `player` | who would enter combat mode |
| `opponent` | the other side of the hit, null when a plugin called `Combat.enter` |

### CombatStartedEvent

After `player` entered combat mode.

| Property | |
|---|---|
| `player` | who is in combat mode |
| `opponent` | the other side of the hit, null when a plugin called `Combat.enter` |

### CombatEndedEvent

After `player` left combat mode.

| Property | |
|---|---|
| `player` | who left combat mode |
| `cause` | `EXPIRED` (no hit for `duration`), `DEATH`, `QUIT`, or `ENDED` (`Combat.leave`, or the plugin stopping) |

### DodgeEvent

Before `player` dodges: they pressed sneak while holding a movement key. Denied, there is no leap and the
player reads the reason; one cancelled without a reason shows `dodge-denied` of `messages/combat.yml`.

| Property | |
|---|---|
| `player` | who would dodge |
| `direction` | where they leap, flat and of length 1, where the keys point; a copy, set a new one to change it |
| `strength` | the speed of the leap, in blocks per tick, `dodge.strength` of config.yml at first, times the player's speed with `dodge.scale-with-speed` |
| `lift` | the upward speed, `dodge.lift` at first |

### DodgedEvent

After `player` dodged.

| Property | |
|---|---|
| `player` | who dodged |
| `velocity` | the velocity they were given (a copy) |

## VersatiaRpg-Skills

Package `dev.versatia.rpg.skills.event`.

| Event | When | A listener can |
|---|---|---|
| [`SkillUseEvent`](#skilluseevent) | before a player uses a skill that is ready | deny it, with a reason the player reads; set the level it is used at; change the cooldown it starts |
| [`SkillUsedEvent`](#skillusedevent) | after a player used a skill | play a sound, count it for a quest |
| [`SkillGrantedEvent`](#skillgrantedevent) | after a player learned a skill | tell them where it is |
| [`SkillRevokedEvent`](#skillrevokedevent) | after a player forgot a skill | follow it |
| [`SkillIconShowEvent`](#skilliconshowevent) | before a skill's icon shows on a player's bar | add lines above or below its lore, such as a proficiency of the server's own, or show another name, model or tooltip style |

A deniable event takes a whole sentence from the denying plugin's messages; one cancelled without a
reason shows VersatiaRpg-Skills' own sentence, `use-denied` of `messages/skills.yml`. With
VersatiaRpg-Characters, the player's skills are those of the character they play.

### SkillUseEvent

Before `player` uses the skill `id`, which they know and which is ready: they picked its slot, or a
plugin called `Skills.use`. A skill still cooling down fires none; the
player reads `cooling-down` instead. Denied, the skill is not used and no cooldown starts. In a region of
VersatiaRegions whose `skills` is `false`, VersatiaRpg-Skills denies it itself, at the lowest priority; a
listener may lift that with `isCancelled = false`.

| Property | |
|---|---|
| `player` | who uses it |
| `id` | the skill |
| `level` | the level it is used at, 1 unless a listener sets another, such as one growing with the player's level; the skill reads it as `use.level` |
| `cooldown` | the cooldown this use starts, the skill's own unless a listener changes it |

### SkillUsedEvent

After `player` used the skill `id`; its cooldown has started.

| Property | |
|---|---|
| `player` | who used it |
| `id` | the skill |
| `level` | the level it was used at |

### SkillGrantedEvent

After `player` learned the skill `id` through `Skills.grant`; its icon is on the bar.

| Property | |
|---|---|
| `player` | who learned it |
| `id` | the skill |
| `place` | its place on the bar, 0 being the first (slot 1), null when every place was taken |

### SkillRevokedEvent

After `player` forgot the skill `id` through `Skills.revoke`; its place is free, or taken by a skill
that had none.

| Property | |
|---|---|
| `player` | who forgot it |
| `id` | the skill |

### SkillIconShowEvent

Before the icon of the skill `id` shows on the bar of `player`, whenever VersatiaRpg-Skills makes it:
when it first shows, when its cooldown starts or ends, at a reload of VersatiaRpg-Skills and after
`Skills.refresh(player)`, which a plugin calls once what it adds has changed. The count of a cooling
icon going down fires none. A line takes the look of the style `skillLore` wherever it sets none. A
listener may also set another `model`, such as one of the player's proficiency in the skill; the
resource pack must hold it. It may set another `name` too, such as the skill's own in a colour of that
proficiency, and a `tooltipStyle`, the frame and background of the icon's tooltip.

| Property | |
|---|---|
| `player` | whose bar it is |
| `id` | the skill |
| `linesAbove` | the lines above the skill's lore, none until a listener adds them; an empty one sets them apart from it |
| `lines` | the lines below the skill's lore, none until a listener adds them |
| `model` | settable: the model the icon is about to show, for the state it is in; null for the material's own |
| `name` | settable: the name the icon is about to show, the skill's own unless set |
| `tooltipStyle` | settable: the id of the tooltip style of the resource pack the icon shows (`rpg:skill_master`), null for none |

## VersatiaRpg-Stealth

Package `dev.versatia.rpg.stealth.event`.

| Event | When | A listener can |
|---|---|---|
| [`StealthStartEvent`](#stealthstartevent) | before a player in the dark enters stealth | cancel it, such as in combat mode |
| [`StealthStartedEvent`](#stealthstartedevent) | after a player entered stealth | tell them they are hidden |
| [`StealthHideEvent`](#stealthhideevent) | before a player in stealth is hidden from one viewer beyond the range | cancel it, for a viewer who notices hidden players |
| [`StealthCreatureHideEvent`](#stealthcreaturehideevent) | before a creature is kept from targeting a player in stealth, or loses them | cancel it, for a creature that notices hidden players (a boss) |
| [`StealthHiddenEvent`](#stealthhiddenevent) | after stealth hid a player from one viewer | show that viewer alone how the player vanished |
| [`StealthShownEvent`](#stealthshownevent) | after stealth stopped hiding a player from one viewer | show that viewer alone how the player appeared |
| [`StealthEndedEvent`](#stealthendedevent) | after a player left stealth | follow it, by its cause |

### StealthStartEvent

Before `player`, whose feet are at `light.hide-at-most` or darker, enters stealth. Cancelled, they stay seen,
and the event fires again at the next check while it stays dark.

| Property | |
|---|---|
| `player` | who would enter stealth |

### StealthStartedEvent

After `player` entered stealth; from the same check on they are hidden from everyone beyond the range.

| Property | |
|---|---|
| `player` | who is in stealth |

### StealthHideEvent

Before `player`, in stealth, is hidden from `viewer`, who is beyond the range of their locator bar dot.
Cancelled, `viewer` keeps seeing them, and the event fires again for the pair after `min-change-interval`.
Fired only while a plugin listens to it.

| Property | |
|---|---|
| `player` | who would be hidden |
| `viewer` | from whom |

### StealthCreatureHideEvent

Before `creature` is kept from taking `player`, in stealth beyond their transmit range from it, as its target, or loses
them as its target at a check (`hide-from-creatures`). Cancelled, `creature` sees them, and the event fires again at its
next try or the next check. Fired only while a plugin listens to it.

| Property | |
|---|---|
| `player` | who would be hidden |
| `creature` | the `Mob` it is hidden from |

### StealthHiddenEvent

After stealth hid `player` from `viewer`, who no longer sees them; `isHidden(player, viewer)` already says so. Fired
only while a plugin listens to it.

| Property | |
|---|---|
| `player` | who was hidden |
| `viewer` | from whom |

### StealthShownEvent

After stealth stopped hiding `player` from `viewer`, who sees them again unless another plugin hides them. When stealth
ends, it fires for every viewer the player was hidden from, before `StealthEndedEvent`. Fired only while a plugin listens
to it.

| Property | |
|---|---|
| `player` | who is seen again |
| `viewer` | by whom |
| `ended` | null when `viewer` came within range; otherwise why stealth ended, a `StealthEndedEvent` cause (`QUIT` and `ENDED` are no appearing) |

### StealthEndedEvent

After `player` left stealth; everyone who could not see them sees them again.

| Property | |
|---|---|
| `player` | who left stealth |
| `cause` | `LIGHT` (`light.show-at-least` reached), `ATTACK`, `SHOT`, `HIT`, `STAND_UP` (stopped sneaking), `REVEALED` (`Stealth.reveal`), `QUIT`, or `ENDED` (the player became a spectator, or the plugin stopped) |

## VersatiaRpg-Economy

Package `dev.versatia.rpg.economy.event`.

| Event | When | A listener can |
|---|---|---|
| [`BalanceChangedEvent`](#balancechangedevent) | after the money of a player changed | show it, log it, count it for a quest |

### BalanceChangedEvent

After the money of `player` changed, through any call of `Economy` or `/economy`; it is saved already. A change
that leaves the money as it was fires none.

| Property | |
|---|---|
| `player` | whose money changed: that of the character they play, with VersatiaRpg-Characters |
| `before` | the money before |
| `after` | the money now |

## VersatiaRpg-Quests

Package `dev.versatia.rpg.quests.event`. `quest` is a quest's id, its path under `quests/` without `.yml`; objectives
are named by their ids.

| Event | When | A listener can |
|---|---|---|
| [`QuestStartEvent`](#queststartevent) | before a player starts a quest | deny it, with a reason the player reads |
| [`QuestStartedEvent`](#queststartedevent) | after a player started a quest | give what the quest starts with |
| [`QuestObjectiveChangedEvent`](#questobjectivechangedevent) | after an active quest went to another stage | follow the player's way through it |
| [`QuestCompletedEvent`](#questcompletedevent) | after a quest reached a finish | give its reward |
| [`QuestFailedEvent`](#questfailedevent) | after a quest reached a fail | take back what it lent |
| [`QuestRemovedEvent`](#questremovedevent) | after a quest was forgotten for a player | forget its own data of that quest |

### QuestStartEvent

Before `player` starts `quest` at `objective`, a start objective, through `Quests.start`, a dialogue or `/quests
start`; `anew` when they ran it before and that run is forgotten. `deny(reason)` keeps the quest from starting, the
player reading `reason`, a whole sentence from the denying plugin's messages; cancelled without one, the player reads
`denied` of VersatiaRpg-Quests' messages.

### QuestStartedEvent

After `player` started `quest` at `objective`; it is saved already.

### QuestObjectiveChangedEvent

After the active `quest` of `player` went from the objective `from` to `to`, a stage. `cause` says how: `COMPLETE`
(its conditions met, by their meeting, a right click on its NPC, a dialogue or a plugin), `MOVE` (a plugin, a dialogue
or `/quests next`) or `BACK` (`/quests back`). A move to an ending fires `QuestCompletedEvent` or `QuestFailedEvent`
instead.

### QuestCompletedEvent

After `quest` of `player` went from the objective `from` to `ending`, a finish: the quest is completed.

### QuestFailedEvent

After `quest` of `player` went from the objective `from` to `ending`, a fail: the quest failed.

### QuestRemovedEvent

After `quest` of `player` was forgotten, by `Quests.remove` or `/quests remove`, when it was `status`; they may start
it again. A deleted character's quests go without it.
