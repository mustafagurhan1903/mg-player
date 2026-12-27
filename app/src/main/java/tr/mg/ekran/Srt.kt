package tr.mg.ekran

/** Tek altyazı satırı; süreler milisaniye. */
class AltyaziSatiri(val bas: Long, val son: Long, val metin: String)

object Srt {
    private val sure = Regex("""(?:(\d+):)?(\d{1,2}):(\d{2})[,.](\d{1,3})\s*-->\s*(?:(\d+):)?(\d{1,2}):(\d{2})[,.](\d{1,3})""")
    private val etiket = Regex("""<[^>]{1,60}>|\{\\[^}]*\}""")

    private fun ms(g: List<String>, i: Int) =
        ((g[i].toLongOrNull() ?: 0) * 3600 + g[i + 1].toLong() * 60 + g[i + 2].toLong()) * 1000 + g[i + 3].padEnd(3, '0').toLong()

    fun coz(ham: String): List<AltyaziSatiri> {
        val cikti = ArrayList<AltyaziSatiri>()
        val satirlar = ham.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var i = 0
        while (i < satirlar.size) {
            val m = sure.find(satirlar[i++]) ?: continue
            val metin = ArrayList<String>()
            while (i < satirlar.size && satirlar[i].isNotBlank()) metin += satirlar[i++].replace(etiket, "").trim()
            val g = m.groupValues
            val t = metin.filter { it.isNotEmpty() }.joinToString("\n")
            if (t.isNotEmpty()) cikti += AltyaziSatiri(ms(g, 1), ms(g, 5), t)
        }
        return cikti.sortedBy { it.bas }
    }

    fun bul(l: List<AltyaziSatiri>, konum: Long): String =
        l.asSequence().takeWhile { it.bas <= konum }.filter { konum < it.son }.joinToString("\n") { it.metin }
}
