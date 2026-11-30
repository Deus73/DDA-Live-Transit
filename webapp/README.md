# DDA Live Transit Webapp

MVP webapp voor dezelfde live transit data als de Android app.

## Lokaal

```bash
cd webapp
bun install
cp .env.example .env
bun run dev
```

Zet `VITE_API_BASE` naar de backend URL, bv. `https://api-transit.digitaldopeadvisors.com` of lokaal `http://localhost:3000`.

## Deploy

- Build: `bun run build`
- Host `webapp/dist` als statische site op `transit.digitaldopeadvisors.com`
- Backend draait apart en moet CORS toestaan voor het webapp-domein.
