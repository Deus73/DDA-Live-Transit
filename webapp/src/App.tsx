import { useEffect, useRef, useState } from 'react'
import maplibregl, { GeoJSONSource } from 'maplibre-gl'
import { Ico } from './icons'

type Vehicle = { id:string; operator:string; lineNumber?:string; latitude:number; longitude:number; bearing?:number; nextStop?:string; lastUpdateEpochSeconds?:number; positionType?:string; routeId?:string; tripId?:string; destination?:string }
type Lang = 'nl'|'en'|'fr'|'de'|'es'|'pl'|'it'|'ro'|'ru'|'ar'

const I18N: Record<Lang, Record<string,string>> = {
  nl: { app:'DDA Live Transit', vehicles:'voertuigen', loading:'Laden...', error:'Fout', refresh:'Vernieuw', sat:'Sat', loc:'Locatie', fit:'Fit', stops:'Haltes', routes:'Routes', trails:'Trajecten', nearby:'Nabij', filter:'Filter lijn/operator...', noDep:'Geen vertrektijden', noVehicles:'Geen voertuigen gevonden', follow:'Volg live', stopFollow:'Stop volgen', close:'Sluit', nextStop:'halte', privacy:'Privacy', noNearby:'Geen nabijgelegen haltes gevonden', locDenied:'Locatie geweigerd', locNA:'Geolocatie niet beschikbaar' , followLine:'Volg live bus op lijn', noBusLine:'Geen bus nu actief op deze lijn'},
  en: { app:'DDA Live Transit', vehicles:'vehicles', loading:'Loading...', error:'Error', refresh:'Refresh', sat:'Sat', loc:'Location', fit:'Fit', stops:'Stops', routes:'Routes', trails:'Trails', nearby:'Nearby', filter:'Filter line/operator...', noDep:'No departures', noVehicles:'No vehicles found', follow:'Follow live', stopFollow:'Stop following', close:'Close', nextStop:'stop', privacy:'Privacy', noNearby:'No nearby stops found', locDenied:'Location denied', locNA:'Geolocation unavailable' , followLine:'Follow live bus on line', noBusLine:'No active bus on this line right now'},
  fr: { app:'DDA Live Transit', vehicles:'véhicules', loading:'Chargement...', error:'Erreur', refresh:'Actualiser', sat:'Sat', loc:'Position', fit:'Fit', stops:'Arrêts', routes:'Lignes', trails:'Trajets', nearby:'Proche', filter:'Filtrer ligne/opérateur...', noDep:'Aucun départ', noVehicles:'Aucun véhicule trouvé', follow:'Suivre', stopFollow:'Arrêter', close:'Fermer', nextStop:'arrêt', privacy:'Confidentialité', noNearby:'Aucun arrêt proche', locDenied:'Position refusée', locNA:'Géolocalisation indisponible' , followLine:'Suivre le bus en direct sur la ligne', noBusLine:'Aucun bus actif sur cette ligne'},
  de: { app:'DDA Live Transit', vehicles:'Fahrzeuge', loading:'Laden...', error:'Fehler', refresh:'Aktualisieren', sat:'Sat', loc:'Standort', fit:'Fit', stops:'Haltestellen', routes:'Routen', trails:'Spuren', nearby:'Nah', filter:'Linie/Betreiber filtern...', noDep:'Keine Abfahrten', noVehicles:'Keine Fahrzeuge gefunden', follow:'Live folgen', stopFollow:'Stoppen', close:'Schließen', nextStop:'Haltestelle', privacy:'Datenschutz', noNearby:'Keine Haltestellen in der Nähe', locDenied:'Standort verweigert', locNA:'Geolokalisierung nicht verfügbar' , followLine:'Bus live folgen auf Linie', noBusLine:'Kein aktiver Bus auf dieser Linie'},
  es: { app:'DDA Live Transit', vehicles:'vehículos', loading:'Cargando...', error:'Error', refresh:'Actualizar', sat:'Sat', loc:'Ubicación', fit:'Ajustar', stops:'Paradas', routes:'Rutas', trails:'Trayectos', nearby:'Cerca', filter:'Filtrar línea/operador...', noDep:'Sin salidas', noVehicles:'No se encontraron vehículos', follow:'Seguir', stopFollow:'Dejar de seguir', close:'Cerrar', nextStop:'parada', privacy:'Privacidad', noNearby:'No hay paradas cercanas', locDenied:'Ubicación denegada', locNA:'Geolocalización no disponible' , followLine:'Seguir bus en vivo en línea', noBusLine:'Ningún bus activo en esta línea'},
  pl: { app:'DDA Live Transit', vehicles:'pojazdy', loading:'Ładowanie...', error:'Błąd', refresh:'Odśwież', sat:'Sat', loc:'Lokalizacja', fit:'Dopasuj', stops:'Przystanki', routes:'Trasy', trails:'Ślady', nearby:'W pobliżu', filter:'Filtruj linię/operatora...', noDep:'Brak odjazdów', noVehicles:'Nie znaleziono pojazdów', follow:'Śledź', stopFollow:'Zatrzymaj', close:'Zamknij', nextStop:'przystanek', privacy:'Prywatność', noNearby:'Brak przystanków w pobliżu', locDenied:'Lokalizacja odmówiona', locNA:'Geolokalizacja niedostępna' , followLine:'Śledź autobus na żywo na linii', noBusLine:'Brak aktywnego autobusu na tej linii'},
  it: { app:'DDA Live Transit', vehicles:'veicoli', loading:'Caricamento...', error:'Errore', refresh:'Aggiorna', sat:'Sat', loc:'Posizione', fit:'Adatta', stops:'Fermate', routes:'Percorsi', trails:'Tracce', nearby:'Vicino', filter:'Filtra linea/operatore...', noDep:'Nessuna partenza', noVehicles:'Nessun veicolo trovato', follow:'Segui live', stopFollow:'Smetti', close:'Chiudi', nextStop:'fermata', privacy:'Privacy', noNearby:'Nessuna fermata vicina', locDenied:'Posizione negata', locNA:'Geolocalizzazione non disponibile' , followLine:'Segui bus live sulla linea', noBusLine:'Nessun bus attivo su questa linea'},
  ro: { app:'DDA Live Transit', vehicles:'vehicule', loading:'Se încarcă...', error:'Eroare', refresh:'Reîmprospătează', sat:'Sat', loc:'Locație', fit:'Potrivește', stops:'Stații', routes:'Rute', trails:'Urme', nearby:'Aproape', filter:'Filtrează linie/operator...', noDep:'Fără plecări', noVehicles:'Niciun vehicul găsit', follow:'Urmărește', stopFollow:'Oprește', close:'Închide', nextStop:'stație', privacy:'Confidențialitate', noNearby:'Nicio stație în apropiere', locDenied:'Locație refuzată', locNA:'Geolocalizare indisponibilă' , followLine:'Urmărește autobuzul live pe linia', noBusLine:'Niciun autobuz activ pe această linie'},
  ru: { app:'DDA Live Transit', vehicles:'транспорт', loading:'Загрузка...', error:'Ошибка', refresh:'Обновить', sat:'Спутник', loc:'Место', fit:'Вписать', stops:'Остановки', routes:'Маршруты', trails:'Следы', nearby:'Рядом', filter:'Фильтр линии/оператора...', noDep:'Нет отправлений', noVehicles:'Транспорт не найден', follow:'Следить', stopFollow:'Стоп', close:'Закрыть', nextStop:'остановка', privacy:'Конфиденциальность', noNearby:'Остановок рядом нет', locDenied:'Геолокация запрещена', locNA:'Геолокация недоступна' , followLine:'Следить за автобусом на линии', noBusLine:'Нет активного автобуса на этой линии'},
  ar: { app:'DDA Live Transit', vehicles:'مركبات', loading:'جار التحميل...', error:'خطأ', refresh:'تحديث', sat:'قمر', loc:'الموقع', fit:'ملاءمة', stops:'محطات', routes:'مسارات', trails:'آثار', nearby:'قريب', filter:'تصفية الخط/المشغل...', noDep:'لا توجد مواعيد', noVehicles:'لم يتم العثور على مركبات', follow:'تتبع مباشر', stopFollow:'إيقاف', close:'إغلاق', nextStop:'محطة', privacy:'الخصوصية', noNearby:'لا توجد محطات قريبة', locDenied:'تم رفض الموقع', locNA:'تحديد الموقع غير متاح' , followLine:'تتبع الحافلة مباشرة على الخط', noBusLine:'لا توجد حافلة نشطة على هذا الخط'},
}

const LANGS: {k:Lang,code:string}[] = [
  {k:'nl',code:'NL'},{k:'en',code:'EN'},{k:'fr',code:'FR'},{k:'de',code:'DE'},{k:'es',code:'ES'},
  {k:'pl',code:'PL'},{k:'it',code:'IT'},{k:'ro',code:'RO'},{k:'ru',code:'RU'},{k:'ar',code:'AR'},
]

const API = import.meta.env.VITE_API_BASE || (typeof window !== 'undefined' && window.location.hostname === 'transit.dda.network' ? 'https://api.transit.dda.network' : 'http://localhost:3000')
type MapMode = 'osm' | 'sat' | 'sat3d' | 'dark' | 'night'
function makeMapStyle(mode: MapMode): any {
  const glyphs = 'https://fonts.openmaptiles.org/{fontstack}/{range}.pbf'
  if (mode === 'sat' || mode === 'sat3d') {
    return { version: 8, glyphs, sources: { sat: { type: 'raster', tiles: ['https://services.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}'], tileSize: 256, attribution: 'Tiles © Esri' } }, layers: [{ id:'sat', type:'raster', source:'sat' }] }
  }
  if (mode === 'dark') {
    return { version: 8, glyphs, sources: { dark: { type: 'raster', tiles: ['https://a.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png','https://b.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png','https://c.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png','https://d.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png'], tileSize: 256, attribution: '© OpenStreetMap © CARTO' } }, layers: [{ id:'dark', type:'raster', source:'dark' }] }
  }
  if (mode === 'night') {
    return { version: 8, glyphs, sources: { dark: { type: 'raster', tiles: ['https://a.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png','https://b.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png','https://c.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png'], tileSize: 256, attribution: '© OpenStreetMap © CARTO' } }, layers: [{ id:'dark', type:'raster', source:'dark', paint: { 'raster-brightness-min': 0.02, 'raster-brightness-max': 0.65, 'raster-saturation': -0.4, 'raster-contrast': 0.15 } }] }
  }
  return { version: 8, glyphs, sources: { osm: { type: 'raster', tiles: ['https://tile.openstreetmap.org/{z}/{x}/{y}.png'], tileSize: 256, attribution: '© OpenStreetMap' } }, layers: [{ id:'osm', type:'raster', source:'osm' }] }
}


const TAXI_DATA = [
  {name:"Nedertaxi Zeeland Middelburg", phone:"0659648803", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"TaxiCozy Middelburg", phone:"0633803700", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi Nico Middelburg", phone:"0623445584", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi Dennis Zeeland", phone:"0611714183", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi Mo", phone:"0638252679", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"At Nedertaxi Middelburg", phone:"0636191949", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi Selen", phone:"0655555320", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi Anwari", phone:"0687756013", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"YELLER Middelburg", phone:"0118222222", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Zeeland Cabs", phone:"0645289357", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"A Budget Travel Taxi", phone:"0630101015", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Bizon Personenvervoer", phone:"0118613900", municipality:"Middelburg", place:"Middelburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi Service Rapide", phone:"0118469448", municipality:"Middelburg", place:"Oost-Souburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi Taxi Vlissingen", phone:"0118234444", municipality:"Middelburg", place:"Oost-Souburg", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi Livo", phone:"0118635800", municipality:"Vlissingen", place:"Vlissingen", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Anjer taxi", phone:"0642141320", municipality:"Vlissingen", place:"Vlissingen", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi rapid", phone:"0118856887", municipality:"Vlissingen", place:"Vlissingen", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxicentrale Altena", phone:"0118460606", municipality:"Vlissingen", place:"Vlissingen", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi John Vlissingen", phone:"0616458573", municipality:"Vlissingen", place:"Vlissingen", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Poppe Taxi Piet", phone:"0613058472", municipality:"Veere", place:"Grijpskerke", region:"Walcheren", waterGroup:"NOORD"},
  {name:"Taxi Selen Kamperland", phone:"0655555320", municipality:"Noord-Beveland", place:"Kamperland", region:"Noord-Beveland", waterGroup:"NOORD"},
  {name:"Taxi Hilani", phone:"0682706491", municipality:"Goes", place:"Goes", region:"Zuid-Beveland", waterGroup:"NOORD"},
  {name:"Kees van der Endt Classic Service", phone:"0113603918", municipality:"Goes", place:"Goes", region:"Zuid-Beveland", waterGroup:"NOORD"},
  {name:"Taxi Service ZLD", phone:"0113450000", municipality:"Goes", place:"Goes", region:"Zuid-Beveland", waterGroup:"NOORD"},
  {name:"Taxi Anwari Goes", phone:"0687756013", municipality:"Goes", place:"Goes", region:"Zuid-Beveland", waterGroup:"NOORD"},
  {name:"Taxi Service Goes", phone:"0610881235", municipality:"Goes", place:"Goes", region:"Zuid-Beveland", waterGroup:"NOORD"},
  {name:"Taxi ZuidWest", phone:"0644991712", municipality:"Goes", place:"Goes", region:"Zuid-Beveland", waterGroup:"NOORD"},
  {name:"Taxi De Koster", phone:"0113695069", municipality:"Goes", place:"Goes", region:"Zuid-Beveland", waterGroup:"NOORD"},
  {name:"Taxi Steketee", phone:"0113383000", municipality:"Goes", place:"Goes", region:"Zuid-Beveland", waterGroup:"NOORD"},
  {name:"Taxi Kole Midden Zeeland", phone:"0113561324", municipality:"Kapelle", place:"Kapelle", region:"Zuid-Beveland", waterGroup:"NOORD"},
  {name:"AMZ Touringcars", phone:"0113351551", municipality:"Borsele", place:"Borssele", region:"Zuid-Beveland", waterGroup:"NOORD"},
  {name:"Airport-taxi Luchthavenvervoer", phone:"0622151657", municipality:"Terneuzen", place:"Terneuzen", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"Taxi pascal Terneuzen", phone:"0641031324", municipality:"Terneuzen", place:"Terneuzen", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"Citax Tiel B.V. (Terneuzen)", phone:"0115728827", municipality:"Terneuzen", place:"Terneuzen", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"IBEA Taxi", phone:"0115690510", municipality:"Terneuzen", place:"Terneuzen", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"Regiotaxi Hulst Sluis Terneuzen", phone:"0115455000", municipality:"Terneuzen", place:"Terneuzen", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"Verenigde Bootlieden", phone:"0115617925", municipality:"Terneuzen", place:"Terneuzen", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"TaxiCom Zeeuws-Vlaanderen", phone:"0115675150", municipality:"Terneuzen", place:"Terneuzen", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"Concorde Taxi Hulst", phone:"0613311114", municipality:"Hulst", place:"Hulst", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"Taxi Boehlé", phone:"0114300000", municipality:"Hulst", place:"Hulst", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"Taxi Service Sluis", phone:"0614637719", municipality:"Sluis", place:"Sluis", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"Taxi DLS Oostburg", phone:"0614637719", municipality:"Sluis", place:"Oostburg", region:"Zeeuws-Vlaanderen", waterGroup:"ZUID"},
  {name:"Taxi Marc Knokke", phone:"+32476602000", municipality:"Knokke-Heist (BE)", place:"Knokke-Heist", region:"Grens BE", waterGroup:"ZUID"},
  {name:"STREET TAXI KNOKKE", phone:"+32489593682", municipality:"Knokke-Heist (BE)", place:"Knokke-Heist", region:"Grens BE", waterGroup:"ZUID"},
  {name:"Taxi Runa Knokke", phone:"+32486407279", municipality:"Knokke-Heist (BE)", place:"Knokke-Heist", region:"Grens BE", waterGroup:"ZUID"},
  {name:"Brugge Taxi", phone:"+32468410664", municipality:"Brugge (BE)", place:"Brugge", region:"Grens BE", waterGroup:"ZUID"},
  {name:"Centraal Taxi Brugge", phone:"+32472645512", municipality:"Brugge (BE)", place:"Brugge", region:"Grens BE", waterGroup:"ZUID"},
  {name:"Tholen Bus Hub", phone:"", municipality:"Tholen", place:"Tholen", region:"Tholen", waterGroup:"NOORD"},
  {name:"Taxi de Vlieger", phone:"0111651212", municipality:"Schouwen-Duiveland", place:"Zierikzee", region:"Schouwen-Duiveland", waterGroup:"NOORD"},
  {name:"Taxi De Westhoek", phone:"0111651212", municipality:"Schouwen-Duiveland", place:"Zierikzee", region:"Schouwen-Duiveland", waterGroup:"NOORD"},
];
const TAXI_MUNICIPALITIES = ["Middelburg","Vlissingen","Veere","Noord-Beveland","Goes","Kapelle","Borsele","Reimerswaal","Tholen","Schouwen-Duiveland","Terneuzen","Hulst","Sluis"];

function busArtForProvince(province: string): string {
  if (province === 'Zeeland') return '/bus-art/zeeland-front.png'
  // De Lijn (West/Oost-Vlaanderen)
  return '/bus-art/delijn-front.png'
}

// Per-line artwork (from ov-route-iconen-512 / buscollectie). Prefer these: they already
// show the correct bus front with line number and destination.
const LINE_ART: Record<string, string> = {
  'zeeland|20': '/bus-art/lines/bus-zeeland-20-goes.png',
  'zeeland|50': '/bus-art/lines/bus-zeeland-50-middelburg.png',
  'zeeland|104': '/bus-art/lines/bus-zeeland-104-vlissingen.png',
  'delijn|2': '/bus-art/lines/bus-delijn-2-oostende.png',
  'delijn|3': '/bus-art/lines/bus-delijn-3-brugge.png',
  'delijn|20': '/bus-art/lines/bus-delijn-20-tielt.png',
  'delijn|42|brugge': '/bus-art/lines/bus-delijn-42-brugge.png',
  'delijn|42|breskens': '/bus-art/lines/bus-delijn-42-breskens.png',
}

function lineArtFor(line: string, province: string, dest?: string): string | null {
  const ln = String(line || '').trim().toLowerCase()
  const provKey = province === 'Zeeland' ? 'zeeland' : 'delijn'
  const d = (dest || '').toLowerCase()
  // Line 42 has two De Lijn variants (Brugge / Breskens) — only pick when destination proves it.
  if (provKey === 'delijn' && ln === '42') {
    if (d.includes('brugge')) return LINE_ART['delijn|42|brugge']
    if (d.includes('breskens') || d.includes('sluis') || d.includes('cadzand')) return LINE_ART['delijn|42|breskens']
    return null
  }
  return LINE_ART[`${provKey}|${ln}`] || null
}

function BusFront({ line, dest, active, province }: { line: string; dest?: string; active?: boolean; province: string }) {
  const label = String(line || '?')
  const specific = lineArtFor(label, province, dest)
  const destText = dest ? (dest.length > 18 ? dest.slice(0, 18) + '…' : dest) : (active ? 'LIVE' : 'lijn ' + label)
  const numSize = label.length <= 2 ? 28 : label.length <= 3 ? 22 : 17
  // Specific artwork already contains line+destination -> show it clean (no overlay text).
  if (specific) {
    return (
      <div className={`busFront busFrontSpecific ${active ? 'live' : ''}`} aria-label={`Bus lijn ${label}${dest ? ' richting ' + dest : ''}`}>
        <img className="busFrontPhotoSpecific" src={specific} alt={`Bus lijn ${label}`} loading="lazy" draggable={false} />
        {active && <div className="busFrontLiveTag">LIVE</div>}
      </div>
    )
  }
  return (
    <div className={`busFront ${active ? 'live' : ''}`} aria-label={`Bus lijn ${label}`}>
      <img className="busFrontPhoto" src={busArtForProvince(province)} alt="" loading="lazy" draggable={false} />
      <div className="busFrontShade" aria-hidden="true" />
      <div className="busFrontDest" title={dest || ''}>{destText}</div>
      <div className="busFrontNum" style={{ fontSize: numSize }}>{label}</div>
    </div>
  )
}

function provinceForVehicle(v: Vehicle): 'Zeeland' | 'West-Vlaanderen' | 'Oost-Vlaanderen' | 'unknown' {
  const op = (v.operator || '').toLowerCase()
  const lat = v.latitude ?? 0
  const lon = v.longitude ?? 0
  if (op.includes('delijn') || op.includes('de lijn')) {
    return lon >= 3.75 ? 'Oost-Vlaanderen' : 'West-Vlaanderen'
  }
  if (op.includes('ovapi') || op.includes('connexxion') || op.includes('ebs') || op.includes('keolis')) return 'Zeeland'
  if (lat > 51.15 && lon < 4.25) return 'Zeeland'
  if (lat <= 51.45 && lon >= 2.5 && lon < 4.35) return lon >= 3.75 ? 'Oost-Vlaanderen' : 'West-Vlaanderen'
  return 'unknown'
}

function destinationForLine(list: Vehicle[], line: string, province?: string): string | undefined {
  const needle = line.trim().toLowerCase()
  const pool = province ? list.filter(v => provinceForVehicle(v) === province) : list
  const v = pool.find(x => (x.lineNumber||'').trim().toLowerCase() === needle && x.destination)
    || pool.find(x => (x.lineNumber||'').trim().toLowerCase().startsWith(needle) && x.destination)
    || list.find(x => (x.lineNumber||'').trim().toLowerCase() === needle && x.destination)
  return v?.destination
}

export default function App() {
  const mapRef = useRef<maplibregl.Map|null>(null)
  const divRef = useRef<HTMLDivElement|null>(null)
  const [vehicles, setVehicles] = useState<Vehicle[]>([])
  const [alerts, setAlerts] = useState<any[]>([])
  const [filter, setFilter] = useState('')
  const [status, setStatus] = useState('')
  const [selected, setSelected] = useState<Vehicle|null>(null)
  const [followId, setFollowId] = useState<string|null>(null)
  const [mapMode, setMapMode] = useState<MapMode>(() => {
    const v = localStorage.getItem('dda-map-mode') as MapMode | null
    return (v === 'osm' || v === 'sat' || v === 'sat3d' || v === 'dark' || v === 'night') ? v : 'osm'
  })
  useEffect(() => { localStorage.setItem('dda-map-mode', mapMode) }, [mapMode])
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
  const [taxiQ, setTaxiQ] = useState('')
  const [taxiMun, setTaxiMun] = useState<string | null>(null)
  // Thema: 1 = donker, 2 = licht, 3 = volg systeem. Verving de oude "UI 1/2/3"-knop,
  // waarvan de ui1/ui2/ui3-class nul CSS-regels had (een placebo-bediening).
  const [theme, setTheme] = useState<1|2|3>(() => {
    const n = Number(localStorage.getItem('dda-theme') || '1')
    return (n===2||n===3)?n:1
  })
  const [themeName, setThemeName] = useState<'dark'|'light'>(theme===2?'light':'dark')
  useEffect(() => {
    const mq = window.matchMedia('(prefers-color-scheme: light)')
    const apply = () => setThemeName(theme===3 ? (mq.matches?'light':'dark') : theme===2?'light':'dark')
    apply()
    mq.addEventListener('change', apply)
    return () => mq.removeEventListener('change', apply)
  }, [theme])
  useEffect(() => { document.documentElement.dataset.theme = themeName }, [themeName])
  const pickTheme = (n:1|2|3) => { setTheme(n); localStorage.setItem('dda-theme', String(n)) }
  const cycleTheme = () => pickTheme(theme===1?2:theme===2?3:1)
  const [lastUpdate, setLastUpdate] = useState<Date|null>(null)
  const [modeFilter, setModeFilter] = useState<'all'|'bus'|'train'>('all')
  const [copied, setCopied] = useState('')
  const [linesProvince, setLinesProvince] = useState<'Zeeland'|'West-Vlaanderen'|'Oost-Vlaanderen'|null>(null)
  const [linesByProvince, setLinesByProvince] = useState<Record<string,string[]>|null>(null)
  const [favLines, setFavLines] = useState<string[]>(() => { try { return JSON.parse(localStorage.getItem('dda-fav-lines')||'[]') } catch { return [] } })
  const [favStops, setFavStops] = useState<string[]>(() => { try { return JSON.parse(localStorage.getItem('dda-fav-stops')||'[]') } catch { return [] } })
  const [stopBoardOpen, setStopBoardOpen] = useState(false)
  const pickModeRef = useRef(false)
  useEffect(() => { pickModeRef.current = pickMode }, [pickMode])

  const didFit = useRef(false)
  const routeShapesRef = useRef<any | null>(null)
  const stopRoutesRef = useRef<any | null>(null)
  const trailsRef = useRef<Record<string, [number,number][]>>({})
  const prevPosRef = useRef<Record<string, [number,number]>>({})
  const animRef = useRef<number | null>(null)
  const nearbyGeoRef = useRef<any>(empty())
  const walkRouteGeoRef = useRef<any>(empty())
  const vehiclesRef = useRef<Vehicle[]>([])
  const stopsReqRef = useRef(0)
  const filterRef = useRef(filter)
  const modeFilterRef = useRef(modeFilter)
  const selectedRef = useRef<Vehicle|null>(selected)
  const mapModeInitRef = useRef(true)
  useEffect(() => { filterRef.current = filter }, [filter])
  useEffect(() => { modeFilterRef.current = modeFilter }, [modeFilter])
  useEffect(() => { selectedRef.current = selected }, [selected])
  const t = (k:string) => I18N[lang][k] || I18N.nl[k] || k

  useEffect(() => { localStorage.setItem('dda-lang', lang); document.documentElement.lang = lang; document.documentElement.dir = lang === 'ar' ? 'rtl' : 'ltr' }, [lang])
  useEffect(() => { localStorage.setItem('dda-fav-lines', JSON.stringify(favLines)) }, [favLines])
  useEffect(() => { localStorage.setItem('dda-fav-stops', JSON.stringify(favStops)) }, [favStops])
  useEffect(() => { const id = setInterval(() => setClock(new Date()), 1000); return () => clearInterval(id) }, [])
  useEffect(() => { setStatus(t('loading')) }, [lang])

  useEffect(() => {
    const p = new URLSearchParams(location.search)
    const line = p.get('line')
    const stop = p.get('stop')
    if (line) { setFilter(line); setPanelSize(2); setMenu('lijnen') }
    if (stop) { setFilter(stop); setPanelSize(2); setMenu('haltes') }
  }, [])

  useEffect(() => {
    if (!divRef.current || mapRef.current) return
    const initialMode = ((localStorage.getItem('dda-map-mode') as MapMode | null) || 'osm')
    const safeMode: MapMode = (initialMode === 'osm' || initialMode === 'sat' || initialMode === 'sat3d' || initialMode === 'dark' || initialMode === 'night') ? initialMode : 'osm'
    const map = new maplibregl.Map({ container: divRef.current, style: makeMapStyle(safeMode), center: [3.55, 51.25], zoom: 10, maxPitch: 72 })
    map.addControl(new maplibregl.NavigationControl({ showCompass: true, visualizePitch: true }), 'top-right')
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
    // Skip the initial mount: the map is already created with the saved style.
    if (mapModeInitRef.current) { mapModeInitRef.current = false; return }
    const center = map.getCenter(); const zoom = map.getZoom(); const bearing = map.getBearing(); const pitch = map.getPitch()
    const style = makeMapStyle(mapMode)
    const targetPitch = mapMode === 'sat3d' ? Math.max(pitch, 52) : (mapMode === 'sat' ? Math.min(pitch, 30) : (mapMode === 'night' || mapMode === 'dark') ? Math.min(pitch, 45) : 0)
    let cancelled = false
    map.setStyle(style)
    map.once('style.load', async () => {
      if (cancelled) return
      await loadIcons(map)
      addVehicleLayers(map); syncData(map); loadStops()
      // Re-apply dynamic sources lost by setStyle
      try { void refreshRouteShapes(filterRef.current) } catch {}
      try {
        const ns = map.getSource('nearby-stops') as GeoJSONSource | undefined
        if (ns && nearbyGeoRef.current) ns.setData(nearbyGeoRef.current as any)
        const wr = map.getSource('walk-route') as GeoJSONSource | undefined
        if (wr && walkRouteGeoRef.current) wr.setData(walkRouteGeoRef.current as any)
      } catch {}
      // Re-apply visibility toggles lost by setStyle
      try {
        const vis = (on:boolean) => on ? 'visible' : 'none'
        ;['clusters','cluster-count','unclustered'].forEach(id => { if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', vis(showRoutes || showStops)) })
        ;['stops-circle','stations-icon','nearby-stops-circle','nearby-stops-label','walk-route-line'].forEach(id => { if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', vis(showStops)) })
        ;['route-shapes-line'].forEach(id => { if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', vis(showRoutes)) })
        ;['trails-line'].forEach(id => { if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', vis(showTrails)) })
      } catch {}
      // 3D view (pitched camera over satellite). No terrain DEM to avoid extra deps/failure.
      try { if (map.getLayer('sky')) map.removeLayer('sky' as any) } catch {}
      if (mapMode === 'sat3d') {
        try { map.addLayer({ id: 'sky', type: 'sky', paint: { 'sky-type': 'atmosphere', 'sky-atmosphere-sun': [0.0, 70.0], 'sky-atmosphere-sun-intensity': 15 } } as any) } catch {}
        map.easeTo({ center, zoom, bearing, pitch: targetPitch, duration: 600 })
      } else {
        map.easeTo({ center, zoom, bearing, pitch: targetPitch, duration: 400 })
      }
    })
    return () => { cancelled = true }
  }, [mapMode])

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
    map.addLayer({ id:'nearby-stops-label', type:'symbol', source:'nearby-stops', layout:{ 'text-field':['get','name'],'text-size':11,'text-offset':[0,1.8],'text-anchor':'top','text-font':['Noto Sans Regular'],'text-allow-overlap':true }, paint:{ 'text-color':'#fff','text-halo-color':'#263238','text-halo-width':1.2 } })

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

  async function refreshRouteShapes(lineRaw: string) {
    const map = mapRef.current; if (!map) return
    const src = map.getSource('route-shapes') as GeoJSONSource | undefined; if (!src) return
    const line = lineRaw.trim()
    if (!line) { src.setData(empty()); return }
    try {
      const shapes = await getRouteShapesForLine(line)
      if (filterRef.current.trim() !== line) return
      const feats = shapes.map((s:any) => ({ type:'Feature', geometry:{ type:'LineString', coordinates:s.coords }, properties:{ name:s.name||'' } }))
      src.setData({ type:'FeatureCollection', features: feats } as any)
    } catch { try { src.setData(empty()) } catch {} }
  }

  useEffect(() => { void refreshRouteShapes(filter) }, [filter])

  function getFilteredNow(f = filterRef.current, mf = modeFilterRef.current, list = vehiclesRef.current) {
    const q = f.trim().toLowerCase()
    let base = list
    if (mf !== 'all') base = base.filter(v => mf === 'train' ? detectVehicleType(v) === 'TRAIN' : detectVehicleType(v) !== 'TRAIN')
    if (!q) return base
    const looksLikeLine = q.length <= 6 && /\d/.test(q)
    return base.filter(v => {
      const ln = (v.lineNumber||'').toLowerCase().trim()
      const rid = (v.routeId||'').toLowerCase().trim()
      const op = (v.operator||'').toLowerCase()
      const dest = (v.destination||'').toLowerCase()
      const stop = (v.nextStop||'').toLowerCase()
      if (looksLikeLine) return ln === q || ln.startsWith(q) || q.startsWith(ln) || rid === q
      return ln.includes(q) || rid.includes(q) || op.includes(q) || dest.includes(q) || stop.includes(q)
    })
  }

  function syncData(mapArg?: maplibregl.Map) {
    const map = mapArg || mapRef.current; if (!map) return
    const src = map.getSource('vehicles') as GeoJSONSource | undefined; if (!src) return
    const filtered = getFilteredNow()
    const selId = selectedRef.current?.id
    const targets: Record<string, [number,number]> = {}
    for (const v of filtered) targets[v.id] = [v.longitude, v.latitude]
    const starts: Record<string, [number,number]> = {}
    for (const v of filtered) starts[v.id] = prevPosRef.current[v.id] || [v.longitude, v.latitude]

    if (animRef.current) { cancelAnimationFrame(animRef.current); animRef.current = null }
    const duration = 1800
    const t0 = performance.now()
    const render = (now: number) => {
      const p = Math.min(1, (now - t0) / duration)
      const ease = p < 0.5 ? 2*p*p : 1 - Math.pow(-2*p+2,2)/2
      const features = filtered.map(v => {
        const s = starts[v.id] || [v.longitude, v.latitude]
        const t = targets[v.id] || [v.longitude, v.latitude]
        const lon = s[0] + (t[0]-s[0]) * ease
        const lat = s[1] + (t[1]-s[1]) * ease
        return { type:'Feature', geometry:{ type:'Point', coordinates:[lon, lat] }, properties:{ id:v.id, line:v.lineNumber||'?', selected:selId===v.id, bearing:v.bearing??null, operator:v.operator||'OVapi-NL', vehicleType: detectVehicleType(v) } }
      })
      src.setData({ type:'FeatureCollection', features } as any)
      if (p < 1) { animRef.current = requestAnimationFrame(render) } else {
        prevPosRef.current = { ...prevPosRef.current, ...targets }
        animRef.current = null
      }
    }
    animRef.current = requestAnimationFrame(render)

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
    let base = vehicles
    if (modeFilter !== 'all') {
      base = base.filter(v => modeFilter === 'train' ? detectVehicleType(v) === 'TRAIN' : detectVehicleType(v) !== 'TRAIN')
    }
    if (!q) return base
    const looksLikeLine = q.length <= 6 && /\d/.test(q)
    return base.filter(v => {
      const ln = (v.lineNumber||'').toLowerCase().trim()
      const rid = (v.routeId||'').toLowerCase().trim()
      const op = (v.operator||'').toLowerCase()
      const dest = (v.destination||'').toLowerCase()
      const stop = (v.nextStop||'').toLowerCase()
      if (looksLikeLine) return ln === q || ln.startsWith(q) || q.startsWith(ln) || rid === q
      return ln.includes(q) || rid.includes(q) || op.includes(q) || dest.includes(q) || stop.includes(q)
    })
  }

  async function load() {
    try {
      const [res, ar] = await Promise.all([
        fetch(`${API}/api/v1/transit/vehicles`),
        fetch(`${API}/api/v1/transit/alerts`).catch(()=>null as any),
      ])
      const json = await res.json()
      const vs: Vehicle[] = (json.vehicles || []).filter((v:Vehicle)=>v.latitude && v.longitude)
      setVehicles(vs)
      if (ar && (ar as Response).ok) {
        try { const aj = await (ar as Response).json(); setAlerts((aj.alerts||[]).slice(0,6)) } catch {}
      }
      const now = new Date()
      setLastUpdate(now)
      const srcs = json.sources ? Object.entries(json.sources).map(([k,v]:any)=>`${k}:${v.count}${v.stale?'~':''}`).join(' ') : ''
      setStatus(`${vs.length} ${t('vehicles')} • ${srcs}`)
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
            type:'Feature', geometry:{ type:'Point', coordinates: [s.lon,s.lat] }, properties:{ name:s.name||'Halte', nearest: idx===0 }
          }))
          const ns = map.getSource('nearby-stops') as GeoJSONSource | undefined
          const geo = { type:'FeatureCollection', features: feats } as any
          nearbyGeoRef.current = geo
          ns?.setData(geo)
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
            const wgeo = { type:'FeatureCollection', features: coords.length>=2 ? [{ type:'Feature', geometry:{ type:'LineString', coordinates: coords }, properties:{} }] : [] } as any
            walkRouteGeoRef.current = wgeo
            wr?.setData(wgeo)
            if (coords.length>=2) { const b=new maplibregl.LngLatBounds(); coords.forEach((c:any)=>b.extend(c)); map.fitBounds(b,{padding:80,maxZoom:16,duration:500}) }
          } catch {}
        }
        setStatus(`${stops.length} halte(s) dichtbij`)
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
    if (followId) {
      setPanelSize(0)
      setLinesProvince(null)
      // keep menu state but UI hides nav when following
    }
  }, [followId])

  useEffect(() => {
    if (menu !== 'lijnen' || linesByProvince) return
    fetch('/data/lines-by-province.json').then(r=>r.json()).then(setLinesByProvince).catch(()=>{})
  }, [menu, linesByProvince])

  useEffect(() => {
    const map = mapRef.current; if (!map) return;
    const handler = (e:any) => {
      if (!pickModeRef.current) return;
      const lat = e.lngLat.lat, lon = e.lngLat.lng;
      setManualLoc({lat, lon});
      setPickMode(false);
      setMenu('nabij');
      setStatus(`Handmatige locatie gezet: ${lat.toFixed(5)}, ${lon.toFixed(5)}`);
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

  function followLineLive(line: string, province?: 'Zeeland'|'West-Vlaanderen'|'Oost-Vlaanderen') {
    const needle = line.trim().toLowerCase()
    if (!needle) return
    setFilter(line.trim())
    // pick the best active vehicle for this line (exact match first), scoped to province when known
    const poolAll = vehiclesRef.current.length ? vehiclesRef.current : vehicles
    const pool = province ? poolAll.filter(x => provinceForVehicle(x) === province) : poolAll
    const pick = (arr: Vehicle[]) =>
      arr.find(x => (x.lineNumber || '').trim().toLowerCase() === needle)
      || arr.find(x => (x.lineNumber || '').trim().toLowerCase().startsWith(needle))
      || arr.find(x => needle.startsWith((x.lineNumber || '').trim().toLowerCase()) && (x.lineNumber || '').trim())
    const v = pick(pool) || (province ? pick(poolAll) : undefined)
    // close all menus/panels regardless
    setLinesProvince(null)
    setMenu('haltes')
    setPanelSize(0)
    setStopBoardOpen(false)
    setNearbyResults([])
    if (v) {
      setSelected(v)
      setFollowId(v.id)
      const map = mapRef.current
      if (map && v.longitude != null && v.latitude != null) {
        try { map.flyTo({ center: [v.longitude, v.latitude], zoom: Math.max(map.getZoom(), 14), duration: 700 }) } catch {}
      }
      setStatus(`Live volgen: lijn ${v.lineNumber || line}${v.destination ? ' → ' + v.destination : ''}`)
    } else {
      setFollowId(null)
      setSelected(null)
      // keep the line filter + route shapes visible so the user still sees the route
      setPanelSize(0)
      setStatus(t('noBusLine') + (province ? ` (${province})` : ''))
    }
  }



  const filtered = getFiltered()
  const appVersion = '1.0.59'
  const fmtDate = new Intl.DateTimeFormat(lang, { weekday:'short', day:'numeric', month:'short', year:'numeric' }).format(clock)
  const fmtTime = clock.toLocaleTimeString(lang, { hour:'2-digit', minute:'2-digit', second:'2-digit' })
  const ageSec = lastUpdate ? Math.max(0, Math.floor((clock.getTime() - lastUpdate.getTime())/1000)) : null
  const freshColor = ageSec == null ? 'var(--muted, #9fb3c8)' : ageSec < 25 ? 'var(--accent-ink, #1de9b6)' : ageSec < 60 ? 'var(--fresh-warn, #ffca28)' : 'var(--fresh-bad, #ff5252)'
  const freshLabel = ageSec == null ? '...' : ageSec < 60 ? `${ageSec}s` : `${Math.floor(ageSec/60)}m`
  const busCount = vehicles.filter(v=>detectVehicleType(v)!=='TRAIN').length
  const trainCount = vehicles.filter(v=>detectVehicleType(v)==='TRAIN').length
  const copyText = async (text:string, label:string) => { try { await navigator.clipboard.writeText(text); setCopied(label); setTimeout(()=>setCopied(''),1500) } catch {} }
  return <div className="app">
    <div ref={divRef} className="map" aria-label="Live kaart" role="application" />
    <div className="topClock">
      <div className="clockTime">{fmtTime} <span className="liveBadge">LIVE</span></div>
      <div className="clockDate">{fmtDate}</div>
      <div style={{fontSize:10,color:freshColor,marginTop:2,display:'flex',alignItems:'center',gap:6,justifyContent:'center'}}>
        <span style={{width:7,height:7,borderRadius:99,background:freshColor,display:'inline-block'}} aria-hidden="true"></span>
        <span>update {freshLabel}</span>
      </div>
    </div>
    {!followId && <button type="button" className="themeBtn" onClick={cycleTheme} title="Wissel thema: donker / licht / systeem" aria-label={`Wissel thema, huidig: ${theme===2?'licht':theme===3?'systeem':'donker'}`}><Ico name={theme===2?'sun':theme===3?'auto':'moon'} size={15}/></button>}
    {!followId && <nav className="rightNav" aria-label="Hoofdnavigatie">
      <button type="button" className={menu==='haltes' && panelSize>=2 ?'active':''} aria-pressed={menu==='haltes' && panelSize>=2} onClick={()=>{ if(menu==='haltes' && panelSize>=2){ setPanelSize(0); } else { setMenu('haltes'); setPanelSize(2);} }}>Haltes</button>
      <button type="button" className={menu==='lijnen' && panelSize>=2 ?'active':''} aria-pressed={menu==='lijnen' && panelSize>=2} onClick={()=>{ if(menu==='lijnen' && panelSize>=2){ setPanelSize(0); setLinesProvince(null);} else { setMenu('lijnen'); setPanelSize(2);} }}>Lijnen</button>
      <button type="button" className={menu==='taxis' && panelSize>=2 ?'active':''} aria-pressed={menu==='taxis' && panelSize>=2} onClick={()=>{ if(menu==='taxis' && panelSize>=2){ setPanelSize(0); setMenu('haltes'); } else { setMenu('taxis'); setPanelSize(0); setLinesProvince(null); } }}>Taxi's</button>
      <button type="button" className={menu==='plan' && panelSize>=2 ?'active':''} aria-pressed={menu==='plan' && panelSize>=2} onClick={()=>{ if(menu==='plan' && panelSize>=2){ setPanelSize(0); } else { setMenu('plan'); setPanelSize(2);} }}>Plan bestemming</button>
      <button type="button" className={menu==='nabij' && panelSize>=2 ?'active':''} aria-pressed={menu==='nabij' && panelSize>=2} onClick={()=>{ if(menu==='nabij' && panelSize>=2){ setPanelSize(0); setNearbyResults([]);} else { setMenu('nabij'); setPanelSize(2); loadNearby(); } }}>Nabij</button>
      <button type="button" className={menu==='instellingen' && panelSize>=2 ?'active':''} aria-pressed={menu==='instellingen' && panelSize>=2} onClick={()=>{ if(menu==='instellingen' && panelSize>=2){ setPanelSize(0); } else { setMenu('instellingen'); setPanelSize(2);} }}>Instellingen</button>
      <button type="button" onClick={locateMe} title="Locatie" aria-label="Centreer op mijn locatie"><Ico name="pin" size={13}/> Locatie</button>
    </nav>}
    {stopBoardOpen && selectedStop && <div className="linesOverlay" onClick={()=>setStopBoardOpen(false)}>
      <div className="linesOverlayInner" onClick={e=>e.stopPropagation()} style={{maxWidth:900}}>
        <div style={{display:'flex',justifyContent:'space-between',gap:8,alignItems:'center',marginBottom:10}}>
          <div>
            <div style={{fontSize:22,fontWeight:800,display:'flex',alignItems:'center',gap:8}}><Ico name="pin" size={20}/>{selectedStop.name}</div>
            <div className="muted">Live vertrekbord • {fmtDate} {fmtTime}</div>
          </div>
          <button type="button" onClick={()=>setStopBoardOpen(false)}>{t('close')}</button>
        </div>
        {stopDepartures.length === 0 ? <div className="muted">{t('noDep')}</div> : stopDepartures.slice(0,12).map((d:any,i:number)=>{
          const min = minutesUntil(String(d.time||''), clock)
          const label = depLabel(String(d.time||''), clock)
          return <div key={i} style={{display:'grid',gridTemplateColumns:'90px 70px 1fr 70px',gap:10,alignItems:'center',padding:'10px 0',borderTop:'1px solid var(--line-soft, rgba(255,255,255,.08))',color:i===0?'var(--accent-ink, #1de9b6)':'var(--text-2, #d7e3ef)'}}>
            <div style={{fontSize:24,fontWeight:800}}>{label}</div>
            <div className="badge" style={{fontSize:16}}>{d.line||'?'}</div>
            <div style={{fontSize:16}}>{d.destination||''}</div>
            <div className="muted">{min!=null && min>0 && min<60 ? d.time : ''}</div>
          </div>
        })}
      </div>
    </div>}
    {menu==='lijnen' && linesProvince && <div className="linesOverlay">
      <div className="linesOverlayInner">
        <div style={{display:'flex',justifyContent:'space-between',gap:8,alignItems:'center',marginBottom:8}}>
          <div><strong>{linesProvince}</strong> <span className="muted">({(linesByProvince?.[linesProvince]||[]).length} lijnen)</span></div>
          <div style={{display:'flex',gap:6}}>
            <button type="button" onClick={()=>setLinesProvince(null)}>Andere provincie</button>
            <button type="button" onClick={()=>{ setLinesProvince(null); setMenu('haltes'); setPanelSize(0); }}>{t('close')}</button>
          </div>
        </div>
        <div className="muted" style={{marginBottom:10}}>Klik op een lijn: menus sluiten en de bus wordt live gevolgd. De bestemming komt van de live feed.</div>
        <div className="linesGrid">
          {(linesByProvince?.[linesProvince]||[]).map(ln => {
            const inProvince = vehicles.filter(v => provinceForVehicle(v) === linesProvince)
            const active = inProvince.some(v => (v.lineNumber||'').trim().toLowerCase() === String(ln).trim().toLowerCase())
            const dest = active ? destinationForLine(vehicles, String(ln), linesProvince) : undefined
            return (
              <button type="button" key={ln} className={`linePickBtn linePickBus${active?' live':''}`} onClick={() => followLineLive(String(ln), linesProvince)} title={active ? `Volg lijn ${ln} live` : `Toon lijn ${ln}`} aria-label={`Lijn ${ln}${dest ? ', richting '+dest : ''}${active ? ', nu live' : ''}`}>
                <div className="linePickBusArt"><BusFront line={String(ln)} dest={dest} active={active} province={linesProvince} /></div>
                <div className="linePickBusMeta">
                  <span className={`linePickLiveDot ${active?'on':'off'}`} aria-hidden="true"></span>
                  <span className="linePickBusDest">{dest ? dest : (active ? 'live' : '—')}</span>
                </div>
              </button>
            )
          })}
          {(!linesByProvince || !(linesByProvince[linesProvince]||[]).length) && <div className="muted">Lijnen laden…</div>}
        </div>
      </div>
    </div>}
    {!followId && <div className="aboutBox">
      <div>v{appVersion}</div>
      <div style={{marginTop:4,color:'var(--text-2, #d7e3ef)'}}><strong>DDA Live Transit</strong></div>
      <div className="muted">Live OV voor Zeeland & Vlaanderen</div>
      <div className="muted">Versie: webapp</div>
      <div style={{marginTop:6,display:'grid',gap:4}}>
        <a href="https://www.digitaldopeadvisors.com/" target="_blank" rel="noreferrer" style={{color:'var(--accent-ink, #1de9b6)'}}>digitaldopeadvisors.com</a>
        <a href="https://transit.dda.network/" target="_blank" rel="noreferrer" style={{color:'var(--accent-ink, #1de9b6)'}}>transit.dda.network</a>
        <a href="https://github.com/Deus73/DDA-Live-Transit/blob/master/PRIVACY_POLICY.md" target="_blank" rel="noreferrer" style={{color:'var(--muted, #9fb3c8)'}}>Privacy</a>
      </div>
    </div>}
    <aside className={`panel ${panelSize===0?'mini':panelSize===1?'small':''}`} aria-label="Bedieningspaneel">
      <button type="button" className="brandBtn" onClick={()=>setPanelSize(s => (s+1)%4)} aria-label={panelSize===0 ? 'Open bedieningspaneel' : 'Wijzig paneelgrootte'} title="Paneel openen/sluiten">
        <img src="/icons/dda_logo.png" alt="" aria-hidden="true" style={{width:panelSize===0?52:72,height:panelSize===0?52:72, background:'transparent'}} />
        <h1 style={{flex:1,margin:0,textAlign:'left',display:'flex',alignItems:'center',gap:8}}>{panelSize===0 ? <><Ico name="bus" size={20}/>{filtered.length}</> : t('app')}</h1>
      </button>
      {panelSize>=1 && <>
        <div className="row" style={{marginTop:10}}>
          <input value={filter} onChange={e=>setFilter(e.target.value)} placeholder={t('filter')} aria-label="Filter op lijn, operator of bestemming" />
          <button type="button" onClick={load}>{t('refresh')}</button>
        </div>
        <div className="row" style={{marginTop:6,flexWrap:'wrap'}}>
          <button type="button" className={modeFilter==='all'?'active':''} aria-pressed={modeFilter==='all'} onClick={()=>setModeFilter('all')}>Alles ({vehicles.length})</button>
          <button type="button" className={modeFilter==='bus'?'active':''} aria-pressed={modeFilter==='bus'} onClick={()=>setModeFilter('bus')}><Ico name="bus" size={13}/> Bus ({busCount})</button>
          <button type="button" className={modeFilter==='train'?'active':''} aria-pressed={modeFilter==='train'} onClick={()=>setModeFilter('train')}><Ico name="train" size={13}/> Trein ({trainCount})</button>
          {copied && <span className="muted" style={{fontSize:11}} role="status" aria-live="polite">{copied}</span>}
        </div>
        <div className="row">
          <button type="button" onClick={locateMe}><Ico name="pin" size={13}/> {t('loc')}</button>
          <button type="button" onClick={fitVehicles}>{t('fit')}</button>
          <button type="button" className={autoFit?'active':''} aria-pressed={autoFit} onClick={()=>{setAutoFit(a=>!a); didFit.current=false}}>Auto-fit</button>
        </div>
        <div className="mapModeRow" role="group" aria-label="Kaartweergave">
          {([['osm','Kaart'],['sat','Sat'],['sat3d','Sat 3D'],['dark','Donker'],['night','Nacht']] as [MapMode,string][]).map(([k,label]) => (
            <button type="button" key={k} className={`mapModeBtn ${mapMode===k?'active':''}`} aria-pressed={mapMode===k} onClick={()=>setMapMode(k)}>{label}</button>
          ))}
        </div>

        {menu==='instellingen' && <div className="item" style={{marginTop:8}}>
          <div><strong>Instellingen</strong></div>
          <div className="langRow" style={{marginTop:8}}>
            {LANGS.map(l => <button type="button" key={l.k} className={`langBtn ${lang===l.k?'active':''}`} onClick={()=>setLang(l.k)} aria-pressed={lang===l.k} title={l.k.toUpperCase()}>{l.code}</button>)}
          </div>
          <div className="langRow" style={{marginTop:0}} role="group" aria-label="Thema">
            <button type="button" className={`langBtn ${theme===1?'active':''}`} onClick={()=>pickTheme(1)} aria-pressed={theme===1} title="Donker thema">Donker</button>
            <button type="button" className={`langBtn ${theme===2?'active':''}`} onClick={()=>pickTheme(2)} aria-pressed={theme===2} title="Licht thema">Licht</button>
            <button type="button" className={`langBtn ${theme===3?'active':''}`} onClick={()=>pickTheme(3)} aria-pressed={theme===3} title="Volg het systeemthema">Auto</button>
          </div>
          <div className="row" style={{marginTop:8}}>
            <button type="button" className={showStops?'active':''} onClick={()=>setShowStops(v=>!v)}>{t('stops')}</button>
            <button type="button" className={showRoutes?'active':''} onClick={()=>setShowRoutes(v=>!v)}>{t('routes')}</button>
            <button type="button" className={showTrails?'active':''} onClick={()=>setShowTrails(v=>!v)}>{t('trails')}</button>
          </div>
        </div>}

        {menu==='plan' && <div className="item" style={{marginTop:8}}>
          <div><strong>Plan Bestemming</strong></div>
          <div className="row" style={{marginTop:8}}>
            <input value={planDest} onChange={e=>setPlanDest(e.target.value)} placeholder="Bestemming (plaats/adres)" aria-label="Bestemming" />
          </div>
          <div className="row" style={{marginTop:8}}>
            <button type="button" onClick={()=>{
              if (!planDest.trim()) return;
              const q = encodeURIComponent(planDest.trim());
              window.open(`https://www.google.com/maps/dir/?api=1&destination=${q}&travelmode=transit`, '_blank');
            }}>Google Maps OV</button>
            <button type="button" onClick={()=>{
              if (!planDest.trim()) return;
              const q = encodeURIComponent(planDest.trim());
              window.open(`https://9292.nl/?naar=${q}`, '_blank');
            }}>9292.nl</button>
          </div>
        </div>}

        {menu==='taxis' && <div className="linesOverlay taxiOverlay" onClick={()=>{ setMenu('haltes'); setPanelSize(0); }}>
      <div className="linesOverlayInner taxiOverlayInner" onClick={e=>e.stopPropagation()}>
        <div style={{display:'flex',justifyContent:'space-between',gap:12,alignItems:'flex-start',marginBottom:12,flexWrap:'wrap'}}>
          <div style={{display:'flex',alignItems:'center',gap:12}}>
            <img src="/icons/dda_logo.png" alt="DDA" style={{width:52,height:52,borderRadius:10}} />
            <div>
              <div style={{fontSize:24,fontWeight:800}}>Taxi's & Regiotaxi</div>
              <div className="muted">Zeeland & grensregio — tik op een nummer om te bellen.</div>
            </div>
          </div>
          <button type="button" onClick={()=>{ setMenu('haltes'); setPanelSize(0); }}>{t('close')}</button>
        </div>

        <div className="taxiTopGrid">
          <div className="taxiCard">
            <div className="taxiCardTitle"><Ico name="phone" size={14}/> Zeeuwse Huub / Regiotaxi reserveren</div>
            <div className="muted" style={{marginTop:4}}>Telefonisch boeken, 7 dagen per week 07:00–23:00 (GV Zeeland).</div>
            <div style={{marginTop:10,display:'grid',gap:8}}>
              <a className="taxiPhoneRow" href="tel:0882358050"><span>Regiotaxi Walcheren</span><strong>088 235 8050</strong></a>
              <a className="taxiPhoneRow" href="tel:0113745050"><span>Regiotaxi Oosterschelde</span><strong>0113 74 50 50</strong></a>
              <a className="taxiPhoneRow" href="tel:0882358010"><span>Regiotaxi Hulst / Sluis / Terneuzen</span><strong>088 235 8010</strong></a>
            </div>
          </div>
          <div className="taxiCard">
            <div className="taxiCardTitle"><Ico name="bus" size={14}/> Huub / buurtbus</div>
            <div className="muted" style={{marginTop:4}}>Huub/De Lijn (Vlaanderen): <a href="tel:0881539777" style={{color:'var(--accent-ink)'}}>088 1539 777</a>.</div>
            <div className="muted" style={{marginTop:6}}>Buurtbus/Regiotaxi Zeeland: gebruik de reserveringsnummers of de vervoerder in je regio.</div>
            <div className="muted" style={{marginTop:8, fontSize:12}}>⚠️ Boven water kun je geen taxi bellen om onder water rond te rijden: Zeeuws-Vlaanderen en de rest van Zeeland blijven gescheiden.</div>
          </div>
        </div>

        <div className="taxiSearchRow">
          <input value={taxiQ} onChange={e=>setTaxiQ(e.target.value)} placeholder="Zoek taxi, plaats of gemeente" aria-label="Zoek taxi, plaats of gemeente" />
          <div className="muted" style={{whiteSpace:'nowrap'}}>{(() => { const needle=taxiQ.trim().toLowerCase(); return TAXI_DATA.filter((t:any)=>(!taxiMun||t.municipality===taxiMun)&&(!needle||t.name.toLowerCase().includes(needle)||t.place.toLowerCase().includes(needle)||t.municipality.toLowerCase().includes(needle))).length; })()} taxi's</div>
        </div>
        <div className="taxiMunRow">
          <button type="button" className={!taxiMun?'active':''} onClick={()=>setTaxiMun(null)}>Alle</button>
          {TAXI_MUNICIPALITIES.map(m => <button type="button" key={m} className={taxiMun===m?'active':''} onClick={()=>setTaxiMun(m)}>{m}</button>)}
        </div>

        {(() => {
          const needle = taxiQ.trim().toLowerCase()
          const list: any[] = TAXI_DATA.filter((t:any) => (!taxiMun || t.municipality===taxiMun) && (!needle || t.name.toLowerCase().includes(needle) || t.place.toLowerCase().includes(needle) || t.municipality.toLowerCase().includes(needle)))
          const grouped = Array.from(new Map(list.map((t:any) => [t.municipality, list.filter((x:any)=>x.municipality===t.municipality)])).entries())
          return <div className="taxiGroups">
            {grouped.map(([mun, taxis]: any) => <div key={mun} className="taxiGroup">
              <div className="taxiGroupHead"><strong>{mun}</strong><span className="muted">{taxis.length}</span></div>
              <div className="taxiCards">
                {taxis.map((t:any,i:number) => <div key={mun+t.name+i} className="taxiCompanyCard">
                  <div className="taxiCompanyName">{t.name}</div>
                  <div className="muted">{t.place} • {t.region}</div>
                  {t.phone
                    ? <a className="taxiCallBtn" href={`tel:${t.phone.replace(/[^+\d]/g,'')}`}><Ico name="phone" size={13}/> Bel {t.phone}</a>
                    : <div className="muted" style={{marginTop:8}}>Geen nummer bekend</div>}
                </div>)}
              </div>
            </div>)}
            {list.length===0 && <div className="muted" style={{marginTop:8}}>Geen taxi's gevonden. Probeer een andere gemeente of breid het gebied uit.</div>}
          </div>
        })()}

        <div className="taxiCard" style={{marginTop:14}}>
          <div className="taxiCardTitle">Taxi aanmelden / verwijderen</div>
          <div className="muted" style={{marginTop:4}}>Wil je als taxi op de lijst komen, of wil je verwijderd worden? Stuur een e-mail met je gegevens (naam, bedrijf, telefoon, KvK/BTW, gemeente/werkgebied).</div>
          <div style={{marginTop:10}}><a className="taxiCallBtn taxiCallBtnSecondary" href="mailto:info@digitaldopeadvisors.com?subject=Taxi%20aanmelden%20of%20verwijderen%20-%20DDA%20Live%20Transit">Open e-mailverzoek</a></div>
          <div className="muted" style={{marginTop:8, fontSize:12}}>We controleren KvK/BTW voordat een taxi wordt toegevoegd. Verwijderverzoeken worden na controle verwerkt.</div>
        </div>
      </div>
    </div>}

        {menu==='nabij' && <div className="item" style={{marginTop:8}}>
          <div style={{display:'flex',justifyContent:'space-between',alignItems:'center'}}><strong>Nabije Haltes</strong><button type="button" onClick={loadNearby}>Zoek</button></div>
          <div className="muted" style={{marginTop:6}}>Gebruik locatie om haltes dichtbij te tonen.</div>
          <div className="row" style={{marginTop:8}}>
            <button type="button" className={pickMode?'active':''} onClick={()=>setPickMode(v=>!v)}>{pickMode?'Klik nu op de kaart…':'Kies locatie op kaart'}</button>
            {manualLoc && <button type="button" onClick={()=>setManualLoc(null)}>Wis locatie</button>}
          </div>
          {manualLoc && <div className="muted" style={{marginTop:6}}>Handmatige locatie: {manualLoc.lat.toFixed(5)}, {manualLoc.lon.toFixed(5)}</div>}
        </div>}

        {menu==='lijnen' && <div className="item" style={{marginTop:8}}>
          <div><strong>Lijnen per provincie</strong></div>
          <div className="muted" style={{marginTop:4}}>Kies een provincie, tik op een lijnnummer om die bus live te volgen.</div>
          <div style={{display:'grid',gap:6,marginTop:8}}>
            {(['Zeeland','West-Vlaanderen','Oost-Vlaanderen'] as const).map(p => (
              <button type="button" key={p} className={linesProvince===p?'active':''} onClick={()=>setLinesProvince(p)}>{p}</button>
            ))}
          </div>
          {favLines.length>0 && <div style={{marginTop:10}}>
            <div className="muted" style={{marginBottom:4}}>★ Favoriete lijnen</div>
            <div style={{display:'flex',flexWrap:'wrap',gap:6}}>
              {favLines.map(ln => <button type="button" key={ln} className={filter.trim().toLowerCase()===ln.toLowerCase()?'active':''} onClick={()=>{ followLineLive(ln); }}>{ln}</button>)}
            </div>
          </div>}
        </div>}
        {menu==='haltes' && <div style={{marginTop:8}}>
          <div className="muted">Klik op een halte op de kaart of gebruik “Nabije Haltes”.</div>
          {favStops.length>0 && <div style={{marginTop:8}}>
            <div className="muted" style={{marginBottom:4}}>★ Favoriete haltes</div>
            <div style={{display:'flex',flexWrap:'wrap',gap:6}}>
              {favStops.map(s => <button type="button" key={s} onClick={()=>{ setFilter(s); setStatus(`Favoriete halte: ${s}`) }}>{s}</button>)}
            </div>
          </div>}
        </div>}
        <div className={`statusLine ${status.toLowerCase().includes(t('error').toLowerCase()) ? 'error' : 'ok'}`} role="status" aria-live="polite">{status}</div>
        {alerts.length > 0 && <div className="item" style={{marginTop:6,background:'var(--alert-fill, rgba(255,152,0,.12))',border:'1px solid var(--alert-line, rgba(255,152,0,.25))'}}>
          <div><strong><Ico name="alert" size={14}/> Storingen / meldingen</strong></div>
          {alerts.slice(0,3).map((a:any,i:number)=><div key={i} className="muted" style={{marginTop:4}}>{a.headerText || a.descriptionText || a.cause || 'Melding'}{a.routeId?` (lijn ${a.routeId})`:''}</div>)}
        </div>}
        {busAlarm && <div className="item" style={{marginTop:6, background: alarmRinging ? 'var(--alarm-on-fill, rgba(255,82,82,.25))' : 'var(--alarm-fill, rgba(255,193,7,.12))', border:'1px solid var(--alarm-line, rgba(255,193,7,.35))'}}>
          <div><strong><Ico name="bell" size={14}/> {alarmRinging?'ALARM':'Alarm'}</strong> lijn {busAlarm.line} → {busAlarm.dest}</div>
          <div className="muted">{busAlarm.stop} • {busAlarm.time}</div>
          <div className="row" style={{marginTop:4}}>
            {alarmRinging && <button type="button" className="active" onClick={()=>{setAlarmRinging(false)}}>Stop alarm</button>}
            <button type="button" onClick={()=>{setBusAlarm(null); setAlarmRinging(false)}}>Verwijder</button>
          </div>
        </div>}
        {filter.trim() && filtered.length > 0 && (
          <button type="button" className="active" style={{width:'100%',marginTop:6}} onClick={() => followLineLive(filter)}>
            <Ico name="bus" size={14}/> {t('followLine')} {filter.trim()}
          </button>
        )}
        {filter.trim() && filtered.length === 0 && (
          <div className="statusLine" style={{marginTop:6}} role="status">{t('noBusLine')}</div>
        )}
      </>}
      {panelSize>=2 && <>
        <div className="muted" style={{marginTop:4, wordBreak:'break-word'}}>API: {API}</div>
        {selected && <div className="item" style={{marginTop:8}}>
          <div style={{display:'flex',justifyContent:'space-between',gap:8,alignItems:'center'}}>
            <div><span className="badge">{selected.lineNumber||'?'}</span><strong>{selected.destination||selected.operator}</strong></div>
            <span className="muted" style={{fontSize:11,display:'inline-flex',alignItems:'center',gap:4}}><Ico name={detectVehicleType(selected)==='TRAIN'?'train':'bus'} size={13}/> {selected.operator}</span>
          </div>
          <div className="muted" style={{marginTop:4}}>{selected.nextStop?`Volgende halte: ${selected.nextStop}`:'Live positie'} {selected.bearing!=null?`• ${Math.round(selected.bearing)}°`:''}</div>
          <div className="row" style={{marginTop:6,flexWrap:'wrap'}}>
            <button type="button" className={followId===selected.id?'active':''} onClick={()=>setFollowId(f=>f===selected.id?null:selected.id)}>{followId===selected.id?t('stopFollow'):t('follow')}</button>
            <button type="button" onClick={()=>copyText(`${location.origin}${location.pathname}?line=${encodeURIComponent(selected.lineNumber||'')}`, 'Lijnlink gekopieerd')}>Deel lijn</button>
            <button type="button" onClick={()=>{ const ln=String(selected.lineNumber||'').trim(); if(!ln) return; setFavLines(f=>f.includes(ln)?f.filter(x=>x!==ln):[ln,...f].slice(0,20)); }}>★ Lijn</button>
            <button type="button" onClick={()=>{setSelected(null); setFollowId(null)}}>{t('close')}</button>
          </div>
        </div>}
        {nearbyResults.length > 0 && <div className="item" style={{marginTop:8, maxHeight:280, overflowY:'auto'}}>
          <div style={{display:'flex',justifyContent:'space-between',alignItems:'center'}}><strong style={{display:'flex',alignItems:'center',gap:6}}><Ico name="pin" size={14}/> Haltes dichtbij</strong><button type="button" onClick={()=>setNearbyResults([])} style={{fontSize:11}}>Sluit</button></div>
          <div className="muted" style={{fontSize:11,marginTop:4}}>Tik op een lijn om die bus live te volgen (menus sluiten).</div>
          {nearbyResults.map((r:any, idx:number) => (
            <div key={r.stop?.stopId||idx} style={{marginTop:8, paddingTop:6, borderTop:'1px solid var(--line-soft, rgba(255,255,255,.08))'}}>
              <div><strong style={{display:'inline-flex',alignItems:'center',gap:4}}>{idx===0 && <Ico name="pin" size={13}/>}{r.stop?.name}</strong> <span className="muted">{r.stop?.place||''}</span></div>
              {(r.deps||[]).length === 0 ? <div className="muted">{t('noDep')}</div> : (r.deps||[]).slice(0,5).map((d:any,i:number)=>{
                const min = minutesUntil(String(d.time||''), clock)
                const label = depLabel(String(d.time||''), clock)
                return <div key={i} style={{display:'flex',gap:6,alignItems:'center',padding:'4px 0',borderTop:i?'1px solid var(--line-soft, rgba(255,255,255,.06))':'none',color:i===0?'var(--accent-ink, #1de9b6)':i>=(r.deps.length-2)?'var(--danger, #ff8a80)':'var(--text-2, #d7e3ef)'}}>
                  <strong style={{minWidth:42}}>{label}</strong>{min!=null && min>0 && min<60 && <span className="muted" style={{fontSize:10,minWidth:34}}>{d.time}</span>}
                  <button type="button" className="badge badgeBtn" onClick={()=>followLineLive(String(d.line||''))} title={`Volg lijn ${d.line||'?'} live`} aria-label={`Volg lijn ${d.line||'?'} live`}>{d.line||'?'}</button>
                  <span style={{flex:1, minWidth:0, overflow:'hidden', textOverflow:'ellipsis', whiteSpace:'nowrap'}}>{d.destination||''}</span>
                  <button type="button" onClick={()=>{setBusAlarm({line:String(d.line||'?'),dest:String(d.destination||''),time:String(d.time||''),stop:String(r.stop?.name||'')}); setAlarmRinging(false); setStatus(`Alarm gezet: lijn ${d.line} ${d.time}`)}} title="Alarm instellen" aria-label={`Alarm instellen voor lijn ${d.line} om ${d.time}`} style={{fontSize:11,padding:'1px 6px'}}><Ico name="bell" size={12}/></button>
                </div>
              })}
            </div>
          ))}
        </div>}
        {selectedStop && nearbyResults.length === 0 && <div className="item" style={{marginTop:8}}>
          <div style={{display:'flex',justifyContent:'space-between',gap:8,alignItems:'center'}}>
            <div><strong style={{display:'inline-flex',alignItems:'center',gap:6}}><Ico name="pin" size={14}/> {selectedStop.name}</strong> <span className="muted">{selectedStop.place||''}</span></div>
            <div style={{display:'flex',gap:6}}>
              <button type="button" onClick={()=>setStopBoardOpen(v=>!v)} style={{fontSize:11}}>Bord</button>
              <button type="button" onClick={()=>{ const name=String(selectedStop.name||'').trim(); if(!name) return; setFavStops(f=>f.includes(name)?f.filter(x=>x!==name):[name,...f].slice(0,20)); }} style={{fontSize:11}}>★</button>
              <button type="button" onClick={()=>copyText(`${location.origin}${location.pathname}?stop=${encodeURIComponent(selectedStop.name||'')}`, 'Halte gekopieerd')} style={{fontSize:11}}>Deel</button>
            </div>
          </div>
          <div className="muted" style={{marginTop:4,fontSize:11}}>Tik op een lijn om live te volgen • <span style={{color:'var(--accent-ink, #1de9b6)'}}>eerstvolgend</span></div>
          {stopDepartures.length === 0 ? <div className="muted">{t('noDep')}</div> : stopDepartures.slice(0,8).map((d:any,i:number)=>{
            const min = minutesUntil(String(d.time||''), clock)
            const label = depLabel(String(d.time||''), clock)
            return <div key={i} style={{display:'flex',gap:6,alignItems:'center',padding:'4px 0',borderTop:i? '1px solid var(--line-soft, rgba(255,255,255,.06))':'none',color: i===0 ? 'var(--accent-ink, #1de9b6)' : i>=stopDepartures.length-2 ? 'var(--danger, #ff8a80)' : 'var(--text-2, #d7e3ef)'}}>
              <strong style={{minWidth:42}}>{label}</strong>{min!=null && min>0 && min<60 && <span className="muted" style={{fontSize:10,minWidth:34}}>{d.time}</span>}
              <button type="button" className="badge badgeBtn" onClick={()=>followLineLive(String(d.line||''))} title={`Volg lijn ${d.line||'?'} live`} aria-label={`Volg lijn ${d.line||'?'} live`}>{d.line||'?'}</button>
              <span style={{flex:1,minWidth:0,overflow:'hidden',textOverflow:'ellipsis',whiteSpace:'nowrap'}}>{d.destination||''}</span>
              <button type="button" onClick={()=>{setBusAlarm({line:String(d.line||'?'),dest:String(d.destination||''),time:String(d.time||''),stop:String(selectedStop?.name||'')}); setAlarmRinging(false); setStatus(`Alarm gezet: lijn ${d.line} ${d.time}`)}} title="Alarm instellen" style={{fontSize:11,padding:'1px 6px'}}><Ico name="bell" size={12}/></button>
            </div>
          })}
        </div>}
      </>}
      {panelSize>=3 && <>
        <div className="list" style={{marginTop:8}} aria-label="Voertuigenlijst">
          {filtered.slice(0,40).map(v => <button type="button" key={v.id} className="item itemButton" onClick={()=>{ setSelected(v); setFollowId(v.id) }} aria-pressed={selected?.id===v.id} style={{background:selected?.id===v.id?'var(--row-active-fill, rgba(29,233,182,.12))':'transparent'}}>
            <span className="badge">{v.lineNumber||'?'}</span>{v.operator} <span className="muted">{v.positionType||''} {v.bearing!=null?`${Math.round(v.bearing)}°`:''}</span>
          </button>)}
          {filtered.length === 0 && <div className="muted" style={{padding:'8px 0'}}>{t('noDep')}</div>}
        </div>
        <div className="muted" style={{marginTop:8}}><a href="https://github.com/Deus73/DDA-Live-Transit/blob/master/PRIVACY_POLICY.md" target="_blank" rel="noreferrer" style={{color:'var(--muted, #9fb3c8)'}}>{t('privacy')}</a></div>
      </>}
    </aside>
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

function minutesUntil(hhmm: string, now: Date): number | null {
  const m = (hhmm||'').match(/(\d{1,2}):(\d{2})/)
  if (!m) return null
  const dep = new Date(now)
  dep.setHours(parseInt(m[1],10), parseInt(m[2],10), 0, 0)
  let diff = Math.round((dep.getTime() - now.getTime())/60000)
  if (diff < -720) diff += 1440 // next day
  return diff
}
function depLabel(hhmm: string, now: Date): string {
  const min = minutesUntil(hhmm, now)
  if (min == null) return hhmm || '--:--'
  if (min <= 0) return 'nu'
  if (min < 60) return `${min} min`
  return hhmm
}
