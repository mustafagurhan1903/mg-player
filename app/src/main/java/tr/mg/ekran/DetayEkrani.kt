package tr.mg.ekran

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

@Composable
fun DetayEkrani(g: Gezgin, ilk: Oge) {
    var b by remember { mutableStateOf<Bilgi?>(null) }
    var z by remember { mutableStateOf<Zengin?>(null) }
    var hata by remember { mutableStateOf(false) }
    var deneme by remember { mutableIntStateOf(0) }
    var benzer by remember { mutableStateOf<List<Oge>>(emptyList()) }
    val sezonlar = remember { mutableStateMapOf<Int, Map<Int, JSONObject>>() }
    var secili by rememberSaveable { mutableIntStateOf(-1) }

    LaunchedEffect(ilk.anahtar, deneme) {
        hata = false
        try { b = Depo.bilgi(ilk) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { hata = true }
        try {
            z = TmdbBilgi.bilgi(g.c, ilk, b?.tmdb.orEmpty())
            z?.let { benzer = TmdbBilgi.listedekiler(ilk, it) }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { /* sağlayıcının bilgisi kalır */ }
    }

    val yarim = Depo.yarim(ilk)
    val arka = z?.arka.orEmpty().ifEmpty { b?.arka.orEmpty() }.ifEmpty { ilk.arka }.ifEmpty { ilk.resim }
    val o = ilk.copy(arka = arka, resim = ilk.resim.ifEmpty { b?.kapak.orEmpty() })
    val bolumler = remember(b, sezonlar.toMap()) { b?.bolumler.orEmpty().map { TmdbBilgi.birlestir(it, sezonlar[it.sezon]?.get(it.no)) } }
    val sezon = if (secili >= 0) secili else bolumler.find { it.id == yarim?.id }?.sezon ?: bolumler.firstOrNull()?.sezon ?: 1
    LaunchedEffect(z?.no, sezon, bolumler.isEmpty()) { z?.let { if (ilk.tur == "s" && bolumler.isNotEmpty() && sezon !in sezonlar) sezonlar[sezon] = TmdbBilgi.sezon(g.c, it.no, sezon) } }
    val sezondakiler = bolumler.filter { it.sezon == sezon }
    val yan = Modifier.padding(horizontal = 16.dp)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "kapak") {
            Box(Modifier.fillMaxWidth().height(290.dp).background(Yuzey)) {
                Resim(arka, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.2f to Color.Transparent, 1f to Zemin)))
                IkonDugme(Simge.geri, "Geri", Modifier.padding(8.dp).background(Color(0x9905080B), CircleShape)) { g.geri() }
                YildizDugme(o, Modifier.align(Alignment.TopEnd).padding(8.dp).background(Color(0x9905080B), CircleShape))
            }
        }
        item(key = "ust") {
            Column(yan.offset(y = (-50).dp)) {
                Text(ilk.ad, fontSize = 31.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
                val puan = z?.puan?.takeIf { it >= 1 } ?: ilk.puan
                val dk = b?.dk?.takeIf { it > 0 } ?: z?.dk ?: 0
                Text(
                    listOf(z?.yil.orEmpty().ifEmpty { b?.yil.orEmpty() }.ifEmpty { ilk.yil }, if (puan >= 1) "Puan %.1f".format(puan) else "",
                        if (ilk.tur == "m" && dk > 0) "$dk dk" else "", z?.turler.orEmpty().ifEmpty { b?.turler.orEmpty() }).filter { it.isNotEmpty() }.joinToString(" · "),
                    Modifier.padding(top = 6.dp, bottom = 14.dp), color = Vurgu
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val tam = Modifier.fillMaxWidth()
                    if (ilk.tur == "m") {
                        if (yarim != null) {
                            Dugme("Devam et · ${kalanMetni(yarim.konum, yarim.sure)}", tam, true, Simge.oynat, yarim.yuzde) { Depo.filmOynat(g.c, o, yarim.konum) }
                            Dugme("Baştan başlat", tam) { Depo.filmOynat(g.c, o, 0) }
                        } else Dugme("Oynat", tam, true, Simge.oynat) { Depo.filmOynat(g.c, o, 0) }
                    } else if (bolumler.isNotEmpty()) {
                        val i = bolumler.indexOfFirst { it.id == yarim?.id }
                        if (yarim != null && i >= 0) Dugme((if (yarim.konum > 0) "Devam et · " else "Sıradaki bölüm · ") + yarim.bolumAdi, tam, true, Simge.oynat, yarim.yuzde) { Depo.bolumOynat(g.c, o, bolumler, i, yarim.konum) }
                        else Dugme("İlk bölümü oynat", tam, true, Simge.oynat) { Depo.bolumOynat(g.c, o, bolumler, 0, 0) }
                    }
                    z?.fragman?.takeIf { it.isNotEmpty() }?.let { f -> Dugme("Fragmanı izle", tam, simge = Simge.fragman) { g.siteAc("https://www.youtube.com/watch?v=$f") } }
                }
                if (hata) Mesaj("Ayrıntılar alınamadı.", "Yeniden dene") { deneme++ }
                val ozet = z?.ozet.orEmpty().ifEmpty { b?.ozet.orEmpty() }.ifEmpty { ilk.ozet }
                if (ozet.isNotEmpty()) Text(ozet, Modifier.padding(top = 14.dp), color = Acik)
                val kadro = b?.oyuncular.orEmpty()
                if (z?.oyuncular.isNullOrEmpty() && kadro.isNotEmpty()) Text("Oyuncular: $kadro", Modifier.padding(top = 10.dp), color = Soluk, fontSize = 14.sp)
            }
        }
        z?.oyuncular?.takeIf { it.isNotEmpty() }?.let { l ->
            item(key = "oyuncu") {
                Column(Modifier.offset(y = (-34).dp)) {
                    Baslik("Oyuncular")
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(l) { OyuncuKarti(it) } }
                }
            }
        }
        if (ilk.tur == "s" && !hata) {
            if (b == null) item(key = "bekle") { Iskelet(true) }
            else if (bolumler.isEmpty()) item(key = "bos") { Mesaj("Bu dizide henüz bölüm yok.") }
            else {
                item(key = "sezon") {
                    LazyRow(Modifier.offset(y = (-16).dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bolumler.map { it.sezon }.distinct()) { s -> Cip("Sezon $s", s == sezon) { secili = s } }
                    }
                }
                item(key = "ozet") {
                    val biten = sezondakiler.count { Depo.durum(it).bitti }
                    Column(yan.padding(bottom = 12.dp)) {
                        Text(sezonOzeti(sezondakiler.size, biten), color = Soluk)
                        if (biten > 0) Cubuk(biten.toFloat() / sezondakiler.size, Modifier.padding(top = 8.dp).clip(CircleShape))
                    }
                }
                items(sezondakiler, key = { "b" + it.id }) { x ->
                    val burada = yarim?.id == x.id
                    BolumKarti(x, Depo.durum(x), if (!burada) "" else if (yarim!!.konum > 0) "Kaldığın bölüm" else "Sıradaki bölüm") {
                        val e = Depo.kayitlar["e:${x.id}"]
                        Depo.bolumOynat(g.c, o, bolumler, bolumler.indexOfFirst { it.id == x.id }, if (e != null && !e.optBoolean("done")) e.optLong("pos") else 0)
                    }
                }
            }
        }
        if (benzer.isNotEmpty()) item(key = "benzer") { AfisSatiri("Buna benzer", benzer) { g.git(Ekran.Detay(it)) } }
    }
}

@Composable
private fun OyuncuKarti(o: Oyuncu) = Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.size(76.dp).clip(CircleShape).background(Yuzey2), contentAlignment = Alignment.Center) {
        Text(o.ad.take(1), color = Soluk, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Resim(o.resim, Modifier.fillMaxSize())
    }
    Text(o.ad, Modifier.padding(top = 6.dp), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    Text(o.rol, color = Soluk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun BolumKarti(b: Bolum, d: BolumDurumu, etiket: String, is_: () -> Unit) {
    val kose = RoundedCornerShape(16.dp)
    val burada = etiket.isNotEmpty()
    Column(
        Modifier.padding(16.dp, 0.dp, 16.dp, 8.dp).fillMaxWidth().basilir(is_).clip(kose).background(if (burada) Color(0xFF2A2417) else Yuzey)
            .then(if (burada) Modifier.border(1.dp, Vurgu.copy(alpha = 0.55f), kose) else Modifier).padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(124.dp, 70.dp).clip(RoundedCornerShape(10.dp)).background(Yuzey2), contentAlignment = Alignment.Center) {
                Text("${b.no}", color = Soluk, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Resim(b.resim, Modifier.fillMaxSize())
                if (d.bitti) Box(Modifier.fillMaxSize().background(Color(0x9905080B)), contentAlignment = Alignment.Center) { Icon(Simge.tik, "İzlendi", Modifier.size(30.dp), tint = Vurgu) }
                if (d.yuzde > 0) Cubuk(d.yuzde / 100f, Modifier.align(Alignment.BottomCenter))
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                if (burada) Text(etiket, color = Vurgu, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(bolumBasligi(b.no, b.ad), color = if (d.bitti) Soluk else Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(d.metin, color = if (d.yuzde > 0 && !d.bitti) Vurgu else Soluk, fontSize = 13.sp)
            }
        }
        if (burada && b.ozet.isNotEmpty()) Text(b.ozet, Modifier.padding(top = 10.dp), color = Acik, fontSize = 13.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
    }
}
