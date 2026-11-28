package app.studyo.android

import androidx.media3.effect.BitmapOverlay
import java.util.concurrent.ConcurrentHashMap

/** 4.65: dışa aktarmada her bindirme türünün (yüz turu, silüet, nesne, giriş…) toplam çizim + GPU'ya yükleme süresi.
 *  Bütün bindirmeler [OlcBindirme]'den türer; süre Media3'ün her karede çağırdığı getTextureId içinde ölçülür. */
object BindirmeOlc {
    private class Sayac { @Volatile var adet = 0; @Volatile var cagri = 0L; @Volatile var ns = 0L }
    private val m = ConcurrentHashMap<String, Sayac>()
    @Volatile var acik = false
    fun sifirla() { m.clear(); acik = true }
    fun kapat() { acik = false }
    fun olustu(ad: String) { if (acik) m.getOrPut(ad) { Sayac() }.let { synchronized(it) { it.adet++ } } }
    fun ekle(ad: String, ns: Long) { if (acik) m.getOrPut(ad) { Sayac() }.let { synchronized(it) { it.cagri++; it.ns += ns } } }
    fun toplamMs(): Long = m.values.sumOf { it.ns } / 1_000_000
    /** En pahalıdan ucuza: "NesneBindirme ×6: 412 sn (35000 kare)" */
    fun metin(): String = if (m.isEmpty()) "bindirme yok" else m.entries.sortedByDescending { it.value.ns }.joinToString(" · ") { (ad, s) ->
        "$ad ×${s.adet}: ${s.ns / 1_000_000_000} sn (${s.cagri} kare)" }
}

abstract class OlcBindirme : BitmapOverlay() {
    private val olcAd: String = javaClass.simpleName
    init { BindirmeOlc.olustu(olcAd) }
    override fun getTextureId(presentationTimeUs: Long): Int {
        val t0 = System.nanoTime()
        try { return super.getTextureId(presentationTimeUs) } finally { BindirmeOlc.ekle(olcAd, System.nanoTime() - t0) }
    }
}
