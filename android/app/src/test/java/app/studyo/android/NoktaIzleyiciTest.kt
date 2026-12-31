package app.studyo.android

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** 5.82: takip noktası dokunulan yüzeyde kalır (arka plana kaçmaz). Kareler hesapla üretilir; doğru yer kesin bilinir. */
class NoktaIzleyiciTest {
    private val W = 270; private val H = 480; private val N = 90
    private fun kar(i: Int, j: Int, t: Int): Float { var h = i * 374761393 + j * 668265263 + t * 974711; h = (h xor (h ushr 13)) * 1274126177; return ((h xor (h ushr 16)) and 255) / 255f }
    private fun desen(x: Float, y: Float, t: Int): Float { val i = floor(x).toInt(); val j = floor(y).toInt(); val a = x - i; val b = y - j; val p = a * a * (3 - 2 * a); val q = b * b * (3 - 2 * b)
        return (kar(i, j, t) * (1 - p) + kar(i + 1, j, t) * p) * (1 - q) + (kar(i, j + 1, t) * (1 - p) + kar(i + 1, j + 1, t) * p) * q }
    /** Nesnenin (yarıçap 60) t anındaki ortası, ölçeği ve açısı. */
    private class An(val cx: Float, val cy: Float, val s: Float, val a: Float) { fun yer(x: Float, y: Float): FloatArray { val c = cos(a) * s; val d = sin(a) * s; return floatArrayOf(cx + c * x - d * y, cy + d * x + c * y) } }
    private fun an(t: Int) = An(130f + 45f * sin(t * 0.07f), 230f + 60f * sin(t * 0.05f), 1f + 0.35f * sin(t * 0.035f), 0.15f * sin(t * 0.06f))
    private fun arkaX(t: Int) = 25f * sin(t * 0.045f + 1f); private fun arkaY(t: Int) = 14f * cos(t * 0.04f)
    /** Nesne düz ve soluk desenli (parmak gibi), arka plan güçlü desenli (dallar gibi). ortu: önünden geçen şerit. */
    /** cik: nesne 45. kareden sonra sağdan çıkar; 80'den sonra döner (don = false: hiç dönmez). */
    private fun anC(t: Int, don: Boolean): An { val n = an(t); val f = when { t < 45 -> 0f; t < 57 -> (t - 45) / 12f; t < 80 || !don -> 1f; t < 92 -> 1f - (t - 80) / 12f; else -> 0f }; return An(n.cx + 330f * f, n.cy, n.s, n.a) }
    private fun kare(t: Int, izgara: Boolean = false, ortu: Boolean = false, cik: Boolean = false, don: Boolean = true): NoktaIzleyici.Kare {
        val y = FloatArray(W * H); val u = FloatArray(W * H); val v = FloatArray(W * H); val n = if (cik) anC(t, don) else an(t); val c = cos(n.a) / n.s; val d = sin(n.a) / n.s
        for (j in 0 until H) for (i in 0 until W) { val q = j * W + i; val bx = i - n.cx; val by = j - n.cy; val px = c * bx + d * by; val py = -d * bx + c * by; val r = sqrt(px * px + py * py)
            val k = ((61f - r) * n.s).coerceIn(0f, 1f); val ax = (i - arkaX(t)) / 9f; val ay = (j - arkaY(t)) / 9f; val ark = 30f + 200f * desen(ax, ay, 1)
            val on = if (izgara) (if (sin(px * 0.45f) > 0f) 60f else 130f) + 80f * desen(px / 16f, py / 16f, 3) else 105f + 45f * desen(px / 11f, py / 11f, 2) + 12f * desen(px / 4f, py / 4f, 4)
            y[q] = ark * (1 - k) + on * k; u[q] = 140f * (1 - k) + 105f * k; v[q] = 118f * (1 - k) + 160f * k
            if (ortu && i in (t - 40) * 14 until (t - 40) * 14 + 45) { y[q] = 40f + 120f * desen((i - (t - 40) * 14) / 6f, j / 6f, 5); u[q] = 128f; v[q] = 128f } }
        return NoktaIzleyici.Kare(W, H, y, u, v)
    }
    private fun izle(x: Float, y: Float, izgara: Boolean = false, ortu: Boolean = false): NoktaIzleyici { val z = NoktaIzleyici(); z.basla(kare(0, izgara), x, y); for (t in 1 until N) z.ilerle(kare(t, izgara, ortu)); return z }
    private fun sapma(z: NoktaIzleyici, t: Int, d: FloatArray): Float { val e = z.yol[t]; return sqrt((e[0] - d[0]) * (e[0] - d[0]) + (e[1] - d[1]) * (e[1] - d[1])) }

    @Test fun nokta_duz_nesnede_kalir() { for ((x, y) in listOf(0f to 0f, 35f to -30f)) { val b = an(0).yer(x, y); val z = izle(b[0], b[1]); for (t in 0 until N) { val s = sapma(z, t, an(t).yer(x, y)); assertTrue("($x,$y) kare $t: $s px", s < 3f) } } }
    @Test fun arka_plana_dokunulunca_orada_kalir() { val x = 230f; val y = 60f; val z = izle(x, y); for (t in 0 until N) { val s = sapma(z, t, floatArrayOf(x + arkaX(t) - arkaX(0), y + arkaY(t) - arkaY(0))); assertTrue("kare $t: $s px", s < 3f) } }
    @Test fun tekrarli_izgarada_komsu_cubuga_atlamaz() { val b = an(0).yer(5f, 8f); val z = izle(b[0], b[1], izgara = true); for (t in 0 until N) { val s = sapma(z, t, an(t).yer(5f, 8f)); assertTrue("kare $t: $s px", s < 3f) } }
    @Test fun onunden_bir_sey_gecince_yerine_doner() { val b = an(0).yer(0f, 0f); val z = izle(b[0], b[1], ortu = true); for (t in 75 until N) { val s = sapma(z, t, an(t).yer(0f, 0f)); assertTrue("kare $t: $s px", s < 5f) } }
    /** 5.84: ekrandan çıkınca izleme bırakılır, geri gelince aynı nokta kendiliğinden bulunur. */
    @Test fun ekrandan_cikip_donunce_yeniden_bulunur() { val b = an(0).yer(0f, 0f); val z = NoktaIzleyici(); z.basla(kare(0), b[0], b[1]); for (t in 1 until 130) z.ilerle(kare(t, cik = true))
        fun gor(t: Int) = z.saglamlar[t] && z.yol[t][0] < W && z.yol[t][1] < H
        for (t in 60 until 80) assertTrue("kare $t: nesne yokken görünüyor", !gor(t)); for (t in 100 until 130) { val s = sapma(z, t, anC(t, true).yer(0f, 0f)); assertTrue("kare $t: ${gor(t)} $s px", gor(t) && s < 6f) } }
    @Test fun donmeyen_nesne_baska_yere_yapismaz() { val b = an(0).yer(0f, 0f); val z = NoktaIzleyici(); z.basla(kare(0), b[0], b[1]); for (t in 1 until 130) z.ilerle(kare(t, cik = true, don = false))
        val y = (65 until 130).filter { z.saglamlar[it] && z.yol[it][0] < W && z.yol[it][1] < H }; assertTrue("yanlış görünen: $y", y.isEmpty()) }
}
