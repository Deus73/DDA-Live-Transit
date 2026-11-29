# DDA Live Transit - Final Report

## Samenvatting
Er is een zelfstandig Android-project opgezet en geïmplementeerd in `DDA-Live-Transit/` met een werkende debug-build. De app haalt echte OVapi GTFS-Realtime voertuigposities op en toont ze op een MapLibre/OSM-kaart. De architectuur is modulair opgezet voor uitbreiding naar De Lijn, andere vervoerders en Europese feeds.

## Geïmplementeerde functionaliteit
- **Android app**: Kotlin, Jetpack Compose, Material 3, MapLibre Native, OSM rasterstijl, Hilt, Retrofit/OkHttp, Coroutines/StateFlow, MVVM-structuur.
- **Transit engine basis**: domeinmodellen (`TransitVehicle`, `TransitStop`, `TransitRoute`, `TransitAlert`, `FeedStatus`, `PositionType`), provider/repository-laag, GTFS-RT protobuf parser (vehicle positions + alerts).
- **OVapi realtime integratie**: haalt `https://gtfs.ovapi.nl/nl/vehiclePositions.pb` op en verwerkt echte voertuigposities.
- **Kaart/UI**: live kaart, voertuigmarkers, selectie/detailkaart, refresh, lijnfilter (standaard 42), statuskaart met bron/update/foutmelding.
- **Lijn 42 filter**: lijnnummer + geografische corridor (Brugge-Breskens) + operatorcheck om false positives te beperken.
- **Backend**: Node.js/TypeScript/Fastify + Docker Compose; health/providers/status endpoints; OVapi en De Lijn GTFS-RT proxy endpoints. De Lijn-proxy stuurt `Ocp-Apim-Subscription-Key` wanneer `DELIJN_API_KEY` is ingesteld.
- **Documentatie**: README, DEVELOPMENT_PLAN, TASKS, DATA_SOURCES, SECURITY, PRIVACY, INSTALL, CHANGELOG, LICENSE.
- **Scripts**: setup/build/test/install scripts voor Linux/Windows.

## Werkende databronnen (geverifieerd 2026-11-28)
| Bron | Endpoint | Resultaat | Opmerking |
|---|---|---:|---|
| OVapi VehiclePositions | `https://gtfs.ovapi.nl/nl/vehiclePositions.pb` | HTTP 200 | Protobuf feed, ~365KB waargenomen. Door app gebruikt. |
| OVapi TripUpdates | `https://gtfs.ovapi.nl/nl/tripUpdates.pb` | HTTP 200 | Geverifieerd; parser/integratie nog uit te breiden. |
| OVapi Alerts | `https://gtfs.ovapi.nl/nl/alerts.pb` | HTTP 200 | Geverifieerd; parser/integratie nog uit te breiden. |
| OVapi GTFS Static | `https://gtfs.ovapi.nl/nl/gtfs-nl.zip` | HTTP 200 | ~319MB zip; volledige ingest/indexering nog niet geïmplementeerd. |

## Ontbrekende / beperkte databronnen
| Bron | Status | Wat is nodig |
|---|---|---|
| De Lijn GTFS Static (spec URL) | 401 zonder sleutel | Registreer app op https://data.delijn.be/, vraag GTFS Static/Realtime toegang aan, configureer `DELIJN_API_KEY` en endpoint-URL's in backend `.env`. |
| De Lijn GTFS-RT VehiclePositions (spec URL) | 404 zonder sleutel/product | Bevestig exacte endpoint in De Lijn portal/productdocumentatie; configureer via env. |
| De Lijn KernOpenData | 401 zonder sleutel | API-key/producttoegang via data.delijn.be. |

**Belangrijk:** geen API-sleutels in APK/repo. `.env.example` bevat de vereiste variabelen.

## Testresultaten
- Unit tests toegevoegd: `GtfsRealtimeParserTest`, `Line42FilterTest`.
- `./gradlew test lint`: **BUILD SUCCESSFUL** (re-run: BUILD SUCCESSFUL; core:transit tests + assembleDebug successful).
- Lint-rapporten: `android/app/build/reports/lint-results-debug.html` (en module-rapporten).
- Instrumentatietests op emulator/apparaat niet uitgevoerd in deze omgeving (geen aangesloten device/emulator bevestigd).

## Compilatieresultaten
- **Debug build:** SUCCESS (`BUILD SUCCESSFUL`, `:app:assembleDebug`).
- **APK:** `releases/DDA-Live-Transit-v1.0.0-debug.apk` (60M).
- **SHA-256:** `7406c49e3e6efec11fa13f6940b5a7c9623c556a43a10307eab65dc8929b0910`
- **Checksum file:** `releases/DDA-Live-Transit-v1.0.0-debug.apk.sha256`
- **Release APK/AAB:** niet ondertekend gegenereerd (geen geldige release-signingcredentials in omgeving). Debug APK is geleverd.

## Bekende beperkingen
- De Lijn realtime is nog niet live-geauthenticeerd zonder API-key; adapter/config is voorbereid.
- GTFS static volledige ingest (routes/shapes/stops/trips uit 319MB NL feed) is niet volledig geïmplementeerd; lijn 42 metadata kan nog nauwkeuriger uit static feed komen.
- TripUpdates/Alerts zijn endpoint-geverifieerd maar nog niet volledig in UI geparseerd/getoond.
- Notificaties, GPS-historie/tijdlijn, favorietenpersistentie, offline-first cache en volledige meertaligheid zijn nog niet volledig afgebouwd.
- MapLibre marker-API gebruikt deprecated annotations; functioneert voor debug-slice maar moet naar SymbolLayer/annotation plugin gemigreerd worden.
- Instrumentatie/UI-tests op emulator/apparaat niet uitgevoerd in deze omgeving.

## Beveiligingsbevindingen
- Geen secrets hardcoded; De Lijn key alleen via env/backend-config.
- Netwerkverkeer via HTTPS endpoints; Android cleartext uitgeschakeld.
- Locatie/notificatie permissies aanwezig maar locatietoegang optioneel; geen verplichte registratie/tracking/ads.
- Aanbevolen: dependency scanning (Gradle/ npm audit), secrets scan in CI, API-key alleen server-side, release signing keys buiten repo.

## Exacte artifactlocaties
- Debug APK: `releases/DDA-Live-Transit-v1.0.0-debug.apk`
- SHA-256: `releases/DDA-Live-Transit-v1.0.0-debug.apk.sha256`
- Build output: `android/app/build/outputs/apk/debug/app-debug.apk`
- Project: `DDA-Live-Transit/`

## Installatie-instructies
1. Kopieer APK naar Android-toestel.
2. Sta installatie van onbekende bronnen toe indien nodig.
3. Installeer: `adb install -r releases/DDA-Live-Transit-v1.0.0-debug.apk`
4. Start app, geef optioneel locatietoestemming; app werkt ook zonder locatie.
5. Gebruik refresh/filter; standaard filter is lijn 42.

## Resterende werkzaamheden
1. De Lijn API-key verkrijgen en GTFS-RT/static endpoints configureren; DeLijnProvider live maken.
2. Volledige GTFS static ingest/indexering (routes, stops, shapes, trips, calendar) met incrementele updates.
3. TripUpdates/Alerts parsen en in UI tonen (vertraging, annulering, omleiding).
4. Haltes/vertrektijden, favorieten, notificaties, historie/tijdlijn, offline cache.
5. Marker-rendering migreren naar GeoJson/SymbolLayer + clustering/interpolatie.
6. i18n nl/en/fr/de, dashboard, toegankelijkheid, tablet/landscape polish.
7. Uitgebreide testdekking en CI; release signing/AAB.
