package app.studyo.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 5.68: çizelgede bütün çubukların taşıma / uç kuralları. */
class UcYerTest {
    private fun v(b: Long, s: Long, a: Arkada? = null, uri: String = "u", id: String = "k") = Klip(id = id, uri = uri, kaynakSureMs = 80_000, basMs = b, sonMs = s, arkada = a)

    @Test fun tasimaSureyiKorurAlandanCikmaz() {
        assertEquals(15_000L to 20_000L, UcYer.tasi(10_000, 15_000, 5_000, 0, 30_000))
        assertEquals(25_000L to 30_000L, UcYer.tasi(10_000, 15_000, 99_000, 0, 30_000))
        assertEquals(4_000L to 9_000L, UcYer.tasi(10_000, 15_000, -99_000, 4_000, 30_000))
    }
    @Test fun alaniKaplayanCubukDaYanitVerir() {
        assertEquals(5_000L to 30_000L, UcYer.tasi(0, 30_000, 5_000, 0, 30_000))
        assertEquals(0L to 25_000L, UcYer.tasi(0, 30_000, -5_000, 0, 30_000))
        assertEquals(29_000L to 30_000L, UcYer.tasi(0, 30_000, 99_000, 0, 30_000))
    }
    @Test fun ucEnAzSureyiVeSiniriKorur() {
        assertEquals(14_700L to 15_000L, UcYer.uc(10_000, 15_000, -1, 20_000, 0, 30_000))
        assertEquals(0L to 15_000L, UcYer.uc(10_000, 15_000, -1, -5, 0, 30_000))
        assertEquals(10_000L to 30_000L, UcYer.uc(10_000, 15_000, 1, 40_000, 0, 30_000))
        assertEquals(10_000L to 12_500L, UcYer.uc(10_000, 15_000, 1, 0, 0, 30_000, 2_500))
    }
    @Test fun arkadaYaziKlibininIcindeTasinir() {
        val k = v(20_000, 50_000, Arkada(metin = "a", basMs = 25_000, sonMs = 30_000))
        assertEquals(25_000L to 30_000L, KlipEk.aralik(k, k, "arkada"))
        val (b, s) = UcYer.tasi(25_000, 30_000, 8_000, KlipEk.lo(k), KlipEk.hi(k, k))
        val y = KlipEk.yaz(k, k, "arkada", b, s).arkada!!
        assertEquals(33_000L, y.basMs); assertEquals(38_000L, y.sonMs)
        // klip uçlarına alınınca "klip boyunca" olur
        val z = KlipEk.yaz(k, k, "arkada", 20_000, 50_000).arkada!!
        assertEquals(0L, z.basMs); assertEquals(-1L, z.sonMs)
        assertEquals(20_000L to 50_000L, KlipEk.aralik(k.copy(arkada = z), k, "arkada"))
    }
    @Test fun bolunenKlibinOburYarisindaCubukYok() {
        val a = Arkada(metin = "a", basMs = 25_000, sonMs = 30_000)
        assertNull(v(40_000, 60_000, a).let { KlipEk.aralik(it, it, "arkada") })
    }
    @Test fun gecisOrtusmesindeKlipSonuKlipBoyuncaSayilir() {
        val k = v(0, 10_000, Arkada(metin = "a", basMs = 2_000, sonMs = 5_000)); val zk = k.copy(sonMs = 9_000)
        assertEquals(-1L, KlipEk.yaz(k, zk, "arkada", null, KlipEk.hi(k, zk)).arkada!!.sonMs)
    }
    @Test fun fotografBolununceYaziAyniAndaKalir() {
        val f = Klip(id = "f", tur = "foto", uri = "f", fotoSureMs = 6_000, arkada = Arkada(metin = "a", basMs = 2_000, sonMs = 5_000))
        val b = KlipEk.fotoBol(f, 3_000).copy(fotoSureMs = 3_000)
        assertEquals(0L to 2_000L, KlipEk.aralik(b, b, "arkada"))
    }
    @Test fun kesilenBasOburParcayiTekrarGostermez() {
        val l = listOf(v(0, 20_000, id = "1"), v(30_000, 50_000, id = "2"), v(5_000, 9_000, uri = "baska", id = "3"))
        assertEquals(20_000L, UcYer.klipKaynakBas(l, 1)); assertEquals(80_000L, UcYer.klipKaynakSon(l, 1))
        assertEquals(30_000L, UcYer.klipKaynakSon(l, 0)); assertEquals(0L, UcYer.klipKaynakBas(l, 2))
        assertTrue(UcYer.klipKaynakSon(l, 0) >= l[0].sonMs)
    }
    @Test fun kadrajiDoldurSonucuSoyler() {
        val yatay = v(0, 1000, id = "y").copy(gen = 7680, yuk = 4320); val dik = v(0, 1000, id = "d").copy(gen = 4320, yuk = 7680)
        assertTrue(!KadrajOran.bosluk(7680, 4320, "16:9") && KadrajOran.bosluk(4320, 7680, "16:9") && !KadrajOran.bosluk(4320, 7680, "9:16") && KadrajOran.bosluk(0, 0, "16:9"))
        assertEquals("Kadrajı doldur açık · 1 klipte kenar boşluğu kapandı", KadrajOran.sonuc(listOf(yatay, dik), "16:9", true))
        assertEquals("Kadrajı doldur açık · kliplerin hepsi zaten 16:9, görüntü değişmez", KadrajOran.sonuc(listOf(yatay), "16:9", true))
        assertEquals("Kadrajı doldur açık · klipler zaten kareyi dolduruyor", KadrajOran.sonuc(listOf(yatay, dik.copy(doldur = true)), "16:9", true))
        assertEquals("Kadrajı doldur kapalı · 1 klip tam görünüyor, kenarı boş kalır", KadrajOran.sonuc(listOf(yatay, dik.copy(doldur = true)), "16:9", false))
        assertTrue(!KadrajOran.ayni(7680, 4320, 4320, 7680) && KadrajOran.ayni(7680, 4320, 3840, 2160) && KadrajOran.ayni(7680, 4320, 0, 0) && !KadrajOran.ayni(0, 0, 4320, 7680))
    }
    // ---- 5.80: Reels başlangıcı ----
    @Test fun bosReelsYalnizKadrajVeBokehAcik() {
        val p = ReelsVarsayilan.bosProje("r")
        assertTrue(p.reels); assertEquals("9:16", p.bicim); assertEquals(setOf("kadraj", "yuz", "bokeh"), ReelsVarsayilan.projedeki(p)); assertEquals("yok", p.gecis.tur)
        val k = v(0, 5_000).copy(doldur = false)
        assertTrue("kadraj" !in ReelsVarsayilan.projedeki(p.copy(klipler = listOf(k)))); assertTrue("kadraj" in ReelsVarsayilan.projedeki(p.copy(klipler = listOf(k.copy(doldur = true)))))
    }
    @Test fun youtubeProjesiReelsSayilmaz() { assertTrue(!Proje(ad = "y").reels); assertTrue(!Proje(ad = "y", bos = true).reels); assertTrue(!Proje(ad = "y", bicim = "9:16").reels) }
}
