package app.studyo.android

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.media3.common.OverlaySettings
import androidx.media3.effect.StaticOverlaySettings
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 5.03: Efekt › Efekt › "Parlak silüet" (yalnız fotoğraf) — Google Fotoğraflar'daki çıkartma ışığı: ana kişinin dışı grileşip kararır,
 *  hattı parlar, hat boyunca ışık dolaşır. Çizim TurVurgu.parlakCiz (yüz turundaki "Parlak silüet" ile aynı). Önizleme (Paneller) ve
 *  dışa aktarma / akıcı önizleme (ParlakBindirme) aynı hesapları kullanır. */
object ParlakSiluet {
    /** Görünürlük: klip başında 0,4 sn'de belirir, sonda 0,3 sn'de söner. sn: klip içi saniye, D: klip süresi (sn). */
    fun alfa(sn: Float, D: Float): Float = min(((sn - 0.05f) / 0.4f).coerceIn(0f, 1f), ((D - sn) / 0.3f).coerceIn(0f, 1f))

    /** Hat noktaları çıkış pikselinde (klibin o anki yerleşimiyle: yakınlaşma / kaydırma). */
    fun noktalar(k: Klip, W: Int, H: Int, a: Yuz.An): FloatArray? {
        val h = k.parlakHat; if (h.size < 32) return null
        val geo = Yuz.ekranGeo(k, W, H, a); val fw = geo[0]; val fh = geo[1]
        val p = FloatArray(h.size)
        var i = 0
        while (i + 1 < h.size) { p[i] = geo[2] + (h[i] - 0.5f) * fw; p[i + 1] = geo[3] + (h[i + 1] - 0.5f) * fh; i += 2 }
        return if (p.all { it.isFinite() }) p else null
    }
}

/** Dışa aktarma / akıcı önizleme: tam kare bindirme (≤960 px'te çizilir, ölçeklenir); iki bitmap nöbetleşe (Media3 aynı nesneyi yeniden yüklemez). */
class ParlakBindirme(private val k: Klip, private val W: Int, private val H: Int, klipBasMs: Long, private val ofsMs: Long, private val tamMs: Long, private val i: Int) : OlcBindirme() {
    private val saat = Saat(klipBasMs)
    private val bos = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private val kisa = min(W, H).toFloat()
    private val o = min(1f, 960f / max(W, H))
    private val nobet = arrayOfNulls<Bitmap>(2); private var sira = 0
    private var sonUs = Long.MIN_VALUE; private var bmp: Bitmap = bos; private var alfa = 0f; private var anahtar = ""

    private fun hazirla(us: Long) {
        if (us == sonUs) return
        sonUs = us
        val ms = saat.yerelMs(us) + ofsMs
        val D = tamMs / 1000f; val sn = ms / 1000f
        alfa = ParlakSiluet.alfa(sn, D)
        if (alfa <= 0.002f) { bmp = bos; return }
        val p = ParlakSiluet.noktalar(k, W, H, Yuz.an(k, W, H, (ms.toFloat() / tamMs.coerceAtLeast(1)).coerceIn(0f, 1f), i, D)) ?: run { bmp = bos; return }
        val yeni = "${(sn * 30f).roundToInt()}/${p[0].roundToInt()}/${p[1].roundToInt()}/${p[p.size - 2].roundToInt()}"
        if (yeni == anahtar && bmp !== bos) return
        anahtar = yeni
        val bw = (W * o).roundToInt().coerceAtLeast(2); val bh = (H * o).roundToInt().coerceAtLeast(2)
        sira = 1 - sira
        val b = nobet[sira]?.takeIf { it.width == bw && it.height == bh }?.also { it.eraseColor(0) } ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { nobet[sira] = it }
        val c = Canvas(b); c.scale(o, o)
        TurVurgu.parlakCiz(c, p, sn, 1f, kisa, W, H, k.efektGuc.coerceIn(0f, 1f), sure = D)   // 5.19: kayan yıldız klip boyunca gidip döner
        bmp = b
    }
    override fun getBitmap(presentationTimeUs: Long): Bitmap = try { hazirla(presentationTimeUs); bmp } catch (e: Throwable) { Kayit.hata("parlak silüet çizimi", e); bos }
    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = try {
        hazirla(presentationTimeUs)
        if (bmp === bos) StaticOverlaySettings.Builder().setAlphaScale(0f).build()
        else StaticOverlaySettings.Builder().setBackgroundFrameAnchor(0f, 0f).setScale(1f / o, 1f / o).setAlphaScale(alfa.coerceIn(0f, 1f)).build()
    } catch (e: Throwable) { StaticOverlaySettings.Builder().setAlphaScale(0f).build() }
}
