'use strict';
/* TV arayüzü. Tüm tuşlar MainActivity'den key(...) ile gelir. */

function olcekle() { document.documentElement.style.fontSize = (window.innerWidth / 192) + 'px'; }
window.addEventListener('resize', olcekle);
olcekle();

/* Yalnızca görünen öğeleri çizen liste: binlerce film olsa da kutu yorulmaz */
class Pencere {
  constructor(kap, adim, eksen, once, sonra, yap) {
    this.kap = el('abs slide'); kap.appendChild(this.kap);
    this.adim = adim; this.x = eksen === 'x'; this.once = once; this.sonra = sonra; this.yap = yap; this.n = {};
  }
  sifirla() { this.kap.innerHTML = ''; this.n = {}; }
  ciz(adet, i, kayma) {
    const a = Math.max(0, i - this.once), b = Math.min(adet - 1, i + this.sonra);
    Object.keys(this.n).forEach(k => { if (+k < a || +k > b) { this.kap.removeChild(this.n[k]); delete this.n[k]; } });
    for (let j = a; j <= b; j++) if (!this.n[j]) {
      const e = this.yap(j);
      e.style[this.x ? 'left' : 'top'] = rem(j * this.adim);
      this.n[j] = e; this.kap.appendChild(e);
    }
    const t = -Math.max(0, i - (kayma || 0)) * this.adim;
    this.kap.style.transform = this.x ? 'translate3d(' + rem(t) + ',0,0)' : 'translate3d(0,' + rem(t) + ',0)';
  }
  isaretle(i, sinif) { Object.keys(this.n).forEach(k => { this.n[k].classList.toggle(sinif, +k === i); }); }
}

/* ---------- Afiş satırları (Ana sayfa, Filmler, Diziler, Favoriler) ---------- */
class Satirlar {
  constructor(kaynak) { this.kaynak = kaynak; this.r = 0; this.f = {}; this.satirlar = []; }
  ac(kap) {
    this.kap = kap;
    this.hero = el('hero'); this.alan = el('rows'); this.mesaj = el('msg dim', 'Yükleniyor…');
    this.ic = el('abs slide'); this.ic.style.right = 0; this.alan.appendChild(this.ic);
    kap.appendChild(this.hero); kap.appendChild(this.alan); kap.appendChild(this.mesaj);
    this.yenile();
  }
  async yenile() {
    const no = this.no = (this.no || 0) + 1;
    const ver = (s, bitti) => {
      if (no !== this.no || this.kapandi) return;
      const eski = this.satirlar[this.r];
      this.satirlar = s.filter(x => x.items.length);
      const yer = eski ? this.satirlar.findIndex(x => x.ad === eski.ad) : 0;
      this.r = yer >= 0 ? yer : Math.min(this.r, Math.max(0, this.satirlar.length - 1));
      this.mesaj.textContent = this.satirlar.length ? '' : (bitti ? this.bosMesaj || 'Burada henüz bir şey yok.' : 'Yükleniyor…');
      this.cizHepsi();
    };
    try { await this.kaynak(ver); }
    catch (e) { if (no === this.no && !this.satirlar.length) this.mesaj.textContent = 'Liste alınamadı. İnternetini kontrol et, sonra Ayarlar\'dan listeleri yenile.'; }
  }
  cizHepsi() { this.ic.innerHTML = ''; this.dom = {}; this.ciz(); }
  yuk(s) { return s.genis ? 29 : 40.5; }
  ciz() {
    let y = 0;
    const ust = this.satirlar.map(s => { const t = y; y += this.yuk(s); return t; });
    Object.keys(this.dom).forEach(k => { if (+k < this.r - 1 || +k > this.r + 2) { this.ic.removeChild(this.dom[k].kap); delete this.dom[k]; } });
    for (let i = Math.max(0, this.r - 1); i <= Math.min(this.satirlar.length - 1, this.r + 2); i++) {
      const s = this.satirlar[i], ad = s.ad;
      this.f[ad] = Math.min(this.f[ad] || 0, s.items.length - 1);
      if (!this.dom[i]) {
        const kap = el('row'); kap.style.top = rem(ust[i]); kap.appendChild(el('cut', ad, 'h2'));
        const w = new Pencere(kap, s.genis ? 38.4 : 23.2, 'x', 2, s.genis ? 6 : 9, j => this.kart(s, j));
        this.ic.appendChild(kap); this.dom[i] = { kap, w };
      }
      this.dom[i].w.ciz(s.items.length, this.f[ad], 0);
      this.dom[i].w.isaretle(i === this.r && this.odak ? this.f[ad] : -1, 'on');
    }
    this.ic.style.transform = 'translate3d(0,' + rem(-(ust[this.r] || 0)) + ',0)';
    this.tanit();
  }
  kart(s, j) {
    const it = s.items[j], p = it.p;
    const k = el('card ' + (s.genis ? 'w' : 'p') + (it.t === 'l' ? ' l' : ''));
    if (!s.genis) k.appendChild(el('ph', it.n));
    resim(k, (s.genis && it.bd) || it.img);
    if (s.genis) {
      const c = el('cap'); c.appendChild(el('cut', it.n));
      if (p) c.appendChild(el('dim cut', p.type === 's' ? bolumAdi(p) + (p.pos ? ' · ' + kalanMetni(p) : ' · Sıradaki bölüm') : kalanMetni(p)));
      k.appendChild(c);
    }
    if (p && p.dur) k.appendChild(cubuk(yuzde(p)));
    k.onclick = () => { this.r = this.satirlar.indexOf(s); this.f[s.ad] = j; odakla('view'); this.sec(it); };
    return k;
  }
  secili() { const s = this.satirlar[this.r]; return s && s.items[this.f[s.ad] || 0]; }
  tanit() {
    const it = this.secili();
    clearTimeout(this.z);
    if (!it) { this.hero.innerHTML = ''; arkaplan(''); return; }
    const yaz = b => {
      this.hero.innerHTML = '';
      this.hero.appendChild(el('', it.n, 'h1'));
      const m = [];
      if (it.p) m.push((it.p.type === 's' ? bolumAdi(it.p) + ' · ' : '') + (it.p.pos ? kalanMetni(it.p) : 'Sıradaki bölüm'));
      else if (it.t === 'l') m.push('Canlı yayın');
      const yil = it.y || b.y; if (yil) m.push(yil);
      if (it.r) m.push('Puan ' + it.r.toFixed(1));
      if (b.tur) m.push(b.tur);
      this.hero.appendChild(el('meta cut', m.join('  ·  ')));
      const pl = b.plot || it.plot; if (pl) this.hero.appendChild(el('plot', pl));
      arkaplan(b.bd || it.bd || '');
    };
    yaz({});
    if (it.t === 'm') this.z = setTimeout(() => {
      filmBilgisi(it.id).then(b => { if (this.secili() === it && !this.kapandi) yaz(b); }).catch(() => {});
    }, 600);
  }
  sec(it) {
    if (it.p) devamEt(it.p);
    else if (it.t === 'l') kanalOynat(it);
    else git(new Detay(it));
  }
  tus(k) {
    const s = this.satirlar[this.r];
    if (!s) return false;
    const f = this.f[s.ad] || 0;
    if (k === 'left') { if (!f) return false; this.f[s.ad] = f - 1; }
    else if (k === 'right') { if (f < s.items.length - 1) this.f[s.ad] = f + 1; }
    else if (k === 'up') { if (this.r) this.r--; }
    else if (k === 'down') { if (this.r < this.satirlar.length - 1) this.r++; }
    else if (k === 'ok') { this.sec(s.items[f]); return true; }
    else if (k === 'long') { this.uzun(s.items[f]); return true; }
    else return false;
    this.ciz();
    return true;
  }
  uzun(it) {
    if (it.p) {
      sor(it.n, [
        ['Kaldığın yerden devam et', () => devamEt(it.p)],
        ['Bu listeden kaldır', () => { Native.remove(it.p.type === 's' ? 'p:s:' + it.p.seriesId : 'p:m:' + it.p.id); kayitYukle(); this.yenile(); }],
        ['Vazgeç', () => {}]
      ]);
    } else { favDegistir(it); if (this.canli) this.yenile(); }
  }
  odaklan(o) { this.odak = o; if (this.dom) this.ciz(); }
  donus() { if (this.canli) this.yenile(); else if (this.dom) this.ciz(); }
  kapat() { this.kapandi = true; clearTimeout(this.z); }
}

function anaSayfa() {
  const v = new Satirlar(async ver => {
    const devam = { ad: 'Kaldığın yerden devam et', genis: true, items: kayitGrubu('p:').map(p => ({ t: p.type, id: p.type === 's' ? p.seriesId : p.id, n: p.title, img: p.img, bd: p.bd, p })) };
    const son = { ad: 'Son izlediğin kanallar', genis: true, items: kayitGrubu('r:').slice(0, 15).map(r => ({ t: 'l', id: r.id, n: r.title, img: r.img, cat: r.cat })) };
    const yeni = {}, hazir = () => [devam, yeni.m, yeni.s, son].filter(Boolean);
    ver(hazir(), false);
    let hata = 0;
    await Promise.all(['m', 's'].map(t => yukle(t).then(d => {
      yeni[t] = { ad: t === 'm' ? 'Yeni eklenen filmler' : 'Yeni eklenen diziler', items: d.liste.slice().sort((a, b) => b.a - a.a).slice(0, 30) };
      ver(hazir(), false);
    }, () => { hata++; })));
    if (hata === 2 && !hazir().some(s => s.items.length)) throw new Error();
    ver(hazir(), true);
  });
  v.canli = true;
  return v;
}
const katalog = t => new Satirlar(async ver => { const d = await yukle(t); ver(d.kats.map(k => ({ ad: k.n, items: d.gruplar[k.id] })), true); });
function favoriler() {
  const v = new Satirlar(async ver => {
    const f = kayitGrubu('f:');
    ver([['m', 'Favori filmler'], ['s', 'Favori diziler'], ['l', 'Favori kanallar']].map(x => ({ ad: x[1], genis: x[0] === 'l', items: f.filter(i => i.t === x[0]) })), true);
  });
  v.canli = true;
  v.bosMesaj = 'Henüz favorin yok. Bir film, dizi veya kanalın üstünde OK tuşunu basılı tut, buraya eklensin.';
  return v;
}

/* ---------- Canlı TV ---------- */
class Canli {
  constructor() { this.sut = 0; this.c = 0; this.i = 0; }
  async ac(kap) {
    kap.appendChild(el('ttl', 'Canlı TV'));
    this.mesaj = el('msg dim', 'Yükleniyor…'); kap.appendChild(this.mesaj);
    const p1 = el('pane'), p2 = el('pane'); this.now = el('now');
    p1.style.left = rem(5); p1.style.width = rem(44); p2.style.left = rem(52); p2.style.width = rem(62);
    kap.appendChild(p1); kap.appendChild(p2); kap.appendChild(this.now);
    this.w1 = new Pencere(p1, 8.6, 'y', 14, 14, j => {
      const k = this.kats[j], e = el('li cut'); e.appendChild(el('no', String(k.items.length), 'span')); e.appendChild(document.createTextNode(k.n));
      e.onclick = () => { this.sut = 0; this.c = j; this.i = 0; this.w2.sifirla(); odakla('view'); }; return e;
    });
    this.w2 = new Pencere(p2, 8.6, 'y', 14, 14, j => {
      const x = this.kats[this.c].items[j], e = el('li ch cut'); resim(e, x.img); e.appendChild(document.createTextNode((favMi(x) ? '★ ' : '') + x.n));
      e.onclick = () => { this.sut = 1; this.i = j; odakla('view'); this.tus('ok'); }; return e;
    });
    this.w1.kap.style.right = this.w2.kap.style.right = 0;
    await this.doldur();
  }
  async doldur() {
    try {
      const d = await yukle('l');
      if (this.kapandi) return;
      const fav = kayitGrubu('f:l:');
      const eski = this.kats && this.kats[this.c];
      this.kats = (fav.length ? [{ n: 'Favori kanallar', items: fav }] : []).concat(d.kats.map(k => ({ n: k.n, items: d.gruplar[k.id] })));
      if (eski) this.c = Math.max(0, this.kats.findIndex(k => k.n === eski.n));
      this.mesaj.textContent = this.kats.length ? '' : 'Bu hesapta kanal yok.';
      this.w1.sifirla(); this.w2.sifirla(); this.ciz();
    } catch (e) { this.mesaj.textContent = 'Kanal listesi alınamadı. İnternetini kontrol et, sonra Ayarlar\'dan listeleri yenile.'; }
  }
  ciz() {
    if (!this.kats || !this.kats.length) return;
    const kn = this.kats[this.c].items;
    this.i = Math.min(this.i, kn.length - 1);
    this.w1.ciz(this.kats.length, this.c, 4); this.w2.ciz(kn.length, this.i, 4);
    this.w1.isaretle(this.c, 'sel'); this.w1.isaretle(this.odak && !this.sut ? this.c : -1, 'on');
    this.w2.isaretle(this.odak && this.sut ? this.i : -1, 'on');
    clearTimeout(this.z);
    const x = kn[this.i];
    this.now.innerHTML = '';
    if (!this.sut || !x) return;
    resim(this.now, x.img); this.now.appendChild(el('', x.n, 'h2'));
    this.z = setTimeout(() => yayinAkisi(x.id).then(l => {
      if (this.kapandi || !this.sut || this.kats[this.c].items[this.i] !== x) return;
      if (!l.length) { this.now.appendChild(el('dim', 'Yayın akışı bilgisi yok.', 'p')); return; }
      l.slice(0, 4).forEach((e, n) => {
        const simdi = !n && e.a <= Date.now() / 1000;
        this.now.appendChild(el(simdi ? '' : 'dim', saat(e.a) + '  ' + e.n, 'p'));
        if (simdi) { const b = el('pb'); b.appendChild(cubuk(100 * (Date.now() / 1000 - e.a) / (e.b - e.a))); this.now.appendChild(b); }
      });
    }).catch(() => {}), 450);
  }
  tus(k) {
    if (!this.kats || !this.kats.length) return false;
    const kn = this.kats[this.c].items;
    if (k === 'up' || k === 'down') {
      const d = k === 'up' ? -1 : 1;
      if (this.sut) this.i = Math.max(0, Math.min(kn.length - 1, this.i + d));
      else { const c = Math.max(0, Math.min(this.kats.length - 1, this.c + d)); if (c !== this.c) { this.c = c; this.i = 0; this.w2.sifirla(); } }
    }
    else if (k === 'right') this.sut = 1;
    else if (k === 'left' || (k === 'back' && this.sut)) { if (!this.sut) return false; this.sut = 0; }
    else if (k === 'ok') { if (this.sut) { kanalOynat(kn[this.i], kn); return true; } this.sut = 1; }
    else if (k === 'long') { if (this.sut) { favDegistir(kn[this.i]); this.doldur(); } return true; }
    else return false;
    this.ciz();
    return true;
  }
  odaklan(o) { this.odak = o; this.ciz(); }
  donus() { this.ciz(); }
  kapat() { this.kapandi = true; clearTimeout(this.z); }
}

/* ---------- Film / dizi sayfası ---------- */
class Detay {
  constructor(it) { this.it = it; this.tam = true; this.bolge = 'b'; this.b = 0; this.sz = 0; this.e = 0; this.bilgi = {}; this.bolumler = []; }
  async ac(kap) {
    this.kap = kap; this.det = el('det'); kap.appendChild(this.det);
    if (this.it.t === 's') {
      this.eps = el('eps'); const s = el('seas'), l = el('pane');
      l.style.left = l.style.right = 0; this.eps.appendChild(s); this.eps.appendChild(l); kap.appendChild(this.eps);
      this.ws = new Pencere(s, 18, 'x', 8, 8, j => { const e = el('sea', 'Sezon ' + this.sezonlar[j]); e.onclick = () => { this.bolge = 's'; this.sz = j; this.e = 0; this.we.sifirla(); this.ciz(); }; return e; });
      this.we = new Pencere(l, 12.6, 'y', 10, 10, j => this.bolumKarti(j)); this.we.kap.style.right = 0;
    }
    this.ciz();
    try {
      if (this.it.t === 'm') this.bilgi = await filmBilgisi(this.it.id);
      else {
        const r = await diziBilgisi(this.it);
        this.bilgi = r.bilgi; this.bolumler = r.bolumler;
        if (!this.it.img) this.it.img = r.kapak;
        this.sezonlar = this.bolumler.map(e => e.season).filter((s, n, a) => a.indexOf(s) === n);
        this.kaldiginaGit();
        this.hazir = true;
      }
      if (this.bilgi.bd) this.it.bd = this.bilgi.bd;
    } catch (e) { this.hata = 'Ayrıntılar alınamadı.'; }
    if (!this.kapandi) this.ciz();
  }
  ilerleme() { return kayit[this.it.t === 'm' ? 'p:m:' + this.it.id : 'p:s:' + this.it.id]; }
  sezon() { return this.bolumler.filter(e => e.season === this.sezonlar[this.sz]); }
  kaldiginaGit() {
    const p = this.ilerleme();
    if (!p || this.it.t !== 's') return;
    const b = this.bolumler.find(e => e.id === p.id);
    if (b) { this.sz = this.sezonlar.indexOf(b.season); this.e = this.sezon().indexOf(b); this.we.sifirla(); }
  }
  bolumKarti(j) {
    const b = this.sezon()[j], d = bolumDurumu(b), p = this.ilerleme(), k = el('ep');
    k.appendChild(el('cut', bolumBasligi(b)));
    k.appendChild(el('dim cut', (d.bitti ? '✓ ' : '') + d.metin + (p && p.id === b.id ? (p.pos ? ' · Kaldığın bölüm' : ' · Sıradaki bölüm') : '')));
    if (d.yuz) k.appendChild(cubuk(d.yuz));
    k.onclick = () => { this.bolge = 'e'; this.e = j; this.ciz(); this.tus('ok'); };
    return k;
  }
  dugmeler() {
    const p = this.ilerleme(), it = this.it, l = [];
    if (it.t === 'm') {
      if (p) { l.push(['Devam et  ·  ' + kalanMetni(p), () => filmOynat(it, p.pos), yuzde(p)]); l.push(['Baştan başlat', () => filmOynat(it, 0)]); }
      else l.push(['Oynat', () => filmOynat(it, 0)]);
    } else if (this.bolumler.length) {
      const i = p ? this.bolumler.findIndex(e => e.id === p.id) : -1;
      if (i >= 0) l.push([(p.pos ? 'Devam et  ·  ' : 'Sıradaki bölüm  ·  ') + bolumAdi(p), () => bolumOynat(it, this.bolumler, i, p.pos), yuzde(p)]);
      else l.push(['İlk bölümü oynat', () => bolumOynat(it, this.bolumler, 0, 0)]);
    }
    l.push([favMi(it) ? '★  Favorilerden çıkar' : '☆  Favorilere ekle', () => { favDegistir(it); this.ciz(); }]);
    return l;
  }
  ciz() {
    const it = this.it, b = this.bilgi, d = this.det;
    d.innerHTML = '';
    d.appendChild(el('', it.n, 'h1'));
    const m = [b.y || it.y, it.r ? 'Puan ' + it.r.toFixed(1) : '', b.dk ? b.dk + ' dk' : '', b.tur].filter(Boolean);
    d.appendChild(el('meta cut', m.join('  ·  ')));
    d.appendChild(el('plot', b.plot || it.plot || ''));
    if (b.cast) d.appendChild(el('cast dim', 'Oyuncular: ' + b.cast));
    if (this.hata) d.appendChild(el('err', this.hata));
    else if (it.t === 's' && !this.hazir) d.appendChild(el('dim', 'Bölümler yükleniyor…'));
    else if (it.t === 's' && !this.bolumler.length) d.appendChild(el('dim', 'Bu dizide henüz bölüm yok.'));
    const bt = el('btns'); this.dg = this.dugmeler(); this.b = Math.min(this.b, this.dg.length - 1);
    this.dg.forEach((x, j) => {
      const e = el('btn cut' + (this.bolge === 'b' && this.b === j ? ' on' : ''), x[0]);
      if (x[2]) e.appendChild(cubuk(x[2]));
      e.onclick = x[1]; bt.appendChild(e);
    });
    d.appendChild(bt);
    if (this.bolumler.length) {
      this.ws.ciz(this.sezonlar.length, this.sz, 3); this.ws.isaretle(this.sz, 'sel'); this.ws.isaretle(this.bolge === 's' ? this.sz : -1, 'on');
      this.we.ciz(this.sezon().length, this.e, 2); this.we.isaretle(this.bolge === 'e' ? this.e : -1, 'on');
    }
    arkaplan(b.bd || it.bd || '');
  }
  tus(k) {
    const sag = this.bolumler.length > 0;
    if (this.bolge === 'b') {
      if (k === 'up') this.b = Math.max(0, this.b - 1);
      else if (k === 'down') this.b = Math.min(this.dg.length - 1, this.b + 1);
      else if (k === 'right' && sag) this.bolge = 'e';
      else if (k === 'ok') { this.dg[this.b][1](); return true; }
      else if (k === 'back') return false;
    } else if (this.bolge === 's') {
      if (k === 'left' && this.sz) { this.sz--; this.e = 0; this.we.sifirla(); }
      else if (k === 'left' || k === 'back') this.bolge = 'b';
      else if (k === 'right' && this.sz < this.sezonlar.length - 1) { this.sz++; this.e = 0; this.we.sifirla(); }
      else if (k === 'down' || k === 'ok') this.bolge = 'e';
    } else {
      const s = this.sezon();
      if (k === 'up') { if (this.e) this.e--; else this.bolge = 's'; }
      else if (k === 'down') this.e = Math.min(s.length - 1, this.e + 1);
      else if (k === 'left' || k === 'back') this.bolge = 'b';
      else if (k === 'ok') {
        const b = s[this.e], p = kayit['e:' + b.id];
        bolumOynat(this.it, this.bolumler, this.bolumler.indexOf(b), p && !p.done ? p.pos : 0);
        return true;
      }
    }
    this.ciz();
    return true;
  }
  odaklan() {}
  donus() { if (this.we) this.we.sifirla(); if (this.bolumler.length) this.kaldiginaGit(); this.ciz(); }
  kapat() { this.kapandi = true; }
}

/* ---------- Ekran klavyesi ---------- */
class Klavye {
  constructor(kap, satirlar, gen, basildi) {
    this.s = satirlar; this.gen = gen; this.basildi = basildi; this.y = 0; this.x = 0;
    this.kap = el('keys'); kap.appendChild(this.kap);
  }
  ciz(odak) {
    this.kap.innerHTML = '';
    this.s.forEach((r, y) => {
      const w = (this.gen + 0.8) / r.length;
      r.forEach((t, x) => {
        const e = el('k' + (odak && y === this.y && x === this.x ? ' on' : ''), t.ad || (this.buyuk ? t.toUpperCase() : t));
        e.style.left = rem(x * w); e.style.top = rem(y * 7.4); e.style.width = rem(w - 0.8);
        e.onclick = () => { this.y = y; this.x = x; this.bas(); };
        this.kap.appendChild(e);
      });
    });
  }
  bas() { const t = this.s[this.y][this.x]; this.basildi(t.is || (this.buyuk ? t.toUpperCase() : t), !!t.is); }
  tus(k) {
    const r = this.s[this.y];
    if (k === 'left') { if (!this.x) return false; this.x--; }
    else if (k === 'right') { if (this.x === r.length - 1) return false; this.x++; }
    else if (k === 'up' || k === 'down') {
      const y = this.y + (k === 'up' ? -1 : 1);
      if (y < 0 || y >= this.s.length) return false;
      this.x = Math.min(this.s[y].length - 1, Math.floor((this.x + 0.5) * this.s[y].length / r.length)); this.y = y;
    }
    else if (k === 'ok') this.bas();
    else return false;
    return true;
  }
}

/* ---------- Arama ---------- */
class Arama {
  constructor() { this.q = ''; this.bolge = 'k'; this.i = 0; this.son = []; }
  ac(kap) {
    this.kutu = el('ttl cut'); this.kutu.style.right = rem(5); kap.appendChild(this.kutu);
    this.kl = new Klavye(kap, ['abcdef', 'ghijkl', 'mnopqr', 'stuvwx', 'yz0123', '456789'].map(r => r.split('')).concat([[{ ad: 'Boşluk', is: 'bosluk' }, { ad: 'Sil', is: 'sil' }]]), 44, (t, is) => {
      if (is) this.q = t === 'sil' ? this.q.slice(0, -1) : this.q + ' '; else this.q += t;
      this.ara();
    });
    this.kl.kap.style.left = rem(5); this.kl.kap.style.top = rem(16);
    this.bilgi = el('msg dim'); this.bilgi.style.left = rem(56); this.bilgi.style.top = rem(16); kap.appendChild(this.bilgi);
    const p = el('pane'); p.style.left = rem(54); p.style.right = 0; kap.appendChild(p);
    this.w = new Pencere(p, 35, 'y', 1, 2, j => {
      const r = el('row'); r.style.left = rem(2);
      this.son.slice(j * 5, j * 5 + 5).forEach((it, n) => {
        const c = el('card p'); c.style.left = rem(n * 23.2); c.style.top = rem(1.6); c.appendChild(el('ph', it.n)); resim(c, it.img);
        if (it.t === 'l') { const cp = el('cap'); cp.appendChild(el('cut', it.n)); c.appendChild(cp); }
        c.onclick = () => { this.bolge = 's'; this.i = j * 5 + n; this.ciz(); this.tus('ok'); };
        r.appendChild(c);
      });
      return r;
    });
    this.w.kap.style.right = 0;
    this.ara();
  }
  async ara() {
    const q = this.q, no = this.no = (this.no || 0) + 1;
    this.kutu.textContent = q ? q + '|' : 'Film, dizi veya kanal ara';
    if (sade(q).trim().length < 2) { this.son = []; this.bilgi.textContent = 'En az iki harf yaz.'; this.w.sifirla(); this.ciz(); return; }
    this.ciz();
    this.bilgi.textContent = this.son.length ? '' : 'Aranıyor…';
    await new Promise(r => setTimeout(r, 250));
    if (no !== this.no) return;
    const s = await ara(q), hata = s.hata;
    if (no !== this.no || this.kapandi) return;
    this.son = s.son;
    this.i = 0; this.w.sifirla();
    this.bilgi.textContent = this.son.length ? '' : hata === 3 ? 'Listeler alınamadı. İnternetini kontrol et.' : 'Sonuç bulunamadı.';
    this.ciz();
  }
  ciz() {
    this.kl.ciz(this.odak && this.bolge === 'k');
    this.w.ciz(Math.ceil(this.son.length / 5), Math.floor(this.i / 5), 0);
    Object.keys(this.w.n).forEach(r => [].forEach.call(this.w.n[r].children, (c, n) => c.classList.toggle('on', !!this.odak && this.bolge === 's' && r * 5 + n === this.i)));
  }
  harf(c) { this.q += c.toLocaleLowerCase('tr'); this.ara(); }
  tus(k) {
    if (k === 'del') { this.q = this.q.slice(0, -1); this.ara(); return true; }
    if (this.bolge === 'k') {
      if (this.kl.tus(k)) { this.ciz(); return true; }
      if (k === 'right') { if (this.son.length) this.bolge = 's'; }
      else if (k !== 'up' && k !== 'down') return false;
    } else {
      const n = this.son.length;
      if (k === 'left' && this.i % 5) this.i--;
      else if (k === 'left' || k === 'back') this.bolge = 'k';
      else if (k === 'right') { if (this.i % 5 < 4 && this.i < n - 1) this.i++; }
      else if (k === 'down') { if (Math.floor(this.i / 5) < Math.floor((n - 1) / 5)) this.i = Math.min(n - 1, this.i + 5); }
      else if (k === 'up') { if (this.i >= 5) this.i -= 5; }
      else if (k === 'ok') { const it = this.son[this.i]; if (it.t === 'l') kanalOynat(it); else git(new Detay(it)); return true; }
      else if (k === 'long') { favDegistir(this.son[this.i]); return true; }
    }
    this.ciz();
    return true;
  }
  odaklan(o) { this.odak = o; this.ciz(); }
  donus() { arkaplan(''); this.ciz(); }
  kapat() { this.kapandi = true; }
}

/* ---------- Ayarlar ---------- */
class Ayarlar {
  constructor() { this.i = 0; }
  ac(kap) {
    this.kap = kap; this.bilgi = '';
    api({}).then(r => {
      const u = (r && r.user_info) || {}, b = num(u.exp_date);
      this.bilgi = 'Abonelik bitişi: ' + (b ? new Date(b * 1000).toLocaleDateString('tr-TR') : 'belirtilmemiş') + (u.max_connections ? '  ·  Aynı anda izleme hakkı: ' + str(u.max_connections) : '');
      if (!this.kapandi) this.ciz();
    }).catch(() => {});
    this.ciz();
  }
  ciz() {
    this.l = [
      ['Listeleri yenile', () => { Native.clearCache(); Object.keys(havuz).forEach(k => delete havuz[k]); toast('Listeler yeniden indirilecek'); }],
      ['İzleme geçmişini sil', () => sor('Kaldığın yerler, izlenen bölümler ve son kanallar silinsin mi?', [['Vazgeç', () => {}], ['Sil', () => { Native.clearHistory(); kayitYukle(); toast('İzleme geçmişi silindi'); }]])],
      ['Telefon görünümüne geç', () => Native.setTv(false)],
      ['Hesaptan çık', () => sor('Hesaptan çıkılsın mı? Bu hesabın favorileri ve kaldığın yerler cihazda kalır.', [['Vazgeç', () => {}], ['Çık', () => { Native.logout(); location.reload(); }]])]
    ];
    this.kap.innerHTML = ''; this.kap.appendChild(el('ttl', 'Ayarlar'));
    const d = el('det'); d.style.left = rem(5); d.style.top = rem(16);
    d.appendChild(el('dim', this.bilgi || 'Hesap bilgisi alınıyor…'));
    const b = el('btns');
    this.l.forEach((x, j) => { const e = el('btn' + (this.odak && j === this.i ? ' on' : ''), x[0]); e.onclick = x[1]; b.appendChild(e); });
    d.appendChild(b); this.kap.appendChild(d);
  }
  tus(k) {
    if (k === 'up') this.i = Math.max(0, this.i - 1);
    else if (k === 'down') this.i = Math.min(this.l.length - 1, this.i + 1);
    else if (k === 'ok') { this.l[this.i][1](); return true; }
    else return false;
    this.ciz(); return true;
  }
  odaklan(o) { this.odak = o; this.ciz(); }
  donus() { arkaplan(''); }
  kapat() { this.kapandi = true; }
}

/* ---------- Giriş ---------- */
class Giris {
  constructor() { this.tam = true; this.a = 0; this.d = ['', '', '']; this.hata = ''; }
  ac(kap) {
    const sol = this.sol = el('abs'); sol.style.left = rem(9); sol.style.top = rem(9); kap.appendChild(sol);
    const h = r => r.split('');
    this.kl = new Klavye(kap, [h('1234567890'), h('qwertyuiop'), h('asdfghjkl-'), h('zxcvbnm._@'), h(':/?&=+#!%*'), h('$,;~^()|\'"'),
      [{ ad: 'Büyük', is: 'buyuk' }, { ad: 'http://', is: 'http://' }, { ad: '.com', is: '.com' }, { ad: 'Göster', is: 'goster' }, { ad: 'Sil', is: 'sil' }],
      [{ ad: 'Önceki', is: 'onceki' }, { ad: 'Sonraki', is: 'sonraki' }]], 84, (t, is) => this.yaz(t, is));
    this.kl.kap.style.left = rem(98); this.kl.kap.style.top = rem(24); this.kl.y = 1;
    this.ciz();
  }
  yaz(t, is) {
    if (this.bekle) return;
    if (t === 'buyuk') this.kl.buyuk = !this.kl.buyuk;
    else if (t === 'goster') this.goster = !this.goster;
    else if (t === 'sil') this.d[this.a] = this.d[this.a].slice(0, -1);
    else if (t === 'onceki') this.a = Math.max(0, this.a - 1);
    else if (t === 'sonraki') { if (this.a < 2) this.a++; else this.gonder(); }
    else this.d[this.a] += t;
    this.ciz();
  }
  harf(c) { this.yaz(c); }
  gonder() {
    const bos = this.d.findIndex(x => !x.trim());
    if (bos >= 0) { this.a = bos; this.hata = 'Üç alanı da doldur.'; return; }
    this.bekle = true; this.hata = '';
    Native.login(this.d[0].trim(), this.d[1].trim(), this.d[2]);
  }
  sonuc(h) { this.bekle = false; if (h) { this.hata = h; this.ciz(); } else { kayitYukle(); basla(); } }
  ciz() {
    const s = this.sol; s.innerHTML = '';
    const l = el('logo'); l.appendChild(el('', 'MG', 'b')); l.appendChild(document.createTextNode(' Player')); s.appendChild(l);
    const a = el('dim', 'Xtream hesabınla giriş yap'); a.style.margin = '1.4rem 0 4rem'; s.appendChild(a);
    ['Sunucu adresi (http://… ve port)', 'Kullanıcı adı', 'Şifre'].forEach((ad, j) => {
      s.appendChild(el('dim', ad));
      const v = j === 2 && !this.goster ? this.d[2].replace(/./g, '•') : this.d[j];
      const f = el('fld' + (j === this.a ? ' sel' : ''), (v.length > 44 ? '…' + v.slice(-44) : v) + (j === this.a ? '|' : ''));
      f.onclick = () => { this.a = j; this.ciz(); }; s.appendChild(f);
    });
    const e = el(this.hata ? 'err' : 'dim', this.bekle ? 'Bağlanıyor…' : this.hata); e.style.width = rem(78); s.appendChild(e);
    this.kl.s[7][1].ad = this.a === 2 ? 'Giriş yap' : 'Sonraki';
    this.kl.ciz(true);
  }
  tus(k) {
    if (k === 'back') return false;
    if (k === 'del') this.yaz('sil', true); else if (k === 'enter') this.yaz('sonraki', true); else this.kl.tus(k);
    this.ciz(); return true;
  }
  odaklan() {} donus() {} kapat() {}
}

/* ---------- Soru penceresi ---------- */
let soru = null;
function sor(baslik, sec) { soru = { baslik, sec, i: 0 }; soruCiz(); }
function soruCiz() {
  const m = $('modal'); m.innerHTML = ''; m.className = soru ? 'show' : '';
  if (!soru) return;
  const b = el('box'); b.appendChild(el('', soru.baslik, 'h2'));
  soru.sec.forEach((s, j) => { const e = el('btn' + (j === soru.i ? ' on' : ''), s[0]); e.onclick = () => { soru.i = j; soruTus('ok'); }; b.appendChild(e); });
  m.appendChild(b);
}
function soruTus(k) {
  if (k === 'up') soru.i = Math.max(0, soru.i - 1);
  else if (k === 'down') soru.i = Math.min(soru.sec.length - 1, soru.i + 1);
  else if (k === 'back') soru = null;
  else if (k === 'ok') { const f = soru.sec[soru.i][1]; soru = null; soruCiz(); f(); return; }
  soruCiz();
}

/* ---------- Menü ve gezinme ---------- */
const MENU = [
  ['Ara', 'M10.5 4a6.5 6.5 0 1 0 0 13a6.5 6.5 0 0 0 0-13zM15.5 15.5L21 21', () => new Arama()],
  ['Ana sayfa', 'M3 11l9-8l9 8v10h-6v-6H9v6H3z', anaSayfa],
  ['Canlı TV', 'M3 7h18v13H3zM8 2l4 5l4-5', () => new Canli()],
  ['Filmler', 'M3 5h18v14H3zM8 5v14M16 5v14M3 12h5M16 12h5', () => katalog('m')],
  ['Diziler', 'M7 3h14v11H7zM3 8v11h14', () => katalog('s')],
  ['Favoriler', 'M12 3l2.8 5.8l6.2.9l-4.5 4.4l1 6.3L12 17.4l-5.5 3l1-6.3L3 9.7l6.200-.9z', favoriler],
  ['Ayarlar', 'M4 7h10M18 7h2M4 17h2M10 17h10M16 5v4M8 15v4', () => new Ayarlar()]
];
let yigin = [], alan = 'view', menuSec = 1, menuOdak = 1, hazirMi = false;
const ust = () => yigin[yigin.length - 1];

function menuCiz() {
  const n = $('nav'); n.innerHTML = '';
  n.className = !hazirMi || (ust() && ust().v.tam) ? 'off' : alan === 'nav' ? 'open' : '';
  MENU.forEach((m, i) => {
    const e = el('nv' + (i === menuSec ? ' cur' : '') + (alan === 'nav' && i === menuOdak ? ' on' : ''));
    e.innerHTML = '<svg viewBox="0 0 24 24"><path d="' + m[1] + '"/></svg>';
    e.appendChild(el('', m[0], 'span'));
    e.onclick = () => sekme(i); n.appendChild(e);
  });
}
function odakla(a) { alan = a; if (a === 'nav') menuOdak = menuSec; ust().v.odaklan(a === 'view'); menuCiz(); }
function git(v) {
  if (yigin.length) ust().kap.style.display = 'none';
  const kap = el('abs'); kap.style.right = kap.style.bottom = 0;
  $('view').appendChild(kap); yigin.push({ v, kap });
  $('view').className = v.tam ? 'full' : '';
  arkaplan(''); alan = 'view'; v.odak = true;
  const s = v.ac(kap); if (s && s.catch) s.catch(() => {});
  menuCiz();
}
function kapatUst() { const u = yigin.pop(); u.v.kapat(); $('view').removeChild(u.kap); }
function geri() {
  kapatUst(); const u = ust();
  u.kap.style.display = ''; $('view').className = u.v.tam ? 'full' : ''; alan = 'view';
  bgUrl = '?'; u.v.donus(); u.v.odaklan(true); menuCiz();
}
function sekme(i) { while (yigin.length) kapatUst(); menuSec = menuOdak = i; git(MENU[i][2]()); }
function basla() { hazirMi = true; sekme(1); }

/* MainActivity'nin çağırdığı işlevler */
window.key = k => {
  if (soru) return soruTus(k);
  if (alan === 'nav') {
    if (k === 'up') menuOdak = Math.max(0, menuOdak - 1);
    else if (k === 'down') menuOdak = Math.min(MENU.length - 1, menuOdak + 1);
    else if (k === 'ok' || k === 'right') { if (menuOdak !== menuSec) return sekme(menuOdak); return odakla('view'); }
    else if (k === 'back') return sor('Uygulamadan çıkılsın mı?', [['Çık', () => Native.exit()], ['Vazgeç', () => {}]]);
    return menuCiz();
  }
  if (ust().v.tus(k)) return;
  if (k === 'back' && !hazirMi) return Native.exit();
  if (k === 'back' && yigin.length > 1) return geri();
  if (k === 'left' || k === 'back') odakla('nav');
};
window.harf = c => { if (!soru && alan === 'view' && ust().v.harf) ust().v.harf(c); };
window.girisSonucu = h => { if (!hazirMi) ust().v.sonuc(h); };
window.oynaticidanDonus = () => { kayitYukle(); if (hazirMi && yigin.length) { bgUrl = '?'; ust().v.donus(); } };

if (Native.hasAccount()) { kayitYukle(); basla(); } else git(new Giris());
