'use strict';
/* TMDB: Türkçe özet, görseller, oyuncular, fragman ve benzer yapımlar. Anahtar yalnızca uygulamanın Android kısmında durur. */

const tmdbVar = () => Native.hasKey('tmdb');
const tmdbResim = (yol, boy) => yol ? 'https://image.tmdb.org/t/p/' + boy + yol : '';
async function tmdbAl(yol, p) {
  const r = await fetch('/tmdb' + yol + '?' + Object.keys(p || {}).map(k => k + '=' + encodeURIComponent(p[k])).join('&'));
  if (!r.ok) throw new Error(String(r.status));
  return r.json();
}
/* Yanlış filmin bilgisini göstermektense hiç göstermemek için eşleşme sıkı tutulur */
function tmdbSec(liste, ad, yil) {
  const a = sade(ad).replace(/[^a-z0-9]+/g, ' ').trim();
  const puan = x => {
    const adlar = [x.title, x.name, x.original_title, x.original_name].filter(Boolean).map(n => sade(n).replace(/[^a-z0-9]+/g, ' ').trim());
    const y = str(x.release_date || x.first_air_date).slice(0, 4), fark = yil && y ? Math.abs(yil - y) : null;
    if (fark !== null && fark > 1) return 0;
    return (adlar.indexOf(a) >= 0 ? 2 : 0) + (fark !== null ? 1.5 - fark * 0.5 : 0);
  };
  const s = liste.map((x, i) => [puan(x), -i, x]).sort((p, q) => q[0] - p[0] || q[1] - p[1])[0];
  return s && s[0] >= 1 ? s[2] : null;
}
const tmdbHavuzu = {};
function tmdbBilgisi(it, bilinenNo) {
  const k = it.t + ':' + it.id;
  if (!tmdbVar() || it.t === 'l') return Promise.resolve(null);
  if (!tmdbHavuzu[k]) {
    tmdbHavuzu[k] = (async () => {
      const tur = it.t === 'm' ? 'movie' : 'tv', t = temizAd(it.n);
      let no = /^\d+$/.test(bilinenNo || '') && +bilinenNo > 0 ? bilinenNo : tmdbNo(it.t, it.id);
      if (!no) {
        const s = await tmdbAl('/search/' + tur, { query: t.ad, language: 'tr-TR' });
        const b = tmdbSec(s.results || [], t.ad, t.yil || (it.t === 'm' ? it.y : ''));
        if (!b) return null;
        no = String(b.id);
      }
      const d = await tmdbAl('/' + tur + '/' + no, { language: 'tr-TR', append_to_response: 'credits,videos,recommendations,external_ids', include_video_language: 'tr,en' });
      if (!tmdbNo(it.t, it.id)) { Native.put('t:' + k, JSON.stringify({ id: String(no), imdb: str(d.imdb_id || (d.external_ids || {}).imdb_id) })); kayitYukle(); }
      const v = ((d.videos || {}).results || []).filter(x => x.site === 'YouTube' && /^[\w-]{6,20}$/.test(x.key));
      const f = v.find(x => x.type === 'Trailer' && x.iso_639_1 === 'tr') || v.find(x => x.type === 'Trailer') || v[0];
      return {
        no: String(no), plot: str(d.overview), bd: tmdbResim(d.backdrop_path, 'w1280'), poster: tmdbResim(d.poster_path, 'w500'),
        y: str(d.release_date || d.first_air_date).slice(0, 4), tur: (d.genres || []).map(g => g.name).join(', '), r: num(d.vote_average), dk: num(d.runtime),
        oyuncu: ((d.credits || {}).cast || []).slice(0, 15).map(o => ({ n: str(o.name), rol: str(o.character), img: tmdbResim(o.profile_path, 'w185') })),
        fragman: f ? f.key : '', benzer: ((d.recommendations || {}).results || []).map(x => [x.title || x.name, x.original_title || x.original_name, str(x.release_date || x.first_air_date).slice(0, 4)])
      };
    })();
    tmdbHavuzu[k].catch(() => { delete tmdbHavuzu[k]; });
  }
  return tmdbHavuzu[k];
}
/* Önerilerden yalnızca senin listende olanlar */
const adDizini = {};
async function listendekiBenzerler(it, benzer) {
  const d = await yukle(it.t);
  if (!adDizini[it.t] || adDizini[it.t].kaynak !== d) {
    const m = new Map();
    d.liste.forEach(x => { const a = temizAd(x.n), k = sade(a.ad); if (!m.has(k)) m.set(k, []); m.get(k).push([x, a.yil || (x.t === 'm' ? x.y : '')]); });
    adDizini[it.t] = { kaynak: d, m };
  }
  const cikti = [];
  benzer.forEach(b => {
    const aday = (adDizini[it.t].m.get(sade(str(b[0]))) || []).concat(adDizini[it.t].m.get(sade(str(b[1]))) || []);
    const x = aday.find(c => !c[1] || !b[2] || Math.abs(c[1] - b[2]) <= 1);
    if (x && x[0].id !== it.id && cikti.indexOf(x[0]) < 0) cikti.push(x[0]);
  });
  return cikti;
}
const sezonHavuzu = {};
function tmdbSezon(no, sezon) {
  const k = no + ':' + sezon;
  if (!sezonHavuzu[k]) sezonHavuzu[k] = tmdbAl('/tv/' + no + '/season/' + sezon, { language: 'tr-TR' }).then(r => {
    const m = {};
    (r.episodes || []).forEach(e => { m[e.episode_number] = { n: /^(\d+\. ?bölüm|bölüm \d+|episode \d+)$/i.test(str(e.name)) ? '' : str(e.name), img: tmdbResim(e.still_path, 'w300'), plot: str(e.overview), dk: num(e.runtime) }; });
    return m;
  }, () => ({}));
  return sezonHavuzu[k];
}
