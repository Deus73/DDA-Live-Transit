import Fastify from 'fastify';
import cors from '@fastify/cors';
import 'dotenv/config';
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

function delijnHeaders(): Record<string, string> {
  const key = process.env.DELIJN_API_KEY?.trim();
  return key ? { 'Ocp-Apim-Subscription-Key': key, 'Accept': 'application/x-protobuf,application/octet-stream,*/*' } : {};
}
function delijnStaticHeaders(): Record<string, string> {
  const key = (process.env.DELIJN_STATIC_API_KEY || process.env.DELIJN_API_KEY)?.trim();
  return key ? { 'Ocp-Apim-Subscription-Key': key, 'Accept': 'application/zip,application/octet-stream,*/*' } : {};
}

async function fetchBuffer(url: string, headers: Record<string,string> = {}) {
  const res = await fetch(url, { headers: { 'User-Agent': 'DDA-Live-Transit/1.0 (+https://transit.dda.network; contact: info@digitaldopeadvisors.com)', ...headers } });
  if (!res.ok) throw new Error(`Upstream ${res.status} ${res.statusText}`);
  const ab = await res.arrayBuffer();
  return { buffer: Buffer.from(ab), contentType: res.headers.get('content-type') || 'application/octet-stream', status: res.status };
}

async function getVehicles(source: 'ovapi'|'delijn') {
  const key = source;
  const cached = vehicleCache.get(key);
  if (cached && Date.now() - cached.ts < TTL_MS) return { vehicles: cached.data, stale: false };
  try {
    if (source === 'ovapi') {
      const { buffer } = await fetchBuffer('https://gtfs.ovapi.nl/nl/vehiclePositions.pb');
      const vehicles = parseVehiclePositions(new Uint8Array(buffer), 'OVapi-NL');
      vehicleCache.set(key, { ts: Date.now(), data: vehicles });
      return { vehicles, stale: false };
    } else {
      const url = process.env.DELIJN_VEHICLE_POSITIONS_URL?.trim();
      if (!url) return { vehicles: cached?.data ?? [], stale: true, error: 'DELIJN_VEHICLE_POSITIONS_URL not configured' };
      const { buffer } = await fetchBuffer(url, delijnHeaders());
      const vehicles = parseVehiclePositions(new Uint8Array(buffer), 'DeLijn');
      vehicleCache.set(key, { ts: Date.now(), data: vehicles });
      return { vehicles, stale: false };
    }
  } catch (e: any) {
    return { vehicles: cached?.data ?? [], stale: true, error: e?.message || String(e) };
  }
}

async function getAlerts(source: 'ovapi'|'delijn') {
  const key = source;
  const cached = alertCache.get(key);
  if (cached && Date.now() - cached.ts < TTL_MS) return { alerts: cached.data, stale: false };
  try {
    if (source === 'ovapi') {
      const { buffer } = await fetchBuffer('https://gtfs.ovapi.nl/nl/alerts.pb');
      const alerts = parseAlerts(new Uint8Array(buffer), 'OVapi-NL');
      alertCache.set(key, { ts: Date.now(), data: alerts });
      return { alerts, stale: false };
    } else {
      const url = process.env.DELIJN_ALERTS_URL?.trim();
      if (!url) return { alerts: cached?.data ?? [], stale: true, error: 'DELIJN_ALERTS_URL not configured' };
      const { buffer } = await fetchBuffer(url, delijnHeaders());
      const alerts = parseAlerts(new Uint8Array(buffer), 'DeLijn');
      alertCache.set(key, { ts: Date.now(), data: alerts });
      return { alerts, stale: false };
    }
  } catch (e: any) {
    return { alerts: cached?.data ?? [], stale: true, error: e?.message || String(e) };
  }
}

app.get('/api/v1/health', async () => ({ status: 'ok', time: new Date().toISOString() }));

app.get('/api/v1/providers', async () => ([
  { id: 'ovapi-nl', name: 'OVapi NL', type: 'gtfs-rt', enabled: true },
  { id: 'delijn', name: 'De Lijn', type: 'gtfs-rt', enabled: Boolean(process.env.DELIJN_API_KEY && process.env.DELIJN_VEHICLE_POSITIONS_URL) }
]));

app.get('/api/v1/providers/status', async () => ({
  providers: [
    { id: 'ovapi-nl', configured: true, url: 'https://gtfs.ovapi.nl/nl/vehiclePositions.pb' },
    { id: 'delijn', configured: Boolean(process.env.DELIJN_API_KEY && process.env.DELIJN_VEHICLE_POSITIONS_URL), hasTripUpdates: Boolean(process.env.DELIJN_TRIP_UPDATES_URL), hasAlerts: Boolean(process.env.DELIJN_ALERTS_URL), hasStatic: Boolean(process.env.DELIJN_STATIC_GTFS_URL) }
  ],
  generatedAt: new Date().toISOString()
}));

// JSON aggregation endpoints for webapp / lightweight clients
app.get('/api/v1/transit/vehicles', async () => {
  const [ovapi, delijn] = await Promise.all([getVehicles('ovapi'), getVehicles('delijn')]);
  return {
    vehicles: [...ovapi.vehicles, ...delijn.vehicles],
    sources: {
      ovapi: { count: ovapi.vehicles.length, stale: ovapi.stale, error: ovapi.error },
      delijn: { count: delijn.vehicles.length, stale: delijn.stale, error: delijn.error },
    },
    generatedAt: new Date().toISOString(),
  };
});

app.get('/api/v1/transit/alerts', async () => {
  const [ovapi, delijn] = await Promise.all([getAlerts('ovapi'), getAlerts('delijn')]);
  return {
    alerts: [...ovapi.alerts, ...delijn.alerts],
    sources: {
      ovapi: { count: ovapi.alerts.length, stale: ovapi.stale, error: ovapi.error },
      delijn: { count: delijn.alerts.length, stale: delijn.stale, error: delijn.error },
    },
    generatedAt: new Date().toISOString(),
  };
});

app.get('/api/v1/transit/status', async () => {
  const [v, a] = await Promise.all([getVehicles('ovapi'), getAlerts('ovapi')]);
  const [dv, da] = await Promise.all([getVehicles('delijn'), getAlerts('delijn')]);
  return { ok: true, ovapi: { vehicles: v.vehicles.length, stale: v.stale }, delijn: { vehicles: dv.vehicles.length, stale: dv.stale }, generatedAt: new Date().toISOString() };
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
  const { buffer, contentType } = await fetchBuffer(url, delijnHeaders());
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/delijn/trip-updates', async (_req, reply) => {
  const url = process.env.DELIJN_TRIP_UPDATES_URL?.trim();
  if (!url) return reply.code(503).send({ error: 'DELIJN_TRIP_UPDATES_URL not configured' });
  const { buffer, contentType } = await fetchBuffer(url, delijnHeaders());
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/delijn/alerts', async (_req, reply) => {
  const url = process.env.DELIJN_ALERTS_URL?.trim();
  if (!url) return reply.code(503).send({ error: 'DELIJN_ALERTS_URL not configured' });
  const { buffer, contentType } = await fetchBuffer(url, delijnHeaders());
  reply.header('Content-Type', contentType).send(buffer);
});
app.get('/api/v1/feeds/delijn/static', async (_req, reply) => {
  const url = process.env.DELIJN_STATIC_GTFS_URL?.trim();
  if (!url) return reply.code(503).send({ error: 'DELIJN_STATIC_GTFS_URL not configured' });
  const { buffer, contentType } = await fetchBuffer(url, delijnStaticHeaders());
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

// v0.ovapi.nl adapter - live pass info per stop area, cached
const v0Cache = new Map<string, { ts: number; data: any }>();
const V0_TTL_MS = 30_000;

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

app.listen({ port: PORT, host: HOST }).catch((err) => { app.log.error(err); process.exit(1); });
