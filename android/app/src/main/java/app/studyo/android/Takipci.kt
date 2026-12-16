package app.studyo.android

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Videoda bir noktayı kare kare izler. Video belleğe alınmaz: kareler küçük gruplar halinde çözülür, küçültülüp gri tona çevrilir.
 *  5.02 — Eşleme [NoktaIzleyici] ile: noktanın çevresindeki çok sayıda köşe optik akışla izlenir, ortak hareketleri
 *  (kayma + ölçek + dönme) noktayı taşır. Eski tek yama (ZNCC) yöntemi radyo ızgarası gibi tekrarlı dokuda ve kamera
 *  yaklaşıp uzaklaşınca komşu desene atlıyordu → nokta nesneden kayıyordu. */
object Takipci {
    private const val GEN = 480

    private class Gri(val w: Int, val h: Int, val v: FloatArray)

    private fun griYap(b: Bitmap, donus: Int, dondur: Boolean): Gri {
        val s = GEN.toFloat() / max(b.width, b.height)
        val kw = (b.width * s).roundToInt().coerceAtLeast(8); val kh = (b.height * s).roundToInt().coerceAtLeast(8)
        val k = Bitmap.createScaledBitmap(b, kw, kh, true)
        val px = IntArray(kw * kh); k.getPixels(px, 0, kw, 0, 0, kw, kh)
        if (k !== b) k.recycle()
        val g = FloatArray(kw * kh) { i -> val c = px[i]; ((c shr 16 and 255) * 0.299f + (c shr 8 and 255) * 0.587f + (c and 255) * 0.114f) }
        if (!dondur || donus % 360 == 0) return Gri(kw, kh, g)
        return when ((donus % 360 + 360) % 360) {
            90 -> Gri(kh, kw, FloatArray(kw * kh) { i -> val x = i % kh; val y = i / kh; g[(kh - 1 - x) * kw + y] })
            180 -> Gri(kw, kh, FloatArray(kw * kh) { i -> g[kw * kh - 1 - i] })
            else -> Gri(kh, kw, FloatArray(kw * kh) { i -> val x = i % kh; val y = i / kh; g[x * kw + (kw - 1 - y)] })
        }
    }

    /**
     * @param basMs kaynak dosyada başlangıç anı, x/y kaynak karede 0…1.
     * @return kaynak zamanında (ms) noktalar; klibin sonuna kadar.
     */
    suspend fun izle(ctx: Context, k: Klip, basMs: Long, x: Float, y: Float, ilerleme: (Float) -> Unit): List<TakipNokta> = withContext(Dispatchers.Default) {
        val r = MediaMetadataRetriever()
        val sonuc = ArrayList<TakipNokta>()
        try {
            r.setDataSource(ctx, Uri.parse(k.uri))
            val donus = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val sayi = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull() ?: 0
            val sure = k.kaynakSureMs.coerceAtLeast(1)
            val dikeyGoster = k.yuk > k.gen
            var iz: NoktaIzleyici? = null       // 5.02: çok noktalı izleyici (tek yama ZNCC tekrarlı dokuda kayıyordu)
            var fx = 0f; var fy = 0f            // konum (izleme çözünürlüğünde piksel)
            var vx = 0f; var vy = 0f            // kare başına hız (kayıpta tahmin)
            var kayip = 0
            var sonIyi = 0
            var kayipMs = 0L
            var oncekiMs = -1L
            fun bitti() = kayipMs >= 700   // ≈0,7 sn kayıp = nesne/sahne bitti → izleme orada biter (3.42)

            fun isle(b: Bitmap, ms: Long) {
                val dondur = (b.height > b.width) != dikeyGoster && k.gen != k.yuk
                val g = griYap(b, donus, dondur)
                val ng = NoktaIzleyici.Gri(g.w, g.h, g.v)
                val t = iz
                if (t == null) {
                    fx = (x * g.w).coerceIn(0f, g.w - 1f); fy = (y * g.h).coerceIn(0f, g.h - 1f)
                    iz = NoktaIzleyici().also { it.basla(ng, fx, fy) }
                    sonuc += TakipNokta(ms, x, y); sonIyi = sonuc.size; oncekiMs = ms
                    return
                }
                if (t.ilerle(ng)) {
                    vx = vx * 0.5f + (t.x - fx) * 0.5f; vy = vy * 0.5f + (t.y - fy) * 0.5f
                    fx = t.x; fy = t.y; kayip = 0; kayipMs = 0
                } else {
                    // kayıp: nokta azalan hızla sürer (kısa örtülmelerde yazı takılıp kalmaz)
                    kayip++; if (oncekiMs >= 0) kayipMs += ms - oncekiMs
                    vx *= 0.6f; vy *= 0.6f
                    fx = (fx + vx).coerceIn(0f, g.w - 1f); fy = (fy + vy).coerceIn(0f, g.h - 1f)
                    t.tasi(fx, fy)
                }
                oncekiMs = ms
                sonuc += TakipNokta(ms, fx / g.w, fy / g.h)
                if (kayip == 0) sonIyi = sonuc.size
            }

            if (Build.VERSION.SDK_INT >= 28 && sayi > 1) {
                val fps = sayi * 1000.0 / sure
                val i0 = (basMs * fps / 1000.0).toInt().coerceIn(0, sayi - 1)
                val i1 = (k.sonMs * fps / 1000.0).toInt().coerceIn(i0, sayi - 1)
                val buyuk = k.gen.toLong() * k.yuk > 2_500_000L
                val grup = if (buyuk) 3 else 8
                val prm = MediaMetadataRetriever.BitmapParams().apply { preferredConfig = Bitmap.Config.RGB_565 }
                var i = i0
                while (i <= i1) {
                    ensureActive()
                    val n = min(grup, i1 - i + 1)
                    val kareler = try { r.getFramesAtIndex(i, n, prm) } catch (e: Exception) { Kayit.hata("takip kareleri", e); emptyList() }
                    if (kareler.isEmpty()) break
                    for ((j, b) in kareler.withIndex()) { if (!bitti()) isle(b, ((i + j) * 1000.0 / fps).toLong()); b.recycle() }
                    i += n
                    if (bitti()) break
                    ilerleme((i - i0).toFloat() / (i1 - i0 + 1))
                }
            }
            if (sonuc.size < 2) {
                // Yedek yol: zamanla kare al (yavaş ama her cihazda çalışır)
                sonuc.clear(); iz = null; vx = 0f; vy = 0f; kayip = 0; kayipMs = 0; oncekiMs = -1; sonIyi = 0
                var t = basMs
                while (t <= k.sonMs && !bitti()) {
                    ensureActive()
                    val b = r.getFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST) ?: break
                    isle(b, t); b.recycle()
                    t += 100
                    ilerleme(((t - basMs).toFloat() / (k.sonMs - basMs).coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            // nesne kaybolduysa kayıp kareler atılır: yazı son görüldüğü yerde biter
            if (bitti() && sonIyi in 1 until sonuc.size) while (sonuc.size > sonIyi) sonuc.removeAt(sonuc.lastIndex)
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
        // titremeyi azalt: 3 karelik kayan ortalama (3.61: önce 5 — yazı nesnenin gerisinde kalıyordu)
        if (sonuc.size < 3) sonuc else sonuc.indices.map { i ->
            val a = max(0, i - 1); val b = min(sonuc.lastIndex, i + 1)
            var sx = 0f; var sy = 0f
            for (j in a..b) { sx += sonuc[j].x; sy += sonuc[j].y }
            TakipNokta(sonuc[i].ms, sx / (b - a + 1), sy / (b - a + 1))
        }
    }
}
