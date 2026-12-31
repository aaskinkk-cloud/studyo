package app.studyo.android

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** 5.83 — Takip resmi, zamanla belirme ve "ana nesne geri çekilsin" hesapları (Android'e bağımlı değil; `TakipResimTest`). */
object IzHesap {
    /** İzin ms anındaki yeri ve büyümesi; izin dışında ilk / son nokta. */
    fun an(l: List<TakipNokta>, ms: Long): TakipNokta? {
        if (l.isEmpty()) return null
        if (ms <= l.first().ms) return l.first(); if (ms >= l.last().ms) return l.last()
        var a = 0; var b = l.lastIndex; while (b - a > 1) { val m = (a + b) / 2; if (l[m].ms <= ms) a = m else b = m }
        val p = l[a]; val q = l[b]; val f = if (q.ms == p.ms) 0f else (ms - p.ms).toFloat() / (q.ms - p.ms)
        return TakipNokta(ms, p.x + (q.x - p.x) * f, p.y + (q.y - p.y) * f, p.b + (q.b - p.b) * f)
    }
    /** Büyüme eğrisi: kare kare ölçüm titreşir; önce ortanca (tek kare sapması), sonra iki yana üçgen ortalama. İz bütün bilindiği için gecikme olmaz. */
    fun yumusat(b: List<Float>, r: Int = 7): List<Float> {
        val m = b.indices.map { i -> val l = b.subList(max(0, i - 3), min(b.size, i + 4)).sorted(); l[l.size / 2] }
        val o = m.indices.map { i -> var t = 0f; var w = 0f; for (j in max(0, i - r)..min(m.lastIndex, i + r)) { val g = 1f - kotlin.math.abs(j - i) / (r + 1f); t += m[j] * g; w += g }; t / w }
        val ilk = o.firstOrNull() ?: 1f; return o.map { (it / ilk).coerceIn(0.2f, 6f) }
    }
    /** Resmin o andaki pozu (kaynak karede merkez ve genişlik): noktaya olan uzaklık büyümeyle birlikte ölçeklenir. */
    fun poz(n: Nesne, ms: Long): Nesne {
        val p = an(n.iz, ms) ?: return n; val s = if (n.izBuyu) p.b else 1f
        return n.copy(kx = p.x + n.izX * s, ky = p.y + n.izY * s, kw = n.kw * s)
    }
    /** Parmakla konan pozdan (kx, ky, kw) kayıtlı uzaklık ve genişlik. */
    fun pozdan(n: Nesne, ms: Long, kx: Float, ky: Float, kw: Float): Nesne {
        val p = an(n.iz, ms) ?: return n.copy(kx = kx, ky = ky, kw = kw); val s = if (n.izBuyu) p.b else 1f
        return n.copy(izX = (kx - p.x) / s, izY = (ky - p.y) / s, kw = (kw / s).coerceIn(0.01f, 4f))
    }
    fun yum(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
    /** Nesnenin ms anındaki (zaman çizelgesi) belirginliği: elle ayar × zamanla belirme. */
    fun belirginlik(n: Nesne, ms: Long): Float =
        (if (!n.belir) n.saydam else n.saydam * (n.belIlk + (1f - n.belIlk) * yum((ms - n.belBas).toFloat() / n.belSure.coerceAtLeast(1)))) *
            (if (n.solSure > 0) yum((n.sonMs - ms).toFloat() / n.solSure) else 1f)
    /** 5.84: takip yazısının kaynak ms anındaki belirginliği (son: göründüğü son an) — elle ayar × belirme × solma × nesne ekranda mı. */
    fun yazi(t: Takip, son: Long, ms: Long): Float {
        var a = t.saydam; if (t.belSure > 0) a *= yum((ms - t.basMs).toFloat() / t.belSure); if (t.solSure > 0) a *= yum((son - ms).toFloat() / t.solSure)
        return (a * gorunurluk(t.noktalar, ms)).coerceIn(0f, 1f)
    }

    // ---- 5.84: nesne ekrandan çıkınca gizlen, geri gelince görün ----
    const val SOLMA = 200L
    /** 0 = nesne ekranda değil, 1 = ekranda; geçiş yumuşaktır ve gizli aralığa girmeden biter. Eski izlerde (g hep true) hep 1. */
    fun gorunurluk(l: List<TakipNokta>, ms: Long): Float {
        if (l.size < 2 || ms <= l.first().ms) return 1f
        if (ms >= l.last().ms) return if (l.last().g) 1f else 0f
        var a = 0; var b = l.lastIndex; while (b - a > 1) { val m = (a + b) / 2; if (l[m].ms <= ms) a = m else b = m }
        if (!l[a].g || (!l[b].g && ms > l[a].ms)) return 0f
        var f = 1f
        var j = b; while (j <= l.lastIndex && l[j].g && l[j].ms - ms <= SOLMA) j++; if (j <= l.lastIndex && !l[j].g) f = min(f, (l[j - 1].ms - ms).toFloat() / SOLMA)
        var i = a; while (i >= 0 && l[i].g && ms - l[i].ms <= SOLMA) i--; if (i >= 0 && !l[i].g) f = min(f, (ms - l[i + 1].ms).toFloat() / SOLMA)
        return yum(f)
    }
    /** İzin en çok nereye kadar gösterileceği: nesne kaybolup dönmediyse kaybolduğu an, yoksa sınır yok. */
    fun izSon(l: List<TakipNokta>): Long = if (l.size > 1 && !l.last().g) l.last().ms else Long.MAX_VALUE

    /** İzleyicinin kare kare "görüldü / kare dışında" bilgisinden görünür kareler. Kısa kesinti (önünden bir şey geçti) gizleme sayılmaz;
     *  uzun kesintinin ortasındaki tek tük görülme (yanlış bulma) da görünme sayılmaz. */
    fun gorunenler(ms: List<Long>, saglam: List<Boolean>, disarida: List<Boolean>): BooleanArray {
        val g = BooleanArray(ms.size) { saglam[it] && !disarida[it] }; if (g.isEmpty()) return g; g[0] = true
        fun parcalar(deger: Boolean, f: (Int, Int) -> Unit) { var i = 0; while (i < g.size) { if (g[i] != deger) { i++; continue }; var j = i; while (j < g.size && g[j] == deger) j++; f(i, j); i = j } }
        val sil = ArrayList<IntRange>(); parcalar(true) { i, j -> if (i > 0 && ms[j - 1] - ms[i] < 400L) sil += i until j }
        for (r in sil) for (q in r) g[q] = false
        val doldur = ArrayList<IntRange>()
        parcalar(false) { i, j -> if (i > 0 && j < g.size && ms[j] - ms[i - 1] <= (if ((i until j).any { disarida[it] }) 200L else 500L)) doldur += i until j }
        parcalar(false) { i, j -> if (j == g.size && ms.last() - ms[i - 1] <= 300L && (i until j).none { disarida[it] }) doldur += i until j }      // klibin son birkaç karesi
        for (r in doldur) for (q in r) g[q] = true
        return g
    }
}

/** 5.84: süre şeridi (Süre ve belirginlik) — bas/son: göründüğü aralık, bel: belirmenin bittiği, sol: solmanın başladığı an. */
data class SeritAn(val bas: Long, val son: Long, val bel: Long, val sol: Long)
object SeritHesap {
    const val EN_AZ = 300L; private const val YAPIS = 120L
    /** kol: 0 baş · 1 son · 2 belirme noktası · 3 solma noktası. Uçlar oynayınca belirme / solma süresi korunur (sığmazsa kısalır). */
    fun tut(s: SeritAn, kol: Int, hedef: Long, lo: Long, hi: Long): SeritAn = when (kol) {
        0 -> { val b = hedef.coerceIn(lo, max(lo, s.son - EN_AZ)); val bel = (b + (s.bel - s.bas)).coerceIn(b, max(b, s.son)); SeritAn(b, s.son, bel, s.sol.coerceIn(bel, max(bel, s.son))) }
        1 -> { val e = hedef.coerceIn(min(hi, s.bas + EN_AZ), max(hi, s.bas + EN_AZ)); val sol = (e - (s.son - s.sol)).coerceIn(s.bas, e); SeritAn(s.bas, e, s.bel.coerceIn(s.bas, sol), sol) }
        2 -> { val b = hedef.coerceIn(s.bas, max(s.bas, s.sol)); s.copy(bel = if (b - s.bas < YAPIS) s.bas else b) }
        else -> { val e = hedef.coerceIn(min(s.bel, s.son), s.son); s.copy(sol = if (s.son - e < YAPIS) s.son else e) }
    }
    fun nesneden(n: Nesne): SeritAn { val bel = if (n.belir) (n.belBas + n.belSure).coerceIn(n.basMs, max(n.basMs, n.sonMs)) else n.basMs; return SeritAn(n.basMs, n.sonMs, bel, (n.sonMs - n.solSure).coerceIn(bel, max(bel, n.sonMs))) }
    fun nesneye(n: Nesne, s: SeritAn): Nesne { val e = nesneden(n); var q = n.copy(basMs = s.bas, sonMs = s.son)
        if (n.belir && s.bas != n.basMs) q = q.copy(belBas = if (n.belBas <= n.basMs) s.bas else max(n.belBas, s.bas))
        if (s.bel - s.bas != e.bel - e.bas) q = if (s.bel <= s.bas) q.copy(belir = false, belBas = s.bas) else if (q.belir && s.bel - q.belBas >= YAPIS) q.copy(belSure = s.bel - q.belBas) else q.copy(belir = true, belBas = s.bas, belSure = s.bel - s.bas)
        if (s.son - s.sol != e.son - e.sol) q = q.copy(solSure = s.son - s.sol)
        return q }
    /** Takip yazısı: zamanlar kaynağın zamanı; son = o an geçerli bitiş (elle ya da kendiliğinden). */
    fun yazidan(t: Takip, son: Long): SeritAn { val e = max(son, t.basMs); val bel = (t.basMs + t.belSure).coerceIn(t.basMs, e); return SeritAn(t.basMs, e, bel, (e - t.solSure).coerceIn(bel, e)) }
    fun yaziya(t: Takip, son: Long, s: SeritAn): Takip { val e = yazidan(t, son)
        return t.copy(basMs = s.bas, sonMs = if (s.son == e.son) t.sonMs else s.son, belSure = if (s.bel - s.bas != e.bel - e.bas) s.bel - s.bas else t.belSure, solSure = if (s.son - s.sol != e.son - e.sol) s.son - s.sol else t.solSure) }
}

/** Ana nesne (videodaki kişi / bardak…) sona doğru bulanıklaşıp saydamlaşır; açılan yer çevresinin yumuşak rengiyle dolar.
 *  çıktı = c · (1 − f) + L ,  f = 1 − (1 − d)(1 − A) ,  L = dolgu · d · (1 − A) + bulanık · A   (d: doldurulan yer, A: kalan nesne) */
object AnaHesap {
    const val TAP = 72                // önizleme; dışa aktarma aynı yumuşaklığı küçültülmüş nesne görüntüsünden 40 örnekle alır
    const val YARICAP = 0.032f        // en çok bulanıklık (kısa kenara oran)
    const val KUCUK = 112             // dolgu görüntüsünün uzun kenarı
    /** Klibin zamanında (videoda kaynak ms, fotoğrafta fotoğrafın kendi zamanı) başlangıç ve süre. anaBas = −1: kendiliğinden (klibin son %40'ı). Elle verilen başlangıç klibin önünde kalabilir (bölünen klibin ikinci parçası soluk sürer). */
    fun aralik(a: Arkada, k: Klip): Pair<Long, Long> {
        val b0 = if (k.foto) 0L else k.basMs; val s0 = if (k.foto) k.fotoSureMs else k.sonMs; val u = (s0 - b0).coerceAtLeast(1)
        val b = if (a.anaBas == -1L) b0 + u * 6 / 10 else a.anaBas
        return b to (if (a.anaSure > 0) a.anaSure else min(3000L, u * 3 / 10)).coerceAtLeast(100)
    }
    /** Klip bölünmeden önce: kendiliğinden ayar açık zamana çevrilir, yoksa iki parça da baştan solardı. */
    fun sabitle(k: Klip): Klip { val a = k.arkada ?: return k; if (!a.ana) return k; val (b, s) = aralik(a, k); return k.copy(arkada = a.copy(anaBas = b, anaSure = s)) }
    /** Fotoğraf ofs ms'den bölününce ikinci parçada solma kaldığı yerden sürer. */
    fun kaydir(k: Klip, ofs: Long): Klip { val a = k.arkada ?: return k; if (!k.foto || !a.ana || a.anaBas == -1L) return k; return k.copy(arkada = a.copy(anaBas = (a.anaBas - ofs).let { if (it == -1L) -2L else it })) }
    /** 0 = hiç, 1 = tam. */
    fun guc(a: Arkada, k: Klip, ms: Long): Float { if (!a.ana || a.maske.isEmpty()) return 0f; val (b, s) = aralik(a, k); return IzHesap.yum((ms - b).toFloat() / s) }

    /** rgba: küçük kare, renkler (1 − maske) ile çarpılı, alfa = 1 − maske (0…255). Sonuç: aynı boyda, nesnenin yeri çevresiyle doldurulmuş renk (0…255), 3 kanal. */
    fun doldur(rgba: IntArray, w: Int, h: Int): FloatArray {
        // nesnenin kenarından bulaşan renk dolguya girmesin: nesneye değen hücreler de boş sayılır
        val g0 = FloatArray(w * h) { i -> val x = i % w; val y = i / w; var az = 255; for (j in max(0, y - 1)..min(h - 1, y + 1)) for (q in max(0, x - 1)..min(w - 1, x + 1)) az = min(az, rgba[(j * w + q) * 4 + 3]); if (az >= 200) 1f else 0f }
        class Kat(val w: Int, val h: Int, val v: FloatArray)      // r,g,b,ağırlık
        val l = ArrayList<Kat>(); val o0 = FloatArray(w * h * 4)
        for (i in 0 until w * h) if (g0[i] > 0f) { val a = rgba[i * 4 + 3].coerceAtLeast(1); for (c in 0..2) o0[i * 4 + c] = rgba[i * 4 + c] * 255f / a; o0[i * 4 + 3] = 1f }
        l += Kat(w, h, o0)
        while (l.last().w > 1 || l.last().h > 1) { val s = l.last(); val W = (s.w + 1) / 2; val H = (s.h + 1) / 2; val o = FloatArray(W * H * 4)
            for (y in 0 until H) for (x in 0 until W) { val t = (y * W + x) * 4; var ag = 0f
                for (j in 0..1) for (i in 0..1) { val sx = 2 * x + i; val sy = 2 * y + j; if (sx >= s.w || sy >= s.h) continue; val q = (sy * s.w + sx) * 4; val a = s.v[q + 3]; ag += a; for (c in 0..2) o[t + c] += s.v[q + c] * a }
                if (ag > 0f) for (c in 0..2) o[t + c] /= ag; o[t + 3] = min(1f, ag) }
            l += Kat(W, H, o) }
        for (n in l.size - 2 downTo 0) { val u = l[n + 1]; val s = l[n]
            for (y in 0 until s.h) for (x in 0 until s.w) { val t = (y * s.w + x) * 4; val a = s.v[t + 3]; if (a >= 1f) continue
                val fx = ((x + 0.5f) / 2f - 0.5f).coerceIn(0f, u.w - 1f); val fy = ((y + 0.5f) / 2f - 0.5f).coerceIn(0f, u.h - 1f); val x0 = fx.toInt(); val y0 = fy.toInt(); val x1 = min(u.w - 1, x0 + 1); val y1 = min(u.h - 1, y0 + 1); val ax = fx - x0; val ay = fy - y0
                for (c in 0..2) { val e = (u.v[(y0 * u.w + x0) * 4 + c] * (1 - ax) + u.v[(y0 * u.w + x1) * 4 + c] * ax) * (1 - ay) + (u.v[(y1 * u.w + x0) * 4 + c] * (1 - ax) + u.v[(y1 * u.w + x1) * 4 + c] * ax) * ay
                    s.v[t + c] = s.v[t + c] * a + e * (1 - a) }
                s.v[t + 3] = 1f } }
        return FloatArray(w * h * 3) { l[0].v[it / 3 * 4 + it % 3] }
    }
    /** Nesnenin geniş çevresi (0…1): bu değer 0 olan yerde kareye hiç dokunulmaz. */
    fun cevre(rgba: IntArray, w: Int, h: Int, r: Int = 5): FloatArray { val m = FloatArray(w * h) { 1f - rgba[it * 4 + 3] / 255f }; val a = FloatArray(w * h); val b = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) { var e = 0f; for (i in max(0, x - r)..min(w - 1, x + r)) e = max(e, m[y * w + i]); a[y * w + x] = e }
        for (y in 0 until h) for (x in 0 until w) { var e = 0f; for (j in max(0, y - r)..min(h - 1, y + r)) e = max(e, a[j * w + x]); b[y * w + x] = e }
        return b }

    /** Durağan önizleme: karenin üstüne konacak katman (ARGB, düz alfa). px: kare w×h, m: maske 0…1; g: guc(). Dışa aktarmadaki gölgelendiriciyle aynı hesap. */
    fun katman(px: IntArray, m: FloatArray, w: Int, h: Int, g: Float, saydam: Float, bulanik: Float): IntArray {
        val o = IntArray(w * h); if (g <= 0.002f) return o
        val kw = if (w >= h) KUCUK else (KUCUK.toFloat() * w / h).roundToInt().coerceAtLeast(8); val kh = if (h >= w) KUCUK else (KUCUK.toFloat() * h / w).roundToInt().coerceAtLeast(8)
        val k = IntArray(kw * kh * 4)
        for (y in 0 until kh) for (x in 0 until kw) { var r = 0f; var e = 0f; var b = 0f; var a = 0f; var n = 0
            for (j in y * h / kh until max(y * h / kh + 1, (y + 1) * h / kh)) for (i in x * w / kw until max(x * w / kw + 1, (x + 1) * w / kw)) { val c = px[j * w + i]; val q = 1f - m[j * w + i]; r += (c shr 16 and 255) * q; e += (c shr 8 and 255) * q; b += (c and 255) * q; a += q; n++ }
            val t = (y * kw + x) * 4; k[t] = (r / n).roundToInt(); k[t + 1] = (e / n).roundToInt(); k[t + 2] = (b / n).roundToInt(); k[t + 3] = (a / n * 255f).roundToInt() }
        val d = doldur(k, kw, kh); val cv = cevre(k, kw, kh)
        fun kucuk(x: Int, y: Int, al: (Int) -> Float): Float { val fx = ((x + 0.5f) * kw / w - 0.5f).coerceIn(0f, kw - 1f); val fy = ((y + 0.5f) * kh / h - 0.5f).coerceIn(0f, kh - 1f); val x0 = fx.toInt(); val y0 = fy.toInt(); val x1 = min(kw - 1, x0 + 1); val y1 = min(kh - 1, y0 + 1); val ax = fx - x0; val ay = fy - y0
            return (al(y0 * kw + x0) * (1 - ax) + al(y0 * kw + x1) * ax) * (1 - ay) + (al(y1 * kw + x0) * (1 - ax) + al(y1 * kw + x1) * ax) * ay }
        val R = min(w, h) * YARICAP * g * bulanik; val dx = FloatArray(TAP) { sqrt((it + 0.5f) / TAP) * cos(it * 2.399963f) * R }; val dy = FloatArray(TAP) { sqrt((it + 0.5f) / TAP) * sin(it * 2.399963f) * R }; val kal = 1f - g * saydam; val hazir = yumusakBas(g)
        for (y in 0 until h) for (x in 0 until w) { val i = y * w + x; if (kucuk(x, y) { cv[it] } < 0.004f) continue
            var r = 0f; var e = 0f; var b = 0f; var t = 0f; var ka = 0f; var en = 0f
            for (q in 0 until TAP) { val j = (y + dy[q]).roundToInt().coerceIn(0, h - 1) * w + (x + dx[q]).roundToInt().coerceIn(0, w - 1); val z = m[j]; ka += z; en = max(en, z); val c = px[j]; r += (c shr 16 and 255) * z; e += (c shr 8 and 255) * z; b += (c and 255) * z; t += z }
            if (en < 0.004f) continue; ka /= TAP; val A = ka * kal; val f0 = max(m[i], ka + (IzHesap.yum(2f * ka) - ka) * g * saydam) * hazir; val f = 1f - (1f - f0) * (1f - A); if (f < 0.004f) continue
            fun k1(c: Int, v: Float): Int { val L = kucuk(x, y) { d[it * 3 + c] } * f0 * (1f - A) + v / t * A; return (L / f).roundToInt().coerceIn(0, 255) }
            o[i] = ((f * 255f).roundToInt() shl 24) or (k1(0, r) shl 16) or (k1(1, e) shl 8) or k1(2, b) }
        return o
    }
    /** Dolgu, etki başlar başlamaz yumuşakça devreye girer (kenarda sıçrama olmaz). */
    fun yumusakBas(g: Float) = IzHesap.yum(g / 0.2f)
}
