# A55 — dalsze testy uruchamiania launchera

Stan na 30 grudnia 2026 r. Projekt `D:\APK\FYT_Launcher_mod`, gałąź `testBranch`. Odpowiadaj użytkownikowi po polsku.

**Następny krok to analiza trzech pełnych restartów A55 z nową diagnostyką i jak najszybszym ręcznym odblokowaniem.** Sprawdź najpierw, czy użytkownik już dostarczył logi. Celem jest ustalenie, gdzie rośnie koszt CPU przy rozmieszczaniu skrótów, i potwierdzenie czasów CP4 oraz App drawer. Nowa diagnostyka przeszła testy lokalne. Do chwili sporządzenia tej notatki w katalogu nie było jeszcze restartów A55 z tymi nowymi polami.

## 1. Na początku sesji

1. Sprawdź `git rev-parse HEAD` i `git status --short --branch`. Przy przekazaniu HEAD to `51e3d06d5c8d03a79382a0becb6e4d03001d46e1` (Measure and tune launcher cold startup). Zawiera już diagnostykę. Sprawdź ewentualne późniejsze zmiany. Zachowaj lokalne modyfikacje.
2. Przeczytaj [ochronę mechanizmu startu](claude/STARTUP_PROTECTION.md) i [opis pól pomiarowych](logs/A55-30-12-2026-diagnostyka-startu.md). Główny `AGENTS.md` odsyła do `Codex/AGENTS.md`, którego przy sporządzaniu notatki nie było w tym checkoutcie.
3. Logi, raporty i kopie są teraz w **`logs\`**. Wcześniejsza nazwa to `Logs new`. Katalog `logs` jest ignorowany przez Git i może być niedostępny w innej kopii repozytorium. Wtedy skorzystaj z poniższych tabel i poproś o brakujące pliki potrzebne do pomiaru.
4. Domyślnie wykonaj analizę i przedstaw wnioski. Zmiany aplikacji wprowadzaj dopiero na wyraźne polecenie użytkownika. Nie buduj APK, nie instaluj aplikacji, nie restartuj urządzenia, nie wykonuj commitów, push, CI ani hibernacji na podstawie historycznych poleceń. Ten plik i logi mają pozostać lokalne.

## 2. Procedura pomiarowa

- Użytkownik instaluje wersję `standardDebug` z Android Studio na Samsungu Galaxy A55, SM-A556B, Android 17 / API 37. Używa Shizuku. Nie mieszaj wyników z FYT 7862, FYT 7870 ani innym wariantem aplikacji.
- Jedna instalacja na całą serię. Zachowaj ustawienia, zawartość pulpitu, widżety, ikony, PiP i pamięć podręczną. Typowy pulpit ma 23 elementy, w tym 6 folderów, oraz 5 widżetów. Cztery partie to 6, 6, 6 i 5 elementów. Zanotuj odstępstwa i liczbę aplikacji w szufladzie.
- Użytkownik wykonuje trzy restarty telefonu. Za każdym razem odblokowuje go **najszybciej, jak może**. Nie celuj w 34. sekundę rozruchu. CP0 to zdarzenie w kodzie launchera. Jego czas względem startu urządzenia zmienia się nawet przy takiej samej procedurze.
- Po odblokowaniu pozostaw pulpit bez interakcji do końca przechwytywania. Dotychczas zapis trwał 45 s. Poczekaj na zapisanie pliku po każdym restarcie. Ręczne otwarcie szuflady przyspiesza obsługę widocznych ikon i zmienia wynik. Test otwarcia lub przesuwania zakładek przeprowadź osobno.
- Szukaj plików `reboot_pid_DD-MM-RRRR_GG-MM-SS.txt` lub odpowiednich `reboot_full_*.txt`. Sprawdź datę w nazwie, nagłówek, urządzenie, PID, wariant, czas instalacji, `trigger=cold start` i zakończenie zapisu. Data skopiowania pliku może mylić. Dwa wycinki z tego samego restartu to jedna próba. Z pełnego logu wybierz właściwy proces launchera.
- Jeśli otrzymasz tylko część serii, przeanalizuj dostępne próby i wyraźnie oznacz brakujące. Nie dobieraj starszego startu w miejsce brakującego.

## 3. Właściwe serie odniesienia

Poniższe identyfikatory są końcówkami nazw po `reboot_pid_`, przed `.txt`. Wszystkie daty dotyczą 2026 r.

| Seria | Instalacja | Logi | Rola |
|---|---|---|---|
| A | 28.12 23:48:46 | 28.12 23:50:16, 23:56:28 oraz 29.12 00:00:04 | Historyczna baza, szybkie odblokowanie |
| B | 29.12 23:52:18 | 29.12 23:54:00, 23:56:47, 23:59:20 | Ostatnia porównywalna seria po przywróceniu mechanizmu, szybkie odblokowanie |
| C | 29.12 23:52:18 | 30.12 00:41:24, 00:45:27, 00:48:20 | Ta sama instalacja co B, jedyna seria z celowym opóźnieniem o 5–10 s |

**Porównuj nową serię przede wszystkim z A i B.** C pokaż osobno. Użytkownik potwierdził, że we wszystkich wcześniejszych próbach starał się odblokować telefon natychmiast. C pokazuje wynik w innych warunkach. Nie dowodzi przyczyny wcześniejszych różnic ani korzyści ze sztucznego opóźniania launchera.

### Mediany trzech restartów w ms

Pierwsze sześć wierszy licz od przekazania sterowania przez ekran z tapetą. CP0 występuje później. Nie porównuj tych dwóch punktów początkowych zamiennie.

| Miara | A | B | C |
|---|---:|---:|---:|
| Pierwsza klatka CP1 | 717 | 769 | 568–692 |
| Pierwsza strona CP2 | 1619 | 2177 | 1470–1719 |
| Koniec skrótów CP3 | 2022 | 2684 | 2007–2156 |
| Koniec wiązania pulpitu | 2861 | 4147 | 2701 |
| Klatka po widżetach CP4 | 3082 | 4287 | brak |
| Widoki szuflady CP5 | 3081 | 4287 | brak |
| Uptime w CP0 | 34080 | 30577 | 44151 |
| CP0 → koniec wiązania | 2642 | 3836 | 2517 |
| CP1 → koniec wiązania | 2144 | 3340 | 2133 |
| CP2 → CP3 | 403 | 711 | 460 |
| CP3 → koniec wiązania | 581 | 965 | 564 |
| Cztery partie, czas rzeczywisty | 81 | 166 | 138 |
| Cztery partie, CPU głównego wątku | 72 | 82 | 109 |
| Suma trzech przerw | 261 | 359 | 107 |
| W tym pomiary i układ | 53 | 125 | 0 |
| Pomiary i układ podczas startu pulpitu | 259 | 385 | 264 |
| Tworzenie listy aplikacji | 311 | 709 | brak |
| W tym ikony bazowe | 217 | 437 | brak |
| Gotowa lista → rozpoczęcie wiązania | 115 | 50 | brak |
| Wiązanie listy | 14 | 3 | brak |
| CP0 → dostęp do Shizuku CP7 | 17998 | 23843 | 7611 |

W C o 00:45 brakuje `hands off`. Przedziały w tabeli ograniczają możliwą medianę. Koniec wiązania da się policzyć dokładnie, bo znane czasy to 2571 i 2701 ms, a brakujący wynik od przekazania sterowania wyniósł co najmniej 2718 ms już od późniejszego CP0. Brak CP4 w trzech plikach uniemożliwia potwierdzenie czasu pokazania widżetów.

## 4. Jak wydobyć dane bez podwójnego liczenia

Używaj `uptime` w milisekundach. W starszych zapisach występowały skoki zegara systemowego. Zapasowe podsumowania `===== ... =====` trafiają do pliku niezależnie od logcat i mogą wyprzedzać zwykłe wpisy. Porządkuj po czasie zdarzenia. Sprawdź zgodność obu źródeł i licz daną operację tylko raz. Przy wielu ładowaniach dopasuj `loader`, PID i zakres czasu pierwszego zimnego startu. Nie łącz przerwanego ładowania z ponowieniem.

1. **Potwierdź wersję.** `startupPath=base-20261228-234846` występowało już w B i C. Nową diagnostykę rozpoznasz m.in. po `Workspace views`, `firstBatchCpuMs`, `Drawer list` i `Drawer bind`. Sprawdź też datę instalacji i hash w nagłówku. Starsze lokalne wersje dzieliły ten sam hash.
2. **Początek pomiaru.** Użyj `Workspace handoff at=` lub `uptime` z `wallpaper-only home hands off`. `unlockSeenAt` oznacza sygnał dostępności danych, `presentSeenAt=0` brak odebranego sygnału obecności, a `lastShownAt` ostatnie pokazanie okna tapety. Nie są to dokładne czasy wpisania PIN-u. Gdy brakuje przekazania sterowania, porównuj od CP0 we wszystkich seriach i zaznacz zmianę punktu początkowego.
3. **Pulpit.** Odczytaj `Workspace checkpoint stage=CP… at=` albo zwykłe wpisy `Launcher.PipStartup`. Odejmij początek od każdego zdarzenia. Osobno pokaż `Workspace data readMs`, `Workspace bind finishedAt` i CP4. Starszy odpowiednik końca wiązania to `Loader … bind finished` z `uptime`. Przy CP4 rozdziel `post-widget frame` od `layout verified` po limicie. Drugi wpis potwierdza układ, ale nie czas narysowania klatki. Treść zewnętrznego widżetu może pojawić się później.
4. **Przerwy.** Z `Workspace bind` odczytaj `firstBatchAt`, `lastBatchAt`, `workMs`, `workCpuMs`, `firstBatchCpuMs`, `gapsMs` i `firstGapsMs`. Przy czterech partiach suma trzech przerw ma odpowiadać `gapsMs`. Sprawdź oczekiwanie od CP2 do pierwszej partii oraz podział `Workspace layout start/passes/layouts/ms/cpu`. Indeksy 0, 6 i 12 dotyczą przerw po pierwszej, drugiej i trzeciej partii. Pokaż liczbę dodatkowych przebiegów, także gdy mediana wynosi zero. W A/B/C były to łącznie 2/3/1 przebiegi na dziewięć przerw.
5. **CPU.** W `Workspace views` sprawdź liczbę utworzonych i umieszczonych skrótów, folderów oraz ikon w podglądach. `shortcutCreateCpuMs` obejmuje `shortcutInflateCpuMs` i `shortcutIconCpuMs`. `folderCreateCpuMs` obejmuje `folderInflateCpuMs` i `previewCpuMs`. Czas umieszczania to osobne `shortcutPlaceCpuMs` i `folderPlaceCpuMs`. Od `workCpuMs` odejmij oba czasy tworzenia i oba czasy umieszczania. Pozostałość obejmuje obsługę partii i inne czynności. Różnica `workMs − workCpuMs` nie identyfikuje konkretnej blokady. W starych logach sumuj kompletne `Home.shortcutViews` i `Shortcut batch`. Nie zastępuj braków zerami.
6. **App drawer.** Porównaj `Drawer list` z `Loader … app list loaded`. Raportuj `loadMs` i `readyAt − startAt` oddzielnie, bo wcześniejsze `packagesAhead` może nakładać się na oczekiwanie na stronę. Sprawdź `querySource`, `prepared`, `homePrepared`, `reused`, `icons`, `iconLookup`, `iconRender`, `iconLocalDraws` i `iconPngCount`. W `Drawer bind` rozdziel `waitMs` i `bindMs`. `cached=true` to inna ścieżka. Porównaj gotowość listy z końcem wiązania pulpitu, zanim przypiszesz mu oczekiwanie. `Drawer views` dotyczy odroczonej aktualizacji. CP5 i `Drawer round completed` (obrazy w tle, liczba dostarczonych, błędy CRC) są osobnymi zdarzeniami.
7. **PiP.** Zapisz CP7 z `available=true` względem początku i jako uptime urządzenia. Następnie czas od CP7 do odsłonięcia obu głównych okien YouTube i YouTube Music oraz kompletu czterech. Użyj ostatniego wymaganego `Cover removed pkg=` dla różnych aplikacji. Jeśli zapis jest niepełny, podaj liczbę potwierdzonych okien. Sprawdź też ANR, awarie i powtórne ładowania.

## 5. Jak wyciągnąć wniosek i co oddać użytkownikowi

- Najpierw przedstaw każdy nowy restart, następnie mediany i różnice względem A oraz B. Różnice licz w obrębie pojedynczego restartu przed liczeniem mediany. Dodatnia różnica czasu oznacza spowolnienie. Pokaż braki, odstające przypadki i liczbę ważnych próbek.
- Rozstrzygnij osobno, czy wróciły czasy pierwszej klatki, końca wiązania oraz CP4, czy skróciły się przerwy i jaki był koszt CPU. Sprawdź, czy ewentualny zysk nie przesunął pracy na widżety, szufladę lub PiP. Nie wyciągaj wniosku o przyczynie z samej korelacji z CP0.
- W starszych próbach 29.12 o 01:56 i 02:04 na tej samej instalacji CPU partii wzrosło z 80 do 113 ms. Przyrost obejmował 19 ms tworzenia skrótów i 14 ms tworzenia folderów, w tym 7 ms podglądów. W C brakowało szczegółów. To hipoteza do sprawdzenia na nowej diagnostyce.
- Zapisz oddzielny raport Markdown w `logs\`, z nazwami plików i stosowanymi punktami pomiarowymi. Zachowaj surowe logi i wcześniejsze raporty. Jeżeli nie ma powtarzalnej regresji, rozważ zakończenie optymalizacji. Gdy widać konkretny koszt, zaproponuj jedną mierzalną zmianę i test porównawczy przy identycznej procedurze.

## 6. Stan kodu i materiały

Diagnostyka korzysta z istniejącej kolejki `LogcatWorker.noteStartup` w debug przy aktywnym zapisie zimnego startu lub startu procesu. Kod jest w `app/src/main/java/com/android/launcher66/`. Zacznij od `StartupTiming.java`, `Launcher.java`, `LauncherModel.java`, `PipStartupCoordinator.java`, `BubbleTextView.java`, `FolderIcon.java` i `AppsCustomizePagedView.java`. Testy diagnostyki są w `WorkspaceStartupTest.java`. Ostatnio przeszły 3264 testy pełnego `standardDebug` i 845 wybranych `systemDebug` oraz `git diff --check`. Testy lokalne nie potwierdzają czasów fizycznego restartu.

Jeżeli użytkownik zleci dalsze poprawki, zachowaj rozdział FYT i pozostałych urządzeń, aktualny mechanizm startu, Shizuku i kolejność PiP poza wyraźnie uzgodnionym zakresem. Nie przywracaj całego archiwum jako sposobu na poprawę pojedynczej metryki.

- [Pierwsza seria po przywróceniu, z pełnymi wynikami szuflady i PiP](logs/A55-29-12-2026-porownanie-32-restartow.md)
- [Seria z celowo późniejszym odblokowaniem](logs/A55-30-12-2026-porownanie-35-restartow.md)
- [Szczegóły selektywnego przywrócenia mechanizmu](logs/A55-29-12-2026-powrot-do-bazy-234846.md)
- [Archiwum bazy](logs/Reference-A55-2026-12-28-234846.zip) oraz [kopia sprzed przywrócenia](logs/A55-2026-12-29-przed-powrotem-do-bazy-234846.zip)
