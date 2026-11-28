# Data Sources

## Verified (2026-11-28)

| Source | URL | Status | Content-Type/Notes | Auth | Usage |
|---|---:|---|---|---|---|
| OVapi NL VehiclePositions | https://gtfs.ovapi.nl/nl/vehiclePositions.pb | 200 | protobuf, ~365KB observed | none observed | Real-time NL vehicle positions |
| OVapi NL TripUpdates | https://gtfs.ovapi.nl/nl/tripUpdates.pb | 200 | protobuf | none observed | Trip updates/delays |
| OVapi NL Alerts | https://gtfs.ovapi.nl/nl/alerts.pb | 200 | protobuf | none observed | Service alerts |
| OVapi NL GTFS Static | https://gtfs.ovapi.nl/nl/gtfs-nl.zip | 200 | application/zip, ~319MB | none observed | Routes/stops/shapes/schedules |

## Investigated - requires configuration

| Source | URL/Portal | Status | Notes |
|---|---|---|---|
| De Lijn developer portal | https://data.delijn.be/ | reachable | Register app and request GTFS/Realtime access. |
| De Lijn GTFS static (spec URL) | https://api.delijn.be/gtfs/static/v3/gtfs_transit.zip | 401 observed | Requires API key/subscription. |
| De Lijn GTFS-RT vehicles (spec URL) | https://api.delijn.be/gtfs/v3/realtime/vehiclepositions.pb | 404 observed | Endpoint/product may differ; confirm in portal. |
| De Lijn KernOpenData | https://api.delijn.be/DLKernOpenData/api/v1/entiteiten | 401 observed | Requires API key. |

## Environment variables for De Lijn
```env
DELIJN_API_KEY=
DELIJN_VEHICLE_POSITIONS_URL=
DELIJN_TRIP_UPDATES_URL=
DELIJN_ALERTS_URL=
DELIJN_STATIC_GTFS_URL=
```

Do not place keys in APK, public repo, or frontend code. Backend stores secrets securely.

## Licensing / Attribution
- OpenStreetMap data © OpenStreetMap contributors (ODbL).
- MapLibre Native - BSD/MIT-style license per project; see dependency licenses.
- OVapi / NDOV data: check current NDOV/OVapi terms before production deployment.
- De Lijn data: subject to De Lijn API/data terms; obtain credentials through official portal.
- God's Eye View (https://github.com/bilawalsidhu/gods-eye-view, MIT) was inspected as reference; no code copied directly into Android app. If code is reused later, retain MIT attribution.

## Data quality notes
- Live GPS positions are shown only when feed provides position/timestamp indicating live data.
- Estimated/scheduled/stale states must be labeled clearly.
- Line 42 filtering must avoid false positives from other operators/regions using the same line number.
