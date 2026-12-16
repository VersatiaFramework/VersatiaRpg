# Wiadomości do wklejenia na serwer — VersatiaRpg-Characters

Dotyczy `plugins/VersatiaRpg-Characters/messages/characters.yml` na serwerze. Gałąź `feature-jerne/characters-play-command-fix`
(dla kluczy z K1 także `feature-jerne/characters-new-message-keys`).

## Co zrobić

1. Otworzyć `plugins/VersatiaRpg-Characters/messages/characters.yml` na serwerze.
2. Dopisać NA SAMYM DOLE pliku blok z punktu 3 (klucze płaskie z kropką, jeden na linię, na poziomie zero).
3. **Nie** duplikować istniejących kluczy: blok zawiera tylko te 29 kluczy, których nie ma w pliku z serwera
   (sprawdzone 2026-12-15 na kopii serwera; zob. punkt 5).
4. Zrestartować serwer albo `/versatia reload characters` i sprawdzić w `logs/latest.log`, że
   `VersatiaRpg-Characters` się włącza bez błędu (`EnhancementException`, `IllegalStateException`, błąd YAML).

**Versatia nie dopisała tych kluczy sama.** Na kopii serwera po starcie plik był dokładnie taki jak przed startem
(sprawdzone 2026-12-15, znacznik czasu bez zmian). Dlatego trzeba je wkleić ręcznie.

## 0. `lobby.yml`: klucze manekinów na numery slotów

Manekiny w `plugins/VersatiaRpg-Characters/lobby.yml` (sekcja `mannequins:`) zmienić ze starych nazw klas na numery slotów
1–4, np. `guard:` → `"1":`, `shadow:` → `"2":` (współrzędne zostają). Klucz, który nie jest numerem slotu ani klasą z
`classes`, nie blokuje już startu ani `/versatia reload`: w logu jest ostrzeżenie z podpowiedzią, który slot dostałby manekin.
Plik nie zmienia się sam, więc klucze trzeba poprawić ręcznie. (Lokalny serwer testowy: klucze już zmienione na "1".."4".)

## 1. Klucz klasy bez klasy

`class.unassigned` jest w bloku z punktu 3 (wartość "Bez klasy"). Gdyby stara wartość `Novice` gdzieś została, zmienić ją na
`Bez klasy`.

## 2. Konfiguracja: `config.yml`

Kod wymaga kluczy `slots` i `unclassed-look`, których w pliku `plugins/VersatiaRpg-Characters/config.yml` na serwerze
brakowało na kopii (start kończył się `No value present at "slots"`). Dopisać na dole:

```yaml
slots: 4
unclassed-look: novice
```

Versatia też nie dopisała tych kluczy przy starcie (ten sam test co wyżej).

## 3. Klucze do wklejenia na dół `messages/characters.yml`

```yaml
class.unassigned: "Bez klasy"
list.free-slot: "<neutral>Slot {slot} <hint>wolny</hint> <click:run_command:'/character play {slot}'>[Utwórz]</click>"
list.playing-slot: "<neutral>Slot {slot}: {class} <hint>gra teraz, łącznie {hours} h {minutes} min</hint>"
list.stashed-slot: "<neutral>Slot {slot}: {class} <hint>łącznie {hours} h {minutes} min</hint> <click:run_command:'/character play {slot}'>[Graj]</click>"
list.unavailable-slot: "<neutral>Slot {slot}: {class} <hint>niedostępna na tym serwerze</hint>"
play.class-denied: "<negative>Nie możesz tworzyć postaci z klasą. <hint>Wybierz numer slotu, np.</hint> <accent>/character play 1</accent>"
play.unknown-slot: "<negative>Nie ma slotu {slot}. <hint>Masz sloty od 1 do {slots}.</hint>"
play.no-free-slot: "<negative>Wszystkie twoje {slots} sloty mają już postać."
play.unavailable: "<negative>Nie można grać postacią w slocie {slot}: jej klasa {class} nie jest już klasą tego serwera."
play.created-slot: "<positive>Utworzyłeś postać w slocie {slot} i grasz nią teraz."
play.switched-slot: "<positive>Grasz teraz postacią w slocie {slot}. <hint>{class}</hint>"
play.already-slot: "<neutral>Już grasz postacią w slocie {slot}."
play.create-denied-slot: "<negative>Nie możesz teraz utworzyć postaci w slocie {slot}."
play.select-denied-slot: "<negative>Nie możesz teraz grać postacią w slocie {slot}."
deleted-slot: "<warning>Admin usunął twoją postać w slocie {slot}; teraz nie grasz żadną postacią. <hint>Wybierz inną komendą</hint> <accent>/character</accent>"
admin.class.assigned: "<positive>Postać w slocie {slot} gracza {player} ma teraz klasę {class}."
admin.class.unknown-class: "<negative>Nie ma klasy {id}. <hint>Klasy: {classes}</hint>"
admin.class.has-class: "<negative>Ta postać ma już klasę."
admin.class.no-character: "<negative>{player} nie ma postaci w slocie {slot}."
admin.class.denied: "<negative>Inny plugin odmówił nadania postaci w slocie {slot} gracza {player} klasy {class}."
admin.class.cleared: "<positive>Postać w slocie {slot} gracza {player} nie ma teraz klasy."
admin.class.no-class: "<negative>Postać w slocie {slot} gracza {player} nie ma klasy."
admin.class.clear-denied: "<negative>Inny plugin odmówił odebrania postaci w slocie {slot} gracza {player} klasy."
admin.playing-slot: "<neutral>Slot {slot}: {class} <hint>gra teraz, łącznie {hours} h {minutes} min, utworzona {created}</hint>"
admin.stashed-slot: "<neutral>Slot {slot}: {class} <hint>łącznie {hours} h {minutes} min, utworzona {created}</hint>"
admin.no-character-slot: "<negative>{player} nie ma postaci w slocie {slot}."
admin.deleted-slot: "<positive>Usunięto postać w slocie {slot} ({class}) gracza {player}."
lobby.mannequin-slot: "<neutral><label>Manekin slotu {slot}:</label> {place}"
lobby.set.mannequin-slot: "<positive>Manekin slotu {slot} stoi teraz tam, gdzie ty, zwrócony tak jak ty."
lobby.cleared.mannequin-slot: "<positive>Manekin slotu {slot} jest usunięty."
selection.character-slot: "<heading>{class}</heading><newline><hint>Slot {slot}</hint><newline><label>Poziom</label> {level}<newline><label>Czas gry</label> {hours} h {minutes} min<newline><hint>Kliknij, aby grać</hint>"
selection.free-slot: "<heading>Slot {slot}</heading><newline><hint>Wolny slot</hint><newline><hint>Kliknij, aby utworzyć</hint>"
```

Klucze `lobby.mannequin-slot`, `lobby.set.mannequin-slot`, `lobby.cleared.mannequin-slot`, `selection.character-slot` i
`selection.free-slot` są teraz po polsku (w domyślnym pliku JAR-a i w bloku powyżej). Klucze `admin.class.*` też są po polsku.
Stare klucze bez `-slot` zostają w pliku nieużywane i można je zostawić.

## 4. Co nie jest w tym pliku (i trzeba sprawdzić osobno)

- `skins/npcs.yml` w folderze `plugins/VersatiaRpg-Characters/skins/` na kopii serwera wywala start pluginu:
  `Value at "guild-seekers" is none of ranks, looks, free-slots; the skins of NPCs go to plugins/VersatiaNpcs/skins.yml`.
  Na kopii przeniesiony poza plugin. Na serwerze tego pliku w ogóle nie powinno być w folderze Characters.
  Od gałęzi `feature-jerne/characters-bez-versatianpcs` taki klucz tylko ostrzega w logu i jest pomijany (reszta plików się ładuje);
  skiny NPC należą do `plugins/MaRPG-NPC/skins/npcs.yml`.
- Klasa `ClassTag` (`@ServerTag("class")`) wymaga procesora `ServerTagEnhancementProcessor`, którego nie ma w
  VersatiaCore z repo `Versatia rework` (commit `dd548b5` „drop the server tag”) ani w JAR-ze VersatiaCore na serwerze. Na kopii
  bez tej adnotacji plugin się włącza; z nią Characters nie wstaje. Wymaga decyzji kierownika (usunąć tag albo przywrócić procesor).

## 5. Jak to sprawdzono

Jednorazowa kopia serwera w scratchpadzie (`mrpg-test`, SQLite zamiast MariaDB, inny port). Po wklejeniu punktów 1–3
plik się ładuje (YAML OK) i `VersatiaRpg-Characters` się włącza, z dwiema zmianami tylko w kopii: `skins/npcs.yml` przeniesiony
i `ClassTag` bez `@ServerTag`.
