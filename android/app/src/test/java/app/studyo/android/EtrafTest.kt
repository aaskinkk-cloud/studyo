package app.studyo.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

/** 5.79: başın etrafındaki yazının yeri — bütün oranlarda başa ve kare kenarına değmez. */
class EtrafTest {
    /** Baş (elips) + boyun + omuz. cx, ust: 0…1; boy: baş boyu (kare yüksekliğinin oranı). */
    private fun kisi(w: Int, h: Int, cx: Float, ust: Float, boy: Float, omuz: Boolean = true) = ByteArray(w * h) { i ->
        val x = i % w - cx * w; val y = i / w - ust * h; val ry = boy * h / 2f; val rx = ry * 0.74f; val v = (y - ry) / ry
        val bas = abs(v) <= 1f && abs(x) <= rx * sqrt(1f - v * v); val boyun = y > ry && y < ry * 2.5f && abs(x) < rx * 0.5f
        val om = omuz && y >= ry * 2.4f && abs(x) < rx * 2.4f
        if (bas || (omuz && boyun) || om) 255.toByte() else 0 }
    private val oranlar = listOf(576 to 1024, 576 to 576, 1024 to 576)

    @Test fun basBoyundanAyrilir() {
        val b = EtrafHesap.bas(EtrafHesap.kare(0, kisi(576, 1024, 0.5f, 0.2f, 0.3f), 576, 1024), 576, 1024, true)!!
        assertEquals(0.5f, b.cx, 0.01f); assertEquals(0.2f, b.ust, 0.02f); assertTrue("boy ${b.boy}", b.boy in 0.24f..0.36f)
    }
    @Test fun yaziBasaVeKenaraDegmez() {
        for ((w, h) in oranlar) for (cx in listOf(0.4f, 0.5f, 0.6f)) {
            val k = EtrafHesap.kare(0, kisi(w, h, cx, 0.18f, 0.32f), w, h); val iz = EtrafHesap.Iz.kur(listOf(k), w, h, true)!!; val a = iz.an(0); val ko = iz.kontur(0, 0); val kisa = minOf(w, h).toFloat()
            val s = EtrafHesap.Sinir(-(a.cx * w - 10), w - 10 - a.cx * w, -(a.ust * h - 10), h - 10 - a.ust * h)
            for (yan in listOf(-1, 1)) {
                val d = ko[if (yan < 0) 0 else 1]
                fun uz(y0: Float, y1: Float): Float { var m = 0f; for (j in floor(y0 / h * 128).toInt()..ceil(y1 / h * 128).toInt()) if (j in d.indices && !d[j].isNaN()) m = max(m, d[j] * w); return m }
                val l = listOf(1.4f, 1f, 2.6f, 1.9f).map { EtrafHesap.Murekkep(0f, it, 1f, 0.84f) }
                val r = EtrafHesap.yan(l, yan, ::uz, s, a.boy * h, 12f, kisa * 0.17f, kisa * 0.03f)
                assertTrue("$w x $h cx=$cx yan=$yan sığmadı", r.sigdi)
                for ((i, m) in l.withIndex()) { val ic = if (yan < 0) -(r.x[i] + m.sag * r.fs) else r.x[i]; val dis = if (yan < 0) -r.x[i] else r.x[i] + m.sag * r.fs
                    assertTrue("başa değiyor", ic >= uz(r.y[i] - 0.5f * r.fs, r.y[i]) + 11f); assertTrue("kenardan taşıyor", dis <= (if (yan < 0) -s.sol else s.sag) + 0.5f) }
            }
        }
    }
    @Test fun yerYoksaYaziKareIcindeKalir() {
        val s = EtrafHesap.Sinir(-100f, 100f, -50f, 900f); val r = EtrafHesap.yan(listOf(EtrafHesap.Murekkep(0f, 3f)), -1, { _, _ -> 95f }, s, 500f, 10f, 80f, 30f)
        assertTrue(!r.sigdi); assertTrue(r.x[0] >= -100.5f)
    }
    @Test fun tacBasinUstundeKalir() {
        val s = EtrafHesap.Sinir(-280f, 280f, -200f, 800f); val t = EtrafHesap.tac(listOf(12f), { _, _ -> 100f }, { _, _ -> 100f }, s, 300f, 14f, 60f, 20f)
        assertTrue(t.sigdi); assertTrue(t.r[0] > 150f); assertTrue(t.r[0] + t.fs * 0.85f <= t.cy + 200.5f)
    }
    @Test fun yaziBaslaBirlikteGiderGerideKalmaz() {
        val l = (0..60).map { EtrafHesap.kare(it * 50L, kisi(288, 512, 0.3f + it * 0.005f, 0.2f, 0.3f), 288, 512) }; val iz = EtrafHesap.Iz.kur(l, 288, 512, true)!!
        for (t in listOf(500L, 1500L, 2500L)) assertEquals(0.3f + t / 50f * 0.005f, iz.an(t).cx, 0.008f)
        assertEquals(iz.an(500).en, iz.an(2500).en, 0.02f)
    }
    @Test fun satirBolme() {
        assertEquals(listOf("bana", "bir", "önyargı", "verin"), EtrafHesap.satirlar("bana bir önyargı verin", "fisilti", "sol"))
        assertEquals(listOf("bir bardak", "çay"), EtrafHesap.satirlar("bir bardak\n\n çay ", "alinti", "sag"))
        assertEquals(7, EtrafHesap.satirlar("a b c d e f g h i j", "fisilti", "sol").size)
        assertEquals("Gelin tanış olalım,", EtrafHesap.satirlar("Gelin tanış olalım, işi kolay kılalım", "alinti", "sol").let { l -> if (l.size == 2) l[0] else l.take(l.indexOfFirst { it.endsWith(",") } + 1).joinToString(" ") })
        assertEquals(1, EtrafHesap.satirlar("kolayı estetik yapmak", "kalin", "tac").size); assertTrue(EtrafHesap.satirlar("", "kalin", "sol").isEmpty())
    }
    @Test fun cizelgedeHerYaziAyriTasinir() {
        val a = EtrafYazi(id = "a", metin = "bir"); val b = EtrafYazi(id = "b", metin = "iki", basMs = 2_000, sonMs = 4_000)
        val k = Klip(id = "k", uri = "u", kaynakSureMs = 80_000, basMs = 0, sonMs = 10_000, arkada = Arkada(etraf = listOf(a, b)))
        assertNull(KlipEk.aralik(k, k, "arkada")); assertEquals(0L to 10_000L, KlipEk.aralik(k, k, "etraf:a")); assertEquals(2_000L to 4_000L, KlipEk.aralik(k, k, "etraf:b"))
        val y = KlipEk.yaz(k, k, "etraf:b", 5_000, 7_000).arkada!!.etraf
        assertEquals(5_000L, y[1].basMs); assertEquals(7_000L, y[1].sonMs); assertEquals(a, y[0])
        assertNull(KlipEk.aralik(k, k, "etraf:yok"))
    }
}
