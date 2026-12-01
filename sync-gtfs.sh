#!/usr/bin/env bash
set -euo pipefail
BASE=/opt/dda-transit/data/gtfs
LOG=/opt/dda-transit/data/gtfs/sync.log
UA="DDA-Live-Transit/1.0 (+https://transit.dda.network; contact: info@digitaldopeadvisors.com)"
mkdir -p "$BASE/govi" "$BASE/nl" "$BASE/nmbs" "$BASE/delijn" "$BASE/tec" "$BASE/stib" "$BASE/rt"
ts(){ date -u +"%Y-%m-%dT%H:%M:%SZ"; }
echo "$(ts) start" >> "$LOG"

fetch_if_new() {
  local url="$1" dest="$2" label="$3" max="${4:-300}"
  local tmp="$dest.tmp"
  curl -fsS -m "$max" -A "$UA" --compressed -z "$dest" -o "$tmp" "$url" || true
  if [ -s "$tmp" ]; then mv "$tmp" "$dest"; echo "$(ts) updated $label" >> "$LOG"; else rm -f "$tmp"; echo "$(ts) $label unchanged/missing" >> "$LOG"; fi
}

# GOVI daily
latest=$(curl -fsS -m 30 -A "$UA" --compressed http://gtfs.ovapi.nl/govi/ | grep -oE "gtfs-kv7-[0-9]{8}\.zip" | sort -u | tail -1 || true)
if [ -n "$latest" ]; then
  if [ ! -f "$BASE/govi/$latest" ]; then
    tmp="$BASE/govi/.tmp.$latest"
    curl -fsS -m 300 -A "$UA" --compressed -o "$tmp" "http://gtfs.ovapi.nl/govi/$latest" && mv "$tmp" "$BASE/govi/$latest"
    ln -sfn "$latest" "$BASE/govi/latest.zip"
    echo "$(ts) downloaded govi $latest" >> "$LOG"
  else
    ln -sfn "$latest" "$BASE/govi/latest.zip"
    echo "$(ts) govi up-to-date $latest" >> "$LOG"
  fi
  ls -1t "$BASE/govi"/gtfs-kv7-*.zip 2>/dev/null | tail -n +8 | xargs -r rm -f
fi

# NL static
fetch_if_new "http://gtfs.ovapi.nl/nl/gtfs-nl.zip" "$BASE/nl/gtfs-nl.zip" "nl" 900

# NMBS/SNCB static (Belgian Mobility)
fetch_if_new "https://api-management-discovery-production.azure-api.net/api/gtfs/feed/nmbssncb/static" "$BASE/nmbs/nmbs-sncb.gtfs.zip" "nmbs" 300

# De Lijn static (Belgian Mobility discovery) - daily
fetch_if_new "https://api-management-discovery-production.azure-api.net/api/gtfs/feed/delijn/static" "$BASE/delijn/delijn.gtfs.zip" "delijn" 900
cp -f "$BASE/delijn/delijn.gtfs.zip" "$BASE/delijn-wov-oov.gtfs.zip" 2>/dev/null || true

# TEC static
fetch_if_new "https://api-management-discovery-production.azure-api.net/api/gtfs/feed/tec/static" "$BASE/tec/tec.gtfs.zip" "tec" 900

# STIB static
fetch_if_new "https://api-management-discovery-production.azure-api.net/api/gtfs/feed/stibmivb/static" "$BASE/stib/stib.gtfs.zip" "stib" 600

# NL realtime snapshots
for f in vehiclePositions.pb tripUpdates.pb trainUpdates.pb alerts.pb; do
  tmp="$BASE/nl/.tmp.$f"
  curl -fsS -m 60 -A "$UA" --compressed -o "$tmp" "http://gtfs.ovapi.nl/nl/$f" && mv "$tmp" "$BASE/nl/$f" || rm -f "$tmp"
done

# Belgian Mobility GTFS-RT snapshots
for spec in "tec/trip-update $BASE/rt/tec-trip-updates.pb" "tec/alert $BASE/rt/tec-alerts.pb" "tec/vehicle-position $BASE/rt/tec-vehicle-positions.pb" "delijn/trip-update $BASE/rt/delijn-trip-updates.pb" "delijn/alert $BASE/rt/delijn-alerts.pb" "nmbssncb/trip-update $BASE/rt/nmbs-trip-updates.pb" "nmbssncb/alert $BASE/rt/nmbs-alerts.pb"; do
  path=$(echo "$spec" | awk '{print $1}'); dest=$(echo "$spec" | awk '{print $2}')
  tmp="$dest.tmp"
  curl -fsS -m 60 -A "$UA" --compressed -o "$tmp" "https://api-management-discovery-production.azure-api.net/api/gtfs/feed/$path" && mv "$tmp" "$dest" || rm -f "$tmp"
done

echo "$(ts) done" >> "$LOG"
