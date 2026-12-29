package app.studyo.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 5.74: seslendirme satırları ve kapat/aç. */
class SesSatirTest {
    private fun s(id: String, bas: Long, sure: Long, ses: Float = 1f, no: Int = 0, oku: Boolean = false) =
        SesKaydi(id = id, yol = "/x/ses/" + (if (oku) "okuyucu_$id.wav" else "$id.m4a"), basMs = bas, sureMs = sure, ses = ses, no = no)

    @Test fun eskiKayitlarNumaraAlirAdDegismez() {
        val l = SesSatir.numarala(listOf(s("b", 5000, 1000), s("a", 0, 1000), s("o", 100, 900, oku = true)))
        assertEquals(listOf("Sesim 2", "Sesim 1", "Okuyucu 1"), l.map { SesSatir.ad(it) })
        val tasinmis = l.map { if (it.id == "a") it.copy(basMs = 9000) else it }.sortedBy { it.basMs }
        assertEquals(listOf("a", "b", "o"), SesSatir.satirlar(tasinmis).map { it.id })
        assertEquals(3, SesSatir.yeniNo(l, false)); assertEquals(2, SesSatir.yeniNo(l, true))
    }
    @Test fun kapatAcDuzeyiKorur() {
        val k = s("a", 0, 1000, ses = 1.37f).acKapa(); assertEquals(0f, k.ses, 0f); assertFalse(SesSatir.acik(k))
        assertEquals(1.37f, k.acKapa().ses, 0f); assertEquals(1f, s("b", 0, 1, ses = 0f).acKapa().ses, 0f)
    }
    @Test fun kapaliKayitAcikOlaniSusturmaz() {
        val l = listOf(s("a", 0, 10_000, ses = 0f), s("b", 0, 9000), s("c", 2000, 5000, ses = 0f))
        assertEquals(listOf(listOf("b")), SesSatir.seritler(l, 60_000).map { x -> x.map { it.id } })
        assertTrue(SesSatir.seritler(l.map { it.copy(ses = 0f) }, 60_000).isEmpty())
    }
    @Test fun binenlerAyriSeritte() {
        val l = listOf(s("a", 0, 3000), s("b", 1000, 3000), s("c", 3000, 1000), s("d", 70_000, 1000))
        assertEquals(listOf(listOf("a", "c"), listOf("b")), SesSatir.seritler(l, 60_000).map { x -> x.map { it.id } })
    }
    @Test fun menuyeDokunmaCubukCekmeSayilmaz() {
        assertTrue(AltCubuk.kazaMi(5f, 60f, 3f)); assertTrue(AltCubuk.kazaMi(300f, 120f, 3f)); assertFalse(AltCubuk.kazaMi(20f, 260f, 3f))
    }
}
