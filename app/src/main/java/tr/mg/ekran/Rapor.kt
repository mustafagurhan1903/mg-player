package tr.mg.ekran

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/** Hata raporu. Adres, kullanıcı adı ve şifre yazılmaz; yalnızca kullanıcı isterse paylaşılır. */
object Rapor {
    private var dosya: File? = null
    private var gizli: List<String> = emptyList()

    fun baslat(c: Context) {
        if (dosya != null) return
        dosya = File(c.filesDir, "rapor.txt")
        val u = c.applicationContext
        val eski = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            hesapGuncelle(Hesap.oku(u))
            yaz("ÇÖKME " + e.stackTraceToString().lines().take(25).joinToString("\n"))
            if (eski != null) eski.uncaughtException(t, e) else exitProcess(2)
        }
    }

    fun hesapGuncelle(h: Hesap?) {
        gizli = if (h == null) emptyList() else listOf(h.sunucu.substringAfter("://").substringBefore(':').substringBefore('/'), h.kullanici, h.sifre)
    }

    @Synchronized
    fun yaz(m: String) {
        val d = dosya ?: return
        try {
            if (d.length() > 60_000) d.writeText(d.readText().takeLast(30_000))
            d.appendText(SimpleDateFormat("dd.MM HH:mm:ss", Locale.ROOT).format(Date()) + "  " + gizle(m, gizli) + "\n")
        } catch (_: Exception) { }
    }

    fun metin(): String = "MG Player ${BuildConfig.VERSION_NAME}\n${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n\n" +
        (try { dosya?.readText()?.takeLast(12_000) } catch (_: Exception) { null } ?: "Kayıt yok.")
}
