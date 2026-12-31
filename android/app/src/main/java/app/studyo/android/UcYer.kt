package app.studyo.android

/** 5.68: çizelgedeki çubukların taşınması ve iki ucunun ayarlanması (Android'siz; UcYerTest ile sınanır). Zamanlar ms. */
object UcYer {
    const val EN_AZ = 300L

    /** Gövdeden taşıma: süre korunur, [lo, hi] dışına çıkmaz. Çubuk alanın tamamını kaplıyorsa kayacak yer yoktur:
     *  ileri sürükleyince başı, geri sürükleyince sonu kısalır (çubuk parmağın altında ölü kalmaz). */
    fun tasi(bas: Long, son: Long, d: Long, lo: Long, hi: Long): Pair<Long, Long> {
        if (hi - lo < EN_AZ) return bas to son
        val b0 = bas.coerceIn(lo, hi); val s0 = son.coerceIn(b0, hi); val sure = s0 - b0
        if (tamMi(b0, s0, lo, hi)) {
            val az = ((hi - lo) / 3).coerceIn(EN_AZ, 1000L)
            return if (d >= 0) (lo + d).coerceAtMost(hi - az) to hi else lo to (hi + d).coerceAtLeast(lo + az)
        }
        val b = (b0 + d).coerceIn(lo, hi - sure); return b to b + sure
    }
    fun tamMi(bas: Long, son: Long, lo: Long, hi: Long) = son - bas >= hi - lo - 50

    /** Bir ucu hedefe götürür. yan: -1 başı, 1 sonu. Öbür uç yerinde kalır, en az enAz sürer. */
    fun uc(bas: Long, son: Long, yan: Int, hedef: Long, lo: Long, hi: Long, enAz: Long = EN_AZ): Pair<Long, Long> =
        if (yan < 0) hedef.coerceAtMost(son - enAz).coerceAtLeast(lo) to son
        else bas to hedef.coerceAtLeast(bas + enAz).coerceAtMost(maxOf(hi, bas + enAz))

    /** Klibin kesilen başı nereye kadar geri gelebilir: aynı videodan başka bir klip o bölümü zaten gösteriyorsa onun bittiği yere, yoksa kaynağın başına. */
    fun klipKaynakBas(l: List<Klip>, i: Int): Long { val k = l[i]
        return l.filterIndexed { j, x -> j != i && !x.foto && x.uri == k.uri && x.sonMs <= k.basMs }.maxOfOrNull { it.sonMs } ?: 0L }
    fun klipKaynakSon(l: List<Klip>, i: Int): Long { val k = l[i]
        return maxOf(k.sonMs, l.filterIndexed { j, x -> j != i && !x.foto && x.uri == k.uri && x.basMs >= k.sonMs }.minOfOrNull { it.basMs } ?: k.kaynakSureMs) }
}

/** 5.68: klibin içinde duran yazılar (tur: arkada | takip) — çizelgede tutulup taşınır. Zamanlar kaynağın zamanı (ms); fotoğrafta fotoğrafın kendi zamanı.
 *  zk: klibin ekrandaki hali (Proje.zKlip; geçiş örtüşmesi düşülmüş). */
object KlipEk {
    /** 5.79: Etrafında yazılarının türü "etraf:<yazı kimliği>" (bir klipte birden çok olabilir). */
    const val ETRAF = "etraf:"
    fun etrafMi(tur: String) = tur.startsWith(ETRAF)
    fun etraf(k: Klip, tur: String): EtrafYazi? = k.arkada?.etraf?.firstOrNull { ETRAF + it.id == tur && it.metin.isNotBlank() }
    fun lo(k: Klip): Long = if (k.foto) 0L else k.basMs
    fun hi(k: Klip, zk: Klip): Long = lo(k) + zk.sureMs

    /** Yazının klip içindeki aralığı; bu parçada hiç görünmüyorsa null (bölünen klibin öbür yarısı). */
    fun aralik(k: Klip, zk: Klip, tur: String): Pair<Long, Long>? {
        val lo = lo(k); val hi = hi(k, zk)
        val (b, s) = when (tur) {
            "arkada" -> { val a = k.arkada?.takeIf { it.asil } ?: return null; if (a.metin.isBlank()) lo to hi else a.basMs to (if (a.sonMs < 0) hi else a.sonMs) }
            else -> if (etrafMi(tur)) { val e = etraf(k, tur) ?: return null; e.basMs to (if (e.sonMs < 0) hi else e.sonMs) } else { val t = k.takip ?: return null; t.basMs to Katman.takipSon(t) }
        }
        val x = b.coerceAtLeast(lo); val y = s.coerceAtMost(hi)
        return if (y - x < 100) null else x to y
    }

    /** Yeni aralığı klibe yazar; null = o uç değişmedi. Klip ucuna dayanan yazı "klip boyunca" kalır (klip uzayınca onunla uzar). */
    fun yaz(k: Klip, zk: Klip, tur: String, bas: Long?, son: Long?): Klip {
        val lo = lo(k); val hi = hi(k, zk)
        return when (tur) {
            "arkada" -> k.copy(arkada = k.arkada?.let { a -> a.copy(basMs = if (bas == null) a.basMs else if (bas <= lo + 20) 0L else bas, sonMs = if (son == null) a.sonMs else if (son >= hi - 20) -1L else son) })
            else -> if (etrafMi(tur)) k.copy(arkada = k.arkada?.let { a -> a.copy(etraf = a.etraf.map { e -> if (ETRAF + e.id != tur) e else e.copy(basMs = if (bas == null) e.basMs else if (bas <= lo + 20) 0L else bas, sonMs = if (son == null) e.sonMs else if (son >= hi - 20) -1L else son) }) })
                else k.copy(takip = k.takip?.let { t -> t.copy(basMs = bas ?: t.basMs, sonMs = if (son == null) t.sonMs else if (son >= hi - 20) (if (k.foto) hi else k.sonMs) else son) })
        }
    }

    /** Fotoğraf ofs ms'den bölününce ikinci parçadaki yazı aynı anda görünmeye devam eder (videoda zaman kaynağa bağlı, gerek yok). */
    fun fotoBol(k: Klip, ofs: Long): Klip { val a = k.arkada ?: return k
        if (!k.foto || (a.basMs <= 0 && a.sonMs < 0 && a.etraf.all { it.basMs <= 0 && it.sonMs < 0 })) return k
        fun b(x: Long) = (x - ofs).coerceAtLeast(0)
        fun s(x: Long) = if (x < 0) -1L else (x - ofs).coerceAtLeast(0)
        return k.copy(arkada = a.copy(basMs = b(a.basMs), sonMs = s(a.sonMs), etraf = a.etraf.map { it.copy(basMs = b(it.basMs), sonMs = s(it.sonMs)) })) }
}

/** 5.71: "Kadrajı doldur"un görünür sonucu olur mu — klibin en/boy oranı video biçiminden farklı mı (Android'siz; UcYerTest ile sınanır). */
object KadrajOran {
    fun kare(bicim: String): Float = when (bicim) { "9:16" -> 9f / 16f; "1:1" -> 1f; else -> 16f / 9f }
    /** Sığdır'da kenarda boşluk kalır mı (oran farkı %1,5'ten büyük). Ölçü bilinmiyorsa true (boşluk olabilir). */
    fun bosluk(gen: Int, yuk: Int, bicim: String): Boolean {
        if (gen <= 0 || yuk <= 0) return true
        val r = gen.toFloat() / yuk / kare(bicim); return r > 1.015f || r < 1f / 1.015f
    }
    /** Kayıtlı ölçünün oranı dosyanınkiyle uyuşuyor mu (uyuşmazsa sığdır/doldur yanlış hesaplanır). */
    fun ayni(gen: Int, yuk: Int, gercekGen: Int, gercekYuk: Int): Boolean {
        if (gercekGen <= 0 || gercekYuk <= 0) return true
        if (gen <= 0 || yuk <= 0) return false
        val r = (gen.toFloat() / yuk) / (gercekGen.toFloat() / gercekYuk); return r in 0.98f..1.02f
    }
    /** Düğmeye basınca yazılacak sonuç: once = değişmeden önceki klipler. */
    fun sonuc(once: List<Klip>, bicim: String, doldur: Boolean): String {
        val n = once.count { it.doldur != doldur && !it.yolEtkin && bosluk(it.gen, it.yuk, bicim) }
        val oranli = once.count { !bosluk(it.gen, it.yuk, bicim) }
        return if (doldur) when {
            n > 0 -> "Kadrajı doldur açık · $n klipte kenar boşluğu kapandı"
            oranli == once.size -> "Kadrajı doldur açık · kliplerin hepsi zaten $bicim, görüntü değişmez"
            else -> "Kadrajı doldur açık · klipler zaten kareyi dolduruyor"
        } else if (n > 0) "Kadrajı doldur kapalı · $n klip tam görünüyor, kenarı boş kalır" else "Kadrajı doldur kapalı · görüntü değişmez"
    }
}
