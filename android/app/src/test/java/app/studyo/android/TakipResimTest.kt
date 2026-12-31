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

    // ---- 5.84 ----
    private fun gz(vararg gizli: IntRange) = List(101) { i -> TakipNokta(i * 40L, 0.5f, 0.5f, 1f, gizli.none { i in it }) }
    @Test fun nesneYokkenGizliGecisYumusak() {
        val l = gz(40..60); for (t in 1600L..2400L step 10) assertEquals("$t", 0f, IzHesap.gorunurluk(l, t), 1e-6f)
        assertEquals(1f, IzHesap.gorunurluk(l, 1300), 1e-6f); assertEquals(1f, IzHesap.gorunurluk(l, 2700), 1e-6f); assertEquals(1f, IzHesap.gorunurluk(l, 0), 1e-6f); assertEquals(1f, IzHesap.gorunurluk(l, 9000), 1e-6f)
        for (t in 0L until 4000L step 5) assertTrue("$t", abs(IzHesap.gorunurluk(l, t + 5) - IzHesap.gorunurluk(l, t)) < 0.06f)
        val y = gz(100..100); assertEquals(0f, IzHesap.gorunurluk(y, 4000), 1e-6f); assertEquals(0f, IzHesap.gorunurluk(y, 99_000), 1e-6f); assertEquals(4000L, IzHesap.izSon(y)); assertEquals(Long.MAX_VALUE, IzHesap.izSon(l))
        assertEquals(1f, IzHesap.gorunurluk(iz, 99_000), 1e-6f)      // eski izler değişmez
    }
    @Test fun gorunenKareler() {
        val ms = List(200) { it * 33L }; fun g(kayip: IntRange, dis: IntRange = -1..-1) = IzHesap.gorunenler(ms, ms.indices.map { it !in kayip }, ms.indices.map { it in dis })
        assertTrue(g(50..60).all { it })                                      // önünden kısa süre bir şey geçti
        val u = g(50..90); assertTrue((50..90).none { u[it] } && u[49] && u[91])
        val d = g(-1..-1, 50..58); assertTrue((50..58).none { d[it] })             // kareden çıktı: kısa da olsa gizli
        val y = IzHesap.gorunenler(ms, ms.indices.map { it < 50 || it > 150 || it in 80..83 }, ms.indices.map { false }); assertTrue((50..150).none { y[it] })      // arada tek tük yanlış bulma
        assertTrue(g(195..199).all { it }); assertTrue((150..199).none { g(150..199)[it] })
    }
    @Test fun seritUclariVeNoktalari() {
        val n = Nesne(yol = "", basMs = 2000, sonMs = 8000); val s = SeritHesap.nesneden(n); assertEquals(SeritAn(2000, 8000, 2000, 8000), s); assertEquals(n, SeritHesap.nesneye(n, s))
        val a = SeritHesap.nesneye(n, SeritHesap.tut(s, 2, 3500, 0, 10_000)); assertTrue(a.belir); assertEquals(2000L, a.belBas); assertEquals(1500L, a.belSure); assertEquals(0f, IzHesap.belirginlik(a, 2000), 1e-5f); assertEquals(1f, IzHesap.belirginlik(a, 3500), 1e-5f)
        val b = SeritHesap.nesneye(a, SeritHesap.tut(SeritHesap.nesneden(a), 3, 7000, 0, 10_000)); assertEquals(1000L, b.solSure); assertEquals(0.5f, IzHesap.belirginlik(b, 7500), 1e-4f); assertEquals(0f, IzHesap.belirginlik(b, 8000), 1e-5f)
        val c = SeritHesap.nesneye(b, SeritHesap.tut(SeritHesap.nesneden(b), 0, 4000, 0, 10_000)); assertEquals(4000L, c.basMs); assertEquals(4000L, c.belBas); assertEquals(1500L, c.belSure); assertEquals(8000L, c.sonMs)
        val d = SeritHesap.nesneye(c, SeritHesap.tut(SeritHesap.nesneden(c), 1, 99_000, 0, 10_000)); assertEquals(10_000L, d.sonMs); assertEquals(1000L, d.solSure)
        assertEquals(4000L, SeritHesap.nesneden(SeritHesap.nesneye(d, SeritHesap.tut(SeritHesap.nesneden(d), 2, 4050, 0, 10_000))).bel)      // başa yapışır: belirme kapanır
        for (k in 0..3) for (h in longArrayOf(-5000, 0, 4000, 9990, 50_000)) { val y = SeritHesap.tut(SeritHesap.nesneden(d), k, h, 0, 10_000); assertTrue("$k $h $y", y.bas in 0..y.bel && y.bel <= y.sol && y.sol <= y.son && y.son <= 10_000 && y.son - y.bas >= 300) }
        // 10. saniyede belirmeye başlayan eski resim: ucu oynatmak o anı bozmaz
        val e = Nesne(yol = "", basMs = 0, sonMs = 20_000, belir = true, belBas = 10_000, belSure = 3000); assertEquals(10_000L, SeritHesap.nesneye(e, SeritHesap.tut(SeritHesap.nesneden(e), 0, 5000, 0, 20_000)).belBas)
    }
    @Test fun takipYazisiBelirginligi() {
        val t = Takip(basMs = 1000, noktalar = iz); for (ms in 1000L..3000L step 100) assertEquals(1f, IzHesap.yazi(t, 3000, ms), 1e-6f)      // eski yazılar aynı
        val s = SeritHesap.yaziya(t, 3000, SeritAn(1000, 3000, 1400, 2500)).copy(saydam = 0.6f); assertEquals(400L, s.belSure); assertEquals(500L, s.solSure); assertEquals(-1L, s.sonMs)
        assertEquals(0f, IzHesap.yazi(s, 3000, 1000), 1e-5f); assertEquals(0.6f, IzHesap.yazi(s, 3000, 2000), 1e-5f); assertEquals(0.3f, IzHesap.yazi(s, 3000, 2750), 1e-4f)
    }
}
