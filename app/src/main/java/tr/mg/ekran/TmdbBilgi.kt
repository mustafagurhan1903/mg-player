package tr.mg.ekran

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

class Oyuncu(val ad: String, val rol: String, val resim: String)
class Zengin(
    val no: String, val ozet: String, val arka: String, val afis: String, val yil: String, val turler: String,
    val puan: Double, val dk: Int, val oyuncular: List<Oyuncu>, val fragman: String, val benzer: List<Aday>
)

/** TMDB: Türkçe özet, görseller, oyuncular, fragman ve listedeki benzer yapımlar */
object TmdbBilgi {
    private val bellek = HashMap<String, Zengin?>()
    private var dizin: Pair<Katalog, Map<String, List<Pair<Oge, String>>>>? = null

    fun temizle() { bellek.clear(); dizin = null }
    private fun resim(yol: String, boy: String) = if (yol.isEmpty()) "" else "https://image.tmdb.org/t/p/$boy$yol"
    private fun JSONArray?.nesneler() = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    private fun al(c: Context, yol: String, p: Map<String, String>) = JSONObject(Tmdb.al(c, yol, p).use { it.bufferedReader().readText() })
    private fun aday(x: JSONObject) = Aday(x.metin("id"), listOf("title", "name", "original_title", "original_name").map { x.metin(it) }.filter { it.isNotEmpty() },
        x.metin("release_date").ifEmpty { x.metin("first_air_date") }.take(4))

    suspend fun bilgi(c: Context, o: Oge, bilinen: String = ""): Zengin? {
        if (o.tur == "l" || Anahtarlar.oku(c, Anahtarlar.TMDB) == null) return null
        if (o.anahtar in bellek) return bellek[o.anahtar]
        val kayitli = Depo.kayitlar["t:${o.anahtar}"]?.metin("id").orEmpty()
        val sonuc = withContext(Dispatchers.IO) {
            val tur = if (o.tur == "m") "movie" else "tv"
            val t = temizAd(o.ad)
            val no = bilinen.takeIf { (it.toLongOrNull() ?: 0) > 0 } ?: kayitli.ifEmpty {
                adaySec(al(c, "/search/$tur", mapOf("query" to t.ad, "language" to "tr-TR")).optJSONArray("results").nesneler().map { aday(it) },
                    t.ad, t.yil.ifEmpty { if (o.tur == "m") o.yil else "" })?.no ?: return@withContext null
            }
            val d = al(c, "/$tur/$no", mapOf("language" to "tr-TR", "append_to_response" to "credits,videos,recommendations,external_ids", "include_video_language" to "tr,en"))
            val v = d.optJSONObject("videos")?.optJSONArray("results").nesneler().filter { it.metin("site") == "YouTube" && Regex("[\\w-]{6,20}").matches(it.metin("key")) }
            val f = v.find { it.metin("type") == "Trailer" && it.metin("iso_639_1") == "tr" } ?: v.find { it.metin("type") == "Trailer" } ?: v.firstOrNull()
            val z = Zengin(
                no, d.metin("overview"), resim(d.metin("backdrop_path"), "w1280"), resim(d.metin("poster_path"), "w500"),
                d.metin("release_date").ifEmpty { d.metin("first_air_date") }.take(4), d.optJSONArray("genres").nesneler().joinToString(", ") { it.metin("name") },
                d.optDouble("vote_average", 0.0), d.optInt("runtime"),
                d.optJSONObject("credits")?.optJSONArray("cast").nesneler().take(15).map { Oyuncu(it.metin("name"), it.metin("character"), resim(it.metin("profile_path"), "w185")) },
                f?.metin("key").orEmpty(), d.optJSONObject("recommendations")?.optJSONArray("results").nesneler().map { aday(it) }
            )
            z to d.metin("imdb_id").ifEmpty { d.optJSONObject("external_ids")?.metin("imdb_id").orEmpty() }
        }
        bellek[o.anahtar] = sonuc?.first
        if (sonuc != null && kayitli.isEmpty()) Depo.yaz("t:${o.anahtar}", JSONObject().put("id", sonuc.first.no).put("imdb", sonuc.second))
        return sonuc?.first
    }

    /** Önerilerden yalnızca kullanıcının listesinde olanlar */
    suspend fun listedekiler(o: Oge, z: Zengin): List<Oge> = withContext(Dispatchers.Default) {
        val k = Depo.katalog(o.tur) ?: return@withContext emptyList()
        val d = dizin?.takeIf { it.first === k }?.second ?: k.hepsi.map { x -> temizAd(x.ad).let { sade(it.ad) to (x to it.yil.ifEmpty { if (x.tur == "m") x.yil else "" }) } }
            .groupBy({ it.first }, { it.second }).also { dizin = k to it }
        z.benzer.mapNotNull { b ->
            b.adlar.flatMap { d[sade(it)].orEmpty() }.firstOrNull { (_, y) ->
                y.toIntOrNull() == null || b.yil.toIntOrNull() == null || abs(y.toInt() - b.yil.toInt()) <= 1
            }?.first
        }.distinct().filter { it.id != o.id }
    }

    suspend fun sezon(c: Context, no: String, s: Int): Map<Int, JSONObject> = withContext(Dispatchers.IO) {
        try { al(c, "/tv/$no/season/$s", mapOf("language" to "tr-TR")).optJSONArray("episodes").nesneler().associateBy { it.optInt("episode_number") } }
        catch (_: Exception) { emptyMap() }
    }

    private val BOS_AD = Regex("(?i)\\d+\\. ?bölüm|bölüm \\d+|episode \\d+")
    fun birlestir(b: Bolum, x: JSONObject?): Bolum = if (x == null) b else b.copy(
        ad = x.metin("name").takeIf { it.isNotEmpty() && !BOS_AD.matches(it) } ?: b.ad,
        ozet = x.metin("overview").ifEmpty { b.ozet }, resim = resim(x.metin("still_path"), "w300").ifEmpty { b.resim },
        dk = if (b.dk > 0) b.dk else x.optInt("runtime")
    )
}
