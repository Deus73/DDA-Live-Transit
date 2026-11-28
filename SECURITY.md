# Security

## Principles
- No hardcoded secrets in APK or repository.
- De Lijn/API keys are configured via backend environment variables only.
- HTTPS used for external feeds and backend communication.
- Android permissions limited to internet/network/location/notifications as needed.
- Location permission is optional; app remains usable without it.

## Reporting
Report security issues privately to the project maintainer before public disclosure.

## Checks
- Dependency scanning: `./gradlew :app:dependencies` and npm audit in backend.
- Secrets scan: review `.env.example` and ensure no `.env`/keys committed.
- Network: certificate validation via OkHttp/Retrofit defaults.
