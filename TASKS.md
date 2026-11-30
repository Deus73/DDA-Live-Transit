# DDA Live Transit - Tasks

## Legend
- [x] done
- [~] in progress
- [ ] pending
- [!] blocked / needs external input

## Phase 1 - Research & Foundation
- [x] Inspect workspace and environment
- [x] Verify OVapi endpoints (vehiclePositions/tripUpdates/alerts/gtfs-nl.zip)
- [x] Verify De Lijn endpoints from spec; identify auth/key requirement
- [x] Inspect God's Eye View repo/license for reference
- [x] Create DEVELOPMENT_PLAN.md and TASKS.md
- [x] Initialize Android multi-module project (Gradle Kotlin DSL, version catalog)
- [x] Add core domain models and Transit Engine interfaces
- [x] Add GTFS-RT protobuf parser
- [x] Add OVapi provider, repository, Room cache, DI
- [x] Add MapLibre map UI with live markers
- [x] Add basic vehicle detail panel
- [x] Build debug APK

## Phase 2 - Line 42 / BE-NL
- [x] GTFS static downloader/indexer (routes/stops/shapes/trips, line 42 subset)
- [~] Route 42 filter by agency+route+geo bounds (Brugge-Breskens corridor)
- [x] De Lijn provider adapter (backend proxy, key in env/backend)
- [~] Connexxion/OVapi route 42 support
- [~] Cross-border trip merge/dedupe
- [~] Stop departures and route geometry (OVapi departures basic, route shapes on map)

## Phase 3 - Features
- [~] Follow mode (single vehicle follow done; multi/follow polish pending)
- [~] Search/favorites (basic search/favorites done)
- [~] Bus alarms/notifications with Android channels (basic in-app alarm done; WorkManager/background thresholds pending)
- [~] GPS history storage and timeline playback (local history + playback MVP done)
- [~] Offline mode indicators and cached data (ETag/static cache/stale banner done; full offline policy pending)

## Phase 4 - UI/Performance/i18n
- [~] Dark/light, 2D/3D, layers, clustering (sat/3D, clustering-lite, GeoJson layers done; full style polish pending)
- [~] i18n nl/en/fr/de (most UI strings externalized; remaining minor format/symbol strings pending)
- [~] Dashboard/status panels
- [~] Performance tuning (parsing, DB, rendering, network)

## Phase 5 - QA/Release
- [~] Unit tests (models, parser, filters, interpolation, dedupe)
- [ ] Integration tests (API/cache/db) where possible
- [x] Lint/security/dependency checks (lintDebug passes; basic secret scan done)
- [x] Compile debug/release artifacts
- [x] Generate SHA-256 checksums
- [~] Write README/DATA_SOURCES/SECURITY/PRIVACY/CHANGELOG/LICENSE/FINAL_REPORT
- [x] Final git commits per phase

## External Inputs Needed
- [!] **De Lijn GTFS Static geblokkeerd (401).** De huidige key werkt voor realtime (`/gtfs/v3/realtime` = 200), maar `GET https://api.delijn.be/gtfs/static/v3/gtfs_transit.zip` geeft 401 (HEAD 404). Oorzaak: De Lijn portal-subscriptie mist waarschijnlijk het **GTFS Static** product. Fix: log in op https://data.delijn.be/, subscribe het Static GTFS product voor dezelfde app/key, of zet een geldige `DELIJN_STATIC_GTFS_URL` in `.env`. Daarna `python3 scripts/update-regional-gtfs.py` draaien. Sleutel nooit in APK/repo.
- [x] Release signing credentials for signed release APK/AAB (local gitignored keystore created; debug/release AAB built).
