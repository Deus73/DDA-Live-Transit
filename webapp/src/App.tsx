import { useEffect, useRef, useState } from 'react'
import maplibregl, { GeoJSONSource } from 'maplibre-gl'

type Vehicle = { id:string; operator:string; lineNumber?:string; latitude:number; longitude:number; bearing?:number; nextStop?:string; lastUpdateEpochSeconds?:number; positionType?:string; routeId?:string; tripId?:string }

const API = import.meta.env.VITE_API_BASE || (typeof window !== 'undefined' && window.location.hostname === 'transit.dda.network' ? 'https://api.transit.dda.network' : 'http://localhost:3000')
const STYLE: any = { version: 8, glyphs: 'https://demotiles.maplibre.org/font/{fontstack}/{range}.pbf', sources: { osm: { type: 'raster', tiles: ['https://tile.openstreetmap.org/{z}/{x}/{y}.png'], tileSize: 256, attribution: '© OpenStreetMap' } }, layers: [{ id:'osm', type:'raster', source:'osm' }] }

export default function App() {
  const mapRef = useRef<maplibregl.Map|null>(null)
  const divRef = useRef<HTMLDivElement|null>(null)
  const [vehicles, setVehicles] = useState<Vehicle[]>([])
  const [filter, setFilter] = useState('')
  const [status, setStatus] = useState('Laden...')
  const [selected, setSelected] = useState<Vehicle|null>(null)

  useEffect(() => {
    if (!divRef.current || mapRef.current) return
    const map = new maplibregl.Map({ container: divRef.current, style: STYLE, center: [3.55, 51.25], zoom: 10 })
    map.addControl(new maplibregl.NavigationControl({ showCompass: true }), 'top-right')
    map.on('load', async () => {
      const loadIcon = async (name: string, url: string) => {
        try { const img = await map.loadImage(url); if (!map.hasImage(name)) map.addImage(name, img.data, { pixelRatio: 2 }); } catch {}
      }
      await Promise.all([
        loadIcon('bus-delijn', '/icons/bus-delijn.png'),
        loadIcon('bus-zeeland', '/icons/bus-zeeland.png'),
      ])
      map.addSource('vehicles', { type:'geojson', data: empty(), cluster:true, clusterRadius:40, clusterMaxZoom:14 } as any)
      map.addLayer({ id:'clusters', type:'circle', source:'vehicles', filter:['has','point_count'], paint:{'circle-color':'#6A1B9A','circle-radius':18,'circle-opacity':0.85} })
      map.addLayer({ id:'cluster-count', type:'symbol', source:'vehicles', filter:['has','point_count'], layout:{'text-field':['get','point_count_abbreviated'],'text-size':12,'text-font':['Noto Sans Medium']}, paint:{'text-color':'#fff'} })
      map.addLayer({ id:'unclustered', type:'symbol', source:'vehicles', filter:['!', ['has','point_count']], layout:{
        'icon-image': ['case', ['==', ['get','operator'], 'DeLijn'], 'bus-delijn', 'bus-zeeland'],
        'icon-size': ['interpolate', ['linear'], ['zoom'], 8, 0.05, 12, 0.09, 15, 0.13],
        'icon-rotate': ['coalesce', ['get','bearing'], 0],
        'icon-rotation-alignment': 'map',
        'icon-allow-overlap': true,
        'icon-ignore-placement': true,
        'text-field': ['get','line'],
        'text-size': 11,
        'text-offset': [0, 1.8],
        'text-anchor': 'top',
        'text-allow-overlap': false,
        'text-font': ['Noto Sans Medium'],
      }, paint:{
        'text-color': '#fff',
        'text-halo-color': ['case', ['==', ['get','operator'], 'DeLijn'], '#f5c400', '#1b5e20'],
        'text-halo-width': 1.5,
        'icon-opacity': ['case', ['==', ['get','selected'], true], 1, 0.92],
      } })
      map.on('click', 'unclustered', (e:any) => {
        const f = e.features?.[0]; const id = f?.properties?.id; if (!id) return
        setSelected((prev) => (prev?.id===id ? null : vehiclesRef.current.find(v=>v.id===id) || null))
      })
      map.on('mouseenter', 'unclustered', () => { map.getCanvas().style.cursor = 'pointer' })
      map.on('mouseleave', 'unclustered', () => { map.getCanvas().style.cursor = '' })
      map.on('click', 'clusters', (e:any) => {
        const features = map.queryRenderedFeatures(e.point, { layers: ['clusters'] });
        const clusterId = features[0]?.properties?.cluster_id; const src = map.getSource('vehicles') as GeoJSONSource;
        if (clusterId == null) return;
        src.getClusterExpansionZoom(clusterId).then((zoom) => {
          const geom: any = features[0].geometry;
          map.easeTo({ center: geom.coordinates, zoom });
        }).catch(() => {});
      })
    })
    mapRef.current = map
    return () => { map.remove(); mapRef.current = null }
  }, [])

  const vehiclesRef = useRef<Vehicle[]>([])
  useEffect(() => { vehiclesRef.current = vehicles }, [vehicles])

  async function load() {
    try {
      const res = await fetch(`${API}/api/v1/transit/vehicles`)
      const json = await res.json()
      const vs: Vehicle[] = (json.vehicles || []).filter((v:Vehicle)=>v.latitude && v.longitude)
      setVehicles(vs)
      setStatus(`${vs.length} voertuigen • ${new Date().toLocaleTimeString()}`)
    } catch (e:any) {
      setStatus(`Fout: ${e?.message || e}`)
    }
  }

  useEffect(() => { load(); const t=setInterval(load, 15000); return ()=>clearInterval(t) }, [])

  const filtered = filter.trim() ? vehicles.filter(v => (v.lineNumber||'').toLowerCase().includes(filter.toLowerCase()) || (v.routeId||'').toLowerCase().includes(filter.toLowerCase())) : vehicles

  useEffect(() => {
    const map = mapRef.current; if (!map) return
    const src = map.getSource('vehicles') as GeoJSONSource | undefined
    if (!src) return
    src.setData({ type:'FeatureCollection', features: filtered.map(v => ({ type:'Feature', geometry:{ type:'Point', coordinates:[v.longitude, v.latitude] }, properties:{ id:v.id, line:v.lineNumber||'?', selected: selected?.id===v.id, bearing: v.bearing ?? null, operator: v.operator || 'OVapi-NL', positionType: v.positionType || '' } })) } as any)
  }, [filtered, selected])

  return <div className="app">
    <div ref={divRef} className="map" />
    <div className="panel">
      <h1>DDA Live Transit</h1>
      <div className="row">
        <input value={filter} onChange={e=>setFilter(e.target.value)} placeholder="Filter lijn..." />
        <button onClick={load}>Refresh</button>
      </div>
      <div className="muted">{status}</div>
      <div className="muted" style={{marginTop:6}}>API: {API}</div>
      {selected && <div className="item" style={{marginTop:8}}>
        <div><span className="badge">{selected.lineNumber||'?'}</span>{selected.operator}</div>
        <div className="muted">{selected.nextStop ? `Volgende halte: ${selected.nextStop}` : ''} {selected.bearing!=null ? `• ${Math.round(selected.bearing)}°` : ''}</div>
      </div>}
      <div className="list" style={{marginTop:8}}>
        {filtered.slice(0,30).map(v => <div key={v.id} className="item" onClick={()=>setSelected(v)} style={{cursor:'pointer'}}>
          <span className="badge">{v.lineNumber||'?'}</span>{v.operator} <span className="muted">{v.positionType||''}</span>
        </div>)}
      </div>
    </div>
  </div>
}

function empty(): any { return { type:'FeatureCollection', features: [] } }
