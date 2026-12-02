# Opałek

Opałek to polski dziennik opału na Androida 8.0 lub nowszego. Zapisuj zużycie worków, sprawdzaj stan i prognozę zapasu oraz porównuj sezony grzewcze. Dziennik działa offline i pozwala zapisywać dostawy oraz parametry kotła. Zapas możesz sprawdzić również w widżecie, a kopię CSV zapisać lokalnie lub na Dysku Google.

[Pobierz podpisany APK](https://github.com/Seba882/opalek-android/releases/latest/download/opalek.apk) · [Instrukcja instalacji](#instalacja-i-aktualizacje-na-telefonie)

## Zrzuty ekranu

Zrzuty pokazują Opałek z wczytaną historią sezonów, dostępną przy pierwszym uruchomieniu.

| Dziś | Dodawanie wpisu |
| :---: | :---: |
| <a href="docs/screenshots/dzis.png"><img src="docs/screenshots/dzis.png" alt="Ekran Dziś ze stanem 65 worków, prognozą zapasu i ostatnimi wpisami" width="245"></a> | <a href="docs/screenshots/dodawanie.png"><img src="docs/screenshots/dodawanie.png" alt="Formularz Wsypałem worki z wyborem liczby worków, datą i polem notatki" width="245"></a> |

| Historia | Statystyki |
| :---: | :---: |
| <a href="docs/screenshots/historia.png"><img src="docs/screenshots/historia.png" alt="Historia sezonu z liczbą worków i odstępem dni między wpisami" width="245"></a> | <a href="docs/screenshots/statystyki.png"><img src="docs/screenshots/statystyki.png" alt="Worki i odstępy między wpisami oraz porównanie sezonów na dwóch osiach" width="245"></a> |

## Instalacja i aktualizacje na telefonie

1. Otwórz najnowsze wydanie w przeglądarce na telefonie. [Najnowsze wydanie](https://github.com/Seba882/opalek-android/releases/latest)
2. W sekcji **Assets** dotknij **opalek.apk**. Po pobraniu otwórz plik z powiadomienia lub z folderu **Pobrane**.
3. Jeśli Android poprosi o pozwolenie na instalowanie aplikacji z tego źródła, wejdź w **Ustawienia** i włącz **Zezwalaj z tego źródła** dla przeglądarki lub menedżera plików. Wróć do instalatora i dotknij **Zainstaluj**.
4. Otwórz Opałek. Wybierz **Importuj historię**, aby wczytać 70 wpisów z pięciu przygotowanych sezonów, albo **Nie importuj**, aby zacząć od pustego dziennika.
5. Przejdź do **Ustawienia → Aktualizacje**, aby pobrać najnowsze wydanie. Zainstaluj nowy APK jako aktualizację, aby zachować zapisane wpisy.

### APK z GitHub Actions

1. Zaloguj się na GitHubie i przejdź do **Actions → Android APK**. [Przebiegi GitHub Actions](https://github.com/Seba882/opalek-android/actions/workflows/android.yml)
2. Wybierz przebieg z zielonym znacznikiem. Przebieg gałęzi **main** udostępnia **opalek-debug**, a przebieg tagu **v…** udostępnia **opalek-release**.
3. W sekcji **Artifacts** dotknij nazwy artefaktu. Rozpakuj pobrany ZIP w aplikacji **Pliki**, a potem otwórz odpowiednio **opalek-debug.apk** albo **opalek.apk** i wykonaj kroki instalacji opisane wyżej. Wersje debug i release instalują się obok siebie i mają oddzielne dzienniki.

## Ekrany

- **Dziś** pokazuje stan zapasu, zużycie, prognozę i trzy ostatnie wpisy. **Wsypałem worki** otwiera formularz z wyborem liczby worków, datą i notatką. Po dodaniu wpisu można wybrać **Cofnij**.
- **Historia** pokazuje wpisy wybranego sezonu od najnowszego, wraz z odstępem między wpisami. Dotknij wpisu, aby go edytować. Przesuń go w lewo, aby go usunąć, lub wybierz akcję **Usuń wpis** w TalkBack. Usunięcie można cofnąć.
- **Statystyki** pokazują podsumowanie aktywnego sezonu, zużycie skumulowane z linią zapasu, worki i odstępy między wpisami, porównanie sezonów na dwóch osiach oraz przewijaną tabelę.
- **Sezony** pozwalają dodać sezon, zmienić zapas, dopisać zakup bez daty albo przełączyć aktywny sezon. Nowy sezon staje się aktywny od razu. Po usunięciu aktywnego sezonu aplikacja wybiera najnowszy z pozostałych.
- **Ustawienia** zawierają próg niskiego zapasu, kopie zapasowe, opcjonalne przypomnienia i linki do aktualizacji. Widżet **Stan zapasu opału** dodasz z menu widżetów ekranu głównego. Przycisk **+ worki** otwiera formularz wpisu.

## Koszt opału

Wybierz **Sezony → Edytuj** i podaj cenę za worek albo cenę za tonę oraz masę jednego worka. Opałek zapisuje stawkę razem z nowym wpisem i pokazuje jego koszt w **Historii**. Zmiana ceny sezonu dotyczy kolejnych wpisów. Możesz uzupełnić starsze wpisy bez ceny zbiorczo lub skorygować cenę pojedynczego wpisu w Historii.

W **Statystykach** suma obejmuje wpisy z zapisaną ceną, a obok pojawia się liczba wpisów bez ceny. Wpis rozliczany za tonę jest zaokrąglany do grosza po przeliczeniu masy wszystkich worków. Zapas i dokupione worki wprowadzone poza wpisami nie są częścią tej sumy.

## Zakupy opału

Wybierz **Historia → Zakupy → Dodaj zakup**. Podaj datę, ilość opału w tonach, liczbę worków i cenę całej dostawy. Możesz też dopisać nazwę opału. Nowa dostawa zwiększa zapas sezonu. Dla dostawy wpisanej wcześniej do zapasu początkowego zaznacz **Ujęty w zapasie początkowym**, aby policzyć te worki raz.

W formularzu **Wsypałem worki** możesz wybrać partię. Opałek przeliczy jej cenę według liczby worków i zapisze stawkę przy wpisie. **Statystyki** pokazują wydatki za dostawy, ich daty i osobno koszty obliczone z wpisów zużycia. Pole **Dokupione worki (poza wpisami)** obsługuje wcześniejsze dane wg reguły Excela opisanej niżej.

## Parametry kotła

Wejdź w **Ustawienia → Parametry kotła**, aby zapisać model kotła i sterownika, harmonogram, parametry grzania i podtrzymania, temperatury, histerezę oraz zabezpieczenia. Pola przyjmują też zakresy. Po uzupełnieniu wybierz **Zapisz parametry**. Karta **Zapisane parametry** pod formularzem pokazuje bieżący zapis. **Historia zmian** przechowuje 10 ostatnich zapisów i pokazuje datę oraz wartości sprzed i po zmianie.

## Kopie zapasowe

- **Na urządzeniu.** Wybierz **Ustawienia → Kopie zapasowe → Zapisz lokalnie**, a następnie wskaż folder na telefonie. **Przywróć lokalnie** pozwala wskazać zapisany CSV.
- **Na Dysku Google.** Wybierz **Zapisz na Dysku**, aby przekazać plik CSV bezpośrednio do aplikacji Dysk Google. W Dysku wybierz konto i folder, a potem zatwierdź przesłanie. Przy **Przywróć z Dysku** otwórz menu miejsc i wybierz plik z Dysku Google. Do obu operacji potrzebujesz aplikacji Dysk z zalogowanym kontem.
- **Przywracanie.** Poprawny plik zastępuje sezony, wpisy i zakupy w jednej operacji. Kopia obejmuje parametry kotła i historię zapisów. Kopie z wersji 1.2 zawierają bieżące parametry kotła. CSV jest kodowany w UTF-8 i zawiera daty ISO, identyfikatory, notatki i zapisane ceny. Opałek odczytuje też kopie z wersji 1.0 i 1.1.

## Obliczenia zgodne z Excelem

Zakupy bez daty zwiększają zarówno dostępny zapas, jak i zużycie. Dni palenia to odstęp od pierwszego do ostatniego wpisu. Prognoza dodaje do daty ostatniego wpisu iloczyn pozostałych worków i średniej liczby dni na worek, zaokrąglony do pełnego dnia. Brak wyniku jest oznaczony półpauzą.

| Sezon | Zużyto | Pozostało | Zużycie | Dni palenia | Dni/worek | Worków/dzień |
|---|---:|---:|---:|---:|---:|---:|
| 2022/2023 | 72 | 8 | 90,0% | 135 | 1,9 | 0,53 |
| 2023/2024 | 89 | 34 | 72,4% | 188 | 2,1 | 0,47 |
| 2024/2025 | 92 | 40 | 69,7% | 175 | 1,9 | 0,53 |
| 2025/2026 | 102 | 0 | 100,0% | 172 | 1,7 | 0,59 |
| 2026/2027 | 25 | 65 | 27,8% | 35 | 1,4 | 0,71 |

Prognoza dla danych startowych sezonu 2026/2027 wypada **28.02.2027**.

## Kompilacja

Projekt używa Kotlin, Compose, Material 3, Hilt, Room, Coroutines/Flow, Vico, Glance i WorkManager. Otwórz katalog w Android Studio z JDK 25 i zainstalowanym Android SDK 37.2 albo uruchom poniższe polecenie w terminalu z ustawionym `JAVA_HOME` i `ANDROID_HOME`.

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Lokalny APK znajdziesz w `app/build/outputs/apk/debug/app-debug.apk`. Push na `main` buduje podpisaną wersję debug. Push tagu `v*` buduje podpisaną wersję release, zachowuje ją jako artefakt i dołącza do wydania. CI używa osobnych kluczy debug i release zapisanych w sekretach `OPALEK_DEBUG_KEYSTORE`, `OPALEK_DEBUG_PASSWORD`, `OPALEK_RELEASE_KEYSTORE`, `OPALEK_RELEASE_PASSWORD`. Każdy plik to zakodowany w Base64 magazyn PKCS#12 z aliasem `opalek` oraz wspólnym hasłem magazynu i klucza. Zachowaj kopię klucza release, aby przyszłe wersje można było instalować jako aktualizacje.

