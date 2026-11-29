#!/usr/bin/env python3
import csv, io, os, sys, zipfile, urllib.request, tempfile, shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "gtfs-data"
OUT.mkdir(exist_ok=True)

ZEELAND = (51.20, 51.85, 3.30, 4.30)
WEST_VL = (50.70, 51.40, 2.50, 3.60)
OOST_VL = (50.72, 51.40, 3.30, 4.35)

def in_box(lat, lon, box):
    return box[0] <= lat <= box[1] and box[2] <= lon <= box[3]

def in_region(source, lat, lon):
    if source == 'ovapi':
        return in_box(lat, lon, ZEELAND)
    if source == 'delijn':
        return in_box(lat, lon, WEST_VL) or in_box(lat, lon, OOST_VL)
    return in_box(lat, lon, ZEELAND) or in_box(lat, lon, WEST_VL) or in_box(lat, lon, OOST_VL)

def download(url, dest, headers=None):
    req = urllib.request.Request(url, headers=headers or {"User-Agent": "DDA-Live-Transit-GTFS-Updater/1.0"})
    with urllib.request.urlopen(req, timeout=300) as resp, open(dest, 'wb') as f:
        shutil.copyfileobj(resp, f, length=1024*1024)

def read_csv(z, name):
    entry = next((e for e in z.namelist() if e.split('/')[-1].lower() == name.lower()), None)
    if not entry: return [], []
    with z.open(entry) as f:
        reader = csv.DictReader(io.TextIOWrapper(f, encoding='utf-8-sig', newline=''))
        return reader.fieldnames or [], list(reader)

def write_csv(zout, name, fieldnames, rows):
    buf = io.StringIO()
    writer = csv.DictWriter(buf, fieldnames=fieldnames, extrasaction='ignore', lineterminator='\n')
    writer.writeheader()
    for r in rows:
        writer.writerow(r)
    zout.writestr(name, buf.getvalue())

def filter_gtfs(source, zip_path, out_path):
    with zipfile.ZipFile(zip_path) as z:
        r_fields, routes = read_csv(z, 'routes.txt')
        s_fields, stops = read_csv(z, 'stops.txt')
        t_fields, trips = read_csv(z, 'trips.txt')
        st_fields, stop_times = read_csv(z, 'stop_times.txt')
        sh_fields, shapes = read_csv(z, 'shapes.txt')
        c_fields, calendar = read_csv(z, 'calendar.txt')
        cd_fields, calendar_dates = read_csv(z, 'calendar_dates.txt')

        region_stops = []
        region_stop_ids = set()
        for s in stops:
            try:
                lat = float(s.get('stop_lat') or '')
                lon = float(s.get('stop_lon') or '')
            except ValueError:
                continue
            if in_region(source, lat, lon):
                region_stops.append(s)
                region_stop_ids.add(s.get('stop_id',''))
        if not region_stop_ids:
            raise RuntimeError(f'No stops in region for {source}')

        # route type filter: Zeeland = bus/services; BE = all services
        allowed_route_ids = set()
        for r in routes:
            rid = r.get('route_id','')
            if not rid: continue
            if source == 'ovapi':
                try: rt = int(r.get('route_type') or '3')
                except ValueError: rt = 3
                if rt == 3 or 700 <= rt <= 799 or rt == 11:
                    allowed_route_ids.add(rid)
            else:
                allowed_route_ids.add(rid)

        trips = [t for t in trips if t.get('route_id') in allowed_route_ids]
        trip_ids = {t.get('trip_id') for t in trips if t.get('trip_id')}

        # stop_times that touch region stops
        filtered_stop_times = []
        trip_ids_in_region = set()
        for st in stop_times:
            sid = st.get('stop_id','')
            tid = st.get('trip_id','')
            if tid in trip_ids and sid in region_stop_ids:
                filtered_stop_times.append(st)
                trip_ids_in_region.add(tid)

        trips = [t for t in trips if t.get('trip_id') in trip_ids_in_region]
        route_ids = {t.get('route_id') for t in trips if t.get('route_id')}
        shape_ids = {t.get('shape_id') for t in trips if t.get('shape_id')}
        service_ids = {t.get('service_id') for t in trips if t.get('service_id')}

        routes = [r for r in routes if r.get('route_id') in route_ids]
        used_stop_ids = {st.get('stop_id') for st in filtered_stop_times if st.get('stop_id')}
        stops = [s for s in stops if s.get('stop_id') in used_stop_ids]
        shapes = [s for s in shapes if s.get('shape_id') in shape_ids]
        calendar = [c for c in calendar if c.get('service_id') in service_ids]
        calendar_dates = [c for c in calendar_dates if c.get('service_id') in service_ids]

        with zipfile.ZipFile(out_path, 'w', compression=zipfile.ZIP_DEFLATED) as zout:
            if r_fields: write_csv(zout, 'routes.txt', r_fields, routes)
            if s_fields: write_csv(zout, 'stops.txt', s_fields, stops)
            if t_fields: write_csv(zout, 'trips.txt', t_fields, trips)
            if st_fields: write_csv(zout, 'stop_times.txt', st_fields, filtered_stop_times)
            if sh_fields: write_csv(zout, 'shapes.txt', sh_fields, shapes)
            if c_fields and calendar: write_csv(zout, 'calendar.txt', c_fields, calendar)
            if cd_fields and calendar_dates: write_csv(zout, 'calendar_dates.txt', cd_fields, calendar_dates)

        print(f'{source}: routes={len(routes)} stops={len(stops)} trips={len(trips)} stop_times={len(filtered_stop_times)} shapes={len(shapes)} -> {out_path}')

def main():
    with tempfile.TemporaryDirectory() as td:
        td = Path(td)
        ovapi_zip = td / 'gtfs-nl.zip'
        delijn_zip = td / 'delijn.zip'
        print('Downloading OVapi GTFS...')
        download('https://gtfs.ovapi.nl/nl/gtfs-nl.zip', ovapi_zip)
        print('Filtering OVapi Zeeland...')
        filter_gtfs('ovapi', ovapi_zip, OUT / 'ovapi-zeeland.gtfs.zip')

        delijn_key = os.environ.get('DELIJN_API_KEY', '').strip()
        delijn_url = os.environ.get('DELIJN_GTFS_STATIC_URL', 'https://api.delijn.be/gtfs/static/v3/gtfs_transit.zip').strip()
        headers = {"User-Agent": "DDA-Live-Transit-GTFS-Updater/1.0"}
        if delijn_key:
            headers['Ocp-Apim-Subscription-Key'] = delijn_key
        print('Downloading De Lijn GTFS...')
        try:
            download(delijn_url, delijn_zip, headers=headers)
            print('Filtering De Lijn West/Oost-Vlaanderen...')
            filter_gtfs('delijn', delijn_zip, OUT / 'delijn-wov-oov.gtfs.zip')
        except Exception as e:
            print(f'De Lijn update skipped/failed: {e}', file=sys.stderr)
            if not (OUT / 'delijn-wov-oov.gtfs.zip').exists():
                raise

if __name__ == '__main__':
    main()
