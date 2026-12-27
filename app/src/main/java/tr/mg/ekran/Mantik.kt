package tr.mg.ekran

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/* Android'e bağlı olmayan kurallar: ad temizleme, arama, izleme durumu. */

private val TR = Locale("tr")
private val HARF = mapOf('ı' to 'i', 'ğ' to 'g', 'ü' to 'u', 'ş' to 's', 'ö' to 'o', 'ç' to 'c', 'â' to 'a', 'î' to 'i', 'û' to 'u')

/** Türkçe karakter farkını yok sayan arama metni */
fun sade(s: String): String {
    val k = s.lowercase(TR)
    val b = StringBuilder(k.length)
    for (c in k) if (c != '\u0307') b.append(HARF[c] ?: c)
    return b.toString()
}

data class TemizAd(val ad: String, val yil: String)

private val PARANTEZ = Regex("""[\[({]([^\])}]*)[\])}]""")
private val YIL = Regex("""\s*((?:19|20)\d\d)\s*""")
private val ON_EK = Regex("""^\s*(?:[A-ZÇĞİÖŞÜ0-9+]{2,5}\s*[|:]|[A-Z]{2}\s+-)\s*""")
private val SON_YIL = Regex("""[\s.\-]+((?:19|20)\d\d)\s*$""")
private val KALITE = Regex("""(?iu)(^|\s)(tr dublaj|türkçe dublaj|4k|uhd|fhd|hdr|hd|1080p|720p|2160p|web-?dl|bluray|dublaj|altyaz[ıi]l[ıi]|dual)(?=\s|$)""")

/** "TR | Film Adı (2023) [4K]" gibi adlardan sade ad ve yıl çıkarır */
fun temizAd(n: String): TemizAd {
    val sinir = Calendar.getInstance().get(Calendar.YEAR) + 1
    var yil = ""
    val yilAl = { x: String ->
        SON_YIL.find(x)?.takeIf { it.groupValues[1].toInt() <= sinir }?.let { yil = it.groupValues[1]; x.removeRange(it.range) } ?: x
    }
    var s = PARANTEZ.replace(n) { m -> YIL.matchEntire(m.groupValues[1])?.let { " ${it.groupValues[1]} " } ?: " " }
    s = yilAl(ON_EK.replace(s, ""))
    s = KALITE.replace(s, " ")
    if (yil.isEmpty()) s = yilAl(s)
    s = s.trimEnd(' ', '|', '-', ':').replace(Regex("""\s+"""), " ").trim()
    return TemizAd(s.ifEmpty { n }, yil)
}

/** TMDB araması için aday; yanlış filmi göstermektense hiç göstermemek yeğlenir. */
class Aday(val no: String, val adlar: List<String>, val yil: String)

private fun duz(s: String) = sade(s).replace(Regex("[^a-z0-9]+"), " ").trim()

fun adaySec(l: List<Aday>, ad: String, yil: String): Aday? {
    val a = duz(ad)
    var iyi: Aday? = null
    var enYuksek = 0.99
    for (x in l) {
        val fark = if (yil.toIntOrNull() != null && x.yil.toIntOrNull() != null) abs(yil.toInt() - x.yil.toInt()) else null
        if (fark != null && fark > 1) continue
        val p = (if (x.adlar.any { duz(it) == a }) 2.0 else 0.0) + (if (fark != null) 1.5 - fark * 0.5 else 0.0)
        if (p > enYuksek) { enYuksek = p; iyi = x }
    }
    return iyi
}

class BolumDurumu(val metin: String, val yuzde: Int, val bitti: Boolean)

/** Bir bölümün ne kadarı izlendi */
fun bolumDurumu(izlendi: Boolean?, konum: Long, sure: Long, dk: Int): BolumDurumu {
    if (izlendi == null) return BolumDurumu(if (dk > 0) "$dk dk" else "İzlenmedi", 0, false)
    if (izlendi) return BolumDurumu("İzlendi" + if (dk > 0) " · $dk dk" else "", 100, true)
    val s = if (sure > 0) sure else dk * 60_000L
    val g = max(1L, konum / 60_000)
    if (s <= 0) return BolumDurumu("$g dk izledin", 0, false)
    val y = max(1, min(99, (100.0 * konum / s).roundToInt()))
    return BolumDurumu("$g / ${(s / 60_000.0).roundToInt()} dk izledin · %$y", y, false)
}

fun sezonOzeti(toplam: Int, biten: Int) = when (biten) {
    0 -> "$toplam bölüm"
    toplam -> "Bu sezonun hepsini izledin"
    else -> "$toplam bölümden $biten tanesini izledin"
}

fun kalanMetni(konum: Long, sure: Long) =
    if (sure > 0) "${max(1, ((sure - konum) / 60_000.0).roundToInt())} dk kaldı" else "Devam et"

private val BOLUM_ADI = Regex("""(?i)S\d+\s*E\d+\s*[-–:]?\s*(.*)$""")
fun bolumBasligi(no: Int, ham: String): String {
    val ad = BOLUM_ADI.find(ham)?.groupValues?.get(1) ?: ham
    return "$no. " + ad.trim().ifEmpty { "Bölüm $no" }
}

/** Kanal logosu yoksa gösterilecek iki harf */
fun basHarf(ad: String) = ad.replace(Regex("""^[^|:]{1,5}[|:]\s*"""), "").take(2).uppercase(TR)

/** Rapordan adres ve hesap bilgisini çıkarır */
fun gizle(s: String, gizli: List<String>): String {
    var r = s.replace(Regex("""(?i)https?://\S+"""), "[adres]")
    gizli.filter { it.length >= 3 }.forEach { r = r.replace(it, "[gizli]") }
    return r
}
