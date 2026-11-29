# GTFS Data - DDA Live Transit

Deze map bevat automatisch bijgewerkte regionale GTFS-subsets voor de app.

## Scope
- `ovapi-zeeland.gtfs.zip` - OVapi NL, gefilterd op busdiensten in Zeeland
- `delijn-wov-oov.gtfs.zip` - De Lijn, gefilterd op alle diensten in West- en Oost-Vlaanderen

## Updates
De data wordt automatisch bijgewerkt via GitHub Actions (`.github/workflows/update-gtfs-data.yml`).
Handmatig draaien kan ook met `python3 scripts/update-regional-gtfs.py`.

## Bron
- OVapi/NDOV GTFS: https://gtfs.ovapi.nl/nl/gtfs-nl.zip
- De Lijn GTFS: https://api.delijn.be/gtfs/static/v3/gtfs_transit.zip (API key vereist)

## Gebruik in app
De app downloadt eerst deze gehoste subsets en valt terug op de originele bronnen indien nodig.
