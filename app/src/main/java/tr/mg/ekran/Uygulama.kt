package tr.mg.ekran

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

sealed class Ekran {
    class Detay(val oge: Oge) : Ekran()
    class Izgara(val ad: String, val liste: List<Oge>) : Ekran()
    object Favoriler : Ekran()
    object Ayarlar : Ekran()
    object TmdbAyari : Ekran()
    object AltyaziEklentileri : Ekran()
}

class Soru(val baslik: String, val secenekler: List<Pair<String, () -> Unit>>)

/** Açık ekranlar ve soru penceresi */
class Gezgin(val c: MainActivity) {
    class Kat(val no: Int, val ekran: Ekran)
    val yigin = mutableStateListOf<Kat>()
    var soru by mutableStateOf<Soru?>(null)
    private var sayac = 0

    fun git(e: Ekran) { yigin.add(Kat(++sayac, e)) }
    fun geri() { if (yigin.isNotEmpty()) yigin.removeAt(yigin.lastIndex) }
    fun sor(baslik: String, vararg s: Pair<String, () -> Unit>) { soru = Soru(baslik, s.toList()) }
    fun bildir(m: String) = Toast.makeText(c, m, Toast.LENGTH_SHORT).show()
    fun siteAc(adres: String) { try { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adres))) } catch (_: Exception) { bildir("Açılamadı") } }
    fun ac(o: Oge) { if (o.tur == "l") Depo.kanalOynat(c, o) else git(Ekran.Detay(o)) }
    fun secenekler(y: Yarim) = sor(y.ad, "Ayrıntıları aç" to { git(Ekran.Detay(y.oge())) }, "Bu listeden kaldır" to { Depo.sil(y.anahtar) }, "Vazgeç" to {})
}

@Composable
fun Uygulama(c: MainActivity) {
    val g = remember { Gezgin(c) }
    MaterialTheme(darkColorScheme(primary = Vurgu, onPrimary = VurguUstu, background = Zemin, surface = Zemin, onSurface = Color.White, surfaceContainerHigh = Yuzey, outline = Color(0xFF34465A))) {
        Surface(Modifier.fillMaxSize(), color = Zemin, contentColor = Color.White) {
            if (Depo.hesap == null) GirisEkrani() else Cerceve(g)
            g.soru?.let { s ->
                AlertDialog(onDismissRequest = { g.soru = null }, confirmButton = {}, title = { Text(s.baslik, fontSize = 18.sp) }, text = {
                    Column { s.secenekler.forEach { (ad, is_) -> Dugme(ad, Modifier.fillMaxWidth().padding(top = 8.dp)) { g.soru = null; is_() } } }
                })
            }
        }
    }
}

private val SEKMELER = listOf("Ana sayfa" to Simge.ev, "Canlı TV" to Simge.tv, "Filmler" to Simge.film, "Diziler" to Simge.dizi, "Ara" to Simge.ara)

@Composable
private fun Cerceve(g: Gezgin) {
    var sekme by rememberSaveable { mutableIntStateOf(0) }
    val tutucu = rememberSaveableStateHolder()
    BackHandler(sekme != 0 && g.yigin.isEmpty()) { sekme = 0 }
    BackHandler(g.yigin.isNotEmpty()) { g.geri() }
    val ust = g.yigin.lastOrNull()
    val derinlik = g.yigin.size
    AnimatedContent(
        targetState = Triple(ust?.no ?: 0, ust?.ekran, derinlik), contentKey = { it.first }, label = "ekran",
        transitionSpec = {
            if (targetState.third >= initialState.third) (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 14 }) togetherWith fadeOut(tween(120))
            else fadeIn(tween(160)) togetherWith (fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 14 })
        }
    ) { (no, ekran, _) ->
        tutucu.SaveableStateProvider("kat$no") {
            if (ekran == null) Sekmeler(g, sekme) { sekme = it }
            else Box(Modifier.fillMaxSize().background(Zemin)) {
                when (ekran) {
                    is Ekran.Detay -> DetayEkrani(g, ekran.oge)
                    is Ekran.Izgara -> IzgaraEkrani(g, ekran.ad, ekran.liste)
                    Ekran.Favoriler -> FavorilerEkrani(g)
                    Ekran.Ayarlar -> AyarlarEkrani(g)
                    Ekran.TmdbAyari -> TmdbEkrani(g)
                    Ekran.AltyaziEklentileri -> EklentilerEkrani(g)
                }
            }
        }
    }
}

@Composable
private fun Sekmeler(g: Gezgin, secili: Int, sec: (Int) -> Unit) = Column(Modifier.fillMaxSize().background(Zemin)) {
    val tutucu = rememberSaveableStateHolder()
    Box(Modifier.weight(1f)) {
        tutucu.SaveableStateProvider(secili) {
            when (secili) {
                0 -> AnaSayfaEkrani(g)
                1 -> CanliEkrani(g)
                2 -> KatalogEkrani(g, "m", "Filmler")
                3 -> KatalogEkrani(g, "s", "Diziler")
                else -> AramaEkrani(g)
            }
        }
    }
    Row(Modifier.fillMaxWidth().background(Color(0xFF121922)).height(68.dp)) {
        SEKMELER.forEachIndexed { i, (ad, simge) ->
            val s = i == secili
            Column(Modifier.weight(1f).selectable(s, role = Role.Tab) { sec(i) }.padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(54.dp, 30.dp).background(if (s) Vurgu else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(simge, null, tint = if (s) VurguUstu else Soluk)
                }
                Text(ad, Modifier.padding(top = 2.dp), fontSize = 12.sp, color = if (s) Color.White else Soluk, fontWeight = if (s) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
            }
        }
    }
}
