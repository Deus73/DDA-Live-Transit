#!/usr/bin/env python3
"""Memory-safe regional GTFS updater for OVapi (Zeeland) and De Lijn (West/Oost-Vlaanderen).

- Streams CSV rows directly from ZIP entries (no full-table loads).
- Uses temporary SQLite for heavy joins/filtering.
- Prevents concurrent runs with an exclusive lock.
- Reports progress and current/max RSS.
- Writes to temp file and atomically replaces output after validation.
"""

from __future__ import annotations

import argparse
import csv
import errno
import fcntl
import io
import os
import resource
import shutil
import sqlite3
import sys
import tempfile
import time
import urllib.request
import zipfile
from contextlib import contextmanager
from pathlib import Path
from typing import Dict, Iterable, Iterator, List, Optional, Sequence, Set, Tuple

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_OUT = ROOT / "gtfs-data"
ZEELAND = (51.20, 51.85, 3.30, 4.30)
WEST_VL = (50.70, 51.40, 2.50, 3.60)
OOST_VL = (50.72, 51.40, 3.30, 4.35)
BUS_ROUTE_TYPES = {3, 11, *range(700, 800)}
DEFAULT_PROGRESS_EVERY = 250_000
BATCH_SIZE = 5_000


class ScriptError(RuntimeError):
    pass


def now_s(start: float) -> float:
    return time.monotonic() - start


def current_rss_mib() -> float:
    try:
        with open("/proc/self/status", "r", encoding="utf-8") as fh:
            for line in fh:
                if line.startswith("VmRSS:"):
                    return float(line.split()[1]) / 1024.0
    except Exception:
        pass
    return resource.getrusage(resource.RUSAGE_SELF).ru_maxrss / 1024.0


def max_rss_mib() -> float:
    return resource.getrusage(resource.RUSAGE_SELF).ru_maxrss / 1024.0


def log(start: float, msg: str) -> None:
    print(f"[gtfs-update +{now_s(start):7.1f}s rss={current_rss_mib():7.1f}MiB max={max_rss_mib():7.1f}MiB] {msg}", flush=True)


def in_box(lat: float, lon: float, box: Sequence[float]) -> bool:
    return box[0] <= lat <= box[1] and box[2] <= lon <= box[3]


def in_region(source: str, lat: float, lon: float) -> bool:
    if source == "ovapi":
        return in_box(lat, lon, ZEELAND)
    if source == "delijn":
        return in_box(lat, lon, WEST_VL) or in_box(lat, lon, OOST_VL)
    return in_box(lat, lon, ZEELAND) or in_box(lat, lon, WEST_VL) or in_box(lat, lon, OOST_VL)


def allow_route(source: str, route_type_raw: str) -> bool:
    if source != "ovapi":
        return True
    try:
        rt = int(route_type_raw or "3")
    except Exception:
        rt = 3
    return rt in BUS_ROUTE_TYPES


@contextmanager
def exclusive_lock(lock_path: Path) -> Iterator[None]:
    lock_path.parent.mkdir(parents=True, exist_ok=True)
    with lock_path.open("a+", encoding="utf-8") as fh:
        try:
            fcntl.flock(fh.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError as exc:
            raise ScriptError(f"Another instance is already running (lock: {lock_path})") from exc
        fh.seek(0)
        fh.truncate()
        fh.write(f"pid={os.getpid()}\n")
        fh.flush()
        try:
            yield
        finally:
            try:
                fcntl.flock(fh.fileno(), fcntl.LOCK_UN)
            except OSError:
                pass


def download(url: str, dest: Path, headers: Optional[Dict[str, str]] = None) -> None:
    req = urllib.request.Request(url, headers=headers or {"User-Agent": "DDA-Live-Transit-GTFS-Updater/1.0"})
    with urllib.request.urlopen(req, timeout=300) as resp, dest.open("wb") as f:
        shutil.copyfileobj(resp, f, length=1024 * 1024)


def find_entry(z: zipfile.ZipFile, name: str) -> Optional[str]:
    wanted = name.lower()
    for entry in z.namelist():
        if entry.rsplit("/", 1)[-1].lower() == wanted:
            return entry
    return None


def iter_csv_rows(z: zipfile.ZipFile, name: str) -> Tuple[List[str], Iterator[Dict[str, str]]]:
    entry = find_entry(z, name)
    if not entry:
        return [], iter(())
    raw = z.open(entry, "r")
    text = io.TextIOWrapper(raw, encoding="utf-8-sig", newline="")
    reader = csv.DictReader(text)
    fieldnames = list(reader.fieldnames or [])

    def _gen() -> Iterator[Dict[str, str]]:
        try:
            for row in reader:
                yield row
        finally:
            try:
                text.close()
            except Exception:
                pass
            try:
                raw.close()
            except Exception:
                pass

    return fieldnames, _gen()


def normalize_columns(fieldnames: Sequence[str]) -> List[str]:
    cols: List[str] = []
    seen: Set[str] = set()
    for f in fieldnames:
        c = str(f).strip()
        if not c or c in seen:
            continue
        seen.add(c)
        cols.append(c)
    return cols


def connect_db(db_path: Path) -> sqlite3.Connection:
    conn = sqlite3.connect(str(db_path))
    conn.execute("PRAGMA journal_mode=OFF")
    conn.execute("PRAGMA synchronous=OFF")
    conn.execute("PRAGMA temp_store=FILE")
    conn.execute("PRAGMA cache_size=-20000")
    return conn


def create_text_table(conn: sqlite3.Connection, table: str, fieldnames: Sequence[str]) -> List[str]:
    cols = normalize_columns(fieldnames)
    if not cols:
        raise ScriptError(f"{table}: no columns found")
    cols_sql = ", ".join(f'"{c}" TEXT' for c in cols)
    conn.execute(f'CREATE TABLE "{table}" ({cols_sql})')
    return cols


def insert_filtered_rows(conn: sqlite3.Connection, table: str, cols: Sequence[str], rows: Iterable[Dict[str, str]], *, start: float, stage: str, progress_every: int, row_filter=None) -> Tuple[int, int]:
    placeholders = ", ".join(["?"] * len(cols))
    col_sql = ", ".join(f'"{c}"' for c in cols)
    sql = f'INSERT INTO "{table}" ({col_sql}) VALUES ({placeholders})'
    cur = conn.cursor()
    batch: List[Tuple[str, ...]] = []
    seen = inserted = 0
    for row in rows:
        seen += 1
        if row_filter is not None and not row_filter(row):
            if progress_every and seen % progress_every == 0:
                log(start, f"{stage}: seen={seen:,} inserted={inserted:,}")
            continue
        batch.append(tuple(row.get(c, "") for c in cols))
        if len(batch) >= BATCH_SIZE:
            cur.executemany(sql, batch)
            conn.commit()
            inserted += len(batch)
            batch.clear()
        if progress_every and seen % progress_every == 0:
            log(start, f"{stage}: seen={seen:,} inserted={inserted:,}")
    if batch:
        cur.executemany(sql, batch)
        conn.commit()
        inserted += len(batch)
    log(start, f"{stage}: seen={seen:,} inserted={inserted:,} done")
    return seen, inserted


def stream_write_csv(zout: zipfile.ZipFile, name: str, fieldnames: Sequence[str], rows: Iterable[Dict[str, str]]) -> int:
    cols = normalize_columns(fieldnames)
    with tempfile.NamedTemporaryFile("w+", encoding="utf-8", newline="", delete=False) as tmp:
        tmp_path = Path(tmp.name)
        try:
            writer = csv.DictWriter(tmp, fieldnames=cols, extrasaction="ignore", lineterminator="\n")
            writer.writeheader()
            count = 0
            for row in rows:
                writer.writerow(row)
                count += 1
            tmp.flush()
            os.fsync(tmp.fileno())
        except Exception:
            try:
                tmp.close()
            finally:
                tmp_path.unlink(missing_ok=True)
            raise
    try:
        zout.write(tmp_path, arcname=name)
    finally:
        tmp_path.unlink(missing_ok=True)
    return count


def stream_write_csv_from_db(zout: zipfile.ZipFile, name: str, fieldnames: Sequence[str], conn: sqlite3.Connection, query: str) -> int:
    cols = normalize_columns(fieldnames)
    cur = conn.cursor()
    cur.execute(query)
    db_cols = [d[0] for d in cur.description]

    def _rows() -> Iterator[Dict[str, str]]:
        while True:
            batch = cur.fetchmany(10_000)
            if not batch:
                break
            for rec in batch:
                yield {db_cols[i]: ("" if rec[i] is None else str(rec[i])) for i in range(len(db_cols))}

    return stream_write_csv(zout, name, cols, _rows())


def load_small_table_rows(z: zipfile.ZipFile, name: str, *, start: float) -> Tuple[List[str], List[Dict[str, str]]]:
    fields, rows = iter_csv_rows(z, name)
    if not fields:
        log(start, f"load {name}: missing/empty")
        return [], []
    data = list(rows)
    log(start, f"load {name}: rows={len(data):,}")
    return fields, data


def load_region_stops(z: zipfile.ZipFile, *, source: str, start: float) -> Tuple[List[str], List[Dict[str, str]], Set[str]]:
    fields, rows = iter_csv_rows(z, "stops.txt")
    if not fields:
        raise ScriptError("stops.txt missing or empty")
    region_rows: List[Dict[str, str]] = []
    region_ids: Set[str] = set()
    seen = 0
    for row in rows:
        seen += 1
        sid = row.get("stop_id", "")
        if not sid:
            continue
        try:
            lat = float(row.get("stop_lat") or "")
            lon = float(row.get("stop_lon") or "")
        except Exception:
            continue
        if in_region(source, lat, lon):
            region_ids.add(sid)
            region_rows.append(row)
        if seen % DEFAULT_PROGRESS_EVERY == 0:
            log(start, f"stops scan: seen={seen:,} region={len(region_ids):,}")
    log(start, f"stops scan: seen={seen:,} region={len(region_ids):,} done")
    return fields, region_rows, region_ids


def validate_output(out_path: Path, *, start: float) -> Dict[str, int]:
    if not out_path.exists() or out_path.stat().st_size <= 0:
        raise ScriptError(f"output missing or empty: {out_path}")
    counts: Dict[str, int] = {}
    with zipfile.ZipFile(out_path) as z:
        names = {n.rsplit("/", 1)[-1].lower() for n in z.namelist()}
        required = ["routes.txt", "stops.txt", "trips.txt", "stop_times.txt"]
        missing = [n for n in required if n not in names]
        if missing:
            raise ScriptError(f"output missing required GTFS files: {missing}")
        for name in sorted(names):
            if not name.endswith(".txt"):
                continue
            entry = find_entry(z, name)
            if not entry:
                continue
            with z.open(entry, "r") as raw:
                reader = csv.reader(io.TextIOWrapper(raw, encoding="utf-8-sig", newline=""))
                header = next(reader, None)
                if not header:
                    raise ScriptError(f"{name}: missing header")
            c = 0
            with z.open(entry, "r") as raw:
                dr = csv.DictReader(io.TextIOWrapper(raw, encoding="utf-8-sig", newline=""))
                for _ in dr:
                    c += 1
            counts[name] = c
        for req in required:
            if counts.get(req, 0) <= 0:
                raise ScriptError(f"{req}: output is empty")

        # Referential integrity
        route_ids = {r.get("route_id", "") for r in iter_csv_rows(z, "routes.txt")[1] if r.get("route_id")}
        stop_ids = {r.get("stop_id", "") for r in iter_csv_rows(z, "stops.txt")[1] if r.get("stop_id")}
        trip_ids: Set[str] = set()
        shape_ids: Set[str] = set()
        for row in iter_csv_rows(z, "trips.txt")[1]:
            tid = row.get("trip_id", "")
            rid = row.get("route_id", "")
            sh = row.get("shape_id", "")
            if tid:
                trip_ids.add(tid)
            if rid and rid not in route_ids:
                raise ScriptError(f"trips.txt references missing route_id: {rid}")
            if sh:
                shape_ids.add(sh)
        if "shapes.txt" in names and shape_ids:
            present = {r.get("shape_id", "") for r in iter_csv_rows(z, "shapes.txt")[1] if r.get("shape_id")}
            miss = shape_ids - present
            if miss:
                raise ScriptError(f"trips.txt references missing shape_id: {next(iter(miss))}")
        for row in iter_csv_rows(z, "stop_times.txt")[1]:
            tid = row.get("trip_id", "")
            sid = row.get("stop_id", "")
            if tid and tid not in trip_ids:
                raise ScriptError(f"stop_times.txt references missing trip_id: {tid}")
            if sid and sid not in stop_ids:
                raise ScriptError(f"stop_times.txt references missing stop_id: {sid}")
        if "transfers.txt" in names:
            for row in iter_csv_rows(z, "transfers.txt")[1]:
                fs = row.get("from_stop_id", "")
                ts = row.get("to_stop_id", "")
                if fs and fs not in stop_ids:
                    raise ScriptError(f"transfers.txt references missing from_stop_id: {fs}")
                if ts and ts not in stop_ids:
                    raise ScriptError(f"transfers.txt references missing to_stop_id: {ts}")
    log(start, f"validation ok {' '.join(f'{k}={v}' for k,v in sorted(counts.items()))}")
    return counts


def atomic_replace(tmp_out: Path, out: Path) -> None:
    out.parent.mkdir(parents=True, exist_ok=True)
    try:
        os.replace(str(tmp_out), str(out))
    except OSError as exc:
        if exc.errno != errno.EXDEV:
            raise
        dest_tmp = out.with_name(out.name + ".tmp-copy")
        try:
            with tmp_out.open("rb") as src_fh, dest_tmp.open("wb") as dst_fh:
                shutil.copyfileobj(src_fh, dst_fh, length=1024 * 1024)
                dst_fh.flush()
                os.fsync(dst_fh.fileno())
            os.replace(str(dest_tmp), str(out))
        finally:
            try:
                if dest_tmp.exists():
                    dest_tmp.unlink()
            except Exception:
                pass


def filter_gtfs(source: str, zip_path: Path, out_path: Path, *, progress_every: int, temp_root: Optional[Path], start: float) -> Dict[str, int]:
    log(start, f"filter {source} src={zip_path} -> {out_path}")
    with tempfile.TemporaryDirectory(prefix=f"gtfs-{source}-", dir=str(temp_root) if temp_root else None) as td:
        td_path = Path(td)
        db_path = td_path / "work.sqlite"
        tmp_out = td_path / out_path.name
        conn = connect_db(db_path)
        try:
            with zipfile.ZipFile(zip_path) as z:
                for req in ["routes.txt", "stops.txt", "trips.txt", "stop_times.txt"]:
                    if not find_entry(z, req):
                        raise ScriptError(f"{source}: required GTFS file missing: {req}")

                stops_fields, region_stop_rows, region_stop_ids = load_region_stops(z, source=source, start=start)
                if not region_stop_ids:
                    raise ScriptError(f"No stops in region for {source}")

                routes_fields, routes_rows = load_small_table_rows(z, "routes.txt", start=start)
                allowed_route_ids: Set[str] = set()
                for r in routes_rows:
                    rid = r.get("route_id", "")
                    if not rid:
                        continue
                    if allow_route(source, r.get("route_type", "3")):
                        allowed_route_ids.add(rid)
                log(start, f"{source} allowed routes={len(allowed_route_ids):,}")

                trips_fields, trips_iter = iter_csv_rows(z, "trips.txt")
                trip_cols = create_text_table(conn, "trips", trips_fields)
                insert_filtered_rows(conn, "trips", trip_cols, trips_iter, start=start, stage=f"{source}:trips", progress_every=progress_every, row_filter=lambda row: row.get("route_id", "") in allowed_route_ids)
                conn.execute('CREATE INDEX idx_trips_trip_id ON trips("trip_id")')
                conn.execute('CREATE INDEX idx_trips_route_id ON trips("route_id")')
                conn.execute('CREATE INDEX idx_trips_shape_id ON trips("shape_id")')
                conn.execute('CREATE INDEX idx_trips_service_id ON trips("service_id")')
                conn.commit()

                st_fields, st_iter = iter_csv_rows(z, "stop_times.txt")
                st_cols = create_text_table(conn, "stop_times", st_fields)
                insert_filtered_rows(conn, "stop_times", st_cols, st_iter, start=start, stage=f"{source}:stop_times(candidate)", progress_every=progress_every, row_filter=lambda row: row.get("stop_id", "") in region_stop_ids)
                conn.execute('CREATE INDEX idx_st_trip_id ON stop_times("trip_id")')
                conn.execute('CREATE INDEX idx_st_stop_id ON stop_times("stop_id")')
                conn.commit()
                conn.execute('DELETE FROM stop_times WHERE "trip_id" NOT IN (SELECT "trip_id" FROM trips)')
                conn.commit()
                conn.execute('CREATE TEMP TABLE region_trip_ids AS SELECT DISTINCT "trip_id" FROM stop_times')
                conn.execute('CREATE INDEX idx_region_trip_ids ON region_trip_ids("trip_id")')
                conn.execute('DELETE FROM trips WHERE "trip_id" NOT IN (SELECT "trip_id" FROM region_trip_ids)')
                conn.commit()

                route_ids = {r[0] for r in conn.execute('SELECT DISTINCT "route_id" FROM trips WHERE "route_id" IS NOT NULL AND "route_id" != ""')}
                shape_ids = {r[0] for r in conn.execute('SELECT DISTINCT "shape_id" FROM trips WHERE "shape_id" IS NOT NULL AND "shape_id" != ""')}
                service_ids = {r[0] for r in conn.execute('SELECT DISTINCT "service_id" FROM trips WHERE "service_id" IS NOT NULL AND "service_id" != ""')}
                used_stop_ids = {r[0] for r in conn.execute('SELECT DISTINCT "stop_id" FROM stop_times WHERE "stop_id" IS NOT NULL AND "stop_id" != ""')}

                stops_by_id = {s.get("stop_id", ""): s for s in region_stop_rows if s.get("stop_id")}
                expanded_stop_ids = set(used_stop_ids)
                changed = True
                while changed:
                    changed = False
                    for sid in list(expanded_stop_ids):
                        parent = (stops_by_id.get(sid) or {}).get("parent_station", "")
                        if parent and parent in stops_by_id and parent not in expanded_stop_ids:
                            expanded_stop_ids.add(parent)
                            changed = True
                stops_out = [stops_by_id[sid] for sid in expanded_stop_ids if sid in stops_by_id]
                stops_out.sort(key=lambda r: r.get("stop_id", ""))
                routes_out = [r for r in routes_rows if r.get("route_id", "") in route_ids]
                routes_out.sort(key=lambda r: r.get("route_id", ""))

                calendar_fields, calendar_rows = load_small_table_rows(z, "calendar.txt", start=start)
                agency_fields, agency_rows = load_small_table_rows(z, "agency.txt", start=start)
                feed_info_fields, feed_info_rows = load_small_table_rows(z, "feed_info.txt", start=start)
                calendar_out = [r for r in calendar_rows if r.get("service_id", "") in service_ids]

                calendar_dates_fields, calendar_dates_iter = iter_csv_rows(z, "calendar_dates.txt")
                calendar_dates_cols: List[str] = []
                if calendar_dates_fields:
                    calendar_dates_cols = create_text_table(conn, "calendar_dates", calendar_dates_fields)
                    insert_filtered_rows(conn, "calendar_dates", calendar_dates_cols, calendar_dates_iter, start=start, stage=f"{source}:calendar_dates", progress_every=progress_every, row_filter=lambda row: row.get("service_id", "") in service_ids)
                else:
                    for _ in calendar_dates_iter:
                        pass

                transfers_fields, transfers_iter = iter_csv_rows(z, "transfers.txt")
                transfers_cols: List[str] = []
                if transfers_fields:
                    transfers_cols = create_text_table(conn, "transfers", transfers_fields)
                    insert_filtered_rows(conn, "transfers", transfers_cols, transfers_iter, start=start, stage=f"{source}:transfers", progress_every=progress_every, row_filter=lambda row: row.get("from_stop_id", "") in expanded_stop_ids and row.get("to_stop_id", "") in expanded_stop_ids)
                else:
                    for _ in transfers_iter:
                        pass

                log(start, f"{source} writing temp output {tmp_out}")
                with zipfile.ZipFile(tmp_out, "w", compression=zipfile.ZIP_DEFLATED) as zout:
                    if agency_fields and agency_rows:
                        stream_write_csv(zout, "agency.txt", agency_fields, agency_rows)
                    if feed_info_fields and feed_info_rows:
                        stream_write_csv(zout, "feed_info.txt", feed_info_fields, feed_info_rows)
                    if routes_fields:
                        stream_write_csv(zout, "routes.txt", routes_fields, routes_out)
                    if stops_fields:
                        stream_write_csv(zout, "stops.txt", stops_fields, stops_out)
                    if trips_fields:
                        n_trips = stream_write_csv_from_db(zout, "trips.txt", trip_cols, conn, f'SELECT {", ".join(chr(34)+c+chr(34) for c in trip_cols)} FROM trips ORDER BY "trip_id"')
                        log(start, f"{source} wrote trips={n_trips:,}")
                    if st_fields:
                        n_st = stream_write_csv_from_db(zout, "stop_times.txt", st_cols, conn, f'SELECT {", ".join(chr(34)+c+chr(34) for c in st_cols)} FROM stop_times ORDER BY "trip_id","stop_sequence"')
                        log(start, f"{source} wrote stop_times={n_st:,}")
                    sh_fields, sh_iter = iter_csv_rows(z, "shapes.txt")
                    if sh_fields and shape_ids:
                        shape_set = shape_ids
                        n_shapes = stream_write_csv(zout, "shapes.txt", sh_fields, (row for row in sh_iter if row.get("shape_id", "") in shape_set))
                        log(start, f"{source} wrote shapes={n_shapes:,}")
                    elif sh_fields:
                        for _ in sh_iter:
                            pass
                    if calendar_fields and calendar_out:
                        stream_write_csv(zout, "calendar.txt", calendar_fields, calendar_out)
                    if calendar_dates_fields and calendar_dates_cols:
                        n_cd = stream_write_csv_from_db(zout, "calendar_dates.txt", calendar_dates_cols, conn, f'SELECT {", ".join(chr(34)+c+chr(34) for c in calendar_dates_cols)} FROM calendar_dates ORDER BY "service_id","date"')
                        if n_cd:
                            log(start, f"{source} wrote calendar_dates={n_cd:,}")
                    if transfers_fields and transfers_cols:
                        n_tr = stream_write_csv_from_db(zout, "transfers.txt", transfers_cols, conn, f'SELECT {", ".join(chr(34)+c+chr(34) for c in transfers_cols)} FROM transfers')
                        if n_tr:
                            log(start, f"{source} wrote transfers={n_tr:,}")

                counts = validate_output(tmp_out, start=start)
                atomic_replace(tmp_out, out_path)
                log(start, f"{source} replaced -> {out_path} ({out_path.stat().st_size/1024/1024:.2f} MiB)")
                return counts
        finally:
            try:
                conn.close()
            except Exception:
                pass
            try:
                if db_path.exists():
                    db_path.unlink()
            except Exception:
                pass


def parse_args() -> argparse.Namespace:
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--out-dir", default=str(DEFAULT_OUT), help="Output directory for GTFS subsets")
    p.add_argument("--temp-dir", default=None, help="Directory for temporary files")
    p.add_argument("--progress-every", type=int, default=DEFAULT_PROGRESS_EVERY)
    p.add_argument("--skip-delijn", action="store_true", help="Skip De Lijn download/filter")
    p.add_argument("--skip-ovapi", action="store_true", help="Skip OVapi download/filter")
    return p.parse_args()


def main() -> int:
    args = parse_args()
    out_dir = Path(args.out_dir).expanduser().resolve()
    temp_root = Path(args.temp_dir).expanduser().resolve() if args.temp_dir else None
    progress_every = max(1_000, int(args.progress_every))
    start = time.monotonic()
    lock_file = out_dir / ".gtfs-update.lock"
    out_dir.mkdir(parents=True, exist_ok=True)

    with exclusive_lock(lock_file):
        with tempfile.TemporaryDirectory(prefix="gtfs-update-", dir=str(temp_root) if temp_root else None) as td:
            td_path = Path(td)
            ovapi_zip = td_path / "gtfs-nl.zip"
            delijn_zip = td_path / "delijn.zip"

            if not args.skip_ovapi:
                log(start, "Downloading OVapi GTFS...")
                download("https://gtfs.ovapi.nl/nl/gtfs-nl.zip", ovapi_zip)
                log(start, f"Downloaded OVapi GTFS ({ovapi_zip.stat().st_size/1024/1024:.1f} MiB)")
                counts = filter_gtfs("ovapi", ovapi_zip, out_dir / "ovapi-zeeland.gtfs.zip", progress_every=progress_every, temp_root=temp_root, start=start)
                log(start, f"OVapi summary {' '.join(f'{k}={v}' for k,v in sorted(counts.items()))}")

            if not args.skip_delijn:
                delijn_key = (os.environ.get("DELIJN_STATIC_API_KEY", "").strip() or os.environ.get("DELIJN_API_KEY", "").strip())
                delijn_url = os.environ.get("DELIJN_GTFS_STATIC_URL", "https://api.delijn.be/gtfs/static/v3/gtfs_transit.zip").strip()
                headers = {"User-Agent": "DDA-Live-Transit-GTFS-Updater/1.0"}
                if delijn_key:
                    headers["Ocp-Apim-Subscription-Key"] = delijn_key
                log(start, "Downloading De Lijn GTFS...")
                try:
                    download(delijn_url, delijn_zip, headers=headers)
                    log(start, f"Downloaded De Lijn GTFS ({delijn_zip.stat().st_size/1024/1024:.1f} MiB)")
                    counts = filter_gtfs("delijn", delijn_zip, out_dir / "delijn-wov-oov.gtfs.zip", progress_every=progress_every, temp_root=temp_root, start=start)
                    log(start, f"De Lijn summary {' '.join(f'{k}={v}' for k,v in sorted(counts.items()))}")
                except Exception as e:
                    log(start, f"De Lijn update skipped/failed: {type(e).__name__}: {e}")
                    if not (out_dir / "delijn-wov-oov.gtfs.zip").exists():
                        raise

    log(start, f"done elapsed={now_s(start):.1f}s max_rss_mib={max_rss_mib():.1f}")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except ScriptError as exc:
        print(f"[gtfs-update] ERROR: {exc}", file=sys.stderr, flush=True)
        raise SystemExit(2)
    except KeyboardInterrupt:
        print("[gtfs-update] ERROR: interrupted", file=sys.stderr, flush=True)
        raise SystemExit(130)
