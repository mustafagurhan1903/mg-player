package tr.mg.ekran

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

val Zemin = Color(0xFF0B0F14)
val Yuzey = Color(0xFF161F29)
val Yuzey2 = Color(0xFF22303D)
val Vurgu = Color(0xFFFFB238)
val VurguUstu = Color(0xFF14100A)
val Soluk = Color(0xFF9FB0BD)
val Acik = Color(0xFFCDD7DE)
val HataRengi = Color(0xFFFF8F7A)

object Simge {
    private fun yap(yol: String, dolu: Boolean = false) = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(PathParser().parsePathString(yol).toNodes(), fill = if (dolu) SolidColor(Color.White) else null, stroke = SolidColor(Color.White),
            strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()

    private const val YILDIZ = "M12 3l2.8 5.8l6.2 0.9l-4.5 4.4l1 6.3L12 17.4l-5.5 3l1 -6.3L3 9.7l6.2 -0.9z"
    val ev = yap("M3 11l9 -8l9 8v10h-6v-6H9v6H3z")
    val tv = yap("M3 7h18v13H3zM8 2l4 5l4 -5")
    val film = yap("M3 5h18v14H3zM8 5v14M16 5v14M3 12h5M16 12h5")
    val dizi = yap("M7 3h14v11H7zM3 8v11h14")
    val ara = yap("M10.5 4a6.5 6.5 0 1 0 0 13a6.5 6.5 0 0 0 0 -13zM15.5 15.5L21 21")
    val yildiz = yap(YILDIZ)
    val yildizDolu = yap(YILDIZ, true)
    val ayar = yap("M4 7h10M18 7h2M4 17h2M10 17h10M16 5v4M8 15v4")
    val geri = yap("M15 5l-7 7l7 7")
    val nokta = yap("M12 5v0.01M12 12v0.01M12 19v0.01")
    val oynat = yap("M7 4.5l12 7.5l-12 7.5z", true)
    val bilgi = yap("M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0 -18zM12 11v5M12 8v0.01")
    val tik = yap("M5 12.5l4.5 4.5L19 7.5")
    val fragman = yap("M3 6h18v12H3zM10 9.5l5 2.5l-5 2.5z")
    val kapat = yap("M6 6l12 12M18 6L6 18")
}

@Composable
fun Resim(url: String, m: Modifier, olcek: ContentScale = ContentScale.Crop) {
    if (url.isNotEmpty()) AsyncImage(model = url, contentDescription = null, modifier = m, contentScale = olcek)
}

@Composable
fun Cubuk(oran: Float, m: Modifier = Modifier, renk: Color = Vurgu, zemin: Color = Color(0x40FFFFFF)) {
    Box(m.fillMaxWidth().height(4.dp).background(zemin)) { Box(Modifier.fillMaxWidth(oran.coerceIn(0f, 1f)).height(4.dp).background(renk)) }
}

/** Basınca hafifçe küçülen dokunma alanı */
@Composable
fun Modifier.basilir(is_: () -> Unit): Modifier {
    val k = remember { MutableInteractionSource() }
    val basili by k.collectIsPressedAsState()
    return this.scale(if (basili) 0.97f else 1f).clickable(k, null, onClick = is_)
}

@Composable
fun Dugme(ad: String, m: Modifier = Modifier, ana: Boolean = false, simge: ImageVector? = null, oran: Float = 0f, etkin: Boolean = true, is_: () -> Unit) {
    val yazi = if (ana) VurguUstu else Color.White
    Box(
        m.heightIn(min = 50.dp).basilir { if (etkin) is_() }.clip(RoundedCornerShape(25.dp)).background(if (ana) Vurgu else Yuzey2),
        contentAlignment = Alignment.Center
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (simge != null) { Icon(simge, null, Modifier.size(20.dp), tint = yazi); Spacer(Modifier.width(8.dp)) }
            Text(ad, color = yazi, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (oran > 0) Cubuk(oran, Modifier.align(Alignment.BottomCenter), VurguUstu, Color(0x4014100A))
    }
}

@Composable
fun IkonDugme(s: ImageVector, etiket: String, m: Modifier = Modifier, renk: Color = Color.White, is_: () -> Unit) =
    IconButton(is_, m.size(48.dp)) { Icon(s, etiket, tint = renk) }

@Composable
fun YildizDugme(o: Oge, m: Modifier = Modifier) {
    val f = Depo.favori(o)
    IkonDugme(if (f) Simge.yildizDolu else Simge.yildiz, if (f) "Favorilerden çıkar" else "Favorilere ekle", m, if (f) Vurgu else Color.White) { Depo.favoriDegistir(o) }
}

@Composable
fun UstCubuk(baslik: String, geri: (() -> Unit)? = null, m: Modifier = Modifier, sag: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}) {
    Row(m.fillMaxWidth().height(56.dp).padding(start = if (geri == null) 16.dp else 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (geri != null) IkonDugme(Simge.geri, "Geri", is_ = geri)
        if (baslik.isNotEmpty()) Text(baslik, Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        sag()
    }
}

@Composable
fun Baslik(ad: String, sag: String = "", is_: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (is_ != null) Modifier.clickable(onClick = is_) else Modifier).heightIn(min = 48.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(ad, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sag.isNotEmpty()) Text(sag, color = Soluk, fontSize = 14.sp)
    }
}

private val KOSE = RoundedCornerShape(12.dp)

@Composable
fun Afis(o: Oge, m: Modifier = Modifier, is_: () -> Unit) {
    Box(m.aspectRatio(2f / 3f).basilir(is_).clip(KOSE).background(Yuzey2)) {
        Text(o.ad, Modifier.padding(10.dp), color = Acik, fontSize = 14.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
        Resim(o.resim, Modifier.fillMaxSize())
        if (o.puan >= 1) Text("%.1f".format(o.puan), Modifier.padding(8.dp).background(Color(0xC705080B), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 1.dp),
            color = Vurgu, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun GenisKart(ad: String, alt: String, resim: String, oran: Float, secenek: (() -> Unit)?, is_: () -> Unit) {
    Box(Modifier.width(208.dp).height(117.dp).basilir(is_).clip(KOSE).background(Yuzey2)) {
        Resim(resim, Modifier.fillMaxSize())
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF205080B)))).padding(10.dp, 30.dp, 10.dp, 9.dp)) {
            Text(ad, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (alt.isNotEmpty()) Text(alt, color = Soluk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (oran > 0) Cubuk(oran, Modifier.align(Alignment.BottomCenter))
        if (secenek != null) Box(Modifier.align(Alignment.TopEnd).background(Brush.radialGradient(listOf(Color(0xB305080B), Color.Transparent)))) { IkonDugme(Simge.nokta, "Seçenekler", is_ = secenek) }
    }
}

@Composable
fun AfisSatiri(ad: String, l: List<Oge>, tumu: (() -> Unit)? = null, sec: (Oge) -> Unit) = Column {
    Baslik(ad, if (tumu != null) "Tümü (${l.size})" else "", tumu)
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(if (tumu != null) l.take(20) else l, key = { it.anahtar }) { o -> Afis(o, Modifier.width(118.dp)) { sec(o) } }
    }
}

@Composable
fun KanalSatiri(o: Oge, is_: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = is_).heightIn(min = 64.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(60.dp, 42.dp).clip(RoundedCornerShape(8.dp)).background(Yuzey2), contentAlignment = Alignment.Center) {
            var yuklendi by remember(o.id) { mutableStateOf(false) }
            if (!yuklendi) Text(basHarf(o.ad), color = Soluk, fontWeight = FontWeight.Bold)
            if (o.resim.isNotEmpty()) AsyncImage(o.resim, null, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit, onSuccess = { yuklendi = true })
        }
        Spacer(Modifier.width(14.dp))
        Text(o.ad, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        YildizDugme(o)
    }
}

@Composable
fun Mesaj(metin: String, dugme: String = "", is_: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(24.dp, 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(metin, color = Soluk, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (dugme.isNotEmpty()) { Spacer(Modifier.height(18.dp)); Dugme(dugme, is_ = is_) }
    }
}

/** Liste yüklenirken boş kutular */
@Composable
fun Iskelet(kanal: Boolean = false) = Column(Modifier.padding(start = 16.dp)) {
    if (kanal) repeat(9) { Box(Modifier.padding(end = 16.dp, top = 8.dp).fillMaxWidth().height(48.dp).background(Yuzey, KOSE)) }
    else repeat(3) {
        Box(Modifier.padding(top = 24.dp, bottom = 14.dp).size(150.dp, 20.dp).background(Yuzey, CircleShape))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { repeat(3) { Box(Modifier.size(118.dp, 177.dp).background(Yuzey, KOSE)) } }
    }
}
