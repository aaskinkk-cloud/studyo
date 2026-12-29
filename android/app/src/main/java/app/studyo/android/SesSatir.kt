package app.studyo.android

/** 5.74: seslendirme kayıtlarının katman satırları (Android'siz; SesSatirTest ile sınanır). */
object SesSatir {
    /** Uygulamanın okuduğu metin mi (okuyucu), Ahmet'in kendi kaydı mı. */
    fun okuyucuMu(s: SesKaydi): Boolean = s.yol.substringAfterLast('/').startsWith("okuyucu_")
    fun ad(s: SesKaydi): String = (if (okuyucuMu(s)) "Okuyucu" else "Sesim") + if (s.no > 0) " ${s.no}" else ""
    fun acik(s: SesKaydi): Boolean = s.ses > 0.001f
    /** Yeni kaydın numarası: aynı türde en büyük + 1 (kayıt taşınınca ya da başkası silinince adı değişmez). */
    fun yeniNo(l: List<SesKaydi>, okuyucu: Boolean): Int = (l.filter { okuyucuMu(it) == okuyucu }.maxOfOrNull { it.no } ?: 0) + 1
    /** Numarasız eski kayıtlara zaman sırasıyla numara verir. */
    fun numarala(l: List<SesKaydi>): List<SesKaydi> {
        if (l.none { it.no <= 0 }) return l
        val c = ArrayList(l)
        for (i in c.indices.sortedBy { c[it].basMs }) if (c[i].no <= 0) c[i] = c[i].copy(no = yeniNo(c, okuyucuMu(c[i])))
        return c
    }
    /** Satır sırası sabittir: önce kendi kayıtları, sonra okuyucu; kayıt sağa sola taşınınca satırı yer değiştirmez. */
    fun satirlar(l: List<SesKaydi>): List<SesKaydi> = l.sortedWith(compareBy({ okuyucuMu(it) }, { it.no }, { it.id }))
    /** Dışa aktarma: açık kayıtlar şeritlere dağıtılır; aynı şeritte üst üste binen olmaz (binenler birlikte duyulur). */
    fun seritler(l: List<SesKaydi>, toplam: Long): List<List<SesKaydi>> {
        val s = ArrayList<ArrayList<SesKaydi>>()
        for (k in l.filter { acik(it) && it.basMs < toplam }.sortedBy { it.basMs })
            (s.firstOrNull { x -> x.last().let { it.basMs + it.sureMs } <= k.basMs } ?: ArrayList<SesKaydi>().also { s += it }) += k
        return s
    }
}

/** 5.74: kapat/aç — açınca kapatmadan önceki düzey (ör. %137) geri gelir; önceden hep %100 oluyordu. */
fun SesKaydi.acKapa(): SesKaydi = if (ses > 0.001f) copy(ses = 0f, oncekiSes = ses) else copy(ses = if (oncekiSes > 0.001f) oncekiSes else 1f)
fun KatmanOge.acKapa(): KatmanOge = if (ses > 0.001f) copy(ses = 0f, oncekiSes = ses) else copy(ses = if (oncekiSes > 0.001f) oncekiSes else 1f)
fun Muzik.acKapa(): Muzik = if (ses > 0.001f) copy(ses = 0f, oncekiSes = ses) else copy(ses = if (oncekiSes > 0.001f) oncekiSes else 0.5f)
