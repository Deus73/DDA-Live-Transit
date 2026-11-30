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
- [~] Search/favorites (basic search/favorites done; stop timetable on tap added; compact menu/localize button added)
- [~] Bus alarms/notifications with Android channels (basic in-app alarm done; periodic GtfsSyncWorker added; alarm threshold polish pending)
- [~] GPS history storage and timeline playback (local history + playback MVP done)
- [x] Offline mode indicators and cached data (ETag/static cache/stale banner/sync-needed hint done; GTFS sync OOM fixed with streaming; feed status compacted; GitHub-hosted GTFS primary)

## Phase 4 - UI/Performance/i18n
- [~] Dark/light, 2D/3D, layers, clustering (sat/3D, clustering-lite, GeoJson layers done; full style polish pending)
- [~] i18n nl/en/fr/de (key UI strings externalized; remaining minor strings pending)
- [~] Dashboard/status panels
- [~] Performance tuning (parsing, DB, rendering, network)

- [x] MapLibre logo removed, compass enabled, localize button added
- [x] Vehicle bearing arrow added to show driving direction
- [x] Compact left menu default collapsed; top-left notifications compacted to important info only
- [x] GTFS sync uses GitHub-hosted files only (no OVapi/De Lijn static origin burden)
- [x] DB migration 1->2 added; destructive migration kept as safety fallback
- [x] GTFS midnight/>24:00 departure handling improved in next/stop departures
- [x] BootReceiver added for GTFS reschedule after reboot
- [x] ProGuard rules expanded; ABI splits enabled (universal + armeabi-v7a/arm64-v8a/x86_64)
- [x] App icon foreground refreshed

## Phase 5 - QA/Release
- [x] Android CI workflow added (.github/workflows/android-ci.yml)
- [~] Unit tests (models, parser, filters, interpolation, dedupe, calendar filter, GTFS streaming parser; more needed for midnight/DAO)
- [ ] Integration tests (API/cache/db/UI smoke) where possible
- [x] Lint/security/dependency checks (lintDebug passes; basic secret scan done)
- [x] Compile debug/release artifacts
- [x] Generate SHA-256 checksums
- [~] Write README/DATA_SOURCES/SECURITY/PRIVACY/CHANGELOG/LICENSE/FINAL_REPORT (PRIVACY_POLICY.md + RELEASE_CHECKLIST.md added)
- [x] Final git commits per phase

## External Inputs Needed
- [x] **De Lijn GTFS Static gefixt.** Aparte `DELIJN_STATIC_API_KEY` toegevoegd (productkey per De Lijn-subscriptie). `delijn-wov-oov.gtfs.zip` gegenereerd en gepubliceerd in `gtfs-data/`. Sleutel nooit in APK/repo.
- [x] Release signing credentials for signed release APK/AAB (local gitignored keystore created; debug/release AAB built).
