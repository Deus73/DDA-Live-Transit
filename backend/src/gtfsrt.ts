/** Minimal GTFS-Realtime protobuf wire parser for DDA Live Transit backend. */
export interface Vehicle {
  id: string; operator: string; lineNumber?: string; tripId?: string; routeId?: string;
  latitude: number; longitude: number; bearing?: number; speedKmh?: number;
  nextStop?: string; lastUpdateEpochSeconds?: number; positionType: 'LIVE_GPS'|'ESTIMATED'|'STALE';
}
export interface Alert { id: string; source: string; title: string; description?: string; routeId?: string; stopId?: string; }

class R {
  private p = 0;
  constructor(private b: Uint8Array) {}
  eof() { return this.p >= this.b.length; }
  readVarint(): number { let r = 0; let s = 0; while (!this.eof()) { const v = this.b[this.p++]; r += (v & 0x7f) * Math.pow(2, s); if ((v & 0x80) === 0) return r; s += 7; if (s > 49) break; } return r; }
  readTag(): number { if (this.eof()) return 0; return this.readVarint(); }
  readBytes(): Uint8Array { const len = this.readVarint(); const s = this.b.slice(this.p, this.p + len); this.p += len; return s; }
  readString(): string { return new TextDecoder().decode(this.readBytes()); }
  readFloat(): number { const v = new DataView(this.b.buffer, this.b.byteOffset + this.p, 4); this.p += 4; return v.getFloat32(0, true); }
  skip(wire: number) { if (wire===0) this.readVarint(); else if (wire===1) this.p+=8; else if (wire===2) { const l=this.readVarint(); this.p+=l; } else if (wire===5) this.p+=4; else this.p=this.b.length; }
}

function parseTranslatedString(bytes: Uint8Array): string | undefined {
  const r = new R(bytes);
  while (!r.eof()) { const t=r.readTag(); if(!t) break; const f=t>>>3,w=t&7; if (f===1){ const tr=new R(r.readBytes()); while(!tr.eof()){ const tt=tr.readTag(); if(!tt) break; if((tt>>>3)===1) return tr.readString(); tr.skip(tt&7); } } else r.skip(w); }
  return undefined;
}

export function parseVehiclePositions(buf: Uint8Array, source: string): Vehicle[] {
  const r = new R(buf); const out: Vehicle[] = [];
  while (!r.eof()) { const t=r.readTag(); if(!t) break; const f=t>>>3,w=t&7; if (f===2) { const v=parseEntity(r.readBytes(), source); if (v) out.push(v); } else r.skip(w); }
  return out;
}

function parseEntity(bytes: Uint8Array, source: string): Vehicle | null {
  const r = new R(bytes); let entityId: string|undefined; let v: Vehicle|null=null;
  while (!r.eof()) { const t=r.readTag(); if(!t) break; const f=t>>>3,w=t&7; if(f===1) entityId=r.readString(); else if(f===4) v=parseVP(r.readBytes(),source,entityId); else r.skip(w); }
  return v;
}

function parseVP(bytes: Uint8Array, source: string, entityId?: string): Vehicle | null {
  const r = new R(bytes);
  let tripId, routeId: string|undefined; let lat, lon: number|undefined; let bearing, speedMps: number|undefined; let timestamp: number|undefined; let stopId, vehicleId: string|undefined;
  while (!r.eof()) {
    const t=r.readTag(); if(!t) break; const f=t>>>3,w=t&7;
    if (f===1) { const tr=new R(r.readBytes()); while(!tr.eof()){ const tt=tr.readTag(); if(!tt) break; const tf=tt>>>3,tw=tt&7; if(tf===1) tripId=tr.readString(); else if(tf===5) routeId=tr.readString(); else tr.skip(tw); } }
    else if (f===2) { const p=new R(r.readBytes()); while(!p.eof()){ const pt=p.readTag(); if(!pt) break; const pf=pt>>>3,pw=pt&7; if(pf===1) lat=p.readFloat(); else if(pf===2) lon=p.readFloat(); else if(pf===3) bearing=p.readFloat(); else if(pf===5) speedMps=p.readFloat(); else p.skip(pw); } }
    else if (f===5) timestamp=r.readVarint();
    else if (f===7) stopId=r.readString();
    else if (f===8) { const vd=new R(r.readBytes()); while(!vd.eof()){ const vt=vd.readTag(); if(!vt) break; const vf=vt>>>3,vw=vt&7; if(vf===1) vehicleId=vd.readString(); else vd.skip(vw); } }
    else r.skip(w);
  }
  if (lat==null || lon==null) return null;
  if (lat===0 && lon===0) return null;
  const id = vehicleId || entityId; if (!id) return null;
  const now = Math.floor(Date.now()/1000);
  const age = timestamp ? now - timestamp : undefined;
  const positionType = age != null && age > 300 ? 'STALE' : 'LIVE_GPS';
  return { id:`${source}:${id}`, operator: source, lineNumber: routeId?.split(':').pop() || routeId, tripId, routeId, latitude: lat, longitude: lon, bearing, speedKmh: speedMps!=null ? speedMps*3.6 : undefined, nextStop: stopId, lastUpdateEpochSeconds: timestamp, positionType };
}

export function parseAlerts(buf: Uint8Array, source: string): Alert[] {
  const r=new R(buf); const out: Alert[]=[];
  while(!r.eof()){ const t=r.readTag(); if(!t) break; const f=t>>>3,w=t&7; if(f===2){ const a=parseAlertEntity(r.readBytes(),source); if(a) out.push(a);} else r.skip(w); }
  return out;
}

function parseAlertEntity(bytes: Uint8Array, source: string): Alert | null {
  const r=new R(bytes); let id:string|undefined; let header:string|undefined; let desc:string|undefined; let routeId:string|undefined; let stopId:string|undefined;
  while(!r.eof()){ const t=r.readTag(); if(!t) break; const f=t>>>3,w=t&7;
    if(f===1) id=r.readString();
    else if(f===5){ const a=new R(r.readBytes()); while(!a.eof()){ const at=a.readTag(); if(!at) break; const af=at>>>3,aw=at&7;
      if(af===5){ const ie=new R(a.readBytes()); while(!ie.eof()){ const it=ie.readTag(); if(!it) break; const iif=it>>>3,iw=it&7; if(iif===4) routeId=ie.readString(); else if(iif===5) stopId=ie.readString(); else ie.skip(iw); } }
      else if(af===10) header=parseTranslatedString(a.readBytes())||header;
      else if(af===11) desc=parseTranslatedString(a.readBytes())||desc;
      else a.skip(aw);
    } }
    else r.skip(w);
  }
  if(!id) return null;
  return { id:`${source}:${id}`, source, title: header || 'Alert', description: desc, routeId, stopId };
}
