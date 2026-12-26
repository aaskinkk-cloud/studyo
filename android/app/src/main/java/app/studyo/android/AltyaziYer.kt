package app.studyo.android

import kotlin.math.abs
import kotlin.math.roundToInt

/** 5.65: altyazı satırının çizelgede taşınması, kısaltılması, bölünmesi. İki altyazı üst üste gelirse videoda yalnız biri görünür;
 *  bu yüzden satır hep boş yere oturur: komşusuna dayanır, istenen yer doluysa en yakın boşluğa geçer. Kelime zamanları satırla birlikte gider. */
object AltyaziYer {
    const val EN_AZ = 300L

    /** Öbür satırların kapladığı yerler. Satır zaten komşusuna biraz biniyorsa (otomatik altyazıda 150 ms) o kısım sayılmaz. */
    private fun dolu(l: List<Altyazi>, a: Altyazi?): List<LongRange> = l.filter { it.id != a?.id && it.sonMs > it.basMs }.map { o ->
        if (a == null || o.sonMs <= a.basMs || o.basMs >= a.sonMs) o.basMs..o.sonMs
        else if (o.basMs < a.basMs) o.basMs..a.basMs else a.sonMs..maxOf(o.sonMs, a.sonMs) }.filter { it.last > it.first }.sortedBy { it.first }

    /** L uzunluğundaki satırın istenen başlangıca en yakın boş yeri; sığacak boşluk yoksa null. */
    private fun yer(d: List<LongRange>, L: Long, istenen: Long, toplam: Long): Long? {
        var b = 0L; var en: Long? = null
        fun dene(x: Long, y: Long) { if (y - x < L) return; val v = istenen.coerceIn(x, y - L); val e = en; if (e == null || abs(v - istenen) < abs(e - istenen)) en = v }
        for (r in d) { dene(b, minOf(r.first, toplam)); b = maxOf(b, r.last) }
        dene(b, toplam); return en
    }
    private fun kaydir(a: Altyazi, bas: Long): Altyazi { val f = bas - a.basMs
        return a.copy(basMs = bas, sonMs = a.sonMs + f, kelimeler = a.kelimeler.map { it.copy(basMs = it.basMs + f, sonMs = it.sonMs + f) }) }

    fun tasi(l: List<Altyazi>, id: String, yeniBas: Long, toplam: Long): List<Altyazi> { val a = l.firstOrNull { it.id == id } ?: return l
        val y = yer(dolu(l, a), a.sonMs - a.basMs, yeniBas, toplam) ?: return l
        return l.map { if (it.id == id) kaydir(a, y) else it }.sortedBy { it.basMs } }

    /** yan: -1 başı, 1 sonu; ms: ucun yeni yeri (komşuda ve video sonunda durur, en az 0,3 sn kalır). */
    fun uc(l: List<Altyazi>, id: String, yan: Int, ms: Long, toplam: Long): List<Altyazi> { val a = l.firstOrNull { it.id == id } ?: return l; val d = dolu(l, a)
        val y = if (yan < 0) { val alt = d.filter { it.last <= a.basMs }.maxOfOrNull { it.last } ?: 0L; a.copy(basMs = ms.coerceAtMost(a.sonMs - EN_AZ).coerceAtLeast(minOf(alt, a.basMs))) }
            else { val ust = d.filter { it.first >= a.sonMs }.minOfOrNull { it.first } ?: toplam; a.copy(sonMs = ms.coerceAtLeast(a.basMs + EN_AZ).coerceAtMost(maxOf(ust, a.sonMs))) }
        return l.map { if (it.id == id) y else it }.sortedBy { it.basMs } }

    /** t anından ikiye böler; yazı kelime zamanına (yoksa süreye) göre paylaşılır. Uçlara 0,3 sn'den yakınsa null. */
    fun bol(l: List<Altyazi>, id: String, t: Long, yeniId: String): List<Altyazi>? { val a = l.firstOrNull { it.id == id } ?: return null
        if (t < a.basMs + EN_AZ || t > a.sonMs - EN_AZ) return null
        val k = a.kelimeler; val s = a.metin.split(Regex("\\s+")).filter { it.isNotEmpty() }; val n = if (k.isNotEmpty()) k.size else s.size
        val b = if (n < 2) 0 else (if (k.isNotEmpty()) k.count { (it.basMs + it.sonMs) / 2 < t } else (n * (t - a.basMs).toFloat() / (a.sonMs - a.basMs)).roundToInt()).coerceIn(1, n - 1)
        fun yazi(x: Int, y: Int) = if (n < 2) a.metin else if (k.isNotEmpty()) k.subList(x, y).joinToString(" ") { it.metin } else s.subList(x, y).joinToString(" ")
        val i1 = a.copy(sonMs = t, metin = yazi(0, b), kelimeler = if (n < 2) k else k.take(b))
        val i2 = a.copy(id = yeniId, basMs = t, metin = yazi(b, n), kelimeler = if (n < 2) k else k.drop(b))
        return l.flatMap { if (it.id == id) listOf(i1, i2) else listOf(it) }.sortedBy { it.basMs } }

    /** Aynı satırdan bir tane daha: hemen arkasına, orası doluysa en yakın boşluğa. */
    fun cogalt(l: List<Altyazi>, id: String, toplam: Long, yeniId: String): List<Altyazi>? { val a = l.firstOrNull { it.id == id } ?: return null
        val y = yer(dolu(l, null), a.sonMs - a.basMs, a.sonMs, toplam) ?: return null
        return (l + kaydir(a, y).copy(id = yeniId)).sortedBy { it.basMs } }
}
