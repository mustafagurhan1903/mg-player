package tr.mg.ekran

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import org.json.JSONObject

/**
 * Kaldığın yerler, favoriler ve son kanallar. Hesap başına ayrı dosya.
 * p:m:ID film, p:s:ID dizi (hangi bölüm, kaçıncı saniye), e:ID bölüm durumu, f:TÜR:ID favori, r:ID son kanal
 */
class Kayit(c: Context, hesap: Hesap) {
    private val ayar = c.getSharedPreferences("kayit_${hesap.kimlik}", Context.MODE_PRIVATE)

    fun hepsi(): String {
        val j = JSONObject()
        ayar.all.forEach { (k, v) ->
            try { j.put(k, JSONObject(v as String)) } catch (_: Exception) { }
        }
        return j.toString()
    }

    fun harita(): Map<String, JSONObject> {
        val m = HashMap<String, JSONObject>()
        ayar.all.forEach { (k, v) -> try { m[k] = JSONObject(v as String) } catch (_: Exception) { } }
        return m
    }

    fun yaz(k: String, v: JSONObject) = ayar.edit().putString(k, v.toString()).apply()
    fun sil(k: String) = ayar.edit().remove(k).apply()

    fun gecmisiSil() {
        val d = ayar.edit()
        ayar.all.keys.filter { !it.startsWith("f:") }.forEach { d.remove(it) }
        d.apply()
    }
}

/** Oynatıcıya gönderilen liste. Büyük olabildiği için Intent yerine bellekte taşınır. */
class Sira(json: String) {
    private val j = JSONObject(json)
    val tur: String = j.getString("type")
    val ogeler: List<JSONObject> = j.getJSONArray("items").let { a -> List(a.length()) { a.getJSONObject(it) } }
    var sira = j.getInt("index").coerceIn(0, maxOf(0, ogeler.size - 1))
    val baslangic = j.optLong("start")

    companion object { @Volatile var bekleyen: Sira? = null }
}

/** Telefon mu TV mi? Ayarlardan elle seçim yapılmışsa o geçerlidir. */
object Gorunum {
    private fun ayar(c: Context) = c.getSharedPreferences("gorunum", Context.MODE_PRIVATE)
    fun secildi(c: Context) = ayar(c).contains("tv")
    fun sec(c: Context, tv: Boolean) = ayar(c).edit().putBoolean("tv", tv).apply()
    fun tv(c: Context): Boolean {
        if (secildi(c)) return ayar(c).getBoolean("tv", false)
        val mod = (c.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager).currentModeType
        val p = c.packageManager
        return mod == Configuration.UI_MODE_TYPE_TELEVISION ||
            p.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            !p.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }
}

/** İzleme durumunun nasıl kaydedileceğine karar verir. */
enum class Durum { ERKEN, SURUYOR, BITTI }

fun durumBul(konum: Long, sure: Long): Durum = when {
    sure > 0 && konum >= sure * 95 / 100 -> Durum.BITTI
    konum < 15_000 -> Durum.ERKEN
    else -> Durum.SURUYOR
}
