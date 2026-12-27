package tr.mg.ekran

import android.content.Context
import android.content.Intent
import android.util.JsonReader
import android.util.JsonToken
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import kotlin.math.roundToInt

/** tur: l canlı, m film, s dizi */
data class Oge(
    val tur: String, val id: String, val ad: String, val resim: String = "", val kat: String = "", val uzanti: String = "",
    val puan: Double = 0.0, val eklenme: Double = 0.0, val yil: String = "", val ozet: String = "", val arka: String = ""
) {
    val anahtar get() = "$tur:$id"
    val arama by lazy(LazyThreadSafetyMode.PUBLICATION) { sade(ad) }
}
class Kategori(val id: String, val ad: String, val ogeler: List<Oge>)
class Katalog(val kategoriler: List<Kategori>, val hepsi: List<Oge>)

sealed class Yukleme {
    object Bekliyor : Yukleme()
    object Hata : Yukleme()
    class Hazir(val katalog: Katalog) : Yukleme()
}

/** Yarım kalan film ya da dizi */
class Yarim(val j: JSONObject) {
    val tur = j.metin("type")
    val id = j.metin("id")
    val ad = j.metin("title")
    val resim = j.metin("img")
    val arka = j.metin("bd")
    val konum = j.optLong("pos")
    val sure = j.optLong("dur")
    val sezon = j.optInt("season")
    val bolum = j.optInt("ep")
    val dizi get() = tur == "s"
    val ogeId = if (dizi) j.metin("seriesId") else id
    val yuzde get() = if (sure > 0) (konum.toFloat() / sure).coerceIn(0f, 1f) else 0f
    val bolumAdi get() = "S$sezon B$bolum"
    val anahtar get() = if (dizi) "p:s:$ogeId" else "p:m:$id"
    val altYazi get() = when {
        !dizi -> kalanMetni(konum, sure)
        konum > 0 -> "$bolumAdi · ${kalanMetni(konum, sure)}"
        else -> "$bolumAdi · Sıradaki bölüm"
    }
    fun oge() = Oge(tur, ogeId, ad, resim, uzanti = j.metin("ext"), arka = arka)
}

data class Bolum(
    val id: String, val ad: String, val uzanti: String, val sezon: Int, val no: Int, val dk: Int,
    val ozet: String = "", val resim: String = ""
)
data class Bilgi(
    val ozet: String = "", val arka: String = "", val turler: String = "", val yil: String = "", val oyuncular: String = "",
    val dk: Int = 0, val tmdb: String = "", val kapak: String = "", val bolumler: List<Bolum> = emptyList()
)

fun JSONObject.metin(k: String) = if (isNull(k)) "" else optString(k).trim()
private fun JSONObject.sayi(k: String) = metin(k).toDoubleOrNull() ?: 0.0
private fun ilk(v: Any?): String = when (v) {
    is JSONArray -> v.optString(0)
    is String -> v
    else -> ""
}.trim()

/** Telefon arayüzünün verisi. Ekranlar buradaki durumları izler, değişince kendileri güncellenir. */
object Depo {
    private lateinit var c: Context
    val is_ = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var hesap by mutableStateOf<Hesap?>(null)
        private set
    var kayitlar by mutableStateOf<Map<String, JSONObject>>(emptyMap())
        private set
    val kataloglar = mutableStateMapOf<String, Yukleme>()
    private val isler = HashMap<String, Job>()
    private val bilgiler = HashMap<String, Bilgi>()
    private var kayit: Kayit? = null

    fun baslat(b: Context) {
        c = b.applicationContext
        hesapAl(Hesap.oku(c))
    }

    private fun hesapAl(h: Hesap?) {
        val eski = hesap
        Rapor.hesapGuncelle(h)
        kayit = h?.let { Kayit(c, it) }
        kayitYenile()
        if (eski?.kimlik != h?.kimlik) { isler.values.forEach { it.cancel() }; isler.clear(); kataloglar.clear(); bilgiler.clear(); TmdbBilgi.temizle() }
        hesap = h
    }

    fun kayitYenile() { kayitlar = kayit?.harita() ?: emptyMap() }

    /* ---------- Hesap ---------- */

    fun girisDene(b: Context, h: Hesap): String = try {
        val u = h.json(emptyMap()).optJSONObject("user_info")
        val durum = u?.optString("status").orEmpty()
        when {
            u == null || u.optString("auth") != "1" -> "Kullanıcı adı veya şifre yanlış."
            durum.equals("Expired", true) -> "Aboneliğin süresi dolmuş."
            durum.equals("Banned", true) || durum.equals("Disabled", true) -> "Bu hesap sağlayıcı tarafından kapatılmış."
            else -> { Hesap.kaydet(b, h); "" }
        }
    } catch (e: IOException) {
        if (e.message == "HTTP 401" || e.message == "HTTP 403") "Sunucu girişi kabul etmedi. Kullanıcı adını ve şifreyi kontrol et."
        else "Sunucuya bağlanılamadı. Adresi, port numarasını ve interneti kontrol et."
    } catch (e: JSONException) {
        "Bu adres bir Xtream sunucusu gibi yanıt vermedi. Adresi kontrol et."
    } catch (e: Exception) {
        "Giriş yapılamadı. Adresi kontrol et."
    }

    suspend fun giris(sunucu: String, kullanici: String, sifre: String): String {
        val h = Hesap(Hesap.adresDuzelt(sunucu), kullanici, sifre)
        val hata = withContext(Dispatchers.IO) { girisDene(c, h) }
        if (hata.isEmpty()) hesapAl(h)
        return hata
    }

    fun cikis() { Hesap.sil(c); hesapAl(null) }

    suspend fun hesapBilgisi(): JSONObject? = withContext(Dispatchers.IO) {
        try { hesap?.json(emptyMap())?.optJSONObject("user_info") } catch (_: Exception) { null }
    }

    /* ---------- Listeler ---------- */

    private val ALANLAR = setOf("stream_id", "series_id", "name", "title", "stream_icon", "cover", "category_id", "category_name",
        "container_extension", "rating", "added", "last_modified", "year", "releaseDate", "release_date", "plot", "backdrop_path")

    private fun nesne(r: JsonReader): Map<String, String> {
        val m = HashMap<String, String>()
        r.beginObject()
        while (r.hasNext()) {
            val ad = r.nextName()
            if (ad !in ALANLAR) { r.skipValue(); continue }
            when (r.peek()) {
                JsonToken.STRING, JsonToken.NUMBER -> m[ad] = r.nextString().trim()
                JsonToken.BEGIN_ARRAY -> {
                    r.beginArray()
                    while (r.hasNext()) if (r.peek() == JsonToken.STRING && ad !in m) m[ad] = r.nextString().trim() else r.skipValue()
                    r.endArray()
                }
                else -> r.skipValue()
            }
        }
        r.endObject()
        return m
    }

    private fun oku(a: InputStream, her: (Map<String, String>) -> Unit) = JsonReader(a.bufferedReader()).use { r ->
        r.isLenient = true
        val dizi = r.peek() == JsonToken.BEGIN_ARRAY
        if (dizi) r.beginArray() else r.beginObject()
        while (r.hasNext()) {
            if (!dizi) r.nextName()
            if (r.peek() == JsonToken.BEGIN_OBJECT) her(nesne(r)) else r.skipValue()
        }
    }

    private fun katalogOku(h: Hesap, t: String): Katalog {
        val (liste, kat) = when (t) {
            "l" -> "get_live_streams" to "get_live_categories"
            "m" -> "get_vod_streams" to "get_vod_categories"
            else -> "get_series" to "get_series_categories"
        }
        val adlar = LinkedHashMap<String, String>()
        oku(h.liste(c, kat)) { m -> m["category_id"]?.let { adlar[it] = m["category_name"].orEmpty().ifEmpty { "Diğer" } } }
        val hepsi = ArrayList<Oge>()
        val gruplar = HashMap<String, ArrayList<Oge>>()
        val gorulen = HashSet<String>()
        oku(h.liste(c, liste)) { m ->
            val id = (if (t == "s") m["series_id"] else m["stream_id"]).orEmpty()
            if (id.isEmpty() || !gorulen.add(id)) return@oku
            val o = Oge(
                t, id, m["name"].orEmpty().ifEmpty { m["title"].orEmpty() }.ifEmpty { "Adsız" },
                (if (t == "s") m["cover"] else m["stream_icon"]).orEmpty(), m["category_id"].orEmpty(),
                if (t == "m") m["container_extension"].orEmpty().ifEmpty { "mp4" } else "",
                m["rating"]?.toDoubleOrNull() ?: 0.0, (m["added"] ?: m["last_modified"])?.toDoubleOrNull() ?: 0.0,
                (m["year"]?.ifEmpty { null } ?: m["releaseDate"] ?: m["release_date"]).orEmpty().take(4),
                m["plot"].orEmpty(), m["backdrop_path"].orEmpty()
            )
            hepsi += o
            gruplar.getOrPut(o.kat) { ArrayList() } += o
        }
        val k = adlar.mapNotNull { (id, ad) -> gruplar.remove(id)?.let { Kategori(id, ad, it) } }.toMutableList()
        val kalan = gruplar.values.flatten()
        if (kalan.isNotEmpty()) k += Kategori("?", "Diğer", kalan)
        return Katalog(k, hepsi)
    }

    fun yukle(t: String) {
        val h = hesap ?: return
        if (kataloglar[t] is Yukleme.Hazir || isler[t]?.isActive == true) return
        kataloglar[t] = Yukleme.Bekliyor
        isler[t] = is_.launch {
            kataloglar[t] = try {
                Yukleme.Hazir(withContext(Dispatchers.IO) { katalogOku(h, t) })
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Rapor.yaz("liste $t alınamadı: $e")
                Yukleme.Hata
            }
        }
    }

    fun katalog(t: String) = (kataloglar[t] as? Yukleme.Hazir)?.katalog

    fun listeleriYenile() {
        Hesap.listeleriSil(c)
        isler.values.forEach { it.cancel() }
        isler.clear(); kataloglar.clear(); bilgiler.clear()
        listOf("m", "s", "l").forEach { yukle(it) }
    }

    suspend fun ara(q: String): List<Oge> = withContext(Dispatchers.Default) {
        val k = sade(q).split(' ').filter { it.isNotEmpty() }
        listOf("m", "s", "l").flatMap { t ->
            katalog(t)?.hepsi?.asSequence()?.filter { o -> k.all { it in o.arama } }?.take(60)?.toList().orEmpty()
        }.sortedBy { if (it.arama.startsWith(k.first())) 0 else 1 }
    }

    /* ---------- Ayrıntılar ---------- */

    suspend fun bilgi(o: Oge): Bilgi {
        bilgiler[o.anahtar]?.let { return it }
        val h = hesap ?: throw IOException("Hesap yok")
        return withContext(Dispatchers.IO) {
            if (o.tur == "m") {
                val i = h.json(mapOf("action" to "get_vod_info", "vod_id" to o.id)).optJSONObject("info") ?: JSONObject()
                Bilgi(i.metin("plot").ifEmpty { i.metin("description") }, ilk(i.opt("backdrop_path")), i.metin("genre"),
                    i.metin("releasedate").ifEmpty { i.metin("release_date") }.take(4), i.metin("cast").ifEmpty { i.metin("actors") },
                    (i.sayi("duration_secs") / 60).roundToInt(), i.metin("tmdb_id"))
            } else {
                val r = h.json(mapOf("action" to "get_series_info", "series_id" to o.id))
                val i = r.optJSONObject("info") ?: JSONObject()
                Bilgi(i.metin("plot"), ilk(i.opt("backdrop_path")), i.metin("genre"), i.metin("releaseDate").ifEmpty { i.metin("release_date") }.take(4),
                    i.metin("cast"), 0, i.metin("tmdb").ifEmpty { i.metin("tmdb_id") }, i.metin("cover"), bolumler(r))
            }
        }.also { bilgiler[o.anahtar] = it }
    }

    private fun bolumler(r: JSONObject): List<Bolum> {
        val sezonlar = ArrayList<Pair<Int, JSONArray>>()
        r.optJSONObject("episodes")?.let { e -> e.keys().forEach { k -> e.optJSONArray(k)?.let { sezonlar += (k.toIntOrNull() ?: 1) to it } } }
        r.optJSONArray("episodes")?.let { a -> for (n in 0 until a.length()) a.optJSONArray(n)?.let { sezonlar += (n + 1) to it } }
        return sezonlar.flatMap { (s, a) ->
            (0 until a.length()).mapNotNull { n ->
                val e = a.optJSONObject(n) ?: return@mapNotNull null
                val i = e.optJSONObject("info") ?: JSONObject()
                val id = e.metin("id").ifEmpty { return@mapNotNull null }
                Bolum(id, e.metin("title"), e.metin("container_extension").ifEmpty { "mp4" }, e.optInt("season", s).takeIf { it > 0 } ?: s,
                    e.metin("episode_num").toIntOrNull() ?: (n + 1), (i.sayi("duration_secs") / 60).roundToInt(), i.metin("plot"), i.metin("movie_image"))
            }
        }.sortedWith(compareBy({ it.sezon }, { it.no }))
    }

    /* ---------- Kayıtlar ---------- */

    private fun grup(on: String) = kayitlar.filterKeys { it.startsWith(on) }.values.sortedByDescending { it.optLong("ts") }
    val yarimlar get() = grup("p:").map { Yarim(it) }
    val sonKanallar get() = grup("r:").take(15).map { Oge("l", it.metin("id"), it.metin("title"), it.metin("img"), it.metin("cat")) }
    val favoriler get() = grup("f:").map { Oge(it.metin("t"), it.metin("id"), it.metin("n"), it.metin("img"), it.metin("cat"), it.metin("ext"), it.sayi("r"), yil = it.metin("y")) }
    fun yarim(o: Oge) = kayitlar["p:${o.anahtar}"]?.let { Yarim(it) }
    fun favori(o: Oge) = "f:${o.anahtar}" in kayitlar
    fun durum(b: Bolum): BolumDurumu {
        val e = kayitlar["e:${b.id}"]
        return bolumDurumu(e?.optBoolean("done"), e?.optLong("pos") ?: 0, e?.optLong("dur") ?: 0, b.dk)
    }

    fun yaz(k: String, j: JSONObject) { kayit?.yaz(k, j); kayitYenile() }
    fun sil(k: String) { kayit?.sil(k); kayitYenile() }
    fun gecmisiSil() { kayit?.gecmisiSil(); kayitYenile() }
    fun favoriDegistir(o: Oge) {
        if (favori(o)) sil("f:${o.anahtar}")
        else yaz("f:${o.anahtar}", JSONObject().put("t", o.tur).put("id", o.id).put("n", o.ad).put("img", o.resim).put("cat", o.kat)
            .put("ext", o.uzanti).put("r", o.puan).put("y", o.yil).put("ts", System.currentTimeMillis()))
    }

    /** Yedekte hesap bilgisi yoktur. */
    fun yedek(): String = JSONObject().put("uygulama", "MG Player").put("surum", 1).put("hesap", hesap?.kimlik)
        .put("kayitlar", JSONObject().also { j -> kayitlar.forEach { (k, v) -> j.put(k, v) } }).toString()

    /** Aynı kayıt iki yerde de varsa yeni olan kalır. Geri yüklenen kayıt sayısını döndürür. */
    fun yedektenYukle(metin: String): Int {
        val j = JSONObject(metin)
        if (j.metin("uygulama") != "MG Player") throw JSONException("Yedek değil")
        val k = j.getJSONObject("kayitlar")
        var n = 0
        for (a in k.keys()) {
            if (!Regex("[a-z]:.{1,80}").matches(a)) continue
            val yeni = k.optJSONObject(a) ?: continue
            val eski = kayitlar[a]
            if (eski != null && eski.optLong("ts") >= yeni.optLong("ts")) continue
            kayit?.yaz(a, yeni); n++
        }
        kayitYenile()
        return n
    }

    /* ---------- Oynatma ---------- */

    private fun ac(b: Context, tur: String, sira: Int, bas: Long, ogeler: List<JSONObject>) {
        Sira.bekleyen = Sira(JSONObject().put("type", tur).put("index", sira).put("start", bas).put("items", JSONArray(ogeler)).toString())
        b.startActivity(Intent(b, PlayerActivity::class.java))
    }

    fun kanalOynat(b: Context, o: Oge, verilen: List<Oge>? = null) {
        var l = verilen ?: katalog("l")?.hepsi?.filter { it.kat == o.kat }.orEmpty()
        var i = l.indexOfFirst { it.id == o.id }
        if (i < 0) { l = listOf(o); i = 0 }
        ac(b, "l", i, 0, l.map { JSONObject().put("id", it.id).put("title", it.ad).put("img", it.resim).put("cat", it.kat) })
    }

    private fun imdb(o: Oge) = kayitlar["t:${o.anahtar}"]?.metin("imdb").orEmpty()

    fun filmOynat(b: Context, o: Oge, bas: Long) {
        val t = temizAd(o.ad)
        ac(b, "m", 0, bas, listOf(JSONObject().put("id", o.id).put("title", o.ad).put("img", o.resim).put("bd", o.arka)
            .put("ext", o.uzanti.ifEmpty { "mp4" }).put("ara", t.ad).put("yil", t.yil.ifEmpty { o.yil }).put("imdb", imdb(o))))
    }

    fun bolumOynat(b: Context, o: Oge, l: List<Bolum>, i: Int, bas: Long) {
        val ara = temizAd(o.ad).ad
        val no = imdb(o)
        ac(b, "s", i, bas, l.map {
            JSONObject().put("id", it.id).put("ext", it.uzanti).put("title", o.ad).put("epTitle", it.ad).put("season", it.sezon).put("ep", it.no)
                .put("seriesId", o.id).put("img", o.resim).put("bd", o.arka).put("ara", ara).put("imdb", no)
        })
    }

    fun devamEt(b: Context, y: Yarim) {
        if (!y.dizi) return filmOynat(b, y.oge(), y.konum)
        is_.launch {
            val l = try { bilgi(y.oge()).bolumler } catch (_: Exception) { emptyList() }
            val i = l.indexOfFirst { it.id == y.id }
            if (i >= 0) bolumOynat(b, y.oge(), l, i, y.konum)
            else bolumOynat(b, y.oge(), listOf(Bolum(y.id, y.j.metin("epTitle"), y.j.metin("ext"), y.sezon, y.bolum, 0)), 0, y.konum)
        }
    }
}
