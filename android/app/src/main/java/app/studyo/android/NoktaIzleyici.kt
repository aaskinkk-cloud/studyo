package app.studyo.android

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 5.02 — Çok noktalı izleyici (Android'e bağımlı değil; JVM'de test edilir).
 *
 *  Eski yöntem tek küçük yamayı (ZNCC) arıyordu: radyo ızgarası gibi TEKRARLI dokuda ve kamera yaklaşıp uzaklaştığında
 *  (ölçek değişimi) yama komşu çubuğa atlıyor, nokta nesneden kayıyordu. Yeni yöntem:
 *  • Noktanın çevresindeki çok sayıda köşe (Shi-Tomasi) bulunur.
 *  • Her köşe piramitli Lucas-Kanade optik akışıyla bir sonraki kareye taşınır; ileri-geri denetimiyle hatalılar atılır.
 *  • Köşelerin ortak hareketi BENZERLİK dönüşümü (kayma + ölçek + dönme) olarak RANSAC ile bulunur; noktaya yakın köşeler
 *    daha ağır basar (arka plan nesneyi sürüklemesin). Nokta bu dönüşümle taşınır — ölçek/dönme değişse de nesnede kalır.
 *  • Köşe azalınca noktanın çevresinden yenileri eklenir. Uyumlu köşe çok azsa kare "kayıp" sayılır. */
class NoktaIzleyici {
    class Gri(val w: Int, val h: Int, val v: FloatArray)

    private class Katman(val g: Gri, val gx: FloatArray, val gy: FloatArray)

    var x = 0f; private set
    var y = 0f; private set
    /** son karede uyumlu köşe sayısı */
    var uyumlu = 0; private set
    private var alan = 0f                    // köşe arama yarıçapı (piksel), ölçekle büyür/küçülür
    private var onceki: List<Katman>? = null
    private var kx = FloatArray(0); private var ky = FloatArray(0)

    fun basla(g: Gri, px: Float, py: Float) {
        x = px; y = py
        alan = max(g.w, g.h) * ALAN_ORAN
        val p = piramit(g); onceki = p
        val (ax, ay) = koseBul(p[0], x, y, alan, FloatArray(0), FloatArray(0))
        kx = ax; ky = ay; uyumlu = kx.size
    }

    /** Kayıp karelerde çağıranın tahminiyle noktayı yeniden konumlar (köşeler korunur). */
    fun tasi(px: Float, py: Float) { x = px; y = py }

    /** @return false = kare kayıp (nokta yerinde kalır; çağıran tahminle sürdürür) */
    fun ilerle(g: Gri): Boolean {
        val p = piramit(g); val o = onceki ?: run { onceki = p; return false }
        onceki = p
        var bulundu = false
        if (kx.size >= 3) {
            val n = kx.size
            val nx = FloatArray(n); val ny = FloatArray(n); val iyi = BooleanArray(n)
            for (i in 0 until n) {
                val f = lk(o, p, kx[i], ky[i], kx[i], ky[i]) ?: continue
                val b = lk(p, o, f.first, f.second, kx[i], ky[i]) ?: continue
                val dx = b.first - kx[i]; val dy = b.second - ky[i]
                if (dx * dx + dy * dy <= IG_ESIK * IG_ESIK) { nx[i] = f.first; ny[i] = f.second; iyi[i] = true }
            }
            val idx = (0 until n).filter { iyi[it] }
            val m = if (idx.size >= 3) benzerlikRansac(idx.map { kx[it] }, idx.map { ky[it] }, idx.map { nx[it] }, idx.map { ny[it] }) else null
            if (m != null && m.ic.size >= MIN_UYUM) {
                val (a, b, tx, ty) = m.d
                val yx = a * x - b * y + tx; val yy = b * x + a * y + ty
                x = yx; y = yy
                alan = (alan * sqrt(a * a + b * b)).coerceIn(max(g.w, g.h) * 0.05f, max(g.w, g.h) * 0.35f)
                kx = FloatArray(m.ic.size) { nx[idx[m.ic[it]]] }; ky = FloatArray(m.ic.size) { ny[idx[m.ic[it]]] }
                uyumlu = m.ic.size; bulundu = true
            } else {
                uyumlu = m?.ic?.size ?: 0
                kx = FloatArray(idx.size) { nx[idx[it]] }; ky = FloatArray(idx.size) { ny[idx[it]] }
            }
        } else uyumlu = 0
        // çerçeve dışına çıkanları at; azaldıysa noktanın çevresinden tamamla
        val ic = kx.indices.filter { kx[it] >= 2 && ky[it] >= 2 && kx[it] < g.w - 3 && ky[it] < g.h - 3 }
        kx = FloatArray(ic.size) { kx[ic[it]] }; ky = FloatArray(ic.size) { ky[ic[it]] }
        if (kx.size < YENILE) {
            val (ax, ay) = koseBul(p[0], x, y, alan, kx, ky)
            kx += ax; ky += ay
        }
        return bulundu
    }

    // ---------------- yardımcılar ----------------

    private fun piramit(g: Gri): List<Katman> {
        val l = ArrayList<Katman>(KATMAN)
        var c = g
        for (k in 0 until KATMAN) {
            l += egim(c)
            if (c.w < 40 || c.h < 40 || k == KATMAN - 1) break
            val w = c.w / 2; val h = c.h / 2; val o = FloatArray(w * h); val s = c
            for (yy in 0 until h) for (xx in 0 until w) { val i = 2 * yy * s.w + 2 * xx; o[yy * w + xx] = (s.v[i] + s.v[i + 1] + s.v[i + s.w] + s.v[i + s.w + 1]) * 0.25f }
            c = Gri(w, h, o)
        }
        return l
    }

    /** Scharr eğimleri (Lucas-Kanade için en doğru 3×3 türev). */
    private fun egim(g: Gri): Katman {
        val w = g.w; val h = g.h; val v = g.v
        val gx = FloatArray(w * h); val gy = FloatArray(w * h)
        for (yy in 1 until h - 1) for (xx in 1 until w - 1) {
            val i = yy * w + xx
            gx[i] = (3 * (v[i - w + 1] - v[i - w - 1]) + 10 * (v[i + 1] - v[i - 1]) + 3 * (v[i + w + 1] - v[i + w - 1])) / 32f
            gy[i] = (3 * (v[i + w - 1] - v[i - w - 1]) + 10 * (v[i + w] - v[i - w]) + 3 * (v[i + w + 1] - v[i - w + 1])) / 32f
        }
        return Katman(g, gx, gy)
    }

    private fun ornek(a: FloatArray, w: Int, h: Int, x: Float, y: Float): Float {
        val x0 = x.toInt().coerceIn(0, w - 2); val y0 = y.toInt().coerceIn(0, h - 2)
        val fx = (x - x0).coerceIn(0f, 1f); val fy = (y - y0).coerceIn(0f, 1f); val i = y0 * w + x0
        return (a[i] * (1 - fx) + a[i + 1] * fx) * (1 - fy) + (a[i + w] * (1 - fx) + a[i + w + 1] * fx) * fy
    }

    /** Piramitli Lucas-Kanade: (x,y) noktası A'dan B'ye; (ox,oy) başlangıç tahmini. Başarısızsa null. */
    private fun lk(A: List<Katman>, B: List<Katman>, x: Float, y: Float, ox: Float, oy: Float): Pair<Float, Float>? {
        val L = min(A.size, B.size)
        var dx = (ox - x) / (1 shl (L - 1)); var dy = (oy - y) / (1 shl (L - 1))
        val r = PENCERE; val n = (2 * r + 1) * (2 * r + 1)
        val ix = FloatArray(n); val iy = FloatArray(n); val iv = FloatArray(n)
        for (l in L - 1 downTo 0) {
            val a = A[l]; val b = B[l]; val s = 1f / (1 shl l)
            val px = x * s; val py = y * s
            if (px < r + 1 || py < r + 1 || px > a.g.w - r - 2 || py > a.g.h - r - 2) { if (l == 0) return null; dx *= 2; dy *= 2; continue }
            var gxx = 0f; var gxy = 0f; var gyy = 0f; var k = 0
            for (j in -r..r) for (i in -r..r) {
                val qx = px + i; val qy = py + j
                val ex = ornek(a.gx, a.g.w, a.g.h, qx, qy); val ey = ornek(a.gy, a.g.w, a.g.h, qx, qy)
                ix[k] = ex; iy[k] = ey; iv[k] = ornek(a.g.v, a.g.w, a.g.h, qx, qy)
                gxx += ex * ex; gxy += ex * ey; gyy += ey * ey; k++
            }
            val det = gxx * gyy - gxy * gxy
            val izl = gxx + gyy; val minOz = (izl - sqrt(max(0f, (gxx - gyy) * (gxx - gyy) + 4 * gxy * gxy))) / 2f / n
            if (det < 1e-6f || minOz < 1e-3f) return null
            for (it in 0 until YINELE) {
                var bx = 0f; var by = 0f; k = 0
                for (j in -r..r) for (i in -r..r) {
                    val qx = px + i + dx; val qy = py + j + dy
                    val fark = iv[k] - ornek(b.g.v, b.g.w, b.g.h, qx, qy)
                    bx += fark * ix[k]; by += fark * iy[k]; k++
                }
                val ux = (gyy * bx - gxy * by) / det; val uy = (gxx * by - gxy * bx) / det
                dx += ux; dy += uy
                if (ux * ux + uy * uy < 1e-4f) break
            }
            if (l > 0) { dx *= 2; dy *= 2 }
        }
        val rx = x + dx; val ry = y + dy
        if (rx < 0 || ry < 0 || rx > B[0].g.w - 1 || ry > B[0].g.h - 1) return null
        return rx to ry
    }

    /** Shi-Tomasi köşeleri: (cx,cy) çevresinde yarıçap R içinde, var olanlara MIN_ARA pikselden yakın olmayan en güçlüler. */
    private fun koseBul(k: Katman, cx: Float, cy: Float, R: Float, vx: FloatArray, vy: FloatArray): Pair<FloatArray, FloatArray> {
        val w = k.g.w; val h = k.g.h
        val x0 = max(4, (cx - R).toInt()); val x1 = min(w - 5, (cx + R).toInt())
        val y0 = max(4, (cy - R).toInt()); val y1 = min(h - 5, (cy + R).toInt())
        if (x1 <= x0 || y1 <= y0) return FloatArray(0) to FloatArray(0)
        val bw = x1 - x0 + 1; val bh = y1 - y0 + 1
        val skor = FloatArray(bw * bh)
        var enB = 0f
        for (yy in y0..y1) for (xx in x0..x1) {
            if ((xx - cx) * (xx - cx) + (yy - cy) * (yy - cy) > R * R) continue
            var a = 0f; var b = 0f; var c = 0f
            for (j in -2..2) for (i in -2..2) { val q = (yy + j) * w + xx + i; val ex = k.gx[q]; val ey = k.gy[q]; a += ex * ex; b += ex * ey; c += ey * ey }
            val m = (a + c - sqrt((a - c) * (a - c) + 4 * b * b)) / 2f
            skor[(yy - y0) * bw + (xx - x0)] = m; if (m > enB) enB = m
        }
        if (enB <= 0f) return FloatArray(0) to FloatArray(0)
        val esik = enB * 0.01f
        val aday = ArrayList<Int>()
        for (yy in 1 until bh - 1) for (xx in 1 until bw - 1) {
            val i = yy * bw + xx; val s = skor[i]
            if (s < esik) continue
            if (s < skor[i - 1] || s < skor[i + 1] || s < skor[i - bw] || s < skor[i + bw]) continue
            aday += i
        }
        aday.sortByDescending { skor[it] }
        val ox = ArrayList<Float>(); val oy = ArrayList<Float>()
        val tx = ArrayList<Float>(); val ty = ArrayList<Float>()
        for (i in vx.indices) { tx += vx[i]; ty += vy[i] }
        val hedef = HEDEF - vx.size
        for (i in aday) {
            if (ox.size >= hedef) break
            val px = (x0 + i % bw).toFloat(); val py = (y0 + i / bw).toFloat()
            var uzak = true
            for (q in tx.indices) { val ddx = tx[q] - px; val ddy = ty[q] - py; if (ddx * ddx + ddy * ddy < MIN_ARA * MIN_ARA) { uzak = false; break } }
            if (!uzak) continue
            ox += px; oy += py; tx += px; ty += py
        }
        return ox.toFloatArray() to oy.toFloatArray()
    }

    private class Model(val d: FloatArray, val ic: IntArray)
    private operator fun FloatArray.component4() = this[3]

    /** Benzerlik dönüşümü x' = a·x − b·y + tx, y' = b·x + a·y + ty; RANSAC (2 nokta), noktaya yakın köşeler ağır basar. */
    private fun benzerlikRansac(sx: List<Float>, sy: List<Float>, dx: List<Float>, dy: List<Float>): Model? {
        val n = sx.size
        val sig = alan * 0.6f
        val ag = FloatArray(n) { val ex = sx[it] - x; val ey = sy[it] - y; exp(-(ex * ex + ey * ey) / (2 * sig * sig)) + 0.05f }
        var rnd = 0x2545F491L xor n.toLong()
        fun sayi(m: Int): Int { rnd = (rnd * 6364136223846793005L + 1442695040888963407L); return ((rnd ushr 33) % m).toInt() }
        var enIyi: IntArray? = null; var enSkor = -1f
        val e2 = RANSAC_ESIK * RANSAC_ESIK
        repeat(min(RANSAC_TUR, n * (n - 1) / 2 * 2)) {
            val i = sayi(n); var j = sayi(n); if (i == j) j = (j + 1) % n
            val d = ikiNokta(sx[i], sy[i], sx[j], sy[j], dx[i], dy[i], dx[j], dy[j]) ?: return@repeat
            val sc = d[0] * d[0] + d[1] * d[1]; if (sc < 0.25f || sc > 4f) return@repeat
            var s = 0f; var c = 0
            for (q in 0 until n) { val ex = d[0] * sx[q] - d[1] * sy[q] + d[2] - dx[q]; val ey = d[1] * sx[q] + d[0] * sy[q] + d[3] - dy[q]; if (ex * ex + ey * ey < e2) { s += ag[q]; c++ } }
            if (s > enSkor) { enSkor = s; enIyi = IntArray(c).also { a -> var t = 0; for (q in 0 until n) { val ex = d[0] * sx[q] - d[1] * sy[q] + d[2] - dx[q]; val ey = d[1] * sx[q] + d[0] * sy[q] + d[3] - dy[q]; if (ex * ex + ey * ey < e2) a[t++] = q } } }
        }
        var ic = enIyi ?: return null
        if (ic.size < 2) return null
        // uyumlularla ağırlıklı en küçük kareler; bir kez daha uyumlu seç
        var d = enKucukKare(ic, sx, sy, dx, dy, ag) ?: return null
        val yeni = (0 until n).filter { q -> val ex = d[0] * sx[q] - d[1] * sy[q] + d[2] - dx[q]; val ey = d[1] * sx[q] + d[0] * sy[q] + d[3] - dy[q]; ex * ex + ey * ey < e2 }.toIntArray()
        if (yeni.size >= 2) { ic = yeni; d = enKucukKare(ic, sx, sy, dx, dy, ag) ?: d }
        return Model(d, ic)
    }

    private fun ikiNokta(x1: Float, y1: Float, x2: Float, y2: Float, u1: Float, v1: Float, u2: Float, v2: Float): FloatArray? {
        val px = x2 - x1; val py = y2 - y1; val qx = u2 - u1; val qy = v2 - v1
        val l = px * px + py * py; if (l < 4f) return null
        val a = (px * qx + py * qy) / l; val b = (px * qy - py * qx) / l
        return floatArrayOf(a, b, u1 - (a * x1 - b * y1), v1 - (b * x1 + a * y1))
    }

    private fun enKucukKare(ic: IntArray, sx: List<Float>, sy: List<Float>, dx: List<Float>, dy: List<Float>, ag: FloatArray): FloatArray? {
        var W = 0.0; var mx = 0.0; var my = 0.0; var mu = 0.0; var mv = 0.0
        for (q in ic) { val w = ag[q].toDouble(); W += w; mx += w * sx[q]; my += w * sy[q]; mu += w * dx[q]; mv += w * dy[q] }
        if (W <= 0) return null
        mx /= W; my /= W; mu /= W; mv /= W
        var sa = 0.0; var sb = 0.0; var ss = 0.0
        for (q in ic) {
            val w = ag[q].toDouble(); val px = sx[q] - mx; val py = sy[q] - my; val qx = dx[q] - mu; val qy = dy[q] - mv
            sa += w * (px * qx + py * qy); sb += w * (px * qy - py * qx); ss += w * (px * px + py * py)
        }
        if (ss < 1e-6) return floatArrayOf(1f, 0f, (mu - mx).toFloat(), (mv - my).toFloat())
        val a = sa / ss; val b = sb / ss
        val sc = a * a + b * b; if (sc < 0.25 || sc > 4.0) return null
        return floatArrayOf(a.toFloat(), b.toFloat(), (mu - (a * mx - b * my)).toFloat(), (mv - (b * mx + a * my)).toFloat())
    }

    companion object {
        const val ALAN_ORAN = 0.12f   // köşe arama yarıçapı = uzun kenarın %12'si
        const val KATMAN = 4
        const val PENCERE = 6         // 13×13 LK penceresi
        const val YINELE = 12
        const val IG_ESIK = 1.0f      // ileri-geri hata sınırı (piksel)
        const val RANSAC_ESIK = 1.5f
        const val RANSAC_TUR = 150
        const val MIN_UYUM = 5
        const val HEDEF = 100
        const val YENILE = 40
        const val MIN_ARA = 5f
    }
}
