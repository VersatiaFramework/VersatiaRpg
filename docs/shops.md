# VersatiaRpg-Shops

Shops an NPC opens from a dialogue (the `open-shop` hook of MaRPG-Quests, `data: {shop: <id>}`) or a player with
`/shop open <id>`. They trade for the purse of the character (VersatiaEconomy). The files are read at start and at
`/versatia reload shops`.

## Files

`archetypes/<id>.yml` holds a named set of `entries` that shops pull in. `shops.yml` holds the shops under `shops`:

| Key | What it is |
| --- | --- |
| `title` | the name in the window's title |
| `archetypes` | ids of the archetypes the shop pulls in; a later one wins an entry twice pulled |
| `entries` | the shop's own entries; they win over pulled ones |
| `remove` | pulled entries the shop does not trade |
| `prices` | `{<entry>: {buy: 120, sell: none}}`: a number replaces the price, `none` drops it, a missing key keeps it |
| `slots` | `{<entry>: 12}`: the slot of the window an entry stands in |

An entry is `{material: bread, amount: 5, buy: 8, sell: 2, slot: 0}` or, for an item of VersatiaRpg-Items,
`{item: sword_1, parameters: {upgradeLevel: 0}, buy: 120}`. It needs `buy` (the player pays), `sell` (the shop pays) or
both; `amount`, `slot` and `once` are optional. `amount` (1 by default) is how many the player gets at once, for `buy`,
for a material and an item alike, up to what one stack of it holds (such as 99 potions); `sell` is paid for **one**
item. `remove`, `prices` and `slots` name an entry by its material, or an item with its
parameters: `"item:sword_1/upgradeLevel=0"`. An entry with an `amount` above 1 adds it, `"item:health_potion_weak*10"`,
`bread*5`: so one shop sells a potion singly and by the ten, as two entries.

## The window

Four rows of nine slots, numbered row by row: 0 to 8 is the first row, 35 the bottom right. Entries fill them by
themselves, down the first column and then down the next one. An entry with a `slot` stands there instead, and the
others fill the slots left. A slot the shop gives (`slots`, or the `slot` of its own entry) wins over one of an
archetype, and a later archetype's over an earlier one's; the entry that loses its slot is placed like one without any.
A shop that puts two entries in one slot does not open, and neither does one with more than 36 entries.

## Prices under items of VersatiaRpg-Items

With VersatiaModule-ItemViews the lore of an item of VersatiaRpg-Items is rendered for each player, and a lore written
on it does not reach the client. The shop therefore gives its lines (the prices, “Wyprzedane”) to Items as the lore
part `shop`: **`lore.order` in `plugins/VersatiaRpg-Items/config.yml` has to name it**, such as
`[..., requirements, space, shop]`. New installs have it; add it by hand to an older config, or the items of Items
show no price. Other items need nothing.

## Selling to the shop

An entry of an item buys **every tier and upgrade** of its type. The price grows with both, by the simplest rule, kept in
`trade/SellPricing.kt` alone so that it can be replaced:

- a price to sell is that of **one item of tier 1, +0**, and every step adds it once more: with 25, +1 pays 50, +9 pays 250,
- tier n +0 pays as much as tier n-1 +9 (tier 2 +0 is 250, tier 2 +9 is 475); tiers are MaRPG's `itemTier`, read from
  the item's `marpg:tier`; an item without tiers or upgrades is tier 1, +0,
- an entry with `buy` and no `sell` is bought back at 40% of what one item of the ware costs (`buy` divided by
  `amount`), and not at all when that comes out below 1; `sell: none` turns buying back off.

To buy only some variants, name them: `sell-parameters: {itemTier: 2}` (every upgrade of tier 2),
`sell-parameters: {itemTier: 2, upgradeLevel: 3}` (that one). In an entry without `buy`, `itemTier` and `upgradeLevel` of
`parameters` do the same. The `parameters` of a ware the shop sells say only what is sold. When several entries of one
item buy a stack, the one narrowed the most wins. Among the stacks of one ware (the same item and parameters, another
`amount`) a written `sell` wins, and without one the smallest stack alone says what is paid, or with `sell: none` that
nothing is.

A left click sells exactly the clicked stack, for the price of one times its size; with Shift every item of that very
variant. The stack's lore shows the sum and, for more than one item, the price of one below it. Other clicks do
nothing.

## Sold once

An entry with `once: true` is bought a single time by each character (it needs `buy`): one unit, its `amount` items.
The limit counts per shop and entry, so the same entry in another shop can be bought there too. Once bought, the ware is
shown as sold out: its picture under the white veil of an item on cooldown, its name struck through, “Wyprzedane”
instead of a price. Selling to the shop stays open. Purchases are kept in the table `purchases` of
VersatiaModule-Database and deleted with the character; changing the entry's price or slot keeps them, changing its
material, item, parameters or the shop's id starts afresh.
