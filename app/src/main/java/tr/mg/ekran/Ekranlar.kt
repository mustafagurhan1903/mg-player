package tr.mg.ekran

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ALINAMADI = "Liste alınamadı. İnternetini kontrol et."

private fun marka() = buildAnnotatedString { withStyle(SpanStyle(Vurgu)) { append("MG") }; append(" Player") }

@Composable
fun Alan(deger: String, degis: (String) -> Unit, etiket: String, m: Modifier = Modifier, tip: KeyboardType = KeyboardType.Text, son: ImeAction = ImeAction.Next, gizli: Boolean = false, bitti: () -> Unit = {}, sag: (@Composable () -> Unit)? = null) =
    OutlinedTextField(
        deger, degis, m.fillMaxWidth(), label = { Text(etiket) }, singleLine = true, shape = RoundedCornerShape(14.dp), trailingIcon = sag,
        visualTransformation = if (gizli) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = tip, imeAction = son),
        keyboardActions = KeyboardActions(onDone = { bitti() }, onSearch = { bitti() }),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color(0xFF121922), focusedContainerColor = Color(0xFF121922), unfocusedLabelColor = Soluk)
    )

@Composable
fun GirisEkrani() {
    var sunucu by rememberSaveable { mutableStateOf("") }
    var ad by rememberSaveable { mutableStateOf("") }
    var sifre by remember { mutableStateOf("") }
    var goster by remember { mutableStateOf(false) }
    var bekle by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf("") }
    val is_ = rememberCoroutineScope()
    val gir = {
        if (!bekle) {
            if (sunucu.isBlank() || ad.isBlank() || sifre.isEmpty()) hata = "Üç alanı da doldur."
            else { bekle = true; hata = ""; is_.launch { hata = Depo.giris(sunucu, ad.trim(), sifre); bekle = false } }
        }
    }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp, 64.dp, 24.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(marka(), fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
        Text("Xtream hesabınla giriş yap", color = Soluk)
        Alan(sunucu, { sunucu = it }, "Sunucu adresi (http://sunucu:port)", tip = KeyboardType.Uri)
        Alan(ad, { ad = it }, "Kullanıcı adı")
        Alan(sifre, { sifre = it }, "Şifre", tip = KeyboardType.Password, son = ImeAction.Done, gizli = !goster, bitti = { gir() }) {
            TextButton({ goster = !goster }) { Text(if (goster) "Gizle" else "Göster") }
        }
        Dugme(if (bekle) "Bağlanıyor…" else "Giriş yap", Modifier.fillMaxWidth(), ana = true) { gir() }
        if (hata.isNotEmpty()) Text(hata, color = HataRengi)
    }
}

@Composable
private fun UstIkonlar(g: Gezgin) {
    IkonDugme(Simge.yildiz, "Favoriler") { g.git(Ekran.Favoriler) }
    IkonDugme(Simge.ayar, "Ayarlar") { g.git(Ekran.Ayarlar) }
}

@Composable
fun AnaSayfaEkrani(g: Gezgin) {
    LaunchedEffect(Unit) { Depo.yukle("m"); Depo.yukle("s"); Depo.yukle("l") }
    val yarim = Depo.yarimlar
    val film = Depo.kataloglar["m"]
    val dizi = Depo.kataloglar["s"]
    val yeniler = { y: Yukleme? -> (y as? Yukleme.Hazir)?.katalog?.hepsi?.sortedByDescending { it.eklenme }?.take(20).orEmpty() }
    val yeniFilm = remember(film) { yeniler(film) }
    val yeniDizi = remember(dizi) { yeniler(dizi) }
    val son = Depo.sonKanallar
    val durum = rememberLazyListState()
    val one = yarim.firstOrNull()
    val oneFilm = if (one == null) yeniFilm.firstOrNull() else null
    val afisVar = one != null || oneFilm != null
    val kaydi by remember { derivedStateOf { durum.firstVisibleItemIndex > 0 || durum.firstVisibleItemScrollOffset > 120 } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = durum, contentPadding = PaddingValues(bottom = 24.dp)) {
            if (afisVar) item(key = "afis") { BuyukAfis(g, one?.oge() ?: oneFilm!!, one) } else item(key = "bosluk") { Spacer(Modifier.height(56.dp)) }
            if (yarim.size > 1) item(key = "yarim") {
                Baslik("Diğer yarım kalanlar")
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(yarim.drop(1), key = { it.anahtar }) { y -> GenisKart(y.ad, y.altYazi, y.arka.ifEmpty { y.resim }, y.yuzde, { g.secenekler(y) }) { Depo.devamEt(g.c, y) } }
                }
            }
            if (yeniFilm.isNotEmpty()) item(key = "film") { AfisSatiri("Yeni eklenen filmler", yeniFilm) { g.ac(it) } }
            if (yeniDizi.isNotEmpty()) item(key = "dizi") { AfisSatiri("Yeni eklenen diziler", yeniDizi) { g.ac(it) } }
            if (son.isNotEmpty()) item(key = "son") {
                Baslik("Son izlediğin kanallar")
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(son, key = { it.anahtar }) { k -> GenisKart(k.ad, "", k.resim, 0f, null) { g.ac(k) } }
                }
            }
            if (film is Yukleme.Hata || dizi is Yukleme.Hata) item(key = "hata") { Mesaj(ALINAMADI, "Yeniden dene") { Depo.yukle("m"); Depo.yukle("s"); Depo.yukle("l") } }
            else if (film !is Yukleme.Hazir || dizi !is Yukleme.Hazir) item(key = "bekle") { Iskelet() }
        }
        UstCubuk("", m = Modifier.background(if (kaydi || !afisVar) Brush.verticalGradient(listOf(Zemin, Zemin)) else Brush.verticalGradient(listOf(Color(0xD90B0F14), Color.Transparent)))) {
            Text(marka(), Modifier.weight(1f, false), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            UstIkonlar(g)
        }
    }
}

@Composable
private fun BuyukAfis(g: Gezgin, o: Oge, y: Yarim?) {
    var arka by remember(o.anahtar) { mutableStateOf(o.arka.ifEmpty { o.resim }) }
    var alt by remember(o.anahtar) { mutableStateOf("") }
    LaunchedEffect(o.anahtar) {
        try {
            if (o.tur == "m") Depo.bilgi(o).let { b ->
                if (o.arka.isEmpty() && b.arka.isNotEmpty()) arka = b.arka
                alt = listOf(b.yil, if (o.puan >= 1) "Puan %.1f".format(o.puan) else "", b.turler).filter { it.isNotEmpty() }.joinToString(" · ")
            }
            TmdbBilgi.bilgi(g.c, o)?.let { z ->
                arka = z.afis.ifEmpty { z.arka }.ifEmpty { arka }
                alt = listOf(z.yil, if (z.puan >= 1) "Puan %.1f".format(z.puan) else "", z.turler).filter { it.isNotEmpty() }.joinToString(" · ")
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
    }
    val boy = (LocalConfiguration.current.screenHeightDp * 0.62f).coerceIn(360f, 560f).dp
    Box(Modifier.fillMaxWidth().height(boy).background(Yuzey)) {
        Resim(arka, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.25f to Color.Transparent, 0.62f to Color(0xD10B0F14), 0.96f to Zemin)))
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp, 0.dp, 16.dp, 10.dp)) {
            Text(if (y == null) "Yeni eklendi" else if (y.konum > 0) "Kaldığın yer" else "Sıradaki bölüm", color = Vurgu, fontWeight = FontWeight.SemiBold)
            Text(o.ad, fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(y?.altYazi ?: alt, Modifier.padding(top = 4.dp), color = Acik, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (y != null && y.yuzde > 0) Cubuk(y.yuzde, Modifier.padding(top = 12.dp).clip(CircleShape))
            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Dugme(if (y != null && y.konum > 0) "Devam et" else "Oynat", Modifier.weight(1f), ana = true, simge = Simge.oynat) { if (y != null) Depo.devamEt(g.c, y) else Depo.filmOynat(g.c, o, 0) }
                Spacer(Modifier.padding(5.dp))
                Dugme("Ayrıntılar", Modifier.weight(1f), simge = Simge.bilgi) { g.git(Ekran.Detay(o)) }
                if (y != null) IkonDugme(Simge.nokta, "Seçenekler") { g.secenekler(y) }
            }
        }
    }
}

@Composable
fun KatalogEkrani(g: Gezgin, tur: String, ad: String) = Column(Modifier.fillMaxSize()) {
    LaunchedEffect(Unit) { Depo.yukle(tur) }
    UstCubuk(ad) { UstIkonlar(g) }
    when (val y = Depo.kataloglar[tur]) {
        is Yukleme.Hazir ->
            if (y.katalog.kategoriler.isEmpty()) Mesaj("Bu hesapta içerik yok.")
            else LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(y.katalog.kategoriler, key = { it.id }) { k -> AfisSatiri(k.ad, k.ogeler, { g.git(Ekran.Izgara(k.ad, k.ogeler)) }) { g.ac(it) } }
            }
        Yukleme.Hata -> Mesaj(ALINAMADI, "Yeniden dene") { Depo.yukle(tur) }
        else -> Iskelet()
    }
}

@Composable
fun CanliEkrani(g: Gezgin) = Column(Modifier.fillMaxSize()) {
    LaunchedEffect(Unit) { Depo.yukle("l") }
    var secili by rememberSaveable { mutableStateOf("") }
    UstCubuk("Canlı TV") { UstIkonlar(g) }
    when (val y = Depo.kataloglar["l"]) {
        is Yukleme.Hazir -> {
            val fav = Depo.favoriler.filter { it.tur == "l" }
            val kats = (if (fav.isEmpty()) emptyList() else listOf(Kategori("*", "★ Favoriler", fav))) + y.katalog.kategoriler
            val k = kats.find { it.id == secili } ?: y.katalog.kategoriler.firstOrNull()
            LazyRow(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(kats, key = { it.id }) { x -> Cip(x.ad, x.id == k?.id) { secili = x.id } }
            }
            if (k == null) Mesaj("Bu hesapta kanal yok.")
            else {
                val durum = rememberLazyListState()
                var onceki by rememberSaveable { mutableStateOf(k.id) }
                LaunchedEffect(k.id) { if (onceki != k.id) { onceki = k.id; durum.scrollToItem(0) } }
                LazyColumn(state = durum, contentPadding = PaddingValues(bottom = 24.dp)) { items(k.ogeler, key = { it.id }) { o -> KanalSatiri(o) { Depo.kanalOynat(g.c, o, k.ogeler) } } }
            }
        }
        Yukleme.Hata -> Mesaj(ALINAMADI, "Yeniden dene") { Depo.yukle("l") }
        else -> Iskelet(true)
    }
}

@Composable
fun Cip(ad: String, secili: Boolean, is_: () -> Unit) = Box(
    Modifier.heightIn(min = 40.dp).clip(CircleShape).background(if (secili) Vurgu else Yuzey2).clickable(onClick = is_).padding(horizontal = 16.dp), contentAlignment = Alignment.Center
) { Text(ad, color = if (secili) VurguUstu else Color.White, maxLines = 1) }

@Composable
fun AramaEkrani(g: Gezgin) = Column(Modifier.fillMaxSize()) {
    LaunchedEffect(Unit) { listOf("m", "s", "l").forEach { Depo.yukle(it) } }
    var q by rememberSaveable { mutableStateOf("") }
    var son by remember { mutableStateOf<List<Oge>?>(null) }
    val odak = remember { FocusRequester() }
    val fm = LocalFocusManager.current
    val turler = listOf("m", "s", "l")
    val hazir = turler.count { Depo.kataloglar[it] is Yukleme.Hazir }
    val bekleyen = turler.any { Depo.kataloglar[it] is Yukleme.Bekliyor }
    LaunchedEffect(Unit) { if (q.isEmpty()) odak.requestFocus() }
    LaunchedEffect(q, hazir) {
        if (sade(q).trim().length < 2) { son = null; return@LaunchedEffect }
        delay(200)
        son = Depo.ara(q)
    }
    Alan(q, { q = it }, "Film, dizi veya kanal ara", Modifier.padding(16.dp, 8.dp).focusRequester(odak), son = ImeAction.Search, bitti = { fm.clearFocus() },
        sag = if (q.isEmpty()) null else ({ IkonDugme(Simge.kapat, "Temizle", renk = Soluk) { q = "" } }))
    val l = son
    when {
        l == null -> Mesaj("En az iki harf yaz.")
        l.isEmpty() && bekleyen -> Mesaj("Listeler yükleniyor…")
        l.isEmpty() && hazir == 0 -> Mesaj(ALINAMADI, "Yeniden dene") { turler.forEach { Depo.yukle(it) } }
        l.isEmpty() -> Mesaj("Sonuç bulunamadı.")
        else -> OgeListesi(g, l, "$q: ")
    }
}

@Composable
private fun OgeListesi(g: Gezgin, l: List<Oge>, on: String) = LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
    listOf("m" to "Filmler", "s" to "Diziler").forEach { (t, ad) ->
        val x = l.filter { it.tur == t }
        if (x.isNotEmpty()) item(key = t) { AfisSatiri(ad, x, { g.git(Ekran.Izgara(on + ad.lowercase(), x)) }) { g.ac(it) } }
    }
    val k = l.filter { it.tur == "l" }
    if (k.isNotEmpty()) {
        item(key = "l") { Baslik("Kanallar") }
        items(k, key = { it.anahtar }) { o -> KanalSatiri(o) { Depo.kanalOynat(g.c, o) } }
    }
}

@Composable
fun FavorilerEkrani(g: Gezgin) = Column(Modifier.fillMaxSize()) {
    UstCubuk("Favoriler", { g.geri() })
    val f = Depo.favoriler
    if (f.isEmpty()) Mesaj("Henüz favorin yok. Film, dizi veya kanalın yanındaki yıldıza dokun, buraya eklensin.") else OgeListesi(g, f, "Favori ")
}

@Composable
fun IzgaraEkrani(g: Gezgin, ad: String, l: List<Oge>) = Column(Modifier.fillMaxSize()) {
    UstCubuk(ad, { g.geri() })
    LazyVerticalGrid(GridCells.Adaptive(104.dp), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(l, key = { it.anahtar }) { o -> Afis(o) { g.ac(o) } }
    }
}
