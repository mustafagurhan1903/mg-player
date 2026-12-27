'use strict';
/* Telefon ve tablet arayüzü: alt sekmeler, parmakla kaydırılan listeler. */

const SIMGE = {
  ev: 'M3 11l9-8l9 8v10h-6v-6H9v6H3z', tv: 'M3 7h18v13H3zM8 2l4 5l4-5', film: 'M3 5h18v14H3zM8 5v14M16 5v14M3 12h5M16 12h5',
  dizi: 'M7 3h14v11H7zM3 8v11h14', ara: 'M10.5 4a6.5 6.5 0 1 0 0 13a6.5 6.5 0 0 0 0-13zM15.5 15.5L21 21',
  yildiz: 'M12 3l2.8 5.800l6.2.9l-4.5 4.4l1 6.3L12 17.4l-5.500 3l1-6.3L3 9.7l6.200-.9z',
  oynat: 'M7 4.500l12 7.500l-12 7.500z', bilgi: 'M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zM12 11v5M12 8v.01', tik: 'M5 12.500l4.500 4.500L19 7.500',
  fragman: 'M3 6h18v12H3zM10 9.500l5 2.500l-5 2.500z',
  ayar: 'M4 7h10M18 7h2M4 17h2M10 17h10M16 5v4M8 15v4', geri: 'M15 5l-7 7l7 7', nokta: 'M12 5v.01M12 12v.01M12 19v.01'
};
function simge(ad) {
  const n = 'http://www.w3.org/2000/svg', s = document.createElementNS(n, 'svg'), p = document.createElementNS(n, 'path');
  s.setAttribute('viewBox', '0 0 24 24'); p.setAttribute('d', SIMGE[ad]); s.appendChild(p); return s;
}
function dugme(sinif, yazi, is) { const b = el(sinif, yazi, 'button'); b.onclick = is; return b; }
function ikon(ad, etiket, is, sinif) { const b = dugme('ikon' + (sinif ? ' ' + sinif : ''), undefined, is); b.setAttribute('aria-label', etiket); b.appendChild(simge(ad)); return b; }
function yildiz(it, sonra) {
  const b = ikon('yildiz', 'Favori', () => { favDegistir(it); boya(); if (sonra) sonra(); }, 'yildiz');
  const boya = () => b.classList.toggle('dolu', favMi(it));
  boya(); return b;
}


/* Uzun listeleri kaydırdıkça ekler */
function parcaParca(ekran, kap, liste, yap, adet) {
  let i = 0;
  const son = el(''); son.style.height = '1px';
  const g = new IntersectionObserver(x => { if (x.some(e => e.isIntersecting)) ekle(); }, { root: ekran, rootMargin: '900px' });
  function ekle() {
    const f = document.createDocumentFragment(), b = Math.min(liste.length, i + adet);
    for (; i < b; i++) f.appendChild(yap(liste[i]));
    kap.appendChild(f);
    g.unobserve(son);
    if (i < liste.length) g.observe(son); // Hâlâ görünüyorsa yeniden tetiklenir
  }
  kap.parentNode.insertBefore(son, kap.nextSibling);
  ekle();
  return () => { g.disconnect(); if (son.parentNode) son.parentNode.removeChild(son); };
}

function ac(it, liste) {
  if (it.p) devamEt(it.p);
  else if (it.t === 'l') kanalOynat(it, liste);
  else katmanAc(new Detay(it));
}
function kart(it, genis) {
  const k = dugme('kart' + (genis ? ' w' : '') + (it.t === 'l' ? ' l' : ''), undefined, () => ac(it)), p = it.p;
  if (!genis) k.appendChild(el('ph', it.n));
  resim(k, (genis && it.bd) || it.img);
  if (genis) {
    const c = el('cap'); c.appendChild(el('cut', it.n));
    if (p) c.appendChild(el('dim cut', p.type === 's' ? bolumAdi(p) + (p.pos ? ' · ' + kalanMetni(p) : ' · Sıradaki bölüm') : kalanMetni(p)));
    k.appendChild(c);
  }
  if (p && p.dur) k.appendChild(cubuk(yuzde(p)));
  if (it.r >= 1 && !genis) k.appendChild(el('puan', it.r.toFixed(1)));
  if (p) {
    const n = el('nokta'); n.appendChild(simge('nokta')); n.setAttribute('aria-label', 'Seçenekler');
    n.onclick = e => { e.stopPropagation(); secenekler(it); };
    k.appendChild(n);
  }
  return k;
}
const ayrinti = it => katmanAc(new Detay(it.p ? { t: it.t, id: it.id, n: it.n, img: it.img, bd: it.bd, ext: it.p.ext } : it));
function secenekler(it) {
  const p = it.p;
  sor(it.n, [
    ['Ayrıntıları aç', () => ayrinti(it)],
    ['Bu listeden kaldır', () => { Native.remove(p.type === 's' ? 'p:s:' + p.seriesId : 'p:m:' + p.id); kayitYukle(); tazele(); }],
    ['Vazgeç', () => {}]
  ]);
}
function arkaResim(e, u) { e.style.backgroundImage = u ? 'url("' + encodeURI(decodeSafe(u)).replace(/"/g, '%22') + '")' : ''; }
/* Yüklenirken gösterilen boş kutular */
function iskelet(kap, kanal) {
  for (let i = 0; i < (kanal ? 9 : 3); i++) {
    const s = el('iskelet' + (kanal ? ' k' : ''));
    if (!kanal) { s.appendChild(el('ib')); const y = el('kay'); for (let j = 0; j < 4; j++) y.appendChild(el('ik')); s.appendChild(y); }
    kap.appendChild(s);
  }
}
/* Ana sayfanın büyük afişi: yarım kalan son içerik, yoksa en yeni film */
function afis(it) {
  const p = it.p, a = el('afis'), r = el('afisresim'), i = el('afisic');
  arkaResim(r, it.bd || it.img); a.appendChild(r); a.appendChild(i);
  i.appendChild(el('afisust', p ? (p.pos ? 'Kaldığın yer' : 'Sıradaki bölüm') : 'Yeni eklendi'));
  i.appendChild(el('', it.n, 'h2'));
  const alt = el('dim cut', p ? (p.type === 's' ? bolumAdi(p) + (p.pos ? ' · ' : '') : '') + (p.pos ? kalanMetni(p) : '') : '');
  i.appendChild(alt);
  if (p && p.dur) i.appendChild(cubuk(yuzde(p)));
  const d = el('afisd'), o = dugme('btn ana', undefined, () => p ? devamEt(p) : filmOynat(it, 0));
  o.appendChild(simge('oynat')); o.appendChild(el('', p && p.pos ? 'Devam et' : 'Oynat', 'span'));
  const b = dugme('btn', undefined, () => ayrinti(it)); b.appendChild(simge('bilgi')); b.appendChild(el('', 'Ayrıntılar', 'span'));
  d.appendChild(o); d.appendChild(b);
  if (p) d.appendChild(ikon('nokta', 'Seçenekler', () => secenekler(it)));
  i.appendChild(d);
  if (it.t === 'm') filmBilgisi(it.id).then(x => {
    if (x.bd && !it.bd) arkaResim(r, x.bd);
    if (!p && !a.tmdb) alt.textContent = [x.y, it.r ? 'Puan ' + it.r.toFixed(1) : '', x.tur].filter(Boolean).join(' · ');
  }).catch(() => {});
  tmdbBilgisi(it).then(x => {
    if (!x) return;
    a.tmdb = true;
    arkaResim(r, x.poster || x.bd || it.bd || it.img);
    if (!p) alt.textContent = [x.y, x.r ? 'Puan ' + x.r.toFixed(1) : '', x.tur].filter(Boolean).join(' · ');
  }).catch(() => {});
  return a;
}
/* Satır ekrana yaklaşınca doldurulur */
let gozcu = null;
function satir(kap, s) {
  const d = el('satir' + (s.genis ? ' genis' : ''));
  if (s.tumu) { const b = dugme('', undefined, s.tumu); b.appendChild(el('cut', s.ad, 'span')); b.appendChild(el('dim', 'Tümü (' + s.items.length + ')', 'span')); d.appendChild(b); }
  else d.appendChild(el('', s.ad, 'h2'));
  const y = el('kay'); d.appendChild(y); kap.appendChild(d);
  d.doldur = () => s.items.slice(0, 20).forEach(it => y.appendChild(kart(it, s.genis)));
  if (!gozcu) gozcu = new IntersectionObserver(l => l.forEach(e => { if (e.isIntersecting) { gozcu.unobserve(e.target); e.target.doldur(); } }), { rootMargin: '500px' });
  gozcu.observe(d);
}
function ustCubuk(baslik, geri) {
  const u = el('ust');
  if (geri) u.appendChild(ikon('geri', 'Geri', () => key('back')));
  const h = el('cut', baslik || '', 'h1');
  if (!baslik) { h.appendChild(el('', 'MG', 'b')); h.appendChild(document.createTextNode(' Player')); }
  u.appendChild(h);
  if (!geri) {
    u.appendChild(ikon('yildiz', 'Favoriler', () => katmanAc(new Favoriler())));
    u.appendChild(ikon('ayar', 'Ayarlar', () => katmanAc(new Ayarlar())));
  }
  return u;
}
const ALINAMADI = 'Liste alınamadı. İnternetini kontrol et.';
function hataKutusu(kap, tekrar) {
  const m = el('msg', ALINAMADI); const b = dugme('btn', 'Yeniden dene', tekrar); b.style.marginTop = '18px'; m.appendChild(b); kap.appendChild(m);
}

/* ---------- Ekranlar ---------- */
class AnaSayfa {
  ac(e) { this.e = e; e.classList.add('ana'); const u = ustCubuk(); e.appendChild(u); e.onscroll = () => u.classList.toggle('dolu', e.scrollTop > 40); this.g = el(''); e.appendChild(this.g); this.yeni = {}; this.yukle(); }
  yukle() {
    this.hata = 0; this.bekleyen = 2; this.ciz();
    ['m', 's'].forEach(t => yukle(t).then(d => { this.yeni[t] = d.liste.slice().sort((a, b) => b.a - a.a).slice(0, 20); }, () => { this.hata++; }).then(() => { this.bekleyen--; this.ciz(); }));
  }
  ciz() {
    const y = this.e.scrollTop; this.g.innerHTML = '';
    const devam = kayitGrubu('p:').map(p => ({ t: p.type, id: p.type === 's' ? p.seriesId : p.id, n: p.title, img: p.img, bd: p.bd, p }));
    const one = devam[0] || (this.yeni.m || [])[0];
    this.e.classList.toggle('afisli', !!one);
    if (one) this.g.appendChild(afis(one));
    const s = [
      { ad: 'Diğer yarım kalanlar', genis: true, items: devam.slice(1) },
      { ad: 'Yeni eklenen filmler', items: this.yeni.m || [] },
      { ad: 'Yeni eklenen diziler', items: this.yeni.s || [] },
      { ad: 'Son izlediğin kanallar', genis: true, items: kayitGrubu('r:').slice(0, 15).map(r => ({ t: 'l', id: r.id, n: r.title, img: r.img, cat: r.cat })) }
    ].filter(x => x.items.length);
    s.forEach(x => satir(this.g, x));
    if (this.hata) hataKutusu(this.g, () => this.yukle());
    else if (this.bekleyen) iskelet(this.g);
    else if (!s.length && !one) this.g.appendChild(el('msg', 'Bu hesapta film veya dizi yok. Kanallar Canlı TV sekmesinde.'));
    this.e.scrollTop = y;
  }
  donus() { this.ciz(); }
}
class Katalog {
  constructor(t) { this.t = t; }
  ac(e) { e.appendChild(ustCubuk(TUR[this.t].ad)); this.g = el(''); e.appendChild(this.g); this.yukle(); }
  yukle() {
    this.g.innerHTML = ''; iskelet(this.g);
    yukle(this.t).then(d => {
      this.g.innerHTML = '';
      if (!d.kats.length) this.g.appendChild(el('msg', 'Bu hesapta içerik yok.'));
      d.kats.forEach(k => satir(this.g, { ad: k.n, items: d.gruplar[k.id], tumu: () => katmanAc(new Izgara(k.n, d.gruplar[k.id])) }));
    }, () => { this.g.innerHTML = ''; hataKutusu(this.g, () => this.yukle()); });
  }
}
class Izgara {
  constructor(ad, liste) { this.ad = ad; this.liste = liste; }
  ac(e) { e.appendChild(ustCubuk(this.ad, true)); const g = el('izgara'); e.appendChild(g); this.dur = parcaParca(e, g, this.liste, it => kart(it), 45); }
  kapat() { this.dur(); }
}
function kanalSatiri(x, liste, sonra) {
  const r = el('kanal'), l = el('logo'); l.appendChild(el('harfler', x.n.replace(/^[^|:]{1,5}[|:]\s*/, '').slice(0, 2).toLocaleUpperCase('tr'))); resim(l, x.img);
  const a = dugme('ad', undefined, () => kanalOynat(x, liste)); a.appendChild(el('cut', x.n, 'span'));
  l.onclick = a.onclick;
  r.appendChild(l); r.appendChild(a); r.appendChild(yildiz(x, sonra)); return r;
}
class CanliTv {
  ac(e) { this.e = e; e.appendChild(ustCubuk('Canlı TV')); this.c = el('cipler'); this.g = el(''); e.appendChild(this.c); e.appendChild(this.g); this.yukle(); }
  yukle() {
    this.g.innerHTML = ''; iskelet(this.g, true);
    yukle('l').then(d => { this.d = d; this.sec = d.kats.length ? d.kats[0].id : ''; this.ciz(); }, () => { this.g.innerHTML = ''; hataKutusu(this.g, () => this.yukle()); });
  }
  ciz() {
    const kats = (kayitGrubu('f:l:').length ? [{ id: '*', n: '★ Favoriler' }] : []).concat(this.d.kats);
    const x = this.c.scrollLeft; this.c.innerHTML = '';
    if (!kats.some(k => k.id === this.sec)) this.sec = kats.length ? kats[0].id : '';
    kats.forEach(k => this.c.appendChild(dugme('cip' + (k.id === this.sec ? ' cur' : ''), k.n, () => { this.sec = k.id; this.ciz(); this.e.scrollTop = 0; })));
    this.c.scrollLeft = x;
    if (this.dur) this.dur();
    this.g.innerHTML = '';
    const l = this.sec === '*' ? kayitGrubu('f:l:') : this.d.gruplar[this.sec] || [];
    if (!l.length) this.g.appendChild(el('msg', 'Bu hesapta kanal yok.'));
    const kap = el(''); this.g.appendChild(kap);
    this.dur = parcaParca(this.e, kap, l, k => kanalSatiri(k, l), 40);
  }
  goster() { if (this.d) { const y = this.e.scrollTop; if (this.sec === '*' || !!kayitGrubu('f:l:').length !== (this.c.firstChild && this.c.firstChild.textContent === '★ Favoriler')) { this.ciz(); this.e.scrollTop = y; } } }
}
class Arama {
  ac(e) {
    const k = el('aramakutu'), i = this.i = el('', undefined, 'input');
    i.type = 'search'; i.placeholder = 'Film, dizi veya kanal ara'; i.setAttribute('autocomplete', 'off');
    k.appendChild(i); e.appendChild(k); this.g = el(''); e.appendChild(this.g);
    i.oninput = () => { clearTimeout(this.z); this.z = setTimeout(() => this.ara(), 250); };
    i.onkeydown = x => { if (x.key === 'Enter') i.blur(); };
    this.ara();
  }
  goster() { if (!this.i.value) this.i.focus(); }
  async ara() {
    const q = this.i.value, no = this.no = (this.no || 0) + 1;
    if (sade(q).trim().length < 2) { this.g.innerHTML = ''; this.g.appendChild(el('msg', 'En az iki harf yaz.')); return; }
    if (!this.g.querySelector('.kart,.kanal')) { this.g.innerHTML = ''; this.g.appendChild(el('msg', 'Aranıyor…')); }
    const r = await ara(q);
    if (no !== this.no) return;
    this.g.innerHTML = '';
    if (r.hata === 3) return hataKutusu(this.g, () => this.ara());
    if (!r.son.length) this.g.appendChild(el('msg', 'Sonuç bulunamadı.'));
    [['m', 'Filmler'], ['s', 'Diziler']].forEach(x => {
      const l = r.son.filter(it => it.t === x[0]);
      if (l.length) satir(this.g, { ad: x[1], items: l, tumu: () => katmanAc(new Izgara(x[1] + ': ' + q, l)) });
    });
    const kn = r.son.filter(it => it.t === 'l');
    if (kn.length) { const s = el('satir'); s.appendChild(el('', 'Kanallar', 'h2')); kn.forEach(x => s.appendChild(kanalSatiri(x))); this.g.appendChild(s); }
  }
}
class Favoriler {
  ac(e) { this.e = e; e.appendChild(ustCubuk('Favoriler', true)); this.g = el(''); e.appendChild(this.g); this.ciz(); }
  ciz() {
    const f = kayitGrubu('f:'), y = this.e.scrollTop; this.g.innerHTML = '';
    if (!f.length) this.g.appendChild(el('msg', 'Henüz favorin yok. Film, dizi veya kanalın yanındaki yıldıza dokun, buraya eklensin.'));
    [['m', 'Filmler'], ['s', 'Diziler']].forEach(x => {
      const l = f.filter(i => i.t === x[0]);
      if (l.length) satir(this.g, { ad: x[1], items: l, tumu: () => katmanAc(new Izgara('Favori ' + x[1].toLocaleLowerCase('tr'), l)) });
    });
    const kn = f.filter(i => i.t === 'l');
    if (kn.length) { const s = el('satir'); s.appendChild(el('', 'Kanallar', 'h2')); kn.forEach(x => s.appendChild(kanalSatiri(x, kn, () => this.ciz()))); this.g.appendChild(s); }
    this.e.scrollTop = y;
  }
  donus() { this.ciz(); }
}
class Detay {
  constructor(it) { this.it = it; this.bilgi = {}; this.bolumler = []; }
  async ac(e) {
    this.e = e; this.ciz();
    try {
      if (this.it.t === 'm') this.bilgi = await filmBilgisi(this.it.id);
      else {
        const r = await diziBilgisi(this.it);
        this.bilgi = r.bilgi; this.bolumler = r.bolumler; if (!this.it.img) this.it.img = r.kapak;
        this.sezonaGit(); this.hazir = true;
      }
      if (this.bilgi.bd) this.it.bd = this.bilgi.bd;
    } catch (x) { this.hata = 'Ayrıntılar alınamadı.'; }
    this.ciz();
    try {
      const z = await tmdbBilgisi(this.it, this.bilgi.tmdb);
      if (!z) return;
      this.z = z;
      if (z.bd) this.it.bd = z.bd;
      this.ciz();
      this.sezonZengin();
      const l = await listendekiBenzerler(this.it, z.benzer);
      if (l.length) { this.benzer = l; this.ciz(); }
    } catch (x) { /* TMDB'ye ulaşılamazsa sağlayıcının bilgisi kalır */ }
  }
  async sezonZengin() {
    if (!this.z || !this.bolumler.length) return;
    const s = this.sezon, m = await tmdbSezon(this.z.no, s);
    let degisti = false;
    this.bolumler.forEach(b => {
      const x = b.season === s && !b.z && m[b.ep];
      if (!x) return;
      b.z = true; degisti = true;
      if (x.img) b.img = x.img;
      if (x.n) b.n = x.n;
      if (x.plot) b.plot = x.plot;
      if (!b.dk) b.dk = x.dk;
    });
    if (degisti) this.ciz();
  }
  ilerleme() { return kayit[(this.it.t === 'm' ? 'p:m:' : 'p:s:') + this.it.id]; }
  sezonaGit() {
    const p = this.ilerleme(), b = (p && this.bolumler.find(x => x.id === p.id)) || this.bolumler[0];
    this.sezon = b ? b.season : 1;
  }
  ciz() {
    const it = this.it, z = this.z || {}, e = this.e, y = e.scrollTop, p = this.ilerleme(), b = Object.assign({}, this.bilgi);
    ['plot', 'bd', 'tur', 'y'].forEach(k => { if (z[k]) b[k] = z[k]; });
    if (!b.dk) b.dk = z.dk;
    const puan = z.r || it.r;
    const eskiKay = this.cip ? this.cip.scrollLeft : 0;
    e.innerHTML = '';
    const kp = el('kapak'), u = b.bd || it.bd || it.img;
    arkaResim(kp, u);
    const g1 = ikon('geri', 'Geri', () => key('back')); g1.style.left = '8px';
    const g2 = yildiz(it); g2.style.right = '8px';
    kp.appendChild(g1); kp.appendChild(g2); e.appendChild(kp);
    const g = el('govde'); e.appendChild(g);
    g.appendChild(el('', it.n, 'h1'));
    g.appendChild(el('meta', [b.y || it.y, puan ? 'Puan ' + puan.toFixed(1) : '', b.dk && it.t === 'm' ? b.dk + ' dk' : '', b.tur].filter(Boolean).join(' · ')));
    const ana = (ad, is, yz) => { const d = dugme('btn ana', undefined, is); d.appendChild(simge('oynat')); d.appendChild(el('', ad, 'span')); if (yz) d.appendChild(cubuk(yz)); g.appendChild(d); };
    if (it.t === 'm') {
      if (p) { ana('Devam et · ' + kalanMetni(p), () => filmOynat(it, p.pos), yuzde(p)); g.appendChild(dugme('btn', 'Baştan başlat', () => filmOynat(it, 0))); }
      else ana('Oynat', () => filmOynat(it, 0));
    } else if (this.bolumler.length) {
      const i = p ? this.bolumler.findIndex(x => x.id === p.id) : -1;
      if (i >= 0) ana((p.pos ? 'Devam et · ' : 'Sıradaki bölüm · ') + bolumAdi(p), () => bolumOynat(it, this.bolumler, i, p.pos), yuzde(p));
      else ana('İlk bölümü oynat', () => bolumOynat(it, this.bolumler, 0, 0));
    }
    if (z.fragman) { const f = dugme('btn ikili', undefined, () => Native.openUrl('https://www.youtube.com/watch?v=' + z.fragman)); f.appendChild(simge('fragman')); f.appendChild(el('', 'Fragmanı izle', 'span')); g.appendChild(f); }
    if (this.hata) g.appendChild(el('err', this.hata));
    const pl = b.plot || it.plot; if (pl) g.appendChild(el('', pl, 'p'));
    if (z.oyuncu && z.oyuncu.length) {
      g.appendChild(el('baslik', 'Oyuncular', 'h2'));
      const k = el('kay tasan');
      z.oyuncu.forEach(o => { const c = el('oyuncu'), r = el('oresim'); r.appendChild(el('', o.n.slice(0, 1))); resim(r, o.img); c.appendChild(r); c.appendChild(el('cut', o.n)); c.appendChild(el('dim cut', o.rol)); k.appendChild(c); });
      g.appendChild(k);
    } else if (b.cast) g.appendChild(el('cast', 'Oyuncular: ' + b.cast, 'p'));
    if (it.t === 's' && !this.hata) {
      if (!this.hazir) g.appendChild(el('msg', 'Bölümler yükleniyor…'));
      else if (!this.bolumler.length) g.appendChild(el('msg', 'Bu dizide henüz bölüm yok.'));
      else this.bolumlerCiz(g);
    }
    if (this.benzer) { g.appendChild(el('baslik', 'Buna benzer', 'h2')); const k = el('kay tasan'); this.benzer.forEach(x => k.appendChild(kart(x))); g.appendChild(k); }
    if (this.cip) this.cip.scrollLeft = eskiKay;
    e.scrollTop = y;
  }
  bolumlerCiz(g) {
    const c = this.cip = el('cipler sezon');
    this.bolumler.map(x => x.season).filter((s, i, a) => a.indexOf(s) === i).forEach(s => c.appendChild(dugme('cip' + (s === this.sezon ? ' cur' : ''), 'Sezon ' + s, () => { this.sezon = s; this.ciz(); this.sezonZengin(); })));
    g.appendChild(c);
    const liste = this.bolumler.filter(x => x.season === this.sezon), son = this.ilerleme(), izl = liste.filter(x => bolumDurumu(x).bitti).length;
    const oz = el('ozet'); oz.appendChild(el('', sezonOzeti(liste), 'span')); if (izl) oz.appendChild(cubuk(100 * izl / liste.length)); g.appendChild(oz);
    liste.forEach(x => {
      const p = kayit['e:' + x.id], d = bolumDurumu(x), burada = son && son.id === x.id;
      const k = dugme('bolum' + (d.bitti ? ' bitti' : '') + (burada ? ' burada' : ''), undefined, () => bolumOynat(this.it, this.bolumler, this.bolumler.indexOf(x), p && !p.done ? p.pos : 0));
      const r = el('bresim'); r.appendChild(el('bno', String(x.ep))); resim(r, x.img);
      if (d.bitti) { const t = el('btik'); t.appendChild(simge('tik')); r.appendChild(t); }
      if (d.yuz) r.appendChild(cubuk(d.yuz));
      const y = el('byazi');
      if (burada) y.appendChild(el('etiket', son.pos ? 'Kaldığın bölüm' : 'Sıradaki bölüm'));
      y.appendChild(el('bad', bolumBasligi(x))); y.appendChild(el(d.yuz && !d.bitti ? 'izl' : 'dim', d.metin));
      k.appendChild(r); k.appendChild(y);
      if (burada && x.plot) k.appendChild(el('bplot', x.plot));
      g.appendChild(k);
    });
  }
  donus() { if (this.bolumler.length) this.sezonaGit(); this.ciz(); }
}
class Ayarlar {
  ac(e) {
    e.appendChild(ustCubuk('Ayarlar', true));
    const g = el('govde'), b = el('meta', 'Hesap bilgisi alınıyor…'); g.appendChild(b); e.appendChild(g);
    const o = JSON.parse(Native.getTiming() || 'null');
    if (o) {
      const sn = x => (x / 1000).toFixed(1).replace('.', ',') + ' sn', k = el('hiz');
      k.appendChild(el('', 'Son videonun açılışı: ' + sn(o.toplam), 'b'));
      k.appendChild(el('dim', 'Sunucunun yanıt vermesi: ' + sn(o.yanit)));
      k.appendChild(el('dim', 'Yükleme ve ilk görüntü: ' + sn(Math.max(0, o.toplam - o.yanit))));
      k.appendChild(el('dim', 'Açılıştaki indirme hızı: ' + o.mbps.toFixed(1).replace('.', ',') + ' Mbps'));
      g.appendChild(k);
    }
    api({}).then(r => {
      const u = (r && r.user_info) || {}, t = num(u.exp_date);
      b.textContent = 'Abonelik bitişi: ' + (t ? new Date(t * 1000).toLocaleDateString('tr-TR') : 'belirtilmemiş') + (u.max_connections ? ' · Aynı anda izleme hakkı: ' + str(u.max_connections) : '');
    }).catch(() => { b.textContent = 'Hesap bilgisi alınamadı.'; });
    SERVIS.forEach(s => { const d = dugme('servis', undefined, () => katmanAc(new Servis(s))); d.appendChild(el('', s.ad, 'b')); this.durumlar = (this.durumlar || []).concat([[s, d.appendChild(el('dim'))]]); g.appendChild(d); });
    const ek = dugme('servis', undefined, () => katmanAc(new Eklentiler())); ek.appendChild(el('', 'Altyazı eklentileri', 'b')); this.ekSayi = ek.appendChild(el('dim')); g.appendChild(ek);
    this.donus();
    [
      ['Listeleri yenile', () => { Native.clearCache(); Object.keys(havuz).forEach(k => delete havuz[k]); basla(); toast('Listeler yeniden indiriliyor'); }],
      ['İzleme geçmişini sil', () => sor('Kaldığın yerler, izlenen bölümler ve son kanallar silinsin mi?', [['Vazgeç', () => {}], ['Sil', () => { Native.clearHistory(); kayitYukle(); tazele(); toast('İzleme geçmişi silindi'); }]])],
      ['TV görünümüne geç', () => sor('Bu görünüm kumanda içindir. Geri dönmek için TV görünümündeki Ayarlar\'ı kullanırsın.', [['Vazgeç', () => {}], ['Geç', () => Native.setTv(true)]])],
      ['Hesaptan çık', () => sor('Hesaptan çıkılsın mı? Bu hesabın favorileri ve kaldığın yerler cihazda kalır.', [['Vazgeç', () => {}], ['Çık', () => { Native.logout(); location.reload(); }]])]
    ].forEach(x => g.appendChild(dugme('btn', x[0], x[1])));
    g.appendChild(el('dim kucuk', 'Film ve dizi bilgileri TMDB\'den gelir. Bu uygulama TMDB API\'sini kullanır, ancak TMDB tarafından onaylanmış veya sertifikalandırılmış değildir. Altyazılar eklediğin eklentilerden gelir.'));
  }
  donus() { (this.durumlar || []).forEach(x => { x[1].textContent = Native.hasKey(x[0].id) ? '✓ Açık' : 'Kapalı, anahtar girilmedi'; }); if (this.ekSayi) this.ekSayi.textContent = JSON.parse(Native.getAddons()).map(x => x.ad).join(', ') || 'Eklenti yok'; }
}
const SERVIS = [
  { id: 'tmdb', ad: 'Türkçe film bilgileri (TMDB)', adres: 'https://www.themoviedb.org/settings/api',
    yarar: 'Türkçe özet, büyük afişler, oyuncular, fragman ve listendeki benzer yapımlar.',
    adim: ['Aşağıdaki düğmeyle TMDB\'yi aç, ücretsiz üye ol ve giriş yap.', 'API sayfasında kişisel kullanım için anahtar iste.', 'Verilen "API Key" metnini kopyalayıp buraya yapıştır.'] }
];
class Servis {
  constructor(s) { this.s = s; }
  ac(e) {
    const s = this.s; e.appendChild(ustCubuk(s.ad, true));
    const g = el('govde'); e.appendChild(g);
    g.appendChild(el('', s.yarar, 'p'));
    const ol = el('adimlar', undefined, 'ol'); s.adim.forEach(a => ol.appendChild(el('', a, 'li'))); g.appendChild(ol);
    g.appendChild(dugme('btn', 'Siteyi aç', () => Native.openUrl(s.adres)));
    const i = el('', undefined, 'input'); i.type = 'text'; i.placeholder = Native.hasKey(s.id) ? 'Kayıtlı. Değiştirmek için yenisini yapıştır' : 'API anahtarını yapıştır';
    ['autocapitalize', 'autocorrect', 'autocomplete'].forEach(x => i.setAttribute(x, 'off')); i.spellcheck = false; i.setAttribute('aria-label', 'API anahtarı');
    g.appendChild(i);
    const h = el('err'), b = dugme('btn ana', 'Kaydet', () => {
      if (!i.value.trim()) { h.textContent = 'Önce anahtarı yapıştır.'; return; }
      h.textContent = ''; b.disabled = true; b.textContent = 'Deneniyor…'; Native.saveKey(s.id, i.value.trim());
    });
    b.style.marginTop = '12px'; g.appendChild(b); g.appendChild(h);
    if (Native.hasKey(s.id)) g.appendChild(dugme('btn', 'Anahtarı sil', () => { Native.deleteKey(s.id); toast('Anahtar silindi'); key('back'); }));
    window.anahtarSonucu = x => {
      b.disabled = false; b.textContent = 'Kaydet';
      if (x) { h.textContent = x; return; }
      Object.keys(tmdbHavuzu).forEach(k => delete tmdbHavuzu[k]);
      toast('Anahtar çalışıyor, kaydedildi'); if (yigin.length && yigin[yigin.length - 1].v === this) key('back');
    };
  }
  kapat() { window.anahtarSonucu = null; }
}
class Giris {
  ac(e) {
    const g = el('giris', undefined, 'form'); e.appendChild(g);
    const l = el('logo'); l.appendChild(el('', 'MG', 'b')); l.appendChild(document.createTextNode(' Player')); g.appendChild(l);
    g.appendChild(el('dim', 'Xtream hesabınla giriş yap'));
    const alan = (ad, tip, ornek) => {
      const a = el('', ad, 'label'), i = el('', undefined, 'input'); i.type = tip; i.placeholder = ornek || ''; a.htmlFor = i.id = 'g' + g.children.length;
      ['autocapitalize', 'autocorrect', 'autocomplete'].forEach(x => i.setAttribute(x, 'off')); i.spellcheck = false;
      g.appendChild(a); return i;
    };
    this.s = alan('Sunucu adresi', 'text', 'http://sunucu:port'); this.s.inputMode = 'url'; g.appendChild(this.s);
    this.k = alan('Kullanıcı adı', 'text'); g.appendChild(this.k);
    this.p = alan('Şifre', 'password');
    const w = el('sifre'); w.appendChild(this.p);
    const go = dugme('', 'Göster', () => { const a = this.p.type === 'password'; this.p.type = a ? 'text' : 'password'; go.textContent = a ? 'Gizle' : 'Göster'; }); go.type = 'button';
    w.appendChild(go); g.appendChild(w);
    this.b = el('btn ana', 'Giriş yap', 'button'); g.appendChild(this.b);
    this.h = el('err'); g.appendChild(this.h);
    g.onsubmit = x => {
      x.preventDefault();
      if (this.b.disabled) return;
      if (!this.s.value.trim() || !this.k.value.trim() || !this.p.value) { this.h.textContent = 'Üç alanı da doldur.'; return; }
      this.h.textContent = ''; this.b.disabled = true; this.b.textContent = 'Bağlanıyor…';
      Native.login(this.s.value.trim(), this.k.value.trim(), this.p.value);
    };
  }
  sonuc(h) { this.b.disabled = false; this.b.textContent = 'Giriş yap'; if (h) this.h.textContent = h; else { document.activeElement.blur(); kayitYukle(); basla(); } }
}

class Eklentiler {
  ac(e) { this.e = e; this.ciz(); }
  ciz() {
    const e = this.e; e.innerHTML = ''; e.appendChild(ustCubuk('Altyazı eklentileri', true));
    const g = el('govde'); e.appendChild(g);
    g.appendChild(el('', 'Videoda Türkçe altyazı yoksa oynatıcıdaki Ses ve altyazı bölümünden bu eklentilerde arayabilirsin.', 'p'));
    const l = el('eklentiler'); g.appendChild(l);
    JSON.parse(Native.getAddons()).forEach((x, i) => {
      const r = el('eklenti'), y = el('byazi'); y.appendChild(el('bad', x.ad)); y.appendChild(el('dim cut', x.sunucu)); r.appendChild(y);
      r.appendChild(dugme('sil', 'Kaldır', () => sor(x.ad + ' kaldırılsın mı?', [['Vazgeç', () => {}], ['Kaldır', () => { Native.removeAddon(i); this.ciz(); }]])));
      l.appendChild(r);
    });
    g.appendChild(el('baslik', 'Stremio altyazı eklentisi ekle', 'h2'));
    const i = el('', undefined, 'input'); i.type = 'text'; i.inputMode = 'url'; i.placeholder = 'https://…/manifest.json'; i.setAttribute('aria-label', 'Eklenti bağlantısı');
    ['autocapitalize', 'autocorrect', 'autocomplete'].forEach(x => i.setAttribute(x, 'off')); i.spellcheck = false; g.appendChild(i);
    const h = el('err'), b = dugme('btn ana', 'Ekle', () => {
      if (!i.value.trim()) { h.textContent = 'Önce eklenti bağlantısını yapıştır.'; return; }
      h.textContent = ''; b.disabled = true; b.textContent = 'Kontrol ediliyor…'; Native.addAddon(i.value.trim());
    });
    b.style.marginTop = '12px'; g.appendChild(b); g.appendChild(h);
    g.appendChild(el('dim kucuk', 'Eklentilerin yalnızca altyazıları kullanılır.'));
    window.anahtarSonucu = x => { b.disabled = false; b.textContent = 'Ekle'; if (x) { h.textContent = x; return; } toast('Eklenti eklendi'); this.ciz(); };
  }
  kapat() { window.anahtarSonucu = null; }
}

/* ---------- Soru penceresi ---------- */
let soruAcik = false;
function sor(baslik, sec) {
  const m = $('modal'), b = el('box'); m.innerHTML = ''; soruAcik = true;
  b.appendChild(el('', baslik, 'h2'));
  sec.forEach(s => b.appendChild(dugme('btn', s[0], () => { soruKapat(); s[1](); })));
  b.onclick = e => e.stopPropagation(); m.onclick = soruKapat;
  m.appendChild(b); m.className = 'show';
}
function soruKapat() { soruAcik = false; $('modal').className = ''; }

/* ---------- Gezinme ---------- */
const SEKME = [['ev', 'Ana sayfa', () => new AnaSayfa()], ['tv', 'Canlı TV', () => new CanliTv()], ['film', 'Filmler', () => new Katalog('m')], ['dizi', 'Diziler', () => new Katalog('s')], ['ara', 'Ara', () => new Arama()]];
let sekmeler = [], secili = 0, yigin = [], giris = null;
function sekme(i) {
  if (i === secili && sekmeler[i]) sekmeler[i].e.scrollTop = 0;
  secili = i;
  if (!sekmeler[i]) { const v = SEKME[i][2](), e = el('ekran'); $('sayfa').appendChild(e); sekmeler[i] = { v, e }; v.ac(e); }
  sekmeler.forEach((s, j) => s && s.e.classList.toggle('gizli', j !== i));
  [].forEach.call($('alt').children, (b, j) => b.classList.toggle('cur', j === i));
  if (sekmeler[i].v.goster) sekmeler[i].v.goster();
}
function katmanAc(v) {
  if (document.activeElement) document.activeElement.blur();
  const e = el('ekran'); $('katman').appendChild(e); yigin.push({ v, e }); v.ac(e);
}
function katmanKapat() { const u = yigin.pop(); if (u.v.kapat) u.v.kapat(); $('katman').removeChild(u.e); }
/* Kayıtlar değişince görünen ekranları günceller */
function tazele() { sekmeler.concat(yigin).forEach(s => { if (s && s.v.donus) s.v.donus(); }); if (sekmeler[1]) sekmeler[1].v.goster(); }
function basla() {
  giris = null;
  while (yigin.length) katmanKapat();
  sekmeler = []; $('sayfa').innerHTML = ''; $('alt').innerHTML = ''; $('alt').style.display = '';
  SEKME.forEach((s, i) => { const b = dugme('', undefined, () => sekme(i)); const h = el('hap'); h.appendChild(simge(s[0])); b.appendChild(h); b.appendChild(el('', s[1], 'span')); $('alt').appendChild(b); });
  sekme(0);
}

/* MainActivity'nin çağırdığı işlevler */
window.key = k => {
  if (k !== 'back') return;
  if (soruAcik) return soruKapat();
  if (giris) return Native.exit();
  if (yigin.length) { katmanKapat(); const u = yigin.length ? yigin[yigin.length - 1] : sekmeler[secili]; if (u.v.donus) u.v.donus(); else if (u.v.goster && secili !== 4) u.v.goster(); return; }
  if (secili) return sekme(0);
  Native.exit();
};
window.harf = () => {};
window.girisSonucu = h => { if (giris) giris.sonuc(h); };
window.oynaticidanDonus = () => { if (giris) return; kayitYukle(); tazele(); };

if (Native.hasAccount()) { kayitYukle(); basla(); }
else { $('alt').style.display = 'none'; giris = new Giris(); const e = el('ekran'); $('sayfa').appendChild(e); giris.ac(e); }
