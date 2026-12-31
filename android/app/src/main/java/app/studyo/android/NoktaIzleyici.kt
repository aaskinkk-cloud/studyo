package app.studyo.android

import java.util.stream.IntStream
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** 5.82 — Yapışkan nokta izleyici (Android'e bağımlı değil; `NoktaIzleyiciTest`).
 *
 *  Eski sürüm noktanın çevresindeki bütün köşeleri tek hareket sayıyordu. Dokunulan yüzey düzse (parmak, bardak) köşelerin çoğu
 *  arkadaki daldan/ağaçtan geliyor, nokta nesneden kopup arka planda kalıyordu. Şimdi:
 *  • YÜZEY AYIRMA: bütün karede köşeler izlenir; iki ayrı hareket görülünce dokunulan yerin görüntüsü hangisiyle gidiyorsa nokta o
 *    yüzeye bağlanır, öbür yüzeyin köşeleri artık hesaba katılmaz. Karar gecikmeli verilir ama başa dönülüp ara kareler düzeltilir ([yol]).
 *  • REFERANS KARE: nokta her karede öncekinden değil bir referans kareden taşınır; küçük hatalar toplanmaz.
 *  • ÇAPA: dokunulan yerin renkli görüntüsü saklanır; kayma olursa nokta ona geri çekilir, önü kapanırsa oradan yeniden bulunur.
 *    Benzer ikinci bir yer varsa (ızgara, tekrarlı desen) çapa karışmaz.
 *  • HAFIZA (5.84): nesnenin üstündeki köşelerin görüntüsü ve noktaya göre yerleri saklanır. Nokta kareden çıkınca ya da görünüş tutmayınca
 *    izleme bırakılır ([saglamlar] false); nesne geri gelince bütün karede aranır, çok sayıda köşe aynı düzende oturursa kaldığı yerden sürer. */
class NoktaIzleyici {
    /** Renkli küçük kare: y parlaklık, u/v renk farkı (0…255), hepsi w×h. */
    class Kare(val w: Int, val h: Int, val y: FloatArray, val u: FloatArray, val v: FloatArray)

    private class Katman(val w: Int, val h: Int, val v: FloatArray, val gx: FloatArray, val gy: FloatArray)
    /** İzlenen köşe: son GEC karedeki yeri + hangi yüzeyde olduğu (puan > 0: noktanın yüzeyi, < 0: başka yüzey, 0: bilinmiyor). */
    private class Kose(var x: Float, var y: Float, val dogum: Int) { val hx = FloatArray(GEC); val hy = FloatArray(GEC); var dx = 0f; var dy = 0f; var puan = 0f; var sag = true }
    private class Yama(val r: Int, val d: Array<FloatArray>)

    var x = 0f; private set
    var y = 0f; private set
    /** her karenin yeri (kare 0 = dokunulan kare). Yüzey sonradan belli olunca geriye doğru düzeltilir; bu yüzden sonuç buradan okunur. */
    val yol = ArrayList<FloatArray>()
    /** o karede nokta gerçekten görüldü mü (false: tahmin) */
    val saglamlar = ArrayList<Boolean>()
    /** her karede yüzeyin dokunulan ana göre büyümesi (yaklaşınca > 1) */
    val buyume: List<Float> get() = olcekler
    private var vx = 0f; private var vy = 0f
    var karar = false; private set
    private val olcekler = ArrayList<Float>(); private val acilar = ArrayList<Float>(); private var aci = 0f; private var refAci = 0f
    private class Kalip(val z: FloatArray, val u: FloatArray, val v: FloatArray, val ilk: Boolean) { var g = FloatArray(0) }
    private val kaliplar = ArrayList<Kalip>(); private var ortulu = false; private var ilkYama: Yama? = null; var enZ = 0f; private set
    var uyumlu = 0; private set
    private var t = 0
    private var W = 0; private var H = 0; private var L = 0f
    private var olcek = 1f
    private var onceki: List<Katman>? = null
    private var ks = ArrayList<Kose>()
    private val yamalar = arrayOfNulls<Yama>(GEC)
    private var ref = 0; private var refSay = 0; private var refOlcek = 1f

    fun basla(k: Kare, px: Float, py: Float) {
        W = k.w; H = k.h; L = max(W, H).toFloat(); x = px; y = py; t = 0; olcek = 1f; karar = false; ks = ArrayList(); yol.clear(); saglamlar.clear(); saglamlar += true; vx = 0f; vy = 0f; yol += floatArrayOf(px, py); olcekler.clear(); olcekler += 1f; acilar.clear(); acilar += 0f; aci = 0f; kaliplar.clear(); ortulu = false; yakinZ = 1f; saglam = 0; hafiza.clear(); sonHafiza = -99; kotu = 0; disKotu = 0; kayip = 0; refIste = false; ilkYama = yama(k, px, py, YAMA, 1f, 0f); kaliplar += kalip(k, px, py, 1f, 0f, true).also { it.g = kAg }
        val p = piramit(k); onceki = p; tamamla(p[0]); yamalar[0] = yama(k, x, y, YAMA, 1f, 0f); refKur()
    }

    fun ilerle(k: Kare): Boolean {
        val p = piramit(k); val o = onceki!!; onceki = p; t++
        IntStream.range(0, ks.size).parallel().forEach { i -> val c = ks[i]
            var f = lk(o, p, c.x, c.y, c.x + c.dx, c.y + c.dy); var b = f?.let { lk(p, o, it[0], it[1], c.x, c.y) }
            if (f == null || b == null || hyp(b[0] - c.x, b[1] - c.y) > IG) { f = lk(o, p, c.x, c.y, c.x, c.y); b = f?.let { lk(p, o, it[0], it[1], c.x, c.y) } }
            if (f == null || b == null || hyp(b[0] - c.x, b[1] - c.y) > IG || f[0] < 3 || f[1] < 3 || f[0] > W - 4 || f[1] > H - 4) c.sag = false
            else { c.dx = f[0] - c.x; c.dy = f[1] - c.y; c.x = f[0]; c.y = f[1]; c.hx[t % GEC] = c.x; c.hy[t % GEC] = c.y } }
        ks = ArrayList(ks.filter { it.sag })
        val q0 = yol.last(); var ok = konumla(k)
        if (ok) { if (icinde(0f)) capala(k)
            // az köşeyle gelen yer dokunulan yere benzemiyorsa (önünden geçen şeye takılmış olabilir) görüntüsü yakında aranır
            if (karar && uyumlu < 10 && enZ < 0.5f && icinde(0f)) { val a = x; val b = y; val o1 = olcek; x = q0[0] + vx; y = q0[1] + vy; if (!yakala(k, enZ + 0.25f)) { x = a; y = b; olcek = o1 } }
            kayip = 0
        } else { ok = yakala(k, 0f) || (kayip >= 5 && t % 3 == 0 && yenidenBul(k, p)); if (ok) kayip = 0 }
        if (ok && karar) ok = dogrula(k, p)
        if (ok) { val q = q0; vx = vx * 0.5f + (x - q[0]) * 0.5f; vy = vy * 0.5f + (y - q[1]) * 0.5f }
        else { if (kayip == 1 && t > 12) { vx = (yol[t - 5][0] - yol[t - 11][0]) / 6f; vy = (yol[t - 5][1] - yol[t - 11][1]) / 6f }; vx *= 0.85f; vy *= 0.85f; x = (x + vx).coerceIn(-W * 0.2f, W * 1.2f); y = (y + vy).coerceIn(-H * 0.2f, H * 1.2f); refIste = true }      // kayıpta azalan hızla sürer
        saglamlar += ok
        yol += floatArrayOf(x, y); olcekler += olcek; acilar += aci
        yamalar[t % GEC] = yama(k, x, y, YAMA, 1f, 0f)
        if (ok) ayir(k) else { refIste = false; refKur() }
        tamamla(p[0])
        if (ok && !ortulu && x > 0 && y > 0 && x < W && y < H && t - sonHafiza >= 12 && (enZ > 0.5f || t < 13)) hatirla(k, p)
        return ok
    }

    // ---- nokta, referans kareden bu kareye TEK dönüşümle taşınır (kare kare toplanan küçük hatalar birikmez) ----
    private fun gX(c: Kose, s: Int) = c.hx[s % GEC]
    private fun gY(c: Kose, s: Int) = c.hy[s % GEC]
    private fun alan() = L * 0.12f * olcek.coerceIn(0.6f, 2.5f)
    private fun yerel(l: List<Kose>, s: Int, px: Float, py: Float) = l.filter { hyp(gX(it, s) - px, gY(it, s) - py) < alan() * 1.6f }

    /** Nokta çevresinde yeterince köşe varsa yalnız yakınlar ağır basar (başparmak bardağa göre oynasa da nokta parmakta kalır). */
    private fun yay(l: List<Kose>, s: Int, px: Float, py: Float): Float { val d = FloatArray(l.size) { hyp(gX(l[it], s) - px, gY(l[it], s) - py) }.also { it.sort() }; return if (d.size < 14) alan() * 0.5f else (d[13] * 0.9f).coerceIn(alan() * 0.18f, alan() * 0.5f) }
    private fun konumla(k: Kare): Boolean {
        if (t - ref >= GEC - 1) refKurEski(t - 1)
        for (dene in 0..1) {
            val s = if (dene == 0) ref else t - 1; if (dene == 1 && ref == t - 1) break
            val q = yol[s]; val adayT = ks.filter { it.dogum <= s && it.puan >= (if (karar) 0.5f else 0f) }; var l = yerel(adayT, s, q[0], q[1]); if (l.size < 8) l = adayT.sortedBy { hyp(gX(it, s) - q[0], gY(it, s) - q[1]) }.take(12)
            val m = donusum(l, s, t, q[0], q[1], yay(l, s, q[0], q[1]), ESIK * (if (dene == 0) 1.4f else 1f)) ?: continue
            if (m.n < 5 || m.n < l.size * 0.3f) continue
            x = m.x(q[0], q[1]); y = m.y(q[0], q[1]); uyumlu = m.n
            val yeniOl = (if (dene == 0) refOlcek else olcek) * m.olcek(); olcek = yeniOl.coerceIn(0.15f, 6f); aci = (if (dene == 0) refAci else aci) + kotlin.math.atan2(m.b, m.a)
            if (dene == 1 || m.n < refSay * 0.6f) refIste = true
            return true
        }
        // yüzeyin bilinen köşesi kalmadıysa yakındaki belirsiz köşeler denenir; ancak vardığı yer dokunulan yere benziyorsa kabul edilir
        if (karar) { val s = t - 1; val q = yol[s]; val l = yerel(ks.filter { it.dogum <= s && it.puan >= 0f }, s, q[0], q[1]); val m = donusum(l, s, t, q[0], q[1], yay(l, s, q[0], q[1]), ESIK)
            if (m != null && m.n >= 6 && m.n > l.size * 0.4f) { val o = (olcek * m.olcek()).coerceIn(0.15f, 6f); val ac = aci + kotlin.math.atan2(m.b, m.a); val a = m.x(q[0], q[1]); val b = m.y(q[0], q[1]); val kl = kalip(k, a, b, o, ac, false)
                if (kaliplar.maxOf { puan(it, kl) } > (yakinZ - 0.1f).coerceIn(0.3f, 0.55f)) { x = a; y = b; olcek = o; aci = ac; uyumlu = m.n; for (c in l) if (m.hata(c, s, t) < ESIK) c.puan = max(c.puan, 0.6f); refIste = true; return true } } }
        return false
    }
    private var refIste = false
    private fun refKur() { ref = t; refOlcek = olcek; refAci = aci; refSay = max(6, yerel(ks.filter { it.puan >= (if (karar) 0.5f else 0f) && it.dogum <= t }, t, x, y).size) }
    private fun refKurEski(s: Int) { ref = s; refOlcek = olcek; refAci = aci; refSay = max(6, yerel(ks.filter { it.dogum <= s && it.puan >= (if (karar) 0.5f else 0f) }, s, yol[s][0], yol[s][1]).size) }

    // ---- hangi yüzey? iki ayrı hareket görülünce karar verilir ----
    private fun ayir(k: Kare) {
        // karar verilmeden önce ilk bakılan kare dokunulan karedir (yeri kesin bilinen tek kare)
        for (lag in if (!karar && t in 4 until GEC) intArrayOf(t) + PENCERELER else PENCERELER) {
            val s = t - lag; if (s < 0) break
            val eski = ks.filter { it.dogum <= s }; val q0 = yol[s]; val px = q0[0]; val py = q0[1]
            if (eski.size < 14) { if (karar) break else continue }
            if (!karar) {
                val Q = donusum(eski, s, t, px, py, 1e9f, ESIK * 1.6f) ?: continue; if (Q.n < 10) continue
                val kalan = yerel(eski, s, px, py).filter { Q.hata(it, s, t) > ESIK * 2.5f }; if (kalan.size < 6) continue
                val P = donusum(kalan, s, t, px, py, alan() * 0.6f, ESIK * 1.4f) ?: continue; if (P.n < 8 || P.n < kalan.size * 0.4f) continue
                val ayrik = hyp(P.x(px, py) - Q.x(px, py), P.y(px, py) - Q.y(px, py)); if (ayrik < AYRIK) continue
                val ym = yamalar[s % GEC]!!; val eP = benzemez(ym, k, P, px, py, 0f, 1f); val eQ = benzemez(ym, k, Q, px, py, 0f, 1f)
                val iP = benzemez(ilkYama!!, k, P, px, py, acilar[s], olcekler[s]); val iQ = benzemez(ilkYama!!, k, Q, px, py, acilar[s], olcekler[s])
                if (min(eP, eQ) > 0.62f * max(eP, eQ) || abs(eP - eQ) < 4f || (eP < eQ) != (iP < iQ) || min(iP, iQ) > 0.75f * max(iP, iQ)) continue
                val benP = eP < eQ; val ben = if (benP) P else Q; val oteki = if (benP) Q else P
                for (c in ks) c.puan = 0f
                for (c in eski) { val a = ben.hata(c, s, t); val b = oteki.hata(c, s, t); if (a < ESIK * 2 && b > a + ESIK) c.puan = 2f else if (b < ESIK * 2 && a > b + ESIK) c.puan = -2f }
                if (ks.count { it.puan > 0f } < 8) { for (c in ks) c.puan = 0f; continue }
                hafiza.replaceAll { g -> Gorunum(g.l.filter { it.kose.puan >= 0f }, g.olcek) }; hafiza.removeAll { it.l.size < 8 }      // önceden saklananlardan arka plan ayıklanır
                karar = true; gerile(s); refKur(); return
            } else {
                val P = donusum(eski.filter { it.puan > 0f }, s, t, px, py, alan(), ESIK * 1.4f) ?: continue; if (P.n < 5) continue
                val Q = donusum(eski.filter { it.puan <= 0f }, s, t, px, py, 1e9f, ESIK * 1.6f) ?: continue; if (Q.n < 8) continue
                var d = false
                for (c in eski) { val fark = hyp(P.x(gX(c, s), gY(c, s)) - Q.x(gX(c, s), gY(c, s)), P.y(gX(c, s), gY(c, s)) - Q.y(gX(c, s), gY(c, s))); if (fark < AYRIK) continue
                    d = true; val a = P.hata(c, s, t); val b = Q.hata(c, s, t)
                    if (a < ESIK * 2 && b > a + ESIK) c.puan = min(4f, c.puan + 1f) else if (b < ESIK * 2 && a > b + ESIK) c.puan = max(-4f, c.puan - 2f) }
                if (d) break
            }
        }
        if (refIste) { refIste = false; refKur() }
    }

    /** Karar gecikmeli verildiği için, bilinen en eski kareden başlayıp bütün kareler doğru yüzeyle yeniden hesaplanır. */
    private fun gerile(s0: Int) {
        val arti = ks.filter { it.puan > 0f }; var s = s0
        for (e in max(0, t - GEC + 1) until s0) { val q = yol[e]; if (arti.count { it.dogum <= e && hyp(gX(it, e) - q[0], gY(it, e) - q[1]) < alan() * 1.6f } >= 6) { s = e; break } }
        val l = arti.filter { it.dogum <= s }; val q = yol[s]
        for (u in s + 1..t) { val m = donusum(l, s, u, q[0], q[1], yay(l, s, q[0], q[1]), ESIK * 1.4f) ?: continue; yol[u] = floatArrayOf(m.x(q[0], q[1]), m.y(q[0], q[1])); olcekler[minOf(u, olcekler.lastIndex)] = m.olcek() * olcekler[s]; if (u == t) { olcek = m.olcek() * olcekler[s]; aci = acilar[s] + kotlin.math.atan2(m.b, m.a) } }
        x = yol[t][0]; y = yol[t][1]
        if (s == 0) maskele(kaliplar[0], 0, yol[0][0], yol[0][1], 1f, 0f)
    }

    private fun yama(k: Kare, cx: Float, cy: Float, r: Int, a: Float, b: Float): Yama { val n = 2 * r + 1
        return Yama(r, Array(3) { c -> val v = if (c == 0) k.y else if (c == 1) k.u else k.v; FloatArray(n * n) { i -> val dx = (i % n - r).toFloat(); val dy = (i / n - r).toFloat(); ornek(v, W, H, cx + a * dx - b * dy, cy + b * dx + a * dy) } }) }
    /** Noktanın çevresi bu dönüşümle taşınınca ne kadar farklı görünüyor (merkez ağır; ışık değişimi kısmen düşülür). */
    private fun benzemez(e: Yama, k: Kare, m: Donusum, px: Float, py: Float, a0: Float, o0: Float): Float {
        val c = kotlin.math.cos(a0) * o0; val d = kotlin.math.sin(a0) * o0; val yn = yama(k, m.x(px, py), m.y(px, py), e.r, m.a * c - m.b * d, m.b * c + m.a * d); val n = 2 * e.r + 1; var s = 0f; var w = 0f
        for (i in 0 until n * n) { val dx = i % n - e.r; val dy = i / n - e.r; val g = exp(-(dx * dx + dy * dy) / (2f * e.r * e.r * 0.2f)); s += g * (min(60f, abs(e.d[0][i] - yn.d[0][i])) + 2f * min(40f, abs(e.d[1][i] - yn.d[1][i])) + 2f * min(40f, abs(e.d[2][i] - yn.d[2][i]))); w += g }
        return s / w
    }

    // ---- çapa: dokunulan yerin görüntüsü saklanır; küçük kaymalar bu görüntüye geri çekilir ----
    private val KN = 2 * KR + 1
    private val kAg = FloatArray(KN * KN) { val a = it % KN - KR; val b = it / KN - KR; exp(-(a * a + b * b) / (2f * KR * KR * 0.35f)) }.let { g -> val t = g.sum(); FloatArray(g.size) { g[it] / t } }
    private fun kalip(k: Kare, cx: Float, cy: Float, o: Float, ac: Float, ilk: Boolean): Kalip { val c = kotlin.math.cos(ac) * o * KA; val d = kotlin.math.sin(ac) * o * KA
        fun al(v: FloatArray) = FloatArray(KN * KN) { val a = (it % KN - KR).toFloat(); val b = (it / KN - KR).toFloat(); ornek(v, W, H, cx + c * a - d * b, cy + d * a + c * b) }
        return Kalip(al(k.y), al(k.u), al(k.v), ilk) }
    /** Kalıpta yalnız dokunulan yüzeyin pikselleri sayılsın: her piksel en yakın köşenin yüzeyine göre ağırlık alır (kenardaki arka plan noktayı çekmesin). */
    private fun maskele(q: Kalip, s: Int, cx: Float, cy: Float, o: Float, ac: Float) {
        val c = kotlin.math.cos(ac) * o * KA; val d = kotlin.math.sin(ac) * o * KA; val R = KA * KR * o * 1.6f
        val l = ks.filter { it.dogum <= s && it.puan != 0f && hyp(gX(it, s) - cx, gY(it, s) - cy) < R }; val w = kAg.copyOf()
        if (l.any { it.puan < 0f } && l.any { it.puan > 0f }) for (i in w.indices) { val a = (i % KN - KR).toFloat(); val b = (i / KN - KR).toFloat(); val x0 = cx + c * a - d * b; val y0 = cy + d * a + c * b
            var en = 1e9f; var p = 0f; for (t0 in l) { val h = hyp(gX(t0, s) - x0, gY(t0, s) - y0); if (h < en) { en = h; p = t0.puan } }; if (p < 0f && a * a + b * b > 9f) w[i] *= 0.08f }
        val t0 = w.sum(); for (i in w.indices) w[i] /= t0; q.g = w }
    /** a: saklanan kalıp, b: aday. Ağırlıklı normalize ilinti eksi renk farkı. */
    private fun puan(a: Kalip, b: Kalip): Float { val g = a.g; var ma = 0f; var mb = 0f; for (i in g.indices) { ma += g[i] * a.z[i]; mb += g[i] * b.z[i] }
        var ab = 0f; var aa = 4f; var bb = 4f; var r = 0f; for (i in g.indices) { val p = a.z[i] - ma; val q = b.z[i] - mb; ab += g[i] * p * q; aa += g[i] * p * p; bb += g[i] * q * q; r += g[i] * (min(30f, abs(a.u[i] - b.u[i])) + min(30f, abs(a.v[i] - b.v[i]))) }
        return ab / sqrt(aa * bb) - r * 0.012f }
    private class Esles(val z: Float, val x: Float, val y: Float, val o: Float, val k: Kalip)
    /** Kalıpları (cx,cy) çevresinde R yarıçapında arar. Sonuç: en iyi eşleşme; tepe kenardaysa ya da benzer ikinci tepe varsa (tekrarlı doku) null. */
    private fun ara(k: Kare, cx: Float, cy: Float, R: Int, adim: Int, l: List<Kalip>, tek: Float = 0.05f): Esles? {
        val m = R / adim; val n = 2 * m + 1; val pu = Array(l.size) { FloatArray(n * n) }
        IntStream.range(0, n * n).parallel().forEach { i -> val a = kalip(k, cx + (i % n - m) * adim, cy + (i / n - m) * adim, olcek, aci, false); for (q in l.indices) pu[q][i] = puan(l[q], a) }
        var en: Esles? = null; val uz = max(2, 5 / adim)
        for (q in l.indices) { val p = pu[q]; var bi = 0; for (i in p.indices) if (p[i] > p[bi]) bi = i; val ti = bi % n; val tj = bi / n; if (ti == 0 || tj == 0 || ti == n - 1 || tj == n - 1) continue
            var iki = -1f; for (i in p.indices) if (abs(i % n - ti) > uz || abs(i / n - tj) > uz) iki = max(iki, p[i]); if (iki > p[bi] - tek) continue
            var bx = cx + (ti - m) * adim; var by = cy + (tj - m) * adim; var bo = 1f; var bb = p[bi]; val ce = if (l[q].ilk) 0f else 0.06f; if (bb - ce + 0.08f < (en?.z ?: -1f)) continue
            var ad = adim / 2f; while (ad >= 0.24f) { var d = true; var say = 0; while (d && say++ < 3) { d = false
                for ((ax, ay) in YON) { val z = puan(l[q], kalip(k, bx + ax * ad, by + ay * ad, olcek * bo, aci, false)); if (z > bb) { bb = z; bx += ax * ad; by += ay * ad; d = true } }
                for (c in floatArrayOf(1f - 0.03f * ad, 1f + 0.03f * ad)) { val z = puan(l[q], kalip(k, bx, by, olcek * bo * c, aci, false)); if (z > bb) { bb = z; bo *= c; d = true } } }; ad /= 2f }
            if (bb - ce > (en?.z ?: -1f)) en = Esles(bb - ce, bx, by, bo, l[q]) }
        return en
    }
    private fun capala(k: Kare) {
        val o = olcek.coerceIn(0.7f, 1.6f); val simdi = kalip(k, x, y, olcek, aci, false); var bura = -1f; for (q in kaliplar) bura = max(bura, puan(q, simdi))
        enZ = bura; yakinZ = max(bura, yakinZ * 0.97f); ortulu = bura < 0.3f
        var e = ara(k, x, y, (L * 0.02f * o).toInt().coerceIn(6, 20), 2, kaliplar); var genis = false
        if (karar && bura < 0.62f && t % 3 == 0 && (e == null || e.z < 0.72f)) { val g = ara(k, x, y, (L * 0.07f * o).toInt(), 3, kaliplar, 0.1f)
            // uzaktan geri çekme ancak aynı yer üst üste 3 kez bulunursa (benzer bir yere atlamasın)
            if (g != null && g.z > 0.8f && g.z > bura + 0.15f) { val a = g.x - x; val b = g.y - y; genisSay = if (hyp(a - gdx, b - gdy) < L * 0.008f) genisSay + 1 else 1; gdx = a; gdy = b; if (genisSay >= 3) { e = g; genis = true; genisSay = 0 } } else genisSay = 0 }
        if (e != null && e.z > 0.72f && e.z > bura + 0.015f) {
            val g = if (genis) 1f else if (e.k.ilk) 0.5f else 0.25f; x += (e.x - x) * g; y += (e.y - y) * g; olcek *= 1f + (e.o - 1f) * 0.3f; refIste = true; saglam = t
        } else if (bura > 0.72f) saglam = t
        else if (bura > 0.45f && karar && t - saglam in 0..12 && kaliplar.size < 6) { kaliplar += kalip(k, x, y, olcek, aci, false).also { maskele(it, t, x, y, olcek, aci) }; saglam = t }
    }
    /** Nokta kaybolunca (önüne bir şey geçti, hızlı savruldu) görüntüsünden yeniden bulunur. */
    private fun yakala(k: Kare, enAz: Float): Boolean {
        kayip++; if (!karar) return false; val R = (L * min(0.16f, 0.05f + 0.01f * kayip)).toInt(); val e = ara(k, x, y, R, 3, kaliplar, 0.08f) ?: return false; if (e.z < max(0.8f, enAz)) return false
        x = e.x; y = e.y; olcek *= e.o; for (c in ks) if (hyp(c.x - x, c.y - y) < KA * KR * olcek * 0.7f) c.puan = 0.6f else if (c.puan < 1f) c.puan = min(c.puan, 0f); saglam = t; ortulu = false; refIste = true; uyumlu = 0; return true
    }
    private var yakinZ = 1f; private var genisSay = 0; private var gdx = 0f; private var gdy = 0f; private var saglam = 0; private var kayip = 0

    // ---- hafıza: nesne ekrandan çıkıp geri gelince yeniden bulunur ----
    /** Nesnenin üstündeki bir köşenin görüntüsü (10×10, ışıktan bağımsız) ve dokunulan noktaya göre yeri (ölçek 1, açı 0). */
    private class Tanim(val d: FloatArray, val u: Float, val v: Float, val ox: Float, val oy: Float, val kose: Kose)
    private class Gorunum(var l: List<Tanim>, val olcek: Float)
    private val hafiza = ArrayList<Gorunum>(); private var sonHafiza = -99
    private fun tanimla(k: Kare, p: List<Katman>, cx: Float, cy: Float, o: Float, ac: Float, d: FloatArray): Boolean {
        val c = kotlin.math.cos(ac) * o * 1.8f; val s = kotlin.math.sin(ac) * o * 1.8f; val q = p[if (o * 1.8f > 2.6f && p.size > 1) 1 else 0]; val z = q.w.toFloat() / W; var m = 0f
        for (i in 0 until 100) { val a = i % 10 - 4.5f; val b = i / 10 - 4.5f; d[i] = ornek(q.v, q.w, q.h, (cx + c * a - s * b) * z, (cy + s * a + c * b) * z); m += d[i] }
        m /= 100f; var t = 0f; for (i in 0 until 100) { d[i] -= m; t += d[i] * d[i] }; if (t < 1200f) return false; t = 1f / sqrt(t); for (i in 0 until 100) d[i] *= t; return true }
    private fun hatirla(k: Kare, p: List<Katman>) {
        val l = ks.filter { (if (karar) it.puan >= 1f else it.puan >= 0f) && hyp(it.x - x, it.y - y) < alan() * (if (karar) 2.2f else 1.2f) }.sortedBy { hyp(it.x - x, it.y - y) }.take(45); if (l.size < 8) return
        val c = kotlin.math.cos(-aci) / olcek; val s = kotlin.math.sin(-aci) / olcek
        val t0 = l.mapNotNull { q -> val d = FloatArray(100); if (!tanimla(k, p, q.x, q.y, olcek, aci, d)) null else { val a = q.x - x; val b = q.y - y; Tanim(d, ornek(k.u, W, H, q.x, q.y), ornek(k.v, W, H, q.x, q.y), c * a - s * b, s * a + c * b, q) } }
        if (t0.size < 8) return; if (hafiza.size >= 6) hafiza.removeAt(1); hafiza += Gorunum(t0, olcek); sonHafiza = t }
    /** Bütün karede aranır; ancak çok sayıda köşe AYNI kayma/ölçek/açıyla yerine oturursa bulunmuş sayılır (benzer renkli başka yere atlamaz). */
    private fun yenidenBul(k: Kare, p: List<Katman>, duzelt: Boolean = false): Boolean {
        if (hafiza.isEmpty()) return false
        val eskiK = ks; ks = ArrayList(); for (j in 0 until 8) for (i in 0 until 5) koseEkle(p[0], max(4f, W * i / 5f), max(4f, H * j / 8f), min(W - 5f, W * (i + 1) / 5f), min(H - 5f, H * (j + 1) / 8f), 11, 6f, false)
        val adaylar = ks; ks = eskiK; if (adaylar.size < 8) return false
        val ol = floatArrayOf(0.62f, 0.79f, 1f, 1.26f, 1.6f); val T = arrayOfNulls<FloatArray>(adaylar.size * ol.size); val U = FloatArray(adaylar.size) { ornek(k.u, W, H, adaylar[it].x, adaylar[it].y) }; val V = FloatArray(adaylar.size) { ornek(k.v, W, H, adaylar[it].x, adaylar[it].y) }
        IntStream.range(0, T.size).parallel().forEach { i -> val c = adaylar[i / ol.size]; val d = FloatArray(100); if (tanimla(k, p, c.x, c.y, (olcek * ol[i % ol.size]).coerceIn(0.15f, 6f), aci, d)) T[i] = d }
        var en: FloatArray? = null; var enN = 0; var enL: List<Int> = emptyList()
        for (g in hafiza) { val m = g.l.size; val es = IntArray(m) { -1 }
            IntStream.range(0, m).parallel().forEach { q -> val a = g.l[q]; var b = 0.72f; for (i in T.indices) { val d = T[i] ?: continue; val c = i / ol.size; val renk = abs(U[c] - a.u) + abs(V[c] - a.v); if (renk > 34f) continue; var z = 0f; for (e in 0 until 100) z += d[e] * a.d[e]; z -= renk * 0.003f; if (z > b) { b = z; es[q] = c } } }
            val l = (0 until m).filter { es[it] >= 0 }; if (l.size < 7) continue
            for (i in l) for (j in l) { if (j <= i || es[i] == es[j]) continue; val a = g.l[i]; val b = g.l[j]; val ax = b.ox - a.ox; val ay = b.oy - a.oy; val ll = ax * ax + ay * ay; if (ll < 144f) continue
                val p0 = adaylar[es[i]]; val p1 = adaylar[es[j]]; val bx = p1.x - p0.x; val by = p1.y - p0.y; val ca = (ax * bx + ay * by) / ll; val sa = (ax * by - ay * bx) / ll; val o = sqrt(ca * ca + sa * sa); if (o < olcek * 0.45f || o > olcek * 2.2f) continue
                var da = kotlin.math.atan2(sa, ca) - aci; while (da > Math.PI) da -= 2 * Math.PI.toFloat(); while (da < -Math.PI) da += 2 * Math.PI.toFloat(); if (abs(da) > 0.6f) continue
                val tx = p0.x - (ca * a.ox - sa * a.oy); val ty = p0.y - (sa * a.ox + ca * a.oy); val e = 3.5f * o.coerceIn(0.8f, 1.8f); val kim = HashSet<Int>(); val ic = ArrayList<Int>()
                for (q in l) { val c = g.l[q]; val h = adaylar[es[q]]; if (hyp(ca * c.ox - sa * c.oy + tx - h.x, sa * c.ox + ca * c.oy + ty - h.y) < e && kim.add(es[q])) ic += q }
                if (ic.size > enN) { enN = ic.size; en = floatArrayOf(ca, sa, tx, ty, l.size.toFloat()); enL = ic.map { es[it] } } } }
        val s = en ?: return false; if (enN < (if (duzelt) 12 else 8) || enN < s[4] * 0.3f) return false
        val ix = enL.map { adaylar[it].x }; val iy = enL.map { adaylar[it].y }; if ((ix.max() - ix.min()) + (iy.max() - iy.min()) < L * 0.05f) return false
        val yo = sqrt(s[0] * s[0] + s[1] * s[1]); val ya = kotlin.math.atan2(s[1], s[0])
        if (s[2] > 6 && s[3] > 6 && s[2] < W - 7 && s[3] < H - 7) { val q = kalip(k, s[2], s[3], yo, ya, false); if (kaliplar.maxOf { puan(it, q) } < (if (duzelt) enZ + 0.1f else if (enN >= 14) 0.25f else 0.4f)) return false } else if (enN < 9 || duzelt) return false
        if (duzelt && hyp(s[2] - x, s[3] - y) < 3f) return true
        x = s[2]; y = s[3]; olcek = yo; aci = ya; val iy2 = enL.toSet(); val ic = adaylar.filterIndexed { i, _ -> i in iy2 }; val ya2 = L * 0.035f * olcek.coerceIn(0.6f, 2f)
        // tutan köşelerin hemen yanındakiler de aynı yüzeydendir
        adaylar.forEachIndexed { i, c -> c.puan = if (i in iy2) 1f else if (ic.count { hyp(it.x - c.x, it.y - c.y) < ya2 } >= 2) 0.6f else 0f }; ks = adaylar; saglam = t; ortulu = false; yakinZ = 0.6f; refIste = true; uyumlu = enN; return true
    }
    private var kotu = 0; private var disKotu = 0
    private fun icinde(pay: Float) = x >= pay && y >= pay && x < W - pay && y < H - pay
    /** Nokta hâlâ dokunulan yerde mi? Görünüş art arda tutmuyorsa (sahne değişti) ya da kare dışındaki nokta doğrulanamıyorsa izleme bırakılır; nesne görülünce yeniden bulunur. */
    private fun dogrula(k: Kare, p: List<Katman>): Boolean {
        if (icinde(0f)) { val esz = if (disKotu > 0) 0.35f else 0.2f; kotu = if (enZ >= esz) 0 else kotu + 1; if (kotu == 0) disKotu = 0
            if (kotu < 4) { if (enZ < 0.62f && t % 10 == 0) yenidenBul(k, p, true); return true }      // görünüş zayıfladıysa hafızadan düzeltilir
            kotu = 0; if (disKotu == 0 && uyumlu >= 10) { yenidenBul(k, p, true); return true }      // köşeler sağlam, yalnız görünüş değişti (nesne döndü)
            if (yenidenBul(k, p)) return true; for (i in 1..3) if (saglamlar.size > i) saglamlar[saglamlar.size - i] = false }
        else { kotu = 0; disKotu = max(1, disKotu); if (t % 4 != 0) return true; if (yenidenBul(k, p)) { disKotu = 1; return true }; disKotu++; if (disKotu < 5) return true }
        for (c in ks) c.puan = min(c.puan, 0f); kayip = 5; disKotu = 1; return false
    }

    // ---- köşeler: noktanın çevresinde sık, karenin kalanında seyrek (arka planın hareketi bilinsin diye) ----
    private fun tamamla(k: Katman) {
        // hız: başka yüzeydeki fazla köşeler bırakılır (en yeniler; eskiler hareketi daha iyi gösterir)
        val eksi = ks.count { it.puan <= 0f && hyp(it.x - x, it.y - y) >= alan() * 0.8f }; if (eksi > 170) { var at = eksi - 150; val sil = HashSet<Kose>(); for (i in ks.indices.reversed()) { if (at <= 0) break; val c = ks[i]; if (c.puan <= 0f && hyp(c.x - x, c.y - y) >= alan() * 0.8f) { sil += c; at-- } }; ks = ArrayList(ks.filter { it !in sil }) }
        // dokunulan yerin hemen çevresi: düz yüzeyde (parmak, yanak) zayıf köşeler de alınır, yoksa uzaktaki güçlü köşeler noktayı sürükler
        val ic = alan() * IC; val ick = ks.count { hyp(it.x - x, it.y - y) < ic && (!karar || it.puan >= 0f) }
        if (ick < 22) koseEkle(k, max(4f, x - ic), max(4f, y - ic), min(W - 5f, x + ic), min(H - 5f, y + ic), 28 - ick, 3.5f, true, ic, 6f)
        val yk = ks.count { hyp(it.x - x, it.y - y) < alan() && (!karar || it.puan >= 0f) }
        if (yk < 60) koseEkle(k, max(4f, x - alan()), max(4f, y - alan()), min(W - 5f, x + alan()), min(H - 5f, y + alan()), 90 - yk, 5f, true)
        if (ks.size - yk < 90) { val gx = 4; val gy = 6; for (j in 0 until gy) for (i in 0 until gx) { val x0 = W * i / gx.toFloat(); val y0 = H * j / gy.toFloat(); val x1 = x0 + W / gx; val y1 = y0 + H / gy
            val v = ks.count { it.x >= x0 && it.x < x1 && it.y >= y0 && it.y < y1 }; if (v < 6) koseEkle(k, max(4f, x0), max(4f, y0), min(W - 5f, x1), min(H - 5f, y1), 6 - v, 14f, false) } }
    }
    private fun koseEkle(k: Katman, fx0: Float, fy0: Float, fx1: Float, fy1: Float, say: Int, ara: Float, daire: Boolean, yr: Float = alan(), enAz: Float = 60f) {
        val x0 = fx0.toInt(); val y0 = fy0.toInt(); val x1 = fx1.toInt(); val y1 = fy1.toInt(); if (x1 - x0 < 6 || y1 - y0 < 6 || say <= 0) return
        val w = k.w; val bw = x1 - x0 + 1; val bh = y1 - y0 + 1; val a = FloatArray(bw * bh); var en = 0f; val R2 = yr * yr
        // 5×5 toplam, ayrık iki geçişle
        val pxx = FloatArray(bw * bh); val pxy = FloatArray(bw * bh); val pyy = FloatArray(bw * bh)
        for (yy in 0 until bh) for (xx in 0 until bw) { var p = 0f; var q = 0f; var r = 0f; val b = (y0 + yy) * w + x0 + xx; for (i in -2..2) { val e = k.gx[b + i]; val f = k.gy[b + i]; p += e * e; q += e * f; r += f * f }; val o = yy * bw + xx; pxx[o] = p; pxy[o] = q; pyy[o] = r }
        for (yy in 2 until bh - 2) for (xx in 0 until bw) { if (daire && (x0 + xx - x) * (x0 + xx - x) + (y0 + yy - y) * (y0 + yy - y) > R2) continue
            var p = 0f; var q = 0f; var r = 0f; for (j in -2..2) { val o = (yy + j) * bw + xx; p += pxx[o]; q += pxy[o]; r += pyy[o] }; val m = (p + r - sqrt((p - r) * (p - r) + 4 * q * q)) / 2f; a[yy * bw + xx] = m; if (m > en) en = m }
        val esik = max(en * 0.01f, enAz); val aday = ArrayList<Int>()
        for (yy in 1 until bh - 1) for (xx in 1 until bw - 1) { val i = yy * bw + xx; val s = a[i]; if (s >= esik && s >= a[i - 1] && s >= a[i + 1] && s >= a[i - bw] && s >= a[i + bw]) aday += i }
        aday.sortByDescending { a[it] }; var n = 0
        for (i in aday) { if (n >= say) break; val px = (x0 + i % bw).toFloat(); val py = (y0 + i / bw).toFloat(); if (ks.any { hyp(it.x - px, it.y - py) < ara }) continue
            val c = Kose(px, py, t); c.hx[t % GEC] = px; c.hy[t % GEC] = py
            if (karar) { val yk = ks.filter { it.dogum < t }.sortedBy { hyp(it.x - px, it.y - py) }.take(4); if (yk.size == 4 && yk.all { hyp(it.x - px, it.y - py) < alan() * 0.35f }) { if (yk.all { it.puan > 0f }) { if (!ortulu) c.puan = 0.6f } else if (yk.all { it.puan < 0f }) c.puan = -0.6f } }
            ks += c; n++ }
    }

    // ---- benzerlik dönüşümü ----
    private inner class Donusum(val a: Float, val b: Float, val tx: Float, val ty: Float, val n: Int) {
        fun x(px: Float, py: Float) = a * px - b * py + tx
        fun y(px: Float, py: Float) = b * px + a * py + ty
        fun olcek() = sqrt(a * a + b * b)
        fun hata(c: Kose, s: Int, u: Int) = hyp(x(gX(c, s), gY(c, s)) - gX(c, u), y(gX(c, s), gY(c, s)) - gY(c, u))
    }
    /** s karesinden u karesine ortak hareket; (px,py)'ye yakın köşeler ağır basar (sig). */
    private fun donusum(l: List<Kose>, s: Int, u: Int, px: Float, py: Float, sig: Float, esik: Float): Donusum? {
        val n = l.size; if (n < 3) return null
        val sx = FloatArray(n) { gX(l[it], s) }; val sy = FloatArray(n) { gY(l[it], s) }; val dx = FloatArray(n) { gX(l[it], u) }; val dy = FloatArray(n) { gY(l[it], u) }
        val ag = FloatArray(n) { val ex = sx[it] - px; val ey = sy[it] - py; exp(-min(30f, (ex * ex + ey * ey) / (2 * sig * sig))) + 0.03f }
        var rnd = 0x2545F491L xor n.toLong(); fun sayi(m: Int): Int { rnd = rnd * 6364136223846793005L + 1442695040888963407L; return ((rnd ushr 33) % m).toInt() }
        val e2 = esik * esik; var en = -1f; var d: FloatArray? = null
        repeat(TUR) { val i = sayi(n); var j = sayi(n); if (i == j) j = (j + 1) % n
            val x0 = sx[j] - sx[i]; val y0 = sy[j] - sy[i]; val x1 = dx[j] - dx[i]; val y1 = dy[j] - dy[i]; val ll = x0 * x0 + y0 * y0; if (ll < 36f) return@repeat
            val a = (x0 * x1 + y0 * y1) / ll; val b = (x0 * y1 - y0 * x1) / ll; val sc = a * a + b * b; if (sc < 0.1f || sc > 10f) return@repeat
            val tx = dx[i] - (a * sx[i] - b * sy[i]); val ty = dy[i] - (b * sx[i] + a * sy[i]); var p = 0f
            for (q in 0 until n) { val ex = a * sx[q] - b * sy[q] + tx - dx[q]; val ey = b * sx[q] + a * sy[q] + ty - dy[q]; val r = ex * ex + ey * ey; if (r < e2) p += ag[q] * (1f - r / e2) }
            if (p > en) { en = p; d = floatArrayOf(a, b, tx, ty) } }
        var m = d ?: return null; var say = 0
        repeat(3) { var w = 0.0; var mx = 0.0; var my = 0.0; var mu = 0.0; var mv = 0.0; say = 0; val g = DoubleArray(n)
            for (q in 0 until n) { val ex = m[0] * sx[q] - m[1] * sy[q] + m[2] - dx[q]; val ey = m[1] * sx[q] + m[0] * sy[q] + m[3] - dy[q]; val r = ex * ex + ey * ey; if (r >= e2) continue
                say++; val z = (1.0 - r / e2); g[q] = ag[q] * z * z; w += g[q]; mx += g[q] * sx[q]; my += g[q] * sy[q]; mu += g[q] * dx[q]; mv += g[q] * dy[q] }
            if (say < 2 || w <= 0) return null; mx /= w; my /= w; mu /= w; mv /= w; var sa = 0.0; var sb = 0.0; var ss = 1e-9
            for (q in 0 until n) if (g[q] > 0) { val ax = sx[q] - mx; val ay = sy[q] - my; val bx = dx[q] - mu; val by = dy[q] - mv; sa += g[q] * (ax * bx + ay * by); sb += g[q] * (ax * by - ay * bx); ss += g[q] * (ax * ax + ay * ay) }
            val a = sa / ss; val b = sb / ss; m = floatArrayOf(a.toFloat(), b.toFloat(), (mu - (a * mx - b * my)).toFloat(), (mv - (b * mx + a * my)).toFloat()) }
        val sc = m[0] * m[0] + m[1] * m[1]; if (sc < 0.1f || sc > 10f) return null
        return Donusum(m[0], m[1], m[2], m[3], say)
    }

    // ---- görüntü piramidi ve Lucas-Kanade ----
    private fun piramit(k: Kare): List<Katman> { val l = ArrayList<Katman>(KATMAN); var v = k.y; var w = k.w; var h = k.h
        for (i in 0 until KATMAN) { l += egim(w, h, v); if (min(w, h) < 40) break; val w2 = w / 2; val h2 = h / 2; val o = FloatArray(w2 * h2); val s = v; val sw = w; for (yy in 0 until h2) for (xx in 0 until w2) { val q = 2 * yy * sw + 2 * xx; o[yy * w2 + xx] = (s[q] + s[q + 1] + s[q + sw] + s[q + sw + 1]) * 0.25f }; v = o; w = w2; h = h2 }
        return l }
    private fun egim(w: Int, h: Int, v: FloatArray): Katman { val gx = FloatArray(w * h); val gy = FloatArray(w * h)
        for (yy in 1 until h - 1) for (xx in 1 until w - 1) { val i = yy * w + xx
            gx[i] = (3 * (v[i - w + 1] - v[i - w - 1]) + 10 * (v[i + 1] - v[i - 1]) + 3 * (v[i + w + 1] - v[i + w - 1])) / 32f
            gy[i] = (3 * (v[i + w - 1] - v[i - w - 1]) + 10 * (v[i + w] - v[i - w]) + 3 * (v[i + w + 1] - v[i - w + 1])) / 32f }
        return Katman(w, h, v, gx, gy) }
    private fun ornek(a: FloatArray, w: Int, h: Int, x: Float, y: Float): Float { val cx = x.coerceIn(0f, w - 1.001f); val cy = y.coerceIn(0f, h - 1.001f); val x0 = cx.toInt().coerceAtMost(w - 2); val y0 = cy.toInt().coerceAtMost(h - 2); val fx = cx - x0; val fy = cy - y0; val i = y0 * w + x0
        return (a[i] * (1 - fx) + a[i + 1] * fx) * (1 - fy) + (a[i + w] * (1 - fx) + a[i + w + 1] * fx) * fy }
    private fun lk(A: List<Katman>, B: List<Katman>, x: Float, y: Float, ox: Float, oy: Float): FloatArray? {
        val lv = min(A.size, B.size); var dx = (ox - x) / (1 shl (lv - 1)); var dy = (oy - y) / (1 shl (lv - 1)); val r = PEN; val n = (2 * r + 1) * (2 * r + 1); val ix = FloatArray(n); val iy = FloatArray(n); val iv = FloatArray(n)
        for (l in lv - 1 downTo 0) { val a = A[l]; val b = B[l]; val s = 1f / (1 shl l); val px = x * s; val py = y * s
            var gxx = 0f; var gxy = 0f; var gyy = 0f; var k = 0
            for (j in -r..r) for (i in -r..r) { val ex = ornek(a.gx, a.w, a.h, px + i, py + j); val ey = ornek(a.gy, a.w, a.h, px + i, py + j); ix[k] = ex; iy[k] = ey; iv[k] = ornek(a.v, a.w, a.h, px + i, py + j); gxx += ex * ex; gxy += ex * ey; gyy += ey * ey; k++ }
            val det = gxx * gyy - gxy * gxy; val oz = (gxx + gyy - sqrt(max(0f, (gxx - gyy) * (gxx - gyy) + 4 * gxy * gxy))) / 2f / n
            if (det < 1e-6f || oz < 1e-2f) { if (l == 0) return null; dx *= 2; dy *= 2; continue }
            for (it in 0 until YINE) { var bx = 0f; var by = 0f; k = 0
                for (j in -r..r) for (i in -r..r) { val f = iv[k] - ornek(b.v, b.w, b.h, px + i + dx, py + j + dy); bx += f * ix[k]; by += f * iy[k]; k++ }
                val ux = (gyy * bx - gxy * by) / det; val uy = (gxx * by - gxy * bx) / det; dx += ux; dy += uy; if (ux * ux + uy * uy < 4e-4f) break }
            if (l > 0) { dx *= 2; dy *= 2 } }
        val rx = x + dx; val ry = y + dy; return if (rx < 0 || ry < 0 || rx > W - 1 || ry > H - 1 || rx.isNaN() || ry.isNaN()) null else floatArrayOf(rx, ry)
    }
    private fun hyp(a: Float, b: Float) = sqrt(a * a + b * b)


    companion object { const val IC = 0.4f; const val KR = 9; const val KA = 2f; val YON = arrayOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f); const val GEC = 50; const val KATMAN = 4; const val PEN = 6; const val YINE = 10; const val IG = 1f; const val ESIK = 1.6f; const val AYRIK = 4.5f; const val YAMA = 12; const val TUR = 160; val PENCERELER = intArrayOf(5, 10, 20, 40) }
}
