package app.studyo.android

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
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

    /** 5.45: çözücünün Y (parlaklık) düzleminden doğrudan gri kare — Bitmap/renk dönüşümü yok, kutu ortalamasıyla GEN'e küçültülür. */
    private fun yGri(img: android.media.Image, donus: Int, dikeyGoster: Boolean, kare: Boolean): Gri {
        val cr = img.cropRect; val W = cr.width(); val H = cr.height()
        val pl = img.planes[0]; val buf = pl.buffer; val rs = pl.rowStride; val ps = pl.pixelStride; val ust = if (ps >= 2) 1 else 0   // 10 bit (P010): üst bayt
        val s = GEN.toFloat() / max(W, H)
        val kw = (W * s).roundToInt().coerceAtLeast(8); val kh = (H * s).roundToInt().coerceAtLeast(8)
        val g = FloatArray(kw * kh)
        val bx = max(1, W / kw); val by = max(1, H / kh)
        val adX = max(1, bx / 2); val adY = max(1, by / 2)   // blokta seyrek örnek (hız) — 2×2'ye kadar
        for (ty in 0 until kh) {
            val y0 = cr.top + ty * H / kh
            for (tx in 0 until kw) {
                val x0 = cr.left + tx * W / kw
                var t = 0; var n = 0
                var yy = 0
                while (yy < by) { val sat = (y0 + yy) * rs; var xx = 0
                    while (xx < bx) { t += buf.get(sat + (x0 + xx) * ps + ust).toInt() and 255; n++; xx += adX }
                    yy += adY }
                g[ty * kw + tx] = t.toFloat() / n
            }
        }
        val dondur = (kh > kw) != dikeyGoster && !kare
        if (!dondur || donus % 360 == 0) return Gri(kw, kh, g)
        return when ((donus % 360 + 360) % 360) {
            90 -> Gri(kh, kw, FloatArray(kw * kh) { i -> val x = i % kh; val y = i / kh; g[(kh - 1 - x) * kw + y] })
            180 -> Gri(kw, kh, FloatArray(kw * kh) { i -> g[kw * kh - 1 - i] })
            else -> Gri(kh, kw, FloatArray(kw * kh) { i -> val x = i % kh; val y = i / kh; g[x * kw + (kw - 1 - y)] })
        }
    }

    /** 5.45: kareleri MediaCodec ile sırayla çözer (MediaMetadataRetriever'dan kat kat hızlı). Başaramazsa false. */
    private fun hizliCoz(ctx: Context, k: Klip, basMs: Long, sonMs: Long, donus: Int, dikeyGoster: Boolean, bitti: () -> Boolean,
                         ilerleme: (Float) -> Unit, isle: (Gri, Long) -> Unit): Boolean {
        val ex = MediaExtractor(); var kod: MediaCodec? = null; var islenen = 0
        try {
            val u = Uri.parse(k.uri)
            if (u.scheme == null || u.scheme == "file") ex.setDataSource(u.path ?: k.uri) else ex.setDataSource(ctx, u, null)
            var iz = -1; var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) { val f = ex.getTrackFormat(i); if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) { iz = i; fmt = f; break } }
            if (iz < 0 || fmt == null) return false
            ex.selectTrack(iz); ex.seekTo(basMs * 1000, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            kod = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            kod.configure(fmt, null, null, 0); kod.start()
            val bilgi = MediaCodec.BufferInfo(); var girisBitti = false; var son = false
            val kare = k.gen == k.yuk
            while (!son && !bitti()) {
                if (!girisBitti) {
                    val gi = kod.dequeueInputBuffer(5_000)
                    if (gi >= 0) {
                        val n = ex.readSampleData(kod.getInputBuffer(gi)!!, 0)
                        if (n < 0 || ex.sampleTime > (sonMs + 200) * 1000) { kod.queueInputBuffer(gi, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); girisBitti = true }
                        else { kod.queueInputBuffer(gi, 0, n, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val ci = kod.dequeueOutputBuffer(bilgi, 5_000)
                if (ci >= 0) {
                    val ms = bilgi.presentationTimeUs / 1000
                    if (bilgi.size > 0 && ms >= basMs && ms <= sonMs) {
                        val img = kod.getOutputImage(ci)
                        if (img != null) { val g = yGri(img, donus, dikeyGoster, kare); img.close(); isle(g, ms); islenen++
                            ilerleme(((ms - basMs).toFloat() / (sonMs - basMs).coerceAtLeast(1)).coerceIn(0f, 1f)) }
                    }
                    kod.releaseOutputBuffer(ci, false)
                    if (bilgi.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || ms > sonMs) son = true
                }
            }
            return islenen >= 2
        } catch (e: Throwable) { Kayit.hata("takip hızlı çözücü", e); return false }
        finally { try { kod?.stop() } catch (_: Throwable) {}; try { kod?.release() } catch (_: Throwable) {}; ex.release() }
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

            fun isleGri(g: Gri, ms: Long) {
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
            fun isle(b: Bitmap, ms: Long) {
                val dondur = (b.height > b.width) != dikeyGoster && k.gen != k.yuk
                isleGri(griYap(b, donus, dondur), ms)
            }
            // 5.45 (Ahmet: "yavaş, hızlandırabilir misin"): önce MediaCodec ile sıralı çözüm; olmazsa eski yollar
            val hizli = hizliCoz(ctx, k, basMs, k.sonMs, donus, dikeyGoster, { bitti() || !isActive }, ilerleme) { g, ms -> isleGri(g, ms) }
            if (!hizli) { sonuc.clear(); iz = null; vx = 0f; vy = 0f; kayip = 0; kayipMs = 0; oncekiMs = -1; sonIyi = 0 }

            if (!hizli && Build.VERSION.SDK_INT >= 28 && sayi > 1) {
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
        // 5.45 (Ahmet: "görüntüye tam kilitlensin"): kayan ortalama yazıyı nesnenin gerisinde bırakıyordu. Artık gecikmesiz:
        // yalnız ~1 pikselden küçük titreşim yarı yarıya süzülür, gerçek hareket olduğu gibi geçer.
        if (sonuc.size < 2) sonuc else {
            val esik = 1.2f / GEN; var px = sonuc[0].x; var py = sonuc[0].y
            sonuc.map { n -> val dx = n.x - px; val dy = n.y - py
                if (dx * dx + dy * dy < esik * esik) { px += dx * 0.5f; py += dy * 0.5f } else { px = n.x; py = n.y }
                TakipNokta(n.ms, px, py) }
        }
    }
}
