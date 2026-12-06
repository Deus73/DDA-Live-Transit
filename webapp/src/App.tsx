import { useEffect, useRef, useState } from 'react'
import maplibregl, { GeoJSONSource } from 'maplibre-gl'

type Vehicle = { id:string; operator:string; lineNumber?:string; latitude:number; longitude:number; bearing?:number; nextStop?:string; lastUpdateEpochSeconds?:number; positionType?:string; routeId?:string; tripId?:string; destination?:string }
type Lang = 'nl'|'en'|'fr'|'de'|'es'|'pl'|'it'|'ro'|'ru'|'ar'

const I18N: Record<Lang, Record<string,string>> = {
  nl: { app:'DDA Live Transit', vehicles:'voertuigen', loading:'Laden...', error:'Fout', refresh:'Vernieuw', sat:'Sat', loc:'Locatie', fit:'Fit', stops:'Haltes', routes:'Routes', trails:'Trajecten', nearby:'Nabij', filter:'Filter lijn/operator...', noDep:'Geen vertrektijden', follow:'Volg live', stopFollow:'Stop volgen', close:'Sluit', nextStop:'halte', privacy:'Privacy', noNearby:'Geen nabijgelegen haltes gevonden', locDenied:'Locatie geweigerd', locNA:'Geolocatie niet beschikbaar' , followLine:'Volg live bus op lijn', noBusLine:'Geen bus nu actief op deze lijn'},
  en: { app:'DDA Live Transit', vehicles:'vehicles', loading:'Loading...', error:'Error', refresh:'Refresh', sat:'Sat', loc:'Location', fit:'Fit', stops:'Stops', routes:'Routes', trails:'Trails', nearby:'Nearby', filter:'Filter line/operator...', noDep:'No departures', follow:'Follow live', stopFollow:'Stop following', close:'Close', nextStop:'stop', privacy:'Privacy', noNearby:'No nearby stops found', locDenied:'Location denied', locNA:'Geolocation unavailable' , followLine:'Follow live bus on line', noBusLine:'No active bus on this line right now'},
  fr: { app:'DDA Live Transit', vehicles:'véhicules', loading:'Chargement...', error:'Erreur', refresh:'Actualiser', sat:'Sat', loc:'Position', fit:'Fit', stops:'Arrêts', routes:'Lignes', trails:'Trajets', nearby:'Proche', filter:'Filtrer ligne/opérateur...', noDep:'Aucun départ', follow:'Suivre', stopFollow:'Arrêter', close:'Fermer', nextStop:'arrêt', privacy:'Confidentialité', noNearby:'Aucun arrêt proche', locDenied:'Position refusée', locNA:'Géolocalisation indisponible' , followLine:'Suivre le bus en direct sur la ligne', noBusLine:'Aucun bus actif sur cette ligne'},
  de: { app:'DDA Live Transit', vehicles:'Fahrzeuge', loading:'Laden...', error:'Fehler', refresh:'Aktualisieren', sat:'Sat', loc:'Standort', fit:'Fit', stops:'Haltestellen', routes:'Routen', trails:'Spuren', nearby:'Nah', filter:'Linie/Betreiber filtern...', noDep:'Keine Abfahrten', follow:'Live folgen', stopFollow:'Stoppen', close:'Schließen', nextStop:'Haltestelle', privacy:'Datenschutz', noNearby:'Keine Haltestellen in der Nähe', locDenied:'Standort verweigert', locNA:'Geolokalisierung nicht verfügbar' , followLine:'Bus live folgen auf Linie', noBusLine:'Kein aktiver Bus auf dieser Linie'},
  es: { app:'DDA Live Transit', vehicles:'vehículos', loading:'Cargando...', error:'Error', refresh:'Actualizar', sat:'Sat', loc:'Ubicación', fit:'Ajustar', stops:'Paradas', routes:'Rutas', trails:'Trayectos', nearby:'Cerca', filter:'Filtrar línea/operador...', noDep:'Sin salidas', follow:'Seguir', stopFollow:'Dejar de seguir', close:'Cerrar', nextStop:'parada', privacy:'Privacidad', noNearby:'No hay paradas cercanas', locDenied:'Ubicación denegada', locNA:'Geolocalización no disponible' , followLine:'Seguir bus en vivo en línea', noBusLine:'Ningún bus activo en esta línea'},
  pl: { app:'DDA Live Transit', vehicles:'pojazdy', loading:'Ładowanie...', error:'Błąd', refresh:'Odśwież', sat:'Sat', loc:'Lokalizacja', fit:'Dopasuj', stops:'Przystanki', routes:'Trasy', trails:'Ślady', nearby:'W pobliżu', filter:'Filtruj linię/operatora...', noDep:'Brak odjazdów', follow:'Śledź', stopFollow:'Zatrzymaj', close:'Zamknij', nextStop:'przystanek', privacy:'Prywatność', noNearby:'Brak przystanków w pobliżu', locDenied:'Lokalizacja odmówiona', locNA:'Geolokalizacja niedostępna' , followLine:'Śledź autobus na żywo na linii', noBusLine:'Brak aktywnego autobusu na tej linii'},
  it: { app:'DDA Live Transit', vehicles:'veicoli', loading:'Caricamento...', error:'Errore', refresh:'Aggiorna', sat:'Sat', loc:'Posizione', fit:'Adatta', stops:'Fermate', routes:'Percorsi', trails:'Tracce', nearby:'Vicino', filter:'Filtra linea/operatore...', noDep:'Nessuna partenza', follow:'Segui live', stopFollow:'Smetti', close:'Chiudi', nextStop:'fermata', privacy:'Privacy', noNearby:'Nessuna fermata vicina', locDenied:'Posizione negata', locNA:'Geolocalizzazione non disponibile' , followLine:'Segui bus live sulla linea', noBusLine:'Nessun bus attivo su questa linea'},
  ro: { app:'DDA Live Transit', vehicles:'vehicule', loading:'Se încarcă...', error:'Eroare', refresh:'Reîmprospătează', sat:'Sat', loc:'Locație', fit:'Potrivește', stops:'Stații', routes:'Rute', trails:'Urme', nearby:'Aproape', filter:'Filtrează linie/operator...', noDep:'Fără plecări', follow:'Urmărește', stopFollow:'Oprește', close:'Închide', nextStop:'stație', privacy:'Confidențialitate', noNearby:'Nicio stație în apropiere', locDenied:'Locație refuzată', locNA:'Geolocalizare indisponibilă' , followLine:'Urmărește autobuzul live pe linia', noBusLine:'Niciun autobuz activ pe această linie'},
  ru: { app:'DDA Live Transit', vehicles:'транспорт', loading:'Загрузка...', error:'Ошибка', refresh:'Обновить', sat:'Спутник', loc:'Место', fit:'Вписать', stops:'Остановки', routes:'Маршруты', trails:'Следы', nearby:'Рядом', filter:'Фильтр линии/оператора...', noDep:'Нет отправлений', follow:'Следить', stopFollow:'Стоп', close:'Закрыть', nextStop:'остановка', privacy:'Конфиденциальность', noNearby:'Остановок рядом нет', locDenied:'Геолокация запрещена', locNA:'Геолокация недоступна' , followLine:'Следить за автобусом на линии', noBusLine:'Нет активного автобуса на этой линии'},
  ar: { app:'DDA Live Transit', vehicles:'مركبات', loading:'جار التحميل...', error:'خطأ', refresh:'تحديث', sat:'قمر', loc:'الموقع', fit:'ملاءمة', stops:'محطات', routes:'مسارات', trails:'آثار', nearby:'قريب', filter:'تصفية الخط/المشغل...', noDep:'لا توجد مواعيد', follow:'تتبع مباشر', stopFollow:'إيقاف', close:'إغلاق', nextStop:'محطة', privacy:'الخصوصية', noNearby:'لا توجد محطات قريبة', locDenied:'تم رفض الموقع', locNA:'تحديد الموقع غير متاح' , followLine:'تتبع الحافلة مباشرة على الخط', noBusLine:'لا توجد حافلة نشطة على هذا الخط'},
}

const LANGS: {k:Lang,flag:string}[] = [
  {k:'nl',flag:'🇳🇱'},{k:'en',flag:'🇬🇧'},{k:'fr',flag:'🇫🇷'},{k:'de',flag:'🇩🇪'},{k:'es',flag:'🇪🇸'},
  {k:'pl',flag:'🇵🇱'},{k:'it',flag:'🇮🇹'},{k:'ro',flag:'🇷🇴'},{k:'ru',flag:'🇷🇺'},{k:'ar',flag:'🇸🇦'},
]

const API = import.meta.env.VITE_API_BASE || (typeof window !== 'undefined' && window.location.hostname === 'transit.dda.network' ? 'https://api.transit.dda.network' : 'http://localhost:3000')
const OSM: any = { version: 8, glyphs: 'https://fonts.openmaptiles.org/{fontstack}/{range}.pbf', sources: { osm: { type: 'raster', tiles: ['https://tile.openstreetmap.org/{z}/{x}/{y}.png'], tileSize: 256, attribution: '© OpenStreetMap' } }, layers: [{ id:'osm', type:'raster', source:'osm' }] }
const SAT: any = { version: 8, glyphs: 'https://fonts.openmaptiles.org/{fontstack}/{range}.pbf', sources: { sat: { type: 'raster', tiles: ['https://services.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}'], tileSize: 256, attribution: 'Tiles © Esri' } }, layers: [{ id:'sat', type:'raster', source:'sat' }] }

export default function App() {
  const mapRef = useRef<maplibregl.Map|null>(null)
  const divRef = useRef<HTMLDivElement|null>(null)
  const [vehicles, setVehicles] = useState<Vehicle[]>([])
  const [filter, setFilter] = useState('')
  const [status, setStatus] = useState('')
  const [selected, setSelected] = useState<Vehicle|null>(null)
  const [followId, setFollowId] = useState<string|null>(null)
  const [sat, setSat] = useState(false)
  const [autoFit, setAutoFit] = useState(true)
  const [panelSize, setPanelSize] = useState(0)
  const [showStops, setShowStops] = useState(true)
  const [showRoutes, setShowRoutes] = useState(true)
  const [showTrails, setShowTrails] = useState(false)
  const [selectedStop, setSelectedStop] = useState<any|null>(null)
  const [stopDepartures, setStopDepartures] = useState<any[]>([])
  const [nearbyResults, setNearbyResults] = useState<any[]>([])
  const [busAlarm, setBusAlarm] = useState<{line:string,dest:string,time:string,stop:string} | null>(null)
  const [alarmRinging, setAlarmRinging] = useState(false)
  const [lang, setLang] = useState<Lang>(() => (localStorage.getItem('dda-lang') as Lang) || 'nl')

  const [clock, setClock] = useState(new Date())
  const [menu, setMenu] = useState<'lijnen'|'haltes'|'taxis'|'plan'|'nabij'|'instellingen'>('haltes')
  const [planDest, setPlanDest] = useState('')
  const [manualLoc, setManualLoc] = useState<{lat:number,lon:number}|null>(null)
  const [pickMode, setPickMode] = useState(false)
  const pickModeRef = useRef(false)
  useEffect(() => { pickModeRef.current = pickMode }, [pickMode])

  const didFit = useRef(false)
  const routeShapesRef = useRef<any | null>(null)
  const stopRoutesRef = useRef<any | null>(null)
  const trailsRef = useRef<Record<string, [number,number][]>>({})
  const vehiclesRef = useRef<Vehicle[]>([])
  const stopsReqRef = useRef(0)
  const t = (k:string) => I18N[lang][k] || I18N.nl[k] || k

  useEffect(() => { localStorage.setItem('dda-lang', lang); document.documentElement.lang = lang; document.documentElement.dir = lang === 'ar' ? 'rtl' : 'ltr' }, [lang])
  useEffect(() => { const id = setInterval(() => setClock(new Date()), 1000); return () => clearInterval(id) }, [])
  useEffect(() => { setStatus(t('loading')) }, [lang])

  useEffect(() => {
    if (!divRef.current || mapRef.current) return
    const map = new maplibregl.Map({ container: divRef.current, style: OSM, center: [3.55, 51.25], zoom: 10 })
    map.addControl(new maplibregl.NavigationControl({ showCompass: true }), 'top-right')
    map.on('load', async () => {
      await loadIcons(map)
      addVehicleLayers(map)
      loadStops()
      if (navigator.geolocation) {
        navigator.geolocation.getCurrentPosition((pos) => {
          map.flyTo({ center: [pos.coords.longitude, pos.coords.latitude], zoom: 13, duration: 1200 })
        }, () => {}, { enableHighAccuracy: true, timeout: 8000 })
      }
    })
    map.on('moveend', () => syncStopsByBounds())
    mapRef.current = map
    return () => { map.remove(); mapRef.current = null }
  }, [])

  async function loadIcons(map: maplibregl.Map) {
    const loadIcon = async (name: string, url: string) => { try { const img = await map.loadImage(url); if (!map.hasImage(name)) map.addImage(name, img.data, { pixelRatio: 2 }); } catch {} }
    await Promise.all([
      loadIcon('bus-delijn','/icons/bus-delijn.png'), loadIcon('bus-zeeland','/icons/bus-zeeland.png'),
      loadIcon('train-ns-intercity','/icons/train-ns-intercity.png'), loadIcon('train-ns-sprinter','/icons/train-ns-sprinter.png'),
      loadIcon('train-arriva','/icons/train-arriva.png'), loadIcon('train-generic','/icons/train-generic.png'),
      loadIcon('station-major','/icons/station-major.png'), loadIcon('station-minor','/icons/station-minor.png'),
      loadIcon('stop-flag','/icons/stop-flag.png'),
    ])
  }

  useEffect(() => {
    const map = mapRef.current; if (!map) return
    const center = map.getCenter(); const zoom = map.getZoom()
    map.setStyle(sat ? SAT : OSM)
    map.once('style.load', async () => {
      await loadIcons(map)
      addVehicleLayers(map); syncData(map); loadStops()
    })
    map.jumpTo({ center, zoom })
  }, [sat])

  function addVehicleLayers(map: maplibregl.Map) {
    if (map.getSource('vehicles')) return
    map.addSource('vehicles', { type:'geojson', data: empty(), cluster:true, clusterRadius:30, clusterMaxZoom:10 } as any)
    map.addSource('nearby-stops', { type:'geojson', data: empty() } as any)
    map.addSource('walk-route', { type:'geojson', data: empty() } as any)
    map.addSource('stops', { type:'geojson', data: empty() } as any)
    map.addSource('route-shapes', { type:'geojson', data: empty() } as any)
    map.addSource('trails', { type:'geojson', data: empty() } as any)
    map.addLayer({ id:'clusters', type:'circle', source:'vehicles', filter:['has','point_count'], paint:{'circle-color':'#6A1B9A','circle-radius':20,'circle-opacity':0.85} })
    map.addLayer({ id:'cluster-count', type:'symbol', source:'vehicles', filter:['has','point_count'], layout:{'text-field':['get','point_count_abbreviated'],'text-size':12,'text-font':['Noto Sans Regular']}, paint:{'text-color':'#fff'} })
    map.addLayer({ id:'unclustered', type:'symbol', source:'vehicles', filter:['!', ['has','point_count']], layout:{
      'icon-image': ['case',
        ['any', ['==',['get','vehicleType'],'TRAIN'], ['==',['get','operator'],'NS'], ['==',['get','operator'],'TRAIN']], ['case',
          ['in','SPR',['to-string',['get','line']]], 'train-ns-sprinter',
          ['in','IC',['to-string',['get','line']]], 'train-ns-intercity',
          ['==',['get','operator'],'Arriva'], 'train-arriva',
          'train-generic'],
        ['==',['get','operator'],'DeLijn'], 'bus-delijn',
        'bus-zeeland'],
      'icon-size': ['interpolate',['linear'],['zoom'],8,0.07,11,0.10,13,0.14,15,0.18,18,0.24],
      'icon-rotate': ['coalesce',['get','bearing'],0],
      'icon-rotation-alignment':'map','icon-allow-overlap':true,'icon-ignore-placement':true,
      'text-field':['get','line'],'text-size':11,'text-offset':[0,1.8],'text-anchor':'top','text-font':['Noto Sans Regular']
    }, paint:{ 'text-color':'#fff','text-halo-color':['case',['==',['get','operator'],'DeLijn'],'#7A5A00','#1B5E20'],'text-halo-width':1.5, 'icon-opacity':['case',['==',['get','selected'],true],1,0.95] } })
    map.addLayer({ id:'route-shapes-line', type:'line', source:'route-shapes', paint:{ 'line-color':'#1976D2','line-width':4,'line-opacity':0.75 } })
    map.addLayer({ id:'trails-line', type:'line', source:'trails', paint:{ 'line-color':['coalesce',['get','color'],'#7B1FA2'],'line-width':3,'line-opacity':0.55 } })
    map.addLayer({ id:'walk-route-line', type:'line', source:'walk-route', paint:{ 'line-color':'#1565C0','line-width':5,'line-opacity':0.9,'line-dasharray':[1.5,1.2] } })
    ensureStopFlag(map)
    map.addLayer({ id:'stops-circle', type:'symbol', source:'stops', filter:['!=',['get','kind'],'train'], layout:{ 'icon-image':'stop-flag', 'icon-size':['interpolate',['linear'],['zoom'],5,0.22,8,0.40,11,0.55,14,0.72], 'icon-anchor':'bottom', 'icon-allow-overlap':true,'icon-ignore-placement':true, 'text-field':['get','name'], 'text-size':['interpolate',['linear'],['zoom'],10,0,11,9,14,11], 'text-offset':[0,0.5], 'text-anchor':'top', 'text-font':['Noto Sans Regular'], 'text-optional':true }, paint:{ 'text-color':'#fff','text-halo-color':'#263238','text-halo-width':1.1 } })
    map.addLayer({ id:'stations-icon', type:'symbol', source:'stops', filter:['==',['get','kind'],'train'], layout:{ 'icon-image':'station-major','icon-size':['interpolate',['linear'],['zoom'],6,0.08,10,0.14,14,0.22],'icon-allow-overlap':true,'text-field':['get','name'],'text-size':10,'text-offset':[0,1.6],'text-anchor':'top','text-font':['Noto Sans Regular'],'text-optional':true }, paint:{ 'text-color':'#fff','text-halo-color':'#263238','text-halo-width':1.1 } })
    map.addLayer({ id:'nearby-stops-circle', type:'circle', source:'nearby-stops', paint:{ 'circle-color':['case',['==',['get','nearest'],true],'#1565C0','#F57C00'],'circle-radius':['case',['==',['get','nearest'],true],11,8],'circle-stroke-color':'#fff','circle-stroke-width':2 } })
    map.addLayer({ id:'nearby-stops-label', type:'symbol', source:'nearby-stops', layout:{ 'text-field':['concat',['get','marker'],' ',['get','name']],'text-size':11,'text-offset':[0,1.8],'text-anchor':'top','text-font':['Noto Sans Regular'],'text-allow-overlap':true }, paint:{ 'text-color':'#fff','text-halo-color':'#263238','text-halo-width':1.2 } })

    map.on('click','unclustered',(e:any)=>{ const f=e.features?.[0]; const id=f?.properties?.id; if(!id) return; const veh = vehiclesRef.current.find(v=>v.id===id)||null; setSelected(p=>{ const next=p?.id===id?null:veh; setFollowId(next?next.id:null); return next }); })
    map.on('click','clusters',(e:any)=>{ const features=map.queryRenderedFeatures(e.point,{layers:['clusters']}); const clusterId=features[0]?.properties?.cluster_id; const src=map.getSource('vehicles') as GeoJSONSource; if(clusterId==null) return; src.getClusterExpansionZoom(clusterId).then((zoom)=>{ const geom:any=features[0].geometry; map.easeTo({center:geom.coordinates,zoom}); }).catch(()=>{}); })
    map.on('mouseenter','unclustered',()=>{ map.getCanvas().style.cursor='pointer' })
    map.on('mouseleave','unclustered',()=>{ map.getCanvas().style.cursor='' })
    const onStopClick = async (e:any) => {
      const f = e.features?.[0]; if (!f) return
      const p = f.properties || {}
      const name = p.name || 'Halte'
      const coords = (f.geometry as any)?.coordinates
      setSelectedStop({ name, stopId: p.id || '' })
      setStopDepartures([])
      if (coords) {
        try {
          const r = await fetch(`${API}/api/v1/ovapi/stop-by-location?lat=${coords[1]}&lon=${coords[0]}&name=${encodeURIComponent(name)}`)
          const j = await r.json()
          const passes = (j.passes || []).slice(0, 8).map((p:any)=>({ time:(p.expectedDeparture||p.expectedArrival||p.targetDeparture||'').slice(11,16), line:p.lineNumber, destination:p.destination }))
          if (passes.length) setStopDepartures(passes)
          else {
            const dr = await fetch(`${API}/api/v1/drgl/nearby?lat=${coords[1]}&lon=${coords[0]}`)
            const dj = await dr.json()
            const sid = dj.stops?.[0]?.stopId
            if (sid) { const sr = await fetch(`${API}/api/v1/drgl/stop/${encodeURIComponent(sid)}`); const sj = await sr.json(); setStopDepartures((sj.departures||[]).slice(0,8)) }
          }
        } catch {}
        try {
          if (!stopRoutesRef.current) { const rr = await fetch('/data/stop-routes.json'); stopRoutesRef.current = await rr.json() }
          const lines: string[] = (stopRoutesRef.current?.[p.id] || []).slice(0, 6)
          const feats:any[] = []
          for (const ln of lines) {
            const shapes = await getRouteShapesForLine(String(ln))
            shapes.forEach((s:any)=>feats.push({ type:'Feature', geometry:{ type:'LineString', coordinates:s.coords }, properties:{ name:s.name||'' } }))
          }
          const src = mapRef.current?.getSource('route-shapes') as GeoJSONSource | undefined
          src?.setData({ type:'FeatureCollection', features: feats } as any)
        } catch {}
      }
    }
    map.on('click','stops-circle', onStopClick)
    map.on('click','stations-icon', onStopClick)
    map.on('mouseenter','stops-circle',()=>{ map.getCanvas().style.cursor='pointer' })
    map.on('mouseleave','stops-circle',()=>{ map.getCanvas().style.cursor='' })
  }

  function ensureStopFlag(map: maplibregl.Map) {
    if (map.hasImage('stop-flag')) return
    const c = document.createElement('canvas'); c.width = 64; c.height = 80;
    const ctx = c.getContext('2d')!
    ctx.strokeStyle = '#fff'; ctx.lineWidth = 4; ctx.beginPath(); ctx.moveTo(32,28); ctx.lineTo(32,74); ctx.stroke()
    ctx.fillStyle = '#FF6D00'; ctx.beginPath(); ctx.arc(32,22,18,0,Math.PI*2); ctx.fill()
    ctx.strokeStyle = '#fff'; ctx.lineWidth = 3; ctx.stroke()
    ctx.fillStyle = '#fff'; ctx.beginPath(); ctx.moveTo(34,10); ctx.lineTo(54,16); ctx.lineTo(34,22); ctx.closePath(); ctx.fill()
    ctx.beginPath(); ctx.arc(32,22,5,0,Math.PI*2); ctx.fill()
    map.addImage('stop-flag', ctx.getImageData(0,0,64,80), { pixelRatio: 2 })
  }

  useEffect(() => { vehiclesRef.current = vehicles; syncData() }, [vehicles, filter, selected, showTrails])

  useEffect(() => {
    if (!followId) return
    const v = vehicles.find(x => x.id === followId)
    const map = mapRef.current
    if (v && map) map.easeTo({ center: [v.longitude, v.latitude], zoom: Math.max(map.getZoom(), 14), duration: 600 })
  }, [vehicles, followId])

  useEffect(() => {
    const map = mapRef.current
    if (!map) return
    if (!selected) return
    const line = selected.lineNumber || selected.routeId || ''
    if (!line) return
    let cancelled = false
    ;(async () => {
      const shapes = await getRouteShapesForLine(String(line))
      if (cancelled || !shapes.length) return
      const feats = shapes.map((s:any) => ({ type:'Feature', geometry:{ type:'LineString', coordinates:s.coords }, properties:{ name:s.name||'' } }))
      const src = map.getSource('route-shapes') as GeoJSONSource | undefined
      src?.setData({ type:'FeatureCollection', features: feats } as any)
      const b = new maplibregl.LngLatBounds()
      shapes.forEach((s:any) => (s.coords||[]).forEach((c:any) => b.extend(c)))
      if (!b.isEmpty()) map.fitBounds(b, { padding: 60, maxZoom: 14, duration: 700 })
    })()
    return () => { cancelled = true }
  }, [selected?.id])

  useEffect(() => {
    const map = mapRef.current; if (!map) return
    const vis = (on:boolean) => on ? 'visible' : 'none'
    ;['clusters','cluster-count','unclustered'].forEach(id => { if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', vis(showRoutes || showStops)) })
    ;['stops-circle','stations-icon','nearby-stops-circle','nearby-stops-label','walk-route-line'].forEach(id => { if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', vis(showStops)) })
    ;['route-shapes-line'].forEach(id => { if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', vis(showRoutes)) })
    ;['trails-line'].forEach(id => { if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', vis(showTrails)) })
  }, [showStops, showRoutes, showTrails])

  async function getRouteShapesForLine(line: string): Promise<any[]> {
    const key = line.trim()
    if (!key) return []
    if (!routeShapesRef.current) {
      try { const r = await fetch('/data/route-shapes-index.json'); routeShapesRef.current = await r.json() } catch { routeShapesRef.current = {} }
    }
    const idx = routeShapesRef.current || {}
    const match = Object.keys(idx).find(k => k.toLowerCase() === key.toLowerCase()) || Object.keys(idx).find(k => k.toLowerCase().includes(key.toLowerCase()))
    if (!match) return []
    const file = idx[match]
    const cacheKey = `line:${file}`
    if ((routeShapesRef.current as any)[cacheKey]) return (routeShapesRef.current as any)[cacheKey]
    try {
      const r = await fetch(`/data/route-shapes/${file}.json`)
      const shapes = await r.json()
      ;(routeShapesRef.current as any)[cacheKey] = shapes
      return shapes
    } catch { return [] }
  }

  useEffect(() => {
    const map = mapRef.current; if (!map) return
    const src = map.getSource('route-shapes') as GeoJSONSource | undefined; if (!src) return
    const line = filter.trim()
    if (!line) { src.setData(empty()); return }
    let cancelled = false
    ;(async () => {
      try {
        const shapes = await getRouteShapesForLine(line)
        if (cancelled) return
        const feats = shapes.map((s:any) => ({ type:'Feature', geometry:{ type:'LineString', coordinates:s.coords }, properties:{ name:s.name||'' } }))
        src.setData({ type:'FeatureCollection', features: feats } as any)
      } catch { src.setData(empty()) }
    })()
    return () => { cancelled = true }
  }, [filter])

  function syncData(mapArg?: maplibregl.Map) {
    const map = mapArg || mapRef.current; if (!map) return
    const src = map.getSource('vehicles') as GeoJSONSource | undefined; if (!src) return
    const filtered = getFiltered()
    src.setData({ type:'FeatureCollection', features: filtered.map(v => ({ type:'Feature', geometry:{ type:'Point', coordinates:[v.longitude, v.latitude] }, properties:{ id:v.id, line:v.lineNumber||'?', selected:selected?.id===v.id, bearing:v.bearing??null, operator:v.operator||'OVapi-NL', vehicleType: detectVehicleType(v) } })) } as any)
    for (const v of filtered) {
      if (v.latitude == null || v.longitude == null) continue
      const arr = trailsRef.current[v.id] || (trailsRef.current[v.id] = [])
      const last = arr[arr.length - 1]
      if (!last || Math.abs(last[0]-v.longitude) > 0.00001 || Math.abs(last[1]-v.latitude) > 0.00001) {
        arr.push([v.longitude, v.latitude])
        if (arr.length > 20) arr.splice(0, arr.length - 20)
      }
    }
    const tsrc = map.getSource('trails') as GeoJSONSource | undefined
    if (tsrc) {
      const feats = showTrails ? Object.entries(trailsRef.current)
        .filter(([id, pts]) => pts.length >= 2 && filtered.some(v => v.id === id))
        .map(([id, pts]) => ({ type:'Feature', geometry:{ type:'LineString', coordinates: pts }, properties:{ id, color: '#7B1FA2' } })) : []
      tsrc.setData({ type:'FeatureCollection', features: feats } as any)
    }
    if (autoFit && !didFit.current && filtered.length > 0) {
      const bounds = new maplibregl.LngLatBounds()
      filtered.forEach(v => bounds.extend([v.longitude, v.latitude]))
      if (!bounds.isEmpty()) { map.fitBounds(bounds, { padding: 40, maxZoom: 12, duration: 500 }); didFit.current = true }
    }
  }

  function getFiltered() {
    const q = filter.trim().toLowerCase()
    if (!q) return vehicles
    const looksLikeLine = q.length <= 6 && /\d/.test(q)
    return vehicles.filter(v => {
      const ln = (v.lineNumber||'').toLowerCase().trim()
      const rid = (v.routeId||'').toLowerCase().trim()
      const op = (v.operator||'').toLowerCase()
      const dest = '' // destination not in webapp Vehicle type; match line/operator
      if (looksLikeLine) return ln === q || ln.startsWith(q) || q.startsWith(ln) || rid === q
      return ln.includes(q) || rid.includes(q) || op.includes(q) || dest.includes(q)
    })
  }

  async function load() {
    try {
      const res = await fetch(`${API}/api/v1/transit/vehicles`)
      const json = await res.json()
      const vs: Vehicle[] = (json.vehicles || []).filter((v:Vehicle)=>v.latitude && v.longitude)
      setVehicles(vs)
      const srcs = json.sources ? Object.entries(json.sources).map(([k,v]:any)=>`${k}:${v.count}${v.stale?'~':''}`).join(' ') : ''
      setStatus(`${vs.length} ${t('vehicles')} • ${new Date().toLocaleTimeString()} ${srcs}`)
    } catch (e:any) { setStatus(`${t('error')}: ${e?.message||e}`) }
  }

  async function syncStopsByBounds() {
    const map = mapRef.current; if (!map) return
    const src = map.getSource('stops') as GeoJSONSource | undefined; if (!src) return
    const z = map.getZoom()
    if (z < 10) { src.setData(empty()); return }
    const b = map.getBounds()
    const pad = 0.02
    const minLon = b.getWest() - pad, maxLon = b.getEast() + pad, minLat = b.getSouth() - pad, maxLat = b.getNorth() + pad
    const limit = z < 11 ? 1000 : z < 13 ? 2500 : 6000
    const reqId = ++stopsReqRef.current
    try {
      const r = await fetch(`${API}/api/v1/stops/bbox?minLat=${minLat}&minLon=${minLon}&maxLat=${maxLat}&maxLon=${maxLon}&limit=${limit}`)
      if (!r.ok) throw new Error(`stops ${r.status}`)
      const j = await r.json()
      if (reqId !== stopsReqRef.current) return
      const stops = j.stops || []
      src.setData({ type:'FeatureCollection', features: stops.map((s:any)=>({ type:'Feature', geometry:{ type:'Point', coordinates:[s.lon,s.lat] }, properties:{ id:s.id, name:s.name, kind:s.kind } })) } as any)
    } catch { /* keep existing */ }
  }

  async function loadStops() { syncStopsByBounds() }

  async function loadNearby() {
    const run = async (lat:number, lon:number) => {
      try {
        const r = await fetch(`${API}/api/v1/drgl/nearby?lat=${lat}&lon=${lon}`)
        const j = await r.json()
        const stops = (j.stops || []).slice(0, 4)
        if (stops.length === 0) { setStatus(t('noNearby')); return }
        const map = mapRef.current
        if (map) {
          const feats = stops.filter((s:any)=>s.lon&&s.lat).map((s:any, idx:number) => ({
            type:'Feature', geometry:{ type:'Point', coordinates: [s.lon,s.lat] }, properties:{ name:s.name||'Halte', marker: idx===0?'🚏':'🚩', nearest: idx===0 }
          }))
          const ns = map.getSource('nearby-stops') as GeoJSONSource | undefined
          ns?.setData({ type:'FeatureCollection', features: feats } as any)
        }
        const results = await Promise.all(stops.map(async (s:any) => {
          try {
            const depR = await fetch(`${API}/api/v1/drgl/stop/${encodeURIComponent(s.stopId)}`)
            const depJ = await depR.json()
            return { stop: s, deps: (depJ.departures || []).slice(0, 5) }
          } catch { return { stop: s, deps: [] } }
        }))
        setNearbyResults(results)
        setSelectedStop(stops[0])
        setStopDepartures(results[0]?.deps || [])
        if (map && stops[0]?.lat && stops[0]?.lon) {
          try {
            const rr = await fetch(`https://router.project-osrm.org/route/v1/foot/${lon},${lat};${stops[0].lon},${stops[0].lat}?overview=full&geometries=geojson`)
            const rj = await rr.json()
            const coords = rj?.routes?.[0]?.geometry?.coordinates || []
            const wr = map.getSource('walk-route') as GeoJSONSource | undefined
            wr?.setData({ type:'FeatureCollection', features: coords.length>=2 ? [{ type:'Feature', geometry:{ type:'LineString', coordinates: coords }, properties:{} }] : [] } as any)
            if (coords.length>=2) { const b=new maplibregl.LngLatBounds(); coords.forEach((c:any)=>b.extend(c)); map.fitBounds(b,{padding:80,maxZoom:16,duration:500}) }
          } catch {}
        }
        setStatus(`🚏 ${stops.length} halte(s) dichtbij`)
      } catch (e:any) { setStatus(`${t('error')}: ${e?.message||e}`) }
    }
    if (manualLoc) { await run(manualLoc.lat, manualLoc.lon); return }
    if (!navigator.geolocation) { setStatus(t('locNA') + ' — kies locatie op kaart.'); setMenu('nabij'); return }
    navigator.geolocation.getCurrentPosition(async (pos) => {
      await run(pos.coords.latitude, pos.coords.longitude)
    }, () => { setStatus(t('locDenied') + ' — kies locatie op kaart.'); setMenu('nabij'); setPickMode(true); }, { enableHighAccuracy: true, timeout: 8000 })
  }

  useEffect(() => { load(); const timer=setInterval(load, 15000); return ()=>clearInterval(timer) }, [lang])

  useEffect(() => {
    const map = mapRef.current; if (!map) return;
    const handler = (e:any) => {
      if (!pickModeRef.current) return;
      const lat = e.lngLat.lat, lon = e.lngLat.lng;
      setManualLoc({lat, lon});
      setPickMode(false);
      setMenu('nabij');
      setStatus(`📍 Handmatige locatie gezet: ${lat.toFixed(5)}, ${lon.toFixed(5)}`);
      try { map.flyTo({ center:[lon,lat], zoom:14, duration:600 }); } catch {}
    };
    map.on('click', handler);
    return () => { map.off('click', handler); };
  }, [])



  useEffect(() => {
    const check = () => {
      if (!busAlarm) return
      const m = busAlarm.time.match(/(\d{1,2}):(\d{2})/)
      if (!m) return
      const now = new Date()
      const dep = new Date(now)
      dep.setHours(parseInt(m[1],10), parseInt(m[2],10), 0, 0)
      const diffMin = (dep.getTime() - now.getTime()) / 60000
      if (diffMin <= 2 && diffMin >= -1) {
        setAlarmRinging(true)
        setStatus(`⏰ ALARM: lijn ${busAlarm.line} → ${busAlarm.dest} om ${busAlarm.time}`)
      }
    }
    check()
    const t = setInterval(check, 15000)
    return () => clearInterval(t)
  }, [busAlarm])
  function fitVehicles() { const map=mapRef.current; const f=getFiltered(); if(!map||!f.length) return; const b=new maplibregl.LngLatBounds(); f.forEach(v=>b.extend([v.longitude,v.latitude])); if(!b.isEmpty()) map.fitBounds(b,{padding:40,maxZoom:13,duration:400}) }
  function locateMe() {
    const map = mapRef.current; if (!map) return
    if (manualLoc) { map.flyTo({ center: [manualLoc.lon, manualLoc.lat], zoom: 14, duration: 900 }); return }
    if (!navigator.geolocation) { setStatus(t('locNA') + ' — kies locatie op kaart.'); setMenu('nabij'); return }
    navigator.geolocation.getCurrentPosition((pos) => {
      map.flyTo({ center: [pos.coords.longitude, pos.coords.latitude], zoom: 14, duration: 900 })
    }, () => { setStatus(t('locDenied') + ' — kies locatie op kaart.'); setMenu('nabij'); }, { enableHighAccuracy: true, timeout: 8000 })
  }



  const filtered = getFiltered()
  const appVersion = '1.0.45'
  const fmtDate = new Intl.DateTimeFormat(lang, { weekday:'short', day:'numeric', month:'short', year:'numeric' }).format(clock)
  const fmtTime = clock.toLocaleTimeString(lang, { hour:'2-digit', minute:'2-digit', second:'2-digit' })
  return <div className="app">
    <div ref={divRef} className="map" />
    <div className="topClock">
      <div className="clockTime">{fmtTime} <span className="liveBadge">LIVE</span></div>
      <div className="clockDate">{fmtDate}</div>
    </div>
    <div className="rightNav">
      <button className={menu==='haltes'?'active':''} onClick={()=>{setMenu('haltes'); setPanelSize(p=>p<2?2:p);}}>Haltes</button>
      <button className={menu==='lijnen'?'active':''} onClick={()=>{setMenu('lijnen'); setPanelSize(p=>p<2?2:p);}}>Lijnen</button>
      <button className={menu==='taxis'?'active':''} onClick={()=>{setMenu('taxis'); setPanelSize(p=>p<2?2:p);}}>Taxi's</button>
      <button className={menu==='plan'?'active':''} onClick={()=>{setMenu('plan'); setPanelSize(p=>p<2?2:p);}}>Plan Bestemming</button>
      <button className={menu==='nabij'?'active':''} onClick={()=>{setMenu('nabij'); setPanelSize(p=>p<2?2:p); loadNearby();}}>Nabije Haltes</button>
      <button className={menu==='instellingen'?'active':''} onClick={()=>{setMenu('instellingen'); setPanelSize(p=>p<2?2:p);}}>Instellingen</button>
      <button onClick={locateMe} title="Locatie">📍 Locatie</button>
    </div>
    <div style={{position:'absolute',left:10,bottom:12,background:'rgba(11,31,51,.72)',color:'#9fb3c8',fontSize:11,padding:'3px 8px',borderRadius:8,zIndex:5}}>v{appVersion}</div>
    <div className={`panel ${panelSize===0?'mini':panelSize===1?'small':''}`}>
      <div style={{display:'flex',gap:6,alignItems:'center'}}>
        <img src="/icons/dda_logo.png" alt="DDA" onClick={()=>setPanelSize(s => (s+1)%4)} title="Paneel openen/sluiten" style={{width:84,height:84,borderRadius:14,cursor:'pointer'}} />
        <h1 style={{flex:1,cursor:'pointer'}} onClick={()=>setPanelSize(s => (s+1)%4)}>{panelSize===0 ? `🚍 ${filtered.length}` : t('app')}</h1>
      </div>
      {panelSize>=1 && <>
        <div className="row">
          <input value={filter} onChange={e=>setFilter(e.target.value)} placeholder={t('filter')} />
          <button onClick={load}>{t('refresh')}</button>
        </div>
        <div className="row">
          <button className={sat?'active':''} onClick={()=>setSat(s=>!s)}>{t('sat')}</button>
          <button onClick={locateMe}>📍 {t('loc')}</button>
          <button onClick={fitVehicles}>{t('fit')}</button>
          <button className={autoFit?'active':''} onClick={()=>{setAutoFit(a=>!a); didFit.current=false}}>Auto-fit</button>
        </div>

        {menu==='instellingen' && <div className="item" style={{marginTop:8}}>
          <div><strong>Instellingen</strong></div>
          <div className="langRow" style={{marginTop:8}}>
            {LANGS.map(l => <button key={l.k} className={`langBtn ${lang===l.k?'active':''}`} onClick={()=>setLang(l.k)}>{l.flag}</button>)}
          </div>
          <div className="row" style={{marginTop:8}}>
            <button className={showStops?'active':''} onClick={()=>setShowStops(v=>!v)}>{t('stops')}</button>
            <button className={showRoutes?'active':''} onClick={()=>setShowRoutes(v=>!v)}>{t('routes')}</button>
            <button className={showTrails?'active':''} onClick={()=>setShowTrails(v=>!v)}>{t('trails')}</button>
          </div>
        </div>}

        {menu==='plan' && <div className="item" style={{marginTop:8}}>
          <div><strong>Plan Bestemming</strong></div>
          <div className="row" style={{marginTop:8}}>
            <input value={planDest} onChange={e=>setPlanDest(e.target.value)} placeholder="Bestemming (plaats/adres)" />
          </div>
          <div className="row" style={{marginTop:8}}>
            <button onClick={()=>{
              if (!planDest.trim()) return;
              const q = encodeURIComponent(planDest.trim());
              window.open(`https://www.google.com/maps/dir/?api=1&destination=${q}&travelmode=transit`, '_blank');
            }}>Google Maps OV</button>
            <button onClick={()=>{
              if (!planDest.trim()) return;
              const q = encodeURIComponent(planDest.trim());
              window.open(`https://9292.nl/?naar=${q}`, '_blank');
            }}>9292.nl</button>
          </div>
        </div>}

        {menu==='taxis' && <div className="item" style={{marginTop:8, maxHeight:260, overflowY:'auto'}}>
          <div><strong>Taxi's & Regiotaxi</strong></div>
          <div style={{marginTop:8}}><strong>Zeeuwse Huub / Regiotaxi reserveren</strong></div>
          <div className="muted" style={{marginTop:4}}>Telefonisch boeken, 7 dagen per week 07:00–23:00 (GV Zeeland).</div>
          <div style={{marginTop:6}}><a href="tel:0881539777" style={{color:'#1de9b6'}}>📞 Bel 088 1539 777</a></div>
          <div style={{marginTop:10}}><strong>Huub / buurtbus informatie</strong></div>
          <div className="muted" style={{marginTop:4}}>Huub/De Lijn (Vlaanderen): bel 088 1539 777.</div>
          <div className="muted" style={{marginTop:4}}>Buurtbus/Regiotaxi Zeeland: gebruik de reserveringsnummers of check de vervoerder in je regio.</div>
          <div className="muted" style={{marginTop:8}}>⚠️ Boven water kun je geen taxi bellen om onder water rond te rijden: Zeeuws-Vlaanderen en de rest van Zeeland blijven gescheiden.</div>
        </div>}

        {menu==='nabij' && <div className="item" style={{marginTop:8}}>
          <div style={{display:'flex',justifyContent:'space-between',alignItems:'center'}}><strong>Nabije Haltes</strong><button onClick={loadNearby}>Zoek</button></div>
          <div className="muted" style={{marginTop:6}}>Gebruik locatie om haltes dichtbij te tonen.</div>
          <div className="row" style={{marginTop:8}}>
            <button className={pickMode?'active':''} onClick={()=>setPickMode(v=>!v)}>{pickMode?'Klik nu op de kaart…':'Kies locatie op kaart'}</button>
            {manualLoc && <button onClick={()=>setManualLoc(null)}>Wis locatie</button>}
          </div>
          {manualLoc && <div className="muted" style={{marginTop:6}}>Handmatige locatie: {manualLoc.lat.toFixed(5)}, {manualLoc.lon.toFixed(5)}</div>}
        </div>}

        {menu==='lijnen' && <div className="muted" style={{marginTop:8}}>Gebruik het filterveld hierboven voor lijnnummer of bestemming. “Volg lijn” verschijnt bij een filter.</div>}
        {menu==='haltes' && <div className="muted" style={{marginTop:8}}>Klik op een halte op de kaart of gebruik “Nabije Haltes”.</div>}
        <div className="muted">{status}</div>
        {busAlarm && <div className="item" style={{marginTop:6, background: alarmRinging ? 'rgba(255,82,82,.25)' : 'rgba(255,193,7,.12)', border:'1px solid rgba(255,193,7,.35)'}}>
          <div><strong>{alarmRinging?'🚨 ALARM':'⏰ Alarm'}</strong> lijn {busAlarm.line} → {busAlarm.dest}</div>
          <div className="muted">{busAlarm.stop} • {busAlarm.time}</div>
          <div className="row" style={{marginTop:4}}>
            {alarmRinging && <button className="active" onClick={()=>{setAlarmRinging(false)}}>Stop alarm</button>}
            <button onClick={()=>{setBusAlarm(null); setAlarmRinging(false)}}>Verwijder</button>
          </div>
        </div>}
        {filter.trim() && filtered.length > 0 && (
          <button className="active" style={{width:'100%',marginTop:6}} onClick={() => {
            const needle = filter.trim().toLowerCase();
            const v = filtered.find(x => (x.lineNumber||'').toLowerCase() === needle)
              || filtered.find(x => (x.lineNumber||'').toLowerCase().startsWith(needle))
              || filtered[0];
            if (v) { setSelected(v); setFollowId(v.id); }
          }}>
            🚌 {t('followLine')} {filter.trim()}
          </button>
        )}
        {filter.trim() && filtered.length === 0 && (
          <div className="muted" style={{marginTop:6}}>{t('noBusLine')}</div>
        )}
      </>}
      {panelSize>=2 && <>
        <div className="muted" style={{marginTop:4}}>API: {API}</div>
        {selected && <div className="item" style={{marginTop:8}}>
          <div><span className="badge">{selected.lineNumber||'?'}</span>{selected.operator}</div>
          <div className="muted">{selected.destination?`→ ${selected.destination}`:''} {selected.nextStop?`• ${t('nextStop')}: ${selected.nextStop}`:''} {selected.bearing!=null?`• ${Math.round(selected.bearing)}°`:''}</div>
          <div className="row" style={{marginTop:6}}>
            <button className={followId===selected.id?'active':''} onClick={()=>setFollowId(f=>f===selected.id?null:selected.id)}>{followId===selected.id?t('stopFollow'):t('follow')}</button>
            <button onClick={()=>{setSelected(null); setFollowId(null)}}>{t('close')}</button>
          </div>
        </div>}
        {nearbyResults.length > 0 && <div className="item" style={{marginTop:8, maxHeight:220, overflowY:'auto'}}>
          <div style={{display:'flex',justifyContent:'space-between',alignItems:'center'}}><strong>🚏 Haltes dichtbij</strong><button onClick={()=>setNearbyResults([])} style={{fontSize:11}}>Sluit</button></div>
          {nearbyResults.map((r:any, idx:number) => (
            <div key={r.stop?.stopId||idx} style={{marginTop:8, paddingTop:6, borderTop:'1px solid rgba(255,255,255,.08)'}}>
              <div><strong>{idx===0?'📍 ':''}{r.stop?.name}</strong> <span className="muted">{r.stop?.place||''}</span></div>
              {(r.deps||[]).length === 0 ? <div className="muted">{t('noDep')}</div> : (r.deps||[]).slice(0,4).map((d:any,i:number)=>(
                <div key={i} className="muted" style={{display:'flex',gap:6,alignItems:'center',color:i>=(r.deps.length-2)?'#ff8a80':'#9fb3c8'}}>
                  <span>{d.time}</span><span className="badge">{d.line||'?'}</span><span style={{flex:1}}>{d.destination||''}</span>
                  <button onClick={()=>{setBusAlarm({line:String(d.line||'?'),dest:String(d.destination||''),time:String(d.time||''),stop:String(r.stop?.name||'')}); setAlarmRinging(false); setStatus(`⏰ Alarm gezet: lijn ${d.line} ${d.time}`)}} title="Alarm instellen" style={{fontSize:11,padding:'1px 6px'}}>⏰</button>
                </div>
              ))}
            </div>
          ))}
        </div>}
        {selectedStop && nearbyResults.length === 0 && <div className="item" style={{marginTop:8}}>
          <div><strong>🚏 {selectedStop.name}</strong> <span className="muted">{selectedStop.place||''}</span></div>
          {stopDepartures.length === 0 ? <div className="muted">{t('noDep')}</div> : stopDepartures.slice(0,6).map((d:any,i:number)=>(
            <div key={i} className="muted" style={{display:'flex',gap:6,alignItems:'center',color: i>=stopDepartures.length-2 ? '#ff8a80' : '#9fb3c8'}}>
              <span>{d.time}</span><span className="badge">{d.line||'?'}</span><span style={{flex:1}}>{d.destination||''}</span>
              <button onClick={()=>{setBusAlarm({line:String(d.line||'?'),dest:String(d.destination||''),time:String(d.time||''),stop:String(selectedStop?.name||'')}); setAlarmRinging(false); setStatus(`⏰ Alarm gezet: lijn ${d.line} ${d.time}`)}} title="Alarm instellen" style={{fontSize:11,padding:'1px 6px'}}>⏰</button>
            </div>
          ))}
        </div>}
      </>}
      {panelSize>=3 && <>
        <div className="list" style={{marginTop:8}}>
          {filtered.slice(0,40).map(v => <div key={v.id} className="item" onClick={()=>{ setSelected(v); setFollowId(v.id) }} style={{cursor:'pointer',background:selected?.id===v.id?'rgba(29,233,182,.12)':'transparent'}}>
            <span className="badge">{v.lineNumber||'?'}</span>{v.operator} <span className="muted">{v.positionType||''} {v.bearing!=null?`${Math.round(v.bearing)}°`:''}</span>
          </div>)}
        </div>
        <div className="muted" style={{marginTop:8}}><a href="https://github.com/Deus73/DDA-Live-Transit/blob/master/PRIVACY_POLICY.md" target="_blank" rel="noreferrer" style={{color:'#9fb3c8'}}>{t('privacy')}</a></div>
      </>}
    </div>
  </div>
}
function detectVehicleType(v: Vehicle): string {
  const op = (v.operator||'').toLowerCase();
  const line = (v.lineNumber||'').toUpperCase();
  const route = (v.routeId||'').toUpperCase();
  const trip = (v.tripId||'').toUpperCase();
  if (op.includes('ns') || op.includes('train') || op.includes('nmbs') || op.includes('sncb')) return 'TRAIN';
  if (line.startsWith('SPR') || line.startsWith('IC') || line.includes('SPRINTER') || line.includes('INTERCITY')) return 'TRAIN';
  if (/^S\d{1,3}$/.test(line)) return 'TRAIN';
  if (route.includes('IFF:') || trip.includes('IFF:')) return 'TRAIN';
  return 'BUS';
}
function empty(): any { return { type:'FeatureCollection', features: [] } }
