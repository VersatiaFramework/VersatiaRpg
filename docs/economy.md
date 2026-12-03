# VersatiaRpg-Economy

Money in whole coins. With VersatiaRpg-Characters every character has a wallet of its own, and a player who plays
no character (in the lobby) has none; without it every player has one wallet. The wallets are in the database,
loaded before a player joins and saved after every change.

## Configuration

There is no `config.yml`. `messages/economy.yml` names the currency, in the form its number takes, and holds the
replies of the commands:

```yaml title="plugins/VersatiaRpg-Economy/messages/economy.yml"
money:
  one: "<money>{amount}</money> coin"
  few: "<money>{amount}</money> coins"
  many: "<money>{amount}</money> coins"
```

`one` follows 1, `few` 2 to 4 but not 12 to 14 (22, 103, 1004), `many` any other number. A language with two forms
writes the same text in `few` and `many`; Polish writes `poteflon`, `poteflony`, `poteflonów`. `styles.yml` ships
`money`, the style of an amount in every plugin's messages. `/versatia reload economy` applies a change.

## Commands

| Command | Permission | Default | Does |
|---|---|---|---|
| `/money` | `versatia.economy.command.money` | everyone | shows your money |
| `/economy balance <player>` | `versatia.economy.command.economy` | operators | shows the money of a player online |
| `/economy give <player> <amount>` | the same | operators | adds to it |
| `/economy take <player> <amount>` | the same | operators | takes from it, nothing when they have less |
| `/economy set <player> <amount>` | the same | operators | sets it |

## API

A plugin injects `Economy`:

| Member | Does |
|---|---|
| `balance(player)` | the money of the player, null while they play no character |
| `has(player, amount)` | whether they have at least that much |
| `deposit(player, amount)` | adds an amount, more than 0 |
| `withdraw(player, amount)` | takes an amount, more than 0, nothing when they have less |
| `set(player, amount)` | sets their money, 0 or more |

A change answers `EconomyResult`: `DONE`, `NO_WALLET` (no character played), `INSUFFICIENT` or `TOO_MUCH` (more than
a wallet holds). Calls belong on the server thread. An amount in a message is a `Money`: `arg("price", Money(5))`
shows "5 coins" in the style `money` in any plugin's messages, `{price.amount}` the number alone.

```kotlin
@ConditionalOnPlugin("VersatiaRpg-Economy")
class Shop(private val economy: Economy, private val messages: Messages) {
    fun buy(player: Player, price: Long) = when (economy.withdraw(player, price)) {
        EconomyResult.DONE -> messages["bought"].send(player, arg("price", Money(price)))
        else -> messages["too-poor"].send(player, arg("price", Money(price)))
    }
}
```

Every change fires `BalanceChangedEvent` ([events](events.md#versatiarpg-economy)).

## Corner cases

- **A deleted character** takes its money along.
- **Adding VersatiaRpg-Characters later**: the money players had goes on belonging to the player, out of reach of
  their characters, which start with none.
- **An empty wallet** has no row in the database.
