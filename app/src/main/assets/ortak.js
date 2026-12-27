'use strict';
/* MG Player: telefon ve TV arayüzlerinin ortak kısmı (veri, kayıt, oynatma).
   Eski WebView sürümleri için bilerek sade JavaScript (ES2017) kullanıldı. */

const $ = id => document.getElementById(id);
const rem = v => v + 'rem';
const str = v => (v === null || v === undefined) ? '' : String(v).trim();
const num = v => { const n = parseFloat(v); return isFinite(n) ? n : 0; };

function el(cls, text, tag) {
  const e = document.createElement(tag || 'div');
  if (cls) e.className = cls;
  if (text !== undefined) e.textContent = text;
  return e;
}
/* ---------- Kayıtlar (cihazda tutulur) ---------- */
let kayit = {};
function kayitYukle() { try { kayit = JSON.parse(Native.getStore()) || {}; } catch (e) { kayit = {}; } }
function kayitGrubu(on) {
  return Object.keys(kayit).filter(k => k.indexOf(on) === 0).map(k => kayit[k])
    .sort((a, b) => (b.ts || 0) - (a.ts || 0));
}
const favMi = it => !!kayit['f:' + it.t + ':' + it.id];
function favDegistir(it) {
  const k = 'f:' + it.t + ':' + it.id;
  if (favMi(it)) { Native.remove(k); toast('Favorilerden çıkarıldı'); }
  else {
    Native.put(k, JSON.stringify({ t: it.t, id: it.id, n: it.n, img: it.img, cat: it.cat, ext: it.ext, r: it.r, y: it.y, ts: Date.now() }));
    toast('Favorilere eklendi');
  }
  kayitYukle();
}

/* ---------- Sunucu verisi ---------- */
async function api(params) {
  const q = Object.keys(params).map(k => k + '=' + encodeURIComponent(params[k])).join('&');
  const r = await fetch('/api?' + q);
  if (!r.ok) throw new Error('Sunucuya ulaşılamadı');
  return r.json();
}
const dizi = v => Array.isArray(v) ? v : (v && typeof v === 'object' ? Object.keys(v).map(k => v[k]) : []);
const ilkResim = v => Array.isArray(v) ? str(v[0]) : str(v);

const TUR = {
  l: { liste: 'get_live_streams', kat: 'get_live_categories', ad: 'Canlı TV' },
  m: { liste: 'get_vod_streams', kat: 'get_vod_categories', ad: 'Filmler' },
  s: { liste: 'get_series', kat: 'get_series_categories', ad: 'Diziler' }
};
function oge(t, x) {
  const ad = str(x.name || x.title) || 'Adsız';
  if (t === 'l') return { t, id: str(x.stream_id), n: ad, img: str(x.stream_icon), cat: str(x.category_id) };
  if (t === 'm') return { t, id: str(x.stream_id), n: ad, img: str(x.stream_icon), cat: str(x.category_id), ext: str(x.container_extension) || 'mp4', r: num(x.rating), a: num(x.added), y: str(x.year) };
  return { t, id: str(x.series_id), n: ad, img: str(x.cover), cat: str(x.category_id), r: num(x.rating), a: num(x.last_modified), y: str(x.releaseDate || x.release_date).slice(0, 4), plot: str(x.plot), bd: ilkResim(x.backdrop_path) };
}
const havuz = {};
function yukle(t) {
  if (!havuz[t]) {
    havuz[t] = Promise.all([api({ action: TUR[t].kat }), api({ action: TUR[t].liste })]).then(r => {
      const liste = dizi(r[1]).map(x => oge(t, x)).filter(x => x.id);
      const gruplar = {};
      liste.forEach(x => { (gruplar[x.cat] = gruplar[x.cat] || []).push(x); });
      const kats = dizi(r[0]).map(k => ({ id: str(k.category_id), n: str(k.category_name) || 'Diğer' })).filter(k => gruplar[k.id]);
      const bilinen = {};
      kats.forEach(k => { bilinen[k.id] = 1; });
      const kalan = [].concat.apply([], Object.keys(gruplar).filter(k => !bilinen[k]).map(k => gruplar[k]));
      if (kalan.length) { gruplar['?'] = kalan; kats.push({ id: '?', n: 'Diğer' }); }
      return { liste, gruplar, kats };
    });
    havuz[t].catch(() => { delete havuz[t]; });
  }
  return havuz[t];
}
const bilgiHavuzu = {};
function filmBilgisi(id) {
  if (!bilgiHavuzu[id]) {
    bilgiHavuzu[id] = api({ action: 'get_vod_info', vod_id: id }).then(r => {
      const i = (r && r.info && !Array.isArray(r.info)) ? r.info : {};
      return { plot: str(i.plot || i.description), bd: ilkResim(i.backdrop_path), tur: str(i.genre), y: str(i.releasedate || i.release_date).slice(0, 4), cast: str(i.cast || i.actors), dk: Math.round(num(i.duration_secs) / 60), tmdb: str(i.tmdb_id) };
    });
    bilgiHavuzu[id].catch(() => { delete bilgiHavuzu[id]; });
  }
  return bilgiHavuzu[id];
}
function b64(s) { try { return decodeURIComponent(escape(atob(s))); } catch (e) { return str(s); } }
async function yayinAkisi(id) {
  const r = await api({ action: 'get_short_epg', stream_id: id, limit: 4 });
  const simdi = Date.now() / 1000;
  return dizi(r && r.epg_listings).map(e => ({ n: b64(e.title), a: num(e.start_timestamp), b: num(e.stop_timestamp) })).filter(e => e.b > simdi);
}
const saat = t => { const d = new Date(t * 1000); return ('0' + d.getHours()).slice(-2) + ':' + ('0' + d.getMinutes()).slice(-2); };
const kalanDk = p => Math.max(1, Math.round((p.dur - p.pos) / 60000));
const yuzde = p => p && p.dur ? Math.min(100, 100 * p.pos / p.dur) : 0;
const bolumAdi = e => 'S' + e.season + ' B' + e.ep;

/* ---------- Ekran yardımcıları ---------- */
let toastZ;
function toast(m) { const t = $('toast'); t.textContent = m; t.className = 'show'; clearTimeout(toastZ); toastZ = setTimeout(() => { t.className = ''; }, 2200); }

let bgUrl = '', bgZ;
function arkaplan(url) {
  if (url === bgUrl) return;
  bgUrl = url;
  const b = $('bgimg');
  b.className = '';
  clearTimeout(bgZ);
  if (!url) return;
  const im = new Image();
  im.onload = () => { if (bgUrl === url) bgZ = setTimeout(() => { b.style.backgroundImage = 'url("' + encodeURI(decodeSafe(url)).replace(/"/g, '%22') + '")'; b.className = 'show'; }, 120); };
  im.src = url;
}
function decodeSafe(u) { try { return decodeURI(u); } catch (e) { return u; } }
function resim(kap, url) {
  if (!url) return;
  const i = el('', undefined, 'img');
  i.onerror = () => { if (i.parentNode) i.parentNode.removeChild(i); };
  i.src = url;
  kap.appendChild(i);
}
function cubuk(y) { const b = el('bar'), i = el('', undefined, 'i'); i.style.width = y + '%'; b.appendChild(i); return b; }

/* "TR | Film Adı (2023) [4K]" gibi adlardan arama için sade ad ve yıl çıkarır */
function temizAd(n) {
  let s = n.replace(/[\[({]([^\])}]*)[\])}]/g, (t, ic) => /^\s*(19|20)\d\d\s*$/.test(ic) ? ' ' + ic.trim() + ' ' : ' ');
  s = s.replace(/^\s*(?:[A-ZÇĞİÖŞÜ0-9+]{2,5}\s*[|:]|[A-Z]{2}\s+-)\s*/, '');
  let yil = '';
  s = s.replace(/[\s.\-]+((?:19|20)\d\d)\s*$/, (t, y) => { if (+y > new Date().getFullYear() + 1) return t; yil = y; return ''; });
  s = s.replace(/(^|\s)(4k|uhd|fhd|hdr|hd|1080p|720p|2160p|web-?dl|bluray|dublaj|altyaz[ıi]l[ıi]|dual|tr dublaj|türkçe dublaj)(?=\s|$)/gi, ' ');
  if (!yil) s = s.replace(/[\s.\-]+((?:19|20)\d\d)\s*$/, (t, y) => { if (+y > new Date().getFullYear() + 1) return t; yil = y; return ''; });
  s = s.replace(/[\s|\-:]+$/, '').replace(/\s+/g, ' ').trim();
  return { ad: s || n, yil };
}
const tmdbKaydi = (t, id) => kayit['t:' + t + ':' + id] || {};
const tmdbNo = (t, id) => tmdbKaydi(t, id).id || '';

/* ---------- Oynatma ---------- */
async function kanalOynat(it, liste) {
  if (!liste) {
    try { const d = await yukle('l'); liste = d.gruplar[it.cat]; } catch (e) { /* tek kanal oynar */ }
  }
  let i = liste ? liste.findIndex(x => x.id === it.id) : -1;
  if (i < 0) { liste = [it]; i = 0; }
  Native.play(JSON.stringify({ type: 'l', index: i, start: 0, items: liste.map(x => ({ id: x.id, title: x.n, img: x.img, cat: x.cat })) }));
}
function filmOynat(it, bas) {
  Native.play(JSON.stringify({ type: 'm', index: 0, start: bas || 0, items: [{ id: it.id, title: it.n, img: it.img, bd: it.bd || '', ext: it.ext || 'mp4', ara: temizAd(it.n).ad, yil: temizAd(it.n).yil || it.y || '', imdb: tmdbKaydi('m', it.id).imdb || '' }] }));
}
function bolumOynat(d, bolumler, i, bas) {
  const ara = temizAd(d.n).ad, imdb = tmdbKaydi('s', d.id).imdb || '';
  Native.play(JSON.stringify({
    type: 's', index: i, start: bas || 0,
    items: bolumler.map(e => ({ id: e.id, ext: e.ext, title: d.n, epTitle: e.n, season: e.season, ep: e.ep, seriesId: d.id, img: d.img, bd: d.bd || '', ara, imdb }))
  }));
}
function bolumleriAl(r) {
  const cikti = [], ham = (r && r.episodes) || {};
  Object.keys(ham).forEach(s => dizi(ham[s]).forEach((e, i) => {
    const bilgi = (e.info && !Array.isArray(e.info)) ? e.info : {};
    cikti.push({ id: str(e.id), n: str(e.title), ext: str(e.container_extension) || 'mp4', season: num(e.season) || num(s) || 1, ep: num(e.episode_num) || i + 1, dk: Math.round(num(bilgi.duration_secs) / 60), plot: str(bilgi.plot), img: str(bilgi.movie_image) });
  }));
  return cikti.filter(e => e.id).sort((a, b) => a.season - b.season || a.ep - b.ep);
}
/* "Kaldığın yerden devam et" kartına basınca doğrudan oynatır */
async function devamEt(p) {
  if (p.type === 'm') return filmOynat({ id: p.id, n: p.title, img: p.img, bd: p.bd, ext: p.ext }, p.pos);
  toast('Bölüm açılıyor');
  try {
    const b = bolumleriAl(await api({ action: 'get_series_info', series_id: p.seriesId }));
    const i = b.findIndex(e => e.id === p.id);
    if (i < 0) throw new Error();
    bolumOynat({ id: p.seriesId, n: p.title, img: p.img, bd: p.bd }, b, i, p.pos);
  } catch (e) {
    bolumOynat({ id: p.seriesId, n: p.title, img: p.img, bd: p.bd }, [{ id: p.id, ext: p.ext, n: p.epTitle, season: p.season, ep: p.ep }], 0, p.pos);
  }
}

const kalanMetni = p => p.dur ? kalanDk(p) + ' dk kaldı' : 'Devam et';

/* Türkçe karakter farkını yok sayan arama metni */
const HARF = { 'ı': 'i', 'ğ': 'g', 'ü': 'u', 'ş': 's', 'ö': 'o', 'ç': 'c', 'â': 'a', 'î': 'i', 'û': 'u' };
const sade = s => s.toLocaleLowerCase('tr').replace(/[ığüşöçâîû]/g, c => HARF[c]).replace(/\u0307/g, '');

async function ara(q) {
  const kelime = sade(q).split(' ').filter(Boolean);
  let hata = 0;
  const l = await Promise.all(['m', 's', 'l'].map(t => yukle(t).then(d => d.liste, () => { hata++; return []; })));
  const bul = [].concat.apply([], l.map(x => {
    const c = [];
    for (let i = 0; i < x.length && c.length < 60; i++) {
      const a = x[i].ara || (x[i].ara = sade(x[i].n));
      if (kelime.every(w => a.indexOf(w) >= 0)) c.push(x[i]);
    }
    return c;
  }));
  return { hata, son: bul.map((x, i) => [x.ara.indexOf(kelime[0]) === 0 ? 0 : 1, i, x]).sort((a, b) => a[0] - b[0] || a[1] - b[1]).map(x => x[2]) };
}
async function diziBilgisi(it) {
  const r = await api({ action: 'get_series_info', series_id: it.id }), i = (r && r.info && !Array.isArray(r.info)) ? r.info : {};
  return { kapak: str(i.cover), bolumler: bolumleriAl(r), bilgi: { plot: str(i.plot), bd: ilkResim(i.backdrop_path), tur: str(i.genre), cast: str(i.cast), tmdb: str(i.tmdb || i.tmdb_id), y: str(i.releaseDate || i.release_date).slice(0, 4) } };
}
/* Bir bölümün ne kadarı izlendi */
function bolumDurumu(b) {
  const p = kayit['e:' + b.id];
  if (!p) return { yuz: 0, metin: b.dk ? b.dk + ' dk' : 'İzlenmedi' };
  if (p.done) return { bitti: true, yuz: 100, metin: 'İzlendi' + (b.dk ? ' · ' + b.dk + ' dk' : '') };
  const sure = p.dur || b.dk * 60000, dk = Math.max(1, Math.floor(p.pos / 60000));
  if (!sure) return { yuz: 0, metin: dk + ' dk izledin' };
  const yuz = Math.max(1, Math.min(99, Math.round(100 * p.pos / sure)));
  return { yuz, metin: dk + ' / ' + Math.round(sure / 60000) + ' dk izledin · %' + yuz };
}
function sezonOzeti(l) {
  const k = l.filter(b => bolumDurumu(b).bitti).length;
  return k === l.length ? 'Bu sezonun hepsini izledin' : k ? l.length + ' bölümden ' + k + ' tanesini izledin' : l.length + ' bölüm';
}
function bolumBasligi(b) {
  const m = b.n.match(/S\d+\s*E\d+\s*[-–:]?\s*(.*)$/i);
  return b.ep + '. ' + ((m ? m[1] : b.n) || 'Bölüm ' + b.ep);
}
