# Plan: podekran „Gestures and input”

**2026-12-23 · zaakceptowany i wdrożony tego samego dnia.** Odpowiedzi właściciela są w punkcie 11. Tam, gdzie różnią się od
planu, obowiązują one. Decyzje: D-201 i D-202.

Właściciel poprosił o propozycję podekranu i jego wdrożenia. Wzorem wyglądu są jego zrzuty ekranu (ekran gestów, okna
opcji, wybór akcji z zakładkami, przełącznik pod przyciskiem Home).

Znaczniki: **[V]** sprawdzone w kodzie 2026-12-23, **[P]** propozycja, **[U]** nie wiadomo, do sprawdzenia na urządzeniu.

## 1. Co jest dziś [V]

| Wiersz w „Home screen layout” | Klucz | Kto wykonuje |
|---|---|---|
| Swipe up to open the app drawer | `swipe_up_app_drawer` | `HomeGestures` → `Launcher.beginAllAppsDrag`: szuflada idzie za palcem |
| Swipe down for notifications | `swipe_down_notifications` | `HomeGestures` → `StatusBarPeek` (ukryty pasek stanu idzie za palcem) albo `StatusBarPanel.expand` |
| Double-tap action | `double_tap_action`: `none`, `lock`, `screen_off` | `HomeGestures.onEmptyTap` → `DoubleTapActions.perform` |
| Screen lock method | `screen_lock_method`, `double_tap_lock_allowed`, `double_tap_wake` | strona `LayoutSettings.lockMethod()`, `DoubleTapWake` |

- Swipe w górę jest wymuszony, gdy szuflada nie ma innego wejścia (`DrawerAccess`).
- Drugi palec dziś przerywa gest (`HomeGestures.dispatch`, `ACTION_POINTER_DOWN`). Gestów dwoma palcami nie ma.
- Lista aplikacji z wyszukiwaniem i wyborem jednej pozycji już jest: `DrawerAppsFragment.pick`.
- Naciśnięcie Home dociera do launchera nawet czterema drogami (`DrawerHomeRule.Signal`), zawsze już po tym, jak system
  pokazał launcher.

## 2. Ekran

W „Home screen layout” cztery wiersze z tabeli zastępuje jeden: **„Gestures and input”**. Otwiera podekran w stylu
pozostałych stron `LayoutSettings` (nagłówek strony, kategorie w kolorze akcentu, wiersze z ikoną, tytułem i podsumowaniem).

### Kategoria „Gestures”

Kolejność jak na zrzutach. Podsumowanie wiersza to nazwa wybranej akcji, aplikacji albo skrótu.

| Gest | Wartość bez wyboru |
|---|---|
| Swipe up | App drawer, gdy `swipe_up_app_drawer` jest włączone; inaczej None |
| Swipe down | Expand notifications, gdy `swipe_down_notifications` jest włączone; inaczej None |
| Swipe left, Swipe right | None |
| Double tap | to, co w `double_tap_action` |
| Double tap + swipe up, Double tap + swipe down | None |
| Two finger swipe up, Two finger swipe down | None |
| Pinch in, Pinch out | None |
| Two finger rotation (counterclockwise), (clockwise) | None |

Zębatka po prawej stronie jest widoczna tylko wtedy, gdy wybrana akcja ma opcje. Ma własne pole dotyku (48 dp), oddzielone
od reszty wiersza.

| Akcja | Okno pod zębatką |
|---|---|
| Expand notifications, Expand quick settings | „Haptic feedback”, Cancel / OK; pozycja ukryta na urządzeniu bez wibracji |
| Screen lock | „Screen lock method”: Accessibility albo Device Admin z opisami, Cancel / OK |
| Jump to page | numer strony, zakres jak w „Set the start page” |

### Kategoria „Input”

1. **„Home button”** z własną ikoną. Otwiera ten sam ekran wyboru co gesty. Bez wyboru: None, czyli dzisiejsze zachowanie.
2. Pod nim **przełącznik** (switch), wyszarzony, gdy „Home button” ma None. Tekst sparafrazowany względem wzoru:

| | Angielski | Polski |
|---|---|---|
| Tytuł | Start page comes first | Najpierw strona startowa |
| Włączony | From any other page, Home takes you to the start page. Press it again there to run the action | Z innej strony przycisk Home wraca na stronę startową. Naciśnij go tam ponownie, aby wykonać akcję |
| Wyłączony | Home runs the action from every page | Przycisk Home wykonuje akcję z każdej strony |

Domyślnie włączony. Inaczej po wybraniu akcji nie byłoby jak wrócić na stronę startową przyciskiem Home.

## 3. Ekran wyboru

Tytuł to nazwa gestu albo „Home button”. Pod nim zakładki **Actions | Apps | Shortcuts** z kreską akcentu pod wybraną.
Zakładki dają się też przesuwać palcem. Dotknięcie pozycji zapisuje wybór i wraca. Obecny wybór jest zaznaczony, a ekran
otwiera się na zakładce, z której pochodzi.

### Actions: kolejność i ikony

Zmieniona kolejność grupuje akcje: launcher, paski i system, ekran, reszta. „Launcher settings” zamyka listę.

| # | Akcja | Jak ją wykonać | Motyw ikony |
|---|---|---|---|
| 1 | None | nic | przekreślone kółko |
| 2 | App drawer | `beginAllAppsDrag` dla swipe w górę, inaczej otwarcie z animacją | siatka kropek 3 × 2 |
| 3 | Default page | `Workspace.moveToDefaultScreen` („Set the start page”) | środkowa karta wyróżniona, dwie po bokach |
| 4 | Jump to page | przejście na stronę o wybranym numerze | karta z sąsiednią stroną |
| 5 | Desktop previews | `Launcher.showOverviewMode` | trzy karty obok siebie |
| 6 | Recent apps | `GLOBAL_ACTION_RECENTS` przez usługę dostępności | dwie karty jedna nad drugą |
| 7 | Expand notifications | `StatusBarPanel.expand` | dzwonek |
| 8 | Expand quick settings | `expandSettingsPanel`, potem `GLOBAL_ACTION_QUICK_SETTINGS` | suwaki; zębatka zostaje dla ustawień launchera |
| 9 | Toggle notification bar | ukryty pasek stanu pokazuje się i chowa (`StatusBarPeek`) | ekran z paskiem u góry |
| 10 | Toggle dock | pasek poziomy z autoukrywaniem pokazuje się i chowa | kropki w pasku u dołu |
| 11 | Screen lock | `DoubleTapActions.lock` | telefon z kłódką |
| 12 | Turn off screen | `DoubleTapActions.screenOff` | telefon z księżycem |
| 13 | Assistant | `ACTION_VOICE_COMMAND`, potem `ACTION_ASSIST` | cztery kółka |
| 14 | Launcher settings | `SettingsActivity` | ikona ustawień launchera (`@mipmap/ic_settings`) |

- „Turn off screen” nie ma na zrzutach, ale jest dziś wyborem podwójnego stuknięcia i na radiach FYT to właśnie ona
  gasi ekran. Usunięcie zabrałoby użytkownikom działające ustawienie.
- Akcja niedostępna na danym urządzeniu jest wyszarzona i mówi dlaczego (np. „Turn on the accessibility service”).

**Styl ikon.** Motywy ze zrzutów, wykonanie jak w „Popup menu” (`ic_menu_*.xml`): wektor 24 × 24 dp, sam kontur o grubości
2, zaokrąglone końce i łączenia, bez wypełnionego kafelka w tle, barwiony tak jak ikony menu. Zestaw obejmuje 13 akcji,
„Home button” (domek) i 13 gestów. Wyjątkiem jest „Launcher settings”, które pokazuje kolorową ikonę ustawień.

### Apps

Gotowa lista `DrawerAppsFragment` w trybie `pick`: wyszukiwarka, nagłówki liter, ikony. Do zmiany jest wynik: dziś zwraca
sam pakiet, a potrzebny jest komponent, bo jeden pakiet może mieć kilka ikon. Dochodzi też osadzenie jej w zakładce.

### Shortcuts

Ta sama lista z tym samym wyszukiwaniem, ale wierszem jest aplikacja z podpisem „N shortcuts” i strzałką. Strzałka rozwija
skróty pod aplikacją, jedna aplikacja naraz. Wyszukiwanie obejmuje nazwy aplikacji i skrótów.

- Źródła: aktywności `ACTION_CREATE_SHORTCUT` (launcher już o nie pyta w wyborze widgetów) oraz `LauncherApps.getShortcuts`.
  To drugie działa tylko wtedy, gdy launcher jest domyślnym ekranem głównym. Inaczej zakładka pokazuje same pierwsze
  i mówi o tym w jednym wierszu.
- Lista powstaje na wątku roboczym dopiero przy otwarciu zakładki.

## 4. Rozpoznawanie gestów

- **Jeden palec w górę i w dół:** z App drawer i Expand notifications zostaje dzisiejszy kod, w którym szuflada i pasek idą
  za palcem. Przy innej akcji gest wykonuje się raz, po przekroczeniu progu z `HomeGesture`.
- **Podwójne stuknięcie ze swipe:** drugi dotyk, który rusza pionowo przed upływem czasu długiego naciśnięcia, jest tym
  gestem. Zwykłe podwójne stuknięcie nadal działa przy podniesieniu palca, więc nie dostaje opóźnienia.
- **Dwa palce:** nowa klasa `TwoFingerGesture` w czystej Javie z testami. Liczy przesunięcie środka, zmianę odległości
  i kąt. Wygrywa pierwszy przekroczony próg: 12 % krótszego boku ekranu, odległość × 1,25 albo × 0,8, obrót o 30°. Potem
  dotyk należy do gestu, a widgety dostają jeden `CANCEL`, jak dziś.
- **Swipe w lewo i w prawo:** kolidują ze zmianą stron. Propozycja: gest działa tam, gdzie w tym kierunku nie ma już
  strony. Przy „Infinite scroll” zawsze jest następna, więc wiersze są wtedy wyszarzone z wyjaśnieniem.
- Gdzie gest może się zacząć, mówi nadal `HomeGesture.mayStart`: nie na PiP, suwaku muzyki, w szufladzie, w podglądzie
  stron ani podczas przeciągania. Gesty dwoma palcami działają tylko na stronach, nie na paskach.

## 5. Dane

- Jeden wybór to jeden klucz `gesture_<id>` albo `input_home`, z wartością `action:app_drawer`, `app:<komponent>` lub
  `shortcut:<rodzaj>:<dane>`.
- **Bez migracji.** Dopóki nowego klucza nie ma, obowiązuje stary (`swipe_up_app_drawer`, `swipe_down_notifications`,
  `double_tap_action`). Pierwsza zmiana na nowym ekranie zapisuje nowy klucz, stary zostaje nietknięty.
- Brakująca aplikacja albo skrót: gest nic nie robi, a wiersz pokazuje „Not installed”. Wybór zostaje na wypadek
  ponownej instalacji.
- `DrawerAccess` pilnuje dalej, by szuflada miała wejście. Wystarczy przycisk na pasku, dowolny gest albo Home z akcją
  App drawer. Gdy znika ostatnie, „Swipe up” wraca do App drawer, a wiersz mówi dlaczego.
- „Stock layout”: obowiązuje dzisiejsza reguła `CreatorPrefs`, czyli wartości domyślne.

## 6. Przycisk Home

Reguła w klasie `HomeButtonRule` (czysta Java, testy), na wzór `DrawerHomeRule`:

1. Akcja działa tylko wtedy, gdy launcher był już na wierzchu. Home naciśnięty w innej aplikacji przenosi do launchera
   i nic więcej. Systemowego przycisku launcher nie przejmuje.
2. Otwarta szuflada, folder, menu, podgląd stron i ustawienia zamykają się tak jak dziś i zużywają to naciśnięcie.
   Przełączniki „Return to the previous screen” działają bez zmian.
3. Przełącznik włączony: z innej strony Home wraca na stronę startową, a na niej wykonuje akcję. Wyłączony: akcja od razu.
4. Do czterech sygnałów jednego naciśnięcia liczy się raz.
5. Start launchera, odblokowanie, restart i odtworzenie aktywności nigdy nie wykonują akcji.

## 7. Zamrożony start (`STARTUP_PROTECTION.md`)

- **Bez wpływu na start:** nowe ekrany ustawień, ikony, listy. Wybory gestów czyta leniwie `TouchSettings` przy pierwszym
  dotyku, tak jak dzisiejsze trzy.
- **Wymaga osobnej, wyraźnej zgody właściciela:** krok 7, czyli przycisk Home. Zmienia `Launcher.onNewIntent`, odbiornik
  Home i miejsca wywołania `moveToDefaultScreen`, a tamtędy idzie też powrót launchera na ekran. Pozostałe kroki od niego
  nie zależą.
- `LauncherPermissionFlow` pyta o usługę dostępności przy powrocie na ekran główny. Tego miejsca plan nie rusza: nowy
  ekran pyta o usługę od razu przy wyborze akcji.

## 8. Kroki, każdy jako osobny commit

1. `Gestures: one model for what a gesture does`: gesty, akcje, zapis i odczyt starych kluczy, testy. Bez zmiany działania.
2. `Settings: "Gestures and input" in place of four rows`: ekran, okna pod zębatką, zakładka Actions, ikony, 59 języków.
3. `Settings: an app for a gesture`: zakładka Apps na liście `DrawerAppsFragment`.
4. `Settings: a shortcut for a gesture`: zakładka Shortcuts.
5. `Gestures: a double tap with a swipe, and two fingers`: `TwoFingerGesture` i jego testy.
6. `Gestures: swipes to the left and right past the last page`.
7. `Home button: an action of its own`: `HomeButtonRule`, przełącznik. Tylko po zgodzie z punktu 7.
8. `Docs: gestures and input`.

Wiersze gestów z kroków 5–7 pojawiają się na ekranie dopiero razem z działającym kodem.

## 9. Do sprawdzenia na urządzeniach

- 7862 i 7870 [U]: ile palców zgłasza ekran dotykowy, czy „Recent apps” działa przez usługę dostępności, czy jest
  asystent, co otwiera „Expand quick settings” (system FYT i tak pokazuje swój panel zamiast powiadomień).
- A55 [U]: czy gesty systemowe od krawędzi nie zabierają swipe w lewo i w prawo.
- Mapa w PiP: powiększanie dwoma palcami musi zostać przy mapie.
- Czy krok 7 nie zmienia zachowania po restarcie i po odblokowaniu.

## 10. Pytania do właściciela

1. Czy krok 7 (przycisk Home) może zmienić kod powrotu na ekran główny, który dziś chroni zamrożenie startu?
2. Swipe w lewo i w prawo: tylko za ostatnią stroną (propozycja) czy zamiast zmiany stron?
3. Czy „Turn off screen” zostaje na liście Actions (propozycja: tak)?
4. „Screen lock method”: okno ze zrzutu obejmuje samą metodę. Dzisiejsza strona ma też zgodę na blokowanie z ostrzeżeniem dla
   radii i „Double tap to wake”. Propozycja: ostrzeżenie przy pierwszym wyborze Screen lock, a „Double tap to wake” jako
   trzeci wiersz w „Input”.
5. Czy nowe gesty mają na początku None (propozycja), czy ustawienia ze zrzutów: dwa palce w górę = Launcher settings,
   Pinch in = Desktop previews, Pinch out = Recent apps?

## 11. Odpowiedzi właściciela (2026-12-23)

1. Krok 7 może zmienić powrót na ekran główny, „ze szczególnym uwzględnieniem tego, aby nie blokował wątków uruchamiających
   aplikację”.
2. Swipe w lewo i w prawo: tylko przy jednej stronie na ekranie głównym.
3. „Turn off screen” zostaje.
4. Zębatka „Screen lock” otwiera ekran „Screen lock method” zamiast okna. „Double tap to wake” zostaje więc na nim.
5. Nowe gesty mają na początku None.
