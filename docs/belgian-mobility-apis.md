# Belgian Mobility Open-Data Portal — API-overzicht

> Gegenereerd: 2026-12-01  
> Bron: [Belgian Mobility Open-Data Portal (developer portal)](https://api-management-opendata-production.developer.azure-api.net/apis) (ingelogde sessie)  
> Publieke info: [data.belgianmobility.io](https://data.belgianmobility.io/en/data.html) / [Knowledge Base](https://data.belgianmobility.io/en/knowledge-base.html)

## Authenticatie & basis

| Item | Waarde |
|---|---|
| **Developer portal** | `https://api-management-opendata-production.developer.azure-api.net/` |
| **APIM base URL** | `https://api-management-opendata-production.azure-api.net/api/...` |
| **Publieke API base (knowledge base)** | `https://api.belgianmobility.io/api/...` |
| **Auth header** | `bmc-partner-key: <YOUR_API_KEY>` |
| **Key aanvragen** | Developer portal account + Standard product abonnement |
| **Anonieme limieten** | 100 requests/dag, 10 requests/minuut (verkennen; productie met key) |
| **Formats** | GTFS static: ZIP. GTFS-RT: protobuf/JSON afhankelijk endpoint (`?format=protobuf`/`json`). SIRI: XML default, `?format=json`. |

> Let op: de portal toont APIM-endpoints; de knowledge base noemt ook `api.belgianmobility.io`. Controleer in je subscription welke base URL/key-header actief is voor jouw product.

## Alle APIs (uit portal)

### STIB-MIVB — Datasets (realtime)

| API | Pad | Beschrijving |
|---|---|---|
| TravellersInformation | `/api/datasets/stibmivb/rt/TravellersInformation` | TravellersInformation dataset voor STIB-MIVB |
| VehiclePositions | `/api/datasets/stibmivb/rt/VehiclePositions` | VehiclePositions dataset voor STIB-MIVB |
| WaitingTimes | `/api/datasets/stibmivb/rt/WaitingTimes` | WaitingTimes dataset voor STIB-MIVB |

### STIB-MIVB — Datasets (static)

| API | Pad | Beschrijving |
|---|---|---|
| rail | `/api/datasets/stibmivb/static/rail` | Static datasets voor rail |
| roads | `/api/datasets/stibmivb/static/roads` | Beschrijving van het wegennet |
| shape-files | `/api/datasets/stibmivb/static/shape-files` | Static datasets voor shape-files |
| stopDetails | `/api/datasets/stibmivb/static/stopDetails` | stopDetails dataset voor STIB-MIVB |
| stopsByLine | `/api/datasets/stibmivb/static/stopsByLine` | stopsByLine dataset voor STIB-MIVB |

### De Lijn — GTFS

| API | Pad | Beschrijving |
|---|---|---|
| GTFS RT Alerts | `/api/gtfs/feed/delijn/rt/alert` | GTFS RT Alerts voor De Lijn |
| GTFS RT TripUpdates | `/api/gtfs/feed/delijn/rt/trip-update` | GTFS RT TripUpdates voor De Lijn |
| GTFS static | `/api/gtfs/feed/delijn/static` | GTFS static voor De Lijn |

### NMBS-SNCB — GTFS

| API | Pad | Beschrijving |
|---|---|---|
| GTFS RT Alerts | `/api/gtfs/feed/nmbssncb/rt/alert` | GTFS RT Alerts voor NMBS-SNCB |
| GTFS RT TripUpdates | `/api/gtfs/feed/nmbssncb/rt/trip-update` | GTFS RT TripUpdates voor NMBS-SNCB |
| GTFS static | `/api/gtfs/feed/nmbssncb/static` | GTFS static voor NMBS-SNCB |

### STIB-MIVB — GTFS

| API | Pad | Beschrijving |
|---|---|---|
| GTFS static | `/api/gtfs/feed/stibmivb/static` | GTFS static voor STIB-MIVB |

### TEC — GTFS

| API | Pad | Beschrijving |
|---|---|---|
| GTFS RT Alerts | `/api/gtfs/feed/tec/rt/alert` | GTFS RT Alerts voor TEC |
| GTFS RT TripUpdates | `/api/gtfs/feed/tec/rt/trip-update` | GTFS RT TripUpdates voor TEC |
| GTFS RT VehiclePositions | `/api/gtfs/feed/tec/rt/vehicle-position` | GTFS RT VehiclePositions voor TEC |
| GTFS static | `/api/gtfs/feed/tec/static` | GTFS static voor TEC |

### NeTEx EPIP static

| API | Pad | Beschrijving |
|---|---|---|
| De Lijn | `/api/netex/feed/delijn/static` | NeTEx EPIP static voor De Lijn |
| NMBS-SNCB | `/api/netex/feed/nmbssncb/static` | NeTEx EPIP static voor NMBS-SNCB |
| STIB-MIVB | `/api/netex/feed/stibmivb/static` | NeTEx EPIP static voor STIB-MIVB |
| TEC | `/api/netex/feed/tec/static` | NeTEx EPIP static voor TEC |

### SIRI

| API | Pad | Beschrijving |
|---|---|---|
| De Lijn EstimatedTimetable | `/api/siri/feed/delijn/estimated-timetable` | SIRI EstimatedTimetable voor De Lijn |
| De Lijn SituationExchange | `/api/siri/feed/delijn/situation-exchange` | SIRI SituationExchange voor De Lijn |
| NMBS-SNCB EstimatedTimetable | `/api/siri/feed/nmbssncb/estimated-timetable` | SIRI EstimatedTimetable voor NMBS-SNCB |
| NMBS-SNCB SituationExchange | `/api/siri/feed/nmbssncb/situation-exchange` | SIRI SituationExchange voor NMBS-SNCB |
| TEC EstimatedTimetable | `/api/siri/feed/tec/estimated-timetable` | SIRI EstimatedTimetable voor TEC |
| TEC SituationExchange | `/api/siri/feed/tec/situation-exchange` | SIRI SituationExchange voor TEC |
| TEC VehicleMonitoring | `/api/siri/feed/tec/vehicle-monitoring` | SIRI VehicleMonitoring voor TEC |

### Overig

| API | Pad | Beschrijving |
|---|---|---|
| API version | `/api/version` | Versie van de huidige API-code |

## NMBS-realtime detail (belangrijk voor DDA Live Transit)

Uit portal detail `GTFS RT TripUpdates for NMBS-SNCB`:

- **Endpoint:** `GET /api/gtfs/feed/nmbssncb/rt/trip-update/[?format][&unroll]`
- **format:** `json` of `protobuf`
- **unroll:** `true|false|on|off` (default true; `false` geeft kleinere response met alleen stops met realtime prediction)
- **Response 200:** `application/json` GTFS-RT-achtige structuur met `header`, `entity[].tripUpdate.trip`, `vehicle`, `stopTimeUpdate[]`, `timestamp`, `delay`.

**Observatie:** in het portaloverzicht staat NMBS realtime als Alerts + TripUpdates (2 feeds). Er is **geen** NMBS `vehicle-position` GTFS-RT feed zichtbaar, in tegenstelling tot TEC. Voor live treinposities op de kaart is dus een extra bron nodig of een afleiding uit trip updates + shapes (benadering, niet exacte voertuigpositie).

## Relevantie voor DDA Live Transit

| Behoefte | API | Opmerking |
|---|---|---|
| NMBS vertragingen/stop predictions | `/api/gtfs/feed/nmbssncb/rt/trip-update` | Backend ondersteunt al `NMBS_TRIP_UPDATES_URL` |
| NMBS service alerts | `/api/gtfs/feed/nmbssncb/rt/alert` | Backend ondersteunt al `NMBS_ALERTS_URL` |
| NMBS static GTFS | `/api/gtfs/feed/nmbssncb/static` | Al gedownload/geïntegreerd in repo |
| De Lijn realtime | `/api/gtfs/feed/delijn/rt/trip-update`, `/alert` | Kan via BMC of bestaande De Lijn key; huidige backend heeft De Lijn env |
| TEC vehicle positions | `/api/gtfs/feed/tec/rt/vehicle-position` | Interessant voor uitbreiding Wallonië |

## Veiligheid

- Plaats API keys alleen in `.env` op server / lokale env; **nooit** in APK, repo, of frontend bundle.
- Gebruik `bmc-partner-key` header server-side via backend proxy.
- Log geen volledige keys/tokens.

## Bevindingen site-check (ingelogde browser, 2026-12-01)

| Bevinding | Detail |
|---|---|
| **Subscription** | Standard subscription actief (DDA Live Transit, 2026-12-01). Key alleen in VPS `.env` gezet; niet in repo/APK/docs. |
| **Auth getest** | `bmc-partner-key` werkt op APIM gateway; `api.belgianmobility.io` gaf 401 in test. |
| **NMBS GTFS-RT** | Alleen **TripUpdates + ServiceAlerts** (2 feeds). **Geen VehiclePositions feed** voor NMBS. |
| **NMBS SIRI** | Alleen **EstimatedTimetable + SituationExchange** (2 feeds). Geen VehicleMonitoring. |
| **TEC** | Heeft wel GTFS-RT VehiclePositions en SIRI VehicleMonitoring. |
| **De Lijn** | GTFS-RT Alerts + TripUpdates; geen VehiclePositions in portaloverzicht. |
| **Discovery endpoints (knowledge base)** | GTFS static: `https://opendata-discovery-gtfs-static.api.production.belgianmobility.io/api/gtfs/feed/{operator}/static`; GTFS-RT: `.../api/gtfs-rt/{agencyId}/TripUpdates.pbf`, `ServiceAlerts.pbf`; SIRI: `https://api-management-discovery-production.azure-api.net/api/siri/feed/{agencyId}/...` |
| **APIM endpoints (developer portal)** | `/api/gtfs/feed/{operator}/rt/trip-update`, `/alert`, `/static`, SIRI en datasets onder `api-management-opendata-production.azure-api.net/api/...` |
| **Werkende NMBS config (getest 2026-12-01)** | `NMBS_TRIP_UPDATES_URL=https://api-management-opendata-production.azure-api.net/api/gtfs/feed/nmbssncb/rt/trip-update?format=protobuf`, `NMBS_ALERTS_URL=https://api-management-opendata-production.azure-api.net/api/gtfs/feed/nmbssncb/rt/alert?format=protobuf`, `NMBS_API_HEADER=bmc-partner-key`, `NMBS_API_KEY=<secret>`. `api.belgianmobility.io` gaf 401; APIM gateway gaf 200. |

## Volgende integratiestap

1. In developer portal: **Profile → Product/Standard subscription activeren** om een API key te krijgen.
2. Zet in VPS `.env`: `NMBS_TRIP_UPDATES_URL`, `NMBS_ALERTS_URL`, `NMBS_API_KEY`, `NMBS_API_HEADER=bmc-partner-key` (geen keys in repo/APK).
3. Backend herstarten; NMBS trip-updates/alerts kunnen dan live. **Live NMBS voertuigposities op de kaart** vereisen een andere bron of afleiding (NMBS levert geen GTFS-RT VehiclePositions).
