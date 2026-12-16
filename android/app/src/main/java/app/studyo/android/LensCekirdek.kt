package app.studyo.android

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** 5.03: gerçek mercek (lens) bulanıklığı — Android'e bağımlı değil (JVM'de test edilir); GL gölgelendiricisi (LensBokeh.kt) aynı örnek
 *  yerleşimini ve ağırlıkları kullanır.
 *
 *  Ahmet'in CapCut örneğinden ölçülen: her parlak nokta içi boş, kenarı parlak bir HALKAYA dönüşür (mercek odak dışı); bulanıklık yarıçapı
 *  kısa kenarın ≈%2,5'inden başlayıp ≈3,1 sn'de neredeyse doğrusal azalarak sıfıra iner.
 *  Yöntem: doğrusal ışıkta (≈ gama 2,2) halka çekirdekli toplama; parlak örnekler daha ağır basar (halkalar belirginleşir). */
object LensCekirdek {
    /** Halka sayısı ve her halkadaki örnek: 6 halka, 6 + 4·i örnek (toplam 96) + merkez. */
    const val HALKA = 6
    fun adet(i: Int) = 6 + 4 * i
    fun yaricapOrani(i: Int) = (i + 0.5f) / HALKA   // 0,083 … 0,917
    /** Çekirdek: içi zayıf (0,10), kenar halkası parlak (kalınlık 0,30). */
    fun cekirdek(d: Float): Float {
        val kal = 0.30f
        val rim = exp(-((d - (1f - kal / 2f)) / (kal / 2f)).let { it * it })
        return 0.05f + rim
    }
    /** Örnek ağırlığı: çekirdek × halkanın alanı / örnek sayısı. */
    fun agirlik(i: Int): Float { val d = yaricapOrani(i); return cekirdek(d) * d / adet(i) }
    /** Parlak örneklerin ağırlığı (doğrusal aydınlık L): 1 + us·max(L−0,15, 0)^1,5. */
    fun parlak(L: Float, us: Float): Float { val x = max(0f, L - 0.15f); return 1f + us * x * sqrt(x) }
    /** yoğunluk (0…1) → parlak ağırlık katsayısı. */
    fun us(yog: Float) = 40f + 200f * yog.coerceIn(0f, 1f)

    /** Bulanıklık yarıçapı (piksel). ms: efektin başından beri; sure: netleşme süresi; guc: 0…1 (1 = kısa kenarın %3,2'si). */
    fun yaricap(ms: Long, sureMs: Long, guc: Float, kisa: Float, boy: Float = 1f): Float {
        if (ms < 0) return 0f
        val u = ms.toFloat() / sureMs.coerceAtLeast(300L)
        if (u >= 1f) return 0f
        return 0.032f * guc.coerceIn(0f, 1f) * boy.coerceIn(0.3f, 2.5f) * kisa * (1f - u)
    }

    /** İşlemci karşılığı (durağan önizleme / küçük resim). px: ARGB, w×h. r: piksel. */
    fun uygula(px: IntArray, w: Int, h: Int, r: Float, us: Float): IntArray {
        if (r < 0.6f) return px
        // doğrusal ışık
        val lin = FloatArray(w * h * 3)
        val tab = FloatArray(256) { (it / 255f).pow(2.2f) }
        for (i in 0 until w * h) { val c = px[i]; lin[3 * i] = tab[(c shr 16) and 255]; lin[3 * i + 1] = tab[(c shr 8) and 255]; lin[3 * i + 2] = tab[c and 255] }
        // ön yumuşatma (örnek aralıklarını doldurur; GL'deki ön geçişin karşılığı): σ ≈ 0,12·r kutu ×2
        val on = kutuBulanik(lin, w, h, max(1, (r * 0.07f).roundToInt()))
        val wgt = FloatArray(w * h) { val L = (on[3 * it] + on[3 * it + 1] + on[3 * it + 2]) / 3f; parlak(L, us) }
        val o = IntArray(w * h)
        val ox = ArrayList<Float>(); val oy = ArrayList<Float>(); val ow = ArrayList<Float>()
        ox += 0f; oy += 0f; ow += cekirdek(0f) * 0.02f
        for (i in 0 until HALKA) { val n = adet(i); val d = yaricapOrani(i) * r; val aw = agirlik(i); val faz = i * 0.7f
            for (j in 0 until n) { val a = faz + 2f * PI.toFloat() * j / n; ox += cos(a) * d; oy += sin(a) * d; ow += aw } }
        val n = ox.size
        val gt = FloatArray(256 * 4) { (it / 1023f).pow(1f / 2.2f) }
        for (y in 0 until h) for (x in 0 until w) {
            var sr = 0f; var sg = 0f; var sb = 0f; var sw = 0f
            for (q in 0 until n) {
                val xx = (x + ox[q]).roundToInt().coerceIn(0, w - 1); val yy = (y + oy[q]).roundToInt().coerceIn(0, h - 1)
                val k = yy * w + xx; val ww = ow[q] * wgt[k]
                sr += on[3 * k] * ww; sg += on[3 * k + 1] * ww; sb += on[3 * k + 2] * ww; sw += ww
            }
            fun g(v: Float) = (gt[(v / sw * 1023f).toInt().coerceIn(0, 1023)] * 255f).roundToInt().coerceIn(0, 255)
            o[y * w + x] = (px[y * w + x] and 0xFF000000.toInt()) or (g(sr) shl 16) or (g(sg) shl 8) or g(sb)
        }
        return o
    }

    private fun kutuBulanik(a: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        var s = a.copyOf(); val t = FloatArray(a.size); val n = 2 * r + 1
        repeat(2) {
            for (y in 0 until h) for (c in 0..2) { var acc = 0f
                for (x in -r..r) acc += s[3 * (y * w + x.coerceIn(0, w - 1)) + c]
                for (x in 0 until w) { t[3 * (y * w + x) + c] = acc / n
                    acc += s[3 * (y * w + min(w - 1, x + r + 1)) + c] - s[3 * (y * w + max(0, x - r)) + c] } }
            for (x in 0 until w) for (c in 0..2) { var acc = 0f
                for (y in -r..r) acc += t[3 * (y.coerceIn(0, h - 1) * w + x) + c]
                for (y in 0 until h) { s[3 * (y * w + x) + c] = acc / n
                    acc += t[3 * (min(h - 1, y + r + 1) * w + x) + c] - t[3 * (max(0, y - r) * w + x) + c] } }
        }
        return s
    }
}
