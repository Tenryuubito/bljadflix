# CLAUDE.md

Bljadflix: Streaming-Client für Amazon Fire TV (läuft auch auf Android-Smartphones) mit eigenem Python-Backend, das Serien-/Film-Kataloge von Drittseiten indexiert und Stream-URLs auflöst. UI-Texte, Logs und Fehlermeldungen sind auf Deutsch.

## Module

| Pfad | Inhalt |
|---|---|
| `app/` | Fire-TV-App (`com.shadow.firetv`), Kotlin, Jetpack Compose for TV |
| `backend/` | FastAPI-Server, SQLite, Scraper/Indexer, Admin-Dashboard |
| `backend/Dockerfile`, `docker-compose.yml` | Container-Image des Backends und Stack-Definition für den Mittwald-Container-Stack |
| `start_backend.bat` | Backend lokal unter Windows starten |

## Befehle

Entwickelt wird unter Windows (Android Studio, JDK 17). `gradle.properties` setzt `org.gradle.java.home` auf einen Windows-Pfad, deshalb laufen Gradle-Befehle in WSL nicht.

```bat
gradlew.bat :app:assembleDebug
gradlew.bat :app:testDebugUnitTest
gradlew.bat :app:testDebugUnitTest --tests "com.shadow.firetv.MainViewModelTest"
gradlew.bat :app:assembleDebug -PbackendUrl=http://10.0.0.5:8000/
```

Backend (Python 3, Abhängigkeiten in `backend/requirements.txt`, für Tests zusätzlich `httpx`):

```bash
cd backend
python app_backend.py
python indexer.py --source sto --limit 10
python indexer.py --full
python -m unittest discover -s tests -t .
python -m unittest tests.test_sto_indexer
```

Container lokal:

```bash
docker build -t bljadflix-backend backend
docker run -p 8000:8000 -v bljadflix-data:/data bljadflix-backend
```

Im Container liegen Datenbanken, `image_cache/` und `config.json` im Volume `/data` (`BLJADFLIX_DB_DIR=/data`, `BLJADFLIX_CONFIG=/data/config.json`). `start.sh` wartet, bis `/data/config.json` existiert, und startet dann uvicorn fest auf Port 8000. `backend_port` und `backend_ip` gelten nur für `python app_backend.py`.

`config.json` liegt im Projekt-Hauptverzeichnis (nicht in `backend/`), ist gitignored und Pflicht. Ohne `backend_port` beendet sich das Backend sofort. Ohne `admin_password` bleiben Dashboard und alle Admin-Routen gesperrt (503). Optional sind `backend_ip`, `default_source`, `indexer_interval_hours`, `sources`, `auto_ban_hours` (Dauer automatischer Sperren, Standard 24) und `trusted_proxies` (Liste von Proxy-IPs oder Netzen in CIDR-Schreibweise, nur von diesen wird `X-Forwarded-For` übernommen, als Client-IP gilt der letzte Eintrag, der kein vertrauenswürdiger Proxy ist). Hinter dem Mittwald-Ingress müssen dessen Netze eingetragen sein, sonst erscheinen alle Nutzer mit derselben IP und eine automatische Sperre trifft alle. Die Umgebungsvariablen `BLJADFLIX_CONFIG` und `BLJADFLIX_DB_DIR` überschreiben den Pfad zur Konfiguration bzw. zu den Datenbanken.

## CI/CD und Verteilung

`.github/workflows/deploy.yml` läuft bei jedem Push auf `main` und lässt sich auch manuell starten:

1. `backend-tests`: Backend-Unit-Tests.
2. `android-build`: Android-Unit-Tests, danach die signierte Release-APK der App. Die Backend-Adresse kommt aus der Repository-Variable `BACKEND_URL`, `versionCode` ist die GitHub-Run-Nummer, `versionName` lautet `1.0.<run>`. Der Job schreibt außerdem `version.json`.
3. `deploy` (nur wenn 1 und 2 grün sind): legt APKs und `version.json` nach `backend/updates/`, baut daraus das Image `ghcr.io/<repo>:<run>` (Backend und passende APKs immer im selben Stand), lädt es in die GitHub Container Registry und aktualisiert mit `mw stack deploy` (Mittwald-CLI) den Container-Stack aus `docker-compose.yml`. Danach wartet der Job, bis `<BACKEND_URL>/app/version` die neue `versionCode` meldet. Das Volume `/data` mit Datenbanken und `config.json` bleibt dabei erhalten.

Benötigte Secrets: `MITTWALD_API_TOKEN`, `SIGNING_KEYSTORE_BASE64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS` und `SIGNING_KEY_PASSWORD`. Variablen: `BACKEND_URL` (öffentliche HTTPS-Adresse mit abschließendem `/`) und `MITTWALD_STACK_ID`. Mittwald braucht Lesezugriff auf das Image in `ghcr.io` (Registry im Projekt hinterlegen oder Paket öffentlich machen). Lokal gebaute Release-APKs werden nur signiert, wenn `SIGNING_KEYSTORE_PATH` gesetzt ist. Den Keystore niemals wechseln, sonst lassen sich installierte Apps nicht mehr aktualisieren.

Erstinstallation auf einem Fire TV: In der App „Downloader“ `<BACKEND_URL>install` öffnen. Das leitet auf die App-APK weiter.

Update-Ablauf: Die App aktualisiert sich selbst, einen separaten Installer gibt es nicht mehr. Sie fragt bei jedem `onResume` von `MainActivity` `/app/version` ab (`feature/update/UpdateViewModel`). Zusätzlich gibt es in den Einstellungen „Auf Updates prüfen“: Bei einer neueren Version kehrt die App mit `MainActivity.EXTRA_CHECK_UPDATE` zur Startseite zurück und zeigt den Dialog erneut, auch wenn er vorher mit „Später“ weggeklickt wurde. Ist `mainApp.versionCode` höher als der eigene, erscheint nach dem Splash ein Dialog. „Jetzt aktualisieren“ lädt `mainApp.downloadUrl` (relativ zur Backend-Adresse) nach `cacheDir/updates/` und öffnet über den `FileProvider` den Android-Installationsdialog. Dessen Bestätigung lässt sich bei Sideload-Apps nicht umgehen. Nach der Installation startet `UpdateReceiver` (`MY_PACKAGE_REPLACED`) die App neu. Ab Android 10 (Fire OS 8) kann das System diesen Start aus dem Hintergrund blockieren, dann muss die App von Hand geöffnet werden. Ein abgebrochener Dialog lässt das Update-Angebot stehen, ein erneuter Versuch nutzt die bereits geladene APK. Die App braucht die Freigabe „Apps unbekannter Herkunft“. Fehlt sie, öffnet sie die passende Einstellungsseite und installiert nach der Rückkehr automatisch weiter. `version.json` enthält weiterhin einen `launcher`-Eintrag mit `versionCode` 0, weil ältere Geräte das Update noch über den früheren Installer (`com.shadow.firetv.installer`) beziehen und dieser ohne den Eintrag abbricht.

## Android-App

- Architektur: MVVM mit `StateFlow` (UI-State) und `SharedFlow` (Einmal-Events wie Toasts und Navigation). ViewModels liegen unter `feature/<name>/`, die zugehörigen Activities teilweise noch im Root-Paket (`MainActivity`, `SeriesDetailActivity`, `PlayerActivity`).
- Kein DI-Framework: Jedes ViewModel hat eine verschachtelte `Factory`, deren Default-Parameter die echten Abhängigkeiten liefern. Tests übergeben Mocks direkt an den Konstruktor.
- `AuthManager`, `SourceManager` und `AppSettings` (Intro an/aus) sind Singletons über `getInstance(context)` und speichern in SharedPreferences. Für Tests gibt es `createForTesting(prefs)`. Initialisiert werden sie in `BljadflixApplication`.
- Netzwerk: `RetrofitClient` nutzt `BuildConfig.BACKEND_URL` (Gradle-Property `backendUrl`, Standard in `app/build.gradle.kts`). `AuthInterceptor` setzt `Authorization: Bearer` und `X-Device-ID` und löscht die Session bei 401/409. `MovieRepositoryImpl` kapselt jeden Aufruf in `safeApiCall` → `Result<T>` und übernimmt `detail` aus FastAPI-Fehlerantworten als Fehlermeldung.
- DTOs in `core/model/Models.kt` verwenden snake_case-Feldnamen, damit Gson ohne Annotationen auf das Backend-JSON passt.
- Quelle (`StreamingSource`: aniworld, sto, filmo): Das Repository setzt sie als `source`-Query-Parameter bzw. als `source`-Feld in `ProgressRequest`/`WatchlistRequest`. Methoden mit optionalem `source`-Parameter fallen auf die aktive Quelle zurück. Inhalte aus Watchlist und „Weiterschauen“ können aus einer anderen Quelle stammen, deshalb wird ihre Quelle als Intent-Extra `SOURCE` an Detail- und Player-Screen weitergegeben.
- Player: Es gibt kein ExoPlayer. `PlayerActivity` lädt die aufgelöste Hoster-URL in eine WebView und steuert `<video>` bzw. jwplayer per injiziertem JavaScript. Vorher lädt `HosterLinkResolver.extractDirectMedia` die Hoster-Seite auf dem Gerät und entschlüsselt bei VOE die Medienquelle (`decodeVoeSource`, HLS mit deutscher Standard-Tonspur). Dann spielt die WebView nur das eigene `<video>` ohne Hoster-Seite (HLS über das mitgelieferte `assets/hls.min.js`, das `shouldInterceptRequest` unter `https://bljadflix.assets/hls.min.js` ausliefert, weil ältere Fire-TV-WebViews HLS nicht selbst abspielen), also ohne Werbung und ohne die Werbeblocker-Sperre, die VOE bei manchen Uploads zeigt. Die Medien-URLs sind an IP und Netz des abrufenden Geräts gebunden, deshalb passiert das in der App und nicht im Backend. Meldet das Video einen Fehler, fällt `PlayerViewModel.onDirectStreamFailed` auf die Hoster-Seite zurück. Fortschritt wird periodisch an `/progress` gemeldet, ab 90 % gilt eine Folge als gesehen. Beim Start springt der Player an die gespeicherte Position (außer bei gesehenen Folgen), 10 s vor Schluss läuft ein Countdown zur nächsten Folge (abbrechbar mit Zurück). Tasten: ◀/▶ und Rewind/FF spulen beschleunigt (`SeekAccelerator`), ▲/Menü öffnet das Options-Panel (Folge wechseln, Stream neu laden, anderen Hoster über `HosterLinkResolver.resolve(url, skip)`), Stream-Fehler zeigen dasselbe Panel statt den Player zu schließen. Werbung blockt `core/stream/AdBlocker`: Anfragen an Werbe-Hosts liefern leere Antworten, Pop-ups sind aus, Seitenwechsel auf fremde Domains werden blockiert, sobald das Video läuft, und das injizierte JavaScript blendet alles außerhalb des Videos aus. Es läuft per `WebViewCompat.addDocumentStartJavaScript` schon beim Seitenstart (sonst ab 10 % Ladefortschritt), damit Werbe-Overlays gar nicht erst erscheinen. Größen im Skript immer in `%` statt `vh`/`vw` angeben, weil `vh` in der WebView 0 sein kann (Ton ohne Bild).
- Sidebar-Einträge in `MainViewModel` sind deutsche Strings mit Emoji (`"📺 Weiterschauen"`, `"⭐ Meine Watchlist"`, `"📅 Wochenplan"`, `"🎬 Alle Serien"`) und werden per String-Vergleich ausgewertet. Bei Umbenennungen alle Stellen inklusive Tests anpassen. Angezeigt werden sie nicht: Die Sidebar zeigt die ersten vier Einträge mit Icon und Text aus `strings.xml` (`BASE_SECTION_COUNT` in `MainScreen`), die Genres ab Index 4 erscheinen als Chip-Leiste über dem Raster von „Alle Serien“.
- Wochenplan (`MainMode.SCHEDULE`): lädt `/calendar` der aktiven Quelle und zeigt Tages-Chips von vorgestern bis mindestens +6 Tage (Start auf „Heute“) plus Filter „Nur Watchlist“. Karten zeigen Cover, Folge, Uhrzeit bzw. „Verfügbar“ und Sprachen. Einträge ohne `content_id` (Serie noch nicht im Katalog) öffnen nichts, sondern zeigen einen Hinweis, weil das Backend sie gerade nachindexiert. `refreshOnResume()` lädt den Plan nach der Rückkehr neu, damit Watchlist-Sterne stimmen. Die Einstellungen sind kein Sidebar-Eintrag, sondern das Zahnrad-`IconButton` neben dem App-Namen in der Sidebar (`MainViewModel.openSettings()`).
- UI: Jetpack Compose for TV (`androidx.tv:tv-material`). Jede Activity ruft `setContent { BljadflixTheme { … } }` auf, die Screens liegen als `<Name>Screen.kt` neben ihrem ViewModel unter `feature/<name>/`. Es gibt genau ein Design: `core/ui/theme/BljadflixTheme.kt` definiert Farbschema (Akzent Rot `#D91F26`, Hintergrund `#0B0D14`), `BljadflixColors` und `ScreenBackground`. Fokussierte Elemente werden weiß mit dunkler Schrift (bzw. weißer Rahmen bei Covern), ausgewählte Elemente tragen die Akzentfarbe. Gemeinsame Bausteine in `core/ui/components/`: `CoverImage`, `TvTextField` (Tastatur erst nach OK), `TvActionButton`, `TvDialog`, `LinearProgress`, `LoadingIndicator`. Der Player bleibt eine WebView (`AndroidView`) mit Compose-Overlay (`feature/player/PlayerOverlay.kt`), seine Tasten wertet weiterhin `PlayerActivity.dispatchKeyEvent` aus.
- Smartphone: Dieselbe APK läuft auf Handys (`leanback` und `touchscreen` sind optional, `MainActivity` hat `LAUNCHER` und `LEANBACK_LAUNCHER`). TV-Material-Komponenten reagieren nicht auf Touch, deshalb braucht jedes klickbare Element zusätzlich `Modifier.touchClick` aus `core/ui/components/TouchClick.kt` (`TvActionButton` und `TvTextField` haben es schon). `isCompactWidth()` (unter 600 dp) schaltet auf das Handy-Layout mit kleinerer Typografie (`PhoneTypography` in `BljadflixTheme`): Startseite mit Kopfzeile, Suche und unterer Navigation statt Sidebar, 3 Spalten im Raster, Detail und Einstellungen untereinander. Handys (Touchscreen und kleinste Breite unter 600 dp) sind im Hochformat fixiert, nur der Player nicht (`PhonePortraitLock` in `BljadflixApplication`). Das Intro (Splash und Ton) hält `feature/main/IntroViewModel`, damit es eine Konfigurationsänderung übersteht; Tippen oder eine Taste überspringt es. `isTouchUi()` (Gerät mit Touchscreen) unterdrückt den Start-Fokus, zeigt Touch-Hinweise und im Player Touch-Bedienung: Querformat (`sensorLandscape`) im Vollbild, eine Touch-Fläche über der WebView (Tippen zeigt die Steuerung, Doppeltippen links/rechts spult 10 s, Werbung ist nicht antippbar), Schaltflächen für Zurück, Optionen, ±10 s und Pause sowie eine Zeitleiste zum Tippen und Ziehen.
- D-Pad-Fokus: TV-Material-Komponenten bringen Skalierung und Rahmen beim Fokus mit. Fokuspfade werden mit `FocusRequester`, `focusRestorer()`, `focusProperties { enter = … }` und `onPreviewKeyEvent` gesteuert (z. B. Sidebar ↔ Raster, Suche ↔ Treffer, Staffel-Tabs → nächste Folge). Jedes interaktive Element muss fokussierbar bleiben.
- Cover lädt ausschließlich `core/ui/components/CoverImage` (Glide-Compose) über das Backend (`/cover/{source}/{content_id}`, URL aus `CoverLoader.coverUrl` mit Versions-Parameter aus der Original-URL, damit Glides Cache bei geänderten Covern nicht veraltete Bilder zeigt), nie direkt von den Quellseiten, weil diese in deutschen Heimnetzen per DNS gesperrt sein können. Glide nutzt `DecodeFormat.PREFER_RGB_565`, um auf Fire-TV-Sticks Speicher zu sparen. Fehlt ein Bild oder schlägt das Laden fehl, erscheint `placeholder_cover`.

## Backend

- `app_backend.py` erzeugt alle Services als Modul-Globals und definiert sämtliche Routen. Logik gehört in `services/`, Pydantic-Modelle in `models/`.
- Listen-Endpunkte (`/movies`, `/movies/genre/…`, `/search`, Watchlist, Weiterschauen) müssen `source` in jedem Eintrag mitliefern. Die App lädt Cover, Episoden und Streams mit genau dieser Quelle, eine falsche Quelle zeigt fremde Serien.
- Datenbanken (SQLite, WAL) liegen in `BLJADFLIX_DB_DIR` (Container: `/data`, lokal `backend/`): `users.db` für Nutzer, Sessions, Fortschritt, Watchlist, Logs und Sperren, dazu je Quelle `movies_<source>.db` (`content_index`, `episodes`, `video_links`). Content-IDs sind nur innerhalb einer Quelle eindeutig, deshalb trägt jede Nutzer-Tabelle eine `source`-Spalte. `DatabaseManager.sanitize_source` bereinigt Quellnamen und fällt auf `aniworld` zurück.
- Schema-Änderungen laufen nur über `CREATE TABLE IF NOT EXISTS` in `DatabaseManager.init_db()`. Migrationen gibt es keine.
- Indexer: `services/indexers/<quelle>_indexer.py` erben von `BaseIndexer` (Retry, rotierende User-Agents, `save_series_to_db`) und implementieren `process_single_series(url)` und `scrape_all_series(limit, incremental)`. `IndexerService` verteilt nach Quelle, `SchedulerService` startet alle `indexer_interval_hours` (Standard 12) einen Lauf. Inkrementelle Läufe (Scheduler) indexieren nur neue Serien, vollständige Läufe (`--full`) zuerst neue und danach die mit dem ältesten Stand (`BaseIndexer.order_links`, Zeitstempel in der Tabelle `index_state`, gesetzt von `save_series_to_db`). Fortschritt landet in `indexer_logger` und erscheint live im Dashboard. Einzelne Serien werden beim Abruf der Episoden und beim Sync höchstens alle 6 h neu gescrapt (`SERIES_REFRESH_SECONDS`), nur `POST /movies/{id}/reindex` erzwingt einen sofortigen Lauf.
- `StreamService.resolve_stream` folgt Redirects, iframes und JavaScript-Weiterleitungen (`window.location.href`) bis zur Hoster- oder Medien-URL, bei Filmo bevorzugt aus der deutschen Anbieter-Zeile, und speichert das Ergebnis 2 h in `video_links`.
- Nutzer-Login: Benutzername plus Passwort oder Anmeldecode, alternativ nur der Anmeldecode. Benutzername allein reicht nicht. Passwörter werden als PBKDF2-Hash gespeichert (`passwords.py`), noch vorhandene Klartext-Passwörter wandelt `init_db()` beim Start um. Standardnutzer werden nicht mehr angelegt, Nutzer entstehen über das Dashboard.
- Wochenplan: `services/calendar_service.py` liest die JSON-Kalender der Quellseiten (`<base_url>/api/calendar`, nur aniworld und sto, Filmo liefert eine leere Liste), cacht sie 1 h pro Quelle und fasst Sprachvarianten einer Folge zusammen. Zugeordnet wird über den Serien-Slug aus `source_page_url`. Unbekannte Serien indexiert der Dienst im Hintergrund nach. `GET /calendar?source=` braucht Login, liefert `content_id`, `cover_url` und `is_watchlisted` pro Nutzer und antwortet bei Fehlern der Quelle mit 502.
- „Weiterschauen“-Einträge blendet `DELETE /continue-watching/{content_id}` über die Tabelle `hidden_continue_watching` aus. Der Fortschritt bleibt erhalten, und sobald die Serie erneut geschaut wird, erscheint sie wieder.
- Ein Konto kann auf beliebig vielen Geräten gleichzeitig angemeldet sein: eine Session pro Nutzer und Gerät in `device_sessions` (Token als Schlüssel, eindeutig je `user_id` + `device_id`). Ein erneuter Login auf demselben Gerät ersetzt nur dessen Token, Logout beendet nur die Session des eigenen Geräts, „Sitzung zurücksetzen“ im Dashboard alle Sessions des Nutzers. Anfragen ohne passende `X-Device-ID` bekommen 409. Die frühere Tabelle `user_sessions` übernimmt `init_db()` einmalig und löscht sie danach. Nach 3 Fehlversuchen werden IP und Gerät für `auto_ban_hours` gesperrt (`banned_devices`, erkennbar am Grund `AUTO_BAN_REASON`), manuelle Sperren aus dem Dashboard gelten dauerhaft. Die Middleware blockt gesperrte Clients bei jedem Request.
- Admin-Dashboard: `/dashboard` liefert das HTML aus `dashboard_view.py` (Tailwind, Chart.js, Vanilla JS). Die Anmeldung erfolgt mit `admin_password` über `POST /admin/api/login`, das ein Token zurückgibt (12 h gültig, nur im Speicher, nach 5 Fehlversuchen 15 min Sperre pro IP). Das Dashboard speichert es in `sessionStorage` und schickt es als `X-Admin-Token` mit. Alle `/admin/*`-Routen außer Login, Logout und Dashboard-Seite hängen an `admin_router` mit `Depends(require_admin)`. `/admin/trigger-index` akzeptiert auch ein normales Nutzer-Token, weil die TV-App den Indexer startet. Neue Admin-Routen gehören an `admin_router`, nicht an `app`.
- Datenbank-Explorer: Tabellennamen werden gegen `sqlite_master` geprüft und Bezeichner mit `_quote_identifier` maskiert. Niemals Namen ungeprüft in SQL einsetzen.
- Cover (öffentlich, ohne Login): `/cover/{source}/{content_id}` schlägt die `cover_url` in der Datenbank nach (keine frei wählbaren URLs), lädt das Bild, verkleinert es mit Pillow auf 300 px Breite und legt es in `image_cache/` im Datenbank-Verzeichnis ab. Der Ordner ist gitignored und nicht im Image.
- App-Verteilung (öffentlich, ohne Login): `/app/version` liest `backend/updates/version.json` (im Image enthalten). `/app/download/main` liefert die APK aus `backend/updates/` und fällt sonst auf die Debug-Build-Ausgabe zurück. `/install` leitet dorthin weiter.

## Tests

- Android: JUnit 4, MockK, kotlinx-coroutines-test (`MainDispatcherRule`), Turbine. Die Tests liegen flach in `app/src/test/java/com/shadow/firetv/`.
- Backend: `unittest`. `tests/__init__.py` setzt `BLJADFLIX_DB_DIR` und `BLJADFLIX_CONFIG` auf ein temporäres Verzeichnis (Admin-Passwort: `tests.TEST_ADMIN_PASSWORD`), bevor `app_backend` importiert wird. Testmodule, die `app_backend` importieren, müssen vorher `import tests` ausführen, damit sie auch einzeln nie die echten Datenbanken anfassen. Die Indexer- und Stream-Tests mocken HTTP.

## Konventionen

- Keine Kommentare im Code.
- Neue Ressourcen nur anlegen, wenn sie auch referenziert werden. Ungenutzte Strings, Farben und Layouts wurden entfernt.
- Datenbankdateien (`*.db`) und `config.json` niemals committen.
- Die Backend-Adresse der App kommt aus `BuildConfig.BACKEND_URL`. Der Standardwert steht in `app/build.gradle.kts`, überschreiben lässt er sich mit `-PbackendUrl=...`.
- `.cursorrules` und `FIRE_TV_RULES.md` enthalten die Fire-TV-Regeln (D-Pad-Fokus, keine GMS-Abhängigkeiten, Overscan-Ränder, Schriftgrößen) und gelten zusätzlich zu dieser Datei.
