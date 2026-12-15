# Wiadomości do wklejenia na serwer — VersatiaRpg-Characters

Gałąź `feature-jerne/characters-new-message-keys`. Dotyczy pliku `plugins/VersatiaRpg-Characters/messages/characters.yml`
na serwerze. Serwer **nie** dostaje nowych wartości sam: Versatia dopisuje tylko brakujące klucze, istniejących nie
nadpisuje. Dlatego nowy kod używa kluczy z sufiksem `-slot`, a poniższe fragmenty trzeba dopisać ręcznie.

Stare klucze (bez `-slot`) zostają na serwerze i nie są już czytane przez kod. Nie trzeba ich usuwać.

## 1. Zmiana wartości istniejącego klucza

Klucz `class.unassigned` na serwerze już istnieje (stara wartość to `Novice`), więc Versatia go nie podmieni.
Trzeba ręcznie zmienić jego wartość na:

```yaml
class:
  unassigned: "Bez klasy"
```

## 2. Nowe klucze — wkleić do pliku

Każdy blok ma pełną ścieżkę wcięć. Klucze już obecne na serwerze (np. `lobby.mannequin`) zostają jako nieużywane,
a poniższe dopisują się obok.

```yaml
deleted-slot: "<warning>Admin usunął twoją postać w slocie {slot}; teraz nie grasz żadną postacią. <hint>Wybierz inną komendą</hint> <accent>/character</accent>"

list:
  free-slot: "<neutral>Slot {slot} <hint>wolny</hint> <click:run_command:'/character play {slot}'>[Utwórz]</click>"
  playing-slot: "<neutral>Slot {slot}: {class} <hint>gra teraz, łącznie {hours} h {minutes} min</hint>"
  stashed-slot: "<neutral>Slot {slot}: {class} <hint>łącznie {hours} h {minutes} min</hint> <click:run_command:'/character play {slot}'>[Graj]</click>"
  unavailable-slot: "<neutral>Slot {slot}: {class} <hint>niedostępna na tym serwerze</hint>"

play:
  unknown-slot: "<negative>Nie ma slotu {slot}. <hint>Masz sloty od 1 do {slots}.</hint>"
  no-free-slot: "<negative>Wszystkie twoje {slots} sloty mają już postać."
  unavailable: "<negative>Nie można grać postacią w slocie {slot}: jej klasa {class} nie jest już klasą tego serwera."
  created-slot: "<positive>Utworzyłeś postać w slocie {slot} i grasz nią teraz."
  switched-slot: "<positive>Grasz teraz postacią w slocie {slot}. <hint>{class}</hint>"
  already-slot: "<neutral>Już grasz postacią w slocie {slot}."
  create-denied-slot: "<negative>Nie możesz teraz utworzyć postaci w slocie {slot}."
  select-denied-slot: "<negative>Nie możesz teraz grać postacią w slocie {slot}."

admin:
  playing-slot: "<neutral>Slot {slot}: {class} <hint>gra teraz, łącznie {hours} h {minutes} min, utworzona {created}</hint>"
  stashed-slot: "<neutral>Slot {slot}: {class} <hint>łącznie {hours} h {minutes} min, utworzona {created}</hint>"
  no-character-slot: "<negative>{player} nie ma postaci w slocie {slot}."
  deleted-slot: "<positive>Usunięto postać w slocie {slot} ({class}) gracza {player}."

lobby:
  mannequin-slot: "<neutral><label>Manekin slotu {slot}:</label> {place}"
  set:
    mannequin-slot: "<positive>Manekin slotu {slot} stoi teraz tam, gdzie ty, zwrócony tak jak ty."
  cleared:
    mannequin-slot: "<positive>Manekin slotu {slot} jest usunięty."

selection:
  character-slot: "<heading>{class}</heading><newline><hint>Slot {slot}</hint><newline><label>Poziom</label> {level}<newline><label>Czas gry</label> {hours} h {minutes} min<newline><hint>Kliknij, aby grać</hint>"
  free-slot: "<heading>Slot {slot}</heading><newline><hint>Wolny slot</hint><newline><hint>Kliknij, aby utworzyć</hint>"
```

## 3. Klucze klasy na serwerze (decyzja do podjęcia)

Klucze `admin.class.assigned`, `admin.class.unknown-class`, `admin.class.has-class`, `admin.class.no-character`,
`admin.class.denied` są w pliku nadal po angielsku. Kod ich używa bez zmian. Po polsku wyglądają tak:

```yaml
admin:
  class:
    assigned: "<positive>Postać w slocie {slot} gracza {player} ma teraz klasę {class}."
    unknown-class: "<negative>Nie ma klasy {id}. <hint>Klasy: {classes}</hint>"
    has-class: "<negative>Ta postać ma już klasę."
    no-character: "<negative>{player} nie ma postaci w slocie {slot}."
    denied: "<negative>Inny plugin odmówił nadania postaci w slocie {slot} gracza {player} klasy {class}."
```

Te klucze są już na serwerze, więc wklejenie ich nic nie zmieni. Trzeba je podmienić ręcznie, jeśli mają być po polsku.

## 4. Dodatek: `/character play` bez klasy dla gracza (gałąź `feature-jerne/characters-review-fixes`)

Nowy klucz, wkleić pod `play:` (poziom wcięcia jak `already`):

```yaml
play:
  class-denied: "<negative>Nie możesz tworzyć postaci z klasą. <hint>Wybierz numer slotu, np.</hint> <accent>/character play 1</accent>"
```

Gracz bez uprawnienia `versatia.characters.command.character.class` (domyślnie op) dostaje ten komunikat, gdy po numerze slotu
poda klasę. Uprawnienie trzeba mieć też w `plugin.yml` (już jest w JAR-ze).

## 5. Po wklejeniu

- Sprawdzić w `logs/latest.log`, że plugin startuje bez błędów (`MessageRenderException` nie powinno być).
- Przeładować `VersatiaRpg-Characters` albo zrestartować serwer. Nazwę do `/versatia reload` podać małymi literami
  (rozróżnia wielkość liter); dokładnej nazwy nie sprawdzono na serwerze.
