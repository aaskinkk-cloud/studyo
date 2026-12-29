package app.studyo.android

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 5.75–5.76: kopan isteği yineleme ve sırayı koruyan koşut indirme (Google Fotoğraflar albümü). */
class YenidenDeneTest {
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
}
