# Instrukcja agentów — VersatiaRpg

Zweryfikowano 2026-12-15 (struktura repo, `settings.gradle.kts`, `README.md`, `build-logic`; build i testy nie były uruchamiane przy
pisaniu tego pliku). Ogólne zasady pracy i stack: `../AGENTS.md`; opis sekcji o silniku: `../VERSATIA.md` §10.

## Zakres

- Silnik RPG frameworka Versatia: małe, **eksperymentalne** pluginy (każdy = jeden pomysł, cienka warstwa nad vanilla), pakiet `dev.versatia.rpg.*`.
- Podprojekty Gradle (`settings.gradle.kts`): `characters`, `combat`, `stats`, `items`, `skills`, `stealth`, `economy`, `quests`, `shops`.
  Plugin nazywa się od katalogu: `characters` = `VersatiaRpg-Characters`.
- **`monsters` nie należy już do repo** (commit `bb707d1` „Remove VersatiaRpg-Monsters”, nie ma go w `settings.gradle.kts`);
  katalog `monsters/` z samym `build/` to nieśledzony pozostały śmieć. Potwory to osobne repo `../MaRPG-Monsters`.
- `build-logic/` — wtyczka konwencji `versatia-rpg-plugin` (wspólna konfiguracja, `deployPlugin`); `docs/` — dokumentacja pluginów.

## Zależności

- Wszystko `softdepend` + `@ConditionalOnPlugin` na każdej klasie wspominającej typy innego pluginu; plugin działa bez nich.
- Kierunek „w dół”: Combat/Stats → Characters → Items/Skills → plugin serwera (MaRPG) jako ostatni. Nie odwracać.
- Reguła łącząca dwa pluginy mieszka w tym bardziej szczegółowym i wyraża się przez event (`docs/events.md`).
- Zależności Versatii pochodzą z `mavenLocal` (grupa `dev.versatia`), katalog `libs` z `dev.versatia:VersatiaCatalog:0.0.1`
  (`versatiaVersion` w `gradle.properties`).

## Build i testy

- JDK 25 (`JAVA_HOME` na `C:\Users\3ndrj\.jdks\jbr-25.0.4.1`).
- `./gradlew build -x deployPlugin` — całość; `./gradlew :characters:build` — jeden plugin; `./gradlew publishToMavenLocal` — publikacja API
  dla innych repo. JAR serwerowy: `<katalog>/build/libs/<plugin>-<wersja>-plugin.jar` (z CommandAPI DSL); JAR bez dopisku to artefakt API.
- Testy w `<podprojekt>/src/test/kotlin`.
- Bez świeżych artefaktów w mavenLocal (VersatiaAPI, VersatiaNpcs, VersatiaTrade, VersatiaInteractions; publikowane z `origin/master`
  ich repozytoriów) konfiguracja/kompilacja pada — szczegóły w `../VERSATIA.md` §10.
- Brak `local.properties` (wzór: `local.properties.example`, klucz `pluginsDir`) = `deployPlugin` jest pomijany. Nie ustawiaj `pluginsDir`
  i nie wdrażaj bez zgody usera.

## Praca z klonem

- Lokalny klon bywa **za `origin/master`** (2026-12-15: o 1 commit) — przed pracą sprawdź `git status -sb` i zrób pull (za zgodą usera).

## Wpływ zmian na inne repozytoria

- `MaRPG` pobiera API pluginów jako `compileOnly` z mavenLocal — zmiana publicznego API wymaga `publishToMavenLocal` i przebudowy MaRPG.
- `../VersatiaEconomy` (`depend: VersatiaRpg-Characters`) i `../VersatiaChambers` (`depend: VersatiaRpg-Characters`) zależą od API Characters.
- `../MaSkinManager` odtwarza format skinów z `characters/.../skin/SkinSettings.kt` (`SkinCatalog.read`, `RanksMapper`, `LooksMapper`,
  `verifyRanks`) i `docs/characters.md` — zmiana formatu skinów wymaga poprawki tej aplikacji.
- `../MaQuestMaker` edytuje `shops.yml` i `archetypes/` (`maquestmaker/shops.py` = lustro `shops/.../config/*.kt`) —
  zmiana formatu albo układu okna sklepów wymaga poprawki tam (2026-12-19).
- Zmiana nazw komend, kluczy config/messages albo eventów wpływa na pluginy serwera; zgłoś kierownikowi.

## Lore przedmiotów (VersatiaRpg-Items)

- Linia lore ma najwyżej **40 znaków** (ze spacjami, bez tagów stylów). Items sam nie zawija, więc łam tekst przy pisaniu:
  słowo, które przekroczyłoby limit, przenieś do następnej linii; pojedyncze słowo dłuższe niż 40 znaków złam. Szczegóły:
  `docs/items.md`, sekcja Lore.

## Dokumentacja

`docs/<plugin>.md` (characters, combat, economy, items, quests, shops, skills, stats, stealth) i `docs/events.md`; zmieniając zachowanie
pluginu, aktualizuj jego stronę. `README.md` — przegląd i sekcja Building.
