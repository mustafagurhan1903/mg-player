package tr.mg.ekran

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import kotlin.concurrent.thread

/** Arayüzü gösterir. Hesap bilgisi arayüze hiç verilmez; sunucu çağrıları burada yapılır. */
class MainActivity : Activity() {
    private var web: WebView? = null
    private var uzunBasildi = false
    private var okBasili = false
    private var tv = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        tv = Gorunum.tv(this)
        if (tv) window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        else {
            window.statusBarColor = Color.rgb(11, 15, 20)
            window.navigationBarColor = Color.rgb(18, 25, 34)
        }
        requestedOrientation = when {
            tv -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            resources.configuration.smallestScreenWidthDp >= 600 -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        val w = try {
            WebView(this)
        } catch (e: Exception) {
            setContentView(TextView(this).apply {
                text = "Bu cihazda Android System WebView yok ya da kapalı. Play Store'dan yükleyip uygulamayı yeniden aç."
                textSize = 22f
                setPadding(80, 80, 80, 80)
            })
            return
        }
        web = w
        w.setBackgroundColor(Color.rgb(11, 15, 20))
        w.settings.apply {
            javaScriptEnabled = true
            minimumFontSize = 1
            minimumLogicalFontSize = 1
            textZoom = 100
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        w.isVerticalScrollBarEnabled = false
        w.isHorizontalScrollBarEnabled = false
        w.addJavascriptInterface(Kopru(), "Native")
        w.webViewClient = Istemci()
        setContentView(w)
        w.loadUrl("http://$ALAN/${if (tv) "tv" else "telefon"}.html")
    }

    override fun onResume() {
        super.onResume()
        web?.onResume()
        js("window.oynaticidanDonus&&oynaticidanDonus()")
    }

    override fun onPause() {
        web?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        web?.destroy()
        web = null
        super.onDestroy()
    }

    private fun js(kod: String) { web?.evaluateJavascript(kod, null) }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (web == null) return super.dispatchKeyEvent(e)
        val basti = e.action == KeyEvent.ACTION_DOWN
        if (!tv) {
            if (e.keyCode == KeyEvent.KEYCODE_BACK) {
                if (!basti && !e.isCanceled) js("key('back')")
                return true
            }
            // Kumandayla açılan ama kendini TV olarak tanıtmayan kutular
            if (e.keyCode == KeyEvent.KEYCODE_DPAD_CENTER && basti && !Gorunum.secildi(this) &&
                e.device?.let { !it.isVirtual && it.supportsSource(InputDevice.SOURCE_DPAD) } == true
            ) {
                Gorunum.sec(this, true)
                recreate()
                return true
            }
            return super.dispatchKeyEvent(e)
        }
        when (e.keyCode) {
            // OK: kısa basış bırakınca, uzun basış tutarken çalışır
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A -> {
                if (basti) {
                    if (e.repeatCount == 0) { okBasili = true; uzunBasildi = false }
                    else if (okBasili && !uzunBasildi && e.eventTime - e.downTime > 550) { uzunBasildi = true; js("key('long')") }
                } else {
                    if (okBasili && !uzunBasildi) js("key('ok')")
                    okBasili = false
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> { if (basti) js("key('left')"); return true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { if (basti) js("key('right')"); return true }
            KeyEvent.KEYCODE_DPAD_UP -> { if (basti) js("key('up')"); return true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { if (basti) js("key('down')"); return true }
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> { if (basti && e.repeatCount == 0) js("key('back')"); return true }
            KeyEvent.KEYCODE_DEL -> { if (basti) js("key('del')"); return true }
        }
        val harf = e.unicodeChar
        if (harf >= 32 && !e.isCtrlPressed && !e.isAltPressed) {
            if (basti) js("harf(${JSONObject.quote(harf.toChar().toString())})")
            return true
        }
        return super.dispatchKeyEvent(e)
    }

    private inner class Kopru {
        private val hesap get() = Hesap.oku(this@MainActivity)
        private val kayit get() = hesap?.let { Kayit(this@MainActivity, it) }

        @JavascriptInterface fun hasAccount(): Boolean = hesap != null
        @JavascriptInterface fun getStore(): String = kayit?.hepsi() ?: "{}"
        @JavascriptInterface fun put(k: String, v: String) { kayit?.yaz(k, JSONObject(v)) }
        @JavascriptInterface fun remove(k: String) { kayit?.sil(k) }
        @JavascriptInterface fun clearHistory() { kayit?.gecmisiSil() }
        @JavascriptInterface fun clearCache() { Hesap.listeleriSil(this@MainActivity) }
        @JavascriptInterface fun logout() { Hesap.sil(this@MainActivity) }
        @JavascriptInterface fun setTv(acik: Boolean) { runOnUiThread { Gorunum.sec(this@MainActivity, acik); recreate() } }
        @JavascriptInterface fun getTiming(): String = getSharedPreferences("parca", MODE_PRIVATE).getString("olcum", null) ?: ""
        @JavascriptInterface fun hasKey(ad: String): Boolean = Anahtarlar.oku(this@MainActivity, ad) != null
        @JavascriptInterface fun deleteKey(ad: String) { Anahtarlar.yaz(this@MainActivity, ad, "") }

        /** Anahtarı servise sorarak dener, çalışıyorsa kaydeder. */
        @JavascriptInterface
        fun saveKey(ad: String, v: String) {
            thread {
                val eski = Anahtarlar.oku(this@MainActivity, ad).orEmpty()
                val hata = try {
                    Anahtarlar.yaz(this@MainActivity, ad, v)
                    Tmdb.al(this@MainActivity, "/configuration", emptyMap()).close()
                    ""
                } catch (e: Exception) {
                    Anahtarlar.yaz(this@MainActivity, ad, eski)
                    if (e is HttpHatasi && (e.kod == 401 || e.kod == 403)) "Servis bu anahtarı kabul etmedi. Eksiksiz kopyaladığından emin ol."
                    else "Servise ulaşılamadı${if (e is HttpHatasi) " (HTTP ${e.kod})" else ""}. Biraz sonra yeniden dene."
                }
                runOnUiThread { js("window.anahtarSonucu&&anahtarSonucu(${JSONObject.quote(hata)})") }
            }
        }

        /** Yalnızca ad ve sunucu verilir; bağlantıda kişisel ayar olabilir. */
        @JavascriptInterface
        fun getAddons(): String = JSONArray(Eklentiler.hepsi(this@MainActivity).map { JSONObject().put("ad", it.ad).put("sunucu", Uri.parse(it.kok).host) }).toString()
        @JavascriptInterface fun removeAddon(i: Int) = Eklentiler.sil(this@MainActivity, i)

        @JavascriptInterface
        fun addAddon(adres: String) {
            thread {
                val hata = try { Eklentiler.ekle(this@MainActivity, adres) } catch (_: Exception) { "Eklentiye ulaşılamadı. Bağlantıyı kontrol et." }
                runOnUiThread { js("window.anahtarSonucu&&anahtarSonucu(${JSONObject.quote(hata)})") }
            }
        }

        @JavascriptInterface
        fun openUrl(adres: String) {
            val u = Uri.parse(adres)
            if (u.scheme != "https" || u.host !in setOf("www.themoviedb.org", "www.youtube.com")) return
            runOnUiThread { try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (_: ActivityNotFoundException) { } }
        }

        @JavascriptInterface fun exit() { runOnUiThread { finish() } }

        @JavascriptInterface
        fun play(json: String) {
            runOnUiThread {
                val s = Sira(json)
                if (s.ogeler.isEmpty()) return@runOnUiThread
                Sira.bekleyen = s
                startActivity(Intent(this@MainActivity, PlayerActivity::class.java))
            }
        }

        @JavascriptInterface
        fun login(sunucu: String, kullanici: String, sifre: String) {
            thread {
                val hata = girisDene(Hesap(Hesap.adresDuzelt(sunucu), kullanici, sifre))
                runOnUiThread { js("girisSonucu(${JSONObject.quote(hata)})") }
            }
        }
    }

    private fun girisDene(h: Hesap): String = try {
        val u = h.json(emptyMap()).optJSONObject("user_info")
        val durum = u?.optString("status").orEmpty()
        when {
            u == null || u.optString("auth") != "1" -> "Kullanıcı adı veya şifre yanlış."
            durum.equals("Expired", true) -> "Aboneliğin süresi dolmuş."
            durum.equals("Banned", true) || durum.equals("Disabled", true) -> "Bu hesap sağlayıcı tarafından kapatılmış."
            else -> { Hesap.kaydet(this, h); "" }
        }
    } catch (e: IOException) {
        if (e.message == "HTTP 401" || e.message == "HTTP 403") "Sunucu girişi kabul etmedi. Kullanıcı adını ve şifreyi kontrol et."
        else "Sunucuya bağlanılamadı. Adresi, port numarasını ve interneti kontrol et."
    } catch (e: JSONException) {
        "Bu adres bir Xtream sunucusu gibi yanıt vermedi. Adresi kontrol et."
    } catch (e: Exception) {
        "Giriş yapılamadı. Adresi kontrol et."
    }

    private inner class Istemci : WebViewClient() {
        override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = r.url.host != ALAN

        override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
            if (r.url.host != ALAN) return null
            val yol = r.url.path.orEmpty()
            return try {
                if (yol.startsWith("/tmdb/")) yanit("application/json", Tmdb.al(this@MainActivity, yol.removePrefix("/tmdb"),
                    r.url.queryParameterNames.associateWith { r.url.getQueryParameter(it).orEmpty() }))
                else if (yol == "/api") yanit("application/json", api(r.url))
                else when (yol) {
                    "/tv.html", "/telefon.html" -> yanit("text/html", assets.open(yol.drop(1)))
                    "/ortak.js", "/tmdb.js", "/tv.js", "/telefon.js" -> yanit("application/javascript", assets.open(yol.drop(1)))
                    "/tv.css", "/telefon.css" -> yanit("text/css", assets.open(yol.drop(1)))
                    else -> hata(404)
                }
            } catch (e: HttpHatasi) {
                hata(if (e.kod in 400..599) e.kod else 502)
            } catch (e: Exception) {
                hata(502)
            }
        }

        override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean {
            web = null
            v.destroy()
            recreate()
            return true
        }
    }

    private fun api(u: Uri): InputStream {
        val h = Hesap.oku(this) ?: throw IOException("Hesap yok")
        val p = u.queryParameterNames.associateWith { u.getQueryParameter(it).orEmpty() }
        val islem = p["action"].orEmpty()
        return when (islem) {
            in LISTELER -> h.liste(this, islem)
            "", "get_vod_info", "get_series_info", "get_short_epg" -> h.ac(p)
            else -> throw IOException("Bilinmeyen işlem")
        }
    }

    private fun yanit(tur: String, veri: InputStream) =
        WebResourceResponse(tur, "utf-8", 200, "OK", mapOf("Cache-Control" to "no-store"), veri)

    private fun hata(kod: Int) =
        WebResourceResponse("text/plain", "utf-8", kod, "Hata", emptyMap(), ByteArrayInputStream(ByteArray(0)))

    companion object {
        private const val ALAN = "app.local"
        private val LISTELER = setOf(
            "get_live_streams", "get_live_categories", "get_vod_streams",
            "get_vod_categories", "get_series", "get_series_categories"
        )
    }
}
