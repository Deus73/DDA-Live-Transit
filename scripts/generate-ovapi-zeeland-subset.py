#!/usr/bin/env python3
"""Generate a Zeeland-only OVapi GTFS subset with bounded memory usage.

Design goals:
- Stream GTFS CSV rows directly from ZIP entries (no full-table loads).
- Use a temporary SQLite database for heavy joins/filtering.
- Keep Python memory bounded (target <= 512 MiB on full NL feed).
- Write to a temporary output file and atomically replace on success.
- Prevent concurrent runs with an exclusive lock.
- Report progress and memory usage.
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
import zipfile
from contextlib import contextmanager
from pathlib import Path
from typing import Dict, Iterable, Iterator, List, Optional, Sequence, Set, Tuple

ZEELAND_BBOX = (51.20, 51.85, 3.30, 4.30)  # min_lat, max_lat, min_lon, max_lon
BUS_ROUTE_TYPES = {3, 11, *range(700, 800)}
DEFAULT_PROGRESS_EVERY = 250_000
BATCH_SIZE = 5_000


class ScriptError(RuntimeError):
    pass


def now_s(start: float) -> float:
    return time.monotonic() - start


def current_rss_mib() -> float:
    # Linux: read VmRSS from /proc for current RSS.
    try:
        with open("/proc/self/status", "r", encoding="utf-8") as fh:
            for line in fh:
                if line.startswith("VmRSS:"):
                    parts = line.split()
                    if len(parts) >= 2:
                        return float(parts[1]) / 1024.0
    except Exception:
        pass
    # Fallback: ru_maxrss (KiB on Linux) - not current, but better than nothing.
    return resource.getrusage(resource.RUSAGE_SELF).ru_maxrss / 1024.0


def max_rss_mib() -> float:
    return resource.getrusage(resource.RUSAGE_SELF).ru_maxrss / 1024.0


def log(start: float, msg: str) -> None:
    print(
        f"[ovapi-zeeland +{now_s(start):7.1f}s rss={current_rss_mib():7.1f}MiB max={max_rss_mib():7.1f}MiB] {msg}",
        flush=True,
    )


def in_box(lat: float, lon: float, box: Sequence[float]) -> bool:
    return box[0] <= lat <= box[1] and box[2] <= lon <= box[3]


def parse_args() -> argparse.Namespace:
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("src", nargs="?", default="/tmp/opencode/ovapi-gtfs-nl.zip", help="Source GTFS zip")
    p.add_argument("out", nargs="?", default="gtfs-data/ovapi-zeeland.gtfs.zip", help="Output GTFS zip")
    p.add_argument("--lock-file", default=None, help="Lock file path (default: <out>.lock)")
    p.add_argument("--temp-dir", default=None, help="Directory for temporary files")
    p.add_argument("--progress-every", type=int, default=DEFAULT_PROGRESS_EVERY, help="Progress row interval")
    return p.parse_args()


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


def insert_filtered_rows(
    conn: sqlite3.Connection,
    table: str,
    cols: Sequence[str],
    rows: Iterable[Dict[str, str]],
    *,
    start: float,
    stage: str,
    progress_every: int,
    row_filter=None,
) -> Tuple[int, int]:
    placeholders = ", ".join(["?"] * len(cols))
    col_sql = ", ".join(f'"{c}"' for c in cols)
    sql = f'INSERT INTO "{table}" ({col_sql}) VALUES ({placeholders})'
    cur = conn.cursor()
    batch: List[Tuple[str, ...]] = []
    seen = 0
    inserted = 0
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


def stream_write_csv(
    zout: zipfile.ZipFile,
    name: str,
    fieldnames: Sequence[str],
    rows: Iterable[Dict[str, str]],
) -> int:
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


def stream_write_csv_from_db(
    zout: zipfile.ZipFile,
    name: str,
    fieldnames: Sequence[str],
    conn: sqlite3.Connection,
    query: str,
    params: Sequence[object] = (),
) -> int:
    cols = normalize_columns(fieldnames)
    cur = conn.cursor()
    cur.execute(query, params)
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


def load_region_stops(
    z: zipfile.ZipFile,
    *,
    start: float,
    bbox: Sequence[float],
) -> Tuple[List[str], List[Dict[str, str]], Set[str]]:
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
        if in_box(lat, lon, bbox):
            region_ids.add(sid)
            region_rows.append(row)
        if seen % DEFAULT_PROGRESS_EVERY == 0:
            log(start, f"stops scan: seen={seen:,} region={len(region_ids):,}")
    log(start, f"stops scan: seen={seen:,} region={len(region_ids):,} done")
    return fields, region_rows, region_ids


def _count_csv_rows(z: zipfile.ZipFile, name: str) -> int:
    entry = find_entry(z, name)
    if not entry:
        return 0
    count = 0
    with z.open(entry, "r") as raw:
        reader = csv.DictReader(io.TextIOWrapper(raw, encoding="utf-8-sig", newline=""))
        for _ in reader:
            count += 1
    return count


def _iter_csv_dicts(z: zipfile.ZipFile, name: str) -> Iterator[Dict[str, str]]:
    entry = find_entry(z, name)
    if not entry:
        return iter(())
    raw = z.open(entry, "r")
    text = io.TextIOWrapper(raw, encoding="utf-8-sig", newline="")
    reader = csv.DictReader(text)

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

    return _gen()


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

        # Headers + counts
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
            counts[name] = _count_csv_rows(z, name)

        for req in required:
            if counts.get(req, 0) <= 0:
                raise ScriptError(f"{req}: output is empty")

        # Referential integrity checks (streaming)
        route_ids: Set[str] = set()
        stop_ids: Set[str] = set()
        trip_ids: Set[str] = set()
        service_ids: Set[str] = set()
        shape_ids: Set[str] = set()

        for row in _iter_csv_dicts(z, "routes.txt"):
            rid = row.get("route_id", "")
            if rid:
                route_ids.add(rid)
        for row in _iter_csv_dicts(z, "stops.txt"):
            sid = row.get("stop_id", "")
            if sid:
                stop_ids.add(sid)
        for row in _iter_csv_dicts(z, "trips.txt"):
            tid = row.get("trip_id", "")
            rid = row.get("route_id", "")
            sid = row.get("service_id", "")
            shid = row.get("shape_id", "")
            if tid:
                trip_ids.add(tid)
            if rid and rid not in route_ids:
                raise ScriptError(f"trips.txt references missing route_id: {rid}")
            if sid:
                service_ids.add(sid)
            if shid:
                shape_ids.add(shid)

        # Validate trip references to optional tables if present
        if "calendar.txt" in names:
            cal_services = {r.get("service_id", "") for r in _iter_csv_dicts(z, "calendar.txt") if r.get("service_id")}
            bad = [s for s in service_ids if s not in cal_services and "calendar_dates.txt" not in names]
            if bad:
                raise ScriptError(f"trips.txt references service_id missing in calendar.txt: {bad[0]}")
        if "shapes.txt" in names and shape_ids:
            present_shapes: Set[str] = set()
            for row in _iter_csv_dicts(z, "shapes.txt"):
                sh = row.get("shape_id", "")
                if sh:
                    present_shapes.add(sh)
            missing_shapes = shape_ids - present_shapes
            if missing_shapes:
                raise ScriptError(f"trips.txt references missing shape_id: {next(iter(missing_shapes))}")

        for row in _iter_csv_dicts(z, "stop_times.txt"):
            tid = row.get("trip_id", "")
            sid = row.get("stop_id", "")
            if tid and tid not in trip_ids:
                raise ScriptError(f"stop_times.txt references missing trip_id: {tid}")
            if sid and sid not in stop_ids:
                raise ScriptError(f"stop_times.txt references missing stop_id: {sid}")

        if "transfers.txt" in names:
            for row in _iter_csv_dicts(z, "transfers.txt"):
                fs = row.get("from_stop_id", "")
                ts = row.get("to_stop_id", "")
                if fs and fs not in stop_ids:
                    raise ScriptError(f"transfers.txt references missing from_stop_id: {fs}")
                if ts and ts not in stop_ids:
                    raise ScriptError(f"transfers.txt references missing to_stop_id: {ts}")

    report = " ".join(f"{k}={v}" for k, v in sorted(counts.items()))
    log(start, f"validation ok {report}")
    return counts


def main() -> int:
    args = parse_args()
    src = Path(args.src).expanduser().resolve()
    out = Path(args.out).expanduser().resolve()
    lock_file = Path(args.lock_file).expanduser().resolve() if args.lock_file else out.with_name(out.name + ".lock")
    temp_root = Path(args.temp_dir).expanduser().resolve() if args.temp_dir else None
    progress_every = max(1_000, int(args.progress_every))
    start = time.monotonic()

    if not src.exists():
        raise ScriptError(f"source not found: {src}")
    if src.resolve() == out.resolve():
        raise ScriptError("source and output must be different files")

    log(start, f"start src={src}")
    log(start, f"out={out}")
    log(start, f"lock={lock_file}")

    with exclusive_lock(lock_file):
        with tempfile.TemporaryDirectory(prefix="ovapi-zeeland-", dir=str(temp_root) if temp_root else None) as td:
            td_path = Path(td)
            db_path = td_path / "work.sqlite"
            tmp_out = td_path / out.name
            conn = connect_db(db_path)
            try:
                with zipfile.ZipFile(src) as z:
                    required = ["routes.txt", "stops.txt", "trips.txt", "stop_times.txt"]
                    for req in required:
                        if not find_entry(z, req):
                            raise ScriptError(f"required GTFS file missing in source: {req}")

                    # Stops: keep only region stops in memory (small).
                    stops_fields, region_stop_rows, region_stop_ids = load_region_stops(z, start=start, bbox=ZEELAND_BBOX)
                    if not region_stop_ids:
                        raise ScriptError("no stops found in Zeeland bounding box")

                    # Routes: small table.
                    routes_fields, routes_rows = load_small_table_rows(z, "routes.txt", start=start)
                    allowed_route_ids: Set[str] = set()
                    for r in routes_rows:
                        rid = r.get("route_id", "")
                        if not rid:
                            continue
                        try:
                            rt = int(r.get("route_type") or "3")
                        except Exception:
                            rt = 3
                        if rt in BUS_ROUTE_TYPES:
                            allowed_route_ids.add(rid)
                    log(start, f"allowed bus routes={len(allowed_route_ids):,}")

                    # Trips: stream, keep only allowed routes in SQLite.
                    trips_fields, trips_iter = iter_csv_rows(z, "trips.txt")
                    if not trips_fields:
                        raise ScriptError("trips.txt missing or empty")
                    trip_cols = create_text_table(conn, "trips", trips_fields)
                    insert_filtered_rows(
                        conn,
                        "trips",
                        trip_cols,
                        trips_iter,
                        start=start,
                        stage="trips",
                        progress_every=progress_every,
                        row_filter=lambda row: row.get("route_id", "") in allowed_route_ids,
                    )
                    conn.execute('CREATE INDEX idx_trips_trip_id ON trips("trip_id")')
                    conn.execute('CREATE INDEX idx_trips_route_id ON trips("route_id")')
                    conn.execute('CREATE INDEX idx_trips_shape_id ON trips("shape_id")')
                    conn.execute('CREATE INDEX idx_trips_service_id ON trips("service_id")')
                    conn.commit()
                    log(start, "trips indexed")

                    # Stop times: stream, keep only region stops, store candidates in SQLite.
                    st_fields, st_iter = iter_csv_rows(z, "stop_times.txt")
                    if not st_fields:
                        raise ScriptError("stop_times.txt missing or empty")
                    st_cols = create_text_table(conn, "stop_times", st_fields)
                    insert_filtered_rows(
                        conn,
                        "stop_times",
                        st_cols,
                        st_iter,
                        start=start,
                        stage="stop_times(candidate)",
                        progress_every=progress_every,
                        row_filter=lambda row: row.get("stop_id", "") in region_stop_ids,
                    )
                    conn.execute('CREATE INDEX idx_st_trip_id ON stop_times("trip_id")')
                    conn.execute('CREATE INDEX idx_st_stop_id ON stop_times("stop_id")')
                    conn.commit()
                    log(start, "stop_times indexed")

                    # Remove candidates whose trip is not in allowed trips.
                    log(start, "filter stop_times by allowed trips")
                    conn.execute('DELETE FROM stop_times WHERE "trip_id" NOT IN (SELECT "trip_id" FROM trips)')
                    conn.commit()
                    log(start, "stop_times filtered by trips")

                    # Keep only trips that actually occur in region.
                    conn.execute('CREATE TEMP TABLE region_trip_ids AS SELECT DISTINCT "trip_id" FROM stop_times')
                    conn.execute('CREATE INDEX idx_region_trip_ids ON region_trip_ids("trip_id")')
                    conn.execute('DELETE FROM trips WHERE "trip_id" NOT IN (SELECT "trip_id" FROM region_trip_ids)')
                    conn.commit()
                    log(start, "trips filtered to region")

                    # Collect needed IDs (small sets).
                    route_ids = {r[0] for r in conn.execute('SELECT DISTINCT "route_id" FROM trips WHERE "route_id" IS NOT NULL AND "route_id" != ""')}
                    shape_ids = {r[0] for r in conn.execute('SELECT DISTINCT "shape_id" FROM trips WHERE "shape_id" IS NOT NULL AND "shape_id" != ""')}
                    service_ids = {r[0] for r in conn.execute('SELECT DISTINCT "service_id" FROM trips WHERE "service_id" IS NOT NULL AND "service_id" != ""')}
                    used_stop_ids = {r[0] for r in conn.execute('SELECT DISTINCT "stop_id" FROM stop_times WHERE "stop_id" IS NOT NULL AND "stop_id" != ""')}
                    log(start, f"ids: routes={len(route_ids):,} shapes={len(shape_ids):,} services={len(service_ids):,} stops={len(used_stop_ids):,}")

                    # Referential integrity: include parent stations for used stops.
                    stops_by_id: Dict[str, Dict[str, str]] = {s.get("stop_id", ""): s for s in region_stop_rows if s.get("stop_id")}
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
                    # Keep original order not necessary; stable by stop_id for determinism.
                    stops_out.sort(key=lambda r: r.get("stop_id", ""))
                    log(start, f"stops output={len(stops_out):,} (includes parents)")

                    routes_out = [r for r in routes_rows if r.get("route_id", "") in route_ids]
                    routes_out.sort(key=lambda r: r.get("route_id", ""))

                    # Small optional tables in memory (truly small).
                    calendar_fields, calendar_rows = load_small_table_rows(z, "calendar.txt", start=start)
                    agency_fields, agency_rows = load_small_table_rows(z, "agency.txt", start=start)
                    feed_info_fields, feed_info_rows = load_small_table_rows(z, "feed_info.txt", start=start)
                    calendar_out = [r for r in calendar_rows if r.get("service_id", "") in service_ids]

                    # Large optional tables: stream-filter into SQLite to avoid RAM spikes.
                    calendar_dates_fields, calendar_dates_iter = iter_csv_rows(z, "calendar_dates.txt")
                    calendar_dates_cols: List[str] = []
                    if calendar_dates_fields:
                        calendar_dates_cols = create_text_table(conn, "calendar_dates", calendar_dates_fields)
                        insert_filtered_rows(
                            conn,
                            "calendar_dates",
                            calendar_dates_cols,
                            calendar_dates_iter,
                            start=start,
                            stage="calendar_dates",
                            progress_every=progress_every,
                            row_filter=lambda row: row.get("service_id", "") in service_ids,
                        )
                    else:
                        for _ in calendar_dates_iter:
                            pass

                    transfers_fields, transfers_iter = iter_csv_rows(z, "transfers.txt")
                    transfers_cols: List[str] = []
                    if transfers_fields:
                        transfers_cols = create_text_table(conn, "transfers", transfers_fields)
                        insert_filtered_rows(
                            conn,
                            "transfers",
                            transfers_cols,
                            transfers_iter,
                            start=start,
                            stage="transfers",
                            progress_every=progress_every,
                            row_filter=lambda row: (
                                row.get("from_stop_id", "") in expanded_stop_ids
                                and row.get("to_stop_id", "") in expanded_stop_ids
                            ),
                        )
                    else:
                        for _ in transfers_iter:
                            pass

                    # Write to temporary output zip.
                    out.parent.mkdir(parents=True, exist_ok=True)
                    log(start, f"writing temp output {tmp_out}")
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
                            n_trips = stream_write_csv_from_db(
                                zout,
                                "trips.txt",
                                trip_cols,
                                conn,
                                f'SELECT {", ".join(chr(34)+c+chr(34) for c in trip_cols)} FROM trips ORDER BY "trip_id"',
                            )
                            log(start, f"wrote trips={n_trips:,}")

                        if st_fields:
                            n_st = stream_write_csv_from_db(
                                zout,
                                "stop_times.txt",
                                st_cols,
                                conn,
                                f'SELECT {", ".join(chr(34)+c+chr(34) for c in st_cols)} FROM stop_times ORDER BY "trip_id", "stop_sequence"',
                            )
                            log(start, f"wrote stop_times={n_st:,}")

                        # Shapes: stream and filter by shape_ids.
                        sh_fields, sh_iter = iter_csv_rows(z, "shapes.txt")
                        if sh_fields and shape_ids:
                            shape_set = shape_ids
                            n_shapes = stream_write_csv(
                                zout,
                                "shapes.txt",
                                sh_fields,
                                (row for row in sh_iter if row.get("shape_id", "") in shape_set),
                            )
                            log(start, f"wrote shapes={n_shapes:,}")
                        elif sh_fields:
                            for _ in sh_iter:
                                pass
                            log(start, "wrote shapes=0")

                        if calendar_fields and calendar_out:
                            stream_write_csv(zout, "calendar.txt", calendar_fields, calendar_out)
                        if calendar_dates_fields and calendar_dates_cols:
                            n_cd = stream_write_csv_from_db(
                                zout,
                                "calendar_dates.txt",
                                calendar_dates_cols,
                                conn,
                                f'SELECT {", ".join(chr(34)+c+chr(34) for c in calendar_dates_cols)} FROM calendar_dates ORDER BY "service_id", "date"',
                            )
                            if n_cd:
                                log(start, f"wrote calendar_dates={n_cd:,}")
                        if transfers_fields and transfers_cols:
                            n_tr = stream_write_csv_from_db(
                                zout,
                                "transfers.txt",
                                transfers_cols,
                                conn,
                                f'SELECT {", ".join(chr(34)+c+chr(34) for c in transfers_cols)} FROM transfers',
                            )
                            if n_tr:
                                log(start, f"wrote transfers={n_tr:,}")

                    log(start, f"temp output size={tmp_out.stat().st_size / 1024 / 1024:.2f} MiB")
                    validate_output(tmp_out, start=start)

                    # Atomic replace only after validation. If temp and output are on
                    # different filesystems, copy into destination dir then replace.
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
                    log(start, f"replaced output -> {out} ({out.stat().st_size / 1024 / 1024:.2f} MiB)")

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

    elapsed = now_s(start)
    log(start, f"done elapsed={elapsed:.1f}s max_rss_mib={max_rss_mib():.1f}")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except ScriptError as exc:
        print(f"[ovapi-zeeland] ERROR: {exc}", file=sys.stderr, flush=True)
        raise SystemExit(2)
    except KeyboardInterrupt:
        print("[ovapi-zeeland] ERROR: interrupted", file=sys.stderr, flush=True)
        raise SystemExit(130)
