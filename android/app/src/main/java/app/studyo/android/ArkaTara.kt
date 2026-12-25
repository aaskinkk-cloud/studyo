package app.studyo.android

import android.content.Context
import android.graphics.Bitmap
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
    private const val UZUN_KISI = 1024      // 5.62: kişi motoru (kenar daha ince)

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
                kisi = Segmentation.getClient(SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build())     // akış kipi önceki karelere bakıp geriden gelir
            }
            val r = Tasks.await(kisi!!.process(InputImage.fromBitmap(b, 0)), 60, TimeUnit.SECONDS)
            val mw = r.width; val mh = r.height; val f = r.buffer.order(ByteOrder.nativeOrder()); f.rewind()
            val ham = ByteArray(mw * mh) { (f.float * 255f).roundToInt().coerceIn(0, 255).toByte() }
            return listOf(if (mw == w && mh == h) ham else ByteArray(w * h) { i -> ham[((i / w) * mh / h) * mw + (i % w) * mw / w] })
        }
        override fun close() { try { konu?.close() } catch (_: Throwable) {}; try { kisi?.close() } catch (_: Throwable) {} }
    }

    /** Boru hattı (5.61): kare çözme · kesme modeli (tek iş parçacığı) · hareket + kenar düzeltme (2-4 iş parçacığı) aynı anda yürür.
     *  Anahtar kare: hareket çoksa ~100 ms'de bir, azsa ~200 ms'de bir (daha sık olması ölçümde kaliteyi artırmadı). Aradaki kareler ArkaAkis ile iki yandan taşınıp kendi renklerine oturtulur. */
    private class Hat(private val dur: () -> Boolean, private val anahtar: (AkKare) -> Boolean, private val maske: (AkKare) -> ByteArray) : AutoCloseable {
        val sonuc = java.util.concurrent.ConcurrentSkipListMap<Long, ArkaKare>()
        private val model = java.util.concurrent.Executors.newSingleThreadExecutor()
        private val cpu = java.util.concurrent.Executors.newFixedThreadPool((Runtime.getRuntime().availableProcessors() - 3).coerceIn(2, 4))
        private val yer = java.util.concurrent.Semaphore(BELLEK)
        private val hata = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        private val isler = ArrayList<java.util.concurrent.Future<*>>()
        private var dizi = ArrayList<AkKare>()                                  // son anahtardan bu yana (ilk eleman anahtar)
        private var sonA: java.util.concurrent.Future<ByteArray>? = null

        private fun <T> kos(p: java.util.concurrent.ExecutorService, f: () -> T): java.util.concurrent.Future<T> =
            p.submit(java.util.concurrent.Callable { try { f() } catch (e: Throwable) { hata.compareAndSet(null, asil(e)); throw e } })
        private fun asil(e: Throwable): Throwable = if (e is java.util.concurrent.ExecutionException && e.cause != null) e.cause!! else e
        private fun yazKare(k: AkKare, m: ByteArray) { sonuc[k.ms] = ArkaMaske.olc(k.ms, ArkaMaske.temizle(m, k.w, k.h), k.w, k.h) }

        fun ekle(k: AkKare) {
            while (!yer.tryAcquire(200, TimeUnit.MILLISECONDS)) { hata.get()?.let { throw it }; if (dur()) return }
            hata.get()?.let { throw it }
            dizi.add(k); if (anahtar(k)) kapat()
        }
        /** Son eklenen kare anahtar olur; önceki anahtarla arası işe verilir. */
        private fun kapat() {
            val b = dizi.last(); val ham = kos(model) { maske(b) }
            val fb = kos(cpu) { ArkaAkis.duzelt(b, ham.get()) }
            val fa = sonA; val parca = dizi
            isler += kos(cpu) {
                val mb = fb.get()
                if (fa != null) ArkaAkis.ara(parca, fa.get(), mb).forEachIndexed { i, m -> yazKare(parca[i + 1], m) }
                yazKare(b, mb); yer.release(if (fa == null) 1 else parca.size - 1)
            }
            sonA = fb; dizi = arrayListOf(b)
        }
        fun bitir() {
            if (dizi.size > 1 || (sonA == null && dizi.isNotEmpty())) kapat()
            for (f in isler) { while (true) { if (dur()) return
                try { f.get(200, TimeUnit.MILLISECONDS); break } catch (_: java.util.concurrent.TimeoutException) {} catch (e: Throwable) { throw hata.get() ?: asil(e) } } }
        }
        override fun close() { model.shutdownNow(); cpu.shutdownNow(); try { model.awaitTermination(3, TimeUnit.SECONDS) } catch (_: InterruptedException) {} }
        companion object { const val BELLEK = 40 }
    }

    /** Anahtar kare seçimi: birikmiş hareket ya da geçen süre. */
    private class Secici { private var once: AkKare? = null; private var son = Long.MIN_VALUE / 2; private var birik = 0f
        fun sor(k: AkKare): Boolean {
            val o = once; once = k; if (o == null) { son = k.ms; return true }
            birik += ArkaAkis.oynama(k, o); val g = k.ms - son
            return (g >= 95 && (birik > 24f || g >= 195)).also { if (it) { son = k.ms; birik = 0f } }
        } }

    /** @param hedef dokunularak seçilen nesne: (kaynak ms, x, y — kaynak karede 0…1). null = öndeki her şey. */
    suspend fun tara(ctx: Context, k: Klip, hedef: Triple<Long, Float, Float>?, kesim: String, ilerleme: (Float) -> Unit): Sonuc = withContext(Dispatchers.IO) {
        val bag = this; val dur = { !bag.isActive }; val t0 = System.nanoTime()
        var kareler: List<ArkaKare> = emptyList(); var W = 0; var H = 0; var anahtarSay = 0; var surum = if (k.foto) 3 else 5
        Kesici(hedef != null).use { ks ->
            fun kes(a: AkKare): List<ByteArray> { anahtarSay++; val b = Bitmap.createBitmap(a.px, a.w, a.h, Bitmap.Config.ARGB_8888); return ks.kes(b).also { b.recycle() } }
            /** Bütün kareleri sırayla verir; ana çözücü olmazsa yedek yol. */
            fun gez(pay: (Float) -> Unit, bosalt: () -> Unit, uzun: Int = UZUN, isle: (AkKare) -> Unit) {
                if (!coz(ctx, k, dur, pay, uzun, isle) && !dur()) { Kayit.yaz("Arkada yazı: yedek kare okuma"); bosalt(); yedek(ctx, k, dur, pay, uzun, isle) } }

            if (k.foto) {
                val b0 = YuzTur.oku(k.uri, 1280) ?: throw ArkaHata("Fotoğraf okunamadı.")
                val s = min(1f, 960f / max(b0.width, b0.height))
                val b = Bitmap.createScaledBitmap(b0, max(16, (b0.width * s).roundToInt()), max(16, (b0.height * s).roundToInt()), true)
                    .let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) }
                W = b.width; H = b.height; val l = ks.kes(b)
                val m = if (hedef == null) l.firstOrNull() else ArkaBag.noktada(l.map { ArkaBag.kucuk(it, W, H) }, hedef.second, hedef.third).takeIf { it >= 0 }?.let { l[it] } ?: throw ArkaHata(NESNE_YOK)
                kareler = listOf(ArkaMaske.olc(0L, if (m == null) ByteArray(W * H) else ArkaMaske.temizle(m, W, H), W, H))
            } else {
                // seçilen nesne: önce anahtar karelerdeki bütün nesneler bulunup birbirine bağlanır, sonra yalnız seçilenle asıl tarama
                var secilen: Map<Long, ByteArray>? = null
                if (hedef != null) {
                    val adaylar = ArrayList<Pair<Long, List<ByteArray>>>(); val izler = ArrayList<List<BooleanArray>>(); var secici = Secici(); var son: AkKare? = null; var sonAlindi = false
                    fun al(a: AkKare) { val l = kes(a); izler += l.map { ArkaBag.kucuk(it, a.w, a.h) }; adaylar += a.ms to l.map { ArkaMaske.sikistir(it) } }
                    gez({ ilerleme(it * 0.6f) }, { adaylar.clear(); izler.clear(); secici = Secici(); son = null }) { a -> W = a.w; H = a.h; son = a; sonAlindi = secici.sor(a); if (sonAlindi) al(a) }
                    ensureActive(); if (!sonAlindi) son?.let { al(it) }
                    if (adaylar.isEmpty()) throw ArkaHata("Klibin kareleri okunamadı.")
                    val bas = adaylar.indices.minBy { kotlin.math.abs(adaylar[it].first - hedef.first) }
                    // dokunulan karede nesne kaçmış olabilir: yakın karelere de bakılır
                    val (kare, nesne) = (0..10).flatMap { d -> listOf(bas + d, bas - d) }.distinct().filter { it in izler.indices }
                        .firstNotNullOfOrNull { i -> ArkaBag.noktada(izler[i], hedef.second, hedef.third).takeIf { it >= 0 }?.let { i to it } } ?: throw ArkaHata(NESNE_YOK)
                    val s = ArkaBag.bagla(izler, kare, nesne)
                    val l = adaylar.mapIndexed { i, (ms, n) -> ArkaMaske.olc(ms, if (s[i] >= 0) ByteArray(W * H).also { ArkaMaske.ac(n[s[i]], it) } else ByteArray(W * H), W, H) }
                    ArkaMaske.onar(l); secilen = l.associate { it.ms to it.veri }
                }
                val sec = secilen
                // 5.62: önce kişi motoru. Klipteki asıl nesne kişi değilse (araba, hayvan, ürün) null döner ve nesne kesimi sürer
                val kisi = if (kesim == "nesne") null else kisiTara(ctx, ks, sec, W, H, kesim == "kisi", dur, ::gez) { f -> ilerleme(if (hedef != null) 0.6f + f * 0.4f else f) }
                ensureActive()
                if (kisi != null) { W = kisi.w; H = kisi.h; kareler = kisi.l; surum = 4 } else {
                // modelin tek karelik kaçırması: önceki anahtar maskesi harekete göre taşınır (üst üste en çok bir kez)
                var onceK: AkKare? = null; var onceM: ByteArray? = null; var onceA = 0; var yama = false
                fun maskeAl(a: AkKare): ByteArray {
                    if (sec != null) return ByteArray(a.w * a.h).also { o -> sec[a.ms]?.let { ArkaMaske.ac(it, o) } }
                    var m = kes(a).firstOrNull() ?: ByteArray(a.w * a.h); val al = m.count { it < 0 }       // ≥ 128 (işaretli bayt)
                    val pk = onceK; val pm = onceM
                    if (!yama && pk != null && pm != null && onceA > a.w * a.h * ArkaMaske.EN_AZ_ALAN && al < onceA * 0.45f) { m = ArkaAkis.tasi(pm, a.w, a.h, ArkaAkis.hareket(a, pk)); yama = true }
                    else { yama = false; onceA = al }
                    onceK = a; onceM = m; return m
                }
                fun hatKur(): Hat { val sc = Secici(); return Hat(dur, if (sec != null) { a -> a.ms in sec } else sc::sor, ::maskeAl) }
                var hat = hatKur()
                try {
                    gez({ ilerleme(if (hedef != null) 0.6f + it * 0.4f else it) }, { hat.close(); onceK = null; onceM = null; hat = hatKur() }) { a -> W = a.w; H = a.h; hat.ekle(a) }
                    ensureActive(); hat.bitir(); ensureActive()
                    kareler = hat.sonuc.values.toList()
                } finally { hat.close() }
                }
            }
            ensureActive()
            if (kareler.isEmpty()) throw ArkaHata("Klibin kareleri okunamadı.")
            val dolu = kareler.count { it.alan > ArkaMaske.EN_AZ_ALAN }
            if (dolu == 0) throw ArkaHata("Bu klipte öne çıkan bir kişi ya da nesne bulunamadı.")
            val f = File(Depo.dizin("maske"), yeniId() + ".arka")
            ArkaMaske.yaz(f, W, H, kareler, surum)
            Kayit.yaz("Arkada yazı: ${k.ad} ${kareler.size} kare (${dolu} dolu, $anahtarSay kesim) ${W}x$H ${f.length() / 1024} KB, ${(System.nanoTime() - t0) / 1_000_000_000} sn${if (hedef != null) " · seçilen nesne" else ""}${if (surum == 4) " · kişi motoru" else ""}")
            Sonuc(f.path, kareler.size, dolu, ks.not_)
        }
    }
    private class KisiSonuc(val l: List<ArkaKare>, val w: Int, val h: Int)
    private class KisiDegil : Exception()

    /** Kişi motoruyla tarama. null: motor çalışmadı ya da öndeki kişi değil. Karar: klip boyunca ara ara nesne kesimine de bakılır; nesnenin üçte birinden azı kişi ise nesnedir.
     *  sec: ekranda seçilen nesnenin anahtar karelerdeki maskeleri (sw×sh); yalnız onun çevresindeki kişi kalır. */
    private fun kisiTara(ctx: Context, ks: Kesici, sec: Map<Long, ByteArray>?, sw: Int, sh: Int, zorla: Boolean, dur: () -> Boolean,
                         gez: ((Float) -> Unit, () -> Unit, Int, (AkKare) -> Unit) -> Unit, ilerleme: (Float) -> Unit): KisiSonuc? {
        val anlar = sec?.let { m -> java.util.TreeMap<Long, ByteArray>().apply { putAll(m) } }
        fun acSec(v: ByteArray) = ByteArray(sw * sh).also { ArkaMaske.ac(v, it) }
        val sonuc = java.util.concurrent.ConcurrentSkipListMap<Long, ArkaKare>(); var w = 0; var h = 0
        var nesneAlan = 0L; var ortak = 0L; var bakis = 0; var kesiciVar = true
        /** Model iş parçacığında, ~0,7 sn'de bir (seçim varsa seçilenle) karşılaştırma. */
        fun sonda(no: Int, y: AkKare, m: ByteArray, mw: Int, mh: Int) {
            if (zorla || no % 20 != 0 || !kesiciVar) return
            val n: ByteArray; val nw: Int; val nh: Int
            if (anlar != null) { n = acSec((anlar.floorEntry(y.ms) ?: anlar.firstEntry() ?: return).value); nw = sw; nh = sh }
            else { val b = Bitmap.createBitmap(y.px, y.w, y.h, Bitmap.Config.ARGB_8888); val l = try { ks.kes(b) } catch (e: InterruptedException) { throw e } catch (e: Throwable) { kesiciVar = false; return } finally { b.recycle() }
                if (ks.not_ != null) { kesiciVar = false; return }          // nesne modeli yok: karar verilemez, kişi motoru sürer
                n = l.firstOrNull() ?: return; nw = y.w; nh = y.h }
            for (yy in 0 until nh step 2) for (x in 0 until nw step 2) if (n[yy * nw + x] < 0) { nesneAlan++; if (m[min(mh - 1, yy * mh / nh) * mw + min(mw - 1, x * mw / nw)] < 0) ortak++ }
            if (++bakis >= 4 && ortak < nesneAlan * 0.2f) throw KisiDegil()
        }
        /** Seçim varsa: komşu iki anahtar karedeki seçilen nesnenin çevresi dışında kalanlar (öbür kişiler) silinir. */
        fun suz(ms: Long, m: ByteArray, mw: Int, mh: Int): ByteArray { val t = anlar ?: return m
            val a = t.floorEntry(ms) ?: t.firstEntry() ?: return m; val b = t.ceilingEntry(ms)
            return ArkaMat.kapidan(m, mw, mh, ArkaMat.kapi(acSec(a.value), b?.takeIf { it.key != a.key }?.let { acSec(it.value) }, sw, sh, max(6, sw / 28)), sw, sh) }
        try {
            ArkaKisi(ctx).use { model ->
                fun kur() = ArkaKisiHat(model, File.createTempFile("arka", ".tmp", ctx.cacheDir), dur, ::suz, ::sonda, { ilerleme(0.72f + it * 0.28f) }) { ms, m, mw, mh -> sonuc[ms] = ArkaMaske.olc(ms, m, mw, mh) }
                var hat = kur()
                try {
                    gez({ ilerleme(it * 0.72f) }, { hat.close(); sonuc.clear(); nesneAlan = 0; ortak = 0; bakis = 0; hat = kur() }, UZUN_KISI) { a -> w = a.w; h = a.h; hat.ekle(a) }
                    if (dur()) return null
                    hat.bitir(); if (dur()) return null
                } finally { hat.close() }
            }
        } catch (e: KisiDegil) { Kayit.yaz("Arkada yazı: öndeki kişi değil, nesne kesimi"); return null }
        catch (e: InterruptedException) { throw e }
        catch (e: Throwable) { if (dur()) return null; Kayit.hata("arkada yazı: kişi motoru", e); return null }
        val dolu = sonuc.values.count { it.alan > ArkaMaske.EN_AZ_ALAN }
        Kayit.yaz("Arkada yazı: kişi motoru ${sonuc.size} kare ($dolu dolu), örtüşme ${if (nesneAlan > 0) ortak * 100 / nesneAlan else -1}%")
        if (dolu == 0 || !zorla && nesneAlan > 0 && ortak < nesneAlan * 0.35f) return null
        return KisiSonuc(sonuc.values.toList(), w, h)
    }

    private const val NESNE_YOK = "Dokunduğun yerde ayrılabilen bir nesne bulunamadı. Nesnenin ortasına dokunmayı dene."

    /** Kareleri sırayla çözer, küçültüp gösterim yönünde verir. Başaramazsa false (yedek yola geçilir). */
    private fun coz(ctx: Context, k: Klip, dur: () -> Boolean, ilerleme: (Float) -> Unit, uzun: Int, isle: (AkKare) -> Unit): Boolean {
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
                // girişi dolu tut: çözücü beklemesin
                while (!girisBitti) { val gi = kod.dequeueInputBuffer(0); if (gi < 0) break
                    val b = ex.readSampleData(kod.getInputBuffer(gi)!!, 0)
                    if (b < 0 || ex.sampleTime > (k.sonMs + 200) * 1000) { kod.queueInputBuffer(gi, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); girisBitti = true }
                    else { kod.queueInputBuffer(gi, 0, b, ex.sampleTime, 0); ex.advance() } }
                val ci = kod.dequeueOutputBuffer(bilgi, 5_000); if (ci < 0) continue
                val ms = bilgi.presentationTimeUs / 1000
                // her kare (60 kare/sn'ye kadar): ekrandaki kare kendi maskesini bulur
                val kare = if (bilgi.size > 0 && ms >= k.basMs - 40 && ms <= k.sonMs + 40 && ms - onceki >= 15) kod.getOutputImage(ci)?.let { g -> resim(g, donus, ms, uzun).also { g.close() } } else null
                kod.releaseOutputBuffer(ci, false)
                if (kare != null) { onceki = ms; kesmede = true; isle(kare); kesmede = false; n++
                    ilerleme(((ms - k.basMs).toFloat() / (k.sonMs - k.basMs).coerceAtLeast(1)).coerceIn(0f, 1f)) }
                if (bilgi.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || ms > k.sonMs + 40) son = true
            }
            return n >= 1
        } catch (e: Throwable) { if (kesmede) throw e; Kayit.hata("arkada yazı çözücü", e); return false }
        finally { try { kod?.stop() } catch (_: Throwable) {}; try { kod?.release() } catch (_: Throwable) {}; ex.release() }
    }

    /** YUV kare → küçük, dik ARGB pikseller (10 bit HDR'de üst bayt). Satırlar topluca okunur (hız). */
    private fun resim(g: android.media.Image, donus: Int, ms: Long, uzun: Int): AkKare {
        val r = g.cropRect; val w = r.width(); val h = r.height(); val s = min(1f, uzun.toFloat() / max(w, h))
        val kw = max(16, (w * s / 4).roundToInt() * 4); val kh = max(16, (h * s / 4).roundToInt() * 4)      // 4'ün katı: yarı ve çeyrek boylar tam otursun
        val (py, pu, pv) = g.planes; val yb = py.buffer; val ub = pu.buffer; val vb = pv.buffer
        val yp = py.pixelStride; val up = pu.pixelStride; val vp = pv.pixelStride
        val ek = if (yp >= 2) 1 else 0; val ax = max(1, w / kw / 2); val ay = max(1, h / kh / 2)
        val y0 = ByteArray(py.rowStride); val y1 = ByteArray(py.rowStride); val us = ByteArray(pu.rowStride); val vs = ByteArray(pv.rowStride)
        fun satir(b: java.nio.ByteBuffer, adim: Int, y: Int, o: ByteArray) { val p = y * adim; b.position(p); b.get(o, 0, min(o.size, b.limit() - p)) }
        val sutun = IntArray(kw) { x -> r.left + min(w - 1 - ax, x * w / kw).coerceAtLeast(0) }
        val d = ((donus % 360) + 360) % 360; val yan = d == 90 || d == 270; val gw = if (yan) kh else kw; val gh = if (yan) kw else kh
        val px = IntArray(kw * kh)
        for (y in 0 until kh) { val sy = r.top + min(h - 1 - ay, y * h / kh).coerceAtLeast(0)
            satir(yb, py.rowStride, sy, y0); satir(yb, py.rowStride, sy + ay, y1); satir(ub, pu.rowStride, sy / 2, us); satir(vb, pv.rowStride, sy / 2, vs)
            for (x in 0 until kw) { val a = sutun[x] * yp + ek; val b = a + ax * yp; val cx = sutun[x] / 2
                val l = 298 * ((((y0[a].toInt() and 255) + (y0[b].toInt() and 255) + (y1[a].toInt() and 255) + (y1[b].toInt() and 255)) shr 2) - 16)
                val u = (us[cx * up + ek].toInt() and 255) - 128; val v = (vs[cx * vp + ek].toInt() and 255) - 128
                val R = ((l + 459 * v) shr 8).coerceIn(0, 255); val G = ((l - 55 * u - 136 * v) shr 8).coerceIn(0, 255); val B = ((l + 541 * u) shr 8).coerceIn(0, 255)
                val o = when (d) { 90 -> x * gw + (gw - 1 - y); 180 -> (gh - 1 - y) * gw + (gw - 1 - x); 270 -> (gh - 1 - x) * gw + y; else -> y * gw + x }
                px[o] = (255 shl 24) or (R shl 16) or (G shl 8) or B } }
        return AkKare(ms, px, gw, gh)
    }

    /** Yedek yol: zamanla kare al (yavaş ama her cihazda çalışır). */
    private fun yedek(ctx: Context, k: Klip, dur: () -> Boolean, ilerleme: (Float) -> Unit, uzun: Int, isle: (AkKare) -> Unit) {
        val r = MediaMetadataRetriever(); var W = 0; var H = 0
        try {
            r.setDataSource(ctx, Uri.parse(k.uri)); var t = k.basMs
            while (t <= k.sonMs && !dur()) {
                val b = (if (Build.VERSION.SDK_INT >= 27) r.getScaledFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST, uzun, uzun)
                    else r.getFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST)) ?: break
                val s = min(1f, uzun.toFloat() / max(b.width, b.height))
                val c = if (s < 1f) Bitmap.createScaledBitmap(b, max(16, (b.width * s / 4).roundToInt() * 4), max(16, (b.height * s / 4).roundToInt() * 4), true) else b
                if (W == 0) { W = c.width; H = c.height }
                val e = (if (c.width == W && c.height == H) c else Bitmap.createScaledBitmap(c, W, H, true)).let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) }
                isle(AkKare(t, IntArray(W * H).also { e.getPixels(it, 0, W, 0, 0, W, H) }, W, H))
                t += 80; ilerleme(((t - k.basMs).toFloat() / (k.sonMs - k.basMs).coerceAtLeast(1)).coerceIn(0f, 1f))
            }
        } finally { try { r.release() } catch (_: Exception) {} }
    }
}
