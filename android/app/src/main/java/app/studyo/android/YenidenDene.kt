package app.studyo.android

import java.io.IOException

/** 5.75: ağ kopmasına dayanıklı istek (Android'siz; FlickrOkuTest ile sınanır). Yalnız ağ hatasında (IOException) aynı işi bekleyerek
 *  yeniden dener; son denemede de olmazsa hatayı verir. Vazgeç (iptal) ve öbür hatalar hemen geçer. */
object YenidenDene {
    const val EN_COK = 8
    fun beklemeMs(n: Int): Long = (300L shl n.coerceIn(0, 4)).coerceAtMost(4000L)      // 0,3 · 0,6 · 1,2 · 2,4 · 4 · 4 … sn
    suspend fun <T> yap(enCok: Int = EN_COK, bekle: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) }, koptu: () -> Unit = {}, istek: suspend () -> T): T {
        for (n in 0 until enCok - 1) try { return istek() } catch (e: IOException) { koptu(); bekle(beklemeMs(n)) }
        return istek()
    }
}
