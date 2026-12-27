package tr.mg.ekran

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun Sayfa(g: Gezgin, ad: String, ic: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize()) {
    UstCubuk(ad, { g.geri() })
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = ic)
}

@Composable
private fun Kutu(m: Modifier = Modifier, ic: @Composable ColumnScope.() -> Unit) =
    Column(m.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Yuzey).padding(16.dp, 14.dp), content = ic)

@Composable
private fun BaglantiKutusu(ad: String, durum: String, is_: () -> Unit) = Kutu(Modifier.basilir(is_)) {
    Text(ad, fontWeight = FontWeight.SemiBold)
    Text(durum, color = Soluk, fontSize = 14.sp)
}

private fun sn(ms: Long) = String.format(Locale("tr"), "%.1f sn", ms / 1000.0)

@Composable
fun AyarlarEkrani(g: Gezgin) = Sayfa(g, "Ayarlar") {
    val c = g.c
    val is_ = rememberCoroutineScope()
    var hesap by remember { mutableStateOf("Hesap bilgisi alınıyor…") }
    LaunchedEffect(Unit) {
        val u = Depo.hesapBilgisi()
        hesap = if (u == null) "Hesap bilgisi alınamadı." else {
            val t = u.metin("exp_date").toLongOrNull()
            "Abonelik bitişi: " + (if (t == null) "belirtilmemiş" else SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date(t * 1000))) +
                u.metin("max_connections").let { if (it.isEmpty()) "" else " · Aynı anda izleme hakkı: $it" }
        }
    }
    val kaydet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u: Uri? ->
        if (u != null) is_.launch {
            val tamam = withContext(Dispatchers.IO) { runCatching { c.contentResolver.openOutputStream(u, "wt")!!.use { it.write(Depo.yedek().toByteArray()) } }.isSuccess }
            g.bildir(if (tamam) "Yedek kaydedildi" else "Yedek kaydedilemedi")
        }
    }
    val yukle = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? ->
        if (u != null) is_.launch {
            val metin = withContext(Dispatchers.IO) { runCatching { c.contentResolver.openInputStream(u)!!.use { it.bufferedReader().readText() } }.getOrNull() }
            val n = runCatching { Depo.yedektenYukle(metin!!) }.getOrNull()
            g.bildir(if (n == null) "Bu dosya MG Player yedeği değil" else if (n == 0) "Yeni kayıt yok, her şey güncel" else "$n kayıt geri yüklendi")
        }
    }

    Text(hesap, color = Vurgu)
    val o = remember { c.getSharedPreferences("parca", Context.MODE_PRIVATE).getString("olcum", null)?.let { runCatching { JSONObject(it) }.getOrNull() } }
    if (o != null) Kutu {
        Text("Son videonun açılışı: ${sn(o.optLong("toplam"))}", fontWeight = FontWeight.SemiBold)
        Text("Sunucunun yanıt vermesi: ${sn(o.optLong("yanit"))}", color = Soluk)
        Text("Yükleme ve ilk görüntü: ${sn(maxOf(0L, o.optLong("toplam") - o.optLong("yanit")))}", color = Soluk)
        Text("Açılıştaki indirme hızı: " + String.format(Locale("tr"), "%.1f Mbps", o.optDouble("mbps", 0.0)), color = Soluk)
    }
    BaglantiKutusu("Türkçe film bilgileri (TMDB)", if (Anahtarlar.oku(c, Anahtarlar.TMDB) != null) "✓ Açık" else "Kapalı, anahtar girilmedi") { g.git(Ekran.TmdbAyari) }
    BaglantiKutusu("Altyazı eklentileri", Eklentiler.hepsi(c).joinToString { it.ad }.ifEmpty { "Eklenti yok" }) { g.git(Ekran.AltyaziEklentileri) }
    val tam = Modifier.fillMaxWidth()
    Dugme("Listeleri yenile", tam) { Depo.listeleriYenile(); g.bildir("Listeler yeniden indiriliyor") }
    Dugme("Yedek al", tam) { kaydet.launch("MG-Player-yedek.json") }
    Dugme("Yedekten geri yükle", tam) { yukle.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
    Dugme("Hata raporunu paylaş", tam) {
        c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "MG Player hata raporu").putExtra(Intent.EXTRA_TEXT, Rapor.metin()), "Raporu paylaş"))
    }
    Dugme("İzleme geçmişini sil", tam) { g.sor("Kaldığın yerler, izlenen bölümler ve son kanallar silinsin mi?", "Vazgeç" to {}, "Sil" to { Depo.gecmisiSil(); g.bildir("İzleme geçmişi silindi") }) }
    Dugme("TV görünümüne geç", tam) { g.sor("Bu görünüm kumanda içindir. Geri dönmek için TV görünümündeki Ayarlar'ı kullanırsın.", "Vazgeç" to {}, "Geç" to { Gorunum.sec(c, true); c.recreate() }) }
    Dugme("Hesaptan çık", tam) { g.sor("Hesaptan çıkılsın mı? Bu hesabın favorileri ve kaldığın yerler cihazda kalır.", "Vazgeç" to {}, "Çık" to { while (g.yigin.isNotEmpty()) g.geri(); Depo.cikis() }) }
    BaglantiKutusu("Sürüm ${BuildConfig.VERSION_NAME}", "Yeni sürüme GitHub'da bak") { g.siteAc("https://github.com/mustafagurhan1903/mg-player/releases/latest") }
    Text("Hata raporunda sunucu adresin, kullanıcı adın ve şifren yer almaz. Yedekte de hesap bilgisi yoktur.", color = Soluk, fontSize = 12.sp)
    Text("Film ve dizi bilgileri TMDB'den gelir. Bu uygulama TMDB API'sini kullanır, ancak TMDB tarafından onaylanmış veya sertifikalandırılmış değildir. Altyazılar eklediğin eklentilerden gelir.", color = Soluk, fontSize = 12.sp)
}

@Composable
fun TmdbEkrani(g: Gezgin) = Sayfa(g, "Türkçe film bilgileri") {
    val c = g.c
    val is_ = rememberCoroutineScope()
    val kayitli = Anahtarlar.oku(c, Anahtarlar.TMDB) != null
    var v by remember { mutableStateOf("") }
    var hata by remember { mutableStateOf("") }
    var bekle by remember { mutableStateOf(false) }
    Text("Türkçe özet, büyük afişler, oyuncular, fragman ve listendeki benzer yapımlar.", color = Acik)
    listOf("Aşağıdaki düğmeyle TMDB'yi aç, ücretsiz üye ol ve giriş yap.", "API sayfasında kişisel kullanım için anahtar iste.", "Verilen \"API Key\" metnini kopyalayıp buraya yapıştır.")
        .forEachIndexed { i, a -> Text("${i + 1}. $a", color = Acik) }
    Dugme("Siteyi aç", Modifier.fillMaxWidth()) { g.siteAc("https://www.themoviedb.org/settings/api") }
    Alan(v, { v = it }, if (kayitli) "Kayıtlı. Yenisini yapıştırabilirsin" else "API anahtarını yapıştır", son = ImeAction.Done)
    Dugme(if (bekle) "Deneniyor…" else "Kaydet", Modifier.fillMaxWidth(), ana = true, etkin = !bekle) {
        if (v.isBlank()) hata = "Önce anahtarı yapıştır."
        else {
            bekle = true; hata = ""
            is_.launch {
                hata = withContext(Dispatchers.IO) {
                    val eski = Anahtarlar.oku(c, Anahtarlar.TMDB).orEmpty()
                    try {
                        Anahtarlar.yaz(c, Anahtarlar.TMDB, v)
                        Tmdb.al(c, "/configuration", emptyMap()).close()
                        ""
                    } catch (e: Exception) {
                        Anahtarlar.yaz(c, Anahtarlar.TMDB, eski)
                        if (e is HttpHatasi && (e.kod == 401 || e.kod == 403)) "Servis bu anahtarı kabul etmedi. Eksiksiz kopyaladığından emin ol."
                        else "Servise ulaşılamadı${if (e is HttpHatasi) " (HTTP ${e.kod})" else ""}. Biraz sonra yeniden dene."
                    }
                }
                bekle = false
                if (hata.isEmpty()) { TmdbBilgi.temizle(); g.bildir("Anahtar çalışıyor, kaydedildi"); g.geri() }
            }
        }
    }
    if (hata.isNotEmpty()) Text(hata, color = HataRengi)
    if (kayitli) Dugme("Anahtarı sil", Modifier.fillMaxWidth()) { Anahtarlar.yaz(c, Anahtarlar.TMDB, ""); TmdbBilgi.temizle(); g.bildir("Anahtar silindi"); g.geri() }
}

@Composable
fun EklentilerEkrani(g: Gezgin) = Sayfa(g, "Altyazı eklentileri") {
    val c = g.c
    val is_ = rememberCoroutineScope()
    var l by remember { mutableStateOf(Eklentiler.hepsi(c)) }
    var v by remember { mutableStateOf("") }
    var hata by remember { mutableStateOf("") }
    var bekle by remember { mutableStateOf(false) }
    Text("Videoda Türkçe altyazı yoksa oynatıcıdaki Ses ve altyazı bölümünden bu eklentilerde arayabilirsin.", color = Acik)
    l.forEachIndexed { i, e ->
        Kutu {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(e.ad, fontWeight = FontWeight.SemiBold); Text(Uri.parse(e.kok).host.orEmpty(), color = Soluk, fontSize = 13.sp) }
                TextButton({ g.sor("${e.ad} kaldırılsın mı?", "Vazgeç" to {}, "Kaldır" to { Eklentiler.sil(c, i); l = Eklentiler.hepsi(c) }) }) { Text("Kaldır") }
            }
        }
    }
    Text("Stremio altyazı eklentisi ekle", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    Alan(v, { v = it }, "https://…/manifest.json", tip = KeyboardType.Uri, son = ImeAction.Done)
    Dugme(if (bekle) "Kontrol ediliyor…" else "Ekle", Modifier.fillMaxWidth(), ana = true, etkin = !bekle) {
        if (v.isBlank()) hata = "Önce eklenti bağlantısını yapıştır."
        else {
            bekle = true; hata = ""
            is_.launch {
                hata = withContext(Dispatchers.IO) { try { Eklentiler.ekle(c, v) } catch (_: Exception) { "Eklentiye ulaşılamadı. Bağlantıyı kontrol et." } }
                bekle = false
                if (hata.isEmpty()) { v = ""; l = Eklentiler.hepsi(c); g.bildir("Eklenti eklendi") }
            }
        }
    }
    if (hata.isNotEmpty()) Text(hata, color = HataRengi)
    Text("Eklentilerin yalnızca altyazıları kullanılır.", color = Soluk, fontSize = 12.sp)
}
