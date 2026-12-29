package app.studyo.android

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.IOException

/** 5.75: ağ kopmasına dayanıklı istek (Android'siz; YenidenDeneTest ile sınanır). Yalnız ağ hatasında (IOException) aynı işi bekleyerek
 *  yeniden dener; son denemede de olmazsa hatayı verir. Vazgeç (iptal) ve öbür hatalar hemen geçer. */
object YenidenDene {
    const val EN_COK = 8
    fun beklemeMs(n: Int): Long = longArrayOf(50, 200, 500, 1000, 2000).let { it[n.coerceIn(0, it.size - 1)] }   // 5.76: kopan istek hemen yinelenir, sonra aralar açılır
    suspend fun <T> yap(enCok: Int = EN_COK, bekle: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) }, koptu: () -> Unit = {}, istek: suspend () -> T): T {
        for (n in 0 until enCok - 1) try { return istek() } catch (e: IOException) { koptu(); bekle(beklemeMs(n)) }
        return istek()
    }
    /** 5.76: işleri aynı anda en çok n tane yürütür; sonuçlar listenin sırasıyla döner. */
    suspend fun <A, B> kosut(l: List<A>, n: Int, yap: suspend (Int, A) -> B): List<B> = coroutineScope {
        val izin = Semaphore(n)
        l.mapIndexed { i, a -> async { izin.withPermit { yap(i, a) } } }.awaitAll()
    }
}
