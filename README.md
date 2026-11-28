# DDA Live Transit

DDA Live Transit is an Android application for real-time public transport visualization, starting with line 42 (Brugge - Breskens) and designed to scale to NL/BE/EU transit.

## Current status
- Android project scaffolded (Kotlin, Jetpack Compose, Material 3, MapLibre, Hilt, Retrofit/OkHttp, Room deps, MVVM/Clean-ready modules).
- Real OVapi GTFS-Realtime vehicle positions integrated in live map.
- Line filter defaults to 42; can toggle to all vehicles.
- Backend skeleton included (Node.js/TypeScript/Fastify).

## Build Android
```bash
cd android
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew assembleDebug
```
APK output: `android/app/build/outputs/apk/debug/app-debug.apk` (copy to `releases/`).

## Tests
```bash
cd android
./gradlew test lint
```

## Backend
```bash
cd backend
cp ../.env.example .env
npm install
npm run dev
```

## Data sources
See `DATA_SOURCES.md`. OVapi endpoints verified 2026-11-28. De Lijn requires API key/configuration via https://data.delijn.be/.

## Security/Privacy
See `SECURITY.md` and `PRIVACY.md`. No secrets in APK/repo. Location optional.

## License
MIT for project code; third-party data/licenses documented in `DATA_SOURCES.md`.
