# Installatie & Compilatie

## Vereisten
- Java JDK 21
- Android SDK (platforms 35, build-tools 35+)
- Android SDK platform-tools (adb)
- Node.js 22+ (backend)
- Docker optioneel (backend)

## Android build
```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=$HOME/Android/Sdk
cd android
./gradlew assembleDebug
```

APK: `android/app/build/outputs/apk/debug/app-debug.apk`
Kopieer naar `releases/DDA-Live-Transit-v1.0.0-debug.apk`.

## Tests/lint
```bash
cd android
./gradlew test lint
```

## Backend
```bash
cd backend
cp ../.env.example .env
# Vul De Lijn variabelen in indien beschikbaar
npm install
npm run dev
```

## Docker backend
```bash
cp .env.example .env
docker compose up --build
```

## De Lijn API key
1. Ga naar https://data.delijn.be/
2. Registreer een applicatie.
3. Vraag toegang tot GTFS Static/Realtime producten.
4. Plaats sleutel/URL's in `.env` (alleen backend/server), nooit in APK/repo.

## Bekende beperkingen
- De Lijn realtime endpoints vereisen API-toegang; zonder key worden alleen OVapi-NL gegevens getoond.
- Volledige GTFS static indexering voor alle haltes/routes is nog niet geoptimaliseerd voor 319MB feed.
- Notificaties/historie zijn architecturaal voorbereid maar niet volledig afgebouwd in deze fase.
