# DDA Live Transit - Development Plan

## Status
- Date: 2026-11-28
- Workspace: `/home/godlike/Documents/Default Project/DDA-Live-Transit`
- Target: Working Android app (APK) with real transit data, extensible architecture.

## Environment Findings
- OS: Linux Parrot 7.2 (Debian-based), x86_64
- Java: present (`/bin/java`, `/bin/javac`)
- Android SDK: `~/Android/Sdk` (platforms 35/36, build-tools 35.0.0/36.1.0, cmdline-tools latest)
- ADB: present (`/bin/adb`)
- Node: v22.23.1, npm present, bun present
- Docker/Gradle: not on PATH; Gradle wrapper will be included in Android project.
- Git: available; repo initialized in project dir.

## Data Source Verification (initial)
- OVapi NL GTFS-RT VehiclePositions: `https://gtfs.ovapi.nl/nl/vehiclePositions.pb` -> HTTP 200, `application/octet-stream`-like protobuf, ~365KB (verified 2026-11-28).
- OVapi NL GTFS-RT TripUpdates: `https://gtfs.ovapi.nl/nl/tripUpdates.pb` -> HTTP 200 (verified).
- OVapi NL GTFS-RT Alerts: `https://gtfs.ovapi.nl/nl/alerts.pb` -> HTTP 200 (verified).
- OVapi NL GTFS Static: `https://gtfs.ovapi.nl/nl/gtfs-nl.zip` -> HTTP 200, `application/zip`, ~319MB (verified by HEAD; not downloaded in full during planning).
- De Lijn API endpoints from spec (`api.delijn.be/...`) returned 401/404 without credentials (verified 2026-11-28). De Lijn has developer portal at `https://data.delijn.be/`; GTFS static/realtime access requires registration/API key or specific open endpoints. Adapter will be implemented with configurable env/backend credentials; no secrets in app.
- God's Eye View repo (`bilawalsidhu/gods-eye-view`, MIT license) inspected for transit reference. Code license MIT; third-party data/assets have separate licenses. DDA Live Transit will be independent; only MIT-compatible code patterns reused with attribution.

## Architecture Decisions
- Android: Kotlin, Jetpack Compose, Material 3, MapLibre Native, OSM tiles, Gradle Kotlin DSL, Coroutines/StateFlow, Retrofit/OkHttp, protobuf-javalite, Room, WorkManager, Hilt, MVVM + Clean Architecture, minSdk 26.
- Transit Engine: provider-agnostic domain model + adapters (`OVapiProvider`, `DeLijnProvider`, generic GTFS-RT/Static providers). Dedup by vehicle/trip/source keys.
- Data strategy: direct OVapi fetch for NL realtime where possible; optional backend for caching, key protection, push notifications, aggregation. Backend: Node/TypeScript Fastify, WebSocket/SSE, SQLite/Postgres optional, Docker.
- Route 42 focus: filter by route_short_name/route_id/agency/geo bounds; do not show unrelated line 42 services.
- Position types: LIVE_GPS, ESTIMATED, SCHEDULED, STALE, UNAVAILABLE. Estimated never presented as live GPS.

## Phases

### Phase 1 - Foundation (in progress)
- [x] Inspect workspace/environment
- [x] Verify primary endpoints
- [ ] Create project structure, Gradle, modules
- [ ] Implement domain models, GTFS-RT protobuf parsing
- [ ] Implement OVapi provider + repository + caching
- [ ] Create MapLibre map screen with real vehicle markers
- [ ] Build debug APK

### Phase 2 - Line 42 / BE-NL integration
- [ ] Add GTFS static ingestion/indexing for route/stop/shape lookup
- [ ] Implement line 42 filter (Brugge-Breskens corridor, De Lijn/Connexxion)
- [ ] Add De Lijn adapter with configurable credentials/endpoints
- [ ] Combine NL/BE vehicles, dedupe, cross-border handling
- [ ] Vehicle detail panel, stops, routes

### Phase 3 - User features
- [ ] Follow mode, multi-follow, route/stop overlays
- [ ] Favorites, search, notifications/alarms
- [ ] History/timeline playback
- [ ] Offline cache behavior

### Phase 4 - Polish & performance
- [ ] 2D/3D/satellite/dark-light styles, clustering, interpolation
- [ ] i18n nl/en/fr/de
- [ ] Dashboard, feed status, data quality indicators
- [ ] Performance/battery/network optimizations

### Phase 5 - QA, build, release
- [ ] Unit/integration/UI tests
- [ ] Security checks, no secrets in repo/APK
- [ ] Compile debug APK, release APK/AAB if signing available
- [ ] Docs, checksums, FINAL_REPORT

## Risks / Constraints
- De Lijn realtime GPS may require API key or have limited public access; must be documented and handled gracefully.
- Full NL GTFS static is large (~319MB); app will use incremental/cached processing and selective extraction.
- Android emulator/device may not be available in this environment; instrumented tests may be limited.
- Public map tiles/satellite sources have licensing/rate limits; attribution required.
- No fictional data in production; simulated data only in tests/dev mode explicitly marked.

## Deliverables
- `DDA-Live-Transit/` project source
- `DEVELOPMENT_PLAN.md`, `TASKS.md`
- `releases/DDA-Live-Transit-v1.0.0-debug.apk` (+ checksums)
- Docs: README, DATA_SOURCES, SECURITY, PRIVACY, CHANGELOG, LICENSE, FINAL_REPORT
