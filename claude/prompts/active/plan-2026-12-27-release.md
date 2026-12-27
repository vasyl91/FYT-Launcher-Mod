# Plan: Release i paczki `installer.zip`, `installer-debug.zip`, `uninstaller.zip` z CI

**2026-12-27 · propozycja, czeka na odpowiedź właściciela.** Nic z tego planu nie jest wdrożone. Pytania są w punkcie 8.

Znaczniki: **[V]** sprawdzone w repozytorium albo w plikach wydania v1.2.1, **[P]** propozycja, **[U]** nie wiadomo.

## 1. Co jest dziś [V]

- Ostatnie wydanie to v1.2.1 (2026-10-06). Wszystkie pliki, razem z paczkami zip, były dodane ręcznie.
- `build.yml` buduje testy, obie wersje debug i moduł Magisk. Wersji release nie buduje.
- `release-assets.yml` po opublikowaniu wydania kopiuje `system_release_<wersja>.apk` pod dwie starsze nazwy. Potrzebują ich
  wbudowane aktualizatory starszych wersji.
- Klucz podpisu jest w repozytorium, więc CI nie potrzebuje żadnych nowych sekretów.
- W repozytorium nie ma zawartości paczek zip: programów `lsec…`, skryptów i `updatecfg.txt`.

## 2. Pliki wydania (na przykładzie 1.2.2) [P]

| Plik | Co to jest | Skąd |
|---|---|---|
| `system_release_1.2.2.apk` | wersja systemowa | Gradle |
| `standard_release_1.2.2.apk` | wersja zwykła | Gradle |
| `system_debug_1.2.2.apk` | wersja systemowa, debug | Gradle |
| `standard_debug_1.2.2.apk` | wersja zwykła, debug | Gradle |
| `installer.zip` | pierwsza instalacja z pendrive'a, zawiera `system_release` | nowe zadanie Gradle |
| `installer-debug.zip` | to samo z `system_debug` | nowe zadanie Gradle |
| `uninstaller.zip` | usunięcie z pendrive'a, bez APK | nowe zadanie Gradle |
| `FYT-VDHost-<wersja modułu>.zip` | moduł Magisk, z własną wersją (dziś 1.0.0) | `magiskZip`, już jest |
| `update1.2.2.apk` | kopia `system_release` dla aktualizatora wersji do 1.2.1 | `release-assets.yml`, już jest |
| `fyt_release_1.2.2.apk` | kopia `system_release` dla dawnych wersji testowych | `release-assets.yml`, już jest |

Paczki zip nie mają wersji w nazwie, tak jak dotąd, więc link do najnowszej się nie zmienia. Tag: `v1.2.2`.

## 3. Zawartość paczek [P]

Układ jak w v1.2.1. Folder na górze (`installer/`) to pytanie 1.

```
installer.zip                                  installer-debug.zip: to samo, tylko APK jest z system_debug
├── lsec6315update
├── lsec6316update
├── updatecfg.txt
├── lsec_updatesh/
│   ├── 7862lsec.sh
│   └── 8581lsec.sh
└── launcher/
    └── 190001066_com.android.launcher66/
        └── 190001066_com.android.launcher66.apk

uninstaller.zip
├── lsec6315update, lsec6316update, updatecfg.txt      (te same co wyżej)
└── lsec_updatesh/
    ├── 7862lsec.sh                                    (inne skrypty niż w instalatorze)
    └── 8581lsec.sh
```

## 4. Czego potrzeba w repozytorium [P]

```
installer/
├── common/      lsec6315update, lsec6316update, updatecfg.txt
├── install/     lsec_updatesh/7862lsec.sh, 8581lsec.sh
└── uninstall/   lsec_updatesh/7862lsec.sh, 8581lsec.sh
```

1. **Te siedem plików**, przeniesione bajt w bajt z paczek v1.2.1. Programy `lsec…` mają razem ok. 4,9 MB i są identyczne we
   wszystkich trzech paczkach [V]. To programy FYT, które już są w publicznych wydaniach.
2. **Reguła w `.gitattributes`: `installer/** -text`.** Skrypty i `updatecfg.txt` mają końce linii CRLF [V], a git by je zmienił.
   Nie wiadomo, czy urządzenie przyjęłoby inne [U].
3. **Trzy zadania Gradle**: `installerZip`, `installerDebugZip`, `uninstallerZip`, zrobione jak `magiskZip`. Biorą APK prosto z
   budowania i nadają mu nazwę, której szuka skrypt. Można je też uruchomić lokalnie.
4. **Workflow `release.yml`** (punkt 5).

## 5. Jak powstaje wydanie [P]

1. Podnosisz `versionName` w `app/build.gradle.kts`, a `testBranch` trafia do `main`.
2. Uruchamiasz Actions → Release → Run workflow i podajesz wersję. GitHub pokazuje ten przycisk tylko dla workflow, który jest już
   na `main`.
3. CI sprawdza, czy podana wersja zgadza się z `versionName` i czy takiego tagu jeszcze nie ma.
4. CI puszcza testy, buduje cztery APK, moduł Magisk i trzy paczki zip.
5. CI sprawdza wynik: nazwę pakietu, wersję i podpis każdego APK, listę plików w paczkach oraz sumy SHA-256 siedmiu stałych plików.
6. CI tworzy **szkic** wydania z plikami. Widzą go tylko osoby z prawem zapisu do repozytorium.
7. Sprawdzasz pliki, dopisujesz opis i publikujesz. Publikacja uruchamia `release-assets.yml`, które dodaje dwie starsze nazwy.

Szkic jest potrzebny także z innego powodu: wydanie opublikowane przez samo CI nie uruchomiłoby `release-assets.yml`.

## 6. Co znalazłem w paczkach v1.2.1 [V]

1. **Folder na górze.** W paczce wszystko leży w `installer/`, a skrypt szuka `launcher*` w głównym katalogu pendrive'a. Kto rozpakuje
   zip prosto na pendrive, ma pliki o poziom za głęboko.
2. **Nazwa APK w `installer-debug.zip`.** Plik nazywa się tam `update1.2.1-debug.apk`, a skrypt nadaje prawa plikowi
   `190001066_com.android.launcher66.apk`, więc go omija. Zadanie Gradle użyje w obu paczkach tej samej nazwy.
3. **`uninstaller.zip` nie sprząta wszystkiego.** Usuwa `/data/data/190001066_com.android.launcher66`, a dane aplikacji są w
   `/data/data/com.android.launcher66`. Nie rusza też aktualizacji zainstalowanej później w `/data/app` i nie przywraca
   fabrycznego launchera.
4. **Dwa programy `lsec`.** Nie wiadomo na pewno, które urządzenia używają `lsec6315update`, a które `lsec6316update` [U]. Obie
   paczki zachowują oba.

## 7. Kolejność wdrożenia i warunki

| Krok | Co | Sprawdzenie |
|---|---|---|
| 1 | Pliki `installer/` i reguła w `.gitattributes` | sumy SHA-256 takie jak w v1.2.1 |
| 2 | Trzy zadania Gradle | lista plików w paczkach; budowanie w `build.yml` |
| 3 | `release.yml` | próbny szkic wydania, potem usunięty |
| 4 | Test na urządzeniu | instalacja i odinstalowanie z pendrive'a, wykonuje właściciel |

Przed samym wydaniem 1.2.2 zostają: nowy Baseline Profile z urządzenia (P-3 w `ROADMAP.md`), `versionName` i połączenie z `main` (P-2).
Pierwsze budowanie wersji release w CI też będzie nowością, więc krok 3 trzeba zrobić z zapasem czasu.

Kod launchera i jego start się nie zmieniają. `README.MD` też nie: jeśli opis instalacji będzie wymagał poprawki, zaproponuję tekst (D-218).

## 8. Pytania do właściciela

1. **Czy paczki mają być bez folderu na górze?** Polecam tak: rozpakowanie prosto na pendrive od razu daje właściwy układ.
2. **Czy programy `lsec…` mogą trafić do repozytorium?** Polecam tak. Inaczej CI musiałoby pobierać je ze starego wydania.
3. **Czy poprawić `uninstaller.zip`**, żeby usuwał też właściwe dane i późniejsze aktualizacje? Polecam osobny krok, z testem na
   urządzeniu. Do tego czasu skrypty zostają bez zmian.
4. **Czy moduł Magisk ma być w każdym wydaniu?** Polecam tak, bo launcher i moduł muszą do siebie pasować.
