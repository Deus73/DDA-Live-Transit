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
- [ ] Initialize Android multi-module project (Gradle Kotlin DSL, version catalog)
- [ ] Add core domain models and Transit Engine interfaces
- [ ] Add GTFS-RT protobuf schema and parser
- [ ] Add OVapi provider, repository, Room cache, DI
- [ ] Add MapLibre map UI with live markers
- [ ] Add basic vehicle detail panel
- [ ] Build debug APK

## Phase 2 - Line 42 / BE-NL
- [ ] GTFS static downloader/indexer (routes/stops/shapes/trips)
- [ ] Route 42 filter by agency+route+geo bounds (Brugge-Breskens corridor)
- [ ] De Lijn provider adapter (configurable API key/endpoints)
- [ ] Connexxion/OVapi route 42 support
- [ ] Cross-border trip merge/dedupe
- [ ] Stop departures and route geometry

## Phase 3 - Features
- [ ] Follow mode (single/multi), camera behavior
- [ ] Search/favorites (lines, stops, routes)
- [ ] Bus alarms/notifications with Android channels
- [ ] GPS history storage and timeline playback
- [ ] Offline mode indicators and cached data

## Phase 4 - UI/Performance/i18n
- [ ] Dark/light, 2D/3D, layers, clustering
- [ ] i18n nl/en/fr/de
- [ ] Dashboard/status panels
- [ ] Performance tuning (parsing, DB, rendering, network)

## Phase 5 - QA/Release
- [ ] Unit tests (models, parser, filters, interpolation, dedupe)
- [ ] Integration tests (API/cache/db) where possible
- [ ] Lint/security/dependency checks
- [ ] Compile debug/release artifacts
- [ ] Generate SHA-256 checksums
- [ ] Write README/DATA_SOURCES/SECURITY/PRIVACY/CHANGELOG/LICENSE/FINAL_REPORT
- [ ] Final git commits per phase

## External Inputs Needed
- [!] `DELIJN_API_KEY` and confirmed De Lijn GTFS-RT/Static endpoint URLs for full Belgian realtime coverage. Obtain via https://data.delijn.be/ (register app, request GTFS/Realtime product access). Configure in backend `.env` or secure config; never in APK/repo.
- [!] Release signing credentials for signed release APK/AAB (optional; debug APK will be produced).
