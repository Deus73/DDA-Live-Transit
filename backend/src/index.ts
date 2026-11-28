import Fastify from 'fastify';
import cors from '@fastify/cors';
import 'dotenv/config';

const app = Fastify({ logger: true });
await app.register(cors, { origin: process.env.CORS_ORIGINS?.split(',') ?? false });

app.get('/api/v1/health', async () => ({ status: 'ok', time: new Date().toISOString() }));
app.get('/api/v1/providers', async () => ([
  { id: 'ovapi-nl', name: 'OVapi NL', type: 'gtfs-rt', enabled: true },
  { id: 'delijn', name: 'De Lijn', type: 'gtfs-rt', enabled: Boolean(process.env.DELIJN_API_KEY) }
]));
app.get('/api/v1/providers/status', async () => ({ providers: [], generatedAt: new Date().toISOString() }));
app.get('/api/v1/vehicles', async () => ({ vehicles: [], note: 'Backend aggregation endpoint - configure providers' }));
app.get('/api/v1/routes', async () => ({ routes: [] }));
app.get('/api/v1/stops', async () => ({ stops: [] }));
app.get('/api/v1/alerts', async () => ({ alerts: [] }));

const port = Number(process.env.BACKEND_PORT || 3000);
const host = process.env.BACKEND_HOST || '0.0.0.0';
app.listen({ port, host }).catch((err) => { app.log.error(err); process.exit(1); });
