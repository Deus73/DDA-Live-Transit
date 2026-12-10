import Fastify from 'fastify';
import cors from '@fastify/cors';
import 'dotenv/config';
import fs from 'node:fs';
import path from 'node:path';
import { parseVehiclePositions, parseAlerts } from './gtfsrt.js';

const app = Fastify({ logger: true });
const allowed = process.env.CORS_ORIGINS?.split(',').map(s => s.trim()).filter(Boolean) ?? [];
await app.register(cors, { origin: allowed.length ? allowed : true });

const PORT = Number(process.env.BACKEND_PORT || 3000);
const HOST = process.env.BACKEND_HOST || '0.0.0.0';

type Cache<T> = { ts: number; data: T };
const vehicleCache = new Map<string, Cache<any[]>>();
const alertCache = new Map<string, Cache<any[]>>();
const TTL_MS = 15_000;

function bmOrDelijnHeaders(url?: string): Record<string, string> {
  const bmKey = process.env.BM_API_KEY?.trim() || process.env.NMBS_API_KEY?.trim();
  const delijnKey = process.env.DELIJN_API_KEY?.trim();
  const isBm = !!url && (url.includes('belgianmobility') || url.includes('api-management-opendata-production'));
  if (isBm && bmKey) return { 'bmc-partner-key': bmKey, 'Accept': 'application/x-protobuf,application/octet-stream,application/json,*/*' };
  if (delijnKey) return { 'Ocp-Apim-Subscription-Key': delijnKey, 'Accept': 'application/x-protobuf,application/octet-stream,*/*' };
  if (bmKey) return { 'bmc-partner-key': bmKey, 'Accept': 'application/x-protobuf,application/octet-stream,application/json,*/*' };
  return {};
}
function delijnHeaders(url?: string): Record<string, string> { return bmOrDelijnHeaders(url); }
function delijnStaticHeaders(url?: string): Record<string, string> {
  const bmKey = process.env.BM_API_KEY?.trim() || process.env.NMBS_API_KEY?.trim();
  const delijnKey = (process.env.DELIJN_STATIC_API_KEY || process.env.DELIJN_API_KEY)?.trim();
  const isBm = !!url && (url.includes('belgianmobility') || url.includes('api-management-opendata-production'));
  if (isBm && bmKey) return { 'bmc-partner-key': bmKey, 'Accept': 'application/zip,application/octet-stream,*/*' };
  if (delijnKey) return { 'Ocp-Apim-Subscription-Key': delijnKey, 'Accept': 'application/zip,application/octet-stream,*/*' };
  if (bmKey) return { 'bmc-partner-key': bmKey, 'Accept': 'application/zip,application/octet-stream,*/*' };
  return {};
}
function nmbsHeaders(): Record<string, string> {
  const key = process.env.NMBS_API_KEY?.trim();
  const header = process.env.NMBS_API_HEADER?.trim() || 'bmc-partner-key';
  return key ? { [header]: key, 'Accept': 'application/x-protobuf,application/octet-stream,application/json,*/*' } : { 'Accept': 'application/x-protobuf,application/octet-stream,application/json,*/*' };
}

function readLocalSnapshot(filePath: string): Buffer | null {
  try { if (fs.existsSync(filePath)) return fs.readFileSync(filePath); } catch {}
  return null;
}

async function fetchBuffer(url: string, headers: Record<string,string> = {}) {
  const res = await fetch(url, { headers: { 'User-Agent': 'DDA-Live-Transit/1.0 (+https://transit.dda.network; contact: info@digitaldopeadvisors.com)', ...headers } });
  if (!res.ok) throw new Error(`Upstream ${res.status} ${res.statusText}`);
  const ab = await res.arrayBuffer();
  return { buffer: Buffer.from(ab), contentType: res.headers.get('content-type') || 'application/octet-stream', status: res.status };
}

async function getVehicles(source: 'ovapi'|'delijn'|'nmbs') {
  const key = source;
  const cached = vehicleCache.get(key);
  if (cached && Date.now() - cached.ts < TTL_MS) return { vehicles: cached.data, stale: false };
  try {
    if (source === 'ovapi') {
      let buffer: Buffer | null = null;
      let stale = false;
      try { buffer = (await fetchBuffer('https://gtfs.ovapi.nl/nl/vehiclePositions.pb')).buffer; }
      catch (e) { buffer = readLocalSnapshot('/data/gtfs/nl/vehiclePositions.pb'); stale = true; if (!buffer) throw e; }
      const vehicles = parseVehiclePositions(new Uint8Array(buffer), 'OVapi-NL');
      vehicleCache.set(key, { ts: Date.now(), data: vehicles });
      return { vehicles, stale };
    } else if (source === 'delijn') {
      const url = process.env.DELIJN_VEHICLE_POSITIONS_URL?.trim();
      if (!url) return { vehicles: cached?.data ?? [], stale: true, error: 'DELIJN_VEHICLE_POSITIONS_URL not configured' };
      const { buffer } = await fetchBuffer(url, delijnHeaders(url));
      const vehicles = parseVehiclePositions(new Uint8Array(buffer), 'DeLijn');
      vehicleCache.set(key, { ts: Date.now(), data: vehicles });
      return { vehicles, stale: false };
    } else {
      const url = process.env.NMBS_VEHICLE_POSITIONS_URL?.trim();
      if (url) {
        const { buffer } = await fetchBuffer(url, nmbsHeaders());
        const vehicles = parseVehiclePositions(new Uint8Array(buffer), 'NMBS-SNCB');
        vehicleCache.set(key, { ts: Date.now(), data: vehicles });
        return { vehicles, stale: false };
      }
      const mtUrl = process.env.MOBILITYTWIN_SNCB_VEHICLE_URL?.trim();
      const mtToken = process.env.MOBILITYTWIN_TOKEN?.trim();
      if (!mtUrl || !mtToken) return { vehicles: cached?.data ?? [], stale: true, error: 'NMBS vehicle source not configured' };
      const res = await fetch(mtUrl, { headers: { 'Authorization': `Bearer ${mtToken}`, 'Accept': 'application/json', 'User-Agent': 'DDA-Live-Transit/1.0 (+https://transit.dda.network; contact: info@digitaldopeadvisors.com)' } });
      if (!res.ok) throw new Error(`Upstream ${res.status} ${res.statusText}`);
      const json: any = await res.json();
      const feats = Array.isArray(json?.features) ? json.features : [];
      const vehicles = feats.map((f: any, idx: number) => {
        const coords = f?.geometry?.coordinates || [];
        const lon = Number(coords[0]); const lat = Number(coords[1]);
        const p = f?.properties || {};
        const tripId = String(p.trip_id || f.id || idx);
        const headsign = p.trip_headsign || p.headsign || undefined;
        const start = p.name_start || p.start_name || '';
        const end = p.name_end || p.end_name || headsign || '';
        return {
          id: `nmbs-mt:${tripId}:${idx}`,
          operator: 'NMBS-SNCB',
          lineNumber: p.line || p.route_short_name || undefined,
          destination: end || undefined,
          latitude: Number.isFinite(lat) ? lat : undefined,
          longitude: Number.isFinite(lon) ? lon : undefined,
          bearing: Number.isFinite(Number(p.bearing)) ? Number(p.bearing) : undefined,
          lastUpdateEpochSeconds: Math.floor(Date.now() / 1000),
          positionType: 'ESTIMATED',
          tripId,
          routeId: p.route_id || undefined,
          nextStop: start || undefined,
        };
      }).filter((v: any) => Number.isFinite(v.latitude) && Number.isFinite(v.longitude));
      vehicleCache.set(key, { ts: Date.now(), data: vehicles });
      return { vehicles, stale: false };
    }
  } catch (e: any) {
    return { vehicles: cached?.data ?? [], stale: true, error: e?.message || String(e) };
  }
}

async function getAlerts(source: 'ovapi'|'delijn'|'nmbs') {
  const key = source;
  const cached = alertCache.get(key);
  if (cached && Date.now() - cached.ts < TTL_MS) return { alerts: cached.data, stale: false };
  try {
    if (source === 'ovapi') {
      let buffer: Buffer | null = null;
      let stale = false;
      try { buffer = (await fetchBuffer('https://gtfs.ovapi.nl/nl/alerts.pb')).buffer; }
      catch (e) { buffer = readLocalSnapshot('/data/gtfs/nl/alerts.pb'); stale = true; if (!buffer) throw e; }
      const alerts = parseAlerts(new Uint8Array(buffer), 'OVapi-NL');
      alertCache.set(key, { ts: Date.now(), data: alerts });
      return { alerts, stale };
    } else if (source === 'delijn') {
      const url = process.env.DELIJN_ALERTS_URL?.trim();
      if (!url) return { alerts: cached?.data ?? [], stale: true, error: 'DELIJN_ALERTS_URL not configured' };
      const { buffer } = await fetchBuffer(url, delijnHeaders(url));
      const alerts = parseAlerts(new Uint8Array(buffer), 'DeLijn');
      alertCache.set(key, { ts: Date.now(), data: alerts });
      return { alerts, stale: false };
    } else {
      const url = process.env.NMBS_ALERTS_URL?.trim();
      if (!url) return { alerts: cached?.data ?? [], stale: true, error: 'NMBS_ALERTS_URL not configured' };
      const { buffer } = await fetchBuffer(url, nmbsHeaders());
      const alerts = parseAlerts(new Uint8Array(buffer), 'NMBS-SNCB');
      alertCache.set(key, { ts: Date.now(), data: alerts });
      return { alerts, stale: false };
    }
  } catch (e: any) {
    return { alerts: cached?.data ?? [], stale: true, error: e?.message || String(e) };
  }
}

const ICON_CHOICES_FILE = process.env.ICON_CHOICES_FILE || path.join(process.cwd(), 'data', 'icon-choices.json');
type IconChoiceStore = { counts: Record<string, number>; devices: Record<string, { iconId: string; updatedAt: string }> };

function readIconChoices(): IconChoiceStore {
  try {
    if (fs.existsSync(ICON_CHOICES_FILE)) {
      const j = JSON.parse(fs.readFileSync(ICON_CHOICES_FILE, 'utf8'));
      return { counts: j.counts || {}, devices: j.devices || {} };
    }
  } catch {}
  return { counts: {}, devices: {} };
}
function writeIconChoices(store: IconChoiceStore) {
  fs.mkdirSync(path.dirname(ICON_CHOICES_FILE), { recursive: true });
  const tmp = ICON_CHOICES_FILE + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(store, null, 2));
  fs.renameSync(tmp, ICON_CHOICES_FILE);
}
const ALLOWED_ICON_IDS = new Set(['icon01','icon02','icon03','icon04','icon05','icon06','icon07','icon08','icon09','icon10','classic','mint','night','sunset','mono']);

app.post('/api/v1/app/icon-choice', async (req: any, reply) => {
  const body = (req.body || {}) as { iconId?: string; deviceId?: string; appVersion?: string; platform?: string };
  const iconId = String(body.iconId || '').trim().toLowerCase();
  if (!ALLOWED_ICON_IDS.has(iconId)) return reply.code(400).send({ ok: false, error: 'invalid iconId' });
  const deviceIdRaw = String(body.deviceId || '').trim();
  const deviceId = deviceIdRaw && deviceIdRaw.length <= 128 ? deviceIdRaw : null;
  const store = readIconChoices();
  // Count unique devices per current choice; if a device switches, move its vote.
  if (deviceId) {
    const prev = store.devices[deviceId]?.iconId;
    if (prev && store.counts[prev]) store.counts[prev] = Math.max(0, store.counts[prev] - 1);
    store.devices[deviceId] = { iconId, updatedAt: new Date().toISOString() };
  }
  store.counts[iconId] = (store.counts[iconId] || 0) + 1;
  // keep store bounded
  const deviceKeys = Object.keys(store.devices);
  if (deviceKeys.length > 50000) {
    for (const k of deviceKeys.slice(0, deviceKeys.length - 50000)) delete store.devices[k];
  }
  writeIconChoices(store);
  return { ok: true, iconId, counts: store.counts, total: Object.values(store.counts).reduce((a,b)=>a+b,0) };
});

app.get('/api/v1/app/icon-stats', async () => {
  const store = readIconChoices();
  const counts = store.counts || {};
  const total = Object.values(counts).reduce((a,b)=>a+b,0);
  const icons = Array.from(ALLOWED_ICON_IDS).map(id => ({ id, count: counts[id] || 0, pct: total ? Math.round(((counts[id] || 0) * 1000) / total) / 10 : 0 }));
  icons.sort((a,b)=>b.count-a.count);
  return { ok: true, total, icons, updatedAt: new Date().toISOString() };
});

app.get('/api/v1/health', async () => ({ status: 'ok', time: new Date().toISOString() }));

app.get('/api/v1/providers', async () => ([
  { id: 'ovapi-nl', name: 'OVapi NL', type: 'gtfs-rt', enabled: true },
  { id: 'delijn', name: 'De Lijn', type: 'gtfs-rt', enabled: Boolean(process.env.DELIJN_API_KEY && process.env.DELIJN_VEHICLE_POSITIONS_URL) },
  { id: 'nmbs-sncb', name: 'NMBS/SNCB', type: 'gtfs-rt', enabled: Boolean(process.env.NMBS_VEHICLE_POSITIONS_URL || process.env.MOBILITYTWIN_TOKEN) }
]));

app.get('/api/v1/providers/status', async () => ({
  providers: [
    { id: 'ovapi-nl', configured: true, url: 'https://gtfs.ovapi.nl/nl/vehiclePositions.pb' },
    { id: 'delijn', configured: Boolean(process.env.DELIJN_API_KEY && process.env.DELIJN_VEHICLE_POSITIONS_URL), hasTripUpdates: Boolean(process.env.DELIJN_TRIP_UPDATES_URL), hasAlerts: Boolean(process.env.DELIJN_ALERTS_URL), hasStatic: Boolean(process.env.DELIJN_STATIC_GTFS_URL) },
    { id: 'nmbs-sncb', configured: Boolean(process.env.NMBS_VEHICLE_POSITIONS_URL || process.env.MOBILITYTWIN_TOKEN), hasTripUpdates: Boolean(process.env.NMBS_TRIP_UPDATES_URL), hasAlerts: Boolean(process.env.NMBS_ALERTS_URL), hasStatic: true, vehicleSource: process.env.NMBS_VEHICLE_POSITIONS_URL ? 'gtfs-rt' : (process.env.MOBILITYTWIN_TOKEN ? 'mobilitytwin-estimated' : 'none') }
  ],
  generatedAt: new Date().toISOString()
}));

// JSON aggregation endpoints for webapp / lightweight clients
app.get('/api/v1/transit/vehicles', async (req, reply) => {
  const q = req.query as any;
  const minLat = Number(q.minLat), minLon = Number(q.minLon), maxLat = Number(q.maxLat), maxLon = Number(q.maxLon);
  const hasBbox = [minLat,minLon,maxLat,maxLon].every(Number.isFinite);
  const limit = Math.min(Math.max(Number(q.limit) || 5000, 1), 10000);
  const [ovapi, delijn, nmbs] = await Promise.all([getVehicles('ovapi'), getVehicles('delijn'), getVehicles('nmbs')]);
  let vehicles = [...ovapi.vehicles, ...delijn.vehicles, ...nmbs.vehicles];
  if (hasBbox) vehicles = vehicles.filter((v:any) => v.latitude >= minLat && v.latitude <= maxLat && v.longitude >= minLon && v.longitude <= maxLon);
  if (vehicles.length > limit) vehicles = vehicles.slice(0, limit);
  reply.header('Cache-Control', 'public, max-age=10');
  return {
    vehicles,
    chunk: { limit, bbox: hasBbox ? { minLat,minLon,maxLat,maxLon } : null, total: vehicles.length },
    sources: {
      ovapi: { count: ovapi.vehicles.length, stale: ovapi.stale, error: ovapi.error },
      delijn: { count: delijn.vehicles.length, stale: delijn.stale, error: delijn.error },
      nmbs: { count: nmbs.vehicles.length, stale: nmbs.stale, error: nmbs.error },
    },
    generatedAt: new Date().toISOString(),
  };
});

app.get('/api/v1/transit/alerts', async () => {
  const [ovapi, delijn, nmbs] = await Promise.all([getAlerts('ovapi'), getAlerts('delijn'), getAlerts('nmbs')]);
  return {
    alerts: [...ovapi.alerts, ...delijn.alerts, ...nmbs.alerts],
    sources: {
      ovapi: { count: ovapi.alerts.length, stale: ovapi.stale, error: ovapi.error },
      delijn: { count: delijn.alerts.length, stale: delijn.stale, error: delijn.error },
      nmbs: { count: nmbs.alerts.length, stale: nmbs.stale, error: nmbs.error },
    },
    generatedAt: new Date().toISOString(),
  };
});

app.get('/api/v1/transit/status', async () => {
  const [v, a] = await Promise.all([getVehicles('ovapi'), getAlerts('ovapi')]);
  const [dv, da] = await Promise.all([getVehicles('delijn'), getAlerts('delijn')]);
  const [nv] = await Promise.all([getVehicles('nmbs')]);
  return { ok: true, ovapi: { vehicles: v.vehicles.length, stale: v.stale }, delijn: { vehicles: dv.vehicles.length, stale: dv.stale }, nmbs: { vehicles: nv.vehicles.length, stale: nv.stale }, generatedAt: new Date().toISOString() };
});

// Raw GTFS-RT proxies (existing)
app.get('/api/v1/feeds/ovapi/vehicle-positions', async (_req, reply) => {
  const { buffer, contentType } = await fetchBuffer('https://gtfs.ovapi.nl/nl/vehiclePositions.pb');
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/ovapi/trip-updates', async (_req, reply) => {
  const { buffer, contentType } = await fetchBuffer('https://gtfs.ovapi.nl/nl/tripUpdates.pb');
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/ovapi/alerts', async (_req, reply) => {
  const { buffer, contentType } = await fetchBuffer('https://gtfs.ovapi.nl/nl/alerts.pb');
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/ovapi/train-updates', async (_req, reply) => {
  const { buffer, contentType } = await fetchBuffer('https://gtfs.ovapi.nl/nl/trainUpdates.pb');
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/delijn/vehicle-positions', async (_req, reply) => {
  const url = process.env.DELIJN_VEHICLE_POSITIONS_URL?.trim();
  if (!url) return reply.code(503).send({ error: 'DELIJN_VEHICLE_POSITIONS_URL not configured' });
  const { buffer, contentType } = await fetchBuffer(url, delijnHeaders(url));
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/delijn/trip-updates', async (_req, reply) => {
  const url = process.env.DELIJN_TRIP_UPDATES_URL?.trim();
  if (!url) return reply.code(503).send({ error: 'DELIJN_TRIP_UPDATES_URL not configured' });
  const { buffer, contentType } = await fetchBuffer(url, delijnHeaders(url));
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/delijn/alerts', async (_req, reply) => {
  const url = process.env.DELIJN_ALERTS_URL?.trim();
  if (!url) return reply.code(503).send({ error: 'DELIJN_ALERTS_URL not configured' });
  const { buffer, contentType } = await fetchBuffer(url, delijnHeaders(url));
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/delijn/static', async (_req, reply) => {
  const url = process.env.DELIJN_STATIC_GTFS_URL?.trim();
  if (!url) return reply.code(503).send({ error: 'DELIJN_STATIC_GTFS_URL not configured' });
  const { buffer, contentType } = await fetchBuffer(url, delijnStaticHeaders(url));
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/nmbs/vehicle-positions', async (_req, reply) => {
  const url = process.env.NMBS_VEHICLE_POSITIONS_URL?.trim();
  if (!url) return reply.code(503).send({ error: 'NMBS_VEHICLE_POSITIONS_URL not configured' });
  const { buffer, contentType } = await fetchBuffer(url, nmbsHeaders());
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/nmbs/trip-updates', async (_req, reply) => {
  const url = process.env.NMBS_TRIP_UPDATES_URL?.trim();
  if (!url) return reply.code(503).send({ error: 'NMBS_TRIP_UPDATES_URL not configured' });
  const { buffer, contentType } = await fetchBuffer(url, nmbsHeaders());
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/nmbs/alerts', async (_req, reply) => {
  const url = process.env.NMBS_ALERTS_URL?.trim();
  if (!url) return reply.code(503).send({ error: 'NMBS_ALERTS_URL not configured' });
  const { buffer, contentType } = await fetchBuffer(url, nmbsHeaders());
  reply.header('Content-Type', contentType).send(buffer);
});

// GitHub-hosted GTFS static passthrough (no origin burden)
app.get('/api/v1/gtfs/ovapi-zeeland.zip', async (_req, reply) => {
  const { buffer, contentType } = await fetchBuffer('https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/ovapi-zeeland.gtfs.zip');
  reply.header('Content-Type', contentType).header('Cache-Control', 'public, max-age=3600').send(buffer);
});
app.get('/api/v1/gtfs/delijn-wov-oov.zip', async (_req, reply) => {
  const { buffer, contentType } = await fetchBuffer('https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/delijn-wov-oov.gtfs.zip');
  reply.header('Content-Type', contentType).header('Cache-Control', 'public, max-age=3600').send(buffer);
});
app.get('/api/v1/gtfs/nmbs-sncb.zip', async (_req, reply) => {
  const { buffer, contentType } = await fetchBuffer('https://raw.githubusercontent.com/Deus73/DDA-Live-Transit/master/gtfs-data/nmbs-sncb.gtfs.zip');
  reply.header('Content-Type', contentType).header('Cache-Control', 'public, max-age=3600').send(buffer);
});

// v0.ovapi.nl adapter - live pass info per stop area, cached
const v0Cache = new Map<string, { ts: number; data: any }>();
const V0_TTL_MS = 30_000;

type OvapiStopArea = { code: string; lat: number; lon: number; name: string; town: string };
let ovapiStopAreas: OvapiStopArea[] = [];
try {
  const fs = await import('node:fs');
  const p = new URL('../data/ovapi-stopareacodes.json', import.meta.url);
  const raw = JSON.parse(fs.readFileSync(p, 'utf-8'));
  ovapiStopAreas = Object.entries(raw).flatMap(([code, v]: any) => {
    const lat = Number(v?.Latitude), lon = Number(v?.Longitude);
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) return [];
    if (lat < 50.5 || lat > 53.8 || lon < 3.0 || lon > 7.3) return [];
    return [{ code: String(code), lat, lon, name: String(v?.TimingPointName||''), town: String(v?.TimingPointTown||'') }];
  });
  console.log(`[ovapi-v0] loaded ${ovapiStopAreas.length} stopareas`);
} catch (e) { console.warn('[ovapi-v0] stoparea index not loaded', e); }

function distM2(lat1:number,lon1:number,lat2:number,lon2:number){ const dx=(lon1-lon2)*70000*Math.cos(((lat1+lat2)/2)*Math.PI/180); const dy=(lat1-lat2)*111320; return dx*dx+dy*dy; }
function nearestOvapiStopArea(lat:number, lon:number, name?: string){
  let best: OvapiStopArea | null = null; let bestScore = Infinity;
  const nl = (name||'').toLowerCase();
  for (const p of ovapiStopAreas) {
    const d2 = distM2(lat,lon,p.lat,p.lon);
    if (d2 > 500*500) continue;
    let score = d2;
    const pn = p.name.toLowerCase();
    if (nl && pn && (pn.includes(nl) || nl.includes(pn))) score -= 120*120;
    if (score < bestScore) { bestScore = score; best = p; }
  }
  return best ? { ...best, distanceMeters: Math.round(Math.sqrt(Math.max(0, distM2(lat,lon,best.lat,best.lon)))) } : null;
}

function normalizeV0Stop(raw: any, stopAreaCode: string) {
  const passes: any[] = [];
  for (const tp of Object.values(raw?.[stopAreaCode] || {})) {
    const tpObj: any = tp;
    for (const [passId, p] of Object.entries(tpObj?.Passes || {})) {
      const pass: any = p;
      passes.push({
        passId,
        lineNumber: pass.LinePublicNumber || pass.LinePlanningNumber,
        lineName: pass.LineName,
        destination: pass.DestinationName50,
        expectedArrival: pass.ExpectedArrivalTime,
        expectedDeparture: pass.ExpectedDepartureTime,
        targetArrival: pass.TargetArrivalTime,
        targetDeparture: pass.TargetDepartureTime,
        transportType: pass.TransportType,
        operator: pass.OperatorCode || pass.DataOwnerCode,
        stopAreaCode: pass.StopAreaCode || stopAreaCode,
        timingPointCode: pass.TimingPointCode,
        timingPointName: pass.TimingPointName,
        timingPointTown: pass.TimingPointTown,
        latitude: pass.Latitude,
        longitude: pass.Longitude,
        status: pass.TripStopStatus,
        wheelchairAccessible: pass.WheelChairAccessible || pass.TimingPointWheelChairAccessible,
        realtime: Boolean(pass.ExpectedDepartureTime || pass.ExpectedArrivalTime),
        lastUpdate: pass.LastUpdateTimeStamp,
      });
    }
  }
  passes.sort((a,b)=>String(a.expectedDeparture||a.expectedArrival||'').localeCompare(String(b.expectedDeparture||b.expectedArrival||'')));
  return { stopAreaCode, passes, generatedAt: new Date().toISOString(), source: 'v0.ovapi.nl' };
}

app.get('/api/v1/ovapi/stop/:code', async (req: any, reply) => {
  const code = String(req.params.code || '').trim();
  if (!code) return reply.code(400).send({ error: 'missing stop code' });
  const cached = v0Cache.get(code);
  if (cached && Date.now() - cached.ts < V0_TTL_MS) return cached.data;
  try {
    const url = `http://v0.ovapi.nl/stopareacode/${encodeURIComponent(code)}`;
    const { buffer } = await fetchBuffer(url, { 'Accept': 'application/json' });
    const raw = JSON.parse(buffer.toString('utf-8'));
    const data = normalizeV0Stop(raw, code);
    v0Cache.set(code, { ts: Date.now(), data });
    return data;
  } catch (e: any) {
    if (cached) return { ...cached.data, stale: true, error: e?.message || String(e) };
    return reply.code(502).send({ error: e?.message || String(e) });
  }
});

app.get('/api/v1/ovapi/line/:code', async (req: any, reply) => {
  const code = String(req.params.code || '').trim();
  if (!code) return reply.code(400).send({ error: 'missing line code' });
  const cacheKey = `line:${code}`;
  const cached = v0Cache.get(cacheKey);
  if (cached && Date.now() - cached.ts < V0_TTL_MS) return cached.data;
  try {
    const url = `http://v0.ovapi.nl/line/${encodeURIComponent(code)}`;
    const { buffer } = await fetchBuffer(url, { 'Accept': 'application/json' });
    const raw = JSON.parse(buffer.toString('utf-8'));
    const data = { line: code, raw, generatedAt: new Date().toISOString(), source: 'v0.ovapi.nl' };
    v0Cache.set(cacheKey, { ts: Date.now(), data });
    return data;
  } catch (e: any) {
    if (cached) return { ...cached.data, stale: true, error: e?.message || String(e) };
    return reply.code(502).send({ error: e?.message || String(e) });
  }
});

app.get('/api/v1/ovapi/nearest', async (req: any, reply) => {
  const lat = Number(req.query.lat); const lon = Number(req.query.lon); const name = String(req.query.name || '');
  if (!Number.isFinite(lat) || !Number.isFinite(lon)) return reply.code(400).send({ error: 'lat/lon required' });
  const m = nearestOvapiStopArea(lat, lon, name);
  if (!m) return reply.code(404).send({ error: 'no nearby ovapi stoparea' });
  return { match: m, generatedAt: new Date().toISOString(), source: 'v0.ovapi.nl stopareacode index' };
});

app.get('/api/v1/ovapi/stop-by-location', async (req: any, reply) => {
  const lat = Number(req.query.lat); const lon = Number(req.query.lon); const name = String(req.query.name || '');
  if (!Number.isFinite(lat) || !Number.isFinite(lon)) return reply.code(400).send({ error: 'lat/lon required' });
  const m = nearestOvapiStopArea(lat, lon, name);
  if (!m) return reply.code(404).send({ error: 'no nearby ovapi stoparea' });
  const cached = v0Cache.get(m.code);
  if (cached && Date.now() - cached.ts < V0_TTL_MS) return { ...cached.data, matchedStopArea: m };
  try {
    const url = `http://v0.ovapi.nl/stopareacode/${encodeURIComponent(m.code)}`;
    const { buffer } = await fetchBuffer(url, { 'Accept': 'application/json' });
    const raw = JSON.parse(buffer.toString('utf-8'));
    const data = normalizeV0Stop(raw, m.code);
    v0Cache.set(m.code, { ts: Date.now(), data });
    return { ...data, matchedStopArea: m };
  } catch (e: any) {
    if (cached) return { ...cached.data, stale: true, error: e?.message || String(e), matchedStopArea: m };
    return reply.code(502).send({ error: e?.message || String(e), matchedStopArea: m });
  }
});

app.get('/api/v1/ovapi/tpc/:code/departures', async (req: any, reply) => {
  const code = String(req.params.code || '').trim();
  if (!code) return reply.code(400).send({ error: 'missing code' });
  const cacheKey = `tpcdep:${code}`;
  const cached = v0Cache.get(cacheKey);
  if (cached && Date.now() - cached.ts < V0_TTL_MS) return cached.data;
  try {
    const url = `http://v0.ovapi.nl/tpc/${encodeURIComponent(code)}/departures`;
    const { buffer } = await fetchBuffer(url, { 'Accept': 'application/json' });
    const data = JSON.parse(buffer.toString('utf-8'));
    v0Cache.set(cacheKey, { ts: Date.now(), data });
    return data;
  } catch (e: any) {
    if (cached) return cached.data;
    return reply.code(502).send({ error: e?.message || String(e) });
  }
});

app.get('/api/v1/ovapi/stopareacode/:code/departures', async (req: any, reply) => {
  const code = String(req.params.code || '').trim();
  if (!code) return reply.code(400).send({ error: 'missing code' });
  const cacheKey = `sacdep:${code}`;
  const cached = v0Cache.get(cacheKey);
  if (cached && Date.now() - cached.ts < V0_TTL_MS) return cached.data;
  try {
    const url = `http://v0.ovapi.nl/stopareacode/${encodeURIComponent(code)}/departures`;
    const { buffer } = await fetchBuffer(url, { 'Accept': 'application/json' });
    const data = JSON.parse(buffer.toString('utf-8'));
    v0Cache.set(cacheKey, { ts: Date.now(), data });
    return data;
  } catch (e: any) {
    if (cached) return cached.data;
    return reply.code(502).send({ error: e?.message || String(e) });
  }
});

// drgl.nl adapter (HTML->JSON), cached
const drglCache = new Map<string, { ts: number; data: any }>();
const DRGL_TTL_MS = 30_000;
function stripTags(s:string){ return s.replace(/<[^>]+>/g,' ').replace(/\s+/g,' ').trim(); }
function decodeHtml(s:string){ return s.replace(/&amp;/g,'&').replace(/&quot;/g,'"').replace(/&#39;/g,"'").replace(/&ndash;|&mdash;/g,'-').replace(/&lt;/g,'<').replace(/&gt;/g,'>'); }
async function drglFetch(path: string){
  const key = path;
  const c = drglCache.get(key);
  if (c && Date.now()-c.ts < DRGL_TTL_MS) return c.data;
  const { buffer } = await fetchBuffer(`https://drgl.nl${path}`, { 'Accept': 'text/html' });
  const html = buffer.toString('utf-8');
  drglCache.set(key, { ts: Date.now(), data: html });
  return html;
}
function parseDrglStops(html:string){
  const items:any[]=[];
  const re = /<a href="(\/stop\/[^"]+)"[\s\S]*?<span class="tt-main-stoparea-title">([\s\S]*?)<\/span>[\s\S]*?<b>([\s\S]*?)<\/b>\s*([\s\S]*?)<\/div>/g;
  let m; while((m=re.exec(html))){
    items.push({ stopPath: decodeHtml(m[1]), stopId: decodeHtml(m[1]).split('/').pop(), name: decodeHtml(stripTags(m[2])), type: decodeHtml(stripTags(m[3])), place: decodeHtml(stripTags(m[4])) });
  }
  return items;
}
function parseDrglDepartures(html:string){
  const title = (html.match(/<p class="ttstoparea-title">([\s\S]*?)<\/p>/)||[])[1];
  const items:any[]=[];
  const re = /<a href="(\/journey\/[^"]+)"[\s\S]*?ott-departure-time[^>]*>([\s\S]*?)<\/div>[\s\S]*?ott-linecode[^>]*>([\s\S]*?)<\/div>[\s\S]*?ott-destination">([\s\S]*?)<\/div>[\s\S]*?ott-productcategory">([\s\S]*?)<\/div>/g;
  let m; while((m=re.exec(html))){
    const cat = decodeHtml(stripTags(m[5]));
    const parts = cat.split('•').map(s=>s.trim());
    items.push({ journeyPath: decodeHtml(m[1]), time: decodeHtml(stripTags(m[2])), line: decodeHtml(stripTags(m[3])), destination: decodeHtml(stripTags(m[4])), category: cat, mode: parts[0]||undefined, operator: parts[1]||undefined });
  }
  return { title: title?decodeHtml(stripTags(title)):undefined, departures: items };
}

app.get('/api/v1/drgl/search', async (req:any, reply) => {
  const q = String(req.query.q||req.query.query||'').trim();
  if (!q) return { query:q, stops:[], source:'drgl.nl' };
  try { const html = await drglFetch(`/searchengine?query=${encodeURIComponent(q)}`); return { query:q, stops: parseDrglStops(html), generatedAt:new Date().toISOString(), source:'drgl.nl' }; }
  catch(e:any){ return reply.code(502).send({ error:e?.message||String(e) }); }
});
app.get('/api/v1/drgl/nearby', async (req:any, reply) => {
  const lat = Number(req.query.lat); const lon = Number(req.query.lon);
  if (!Number.isFinite(lat)||!Number.isFinite(lon)) return reply.code(400).send({ error:'lat/lon required' });
  try { const html = await drglFetch(`/proximityradar?latlng=${encodeURIComponent(lat+','+lon)}`); return { lat,lon, stops: parseDrglStops(html), generatedAt:new Date().toISOString(), source:'drgl.nl' }; }
  catch(e:any){ return reply.code(502).send({ error:e?.message||String(e) }); }
});
app.get('/api/v1/drgl/stop/:id', async (req:any, reply) => {
  const id = String(req.params.id||'').trim();
  if (!id) return reply.code(400).send({ error:'missing stop id' });
  const stopPath = id.startsWith('/') ? id : `/stop/${encodeURIComponent(id)}`;
  try { const html = await drglFetch(stopPath); return { stopId:id, ...parseDrglDepartures(html), generatedAt:new Date().toISOString(), source:'drgl.nl' }; }
  catch(e:any){ return reply.code(502).send({ error:e?.message||String(e) }); }
});

// Stops bbox endpoint (static GTFS stops index)
type StopIndexItem = { id: string; name: string; lat: number; lon: number; kind?: string };
let stopsIndex: StopIndexItem[] | null = null;
function getStopsIndex(): StopIndexItem[] {
  if (stopsIndex) return stopsIndex;
  const candidates = [
    process.env.STOPS_DATA_PATH?.trim(),
    './data/stops.json',
    '../webapp/public/data/stops.json',
    './webapp/public/data/stops.json',
  ].filter(Boolean) as string[];
  for (const p of candidates) {
    try {
      const raw = fs.readFileSync(path.resolve(p), 'utf8');
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) { stopsIndex = parsed; return stopsIndex; }
    } catch {}
  }
  stopsIndex = [];
  return stopsIndex;
}

app.get('/api/v1/stops/bbox', async (req, reply) => {
  const q = req.query as any;
  const minLat = Number(q.minLat), minLon = Number(q.minLon), maxLat = Number(q.maxLat), maxLon = Number(q.maxLon);
  const limit = Math.min(Math.max(Number(q.limit) || 2000, 1), 5000);
  if (![minLat,minLon,maxLat,maxLon].every(Number.isFinite)) return reply.code(400).send({ error: 'minLat,minLon,maxLat,maxLon required' });
  const all = getStopsIndex();
  const out: StopIndexItem[] = [];
  for (let i = 0; i < all.length && out.length < limit; i++) {
    const s = all[i];
    if (s.lat < minLat || s.lat > maxLat || s.lon < minLon || s.lon > maxLon) continue;
    out.push(s);
  }
  reply.header('Cache-Control', 'public, max-age=300').send({ stops: out, count: out.length, total: all.length });
});

app.get('/api/v1/tiles/carto/:style/:z/:x/:y', async (req, reply) => {
  const { style, z, x, y } = req.params as { style: string; z: string; x: string; y: string };
  const allowed = new Set(['dark_all', 'dark_nolabels', 'light_all', 'light_nolabels', 'rastertiles/voyager', 'rastertiles/voyager_nolabels']);
  if (!allowed.has(style)) return reply.code(400).send({ error: 'style not allowed' });
  if (!/^\d+$/.test(z) || !/^\d+$/.test(x) || !/^\d+(@\d+x)?\.png$/.test(y)) return reply.code(400).send({ error: 'invalid tile coords' });
  const key = process.env.CARTO_API_KEY?.trim();
  const upstream = `https://basemaps.cartocdn.com/${style}/${z}/${x}/${y}${key ? `?api_key=${encodeURIComponent(key)}` : ''}`;
  try {
    const r = await fetch(upstream);
    if (!r.ok) return reply.code(r.status).send();
    const buf = Buffer.from(await r.arrayBuffer());
    reply.header('Content-Type', r.headers.get('content-type') || 'image/png');
    reply.header('Cache-Control', 'public, max-age=86400');
    return reply.send(buf);
  } catch {
    return reply.code(502).send({ error: 'tile upstream failed' });
  }
});

app.listen({ port: PORT, host: HOST }).catch((err) => { app.log.error(err); process.exit(1); });
