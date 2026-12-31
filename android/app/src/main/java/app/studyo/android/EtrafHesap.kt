package app.studyo.android

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** 5.79: "Etrafında" yazının yer hesabı (Android'siz; EtrafTest ile sınanır). Yazı, başın ya da nesnenin GERÇEK dış çizgisine oturur. */
object EtrafHesap {
    const val SATIR = 128

    /** Bir maske karesinin sıra sıra sol / sağ kenarı (0…1, maske eni). Boş sırada sag < sol. */
    class Kare(val ms: Long, val sol: FloatArray, val sag: FloatArray) { fun dolu(j: Int) = sag[j] > sol[j] }
    fun kare(ms: Long, m: ByteArray, w: Int, h: Int): Kare {
        val sol = FloatArray(SATIR) { 2f }; val sag = FloatArray(SATIR) { -1f }; val enAz = max(2, w / 90)
        for (y in 0 until h) {
            val b = y * w; var x0 = -1; var x1 = -1; var n = 0
            for (x in 0 until w) if ((m[b + x].toInt() and 255) >= 128) { if (x0 < 0) x0 = x; x1 = x; n++ }
            if (n < enAz) continue
            val j = (y * SATIR / h).coerceAtMost(SATIR - 1)
            sol[j] = min(sol[j], x0.toFloat() / w); sag[j] = max(sag[j], (x1 + 1f) / w)
        }
        return Kare(ms, sol, sag)
    }

    /** Baş (kişide) ya da nesnenin tamamı: orta x, üst, boy, en — hepsi maske oranı. */
    class Bas(val cx: Float, val ust: Float, val boy: Float, val en: Float)
    fun bas(k: Kare, w: Int, h: Int, kisi: Boolean): Bas? {
        val ust = (0 until SATIR - 1).firstOrNull { k.dolu(it) && k.dolu(it + 1) } ?: return null
        val son = (SATIR - 1 downTo ust).first { k.dolu(it) }
        fun en(j: Int) = if (k.dolu(j)) (k.sag[j] - k.sol[j]) * w else 0f
        fun y(j: Int) = (j - ust + 1) * h.toFloat() / SATIR
        var alt = son
        if (kisi) {
            // boyun: baş genişledikten sonra belirgin daralan yer; altında omuz yeniden genişler
            var mx = 0f; var boyun = -1; var ilk = -1f
            for (j in ust..son) {
                mx = max(mx, en(j))
                if (ilk < 0f && y(j) >= 0.9f * mx) ilk = mx
                if (y(j) > 0.7f * mx && en(j) < 0.84f * mx) {
                    var n = j; var i = j
                    while (i <= son && en(i) < mx * 1.02f) { if (en(i) < en(n)) n = i; i++ }
                    if (i <= son || son < SATIR - 2) boyun = n
                    break
                }
            }
            // boyun görünmüyorsa (uzun saç, atkı, kapüşon): baş boyu ≈ 1,3 × baş eni
            alt = if (boyun > 0) boyun else min(son, ust + ceil(1.3f * (if (ilk > 0f) ilk else mx) * SATIR / h).toInt())
        } else {
            val mx = (ust..son).maxOf { en(it) }; alt = min(son, ust + ceil(2.2f * mx * SATIR / h).toInt())
        }
        if (alt <= ust) alt = min(son, ust + 1)
        val n = alt - ust; var t = 0f; var a = 0
        for (j in ust + n / 10..ust + n * 7 / 10) if (k.dolu(j)) { t += (k.sol[j] + k.sag[j]) / 2f; a++ }
        val cx = if (a > 0) t / a else (k.sol[ust] + k.sag[ust]) / 2f
        return Bas(cx, ust.toFloat() / SATIR, (n + 1f) / SATIR, (ust..alt).maxOf { en(it) } / w)
    }

    /** Başın klip boyunca izi. Süzgeç zamanda ortalanmıştır: yazı başın gerisinde kalmaz, titremez. */
    class Iz private constructor(val kareler: List<Kare>, private val cx: FloatArray, private val ust: FloatArray, private val boy: FloatArray, private val en: FloatArray) {
        class An(val cx: Float, val ust: Float, val boy: Float, val en: Float)
        private fun sira(ms: Long): Int { var lo = 0; var hi = kareler.lastIndex; if (ms <= kareler[0].ms) return 0
            while (lo < hi) { val m = (lo + hi + 1) / 2; if (kareler[m].ms <= ms) lo = m else hi = m - 1 }; return lo }
        fun an(ms: Long): An {
            val i = sira(ms); if (i >= kareler.lastIndex) return An(cx[i], ust[i], boy[i], en[i])
            val f = ((ms - kareler[i].ms).toFloat() / (kareler[i + 1].ms - kareler[i].ms).coerceAtLeast(1)).coerceIn(0f, 1f)
            fun g(d: FloatArray) = d[i] + (d[i + 1] - d[i]) * f
            return An(g(cx), g(ust), g(boy), g(en))
        }
        /** Yazının göründüğü sürede baştan dışarı en çok nereye taşılıyor: [sol, sağ] uzaklık (kaynak eni oranı), sıra 0 = başın üstü.
         *  Tek karelik çıkıntı (el, bulanıklık) sayılmaz; NaN = o yükseklikte nesne yok. */
        fun kontur(bas: Long, son: Long): Array<FloatArray> {
            val r = an(bas); var l = kareler.indices.filter { kareler[it].ms in bas..son }; if (l.isEmpty()) l = listOf(sira(bas))
            if (l.size > 48) { val s = l; l = List(48) { s[it * (s.size - 1) / 47] } }
            val o = Array(2) { FloatArray(SATIR) { Float.NaN } }; val d = FloatArray(l.size)
            for (yan in 0..1) for (j in 0 until SATIR) {
                var n = 0
                for (i in l) { val olc = (en[i] / r.en.coerceAtLeast(0.01f)).coerceIn(0.5f, 2f); val s = (ust[i] * SATIR + j * olc).toInt(); if (s !in 0 until SATIR) continue
                    val k = kareler[i]; if (k.dolu(s)) d[n++] = (if (yan == 0) cx[i] - k.sol[s] else k.sag[s] - cx[i]) / olc }
                if (n * 4 < l.size) continue
                d.sort(0, n); o[yan][j] = max(0f, d[((n - 1) * 0.85f).toInt()])
            }
            return o
        }
        companion object {
            fun kur(kareler: List<Kare>, w: Int, h: Int, kisi: Boolean): Iz? {
                if (kareler.isEmpty()) return null
                val b = kareler.map { bas(it, w, h, kisi) }; if (b.all { it == null }) return null
                val v = BooleanArray(b.size) { b[it] != null }
                fun dizi(f: (Bas) -> Float) = FloatArray(b.size) { i -> b[i]?.let(f) ?: 0f }.also { doldur(it, v, kareler) }
                val ms = LongArray(b.size) { kareler[it].ms }
                return Iz(kareler, yumusat(ortanca(dizi { it.cx }), ms, 110f), yumusat(ortanca(dizi { it.ust }), ms, 110f), yumusat(ortanca(dizi { it.boy }), ms, 400f), yumusat(ortanca(dizi { it.en }), ms, 400f))
            }
            private fun doldur(d: FloatArray, v: BooleanArray, k: List<Kare>) {
                var once = -1
                for (i in d.indices) if (v[i]) {
                    if (once < 0) for (j in 0 until i) d[j] = d[i]
                    else for (j in once + 1 until i) d[j] = d[once] + (d[i] - d[once]) * (k[j].ms - k[once].ms) / (k[i].ms - k[once].ms).coerceAtLeast(1).toFloat()
                    once = i
                }
                if (once >= 0) for (j in once + 1 until d.size) d[j] = d[once]
            }
            private fun ortanca(d: FloatArray) = if (d.size < 5) d else FloatArray(d.size) { i -> val a = FloatArray(5) { d[(i + it - 2).coerceIn(0, d.lastIndex)] }; a.sort(); a[2] }
            private fun yumusat(d: FloatArray, ms: LongArray, sigma: Float) = FloatArray(d.size) { i ->
                var t = 0f; var a = 0f
                for (yon in intArrayOf(-1, 1)) { var j = if (yon < 0) i else i + 1
                    while (j in d.indices) { val dt = abs(ms[j] - ms[i]).toFloat(); if (dt > 3f * sigma) break
                        val g = exp(-dt * dt / (2f * sigma * sigma)); t += d[j] * g; a += g; j += yon } }
                t / a
            }
        }
    }

    // ---- satır bölme ----
    /** Kelimeleri n satıra böler: satırlar birbirine en yakın uzunlukta; mümkünse virgülden sonra bölünür. */
    fun dengeli(k: List<String>, n: Int): List<String> {
        if (n >= k.size) return k; if (n <= 1) return listOf(k.joinToString(" "))
        fun uz(i: Int, j: Int) = (i until j).sumOf { k[it].length } + (j - i - 1)
        val enc = Array(n + 1) { DoubleArray(k.size + 1) { Double.MAX_VALUE } }; val yol = Array(n + 1) { IntArray(k.size + 1) }; enc[0][0] = 0.0
        for (s in 1..n) for (j in s..k.size) for (i in s - 1 until j) { if (enc[s - 1][i] == Double.MAX_VALUE) continue
            val u = uz(i, j).toDouble(); val d = enc[s - 1][i] + u * u * u * (if ((i until j - 1).any { k[it].last() in ",.;:!?" }) 3.0 else 1.0); if (d < enc[s][j]) { enc[s][j] = d; yol[s][j] = i } }
        val o = ArrayList<String>(); var j = k.size
        for (s in n downTo 1) { val i = yol[s][j]; o += k.subList(i, j).joinToString(" "); j = i }
        return o.reversed()
    }
    /** fazla: dar yerde denenecek ek satır sayısı.
     *  Enter varsa aynen. Yoksa: Fısıltı'da her kelime bir satır (en çok 7), öbürlerinde kısa dengeli satırlar; Taç'ta tek yay, çok uzunsa iki-üç yay. */
    fun satirlar(metin: String, stil: String, yer: String, fazla: Int = 0): List<String> {
        val l = metin.lines().map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }
        if (l.isEmpty()) return l
        if (l.size > 1) return if (yer == "tac") l.take(3) else l.take(8)
        val k = l[0].split(' ')
        if (yer == "tac") return dengeli(k, ceil(l[0].length / 34f).toInt().coerceIn(1, 3))
        val n = when (stil) { "fisilti" -> min(k.size, 7); else -> ceil(l[0].length / (when (stil) { "alinti" -> 13f; "kalin" -> 9f; else -> 10f })).toInt().coerceIn(1, 7) }
        return dengeli(k, min(n + fazla, max(n, min(k.size, 8))))
    }

    // ---- yerleşim (yerel piksel: başlangıç = başın ortası, üstü; y aşağı) ----
    /** Bir satırın mürekkep sınırı: 1 punto başına (sol, sağ, üst < 0, alt). k: satırın punto çarpanı; ara: önceki satırın tabanından uzaklığı (punto). */
    class Murekkep(val sol: Float, val sag: Float, val k: Float = 1f, val ara: Float = 1f)
    class Sonuc(val fs: Float, val x: FloatArray, val y: FloatArray, /** hiçbir satır başa ya da kare kenarına taşmıyor */ val sigdi: Boolean)
    class Sinir(val sol: Float, val sag: Float, val ust: Float, val alt: Float)

    /** Yanlarda: her satırın başa bakan ucu dış çizgiyi izler. uzaklik(y0, y1): o şeritte dış çizginin ortadan uzaklığı.
     *  Sığan en büyük punto seçilir; hiç sığmıyorsa en küçük punto kullanılır ve yazı kare içinde tutulur (başın üstüne biner, kesilmez). */
    fun yan(l: List<Murekkep>, yan: Int, uzaklik: (Float, Float) -> Float, s: Sinir, basBoy: Float, bosluk: Float, fsEnCok: Float, fsEnAz: Float, carpan: Float = 1f, ustEk: Float = 0f): Sonuc {
        val lim = if (yan < 0) -s.sol else s.sag
        fun dene(fs: Float): Sonuc {
            val ilk = 0.72f * fs + ustEk * fs; val boy = ilk + l.drop(1).sumOf { (it.ara * fs).toDouble() }.toFloat() + 0.22f * fs
            val enUst = s.ust; val enAlt = max(enUst, s.alt - boy)
            var y = (basBoy / 2f - boy / 2f).coerceIn(enUst, enAlt) + ilk
            val x = FloatArray(l.size); val yy = FloatArray(l.size); var ok = boy <= s.alt - s.ust && boy <= basBoy * 1.7f
            for ((i, m) in l.withIndex()) {
                if (i > 0) y += m.ara * fs
                val f = fs * m.k; val d = uzaklik(y - 0.6f * f, y + 0.14f * f) + bosluk; val en = (m.sag - m.sol) * f; val tas = d + en - lim
                if (tas > 0f) ok = false
                val ic = if (tas > 0f) d - tas else d
                x[i] = if (yan < 0) -ic - m.sag * f else ic - m.sol * f; yy[i] = y
            }
            return Sonuc(fs, x, yy, ok)
        }
        var fs = fsEnCok
        while (fs > fsEnAz) { val r = dene(fs); if (r.sigdi) return if (carpan == 1f) r else dene(fs * carpan); fs *= 0.97f }
        return dene(fsEnAz * max(1f, carpan))
    }

    /** Taç: satırlar başın çevresinde yay çizer (ilk satır en dışta). r: taban yarıçapları, cy: yayın ortası (yerel). */
    class Tac(val fs: Float, val cy: Float, val r: FloatArray, val sigdi: Boolean)
    fun tac(en: List<Float>, sol: (Float, Float) -> Float, sag: (Float, Float) -> Float, s: Sinir, basBoy: Float, bosluk: Float, fsEnCok: Float, fsEnAz: Float, carpan: Float = 1f): Tac {
        val cy = basBoy * 0.5f; var R = cy; val n = en.size
        for (i in 0..20) { val y = cy * i / 20f; R = max(R, hypot(max(sol(y, y), sag(y, y)), cy - y)) }
        fun dene(fs: Float, kisalt: Boolean): Tac {
            val r = FloatArray(n) { R + bosluk + 0.12f * fs + (n - 1 - it) * fs * 1.2f }; var ok = true; var fazla = 0f
            for (i in 0 until n) {
                val yari = en[i] * fs / r[i] / 2f; if (yari > EN_YARI) ok = false
                val dis = r[i] + fs * 0.85f; val yanda = (if (yari >= PI2) 1f else sin(yari)) * dis
                fazla = max(fazla, max(dis - (cy - s.ust), (yanda - min(-s.sol, s.sag)) * 1f))
            }
            if (fazla > 0f) { ok = false; if (kisalt) for (i in 0 until n) r[i] = max(r[i] - fazla, en[i] * fs / (2f * EN_YARI)) }
            return Tac(fs, cy, r, ok)
        }
        var fs = fsEnCok
        while (fs > fsEnAz) { val t = dene(fs, false); if (t.sigdi) return if (carpan == 1f) t else dene(fs * carpan, true); fs *= 0.97f }
        return dene(fsEnAz * max(1f, carpan), true)
    }
    private const val PI2 = 1.5707964f
    private const val EN_YARI = 1.85f        // yarım yay en çok 106°

    /** Kelimelerin geliş aralığı (ms): yazı kısa süre görünecekse hızlanır, hepsi sürenin yarısında gelmiş olur. */
    fun gelisAraligi(kelime: Int, sureMs: Long): Float = (sureMs * 0.5f / kelime.coerceAtLeast(1)).coerceIn(70f, 300f)
}
