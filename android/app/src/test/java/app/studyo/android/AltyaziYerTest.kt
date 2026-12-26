package app.studyo.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 5.65: çizelgede altyazı taşıma / kısaltma / bölme kuralları. */
class AltyaziYerTest {
    private val T = 178_000L
    private fun a(id: String, b: Long, s: Long, m: String = "bir iki", k: List<Kelime> = emptyList()) = Altyazi(id, b, s, m, k)
    private fun List<Altyazi>.g(id: String) = first { it.id == id }

    @Test fun tekSatirIkiYoneTasinir() {
        val l = listOf(a("x", 39_000, 42_000))
        assertEquals(30_000L, AltyaziYer.tasi(l, "x", 30_000, T).g("x").basMs)
        assertEquals(3_000L, AltyaziYer.tasi(l, "x", 30_000, T).g("x").let { it.sonMs - it.basMs })
        assertEquals(0L, AltyaziYer.tasi(l, "x", -5_000, T).g("x").basMs)
        assertEquals(T, AltyaziYer.tasi(l, "x", 999_000, T).g("x").sonMs)
    }
    @Test fun komsuyaDayanirYaDaBosYereGecer() {
        val l = listOf(a("s", 1_000, 5_000), a("x", 8_000, 11_000))
        assertEquals(5_000L, AltyaziYer.tasi(l, "x", 4_000, T).g("x").basMs)
        val r = AltyaziYer.tasi(l + a("z", 11_000, 60_000), "x", 30_000, T)
        assertTrue(r.zipWithNext().all { (p, q) -> p.sonMs <= q.basMs })
    }
    @Test fun binmisOtomatikSatirYerindenFirlamaz() {
        val l = listOf(a("1", 0, 2_150), a("2", 2_000, 4_150), a("3", 4_000, 6_150))
        assertEquals(l, AltyaziYer.tasi(l, "2", 2_000, 6_150)); assertEquals(2_000L, AltyaziYer.tasi(l, "2", 1_200, 6_150).g("2").basMs)
    }
    @Test fun kelimelerBirlikteGider() {
        val l = listOf(a("x", 1_000, 2_000, k = listOf(Kelime(1_000, 1_500, "bir"), Kelime(1_500, 2_000, "iki"))))
        assertEquals(listOf(6_000L, 6_500L), AltyaziYer.tasi(l, "x", 6_000, T).g("x").kelimeler.map { it.basMs })
    }
    @Test fun uclar() {
        val l = listOf(a("s", 1_000, 5_000), a("x", 8_000, 11_000), a("z", 12_000, 13_000))
        assertEquals(5_000L, AltyaziYer.uc(l, "x", -1, 2_000, T).g("x").basMs); assertEquals(10_700L, AltyaziYer.uc(l, "x", -1, 50_000, T).g("x").basMs)
        assertEquals(12_000L, AltyaziYer.uc(l, "x", 1, 50_000, T).g("x").sonMs); assertEquals(8_300L, AltyaziYer.uc(l, "x", 1, 0, T).g("x").sonMs)
        assertEquals(T, AltyaziYer.uc(l, "z", 1, 999_000, T).g("z").sonMs)
    }
    @Test fun bolVeCogalt() {
        val l = listOf(a("x", 0, 4_000, "bir iki üç dört")); val r = AltyaziYer.bol(l, "x", 2_000, "y")!!
        assertEquals(listOf("bir iki", "üç dört"), r.map { it.metin }); assertEquals(listOf(0L, 2_000L), r.map { it.basMs })
        assertNull(AltyaziYer.bol(l, "x", 100, "y")); assertEquals(2, AltyaziYer.bol(listOf(a("x", 0, 4_000, "")), "x", 2_000, "y")!!.size)
        assertEquals(4_000L, AltyaziYer.cogalt(l, "x", T, "y")!!.g("y").basMs); assertNull(AltyaziYer.cogalt(l, "x", 5_000, "y"))
    }
}
