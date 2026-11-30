import Fastify from 'fastify';
import cors from '@fastify/cors';
import 'dotenv/config';

const app = Fastify({ logger: true });
await app.register(cors, { origin: process.env.CORS_ORIGINS?.split(',').map(s => s.trim()).filter(Boolean) ?? false });

const PORT = Number(process.env.BACKEND_PORT || 3000);
const HOST = process.env.BACKEND_HOST || '0.0.0.0';

function delijnHeaders(): Record<string, string> {
  const key = process.env.DELIJN_API_KEY?.trim();
  return key ? { 'Ocp-Apim-Subscription-Key': key, 'Accept': 'application/x-protobuf,application/octet-stream,*/*' } : {};
}

function delijnStaticHeaders(): Record<string, string> {
  const key = (process.env.DELIJN_STATIC_API_KEY || process.env.DELIJN_API_KEY)?.trim();
  return key ? { 'Ocp-Apim-Subscription-Key': key, 'Accept': 'application/zip,application/octet-stream,*/*' } : {};
}

async function fetchBuffer(url: string, headers: Record<string,string> = {}) {
  const res = await fetch(url, { headers: { 'User-Agent': 'DDA-Live-Transit-Backend/1.0', ...headers } });
  if (!res.ok) throw new Error(`Upstream ${res.status} ${res.statusText}`);
  const ab = await res.arrayBuffer();
  return { buffer: Buffer.from(ab), contentType: res.headers.get('content-type') || 'application/octet-stream', status: res.status };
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

app.get('/api/v1/vehicles', async () => ({ vehicles: [], note: 'Use /api/v1/feeds/* for raw GTFS-RT proxy; aggregation pending' }));
app.get('/api/v1/routes', async () => ({ routes: [] }));
app.get('/api/v1/stops', async () => ({ stops: [] }));
app.get('/api/v1/alerts', async () => ({ alerts: [] }));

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

app.listen({ port: PORT, host: HOST }).catch((err) => { app.log.error(err); process.exit(1); });
