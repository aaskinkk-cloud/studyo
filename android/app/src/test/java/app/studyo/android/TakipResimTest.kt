package app.studyo.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

/** 5.83: takip resmi, zamanla belirme, ana nesnenin geri çekilmesi. */
class TakipResimTest {
    private val iz = listOf(TakipNokta(1000, 0.2f, 0.3f, 1f), TakipNokta(2000, 0.4f, 0.5f, 2f), TakipNokta(3000, 0.6f, 0.5f, 1f))
    private fun nesne() = Nesne(yol = "", klipId = "k", kw = 0.3f, iz = iz, izX = 0.1f, izY = -0.05f)

    @Test fun resimNoktaylaGiderVeBuyur() {
        val n = nesne(); assertTrue(n.takipli)
        val a = IzHesap.poz(n, 1500); assertEquals(0.3f + 0.15f, a.kx, 1e-4f); assertEquals(0.4f - 0.075f, a.ky, 1e-4f); assertEquals(0.45f, a.kw, 1e-4f)
        val b = IzHesap.poz(n.copy(izBuyu = false), 1500); assertEquals(0.4f, b.kx, 1e-4f); assertEquals(0.3f, b.kw, 1e-4f)
        assertEquals(0.3f, IzHesap.poz(n, 0).kx, 1e-4f); assertEquals(0.7f, IzHesap.poz(n, 9000).kx, 1e-4f)       // izin dışında ilk / son yer
    }
    @Test fun parmaklaKonanYerAynenKalir() { for (ms in listOf(1000L, 1400L, 2000L, 2700L)) { val y = IzHesap.poz(IzHesap.pozdan(nesne(), ms, 0.77f, 0.22f, 0.4f), ms); assertEquals(0.77f, y.kx, 1e-4f); assertEquals(0.22f, y.ky, 1e-4f); assertEquals(0.4f, y.kw, 1e-4f) } }
    @Test fun belirmeSoluktanBelirgineVeGeriDonmez() {
        val n = Nesne(yol = "", belir = true, belBas = 10_000, belSure = 3000, belIlk = 0f, saydam = 0.9f, sonMs = 30_000)
        assertEquals(0f, IzHesap.belirginlik(n, 0), 1e-5f); assertEquals(0f, IzHesap.belirginlik(n, 10_000), 1e-5f); assertEquals(0.45f, IzHesap.belirginlik(n, 11_500), 1e-3f); assertEquals(0.9f, IzHesap.belirginlik(n, 13_000), 1e-5f); assertEquals(0.9f, IzHesap.belirginlik(n, 29_000), 1e-5f)
        var o = -1f; for (t in 9000L..14_000L step 50) { val b = IzHesap.belirginlik(n, t); assertTrue(b >= o - 1e-6f); o = b }
        assertEquals(0.27f, IzHesap.belirginlik(n.copy(belIlk = 0.3f), 5000), 1e-4f); assertEquals(0.5f, IzHesap.belirginlik(Nesne(yol = "", saydam = 0.5f), 5000), 1e-5f)
    }
    @Test fun buyumeTitremez() {
        val g = List(120) { 1f + it / 120f }; val y = IzHesap.yumusat(g.mapIndexed { i, v -> v * (1f + 0.02f * sin(i * 2.7f)) * (if (i == 60) 1.6f else 1f) })
        for (i in 10 until 110) assertTrue("kare $i: ${y[i]} ${g[i]}", abs(y[i] - g[i]) < 0.05f); for (i in 1 until 120) assertTrue(abs(y[i] - y[i - 1]) < 0.03f)
    }

    private fun klip(a: Arkada, bas: Long = 0, son: Long = 10_000) = Klip(uri = "x", tur = "video", basMs = bas, sonMs = son, kaynakSureMs = 20_000, arkada = a)
    @Test fun anaNesneSonaDogruCekilir() {
        val k = klip(Arkada(ana = true, maske = "m")); val a = k.arkada!!
        assertEquals(0f, AnaHesap.guc(a, k, 5900), 1e-5f); assertEquals(1f, AnaHesap.guc(a, k, 9000), 1e-5f); assertEquals(0f, AnaHesap.guc(a.copy(maske = ""), k, 9000), 1e-5f); assertEquals(0f, AnaHesap.guc(a.copy(ana = false), k, 9000), 1e-5f)
    }
    @Test fun bolunenKlipteSolmaKesilmez() {
        val k = klip(Arkada(ana = true, maske = "m")); val s = AnaHesap.sabitle(k); val a = s.copy(sonMs = 7000); val b = s.copy(basMs = 7000)
        for (t in 0L..10_000L step 250) { val p = if (t < 7000) a else b; assertEquals("$t", AnaHesap.guc(k.arkada!!, k, t), AnaHesap.guc(p.arkada!!, p, t), 1e-5f) }
    }
    /** Düz renkli arka planda kırmızı kare: tam saydamda arka planın rengi gelir, etki başlamadan hiçbir piksele dokunulmaz. */
    @Test fun nesneninYeriCevresiyleDolar() {
        val w = 120; val h = 160; val ic = { i: Int -> i % w in 45..75 && i / w in 60..110 }; val px = IntArray(w * h) { if (ic(it)) 0xFFD01010.toInt() else 0xFF3060A0.toInt() }; val m = FloatArray(w * h) { if (ic(it)) 1f else 0f }
        assertTrue(AnaHesap.katman(px, m, w, h, 0f, 1f, 1f).all { it == 0 })
        fun son(o: IntArray, i: Int, c: Int): Int { val a = (o[i] ushr 24) / 255f; return (((o[i] shr c) and 255) * a + ((px[i] shr c) and 255) * (1 - a)).toInt() }
        val t = AnaHesap.katman(px, m, w, h, 1f, 1f, 0.7f)
        for (i in listOf(85 * w + 60, 70 * w + 50, 100 * w + 70)) { assertTrue("kırmızı ${son(t, i, 16)}", abs(son(t, i, 16) - 0x30) < 14); assertTrue(abs(son(t, i, 0) - 0xA0) < 14) }
        assertEquals(0, t[10 * w + 10]); assertEquals(0, t[155 * w + 110])
        val y = AnaHesap.katman(px, m, w, h, 1f, 0.5f, 0.7f); val r = son(y, 85 * w + 60, 16); assertTrue("yarı $r", r in 0x60..0xA5)
        // etkinin başında sıçrama yok
        val z = AnaHesap.katman(px, m, w, h, 0.03f, 1f, 1f); for (i in px.indices) assertTrue(abs(son(z, i, 16) - ((px[i] shr 16) and 255)) < 26)
    }
}
