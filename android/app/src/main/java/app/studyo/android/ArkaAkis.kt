package app.studyo.android

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/* 5.61 — ARKADA YAZI, VİDEO: maskeyi harekete ve vücudun gerçek kenarına oturtma.
   Kesme modeli pahalı olduğu için her karede çalışmaz (anahtar kareler). Aradaki her kare için iki yandaki anahtar maske, o karenin
   hareketine göre TAŞINIR (blok eşleştirme, iki yönden) ve kenar şeridinde renkle DÜZELTİLİR: pikselin rengi yakındaki kişi rengine mi arka
   plan rengine mi yakınsa oraya verilir. Eskiden aradaki kareler iki maskenin karışımıydı → hızlı harekette yüz kesiliyor, gökyüzü kalıyordu.
   Android bağımlılığı yoktur (masaüstünde ölçülür). */

/** Bir video karesi: ARGB pikseller (w×h) ve hareket için küçültülmüş parlaklıklar. */
class AkKare(val ms: Long, val px: IntArray, val w: Int, val h: Int) {
    val w2 = w / 2; val h2 = h / 2; val w4 = w / 4; val h4 = h / 4
    /** 1/2 ve 1/4 parlaklık. */
    val y2: ByteArray by lazy { ByteArray(w2 * h2) { i -> val x = (i % w2) * 2; val y = (i / w2) * 2; val o = y * w + x
        ((par(px[o]) + par(px[o + 1]) + par(px[o + w]) + par(px[o + w + 1])) shr 2).toByte() } }
    val y4: ByteArray by lazy { ByteArray(w4 * h4) { i -> val x = (i % w4) * 2; val y = (i / w4) * 2; val o = y * w2 + x
        (((y2[o].toInt() and 255) + (y2[o + 1].toInt() and 255) + (y2[o + w2].toInt() and 255) + (y2[o + w2 + 1].toInt() and 255)) shr 2).toByte() } }
    private fun par(c: Int) = ((c shr 16 and 255) * 77 + (c shr 8 and 255) * 150 + (c and 255) * 29) shr 8
}

/** Kaba hareket alanı: her ızgara düğümünde (8 px arayla) tam boy piksel cinsinden kayma; a'daki x noktası b'de x + (dx,dy). */
class AkAlan(val gw: Int, val gh: Int, val dx: FloatArray, val dy: FloatArray) {
    companion object { const val ADIM = 16 }
}

object ArkaAkis {
    /** a karesinden b karesine hareket. Önce 1/4 boyda geniş arama (±yaricap·4 px), sonra 1/2 boyda ince arama. */
    fun hareket(a: AkKare, b: AkKare, yaricap: Int = 7): AkAlan {
        val gw = a.w / AkAlan.ADIM + 1; val gh = a.h / AkAlan.ADIM + 1
        val dx = IntArray(gw * gh); val dy = IntArray(gw * gh)
        val A = a.y4; val B = b.y4; val w = a.w4; val h = a.h4
        for (gy in 0 until gh) for (gx in 0 until gw) {
            val cx = (gx * AkAlan.ADIM / 4).coerceIn(4, w - 5); val cy = (gy * AkAlan.ADIM / 4).coerceIn(4, h - 5)
            var en = sad(A, B, w, h, cx, cy, 0, 0, 4, Int.MAX_VALUE) - 24; var ex = 0; var ey = 0     // eşitlikte durağan kal (düz gökyüzü)
            // komşunun hareketi iyi bir ilk tahmindir
            if (gx > 0) { val i = gy * gw + gx - 1; val s = sad(A, B, w, h, cx, cy, dx[i], dy[i], 4, en) - 12; if (s < en) { en = s; ex = dx[i]; ey = dy[i] } }
            if (gy > 0) { val i = (gy - 1) * gw + gx; val s = sad(A, B, w, h, cx, cy, dx[i], dy[i], 4, en) - 12; if (s < en) { en = s; ex = dx[i]; ey = dy[i] } }
            if (en > 60) for (oy in -yaricap..yaricap) for (ox in -yaricap..yaricap) {
                val s = sad(A, B, w, h, cx, cy, ox, oy, 4, en) + (abs(ox) + abs(oy)); if (s < en) { en = s; ex = ox; ey = oy } }
            dx[gy * gw + gx] = ex; dy[gy * gw + gx] = ey
        }
        ortanca(dx, gw, gh); ortanca(dy, gw, gh)
        val fx = FloatArray(gw * gh); val fy = FloatArray(gw * gh); val A2 = a.y2; val B2 = b.y2; val w2 = a.w2; val h2 = a.h2
        for (gy in 0 until gh) for (gx in 0 until gw) { val i = gy * gw + gx
            val cx = (gx * AkAlan.ADIM / 2).coerceIn(5, w2 - 6); val cy = (gy * AkAlan.ADIM / 2).coerceIn(5, h2 - 6)
            val bx = dx[i] * 2; val by = dy[i] * 2; var ex = bx; var ey = by; var en = sad(A2, B2, w2, h2, cx, cy, bx, by, 5, Int.MAX_VALUE) - 16
            for (oy in -2..2) for (ox in -2..2) { if (ox == 0 && oy == 0) continue
                val s = sad(A2, B2, w2, h2, cx, cy, bx + ox, by + oy, 5, en); if (s < en) { en = s; ex = bx + ox; ey = by + oy } }
            fx[i] = ex * 2f; fy[i] = ey * 2f }
        return AkAlan(gw, gh, fx, fy)
    }

    private fun sad(A: ByteArray, B: ByteArray, w: Int, h: Int, cx: Int, cy: Int, dx: Int, dy: Int, r: Int, kes: Int): Int {
        var t = 0
        for (y in -r until r) { val ay = (cy + y).coerceIn(0, h - 1) * w; val by = (cy + y + dy).coerceIn(0, h - 1) * w
            val ic = cx + dx - r >= 0 && cx + dx + r <= w
            for (x in -r until r) { val bx = if (ic) cx + x + dx else (cx + x + dx).coerceIn(0, w - 1)
                t += abs((A[ay + cx + x].toInt() and 255) - (B[by + bx].toInt() and 255)) }
            if (t >= kes) return t }
        return t
    }

    /** 3×3 ortanca: tek başına sapan bloklar komşularına uyar. */
    private fun ortanca(d: IntArray, w: Int, h: Int) {
        val o = d.copyOf(); val t = IntArray(9)
        for (y in 0 until h) for (x in 0 until w) { var n = 0
            for (j in max(0, y - 1)..min(h - 1, y + 1)) for (i in max(0, x - 1)..min(w - 1, x + 1)) t[n++] = o[j * w + i]
            java.util.Arrays.sort(t, 0, n); d[y * w + x] = t[n / 2] }
    }

    /** m: b karesinin maskesi; alan: a → b. Dönen: a karesindeki maske. */
    fun tasi(m: ByteArray, w: Int, h: Int, f: AkAlan, A: Int = AkAlan.ADIM): ByteArray {
        val o = ByteArray(w * h); val gw = f.gw
        for (y in 0 until h) { val gy = min(y / A, f.gh - 2); val ty = (y - gy * A).toFloat() / A
            for (gx in 0 until gw - 1) { val x0 = gx * A; val x1 = if (gx == gw - 2) w else min(w, x0 + A)
                val i = gy * gw + gx
                val lx = f.dx[i] + (f.dx[i + gw] - f.dx[i]) * ty; val rx = f.dx[i + 1] + (f.dx[i + gw + 1] - f.dx[i + 1]) * ty
                val ly = f.dy[i] + (f.dy[i + gw] - f.dy[i]) * ty; val ry = f.dy[i + 1] + (f.dy[i + gw + 1] - f.dy[i + 1]) * ty
                for (x in x0 until x1) { val tx = (x - x0).toFloat() / A
                    val sx = (x + lx + (rx - lx) * tx + 0.5f).toInt().coerceIn(0, w - 1); val sy = (y + ly + (ry - ly) * tx + 0.5f).toInt().coerceIn(0, h - 1)
                    o[y * w + x] = m[sy * w + sx] } } }
        return o
    }

    /** Kutu toplamı (yarıçap r), yerinde olmayan; g: ara dizi. */
    private fun kutu(s: IntArray, d: IntArray, g: IntArray, w: Int, h: Int, r: Int) {
        for (y in 0 until h) { val o = y * w; var t = 0
            for (x in 0..min(r, w - 1)) t += s[o + x]
            for (x in 0 until w) { g[o + x] = t; if (x + r + 1 < w) t += s[o + x + r + 1]; if (x - r >= 0) t -= s[o + x - r] } }
        val t = IntArray(w)
        for (y in 0..min(r, h - 1)) for (x in 0 until w) t[x] += g[y * w + x]
        for (y in 0 until h) { val o = y * w
            for (x in 0 until w) d[o + x] = t[x]
            if (y + r + 1 < h) { val e = (y + r + 1) * w; for (x in 0 until w) t[x] += g[e + x] }
            if (y - r >= 0) { val c = (y - r) * w; for (x in 0 until w) t[x] -= g[c + x] } }
    }

    /** Kenarı o karenin renklerine oturtur. on: tahmini maske; ikinci: varsa öbür yönden gelen tahmin (ikisi ayrışıyorsa orası da şeride girer).
     *  bant: kenarın iki yanında kararsız sayılan genişlik (px). */
    fun duzelt(k: AkKare, on: ByteArray, ikinci: ByteArray? = null, w1: Float = 1f, bant: Int = 5): ByteArray {
        val w = k.w; val h = k.h; val w2 = (w + 1) / 2; val h2 = (h + 1) / 2; val n2 = w2 * h2
        val on2 = if (ikinci == null) on else ByteArray(w * h) { i -> ((on[i].toInt() and 255) * w1 + (ikinci[i].toInt() and 255) * (1f - w1)).roundToInt().toByte() }
        // yarı boy ızgarada kesin kişi / kesin arka plan
        val s = IntArray(n2)
        for (y in 0 until h2) for (x in 0 until w2) { val i = min(y * 2, h - 1) * w + min(x * 2, w - 1)
            var v = on2[i].toInt() and 255
            if (ikinci != null && abs((on[i].toInt() and 255) - (ikinci[i].toInt() and 255)) > 90) v = 128
            s[y * w2 + x] = if (v >= 190) 2 else if (v <= 50) 0 else 1 }
        val t1 = IntArray(n2); val g = IntArray(n2); val r1 = max(1, bant / 2)
        kutu(s, t1, g, w2, h2, r1)
        // s yeniden: 2 = kesin kişi, 0 = kesin arka plan, 1 = şerit (kenarda kutu alanı küçülür → ayrı sayılır)
        val et = ByteArray(n2)
        for (y in 0 until h2) { val sy = min(h2 - 1, y + r1) - max(0, y - r1) + 1
            for (x in 0 until w2) { val al = sy * (min(w2 - 1, x + r1) - max(0, x - r1) + 1); val v = t1[y * w2 + x]
                et[y * w2 + x] = if (v == 2 * al) 2 else if (v == 0) 0 else 1 } }
        val R = max(6, w / 44)      // renk örneği alınan komşuluk (yarı boy px)
        val fs = Array(5) { IntArray(n2) }; val bs = Array(5) { IntArray(n2) }; val a = IntArray(n2); val p2 = IntArray(n2)
        for (y in 0 until h2) for (x in 0 until w2) p2[y * w2 + x] = k.px[min(y * 2, h - 1) * w + min(x * 2, w - 1)]
        for ((hedef, no) in listOf(fs to 2, bs to 0)) for (c in 0..4) {
            for (i in 0 until n2) a[i] = if (et[i].toInt() != no) 0 else { val p = p2[i]; val q = p shr 16 and 255; val e = p shr 8 and 255; val b = p and 255
                when (c) { 0 -> q; 1 -> e; 2 -> b; 3 -> 1; else -> (q * q + e * e + b * b) shr 6 } }
            kutu(a, hedef[c], g, w2, h2, R)
        }
        val o = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) { val i = y * w + x; val j = (y / 2) * w2 + x / 2
            val e = et[j].toInt()
            if (e != 1) { o[i] = (if (e == 2) 255 else 0).toByte(); continue }
            val on0 = (on2[i].toInt() and 255) / 255f; val nf = fs[3][j]; val nb = bs[3][j]
            if (nf < 6 || nb < 6) { o[i] = on2[i]; continue }
            val fr = fs[0][j].toFloat() / nf; val fg = fs[1][j].toFloat() / nf; val fb = fs[2][j].toFloat() / nf
            val br = bs[0][j].toFloat() / nb; val bg = bs[1][j].toFloat() / nb; val bb = bs[2][j].toFloat() / nb
            val vf = max(0f, fs[4][j] * 64f / nf - fr * fr - fg * fg - fb * fb); val vb = max(0f, bs[4][j] * 64f / nb - br * br - bg * bg - bb * bb)
            val dr = fr - br; val dg = fg - bg; val db = fb - bb; val D = dr * dr + dg * dg + db * db
            val p = k.px[i]; val r = (p shr 16 and 255).toFloat(); val gg = (p shr 8 and 255).toFloat(); val b = (p and 255).toFloat()
            // her iki tarafa da uzaklık, o tarafın renk dağılımına bölünür: düzgün gökyüzünden azıcık sapan piksel kişidir
            val uf = ((r - fr) * (r - fr) + (gg - fg) * (gg - fg) + (b - fb) * (b - fb)) / (vf + 250f)
            val ub = ((r - br) * (r - br) + (gg - bg) * (gg - bg) + (b - bb) * (b - bb)) / (vb + 250f)
            val renk = if (uf + ub < 1e-4f) 0.5f else ub / (uf + ub)
            val ayrim = D / (D + 0.6f * (vf + vb) + 400f)                    // iki taraf ne kadar ayrı renkte
            val guven = (ayrim * 1.15f).coerceIn(0f, 0.92f) * min(1f, abs(renk - 0.5f) * 3f + 0.25f)
            val keskin = ((renk - 0.5f) * 1.8f + 0.5f).coerceIn(0f, 1f)
            // renk silmekte serbest, eklemekte temkinli: arka plan kıyafetle aynı renkteyse kişi dışarı taşmasın
            val g2 = if (keskin > on0) guven * (on0 * 1.6f + 0.15f).coerceAtMost(1f) else guven
            o[i] = ((on0 + (keskin - on0) * g2) * 255f).roundToInt().coerceIn(0, 255).toByte()
        }
        return o
    }

    /** İki anahtar kare arasını doldurur. kareler: [anahtar a, ara…, anahtar b]; ma, mb: düzeltilmiş anahtar maskeler. Dönen: ara karelerin maskeleri. */
    fun ara(kareler: List<AkKare>, ma: ByteArray, mb: ByteArray): List<ByteArray> {
        val n = kareler.size - 1; if (n < 2) return emptyList()
        val w = kareler[0].w; val h = kareler[0].h
        val ileri = ArrayList<ByteArray>(); var m = ma
        for (t in 1 until n) { m = tasi(m, w, h, hareket(kareler[t], kareler[t - 1])); ileri += m }
        val geri = arrayOfNulls<ByteArray>(n); m = mb
        for (t in n - 1 downTo 1) { m = tasi(m, w, h, hareket(kareler[t], kareler[t + 1])); geri[t] = m }
        return (1 until n).map { t -> duzelt(kareler[t], ileri[t - 1], geri[t]!!, 1f - t.toFloat() / n) }
    }

    /** İki kare arasındaki hareket büyüklüğü (tam boy px; en hareketli %8'lik kesimin alt sınırı). Anahtar kare sıklığını belirler. */
    fun oynama(a: AkKare, b: AkKare): Float {
        val f = hareket(a, b); val u = FloatArray(f.dx.size) { kotlin.math.hypot(f.dx[it], f.dy[it]) }; u.sort(); return u[(u.size * 0.92f).toInt().coerceAtMost(u.size - 1)]
    }
}
