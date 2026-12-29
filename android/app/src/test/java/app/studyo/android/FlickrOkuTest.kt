package app.studyo.android

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 5.73: Flickr albüm sayfası okuyucu. */
class FlickrOkuTest {
    private val A = "72157606842772578"
    private fun no(i: Int) = (2545510000L + i).toString()
    private fun link(i: Int) = """<img src="//live.staticflickr.com/3004/${no(i)}_9caa5c3fcb_z.jpg"><a href="/photos/kabatas/${no(i)}/in/album-$A">x</a><a href="/photos/kabatas/${no(i)}/in/album-$A">x</a>"""
    private val baslik = """<img src="//farm1.staticflickr.com/33/buddyicons/25991541@N07.jpg"><span>38 photos</span>"""

    @Test fun baglanti() {
        assertEquals("kabatas" to A, FlickrOku.album("https://www.flickr.com/photos/kabatas/sets/$A")); assertEquals("a@N07" to A, FlickrOku.album("https://flickr.com/photos/a@N07/albums/$A/with/5"))
        assertEquals(null, FlickrOku.album("https://www.flickr.com/photos/kabatas/2545518671/"))
    }
    @Test fun ilkSayfadaYazilmayanlarDaSirasiylaGelir() = runBlocking {
        val istek = ArrayList<String>()
        val s = FlickrOku.listele("kabatas", A) { a -> istek += a.substringAfter(A)
            baslik + (1..(if ("/with/" in a) 38 else 24)).joinToString("") { link(it) } }!!
        assertEquals((1..38).map { no(it) }, s.sira); assertEquals(38, s.toplam); assertEquals(listOf("/", "/with/${no(24)}"), istek)
    }
    @Test fun eksikOldugunuBilir() = runBlocking {
        val s = FlickrOku.listele("kabatas", A) { a -> if ("/with/" in a) null else baslik + (1..24).joinToString("") { link(it) } }!!
        assertEquals(24, s.sira.size); assertEquals(38, s.toplam)
    }
    @Test fun cokSayfaliAlbum() = runBlocking {
        val s = FlickrOku.listele("k", A) { a -> "<span>150 photos</span>" + (if (a.endsWith("page2")) 101..124 else if (a.endsWith(no(124)) || a.endsWith(no(150))) 101..150 else if ("/with/" in a) 1..100 else 1..24).joinToString("") { link(it) } }!!
        assertEquals((1..150).map { no(it) }, s.sira)
    }
    @Test fun kopanBaglantiYenidenDenenir() = runBlocking {
        val bekle = ArrayList<Long>(); var n = 0; var koptu = 0
        val r = YenidenDene.yap(bekle = { bekle += it }, koptu = { koptu++ }) { if (++n < 4) throw java.net.SocketException("Connection reset"); "b" }
        assertEquals("b", r); assertEquals(3, koptu); assertEquals(listOf(50L, 200L, 500L), bekle)
        n = 0; val h = runCatching { YenidenDene.yap(bekle = { }) { n++; throw java.net.SocketException("x") } }
        assertTrue(h.exceptionOrNull() is java.io.IOException); assertEquals(YenidenDene.EN_COK, n)
        n = 0; val i = runCatching { YenidenDene.yap(bekle = { }) { n++; throw java.util.concurrent.CancellationException() } }
        assertTrue(i.isFailure); assertEquals(1, n)
    }
    @Test fun kosutIndirmedeSiraKorunur() = runBlocking {
        val ayni = java.util.concurrent.atomic.AtomicInteger(); var enCok = 0
        val r = YenidenDene.kosut((1..20).toList(), 6) { _, a -> enCok = maxOf(enCok, ayni.incrementAndGet()); kotlinx.coroutines.delay((21L - a) * 3); ayni.decrementAndGet(); a }
        assertEquals((1..20).toList(), r); assertEquals(6, enCok)
    }
    @Test fun enBuyukBoyutOnce() {
        val g = FlickrOku.gorseller(FlickrOku.duz(link(1) + """"\/\/live.staticflickr.com\/3004\/${no(1)}_aaaa1111_k.jpg""""))[no(1)]!!
        val a = FlickrOku.adaylar(g); assertEquals(listOf("k", "b", "c", "z", ""), a.map { it.ek })
        assertEquals("https://live.staticflickr.com/3004/${no(1)}_9caa5c3fcb_b.jpg", a[1].adres); assertEquals("https://live.staticflickr.com/3004/${no(1)}_9caa5c3fcb.jpg", a[4].adres)
        assertTrue(FlickrOku.buyukMu("o") && !FlickrOku.buyukMu("b"))
    }
}
