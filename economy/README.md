# VersatiaRpg-Economy

Waluta postaci dla serwera MaRPG: **każda postać ma własną sakiewkę**. Plugin Versatii (Paper 26.3, Java 25, Kotlin),
paczka `dev.versatia.rpg.economy`, plugin `VersatiaRpg-Economy`.

## Jak to działa

- Saldo to liczba całkowita (`Long`) w tabeli `wallets` (`character_id` → `balance`), z prefiksem pluginu
  (`versatia_economy_wallets`). Wiersz powstaje dopiero przy pierwszej zmianie salda.
- Sakiewka jest wczytywana do pamięci, gdy gracz wybierze postać (`CharacterSelectedEvent`), a zapisywana i zapominana, gdy
  opuści postać (`CharacterDeselectedEvent`) albo wyjdzie z serwera. Usunięcie postaci (`CharacterDeletedEvent`) usuwa jej
  sakiewkę. Po reloadzie pluginu wczytywane są sakiewki postaci, którymi gracze już grają.
- Odczyt i zmiana wczytanej sakiewki dotyka tylko pamięci (bezpieczne na wątku serwera); każda zmiana jest zapisywana w tle.
- Waluta ma trzy formy polskiego rzeczownika (`config.yml` → `currency.one|few|many`): 1 poteflon, 3 poteflony, 5 poteflonów.

## API dla innych pluginów

`CharacterEconomy` to `@ExposeSingleton`: inny plugin ma `VersatiaRpg-Economy` w `depend:`/`softdepend:` (z
`@ConditionalOnPlugin("VersatiaRpg-Economy")` na klasach, które go wspominają), JAR jako `compileOnly` i wstrzykuje go
konstruktorem.

| Metoda | Co robi |
|---|---|
| `balance(player): Long?` | saldo postaci gracza; `null`, gdy gracz nie gra postacią albo sakiewka się jeszcze wczytuje |
| `has(player, amount)` | czy postać ma co najmniej tyle |
| `deposit(player, amount)` | dodaje `amount > 0` |
| `withdraw(player, amount)` | zabiera `amount > 0`, nic nie zabiera bez pokrycia |
| `set(player, amount)` | ustawia saldo (`amount >= 0`) |
| `format(amount)`, `currencyName(amount)` | „5 poteflonów” / „poteflonów” |

Zmiany zwracają `EconomyResult`: `DONE`, `NO_CHARACTER`, `NOT_LOADED`, `INSUFFICIENT`, `INVALID`, `REFUSED`.

Powiązania: `MaRPG-Quests` używa tego API do nagród `give-coins` i `take-coins` (bean `VersatiaQuestCoins`). Mostu do Vault
nie ma — pluginy czytające saldo przez Vault (np. Citizens) nie widzą tych pieniędzy.

## Komendy (CommandAPI)

| Komenda | Uprawnienie (domyślnie) |
|---|---|
| `/economy balance` — własna sakiewka | `versatia.versatia-economy.command.economy` (wszyscy) |
| `/economy check <gracz>` | `versatia.versatia-economy.command.manage` (operatorzy) |
| `/economy give <gracz> <ilość>` | `versatia.versatia-economy.command.manage` |
| `/economy take <gracz> <ilość>` | `versatia.versatia-economy.command.manage` |
| `/economy set <gracz> <ilość>` | `versatia.versatia-economy.command.manage` |

Komendy administratora dotyczą postaci, którą gracz online gra w tej chwili.

## Wymagania i build

`depend`: `VersatiaCore`, `VersatiaModule-Database`, `VersatiaRpg-Characters`; `softdepend`: `CommandAPI`. API Characters jest
czytane z `../MaRPG-Skills/libs/VersatiaRpg-Characters.jar`.

```powershell
$env:JAVA_HOME = 'C:\Users\3ndrj\.jdks\jbr-25.0.4.1'
.\gradlew.bat build
```

Powstaje `build/libs/VersatiaRpg-Economy.jar`. Build niczego nie wdraża na serwer. **Zbuduj ten plugin przed MaRPG-Quests**, bo
Quests kompiluje się przeciwko jego JAR-owi.
