package app.studyo.android

import kotlin.math.max
import kotlin.math.min

/**
 * 4.75: KADRAJ YOLU — dikey videoda (ya da fotoğrafta) kadraj dışında kalan yerleri göstermek için kamera, kullanıcının dokunduğu
 * noktalar arasında yumuşak kayar. Her nokta dokunulan ana bağlıdır: kamera o anda o noktadadır.
 *  - Görüntü kareyi DOLDURUR (sığdır seçili olsa da); kamera yalnız kayar, yakınlaşmaz → kenarda siyah bant olmaz.
 *  - Geçiş beşinci dereceden eğriyle (başta ve sonda hız VE ivme sıfır): birden başlamaz, birden durmaz; göz yorulmaz.
 *  - "akici": iki noktanın arasındaki sürenin tamamında yavaşça kayar · yavas/orta/hizli: noktaya varmadan şu kadar saniye önce kalkar.
 *  - İlk noktadan önce ilk noktada, sondan sonra son noktada durur.
 * Önizleme, akıcı önizleme ve dışa aktarma Yuz.an() üzerinden AYNI hesabı kullanır.
 */
object KadrajYolu {
    val GECIS = linkedMapOf("akici" to 0f, "yavas" to 2.2f, "orta" to 1.4f, "hizli" to 0.85f)
    val GECIS_AD = mapOf("akici" to "Akıcı", "yavas" to "Yavaş", "orta" to "Orta", "hizli" to "Hızlı")

    private fun yumusak(q: Float): Float { val t = q.coerceIn(0f, 1f); return t * t * t * (t * (t * 6f - 15f) + 10f) }

    /** t: klibin başından saniye → kadrajın ortalanacağı yer (görüntüde 0…1). */
    fun konum(k: Klip, t: Float): Pair<Float, Float> {
        val n = k.yol.sortedBy { it.ms }
        if (n.isEmpty()) return 0.5f to 0.5f
        val ms = t * 1000f
        if (n.size == 1 || ms <= n.first().ms) return n.first().x to n.first().y
        if (ms >= n.last().ms) return n.last().x to n.last().y
        var j = 1; while (j < n.lastIndex && n[j].ms < ms) j++
        val a = n[j - 1]; val b = n[j]
        val ara = (b.ms - a.ms) / 1000f
        if (ara <= 0.001f) return b.x to b.y
        val g = GECIS[k.yolGecis] ?: 0f
        val sure = if (g <= 0f) ara else min(ara, g)
        val e = yumusak((t - (b.ms / 1000f - sure)) / sure)
        return (a.x + (b.x - a.x) * e) to (a.y + (b.y - a.y) * e)
    }

    /** Kareyi dolduran ölçekte görünen pencere (görüntüye oran: genişlik, yükseklik). */
    fun pencere(k: Klip, W: Int, H: Int): Pair<Float, Float> {
        val g = (if (k.gen > 0) k.gen else W).toFloat(); val h = (if (k.yuk > 0) k.yuk else H).toFloat()
        val sc = max(W / g, H / h)
        return (W / (g * sc)).coerceAtMost(1f) to (H / (h * sc)).coerceAtMost(1f)
    }

    /** Hazır yön: iki nokta (klibin başında bir uçta, sonunda öbür uçta). yon: yukari (aşağıdan yukarı) · asagi · sag (soldan sağa) · sol. */
    fun hazir(yon: String, sureMs: Long): List<YolNoktasi> {
        val s = sureMs.coerceAtLeast(500)
        return when (yon) {
            "yukari" -> listOf(YolNoktasi(0, 0.5f, 1f), YolNoktasi(s, 0.5f, 0f))
            "asagi" -> listOf(YolNoktasi(0, 0.5f, 0f), YolNoktasi(s, 0.5f, 1f))
            "sag" -> listOf(YolNoktasi(0, 0f, 0.5f), YolNoktasi(s, 1f, 0.5f))
            else -> listOf(YolNoktasi(0, 1f, 0.5f), YolNoktasi(s, 0f, 0.5f))
        }
    }
}
