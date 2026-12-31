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
 *  5.82 — Eşleme [NoktaIzleyici] ile: dokunulan yüzey arka plandan ayrılır, nokta yalnız o yüzeyle gider. Kareler renkli (Y + U + V)
 *  okunur; parlaklığı arka plana benzeyen yer de renginden ayırt edilir. */
object Takipci {
    private const val GEN = 640
    /** Kaybolan nesnenin geri gelmesi en çok bu kadar beklenir (ms). */
    private const val ARAMA = 30_000L

    /** Görünmeyen karelerin büyümesi ölçüm değildir: iki yandaki görünür karelerin arasından geçilir (geri gelişte boy sıçramasın). */
    private fun gorunmezken(b: List<Float>, g: BooleanArray): List<Float> { val o = b.toMutableList(); var i = 1
        while (i < o.size) { if (g[i]) { i++; continue }; var j = i; while (j < o.size && !g[j]) j++; val a = o[i - 1]; val c = if (j < o.size) b[j] else a; for (q in i until j) o[q] = a + (c - a) * (q - i + 1) / (j - i + 1); i = j }
        return o }

    /** Küçültülmüş kareyi gösterim yönüne çevirir. */
    private fun cevir(kw: Int, kh: Int, y: FloatArray, u: FloatArray, v: FloatArray, donus: Int): NoktaIzleyici.Kare {
        fun d(g: FloatArray) = when ((donus % 360 + 360) % 360) {
            0 -> g
            90 -> FloatArray(kw * kh) { i -> val x = i % kh; val yy = i / kh; g[(kh - 1 - x) * kw + yy] }
            180 -> FloatArray(kw * kh) { i -> g[kw * kh - 1 - i] }
            else -> FloatArray(kw * kh) { i -> val x = i % kh; val yy = i / kh; g[x * kw + (kw - 1 - yy)] }
        }
        val yan = donus % 180 != 0; return NoktaIzleyici.Kare(if (yan) kh else kw, if (yan) kw else kh, d(y), d(u), d(v))
    }

    private fun bmpKare(b: Bitmap, donus: Int, dondur: Boolean): NoktaIzleyici.Kare {
        val s = GEN.toFloat() / max(b.width, b.height)
        val kw = (b.width * s).roundToInt().coerceAtLeast(8); val kh = (b.height * s).roundToInt().coerceAtLeast(8)
        val k = Bitmap.createScaledBitmap(b, kw, kh, true)
        val px = IntArray(kw * kh); k.getPixels(px, 0, kw, 0, 0, kw, kh)
        if (k !== b) k.recycle()
        val y = FloatArray(kw * kh); val u = FloatArray(kw * kh); val v = FloatArray(kw * kh)
        for (i in px.indices) { val c = px[i]; val r = (c shr 16 and 255).toFloat(); val g = (c shr 8 and 255).toFloat(); val m = (c and 255).toFloat()
            val p = r * 0.299f + g * 0.587f + m * 0.114f; y[i] = p; u[i] = 128f + (m - p) * 0.492f; v[i] = 128f + (r - p) * 0.877f }
        return cevir(kw, kh, y, u, v, if (dondur) donus else 0)
    }

    /** 5.45: çözücünün düzlemlerinden doğrudan küçük kare — Bitmap/renk dönüşümü yok, kutu ortalamasıyla GEN'e küçültülür. 5.82: renk düzlemleri de okunur. */
    private fun yuvKare(img: android.media.Image, donus: Int, dikeyGoster: Boolean, kare: Boolean): NoktaIzleyici.Kare {
        val cr = img.cropRect; val W = cr.width(); val H = cr.height(); val ust = if (img.planes[0].pixelStride >= 2) 1 else 0   // 10 bit (P010): üst bayt
        val s = GEN.toFloat() / max(W, H)
        val kw = (W * s).roundToInt().coerceAtLeast(8); val kh = (H * s).roundToInt().coerceAtLeast(8)
        fun al(d: Int): FloatArray {
            val pl = img.planes[d]; val buf = pl.buffer; val rs = pl.rowStride; val ps = pl.pixelStride; val yari = if (d == 0) 1 else 2
            val w = W / yari; val h = H / yari; val sol = cr.left / yari; val ustY = cr.top / yari; val g = FloatArray(kw * kh)
            val bx = max(1, w / kw); val by = max(1, h / kh); val adX = max(1, bx / 2); val adY = max(1, by / 2)   // blokta seyrek örnek (hız) — 2×2'ye kadar
            for (ty in 0 until kh) { val y0 = ustY + ty * h / kh
                for (tx in 0 until kw) { val x0 = sol + tx * w / kw; var t = 0; var n = 0; var yy = 0
                    while (yy < by) { val sat = (y0 + yy) * rs; var xx = 0
                        while (xx < bx) { t += buf.get(sat + (x0 + xx) * ps + ust).toInt() and 255; n++; xx += adX }
                        yy += adY }
                    g[ty * kw + tx] = t.toFloat() / n } }
            return g
        }
        val dondur = (kh > kw) != dikeyGoster && !kare
        return cevir(kw, kh, al(0), al(1), al(2), if (dondur) donus else 0)
    }

    /** 5.45: kareleri MediaCodec ile sırayla çözer (MediaMetadataRetriever'dan kat kat hızlı). Başaramazsa false. */
    private fun hizliCoz(ctx: Context, k: Klip, basMs: Long, sonMs: Long, donus: Int, dikeyGoster: Boolean, bitti: () -> Boolean,
                         ilerleme: (Float) -> Unit, isle: (NoktaIzleyici.Kare, Long) -> Unit): Boolean {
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
                        if (img != null) { val g = yuvKare(img, donus, dikeyGoster, kare); img.close(); isle(g, ms); islenen++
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
        val anlar = ArrayList<Long>()       // işlenen karelerin zamanı; yerleri izleyicinin yol listesinde (sonradan düzeltilebilir)
        try {
            r.setDataSource(ctx, Uri.parse(k.uri))
            val donus = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val sayi = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull() ?: 0
            val sure = k.kaynakSureMs.coerceAtLeast(1)
            val dikeyGoster = k.yuk > k.gen
            val iz = NoktaIzleyici(); var gw = 1; var gh = 1
            var kayipMs = 0L; var atla = false; val disarida = ArrayList<Boolean>()
            fun bitti() = kayipMs >= ARAMA      // 5.84: nesne ekrandan çıkınca izleme bitmez, geri gelir mi diye aranır; bu kadar görünmezse bırakılır
            fun sifirla() { anlar.clear(); disarida.clear(); kayipMs = 0 }

            fun isleKare(g: NoktaIzleyici.Kare, ms: Long) {
                if (kayipMs > 2000) { atla = !atla; if (atla) return }      // uzun kayıpta kare atlayarak aranır (hız)
                val gorundu = if (anlar.isEmpty()) { gw = g.w; gh = g.h; iz.basla(g, (x * g.w).coerceIn(0f, g.w - 1f), (y * g.h).coerceIn(0f, g.h - 1f)); true }
                    else if (g.w != gw || g.h != gh) return
                    else iz.ilerle(g)
                val dis = anlar.isNotEmpty() && !(iz.x > -0.01f * gw && iz.x < 1.01f * gw && iz.y > -0.01f * gh && iz.y < 1.01f * gh)      // kareden çıkan nokta da "görünmüyor"
                if (gorundu && !dis) kayipMs = 0 else kayipMs += ms - anlar.last()
                anlar += ms; disarida += dis
            }
            fun isle(b: Bitmap, ms: Long) {
                val dondur = (b.height > b.width) != dikeyGoster && k.gen != k.yuk
                isleKare(bmpKare(b, donus, dondur), ms)
            }
            // 5.45 (Ahmet: "yavaş, hızlandırabilir misin"): önce MediaCodec ile sıralı çözüm; olmazsa eski yollar
            val hizli = hizliCoz(ctx, k, basMs, k.sonMs, donus, dikeyGoster, { bitti() || !isActive }, ilerleme) { g, ms -> isleKare(g, ms) }
            if (!hizli) sifirla()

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
            if (anlar.size < 2) {
                // Yedek yol: zamanla kare al (yavaş ama her cihazda çalışır)
                sifirla()
                var t = basMs
                while (t <= k.sonMs && !bitti()) {
                    ensureActive()
                    val b = r.getFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST) ?: break
                    isle(b, t); b.recycle()
                    t += 100
                    ilerleme(((t - basMs).toFloat() / (k.sonMs - basMs).coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            if (anlar.isEmpty()) return@withContext emptyList()
            // nesnenin ekranda olmadığı kareler gizli işaretlenir; dönmediyse iz kaybolduğu yerde (gizli tek noktayla) biter
            val gor = IzHesap.gorunenler(anlar, iz.saglamlar.take(anlar.size), disarida); val sonIyi = gor.indexOfLast { it } + 1; val say = min(anlar.size, sonIyi + 1)
            // önü kısa süre kapandıysa tahmin yerine iki görüldüğü yer arası düz geçilir
            val yx = FloatArray(say) { iz.yol[it][0] / gw }; val yy = FloatArray(say) { iz.yol[it][1] / gh }; var i = 1
            while (i < say) { if (iz.saglamlar[i]) { i++; continue }; var j = i; while (j < say && !iz.saglamlar[j]) j++
                if (j < say) for (q in i until j) { val o = (anlar[q] - anlar[i - 1]).toFloat() / (anlar[j] - anlar[i - 1]).coerceAtLeast(1); yx[q] = yx[i - 1] + (yx[j] - yx[i - 1]) * o; yy[q] = yy[i - 1] + (yy[j] - yy[i - 1]) * o }
                i = j }
            // yalnız ~1 pikselden küçük titreşim yarı yarıya süzülür, gerçek hareket gecikmeden geçer (5.45)
            val esik = 1.2f / GEN; var px = x; var py = y; val by = IzHesap.yumusat(gorunmezken(iz.buyume.take(say), gor))      // 5.83: takip resmi yaklaşınca büyür
            List(say) { q -> val dx = yx[q] - px; val dy = yy[q] - py; if (dx * dx + dy * dy < esik * esik) { px += dx * 0.5f; py += dy * 0.5f } else { px = yx[q]; py = yy[q] }
                TakipNokta(anlar[q], px.coerceIn(0f, 1f), py.coerceIn(0f, 1f), by.getOrElse(q) { 1f }, gor[q]) }
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
    }
}
