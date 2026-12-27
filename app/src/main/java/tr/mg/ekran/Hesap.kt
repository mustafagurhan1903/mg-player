package tr.mg.ekran

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

const val AJAN = "MGEkran/1.0 (Android TV)"

/** Xtream hesabı. Bilgiler Android Keystore anahtarıyla şifrelenip yalnızca cihazda saklanır. */
class Hesap(val sunucu: String, val kullanici: String, val sifre: String) {

    val kimlik: String by lazy {
        MessageDigest.getInstance("SHA-256").digest("$sunucu|$kullanici".toByteArray())
            .take(8).joinToString("") { "%02x".format(it) }
    }

    private fun yol(tur: String, id: String, uzanti: String) =
        "$sunucu/$tur/${Uri.encode(kullanici)}/${Uri.encode(sifre)}/${Uri.encode(id)}.${Uri.encode(uzanti)}"

    fun canli(id: String, hls: Boolean) = yol("live", id, if (hls) "m3u8" else "ts")
    fun film(id: String, uzanti: String) = yol("movie", id, uzanti)
    fun bolum(id: String, uzanti: String) = yol("series", id, uzanti)

    /** player_api.php çağrısı; yanıt akışını döndürür. */
    fun ac(parametreler: Map<String, String>): InputStream {
        val u = Uri.parse("$sunucu/player_api.php").buildUpon()
            .appendQueryParameter("username", kullanici)
            .appendQueryParameter("password", sifre)
        parametreler.forEach { (k, v) -> u.appendQueryParameter(k, v) }
        var adres = URL(u.build().toString())
        repeat(4) {
            val b = adres.openConnection() as HttpURLConnection
            b.connectTimeout = 15000
            b.readTimeout = 60000
            b.instanceFollowRedirects = false
            b.setRequestProperty("User-Agent", AJAN)
            val kod = b.responseCode
            if (kod in 300..399) {
                val yeni = b.getHeaderField("Location") ?: throw IOException("HTTP $kod")
                b.disconnect()
                adres = URL(adres, yeni)
            } else {
                if (kod != 200) { b.disconnect(); throw IOException("HTTP $kod") }
                return b.inputStream
            }
        }
        throw IOException("Çok fazla yönlendirme")
    }

    fun json(parametreler: Map<String, String>): JSONObject =
        JSONObject(ac(parametreler).use { it.bufferedReader().readText() })

    /** Büyük listeleri 6 saat cihazda tutar; sunucuya ulaşılamazsa eski kopyayı verir. */
    fun liste(c: Context, islem: String): InputStream {
        val klasor = File(c.cacheDir, "liste").apply { mkdirs() }
        val dosya = File(klasor, "$kimlik-$islem.json")
        if (dosya.exists() && System.currentTimeMillis() - dosya.lastModified() < 6 * 3600_000L) return dosya.inputStream()
        val gecici = File.createTempFile("ind", ".tmp", klasor)
        try {
            ac(mapOf("action" to islem)).use { g -> gecici.outputStream().use { g.copyTo(it) } }
            val ilk = gecici.inputStream().use { it.read() }
            if (ilk != '['.code && ilk != '{'.code) throw IOException("Geçersiz yanıt")
            if (!gecici.renameTo(dosya)) throw IOException("Yazılamadı")
        } catch (e: IOException) {
            if (!dosya.exists()) throw e
        } finally {
            gecici.delete()
        }
        return dosya.inputStream()
    }

    companion object {
        private const val ANAHTAR = "mgekran"
        @Volatile private var bellek: Hesap? = null

        fun listeleriSil(c: Context) { File(c.cacheDir, "liste").deleteRecursively() }

        fun adresDuzelt(ham: String): String {
            var s = ham.trim()
            if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "http://$s"
            return s.substringBefore("?").substringBefore("/player_api.php").substringBefore("/get.php").trimEnd('/')
        }

        private fun ayar(c: Context) = c.getSharedPreferences("hesap", Context.MODE_PRIVATE)

        private fun anahtar(): SecretKey {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (ks.getKey(ANAHTAR, null) as? SecretKey)?.let { return it }
            val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            g.init(
                KeyGenParameterSpec.Builder(ANAHTAR, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
            return g.generateKey()
        }

        fun sifrele(metin: String): String {
            val s = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, anahtar()) }
            return Base64.encodeToString(s.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(s.doFinal(metin.toByteArray()), Base64.NO_WRAP)
        }

        fun coz(v: String?): String? = try {
            v?.split(':')?.let { (iv, veri) ->
                val s = Cipher.getInstance("AES/GCM/NoPadding")
                s.init(Cipher.DECRYPT_MODE, anahtar(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
                String(s.doFinal(Base64.decode(veri, Base64.NO_WRAP)))
            }
        } catch (_: Exception) { null }

        fun kaydet(c: Context, h: Hesap) {
            val sifreci = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, anahtar()) }
            val metin = JSONObject().put("s", h.sunucu).put("k", h.kullanici).put("p", h.sifre).toString()
            ayar(c).edit()
                .putString("iv", Base64.encodeToString(sifreci.iv, Base64.NO_WRAP))
                .putString("veri", Base64.encodeToString(sifreci.doFinal(metin.toByteArray()), Base64.NO_WRAP))
                .apply()
            bellek = h
        }

        @Synchronized
        fun oku(c: Context): Hesap? {
            bellek?.let { return it }
            val iv = ayar(c).getString("iv", null) ?: return null
            val veri = ayar(c).getString("veri", null) ?: return null
            return try {
                val sifreci = Cipher.getInstance("AES/GCM/NoPadding")
                sifreci.init(Cipher.DECRYPT_MODE, anahtar(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
                val j = JSONObject(String(sifreci.doFinal(Base64.decode(veri, Base64.NO_WRAP))))
                Hesap(j.getString("s"), j.getString("k"), j.getString("p")).also { bellek = it }
            } catch (e: Exception) {
                null // Anahtar bozulmuşsa yeniden giriş istenir
            }
        }

        fun sil(c: Context) {
            bellek = null
            ayar(c).edit().clear().apply()
            listeleriSil(c)
        }
    }
}
