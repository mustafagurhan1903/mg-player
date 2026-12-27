package tr.mg.ekran

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

class HttpHatasi(val kod: Int) : IOException("HTTP $kod")

/** Servis anahtarları. Cihazda şifreli durur, arayüze geri verilmez. */
object Anahtarlar {
    const val TMDB = "tmdb"
    fun oku(c: Context, ad: String): String? = Hesap.coz(c.getSharedPreferences("servis", Context.MODE_PRIVATE).getString(ad, null))
    fun yaz(c: Context, ad: String, v: String) {
        val d = c.getSharedPreferences("servis", Context.MODE_PRIVATE).edit()
        if (v.isBlank()) d.remove(ad) else d.putString(ad, Hesap.sifrele(v.trim()))
        d.apply()
    }
}

/** Film ve dizi bilgileri. Yanıtlar 7 gün cihazda tutulur. */
object Tmdb {
    private val izinli = Regex("""/(search/(movie|tv)|movie/\d+|tv/\d+(/season/\d+)?|configuration)""")

    fun al(c: Context, yol: String, sorgu: Map<String, String>): InputStream {
        if (!izinli.matches(yol)) throw HttpHatasi(404)
        val anahtar = Anahtarlar.oku(c, Anahtarlar.TMDB) ?: throw HttpHatasi(401)
        val u = Uri.parse("https://api.themoviedb.org/3$yol").buildUpon()
        sorgu.toSortedMap().forEach { (k, v) -> u.appendQueryParameter(k, v) }
        val ad = MessageDigest.getInstance("SHA-256").digest(u.build().toString().toByteArray()).take(12).joinToString("") { "%02x".format(it) }
        val dosya = File(File(c.cacheDir, "tmdb").apply { mkdirs() }, ad)
        val onbellek = yol != "/configuration"
        if (onbellek && dosya.exists() && System.currentTimeMillis() - dosya.lastModified() < 7 * 86_400_000L) return dosya.inputStream()
        val uzun = anahtar.length > 40 // uzun olan "okuma jetonu", kısa olan "API anahtarı"
        if (!uzun) u.appendQueryParameter("api_key", anahtar)
        val b = URL(u.build().toString()).openConnection() as HttpURLConnection
        b.connectTimeout = 10000
        b.readTimeout = 15000
        b.setRequestProperty("Accept", "application/json")
        if (uzun) b.setRequestProperty("Authorization", "Bearer $anahtar")
        val kod = b.responseCode
        if (kod != 200) { b.disconnect(); throw HttpHatasi(kod) }
        val veri = b.inputStream.use { it.readBytes() }
        if (onbellek) dosya.writeBytes(veri)
        return veri.inputStream()
    }
}

class AltyaziSonucu(val adres: String, val ad: String)

/**
 * Altyazı veren Stremio eklentileri. Eklenti başka şey sunsa da
 * yalnızca "subtitles" kaynağı kullanılır.
 */
object Eklentiler {
    class Eklenti(val ad: String, val kok: String)

    private const val HAZIR = """[{"ad":"OpenSubtitles v3","kok":"https://opensubtitles-v3.strem.io"}]"""
    private fun ayar(c: Context) = c.getSharedPreferences("servis", Context.MODE_PRIVATE)

    fun hepsi(c: Context): List<Eklenti> {
        val a = JSONArray(ayar(c).getString("eklentiler", null) ?: HAZIR)
        return List(a.length()) { a.getJSONObject(it).let { e -> Eklenti(e.getString("ad"), e.getString("kok")) } }
    }

    private fun yaz(c: Context, l: List<Eklenti>) = ayar(c).edit()
        .putString("eklentiler", JSONArray(l.map { JSONObject().put("ad", it.ad).put("kok", it.kok) }).toString()).apply()

    fun sil(c: Context, sira: Int) = yaz(c, hepsi(c).filterIndexed { i, _ -> i != sira })

    /** Ekler; sorun varsa kullanıcıya gösterilecek metni, yoksa boş metin döndürür. */
    fun ekle(c: Context, ham: String): String {
        val adres = ham.trim().replaceFirst(Regex("^stremio://", RegexOption.IGNORE_CASE), "https://")
        if (!adres.startsWith("https://", true) || !adres.substringBefore('?').endsWith("/manifest.json")) return "Bağlantı https:// ile başlamalı ve /manifest.json ile bitmeli."
        val kok = adres.substringBefore('?').removeSuffix("/manifest.json")
        if (hepsi(c).any { it.kok == kok }) return "Bu eklenti zaten ekli."
        val m = JSONObject(metinAl(adres))
        val k = m.optJSONArray("resources") ?: JSONArray()
        val turler = (0 until k.length()).map { k.optJSONObject(it)?.optString("name") ?: k.optString(it) }
        if ("subtitles" !in turler) return "Bu eklenti altyazı vermiyor."
        yaz(c, hepsi(c) + Eklenti(m.optString("name").ifBlank { Uri.parse(kok).host.orEmpty() }.take(60), kok))
        return ""
    }

    private fun baglan(adres: String): ByteArray {
        val b = URL(adres).openConnection() as HttpURLConnection
        b.connectTimeout = 10000
        b.readTimeout = 20000
        b.setRequestProperty("User-Agent", "MGPlayer/1.0")
        val kod = b.responseCode
        if (kod != 200) { b.disconnect(); throw HttpHatasi(kod) }
        return b.inputStream.use { it.readBytes() }
    }

    private fun metinAl(adres: String) = String(baglan(adres))

    /** Yapımın IMDb numarası: önce TMDB'den gelen, yoksa Stremio'nun kendi kataloğundan ad ve yılla. */
    private fun imdb(o: JSONObject, dizi: Boolean): String? {
        o.optString("imdb").takeIf { Regex("tt\\d+").matches(it) }?.let { return it }
        val ad = o.optString("ara").ifEmpty { o.optString("title") }
        val a = JSONObject(metinAl("https://v3-cinemeta.strem.io/catalog/${if (dizi) "series" else "movie"}/top/search=${Uri.encode(ad)}.json"))
            .optJSONArray("metas") ?: return null
        val yil = o.optString("yil").toIntOrNull()
        val sade = { x: String -> x.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() } }
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.firstOrNull { m ->
            val y = m.optString("releaseInfo").take(4).toIntOrNull()
            sade(m.optString("name")) == sade(ad) && (yil == null || y == null || abs(yil - y) <= 1)
        }?.optString("id")
    }

    /** null: yapım tanınamadı */
    fun ara(c: Context, o: JSONObject, dizi: Boolean, dil: String): List<AltyaziSonucu>? {
        val no = imdb(o, dizi) ?: return null
        val yol = if (dizi) "series/" + Uri.encode("$no:${o.optInt("season")}:${o.optInt("ep")}") else "movie/$no"
        val kodlar = if (dil == "tr") setOf("tur", "tr") else setOf("eng", "en")
        var hata: Exception? = null
        val l = hepsi(c).flatMap { e ->
            try {
                val a = JSONObject(metinAl("${e.kok}/subtitles/$yol.json")).optJSONArray("subtitles") ?: JSONArray()
                (0 until a.length()).mapNotNull { a.optJSONObject(it) }
                    .filter { it.optString("lang").lowercase(Locale.ROOT) in kodlar && it.optString("url").startsWith("http") }
                    .mapIndexed { i, s -> AltyaziSonucu(s.getString("url"), s.optString("movieReleaseName").ifBlank { s.optString("subtitleFileName") }.ifBlank { "${e.ad} · ${i + 1}" }) }
            } catch (x: Exception) { hata = x; emptyList() }
        }
        if (l.isEmpty()) hata?.let { throw it }
        return l.distinctBy { it.adres }.take(40)
    }

    fun indir(adres: String, hedef: File) {
        val ham = baglan(adres)
        val metin = try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(ham)).toString()
        } catch (_: CharacterCodingException) { String(ham, charset("windows-1254")) } // eski Türkçe dosyalar
        if (Srt.coz(metin).isEmpty()) throw IOException("Boş altyazı")
        hedef.parentFile?.mkdirs()
        hedef.writeText(metin)
    }
}
