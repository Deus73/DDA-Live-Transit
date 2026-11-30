# Release Checklist

## Pre-release
- [ ] `:core:transit:test :app:lintDebug :app:assembleDebug :app:bundleRelease` green
- [ ] Physical device soak test (15-30 min): live map, line focus, stop timetable, GTFS sync, location, alarms
- [ ] Verify De Lijn backend URL configured and realtime data visible
- [ ] Verify OVapi/De Lijn static sync completes without OOM
- [ ] Check privacy: no secrets in APK/repo, location optional, no ads/tracking

## Store / Distribution
- [ ] Update versionCode/versionName in `android/app/build.gradle.kts`
- [ ] Sign release AAB with upload keystore
- [ ] Host privacy policy URL
- [ ] Prepare Play Console listing: title, short/long description, screenshots, feature graphic
- [ ] Upload AAB to internal testing track first
- [ ] Attach large APK/GTFS assets via GitHub Release or LFS if needed

## Post-release
- [ ] Smoke test installed release build
- [ ] Monitor crash/ANR reports
- [ ] Verify GTFS hosted URLs and backend health
