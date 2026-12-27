package tr.mg.ekran

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Base64
import android.util.Rational
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

/** Film, dizi ve canlı yayın oynatıcısı. Kaldığın yeri 5 saniyede bir ve çıkarken kaydeder. */
class PlayerActivity : Activity() {
    private lateinit var hesap: Hesap
    private lateinit var kayit: Kayit
    private lateinit var calma: Sira
    private lateinit var gorunum: PlayerView
    private lateinit var ust: LinearLayout
    private lateinit var baslik: TextView
    private lateinit var altBaslik: TextView
    private lateinit var bildirim: TextView
    private lateinit var sonrakiKart: TextView
    private lateinit var liste: ListView
    private var altCubuk: LinearLayout? = null
    private lateinit var parcaPaneli: LinearLayout
    private lateinit var sesListesi: ListView
    private lateinit var yaziListesi: ListView
    private lateinit var disYazi: TextView
    private lateinit var kaymaCubugu: LinearLayout
    private lateinit var kaymaYazisi: TextView
    private var disSatirlar: List<AltyaziSatiri> = emptyList()
    private var kayma = 0L
    private var aramaListesi: List<Parca>? = null
    private var parcaDugmesi: LinearLayout? = null
    private var doldurDugmesi: TextView? = null
    private var tv = true
    private var kucuk = false
    private var kilitli = false
    private var bolumSonundaDur = false
    private lateinit var kilitDugmesi: TextView
    private var parlaklik = 0.5f
    private var sesKesri = 0f

    private var oynatici: ExoPlayer? = null
    private var konum = 0L
    private var ilkKonum = 0L
    private var deneme = 0
    private var hls = false
    private var acildi = false
    private val olcum = Olcum()
    private val cikarici = DefaultExtractorsFactory()
    private var sadeAc = false // dosyanın sonuna atlamadan, tek bağlantıyla aç
    private var acilisBasi = 0L
    private var sonMb = 0.0
    private var sonArtis = 0L
    private var hizMbps = 0.0
    @Volatile private var sonKod = 0
    private var hataVar = false
    private var izlendi = false
    private var sonrakiKapatildi = false
    private val el = Handler(Looper.getMainLooper())
    private val arka = Executors.newSingleThreadExecutor()

    private val canli get() = calma.tur == "l"
    private val oge get() = calma.ogeler[calma.sira]
    private val sonrakiVar get() = calma.tur == "s" && calma.sira < calma.ogeler.size - 1

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Rapor.baslat(this)
        val h = Hesap.oku(this)
        val s = Sira.bekleyen
        if (h == null || s == null) { finish(); return } // Sistem uygulamayı kapatıp açtıysa
        calma = s
        tv = Gorunum.tv(this)
        hesap = h
        Rapor.hesapGuncelle(h)
        kayit = Kayit(this, h)
        hls = hlsTercihi()
        konum = s.baslangic
        ilkKonum = konum
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_FULLSCREEN)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        if (!tv && Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        ekraniKur()
    }

    /** Video küçük penceredeyken yeni bir şey seçildi. */
    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        val s = Sira.bekleyen ?: return
        if (!::calma.isInitialized || s === calma) return
        oynatici?.let {
            if (!canli && it.playbackState != Player.STATE_ENDED && it.currentPosition > 0) konum = it.currentPosition
            ilerlemeYaz()
            it.stop()
        }
        el.removeCallbacks(tekrar)
        el.removeCallbacks(kanalAc)
        gorunum.player = null
        calma = s
        konum = s.baslangic
        ilkKonum = konum
        deneme = 0
        hls = hlsTercihi()
        izlendi = false
        ekraniKur()
        oynatici?.let { gorunum.player = it; baslat() }
    }

    override fun onWindowFocusChanged(odak: Boolean) {
        super.onWindowFocusChanged(odak)
        @Suppress("DEPRECATION")
        if (odak) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    /* ---------- Küçük pencere ---------- */

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (tv || Build.VERSION.SDK_INT < 26 || !packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        if (oynatici?.isPlaying != true) return
        try {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
        } catch (_: IllegalStateException) { } // Kullanıcı ayarlardan kapatmış olabilir
    }

    override fun onPictureInPictureModeChanged(acik: Boolean, ayar: Configuration) {
        super.onPictureInPictureModeChanged(acik, ayar)
        if (!::gorunum.isInitialized) return
        kucuk = acik
        if (acik) kilitDugmesi.visibility = View.GONE
        gorunum.useController = !canli && !acik && !kilitli
        if (acik) {
            gorunum.hideController()
            ustGizle.run()
            liste.visibility = View.GONE
            parcaPaneli.visibility = View.GONE
            parcaDugmesi?.visibility = View.GONE
            sonrakiKart.visibility = View.GONE
        }
    }

    /* ---------- Dokunma ---------- */

    /** Video alanı: tek dokunuş düğmeler, çift dokunuş sarma, dikey kaydırma ses ve parlaklık. */
    private inner class DokunmatikGorunum(c: Context) : PlayerView(c) {
        private val algila = GestureDetector(c, object : GestureDetector.SimpleOnGestureListener() {
            private var yon = 0
            override fun onDown(e: MotionEvent): Boolean {
                yon = 0
                val a = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                sesKesri = a.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val p = window.attributes.screenBrightness
                parlaklik = if (p >= 0) p else sistemParlakligi()
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (hataVar) { deneme = 0; baslat() }
                else if (parcaPaneli.visibility == View.VISIBLE) parcaPaneli.visibility = View.GONE
                else if (liste.visibility == View.VISIBLE) liste.visibility = View.GONE
                else if (canli) { if (ust.visibility == View.VISIBLE) ustGizle.run() else bilgiGoster() }
                else performClick()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (canli) return true
                when {
                    e.x < width * 0.4f -> sar(-10_000)
                    e.x > width * 0.6f -> sar(10_000)
                    else -> oynatici?.let { if (it.isPlaying) it.pause() else it.play() }
                }
                return true
            }

            override fun onScroll(ilk: MotionEvent?, e: MotionEvent, dx: Float, dy: Float): Boolean {
                if (ilk == null || kucuk) return false
                // Kenardan başlayan hareket sistemindir (bildirim çubuğu, geri)
                if (ilk.y < height * 0.1f || ilk.y > height * 0.9f) return false
                if (yon == 0) yon = if (abs(dy) > abs(dx)) 1 else 2
                if (yon == 2) return false
                val fark = dy / (height * 0.7f)
                if (ilk.x > width / 2) sesAyarla(fark) else parlaklikAyarla(fark)
                return true
            }
        })

        /** İki parmakla açınca doldurur, kapatınca özgün boyuta döner. */
        private val kistir = ScaleGestureDetector(c, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private var oran = 1f
            override fun onScaleBegin(d: ScaleGestureDetector): Boolean { oran = 1f; return true }
            override fun onScale(d: ScaleGestureDetector): Boolean { oran *= d.scaleFactor; return true }
            override fun onScaleEnd(d: ScaleGestureDetector) {
                if (kucuk) return
                if (oran > 1.1f) doldurSec(true) else if (oran < 0.9f) doldurSec(false)
            }
        })
        private var ikiParmak = false

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (kilitli) {
                if (e.actionMasked == MotionEvent.ACTION_UP) kilidiGoster()
                return true
            }
            if (e.actionMasked == MotionEvent.ACTION_DOWN) ikiParmak = false
            kistir.onTouchEvent(e)
            if (e.pointerCount > 1 && !ikiParmak) {
                ikiParmak = true
                val iptal = MotionEvent.obtain(e).apply { action = MotionEvent.ACTION_CANCEL }
                algila.onTouchEvent(iptal)
                iptal.recycle()
            }
            if (ikiParmak) return true
            algila.onTouchEvent(e)
            return true
        }
    }

    /* ---------- Diğer: uyku, kilit, altyazı görünümü ---------- */

    private fun secenek(baslik: String, l: List<Pair<String, () -> Unit>>) {
        AlertDialog.Builder(this).setTitle(baslik).setItems(l.map { it.first }.toTypedArray()) { _, i -> l[i].second() }.show()
    }

    private fun digerleri() = secenek("Diğer", listOf(
        "Uyku zamanlayıcısı" to { uykuSec() },
        "Ekranı kilitle" to { kilitle(true) },
        "Altyazı boyutu" to { secenek("Altyazı boyutu", listOf("Küçük", "Normal", "Büyük", "Çok büyük").mapIndexed { i, ad -> ad to { yaziBicimi("yazi_boy", i) } }) },
        "Altyazı rengi" to { secenek("Altyazı rengi", listOf("Beyaz", "Sarı").mapIndexed { i, ad -> ad to { yaziBicimi("yazi_renk", i) } }) }
    ))

    private fun uykuSec() {
        val l = arrayListOf<Pair<String, () -> Unit>>("Kapalı" to { uykuKur(0) })
        listOf(15, 30, 60, 90).forEach { dk -> l += "$dk dakika sonra" to { uykuKur(dk) } }
        if (!canli) l += (if (calma.tur == "s") "Bu bölüm bitince" else "Film bitince") to { uykuKur(0); bolumSonundaDur = true; mesaj("Bitince duracak", 2000) }
        secenek("Uyku zamanlayıcısı", l)
    }

    private fun uykuKur(dk: Int) {
        el.removeCallbacks(uyku)
        bolumSonundaDur = false
        if (dk > 0) el.postDelayed(uyku, dk * 60_000L)
        mesaj(if (dk > 0) "$dk dakika sonra duracak" else "Uyku zamanlayıcısı kapalı", 2000)
    }

    /** Durdurup çıkar; ekran kapanabilsin diye oynatıcıda beklemez. */
    private val uyku = Runnable { oynatici?.pause(); finish() }

    private fun kilitle(acik: Boolean) {
        kilitli = acik
        gorunum.hideController()
        ustGizle.run()
        parcaDugmesi?.visibility = View.GONE
        gorunum.useController = !canli && !acik
        if (acik) kilidiGoster() else { kilitDugmesi.visibility = View.GONE; mesaj("Kilit açıldı", 1200) }
    }

    private fun kilidiGoster() {
        kilitDugmesi.visibility = View.VISIBLE
        el.removeCallbacks(kilidiGizle)
        el.postDelayed(kilidiGizle, 3000)
    }

    private val kilidiGizle = Runnable { kilitDugmesi.visibility = View.GONE }

    private fun yaziBicimi(ad: String, v: Int) { secim.edit().putInt(ad, v).apply(); yaziBicimiUygula() }

    private fun yaziBicimiUygula() {
        val boy = YAZI_BOYU[secim.getInt("yazi_boy", 1).coerceIn(0, 3)]
        val renk = if (secim.getInt("yazi_renk", 0) == 1) Color.rgb(255, 221, 87) else Color.WHITE
        disYazi.textSize = (if (tv) 26f else 20f) * boy
        disYazi.setTextColor(renk)
        gorunum.subtitleView?.apply {
            setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * boy)
            setStyle(CaptionStyleCompat(renk, Color.TRANSPARENT, Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_OUTLINE, Color.BLACK, null))
        }
    }

    /* ---------- Ekranı doldurma ---------- */

    private val doldur get() = !tv && secim.getBoolean("doldur", false)

    private fun doldurSec(acik: Boolean) {
        if (acik == doldur) return
        secim.edit().putBoolean("doldur", acik).apply()
        doldurUygula()
        mesaj(if (acik) "Ekran dolduruldu" else "Özgün boyut", 1200)
    }

    /** Oranı bozmadan büyütür; taşan üst ve alt kenar görünmez. */
    private fun doldurUygula() {
        gorunum.resizeMode = if (doldur) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
        doldurDugmesi?.text = if (doldur) "Özgün boyut" else DOLDUR
    }

    private fun sistemParlakligi() = try {
        Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
    } catch (_: Settings.SettingNotFoundException) { 0.5f }

    private fun sesAyarla(fark: Float) {
        val a = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        sesKesri = (sesKesri + fark).coerceIn(0f, 1f)
        a.setStreamVolume(AudioManager.STREAM_MUSIC, (sesKesri * a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).roundToInt(), 0)
        mesaj("Ses  %${(sesKesri * 100).roundToInt()}", 900)
    }

    private fun parlaklikAyarla(fark: Float) {
        parlaklik = (parlaklik + fark).coerceIn(0.01f, 1f)
        window.attributes = window.attributes.apply { screenBrightness = parlaklik }
        mesaj("Parlaklık  %${(parlaklik * 100).roundToInt()}", 900)
    }

    /** Telefonda canlı yayının altındaki düğmeler */
    private fun canliDugmeler() = LinearLayout(this).apply {
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(20), dp(16), dp(20))
        background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(Color.argb(220, 5, 8, 11), Color.TRANSPARENT))
        val ekle = { ad: String, is_: () -> Unit ->
            addView(yazi(16f, true).apply {
                if (ad == DOLDUR) doldurDugmesi = this
                text = ad
                gravity = Gravity.CENTER
                minHeight = dp(48)
                setPadding(dp(18), 0, dp(18), 0)
                background = kutu(Color.argb(230, 31, 43, 56))
                setOnClickListener { is_() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(5), 0, dp(5), 0) })
        }
        ekle("Kanallar") { listeyiAc() }
        ekle("Önceki") { kanalaGec(calma.sira - 1) }
        ekle("Sonraki") { kanalaGec(calma.sira + 1) }
        ekle(PARCA_ADI) { parcalariAc() }
        ekle(DOLDUR) { doldurSec(!doldur) }
        ekle(DIGER) { digerleri() }
    }

    private fun listeyiAc() {
        ustGizle.run()
        liste.visibility = View.VISIBLE
        liste.requestFocus()
        liste.setSelection(calma.sira)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun yazi(boyut: Float, kalin: Boolean = false) = TextView(this).apply {
        textSize = boyut
        setTextColor(Color.WHITE)
        if (kalin) typeface = Typeface.DEFAULT_BOLD
    }

    private fun kutu(renk: Int) = GradientDrawable().apply { setColor(renk); cornerRadius = dp(6).toFloat() }

    private fun ekraniKur() {
        val dolu = ViewGroup.LayoutParams.MATCH_PARENT
        val sar = ViewGroup.LayoutParams.WRAP_CONTENT
        val kok = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        gorunum = (if (tv) PlayerView(this) else DokunmatikGorunum(this)).apply {
            useController = !canli
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            setShowNextButton(false)
            setShowPreviousButton(false)
            controllerShowTimeoutMs = 4000
            setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { if (!canli) { ust.visibility = it; parcaDugmesi?.visibility = it } })
        }

        // Altyazı videonun değil ekranın altına yerleşsin; görüntü büyütülünce kesilmez
        if (!tv) gorunum.subtitleView?.let { y ->
            (y.parent as? ViewGroup)?.removeView(y)
            gorunum.overlayFrameLayout?.addView(y, FrameLayout.LayoutParams(dolu, dolu))
        }

        disYazi = yazi(if (tv) 26f else 20f, true).apply {
            gravity = Gravity.CENTER
            setShadowLayer(6f, 0f, 2f, Color.BLACK)
            visibility = View.GONE
        }
        gorunum.overlayFrameLayout?.addView(disYazi, FrameLayout.LayoutParams(sar, sar, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { setMargins(dp(60), 0, dp(60), dp(26)) })

        baslik = yazi(26f, true)
        altBaslik = yazi(17f).apply { setTextColor(Color.rgb(205, 215, 222)); setLineSpacing(0f, 1.2f) }
        ust = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(48), dp(30), dp(48), dp(40))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.argb(220, 5, 8, 11), Color.TRANSPARENT))
            addView(baslik)
            addView(altBaslik)
        }

        bildirim = yazi(20f).apply {
            background = kutu(Color.argb(225, 18, 25, 34))
            setPadding(dp(22), dp(12), dp(22), dp(12))
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        sonrakiKart = yazi(18f, true).apply {
            background = kutu(Color.rgb(255, 178, 56))
            setTextColor(Color.rgb(20, 16, 10))
            setPadding(dp(22), dp(14), dp(22), dp(14))
            visibility = View.GONE
            setOnClickListener { sonrakineGec() }
        }

        liste = ListView(this).apply {
            setBackgroundColor(Color.argb(235, 11, 15, 20))
            selector = ColorDrawable(Color.rgb(255, 178, 56))
            divider = null
            setPadding(dp(12), dp(24), dp(12), dp(24))
            visibility = View.GONE
            setOnItemClickListener { _, _, i, _ -> visibility = View.GONE; kanalaGec(i) }
        }
        if (canli) liste.adapter = object : ArrayAdapter<JSONObject>(this, 0, calma.ogeler) {
            override fun getView(i: Int, eski: View?, p: ViewGroup): View {
                val t = eski as? TextView ?: yazi(18f).apply { setPadding(dp(18), dp(12), dp(18), dp(12)); isSingleLine = true }
                t.text = getItem(i)?.optString("title")
                return t
            }
        }

        kok.addView(gorunum, FrameLayout.LayoutParams(dolu, dolu))
        kok.addView(ust, FrameLayout.LayoutParams(dolu, sar, Gravity.TOP))
        kok.addView(bildirim, FrameLayout.LayoutParams(sar, sar, Gravity.CENTER).apply { setMargins(dp(24), dp(130), dp(24), 0) })
        kok.addView(sonrakiKart, FrameLayout.LayoutParams(sar, sar, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(48), dp(110)) })
        kok.addView(liste, FrameLayout.LayoutParams(dp(380), dolu, Gravity.START))
        altCubuk = if (canli && !tv) canliDugmeler() else null
        altCubuk?.let { kok.addView(it, FrameLayout.LayoutParams(dolu, sar, Gravity.BOTTOM)) }
        val dugme = { ad: String, is_: () -> Unit ->
            yazi(16f, true).apply {
                text = ad
                gravity = Gravity.CENTER
                minHeight = dp(48)
                setPadding(dp(18), 0, dp(18), 0)
                background = kutu(Color.argb(230, 31, 43, 56))
                setOnClickListener { is_() }
            }
        }
        parcaDugmesi = if (tv || canli) null else LinearLayout(this).apply {
            doldurDugmesi = dugme("") { doldurSec(!doldur) }
            addView(doldurDugmesi)
            addView(dugme(PARCA_ADI) { parcalariAc() }, LinearLayout.LayoutParams(sar, sar).apply { marginStart = dp(10) })
            addView(dugme(DIGER) { digerleri() }, LinearLayout.LayoutParams(sar, sar).apply { marginStart = dp(10) })
        }
        parcaDugmesi?.let { kok.addView(it, FrameLayout.LayoutParams(sar, sar, Gravity.TOP or Gravity.END).apply { setMargins(0, dp(24), dp(32), 0) }) }
        liste.bringToFront()
        parcaPaneliKur()
        doldurUygula()
        yaziBicimiUygula()
        kilitDugmesi = dugme("Kilidi aç") { kilitle(false) }.apply { visibility = View.GONE }
        kok.addView(kilitDugmesi, FrameLayout.LayoutParams(sar, sar, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { setMargins(0, 0, 0, dp(40)) })
        kok.addView(parcaPaneli, FrameLayout.LayoutParams(dp(540), dolu, Gravity.END))
        setContentView(kok)
    }

    /* ---------- Oynatma ---------- */

    override fun onStart() {
        super.onStart()
        if (!::hesap.isInitialized) return
        val http = DefaultHttpDataSource.Factory().setUserAgent(AJAN)
            .setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(10000).setReadTimeoutMs(20000).setTransferListener(olcum)
        val p = ExoPlayer.Builder(this, DefaultRenderersFactory(this).setEnableDecoderFallback(true))
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http), cikarici).setLoadErrorHandlingPolicy(HizliHata()))
            // 1 saniyelik görüntü gelince başla; arkada 50 saniyeye kadar biriktir
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(50_000, 50_000, 1_000, 2_500).build())
            .setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .build()
        // Son seçilen ses ve altyazı dili sonraki videolarda da kullanılır
        val yaziDili = secim.getString("yazi", null)
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(secim.getString("ses", "tr"))
            .setPreferredTextLanguage(yaziDili?.ifEmpty { null })
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, yaziDili == "")
            .build()
        p.addListener(dinleyici)
        oynatici = p
        gorunum.player = p
        baslat()
        el.postDelayed(zamanlayici, 1000)
    }

    override fun onStop() {
        super.onStop()
        el.removeCallbacksAndMessages(null)
        oynatici?.let {
            if (!canli && it.playbackState != Player.STATE_ENDED && it.currentPosition > 0) konum = it.currentPosition
            ilerlemeYaz()
            gorunum.player = null
            it.release()
        }
        oynatici = null
    }

    override fun onDestroy() {
        arka.shutdownNow()
        super.onDestroy()
    }

    private fun baslat() {
        val p = oynatici ?: return
        hataVar = false
        acildi = false
        olcum.basla()
        sadeAc = false
        sonKod = 0
        acilisBasi = SystemClock.elapsedRealtime()
        sonMb = 0.0
        sonArtis = acilisBasi
        hizMbps = 0.0
        sonrakiKapatildi = false
        sonrakiKart.visibility = View.GONE
        bildirim.visibility = View.GONE
        basligiYaz()
        kaynakAc(p)
        kayitliAltyaziyiAc()
        if (canli) {
            sonKanalYaz()
            bilgiGoster()
        }
    }

    private fun kaynakAc(p: ExoPlayer) {
        val id = oge.getString("id")
        val uzanti = oge.optString("ext", "mp4").ifEmpty { "mp4" }
        val adres = when (calma.tur) {
            "l" -> hesap.canli(id, hls)
            "m" -> hesap.film(id, uzanti)
            else -> hesap.bolum(id, uzanti)
        }
        cikarici.setMatroskaExtractorFlags(if (sadeAc) MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES else 0)
        if (canli) p.setMediaItem(MediaItem.fromUri(adres)) else p.setMediaItem(MediaItem.fromUri(adres), konum)
        p.prepare()
        p.playWhenReady = true
    }

    private val dinleyici = object : Player.Listener {
        override fun onPlaybackStateChanged(durum: Int) {
            if (durum == Player.STATE_READY) {
                if (canli && !acildi) secim.edit().putBoolean("hls_${hesap.kimlik}", hls).apply()
                acildi = true
                deneme = 0; bildirim.visibility = View.GONE }
            if (durum == Player.STATE_ENDED) when {
                bolumSonundaDur && !canli -> { ilerlemeYaz(bitti = true); izlendi = true; finish() }
                canli -> yenidenDene()
                sonrakiVar -> sonrakineGec()
                else -> { ilerlemeYaz(bitti = true); izlendi = true; finish() }
            }
        }

        override fun onRenderedFirstFrame() = olcum.bitir()

        override fun onTracksChanged(t: Tracks) { if (parcaPaneli.visibility == View.VISIBLE) parcalariDoldur() }

        override fun onPlayerError(e: PlaybackException) {
            Rapor.yaz("hata ${calma.tur} .${oge.optString("ext")} ${e.errorCodeName} http=$sonKod deneme=$deneme açıldı=$acildi ${e.cause?.javaClass?.simpleName}: ${e.cause?.message}")
            if (!canli) oynatici?.let { if (it.currentPosition > 0) konum = it.currentPosition }
            if (e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                oynatici?.let { it.seekToDefaultPosition(); it.prepare() }
                return
            }
            // Biçim cihazda desteklenmiyorsa tekrar denemek işe yaramaz
            if (!canli && (sonKod == 404 || sonKod == 410)) return hataGoster("Bu video sağlayıcının sunucusunda bulunamadı (HTTP $sonKod).")
            if (e.errorCode in 4000..4999 && !canli) return hataGoster("Bu cihaz bu videonun biçimini oynatamıyor.")
            yenidenDene()
        }
    }

    private fun yenidenDene() {
        deneme++
        if (deneme > (if (canli) 6 else 3)) return hataGoster((if (canli) "Kanal şu an yayın vermiyor." else "Video açılamadı.") + kodMetni())
        if (!canli && !acildi && deneme == 2) sadeAc = true
        val bicimDegisti = canli && !acildi
        if (bicimDegisti) hls = !hls // ts açılmazsa hemen m3u8 ile, sonra tersiyle dene
        if (deneme > 1) mesaj((if (acildi) "Bağlantı koptu, yeniden bağlanılıyor…" else "Açılamadı, yeniden deneniyor…") + kodMetni(), 0)
        el.postDelayed(tekrar, if (bicimDegisti && deneme == 1) 50L else minOf(8000L, 1000L * deneme))
    }

    private fun hlsTercihi() = secim.getBoolean("hls_${hesap.kimlik}", false)

    private fun kodMetni() = if (sonKod > 0) " (HTTP $sonKod)" else ""

    /**
     * Canlı yayında reddedilen istek hemen bırakılır, diğer biçim denenir.
     * Film ve dizide sunucu, önceki bağlantı kapanmadan geleni reddedebildiği için kısa aralıklarla beklenir.
     */
    private inner class HizliHata : DefaultLoadErrorHandlingPolicy() {
        override fun getMinimumLoadableRetryCount(tur: Int) = if (canli) 1 else 6
        override fun getRetryDelayMsFor(b: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            val h = b.exception
            if (h is HttpDataSource.InvalidResponseCodeException) {
                sonKod = h.responseCode
                if (h.responseCode in 400..499) {
                    return if (canli || h.responseCode == 404 || h.responseCode == 410) C.TIME_UNSET else minOf(2500L, 600L * b.errorCount)
                }
            }
            return super.getRetryDelayMsFor(b)
        }
    }

    /** Uzun süren açılışta dönen simge yerine ne olduğunu yazar, takılırsa yolu değiştirir. */
    private fun acilisiIzle(p: ExoPlayer) {
        if (acildi || hataVar || p.playbackState != Player.STATE_BUFFERING) return
        val simdi = SystemClock.elapsedRealtime()
        val gecen = simdi - acilisBasi
        val gelen = olcum.mb - sonMb // son 1 saniyede inen
        sonMb = olcum.mb
        if (gelen > 0.01) sonArtis = simdi
        hizMbps = if (hizMbps == 0.0) gelen * 8 else hizMbps * 0.7 + gelen * 8 * 0.3
        val durgun = simdi - sonArtis // veri akıyorsa yavaş da olsa bekle, baştan başlama
        if (gecen < 5000) return
        if (!canli && !sadeAc && (olcum.araliksiz || (gecen > 25_000 && durgun > 12_000))) {
            sadeAc = true
            p.stop()
            kaynakAc(p)
        } else if (gecen > 40_000 && durgun > 30_000) {
            p.stop()
            return hataGoster((if (olcum.yanitVar) "Sunucu yanıt verdi ama video başlamadı." else "Sunucu yanıt vermiyor.") + kodMetni())
        }
        val sn = gecen / 1000
        mesaj(when {
            sonKod >= 400 && !olcum.yanitVar -> "Sunucu isteği reddetti, yeniden deneniyor · $sn sn${kodMetni()}"
            !olcum.yanitVar -> "Sunucunun yanıtı bekleniyor · $sn sn"
            else -> "Yükleniyor · $sn sn · " + String.format(Locale("tr"), "%.1f MB · hız %.1f Mbps", olcum.mb, hizMbps)
        }, 0)
    }

    /** Açılış süresini ölçer; Ayarlar'da gösterilir. Adres veya hesap bilgisi tutmaz. */
    private inner class Olcum : TransferListener {
        @Volatile private var t0 = 0L
        @Volatile private var yanit = 0L
        @Volatile private var bayt = 0L
        /** Sunucu dosyanın ortasından başlamayı desteklemiyor; atlamak tüm dosyayı indirir. */
        @Volatile var araliksiz = false
            private set
        val yanitVar get() = yanit > 0
        val mb get() = bayt / 1_000_000.0

        fun basla() { yanit = 0; bayt = 0; araliksiz = false; t0 = SystemClock.elapsedRealtime() }

        fun bitir() {
            if (t0 == 0L) return
            val gecen = SystemClock.elapsedRealtime() - t0
            val inme = maxOf(1L, gecen - yanit)
            t0 = 0
            Rapor.yaz("açıldı ${calma.tur} .${oge.optString("ext")} toplam=${gecen}ms yanıt=${yanit}ms ${bayt / 1000}KB tekBağlantı=$sadeAc aralıksız=$araliksiz")
            secim.edit().putString("olcum", JSONObject().put("tur", calma.tur).put("yanit", yanit)
                .put("toplam", gecen).put("mbps", bayt * 8.0 / 1000 / inme).toString()).apply()
        }

        override fun onTransferInitializing(k: DataSource, d: DataSpec, ag: Boolean) {}
        override fun onTransferStart(k: DataSource, d: DataSpec, ag: Boolean) {
            if (yanit == 0L && t0 != 0L) yanit = maxOf(1L, SystemClock.elapsedRealtime() - t0)
            if (d.position > 0 && (k as? HttpDataSource)?.responseCode == 200) araliksiz = true
        }
        override fun onBytesTransferred(k: DataSource, d: DataSpec, ag: Boolean, n: Int) { bayt += n }
        override fun onTransferEnd(k: DataSource, d: DataSpec, ag: Boolean) {}
    }

    private val tekrar = Runnable { oynatici?.let { kaynakAc(it) } }

    private fun hataGoster(m: String) {
        Rapor.yaz("gösterilen hata: $m")
        hataVar = true
        gorunum.hideController()
        mesaj(if (tv) "$m\nOK: yeniden dene   Geri: çık" else "$m\nYeniden denemek için dokun", 0)
    }

    private fun mesaj(m: String, sure: Long) {
        bildirim.text = m
        bildirim.visibility = View.VISIBLE
        el.removeCallbacks(mesajGizle)
        if (sure > 0) el.postDelayed(mesajGizle, sure)
    }

    private val mesajGizle = Runnable { bildirim.visibility = View.GONE }

    /* ---------- Kaldığın yer ---------- */

    private val zamanlayici = object : Runnable {
        private var sayac = 0
        override fun run() {
            val p = oynatici ?: return
            acilisiIzle(p)
            if (!canli && p.playbackState == Player.STATE_READY) {
                konum = p.currentPosition
                if (++sayac % 5 == 0 && p.isPlaying) ilerlemeYaz()
                val kalan = p.duration - p.currentPosition
                val goster = sonrakiVar && !sonrakiKapatildi && p.duration > 300_000 && kalan in 0..30_000 && !kucuk
                if (goster) sonrakiKart.text = "Sonraki bölüm: ${bolumAdi(calma.ogeler[calma.sira + 1])}" + if (tv) "  ·  OK" else ""
                sonrakiKart.visibility = if (goster) View.VISIBLE else View.GONE
            }
            el.postDelayed(this, 1000)
        }
    }

    private fun bolumAdi(o: JSONObject) = "S${o.optInt("season")} B${o.optInt("ep")}"

    private fun ilerlemeKaydi(o: JSONObject, pos: Long, sure: Long) = JSONObject(o.toString())
        .put("type", calma.tur).put("pos", pos).put("dur", sure).put("ts", System.currentTimeMillis())

    private fun ilerlemeYaz(bitti: Boolean = false) {
        if (canli || izlendi) return
        val sure = oynatici?.duration?.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
        // Video hiç açılmadıysa eski kaydı bozma
        if (!bitti && (sure == 0L || olcum.araliksiz || sadeAc) && konum <= ilkKonum) return
        val durum = if (bitti) Durum.BITTI else durumBul(konum, sure)
        if (durum == Durum.ERKEN) return
        val o = oge
        if (calma.tur == "m") {
            val k = "p:m:" + o.getString("id")
            if (durum == Durum.BITTI) kayit.sil(k) else kayit.yaz(k, ilerlemeKaydi(o, konum, sure))
            return
        }
        val k = "p:s:" + o.getString("seriesId")
        kayit.yaz("e:" + o.getString("id"), JSONObject().put("pos", konum).put("dur", sure).put("done", durum == Durum.BITTI))
        when {
            durum == Durum.SURUYOR -> kayit.yaz(k, ilerlemeKaydi(o, konum, sure))
            sonrakiVar -> kayit.yaz(k, ilerlemeKaydi(calma.ogeler[calma.sira + 1], 0, 0))
            else -> kayit.sil(k)
        }
    }

    private fun sonrakineGec() {
        if (!sonrakiVar) return
        ilerlemeYaz(bitti = true)
        calma.sira++
        ilkKonum = 0
        konum = 0
        deneme = 0
        baslat()
        mesaj("${bolumAdi(oge)}  ${oge.optString("epTitle")}", 3000)
    }

    /* ---------- Canlı yayın ---------- */

    private fun sonKanalYaz() {
        val o = oge
        kayit.yaz("r:" + o.getString("id"), JSONObject(o.toString()).put("ts", System.currentTimeMillis()))
    }

    private fun kanalaGec(i: Int) {
        val n = calma.ogeler.size
        calma.sira = ((i % n) + n) % n
        deneme = 0
        hls = hlsTercihi()
        el.removeCallbacks(tekrar)
        // Tuşa art arda basılırsa yalnızca son kanal açılsın
        oynatici?.stop()
        basligiYaz()
        ust.visibility = View.VISIBLE
        altCubuk?.visibility = View.VISIBLE
        el.removeCallbacks(kanalAc)
        el.postDelayed(kanalAc, 200)
    }

    private val kanalAc = Runnable { baslat() }

    private fun basligiYaz() {
        baslik.text = if (canli) "${calma.sira + 1}   ${oge.optString("title")}" else oge.optString("title")
        altBaslik.text = if (calma.tur == "s") "${bolumAdi(oge)}   ${oge.optString("epTitle")}" else ""
        if (tv && !canli) altBaslik.append((if (altBaslik.text.isEmpty()) "" else "\n") + "▲ $PARCA_ADI")
    }

    private fun bilgiGoster() {
        if (kucuk || kilitli) return
        ust.visibility = View.VISIBLE
        altCubuk?.visibility = View.VISIBLE
        el.removeCallbacks(ustGizle)
        el.postDelayed(ustGizle, 6000)
        val id = oge.getString("id")
        arka.execute {
            val metin = try {
                val a = hesap.json(mapOf("action" to "get_short_epg", "stream_id" to id, "limit" to "2")).optJSONArray("epg_listings")
                val bicim = SimpleDateFormat("HH:mm", Locale.ROOT)
                (0 until minOf(2, a?.length() ?: 0)).joinToString("\n") {
                    val e = a!!.getJSONObject(it)
                    bicim.format(Date(e.optLong("start_timestamp") * 1000)) + "  " + String(Base64.decode(e.optString("title"), Base64.DEFAULT))
                }
            } catch (_: Exception) { "" }
            el.post { if (canli && oge.optString("id") == id) altBaslik.text = metin }
        }
    }

    private val ustGizle = Runnable { ust.visibility = View.GONE; altCubuk?.visibility = View.GONE }

    /* ---------- Ses ve altyazı ---------- */

    private val secim by lazy { getSharedPreferences("parca", Context.MODE_PRIVATE) }

    private class Parca(val ad: String, val secili: Boolean, val grup: Tracks.Group?, val sira: Int, val uygun: Boolean, val eylem: (() -> Unit)? = null)

    private fun parcaPaneliKur() {
        val sutun = { ad: String ->
            val l = ListView(this).apply { selector = ColorDrawable(Color.rgb(90, 66, 24)); divider = null }
            val k = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(yazi(20f, true).apply { text = ad; setPadding(dp(16), dp(24), dp(16), dp(12)) })
                addView(l, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            }
            k to l
        }
        val (k1, l1) = sutun("Ses")
        val (k2, l2) = sutun("Altyazı")
        kaymaYazisi = yazi(15f).apply { gravity = Gravity.CENTER }
        kaymaCubugu = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(16))
            val d = { ad: String, ms: Long -> yazi(16f, true).apply {
                text = ad; gravity = Gravity.CENTER; isFocusable = true; background = kutu(Color.rgb(31, 43, 56)); minHeight = dp(48)
                setOnClickListener { kaydir(ms) }
            } }
            addView(d("Erken", -500), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(kaymaYazisi, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f))
            addView(d("Geç", 500), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        k2.addView(kaymaCubugu)
        sesListesi = l1
        yaziListesi = l2
        parcaPaneli = LinearLayout(this).apply {
            setBackgroundColor(Color.argb(240, 11, 15, 20))
            setPadding(dp(12), 0, dp(24), 0)
            isClickable = true
            visibility = View.GONE
            addView(k1, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
            addView(k2, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }
        l1.setOnItemClickListener { a, _, i, _ -> parcaUygula(C.TRACK_TYPE_AUDIO, a.getItemAtPosition(i) as Parca) }
        l2.setOnItemClickListener { a, _, i, _ ->
            val o = a.getItemAtPosition(i) as Parca
            if (o.eylem != null) o.eylem.invoke()
            else if (o.uygun) { disAltyaziKapat(); parcaUygula(C.TRACK_TYPE_TEXT, o); parcalariDoldur() }
        }
    }

    private fun parcalariAc() {
        if (oynatici == null) return
        aramaListesi = null
        ustGizle.run()
        gorunum.hideController()
        parcaDugmesi?.visibility = View.GONE
        parcalariDoldur()
        parcaPaneli.visibility = View.VISIBLE
        sesListesi.requestFocus()
    }

    private fun parcalariDoldur() {
        doldur(sesListesi, parcalar(C.TRACK_TYPE_AUDIO))
        kaymaCubugu.visibility = if (disSatirlar.isNotEmpty() && aramaListesi == null) View.VISIBLE else View.GONE
        kaymaYazisi.text = if (kayma == 0L) "Zamanlama" else String.format(Locale("tr"), "%+.1f sn", kayma / 1000.0)
        aramaListesi?.let { return doldur(yaziListesi, it) }
        val y = parcalar(C.TRACK_TYPE_TEXT)
        val dis = disSatirlar.isNotEmpty()
        val l = ArrayList<Parca>()
        if (y.isEmpty() && !dis) l += Parca("Bu yayında altyazı yok", false, null, 0, false)
        else l += Parca("Kapalı", !dis && y.none { it.secili }, null, 0, true)
        if (dis) l += Parca("İndirilen altyazı", true, null, 0, true) {}
        else if (!canli && altyaziDosyasi().exists()) l += Parca("İndirilen altyazı", false, null, 0, true) { altyaziAyari(true); kayitliAltyaziyiAc(); parcalariDoldur() }
        l += y
        if (!canli && !tv) l += Parca("＋ Türkçe altyazı ara", false, null, 0, true) { altyaziAra("tr") }
        doldur(yaziListesi, l)
    }

    private fun doldur(l: ListView, p: List<Parca>) {
        val yer = l.selectedItemPosition
        l.adapter = object : ArrayAdapter<Parca>(this, 0, p) {
            override fun getView(i: Int, eski: View?, g: ViewGroup): View {
                val t = eski as? TextView ?: yazi(17f).apply { gravity = Gravity.CENTER_VERTICAL; minHeight = dp(50); setPadding(dp(16), dp(8), dp(16), dp(8)) }
                val o = p[i]
                t.text = if (o.secili) "✓  ${o.ad}" else o.ad
                t.setTextColor(if (o.secili) Color.rgb(255, 178, 56) else if (o.uygun) Color.WHITE else Color.rgb(130, 145, 156))
                return t
            }
        }
        val secili = p.indexOfFirst { it.secili }
        l.setSelection(if (yer in p.indices) yer else maxOf(0, secili))
    }

    private fun parcalar(tur: Int): List<Parca> {
        var no = 0
        return oynatici?.currentTracks?.groups.orEmpty().filter { it.type == tur }.flatMap { g ->
            (0 until g.length).map { i ->
                no++
                Parca(parcaAdi(g.getTrackFormat(i), tur, no, g.isTrackSupported(i)), g.isTrackSelected(i), g, i, g.isTrackSupported(i))
            }
        }
    }

    private fun parcaAdi(f: Format, tur: Int, no: Int, uygun: Boolean): String {
        val tr = Locale("tr")
        val dil = f.language?.takeIf { it != "und" }?.let { Locale.forLanguageTag(it).getDisplayLanguage(tr).replaceFirstChar { c -> c.titlecase(tr) } }
        val kanal = when { f.channelCount >= 8 -> "7.1"; f.channelCount >= 6 -> "5.1"; else -> null }
        val zorunlu = if (f.selectionFlags and C.SELECTION_FLAG_FORCED != 0) "yalnızca zorunlu" else null
        val ad = listOfNotNull(dil, f.label?.takeIf { it.isNotBlank() && !it.equals(dil, true) }, kanal, zorunlu)
            .ifEmpty { listOf((if (tur == C.TRACK_TYPE_AUDIO) "Ses " else "Altyazı ") + no) }.joinToString(" · ")
        return if (uygun) ad else "$ad (bu cihazda açılmaz)"
    }

    private fun parcaUygula(tur: Int, o: Parca) {
        val p = oynatici ?: return
        if (!o.uygun) return
        val b = p.trackSelectionParameters.buildUpon().clearOverridesOfType(tur).setTrackTypeDisabled(tur, o.grup == null)
        val dil = o.grup?.getTrackFormat(o.sira)?.language
        if (o.grup != null) b.setOverrideForType(TrackSelectionOverride(o.grup.mediaTrackGroup, listOf(o.sira)))
        if (tur == C.TRACK_TYPE_AUDIO) {
            if (dil != null) { b.setPreferredAudioLanguage(dil); secim.edit().putString("ses", dil).apply() }
        } else {
            b.setPreferredTextLanguage(dil)
            secim.edit().apply { if (o.grup == null) putString("yazi", "") else if (dil != null) putString("yazi", dil) else remove("yazi") }.apply()
        }
        p.trackSelectionParameters = b.build()
    }

    /* ---------- İnternetten altyazı ---------- */

    private fun altyaziAnahtari() = (if (calma.tur == "m") "m" else "e") + oge.getString("id").filter { it.isLetterOrDigit() } + "_" + hesap.kimlik
    private fun altyaziDosyasi() = File(File(filesDir, "altyazi"), altyaziAnahtari() + ".srt")
    private val altyaziTercihi by lazy { getSharedPreferences("altyazi", Context.MODE_PRIVATE) }
    private fun altyaziAyari(acik: Boolean) = altyaziTercihi.edit().putBoolean(altyaziAnahtari(), acik).putLong(altyaziAnahtari() + "_k", kayma).apply()

    private fun kayitliAltyaziyiAc() {
        disSatirlar = emptyList()
        kayma = 0
        disYazi.visibility = View.GONE
        el.removeCallbacks(altyaziGoster)
        if (canli || !altyaziDosyasi().exists() || !altyaziTercihi.getBoolean(altyaziAnahtari(), true)) return
        disSatirlar = try { Srt.coz(altyaziDosyasi().readText()) } catch (_: Exception) { emptyList() }
        if (disSatirlar.isEmpty()) return
        kayma = altyaziTercihi.getLong(altyaziAnahtari() + "_k", 0)
        // Videonun kendi altyazısı üst üste binmesin; kalıcı tercihe dokunmaz
        oynatici?.let { it.trackSelectionParameters = it.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build() }
        el.post(altyaziGoster)
    }

    private fun disAltyaziKapat() {
        if (disSatirlar.isEmpty()) return
        altyaziAyari(false)
        disSatirlar = emptyList()
        disYazi.visibility = View.GONE
        el.removeCallbacks(altyaziGoster)
    }

    private val altyaziGoster = object : Runnable {
        override fun run() {
            val p = oynatici ?: return
            if (disSatirlar.isEmpty()) return
            val t = if (kucuk) "" else Srt.bul(disSatirlar, p.currentPosition - kayma)
            if (disYazi.text.toString() != t) disYazi.text = t
            disYazi.visibility = if (t.isEmpty()) View.GONE else View.VISIBLE
            el.postDelayed(this, 120)
        }
    }

    private fun kaydir(ms: Long) {
        kayma += ms
        altyaziAyari(true)
        parcalariDoldur()
    }

    private fun altyaziAra(dil: String) {
        val o = oge
        val dizi = calma.tur == "s"
        altyaziIsi("Aranıyor…", { Eklentiler.ara(this, o, dizi, dil) }) { s ->
            val l = arrayListOf(geriSatiri())
            if (s == null) l += Parca("Bu video tanınamadı, altyazı aranamadı." + if (Anahtarlar.oku(this, Anahtarlar.TMDB) == null) " Ayarlar'dan TMDB anahtarı girersen Türkçe adlar da tanınır." else "", false, null, 0, false) {}
            else if (s.isEmpty()) l += Parca((if (dil == "tr") "Türkçe" else "İngilizce") + " altyazı bulunamadı.", false, null, 0, false) {}
            s?.forEach { x -> l += Parca(x.ad, false, null, 0, true) { altyaziIndir(x) } }
            if (dil == "tr" && s != null) l += Parca("İngilizce ara", false, null, 0, true) { altyaziAra("en") }
            aramaListesi = l
        }
    }

    private fun geriSatiri() = Parca("‹ Geri", false, null, 0, true) { aramaListesi = null; parcalariDoldur() }

    private fun altyaziIndir(x: AltyaziSonucu) {
        val hedef = altyaziDosyasi()
        altyaziIsi("İndiriliyor…", { Eklentiler.indir(x.adres, hedef) }) {
            kayma = 0
            altyaziAyari(true)
            kayitliAltyaziyiAc()
            aramaListesi = null
            mesaj("Altyazı eklendi", 2000)
        }
    }

    private fun <T> altyaziIsi(durum: String, is_: () -> T, bitince: (T) -> Unit) {
        val o = oge
        aramaListesi = listOf(geriSatiri(), Parca(durum, false, null, 0, false) {})
        val bekleyen = aramaListesi
        parcalariDoldur()
        arka.execute {
            val r = runCatching(is_)
            el.post {
                if (isDestroyed || o !== oge || aramaListesi !== bekleyen) return@post
                r.fold(bitince) { e ->
                    val m = "Altyazı alınamadı" + ((e as? HttpHatasi)?.let { " (HTTP ${it.kod})" } ?: "") + ". Başka birini dene ya da biraz bekle."
                    aramaListesi = listOf(geriSatiri(), Parca(m, false, null, 0, false) {})
                }
                parcalariDoldur()
            }
        }
    }

    /* ---------- Kumanda ---------- */

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (oynatici == null) return super.dispatchKeyEvent(e)
        val basti = e.action == KeyEvent.ACTION_DOWN
        val ok = e.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || e.keyCode == KeyEvent.KEYCODE_ENTER || e.keyCode == KeyEvent.KEYCODE_BUTTON_A
        if (kilitli && e.keyCode == KeyEvent.KEYCODE_BACK) { if (!basti) kilidiGoster(); return true }
        if (hataVar) {
            if (ok) { if (basti && e.repeatCount == 0) { deneme = 0; baslat() }; return true }
            if (e.keyCode != KeyEvent.KEYCODE_CHANNEL_UP && e.keyCode != KeyEvent.KEYCODE_CHANNEL_DOWN && !canli) return super.dispatchKeyEvent(e)
        }
        if (parcaPaneli.visibility == View.VISIBLE) {
            if (e.keyCode != KeyEvent.KEYCODE_BACK && e.keyCode != KeyEvent.KEYCODE_MENU) return super.dispatchKeyEvent(e)
            if (!basti) parcaPaneli.visibility = View.GONE
            return true
        }
        if (e.keyCode == KeyEvent.KEYCODE_MENU || e.keyCode == KeyEvent.KEYCODE_CAPTIONS || e.keyCode == KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK) {
            if (!basti) parcalariAc()
            return true
        }
        return if (canli) canliTus(e, basti, ok) else filmTus(e, basti, ok)
    }

    private fun canliTus(e: KeyEvent, basti: Boolean, ok: Boolean): Boolean {
        if (liste.visibility == View.VISIBLE) {
            if (e.keyCode == KeyEvent.KEYCODE_BACK || e.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                if (!basti) liste.visibility = View.GONE
                return true
            }
            return super.dispatchKeyEvent(e)
        }
        when {
            ok || e.keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> if (!basti) {
                listeyiAc()
            }
            e.keyCode == KeyEvent.KEYCODE_DPAD_UP || e.keyCode == KeyEvent.KEYCODE_CHANNEL_UP -> if (basti) kanalaGec(calma.sira + 1)
            e.keyCode == KeyEvent.KEYCODE_DPAD_DOWN || e.keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN -> if (basti) kanalaGec(calma.sira - 1)
            e.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> if (!basti) parcalariAc()
            e.keyCode == KeyEvent.KEYCODE_INFO -> if (!basti) bilgiGoster()
            else -> return super.dispatchKeyEvent(e)
        }
        return true
    }

    private fun filmTus(e: KeyEvent, basti: Boolean, ok: Boolean): Boolean {
        val p = oynatici ?: return false
        val acik = gorunum.isControllerFullyVisible
        if (e.keyCode == KeyEvent.KEYCODE_BACK) {
            if (!tv) return super.dispatchKeyEvent(e)
            if (sonrakiKart.visibility == View.VISIBLE) { if (!basti) { sonrakiKapatildi = true; sonrakiKart.visibility = View.GONE }; return true }
            if (acik) { if (!basti) gorunum.hideController(); return true }
            return super.dispatchKeyEvent(e)
        }
        // Düğmeler açıkken en üstteyken bir kez daha yukarı basmak da paneli açar
        if (e.keyCode == KeyEvent.KEYCODE_DPAD_UP && (!acik || currentFocus?.focusSearch(View.FOCUS_UP).let { it == null || it === currentFocus })) {
            if (basti && e.repeatCount == 0) parcalariAc()
            return true
        }
        if (acik) return gorunum.dispatchKeyEvent(e) || super.dispatchKeyEvent(e)
        when {
            ok -> if (basti && e.repeatCount == 0) {
                if (sonrakiKart.visibility == View.VISIBLE) sonrakineGec()
                else { p.pause(); gorunum.showController() }
            }
            e.keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> if (basti) sar(-atlama(e.repeatCount))
            e.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> if (basti) sar(atlama(e.repeatCount))
            else -> return gorunum.dispatchKeyEvent(e) || super.dispatchKeyEvent(e)
        }
        return true
    }

    /** Tuş basılı tutulursa sarma hızlanır. */
    private fun atlama(tekrar: Int) = when { tekrar < 5 -> 10_000L; tekrar < 20 -> 30_000L; else -> 60_000L }

    private fun sar(ms: Long) {
        val p = oynatici ?: return
        if (!p.isCurrentMediaItemSeekable) return
        val sure = if (p.duration == C.TIME_UNSET) Long.MAX_VALUE else maxOf(0L, p.duration - 2000)
        val hedef = (p.currentPosition + ms).coerceIn(0L, sure)
        p.seekTo(hedef)
        konum = hedef
        val s = hedef / 1000
        mesaj((if (ms < 0) "◀◀  " else "▶▶  ") + String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60), 1200)
    }

    private companion object { const val PARCA_ADI = "Ses ve altyazı"; const val DOLDUR = "Ekranı doldur"; const val DIGER = "Diğer"; val YAZI_BOYU = floatArrayOf(0.8f, 1f, 1.3f, 1.6f) }
}
