package app.studyo.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 5.56: klibi bir kez tarar, her karede öndeki kişiyi / nesneyi bulur ve maskeleri tek dosyaya yazar (ArkaMaske).
 *  Kesme: Nesne kesmedeki ücretsiz ML Kit Subject Segmentation (telefonda çalışır; video dışarı gitmez). Modeli henüz inmediyse kişiler için
 *  uygulamadaki Selfie Segmentation. Kareler Takipci gibi MediaCodec ile sırayla çözülür; video belleğe alınmaz. */
object ArkaTara {
    private const val UZUN = 576            // maske / kesme çözünürlüğü (uzun kenar)
    private const val KISA_KLIP_MS = 12_000L

    class Sonuc(val yol: String, val kare: Int, val dolu: Int, val not: String?)
    class ArkaHata(m: String) : Exception(m)

    private class Kesici(private val ayri: Boolean) : AutoCloseable {
        var not_: String? = null; private set
        private var konu: SubjectSegmenter? = null
        private var kisi: Segmenter? = null
        private fun kur() = SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().apply {
            if (ayri) enableMultipleSubjects(SubjectSegmenterOptions.SubjectResultOptions.Builder().enableConfidenceMask().build()) else enableForegroundConfidenceMask()
        }.build())

        /** b'deki nesnelerin maskeleri (b boyutunda). ayri: her nesne ayrı; değilse hepsi tek maskede. */
        fun kes(b: Bitmap): List<ByteArray> {
            val w = b.width; val h = b.height
            if (kisi == null) try {
                val s = konu ?: kur().also { konu = it }
                val r = Tasks.await(s.process(InputImage.fromBitmap(b, 0)), 60, TimeUnit.SECONDS)
                if (!ayri) {
                    val f = r.foregroundConfidenceMask ?: return emptyList(); f.rewind()
                    if (f.remaining() < w * h) return emptyList()
                    return listOf(ByteArray(w * h) { (f.get() * 255f).roundToInt().coerceIn(0, 255).toByte() })
                }
                return r.subjects.mapNotNull { n ->
                    val f = n.confidenceMask ?: return@mapNotNull null; f.rewind()
                    if (f.remaining() < n.width * n.height) return@mapNotNull null
                    val m = ByteArray(w * h)
                    for (y in 0 until n.height) for (x in 0 until n.width) { val v = f.get(); val X = x + n.startX; val Y = y + n.startY
                        if (X in 0 until w && Y in 0 until h) m[Y * w + X] = (v * 255f).roundToInt().coerceIn(0, 255).toByte() }
                    m
                }
            } catch (e: InterruptedException) { throw e } catch (e: Throwable) {
                Kayit.hata("arkada yazı: konu kesimi", e)
                not_ = "Nesne kesme modeli henüz inmemiş; yalnız kişiler ayrıldı. İnternete bağlı olarak 1-2 dakika sonra yeniden tara."
                kisi = Segmentation.getClient(SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.STREAM_MODE).build())
            }
            val r = Tasks.await(kisi!!.process(InputImage.fromBitmap(b, 0)), 60, TimeUnit.SECONDS)
            val mw = r.width; val mh = r.height; val f = r.buffer.order(ByteOrder.nativeOrder()); f.rewind()
            val ham = ByteArray(mw * mh) { (f.float * 255f).roundToInt().coerceIn(0, 255).toByte() }
            return listOf(if (mw == w && mh == h) ham else ByteArray(w * h) { i -> ham[((i / w) * mh / h) * mw + (i % w) * mw / w] })
        }
        override fun close() { try { konu?.close() } catch (_: Throwable) {}; try { kisi?.close() } catch (_: Throwable) {} }
    }

    /** @param hedef dokunularak seçilen nesne: (kaynak ms, x, y — kaynak karede 0…1). null = öndeki her şey. */
    suspend fun tara(ctx: Context, k: Klip, hedef: Triple<Long, Float, Float>?, ilerleme: (Float) -> Unit): Sonuc = withContext(Dispatchers.IO) {
        val bag = this
        val kareler = ArrayList<ArkaKare>()
        val adaylar = ArrayList<Pair<Long, List<ByteArray>>>()      // hedef varsa: kare başına ayrı nesneler (sıkıştırılmış)
        val izler = ArrayList<List<BooleanArray>>()
        var W = 0; var H = 0
        Kesici(hedef != null).use { ks ->
            fun isle(b0: Bitmap, ms: Long) {
                val b = if (W != 0 && (b0.width != W || b0.height != H)) Bitmap.createScaledBitmap(b0, W, H, true) else b0
                W = b.width; H = b.height
                val l = ks.kes(b)
                if (hedef == null) kareler += ArkaMaske.olc(ms, l.firstOrNull()?.let { ArkaMaske.temizle(it, W, H) } ?: ByteArray(W * H), W, H)
                else { izler += l.map { ArkaBag.kucuk(it, W, H) }; adaylar += ms to l.map { ArkaMaske.sikistir(it) } }
                if (b !== b0) b.recycle()
            }
            if (k.foto) {
                val b0 = YuzTur.oku(k.uri, 1280) ?: throw ArkaHata("Fotoğraf okunamadı.")
                val s = min(1f, 960f / max(b0.width, b0.height))
                val b = Bitmap.createScaledBitmap(b0, max(16, (b0.width * s).roundToInt()), max(16, (b0.height * s).roundToInt()), true)
                isle(if (b.config == Bitmap.Config.ARGB_8888) b else b.copy(Bitmap.Config.ARGB_8888, false), 0L)
            } else {
                // kısa klip: her kare (en çok 30/sn); uzun klip: ~15/sn — aradaki kareler iki maskenin karışımıdır
                val aralik = if (k.sonMs - k.basMs <= KISA_KLIP_MS) 30L else 62L
                val tamam = coz(ctx, k, aralik, { !bag.isActive }, ilerleme, ::isle)
                ensureActive()
                if (!tamam) {
                    Kayit.yaz("Arkada yazı: yedek kare okuma"); kareler.clear(); adaylar.clear(); izler.clear()
                    yedek(ctx, k, { !bag.isActive }, ilerleme, ::isle)
                }
            }
            ensureActive()
            if (hedef != null && adaylar.isNotEmpty()) {
                val bas = adaylar.indices.minBy { kotlin.math.abs(adaylar[it].first - hedef.first) }
                // dokunulan karede nesne kaçmış olabilir: yakın karelere de bakılır
                val (kare, nesne) = (0..15).flatMap { d -> listOf(bas + d, bas - d) }.distinct().filter { it in izler.indices }
                    .firstNotNullOfOrNull { i -> ArkaBag.noktada(izler[i], hedef.second, hedef.third).takeIf { it >= 0 }?.let { i to it } }
                    ?: throw ArkaHata("Dokunduğun yerde ayrılabilen bir nesne bulunamadı. Nesnenin ortasına dokunmayı dene.")
                val s = ArkaBag.bagla(izler, kare, nesne); val acik = ByteArray(W * H); val bos = ByteArray(W * H)
                adaylar.forEachIndexed { i, (ms, l) ->
                    if (s[i] >= 0) { ArkaMaske.ac(l[s[i]], acik); kareler += ArkaMaske.olc(ms, ArkaMaske.temizle(acik, W, H), W, H) } else kareler += ArkaMaske.olc(ms, bos, W, H)
                }
            }
            if (kareler.isEmpty()) throw ArkaHata("Klibin kareleri okunamadı.")
            ArkaMaske.onar(kareler)
            val dolu = kareler.count { it.alan > ArkaMaske.EN_AZ_ALAN }
            if (dolu == 0) throw ArkaHata("Bu klipte öne çıkan bir kişi ya da nesne bulunamadı.")
            val f = File(Depo.dizin("maske"), yeniId() + ".arka")
            ArkaMaske.yaz(f, W, H, kareler)
            Kayit.yaz("Arkada yazı: ${k.ad} ${kareler.size} kare (${dolu} dolu) ${W}x$H ${f.length() / 1024} KB${if (hedef != null) " · seçilen nesne" else ""}")
            Sonuc(f.path, kareler.size, dolu, ks.not_)
        }
    }

    /** Kareleri sırayla çözer, küçültüp gösterim yönünde verir. Başaramazsa false (yedek yola geçilir). */
    private fun coz(ctx: Context, k: Klip, aralik: Long, dur: () -> Boolean, ilerleme: (Float) -> Unit, isle: (Bitmap, Long) -> Unit): Boolean {
        val ex = MediaExtractor(); var kod: MediaCodec? = null; var n = 0; var kesmede = false
        try {
            val u = Uri.parse(k.uri)
            if (u.scheme == null || u.scheme == "file") ex.setDataSource(u.path ?: k.uri) else ex.setDataSource(ctx, u, null)
            val iz = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true } ?: return false
            val fmt = ex.getTrackFormat(iz)
            val donus = if (fmt.containsKey(MediaFormat.KEY_ROTATION)) fmt.getInteger(MediaFormat.KEY_ROTATION) else 0
            ex.selectTrack(iz); ex.seekTo(k.basMs * 1000, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            kod = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            kod.configure(fmt, null, null, 0); kod.start()
            val bilgi = MediaCodec.BufferInfo(); var girisBitti = false; var son = false; var onceki = Long.MIN_VALUE / 2
            while (!son && !dur()) {
                if (!girisBitti) { val gi = kod.dequeueInputBuffer(5_000)
                    if (gi >= 0) { val b = ex.readSampleData(kod.getInputBuffer(gi)!!, 0)
                        if (b < 0 || ex.sampleTime > (k.sonMs + 200) * 1000) { kod.queueInputBuffer(gi, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); girisBitti = true }
                        else { kod.queueInputBuffer(gi, 0, b, ex.sampleTime, 0); ex.advance() } } }
                val ci = kod.dequeueOutputBuffer(bilgi, 5_000); if (ci < 0) continue
                val ms = bilgi.presentationTimeUs / 1000
                val bmp = if (bilgi.size > 0 && ms >= k.basMs - 20 && ms <= k.sonMs && ms - onceki >= aralik) kod.getOutputImage(ci)?.let { g -> resim(g, donus).also { g.close() } } else null
                kod.releaseOutputBuffer(ci, false)
                if (bmp != null) { onceki = ms; kesmede = true; isle(bmp, ms); kesmede = false; bmp.recycle(); n++
                    ilerleme(((ms - k.basMs).toFloat() / (k.sonMs - k.basMs).coerceAtLeast(1)).coerceIn(0f, 1f)) }
                if (bilgi.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || ms > k.sonMs) son = true
            }
            return n >= 1
        } catch (e: Throwable) { if (kesmede) throw e; Kayit.hata("arkada yazı çözücü", e); return false }
        finally { try { kod?.stop() } catch (_: Throwable) {}; try { kod?.release() } catch (_: Throwable) {}; ex.release() }
    }

    /** YUV kare → küçük, dik Bitmap (kesme modeli için yeterli renk; 10 bit HDR'de üst bayt). */
    private fun resim(g: android.media.Image, donus: Int): Bitmap {
        val r = g.cropRect; val w = r.width(); val h = r.height(); val s = min(1f, UZUN.toFloat() / max(w, h))
        val kw = max(16, (w * s).roundToInt()); val kh = max(16, (h * s).roundToInt())
        val (py, pu, pv) = g.planes; val yb = py.buffer; val ub = pu.buffer; val vb = pv.buffer
        val ek = if (py.pixelStride >= 2) 1 else 0; val px = IntArray(kw * kh); val ax = max(1, w / kw / 2); val ay = max(1, h / kh / 2)
        for (y in 0 until kh) { val sy = r.top + min(h - 1 - ay, y * h / kh).coerceAtLeast(0); val cy = sy / 2
            for (x in 0 until kw) { val sx = r.left + min(w - 1 - ax, x * w / kw).coerceAtLeast(0); val cx = sx / 2
                fun Y(a: Int, b: Int) = yb.get(b * py.rowStride + a * py.pixelStride + ek).toInt() and 255
                val l = 1.164f * ((Y(sx, sy) + Y(sx + ax, sy) + Y(sx, sy + ay) + Y(sx + ax, sy + ay)) / 4f - 16f)
                val u = (ub.get(cy * pu.rowStride + cx * pu.pixelStride + ek).toInt() and 255) - 128f; val v = (vb.get(cy * pv.rowStride + cx * pv.pixelStride + ek).toInt() and 255) - 128f
                val R = (l + 1.793f * v).toInt().coerceIn(0, 255); val G = (l - 0.213f * u - 0.533f * v).toInt().coerceIn(0, 255); val B = (l + 2.112f * u).toInt().coerceIn(0, 255)
                px[y * kw + x] = (255 shl 24) or (R shl 16) or (G shl 8) or B } }
        val b = Bitmap.createBitmap(px, kw, kh, Bitmap.Config.ARGB_8888)
        if (donus % 360 == 0) return b
        return Bitmap.createBitmap(b, 0, 0, kw, kh, Matrix().apply { postRotate(donus.toFloat()) }, true).also { if (it !== b) b.recycle() }
    }

    /** Yedek yol: zamanla kare al (yavaş ama her cihazda çalışır). */
    private fun yedek(ctx: Context, k: Klip, dur: () -> Boolean, ilerleme: (Float) -> Unit, isle: (Bitmap, Long) -> Unit) {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, Uri.parse(k.uri)); var t = k.basMs
            while (t <= k.sonMs && !dur()) {
                val b = (if (Build.VERSION.SDK_INT >= 27) r.getScaledFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST, UZUN, UZUN)
                    else r.getFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST)) ?: break
                val s = min(1f, UZUN.toFloat() / max(b.width, b.height))
                val c = if (s < 1f) Bitmap.createScaledBitmap(b, max(16, (b.width * s).roundToInt()), max(16, (b.height * s).roundToInt()), true) else b
                isle(if (c.config == Bitmap.Config.ARGB_8888) c else c.copy(Bitmap.Config.ARGB_8888, false), t)
                t += 80; ilerleme(((t - k.basMs).toFloat() / (k.sonMs - k.basMs).coerceAtLeast(1)).coerceIn(0f, 1f))
            }
        } finally { try { r.release() } catch (_: Exception) {} }
    }
}
