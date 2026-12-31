package app.studyo.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Cozunurluk(val ad: String, val kisa: Int)
val COZUNURLUKLER = listOf(Cozunurluk("720p", 720), Cozunurluk("1080p", 1080), Cozunurluk("2K", 1440), Cozunurluk("4K", 2160))

/** Media3 Transformer kompozisyonu. Dosyalar akış halinde okunur/yazılır; hiçbir video belleğe tümüyle alınmaz. */
object Disa {
    private fun cift(n: Int) = n + (n and 1)
    fun boyut(bicim: String, kisa: Int): Pair<Int, Int> = when (bicim) {
        "9:16" -> kisa to cift(kisa * 16 / 9)
        "1:1" -> kisa to kisa
        else -> cift(kisa * 16 / 9) to kisa
    }

    fun bitHizi(kisa: Int, kalite: Float): Int =
        ((when { kisa <= 720 -> 6_000_000; kisa <= 1080 -> 12_000_000; kisa <= 1440 -> 20_000_000; else -> 40_000_000 }) * kalite).toInt()

    fun tahminiBayt(p: Proje, kisa: Int, kalite: Float): Long = ((bitHizi(kisa, kalite) + 192_000L) * p.toplamMs / 8000.0 * 1.1).toLong()

    /** Geçici dosya + galeriye kopya için iki kat + 300 MB pay. */
    fun gerekenBos(tahmin: Long) = tahmin * 2 + 300L * 1024 * 1024

    fun ciktiDizini(ctx: Context): File = ctx.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: ctx.filesDir
    /** 4.43 KÖK NEDEN (4K'da "galeriye kaydediliyor" çok uzun sürüyordu): video önce uygulama klasörüne yazılıp bitince birkaç GB
     *  baştan sona galeriye KOPYALANIYORDU (iki kat yer + uzun bekleme). Android 11+'da video doğrudan Movies/Stüdyo'ya, gizli
     *  geçici adla (".studyo_yaziliyor_…", galeride görünmez) yazılır; bitince aynı klasörde yeniden adlandırılır (anında) ve
     *  galeriye taratılır. Yazılamazsa eski yol (uygulama klasörü + kopya) aynen çalışır. */
    fun galeriDizini(): File? = if (Build.VERSION.SDK_INT < 30) null else try {
        @Suppress("DEPRECATION")
        val d = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Stüdyo")
        d.mkdirs()
        // 4.45: uzantısız dosyayı Android Movies'e yazdırmıyordu (4.44'te hep kopya yoluna düşüyordu) → deneme dosyası .mp4
        val t = File(d, ".studyo_deneme.mp4"); t.writeBytes(ByteArray(1)); val ok = t.length() == 1L; t.delete()
        if (ok) d else null
    } catch (e: Exception) { null }
    fun bosAlan(ctx: Context): Long = try { StatFs(ciktiDizini(ctx).path).availableBytes } catch (e: Exception) { -1 }

    /** 3.48: müzik — kendi sesi olan kliplerde ve seslendirme (konuşma) sırasında otomatik kısılır (yumuşak geçişle).
     *  Önizleme (CompositionPlayer) için de geçerli: sarma (seek) anı [MuzikZarf] ile bildirilir, işleyici oradan sayar.
     *  KÖK NEDEN (3.46'da kısmıyordu): önizleme bileşimi sabit ses kullanıyordu ve seslendirme aralıkları hiç hesaba katılmıyordu. */
    private fun muzikIsleyici(p: Proje, m: Muzik, onizleme: Boolean, ofsUs: Long = 0L): AudioProcessor {
        // 5.23: zarf her zaman (başlama anı, geçiş, geri dönüş, son solma — muzikSolma); ofsUs = öğenin videodaki başlangıcı
        // 5.23: geçiş açıkken video sesi zaten süzülür; otomatik kısma (konuşma aralıkları) yalnız geçiş kapalıyken
        val bir = if (m.otoKis && !muzikCapraz(m)) konusmaAraliklari(p, sesKatmanlari = true) else emptyList()
        if (bir.isNotEmpty()) Kayit.yaz("  Müzik otomatik kısma: ${bir.size} aralık " + bir.take(6).joinToString { "${it[0] / 1000}-${it[1] / 1000}" } + (if (onizleme) " (önizleme)" else ""))
        return ZarfIsleyici(duyum(m.ses), if (bir.isEmpty()) 1f else MUZIK_KIS, bir, ofsUs, muzik = m, toplamUs = p.toplamMs * 1000)   // 5.29: kulağa göre düzey
    }
    /** 5.23: video kliplerinin sesine müzik geçişi zarfı (yoksa eski sabit düzey) — kompozisyonKur başında ayarlanır */
    private var vZarf: Muzik? = null; private var vToplamUs = 0L
    private fun klipSesIsleyici(kat0: Float, ofsMs: Long, k: Klip? = null, klipBasMs: Long = 0L, klipUzMs: Long = 0L): List<AudioProcessor> {
        val kat = duyum(kat0)   // 5.29: kulağa göre düzey
        // 5.24: klibin kendi sesinin yumuşak açılma/kısılması (çizelgedeki köşe tutamaçları); klipBasMs = klibin çizelgedeki başı
        val ek: ((Long) -> Float)? = if (k != null && (k.sesGirisMs > 0 || k.sesCikisMs > 0)) { t -> sesSolma(t - klipBasMs, klipUzMs, k.sesGirisMs, k.sesCikisMs) } else null
        return if (vZarf != null || ek != null) listOf(ZarfIsleyici(kat, 1f, emptyList(), ofsMs * 1000, video = vZarf, toplamUs = vToplamUs, ek = ek))
        else if (kat != 1f) listOf(sesIsleyici(kat)) else listOf()
    }

    /** Kısma aralıkları (çıktı zamanı, µs; sıralı ve birleşik): kendi sesi olan klipler + seslendirme (+ istenirse ses katmanları). */
    fun konusmaAraliklari(p: Proje, sesKatmanlari: Boolean): List<LongArray> {
        val ar = ArrayList<LongArray>(); var bas = 0L
        for (i in p.klipler.indices) {
            val k = p.klipler[i]; val d = p.zKlip(i).sureMs
            if (!k.foto && k.sesVar && !k.sessiz && k.ses > 0.01f) {
                val kon = KonusmaBellek.al(k.uri)   // 5.42: klipte sesin gerçekten olduğu yerler; çözülmemişse eskisi gibi bütün klip
                if (kon == null) ar += longArrayOf(bas * 1000, (bas + d) * 1000)
                else { val h = k.hiz.coerceAtLeast(0.05f)
                    for (r in kon) { val a = bas + ((r[0] - k.basMs) / h).toLong(); val b = bas + ((r[1] - k.basMs) / h).toLong()
                        if (b > bas && a < bas + d) ar += longArrayOf(a.coerceAtLeast(bas) * 1000, b.coerceAtMost(bas + d) * 1000) } }
            }
            bas += d
        }
        for (s in p.sesler) if (SesSatir.acik(s)) ar += longArrayOf(s.basMs * 1000, (s.basMs + s.sureMs) * 1000)
        if (sesKatmanlari) for (o in p.katmanlar) if (o.tur == "ses" && !o.gizli && o.ses > 0.01f && !o.otoKis) ar += longArrayOf(o.basMs * 1000, o.sonMs * 1000)
        ar.sortBy { it[0] }
        val bir = ArrayList<LongArray>()
        for (a in ar) { val s0 = bir.lastOrNull(); if (s0 != null && a[0] <= s0[1]) s0[1] = maxOf(s0[1], a[1]) else bir += a.copyOf() }
        return bir
    }

    /** ofsUs: işleyicinin ilk örneğinin çıktı zamanı (ses katmanı başladığı an; müzik için 0). */
    private class ZarfIsleyici(val kat: Float, val kis: Float, val ar: List<LongArray>, val ofsUs: Long = 0L,
                               val muzik: Muzik? = null, val toplamUs: Long = 0L, val video: Muzik? = null,
                               val ek: ((Long) -> Float)? = null) : androidx.media3.common.audio.BaseAudioProcessor() {   // 5.24 ek: sesin kendi açılma/kısılması (çıktı ms)
        private var kare = 0L; private var g = -1f
        override fun onConfigure(f: androidx.media3.common.audio.AudioProcessor.AudioFormat): androidx.media3.common.audio.AudioProcessor.AudioFormat {
            if (f.encoding != androidx.media3.common.C.ENCODING_PCM_16BIT && f.encoding != androidx.media3.common.C.ENCODING_PCM_FLOAT)
                throw androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException(f)
            return f
        }
        override fun queueInput(inp: java.nio.ByteBuffer) {
            val f = inputAudioFormat; val ch = f.channelCount.coerceAtLeast(1); val hz = f.sampleRate.coerceAtLeast(1)
            val bayt = if (f.encoding == androidx.media3.common.C.ENCODING_PCM_FLOAT) 4 else 2
            val n = inp.remaining() / (ch * bayt)
            val out = replaceOutputBuffer(n * ch * bayt)
            val yum = 1f / (0.25f * hz)     // ≈250 ms yumuşak geçiş
            var ai = 0
            for (i in 0 until n) {
                val us = ofsUs + kare * 1_000_000L / hz
                while (ai < ar.size && ar[ai][1] <= us) ai++
                val hedef = kat * (if (ai < ar.size && us >= ar[ai][0]) kis else 1f)
                if (g < 0f) g = hedef else g += (hedef - g) * yum.coerceAtMost(1f)
                val gs0 = if (muzik != null) g * muzikSolma(muzik, us / 1000, toplamUs / 1000) else if (video != null) g * videoSesKat(video, us / 1000, toplamUs / 1000) else g
                val gs = if (ek != null) gs0 * ek(us / 1000) else gs0
                for (c in 0 until ch) {
                    if (bayt == 4) out.putFloat(inp.float * gs)
                    else out.putShort((inp.short * gs).toInt().coerceIn(-32768, 32767).toShort())
                }
                kare++
            }
            out.flip()
        }
        private var surum = -1
        override fun onFlush() {
            // sarma olduysa çıktı zamanı oradan devam eder; döngü/öğe geçişindeki boşaltmada sayaç sürer
            if (surum != MuzikZarf.surum) { surum = MuzikZarf.surum; kare = (MuzikZarf.us - ofsUs).coerceAtLeast(0) * inputAudioFormat.sampleRate.coerceAtLeast(1) / 1_000_000L; g = -1f }
        }
        override fun onReset() { kare = 0L; g = -1f; surum = -1 }
    }

    private fun sesIsleyici(kat: Float) = ChannelMixingAudioProcessor().apply {
        putChannelMixingMatrix(ChannelMixingMatrix.createForConstantGain(1, 1).scaleBy(kat))
        putChannelMixingMatrix(ChannelMixingMatrix.createForConstantGain(2, 2).scaleBy(kat))
    }

    /** HDR yöntemi. Media3 görüntü hattının renk ayarını İLK klibe göre kurar; OpenGL ton eşlemesi yalnız ilk klip HDR ise
     *  devreye girer. Fotoğraf/SDR + HDR karışık projede sonraki HDR klip SDR hattına 10 bit girer ve çözücü hatası verir.
     *  Bu yüzden: 1) her HDR klip kendi çözücüsünde SDR'ye çevrilir (tüm girişler aynı renk düzeninde),
     *  2) telefon bunu desteklemezse HDR, SDR gibi okunur (her yerde çalışır; renkler biraz soluk olabilir). */
    const val HDR_COZUCU = Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_MEDIACODEC
    const val HDR_SDR_GIBI = Composition.HDR_MODE_EXPERIMENTAL_FORCE_INTERPRET_HDR_AS_SDR

    /** 5.12 (Ahmet'in isteği): kapanışta logo hep olsun — projede logo yoksa kütüphanedeki son kullanılan logo (yalnız baş harf kalmasın). */
    /** Kapanış ve abone kartının logosu: köşe logosu → bu videonun logo geçişindeki logo (5.14) → kütüphanedeki son kullanılan. */
    fun kapanisLogo(ctx: Context, p: Proje): Logo? = p.logo?.takeIf { it.yol.isNotEmpty() && File(it.yol).exists() }
        ?: p.gecis.logoYol.takeIf { it.isNotEmpty() && File(it).exists() }?.let { Logo(yol = it) }
        ?: LogoKutup.varsayilanLogo(ctx)

    /** Kapanış kartını çıktı çözünürlüğünde JPEG olarak yazar (görüntü klibi olarak eklenir). */
    fun kapanisDosyasi(ctx: Context, p: Proje, W: Int, H: Int, ad: String): File {
        val f = File(ctx.cacheDir, "$ad.jpg")
        val son = p.klipler.lastOrNull()
        val arka = if (p.kapanis.stil != "cam" || son == null) null else try {
            if (son.foto) Medya.ornekleCoz(File(Uri.parse(son.uri).path ?: ""), 1280)
            else Medya.kareTam(ctx, Uri.parse(son.uri), (son.sonMs - 40).coerceAtLeast(son.basMs), 1280)
        } catch (e: Exception) { null }
        val b = Cizim.kapanis(p.kapanis, kapanisLogo(ctx, p), W, H, arka)
        f.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
        b.recycle()
        return f
    }

    /** Projenin çıkış kare hızı: videoların en sık kare hızı (24…60). Fotoğraf, kapanış kartı ve geçiş kuyruğu da bu hızda
     *  üretilir; eskiden fotoğraflar sabit 30 fps idi, 60 fps videoyla karışınca klip sınırında kare temposu değişiyordu. */
    fun hedefKareHizi(ctx: Context, p: Proje): Int {
        val l = p.klipler.filter { !it.foto }.map { k -> if (k.kareHizi > 0f) k.kareHizi else Medya.kareHizi(ctx, Uri.parse(k.uri)) }
            .filter { it in 10f..240f }.map { Math.round(it).coerceIn(24, 60) }
        if (l.isEmpty()) return 30
        return l.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenByDescending { it.key }).first().key
    }

    /** 4.82 KÖK NEDEN (geçiş sonunda "parlama, sonra gerçek renk" — 3.38, 4.31 ve 4.81'de ters yönlerde tekrar eden sorun):
     *  Media3'ün varsayılan SDR çalışma uzayı (WORKING_COLOR_SPACE_DEFAULT) fotoğrafları sRGB → SMPTE 170M çevirir; ama dışa
     *  aktarmada bu çeviri KOŞULA bağlı: çıkış renk bilgisi İLK öğeden alınır (VideoSampleExporter: ilk öğe fotoğrafsa
     *  SDR_BT709_LIMITED, videoysa videonun kendisi). Geçiş kodu (TekTuval) fotoğrafı sabit bir varsayımla çizdiği için bir
     *  projede tutup diğerinde tutmuyordu: geçişte gelen fotoğraf çevrilmemiş (daha parlak), kendi öğesi çevrilmiş (gerçek renk).
     *  ÇÖZÜM: çalışma uzayı açıkça ORIGINAL — SDR girdiye hiçbir eğri uygulanmaz (fragment_shader_transformation_sdr_internal:
     *  ORIGINAL → inputColor). TekTuval de çevirmez (uSrgb=0) → her koşulda geçiş = gövde. Önizleme de aynı işleyiciyle kurulur
     *  → ekranda görülen = kayıt. HDR içerik etkilenmez (ORIGINAL yalnız SDR için). */
    fun renkIsleyici(): androidx.media3.effect.DefaultVideoFrameProcessor.Factory =
        androidx.media3.effect.DefaultVideoFrameProcessor.Factory.Builder()
            .setSdrWorkingColorSpace(androidx.media3.effect.DefaultVideoFrameProcessor.WORKING_COLOR_SPACE_ORIGINAL)
            .build()

    /** onizleme = true: akıcı önizleme (CompositionPlayer) için — damgalar kompozisyon zamanı, her öğenin süresi bildirilir.
     *  Dışa aktarma (false) 3.x'teki gibi kalır. */
    fun kompozisyon(ctx: Context, p: Proje, W: Int, H: Int, hdrKip: Int = HDR_COZUCU, onizleme: Boolean = false): Composition {
        ZamanKipi.onizleme = onizleme
        try { return kompozisyonKur(ctx, FragmanSecici.renklendir(p), W, H, hdrKip, onizleme) } finally { ZamanKipi.onizleme = false }   // 4.88: fragman canlı renk/vinyet
    }

    /** Üst dizideki boşluk. Dışa aktarmada eskisi gibi "gap". Akıcı önizlemede gap kare üretmez; çok girişli birleştirici
     *  bütün girişlerden kare beklediği için ilk karede kalıyordu (3.13) → önizlemede boşluk, saydam bir resimle doldurulur
     *  (birleştirici pencere dışında zaten görünmez yapar). */
    private fun dolgu(ctx: Context, b: EditedMediaItemSequence.Builder, ms: Long, onizleme: Boolean, fps: Int, W: Int, H: Int) {
        if (ms <= 0) return
        if (!onizleme) { b.addGap(ms * 1000); return }
        val f = File(ctx.cacheDir, "saydam16.png")
        if (!f.exists()) f.outputStream().use { android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        val mi = MediaItem.Builder().setUri(Uri.fromFile(f)).setMimeType(MimeTypes.IMAGE_PNG).setImageDurationMs(ms).build()
        b.addItem(EditedMediaItem.Builder(mi).setFrameRate(fps)
            .setEffects(Effects(listOf(), listOf<Effect>(Presentation.createForWidthAndHeight(W, H, Presentation.LAYOUT_STRETCH_TO_FIT)))).build())
    }

    private val sureOnbellek = HashMap<String, Long>()
    /** Önizlemede her öğenin kaynak süresi gerekir (CompositionPlayer). */
    private fun kaynakSureUs(ctx: Context, uri: String, bilinen: Long): Long {
        if (bilinen > 0) return bilinen * 1000
        val ms = sureOnbellek.getOrPut(uri) { Medya.retrieverSure(ctx, Uri.parse(uri)) }
        return if (ms > 0) ms * 1000 else 0L
    }
    private fun EditedMediaItem.Builder.sureli(ctx: Context, onizleme: Boolean, uri: String, bilinenMs: Long, enAzMs: Long): EditedMediaItem.Builder {
        if (!onizleme) return this
        val us = maxOf(kaynakSureUs(ctx, uri, bilinenMs), enAzMs * 1000)
        if (us > 0) setDurationUs(us)
        return this
    }

    private fun kompozisyonKur(ctx: Context, p: Proje, W: Int, H: Int, hdrKip: Int, onizleme: Boolean): Composition {
        vZarf = p.muzik?.takeIf { videoZarfVar(it) }; vToplamUs = p.toplamMs * 1000
        // 5.31 KÖK NEDEN: dışa aktarmada zarf işleyicileri zamanı MuzikZarf'tan alıyor; önizlemede son sarılan an kalmıştı (ör. 30 sn) →
        // kayıtta açılma/kısılma, geçiş ve müzik bitişi yanlış yerde, sesler kayıp. Dışa aktarma 0'dan sayar.
        if (!onizleme) MuzikZarf.sar(0)
        val fps = hedefKareHizi(ctx, p)
        Kayit.yaz("  Kare hızı: $fps fps")
        // 5.68: logo çizelgede kısaltılmışsa aralıklı bindirme olur; video boyunca ise eskisi gibi durağan
        val logoHep = p.logo?.let { Kaplama.logo(it, W, H) }
        val logo = logoHep?.takeIf { p.logo?.tam != false }
        // Zaman çizelgesinde aralıkla görünen öğeler (tüm kliplere ortak bitmapler)
        val zamanli = ArrayList<Triple<Yerlesim, Long, Long>>()
        val (gA, gB) = Zaman.girisAralik(p)
        val seritler = if (p.giris.acik && p.giris.reels) Reels.seritler(p.giris, W, H) else emptyList()
        if (!p.giris.reels) Cizim.giris(p.giris, W, H)?.let { zamanli += Triple(it, gA, gB) }
        if (logoHep != null && logo == null) p.logo?.let { l -> zamanli += Triple(logoHep, l.basMs, if (l.sonMs < 0) p.toplamMs + 1000 else l.sonMs) }
        // "Abone ol": kart stilinde canlı (soldan açılır, dokunulur, "Abone olundu"); klasikte eski durağan bant
        val hatKart = if (p.hatirlatici.acik && p.hatirlatici.stil != "klasik") Cizim.hatirlaticiKartSet(p.hatirlatici, W, H, kapanisLogo(ctx, p), p.kapanis.kanal) else null   // 5.15: logo yoksa logo geçişi / son kullanılan
        val (hA, hB) = Zaman.hatirlaticiAralik(p)
        if (hatKart == null) Cizim.hatirlatici(p.hatirlatici, W, H, kapanisLogo(ctx, p), p.kapanis.kanal)?.let { zamanli += Triple(it, hA, hB) }
        // 4.39: yerinde duran nesneler artık kendi bindirmesinde (giriş/çıkış/bekleme hareketi) — katmanlar() içinde
        val sabitNesneler = p.nesneler.filter { !it.gizli && !it.hareketli && !it.bagli && !it.isik }.mapNotNull { ns -> Katman.nesne(ns, W, H)?.let { ns to it } }
        // Serbest katmanlar (metin/görsel/çıkartma): bitmap bir kez çizilir, kliplere paylaştırılır
        val katmanBmp = p.katmanlar.filter { it.gorsel && !it.gizli && it.sonMs > it.basMs }.mapNotNull { o -> KatmanCizim.bitmap(o, W, H)?.let { o to it } }
        val altyazilar = if (p.altyaziStil.acik) p.altyazilar.filter { it.metin.isNotBlank() && it.sonMs > it.basMs } else emptyList()
        // 3.73: logo geçişi (baş · orta · sona yakın klip aralarında)
        val logoAnlar = p.logoGecisAnlari()
        val logoGecisBmp = if (logoAnlar.isNotEmpty()) runCatching { LogoGecis.bitmap(p.gecisLogoYol, p.gecis.logoSekil, W, H) }.getOrNull() else null
        val logoHale = if (logoGecisBmp != null) LogoGecis.hale() else null
        // 4.42: açılış efektleri — giriş logosu (büyüyerek) · büyük nokta · özet
        val girisLogoBmp = if (p.giris.logoBuyu) runCatching { LogoGecis.bitmap(p.gecisLogoYol, p.gecis.logoSekil, W, H) }.getOrNull() else null
        val girisHale = if (girisLogoBmp != null) (logoHale ?: LogoGecis.hale()) else null
        val glA = GirisEfekt.logoAralik(p)
        val efA = listOfNotNull(if (p.giris.nokta) 0L to GirisEfekt.NOKTA_MS else null, GirisEfekt.ozetAralik(p)) + GirisEfekt.fragmanEfAraliklari(p)   // 4.86: fragman bandı · iris · açılış yazısı
        if (logoGecisBmp != null) Kayit.yaz("  Logo geçişi: ${logoAnlar.size} yer ${logoAnlar.joinToString { (it / 1000).toString() + " sn" }}")

        /** [bas, bas+sure) aralığındaki klibe eklenecek zamanlı bindirmeler (klip içi saatle). */
        fun katmanlar(bas: Long, sure: Long): List<TextureOverlay> {
            val ek = ArrayList<TextureOverlay>()
            val son = bas + sure
            for ((y, a, b) in zamanli) if (a < son && b > bas) ek += ZamanliBindirme(y, bas, a, b, W, H)
            for ((ns, y) in sabitNesneler) if (ns.basMs < son && ns.sonMs > bas) ek += NesneBindirme(y, ns, bas, W, H)
            // 4.37: elektrik ışıklı (yerinde duran) kesilen nesneler — her karede görüntü + ışık
            for (ns in p.nesneler) if (!ns.gizli && ns.isik && !ns.hareketli && !ns.bagli && ns.basMs < son && ns.sonMs > bas)
                Katman.nesne(ns, W, H)?.let { y -> ek += ElektrikBindirme(y, Elektrik.kontur(y.bmp, ns.id), ns, bas, W, H) }
            if (seritler.isNotEmpty() && gA < son && gB > bas) for (sr in seritler) ek += ReelsBindirme(sr, p.giris.hareket, bas, gA, gB)
            if (p.giris.acik && p.giris.boncuk && gA < son && gB > bas) ek += BoncukBindirme(bas, gA, gB, W, H)
            for (ns in p.nesneler) if (!ns.gizli && ns.hareketli && ns.basMs < son && ns.sonMs > bas) ek += NesneKareBindirme(ns, bas, W, H)
            if (hatKart != null && hA < son && hB > bas) {
                ek += HatirlaticiBindirme(hatKart, bas, hA, hB - hA, W, H, false)
                ek += HatirlaticiBindirme(hatKart, bas, hA, hB - hA, W, H, true)
            }
            for ((o, bm) in katmanBmp) if (o.basMs < son && o.sonMs > bas) ek += KatmanBindirme(o, bm, bas, W, H)
            val satir = altyazilar.filter { it.basMs < son && it.sonMs > bas }
            if (satir.isNotEmpty()) ek += AltyaziBindirme(bas, satir, p.altyaziStil, W, H)
            if (logoGecisBmp != null && logoHale != null) {
                val buradakiler = logoAnlar.filter { t -> t - LogoGecis.ONCE < son && t - LogoGecis.ONCE + LogoGecis.SURE > bas }
                if (buradakiler.isNotEmpty()) { ek += LogoGecisBindirme(logoHale, bas, buradakiler, W, H, true); ek += LogoGecisBindirme(logoGecisBmp, bas, buradakiler, W, H, false) }
            }
            if (girisLogoBmp != null && girisHale != null && glA != null && glA.first < son && glA.second > bas) {
                ek += LogoGecisBindirme(girisHale, bas, emptyList(), W, H, true) { GirisEfekt.logoAn(p.giris, it) }
                ek += LogoGecisBindirme(girisLogoBmp, bas, emptyList(), W, H, false) { GirisEfekt.logoAn(p.giris, it) }
            }
            if (efA.any { (a, b) -> a < son && b > bas }) ek += GirisEfektBindirme(p, bas, W, H)
            return ek
        }

        val kapanisVar = p.kapanisMs > 0
        val n = p.klipler.size + if (kapanisVar) 1 else 0
        val toplam = p.toplamMs

        // ---- 3.32: TEK GÖRÜNTÜ DİZİSİ + TEK TUVAL GEÇİŞ (web Kareden Videoya yöntemi) ----
        // KÖK NEDEN 1 (3.12–3.19: göz kırpma, klip sonunda 1–2 sn geri sarıp tekrar): geçiş iki ayrı görüntü dizisi + Media3
        // çok girişli birleştiriciyle kuruluyordu; iki dizinin kareleri damgayla eşlenirken kayıyordu.
        // KÖK NEDEN 2 (3.20–3.31: ▶'da "flush()/queueInputBuffer() … Released state" çökmesi, parlama/ton farkı): geçiş, önceden
        // kodlanmış 0,8 sn'lik mp4 "parça" olarak tek diziye ayrı öğe diye konuyordu. Kısa video öğeleri fotoğraflarla
        // nöbetleşince Media3 oynatıcısı çözücüyü kullanılırken bırakıyordu (cihaz kaydı 14.11 13:29, 19:24, 20:43: parça olan
        // her kurulum çöktü, parçasız her kurulum çalıştı); parça ikinci kez kodlandığı için tonu da gövdeden farklıydı.
        // ÇÖZÜM: dizide yalnız klipler vardır (parçasız, cihazda çalışan biçim). Her klibin öğesi kendi çıkış geçişini de içerir:
        // [A: gövde + son T ms][B: T'den sonrası]. A'nın son T ms'sinde TekTuvalGecis, gelen klibin karelerini aynı GL
        // geçişinde, aynı saatle A'nın üstüne karıştırır (bkz. TekTuval.kt). Zaman çizelgesi (Proje.ortusme) değişmez.
        val ogeler = ArrayList<EditedMediaItem>()
        var bas = 0L
        var gecisAdet = 0
        val kapanisYol: String? = if (kapanisVar) kapanisDosyasi(ctx, p, W, H, if (onizleme) "kapanis_akici" else "kapanis_cikis").path else null
        for (j in 0 until n) {
            val klipMi = j < p.klipler.size
            val tam = if (klipMi) p.klipler[j].sureMs else p.kapanisMs
            val tIn = if (j > 0) p.ortusme(j - 1) else 0L
            val tOut = if (klipMi) p.ortusme(j) else 0L
            val ogeBas = bas + tIn                              // öğenin zaman çizelgesindeki başlangıcı
            val uz = (tam - tIn).coerceAtLeast(40)              // gövde + çıkış geçişi (T)
            val gec0 = Gecisler.etkiler(p.gecisAt(j - 1), if (klipMi) p.gecisAt(j) else p.gecis, uz, j > 0, j < n - 1, j == 0 && p.gecis.siyahtanAc, ogeBas, W, H, p.giris.noktaRenk)   // 4.51: nokta geçişi açılıştaki nokta renginde
            // 4.80 (A7) · 5.03: Bokeh açılışı yalnız ilk klipte (klip içi yerel zamanla; önizleme ve dışa aktarma aynı hesap)
            // 5.03: gerçek mercek bulanıklığı (LensBokeh) — eski Gauss + çizilen halkalar yerine
            val gec: List<Effect> = if (j == 0 && klipMi && p.giris.bokeh) { val bkSaat = Saat(ogeBas); val g = p.giris
                gec0 + LensBokeh.etkiler(LensCekirdek.us(g.bokehYog)) { t, kisa -> GirisEfekt.bokehR(g, bkSaat.yerelMs(t), kisa) } } else gec0
            val tekTuval: Effect? = if (tOut > 0) {
                val B = p.klipler.getOrNull(j + 1)
                // 3.82 KÖK DÜZELTME ("fotoğraf önce aydınlık başlıyor, sonra koyulaşıyor"): geçiş penceresinde gelen klip yalnız
                // kadraj/hareket + sunumla çiziliyordu; rengi (Doğal vb.), filtresi, efekti (vinyet…), keskinliği ve arka plan bulanıklığı
                // ancak geçiş bitip klibin kendi öğesi başlayınca geliyordu → geçişte ham (aydınlık), hemen sonra ayarlı (koyu) görünüyordu.
                // Artık gelen klip, kendi öğesindeki AYNI etkilerle, AYNI sırayla çizilir (bkz. parca()).
                val etk = ArrayList<androidx.media3.effect.GlEffect>()
                if (B != null) renkEtkisi(B)?.let { etk += it }
                if (B != null) etk += YuzGizleEtki.hepsi(B, 0L, 0L, dogrudan = true)   // 3.83: gelen klipte de yüzler gizli
                val hrkB = if (B != null) hareket(B, W, H, j + 1, B.sureMs, 0L, 0L, dogrudan = true) else null
                if (B == null || !hareketSonra(B)) hrkB?.let { etk += it }
                etk += Presentation.createForWidthAndHeight(W, H,
                    if (B != null && B.doldur) Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP else Presentation.LAYOUT_SCALE_TO_FIT)
                if (B != null && hareketSonra(B)) hrkB?.let { etk += it }
                if (B != null) {
                    B.renk?.keskinlik?.takeIf { it > 0.005f }?.let { etk += KeskinEtki(it) }
                    if (B.arkaBulanik > 0.01f) etk += BulanikEtki.hepsi(B.arkaBulanik)
                    etk += AnaEtki.olustur(B, W, H, j + 1, B.sureMs, 0L, 0L, dogrudan = true)   // 5.83
                    etk += ArkaEtki.olustur(B, W, H, j + 1, B.sureMs, 0L, 0L, dogrudan = true)   // 5.56
                    if (Efektler.glMi(B.efekt) && B.efektGuc > 0.001f) etk += EfektEtki(B.efekt, B.efektGuc)
                    // 5.03: gelen klibin Bokeh açılışı geçiş penceresinde başlar — tek tuvalde damga doğrudan B'nin klip içi zamanıdır (TekTuval.kt)
                    if (B.efekt == "bokeh" && B.efektGuc > 0.001f) etk += LensBokeh.etkiler(LensCekirdek.us(0.6f)) { t, kisa -> GirisEfekt.klipBokehR(B, t / 1000, kisa) }
                    EtrafBindirme.hepsi(B, W, H, j + 1, B.sureMs, 0L, 0L, dogrudan = true).let { if (it.isNotEmpty()) etk += OverlayEffect(ArrayList<TextureOverlay>(it)) }   // 5.79: kelimeler geçişte de gelmeye başlar
                }
                val tur = p.gecisAt(j).tur
                Kayit.yaz("  Geçiş ${j + 1}→${j + 2}: $tur $tOut ms, tek tuval, pencere ${ogeBas + uz - tOut}–${ogeBas + uz} ms · gelen=" +
                    (B?.let { "${it.tur} ${it.gen}x${it.yuk} ${it.kodek} hdr=${it.hdr} kaynak ${it.basMs}–${it.basMs + tOut} ms" } ?: "kapanış kartı"))
                gecisAdet++
                TekTuvalGecis(GelenTarif(
                    etiket = "${j + 1}→${j + 2}", tur = tur, gecisMs = tOut, ogeMs = uz, cizelgeBasMs = ogeBas, W = W, H = H,
                    klip = B, resimYol = if (B == null) kapanisYol else if (B.foto) Uri.parse(B.uri).path else null,
                    etkiler = etk, yazi = B?.yazi?.let { Kaplama.yazi(it, W, H) },
                    hdrCozucudeCevir = B != null && B.hdr && hdrKip == HDR_COZUCU, onizleme = onizleme))
            } else null
            ogeler += if (klipMi) parca(ctx, onizleme, p.klipler[j], W, H, logo, gec, katmanlar(ogeBas, uz), j, tam, tIn, uz, fps, ogeBas, tekTuval = tekTuval,
                bagliNesneler = p.nesneler.filter { !it.gizli && it.bagli && it.klipId == p.klipler[j].id }) else {
                val mi = MediaItem.Builder().setUri(Uri.fromFile(File(kapanisYol!!))).setMimeType(MimeTypes.IMAGE_JPEG).setImageDurationMs(uz).build()
                val v = ArrayList<Effect>()
                v += Presentation.createForWidthAndHeight(W, H, Presentation.LAYOUT_SCALE_TO_FIT)
                v += gec
                val kk = katmanlar(ogeBas, uz)
                if (kk.isNotEmpty()) v += OverlayEffect(kk)
                EditedMediaItem.Builder(mi).setFrameRate(fps).setEffects(Effects(listOf(), v)).build()
            }
            bas += tam - tOut
        }
        val diziler = ArrayList<EditedMediaItemSequence>()
        diziler += EditedMediaItemSequence.Builder(ogeler).experimentalSetForceAudioTrack(true).build()
        // ---- geçiş sesi (3.32): giden klibin sesi kendi öğesinde geçişin sonuna kadar sürer. Gelen klibin ilk T ms'sinin
        // sesi, yalnız-ses dizisiyle aynı anda çalar (müzik/seslendirme ile aynı yol); klibin gövdesi T'den devam eder.
        var sesOfsMs = 0L; var sesUzMs = 0L   // 5.23: sesOge'nin videodaki başlangıcı (zarf için) · 5.24: gelen klibin çizelge süresi
        fun sesOge(k: Klip, bas: Long, son: Long): EditedMediaItem {
            val mi = MediaItem.Builder().setUri(Uri.parse(k.uri))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(bas).setEndPositionMs(son).build()).build()
            val ap: List<AudioProcessor> = klipSesIsleyici(k.ses, sesOfsMs, k, sesOfsMs, sesUzMs)   // 5.23: müzik geçişi zarfı · 5.24: klip sesi açılma/kısılma
            return EditedMediaItem.Builder(mi).setRemoveVideo(true).sureli(ctx, onizleme, k.uri, k.kaynakSureMs, son)
                .setEffects(Effects(ap, listOf<Effect>())).build()
        }
        val sesB = EditedMediaItemSequence.Builder(listOf<EditedMediaItem>()).experimentalSetForceAudioTrack(true)
        var imB = 0L; var adB = 0
        run {
            var b0 = 0L
            for (j in p.klipler.indices) {
                val T = p.ortusme(j)
                b0 += p.klipler[j].sureMs - T          // geçişin başladığı an (zaman çizelgesi)
                if (T <= 0) continue
                val B = p.klipler.getOrNull(j + 1)
                if (B != null && !B.foto && B.sesVar && !B.sessiz) {
                    if (b0 > imB) sesB.addGap((b0 - imB) * 1000)
                    sesOfsMs = b0; sesUzMs = p.zKlip(j + 1).sureMs; sesB.addItem(sesOge(B, B.basMs, (B.basMs + T).coerceAtMost(B.sonMs))); imB = b0 + T; adB++
                }
            }
        }
        // 3.36: her yalnız-ses dizisi videonun sonuna kadar sessizlikle (gap) uzatılır. KÖK NEDEN (kayıt 15.11 00:06:42 ve 00:16:01):
        // ▶ bu dizinin bittiği andan SONRA bir yerden başlatılınca (43743 ve 21626 ms; dizi 18623'te bitiyordu) o dizinin oynatıcısı
        // "bitmiş" durumda kalıyor, ses girişi hiç oluşmuyor; Media3'ün önizleme ses karıştırıcısı bütün girişleri beklediği için
        // (PlaybackAudioGraphWrapper.processData) ses saati ilerlemiyor → konum donuyor → standart önizlemeye düşüyor (göz kırpma).
        // Baştan başlatınca sorun yoktu, çünkü dizi başta (boşlukla) girişini oluşturuyordu.
        fun EditedMediaItemSequence.Builder.sonaKadar(imlecMs: Long) = apply { if (imlecMs < toplam) addGap((toplam - imlecMs) * 1000) }
        if (adB > 0) diziler += sesB.sonaKadar(imB).build()
        Kayit.yaz("  Diziler: tek görüntü dizisi, ${ogeler.size} öğe (parça yok), tek tuval geçiş: $gecisAdet, gelen klip sesi: $adB")
        p.muzik?.let { m ->
            if (m.kaynakBasMs <= 0 && m.videoBasMs <= 0 && m.sonMs < 0) {   // eski yol (baştan, videonun başından) — değişmedi
                val mib = MediaItem.Builder().setUri(Uri.parse(m.uri))
                if (!m.dongu && m.sureMs > toplam)
                    mib.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setEndPositionMs(toplam).build())
                val e = EditedMediaItem.Builder(mib.build()).setRemoveVideo(true).sureli(ctx, onizleme, m.uri, m.sureMs, if (!m.dongu && m.sureMs > toplam) toplam else 0L)
                    .setEffects(Effects(listOf<AudioProcessor>(muzikIsleyici(p, m, onizleme)), listOf<Effect>())).build()
                if (!m.dongu && m.sureMs in 1 until toplam) Kayit.yaz("  UYARI: müzik ${m.sureMs} ms < video $toplam ms, tekrar kapalı → son ${toplam - m.sureMs} ms sessiz")
                val mb = EditedMediaItemSequence.Builder(listOf(e)).setIsLooping(m.dongu)
                if (!m.dongu && m.sureMs in 1 until toplam) mb.addGap((toplam - m.sureMs) * 1000)     // kısa müzik: sonu sessizlik (3.36)
                diziler += mb.build()
            } else {
                // 5.23 (Instagram gibi): boşluk (videoBasMs) → şarkı kaynakBasMs'den → tekrar açıksa şarkı baştan, video sonuna kadar.
                // Döngü dizi tekrarıyla değil açık öğelerle (dizi tekrarı baştaki boşluğu da tekrar ederdi).
                val d = m.sureMs.takeIf { it > 0 } ?: kaynakSureUs(ctx, m.uri, 0L) / 1000
                val mb = EditedMediaItemSequence.Builder(listOf<EditedMediaItem>()).experimentalSetForceAudioTrack(true)
                val bitis = muzikBitis(m, toplam)   // 5.24: çizelgede sağ uçtan kısaltılabilir
                var imlec = m.videoBasMs.coerceIn(0, toplam); if (imlec > 0) mb.addGap(imlec * 1000)
                var kb = m.kaynakBasMs.coerceIn(0, (d - 100).coerceAtLeast(0)); var adet = 0
                while (imlec < bitis - 50 && d > 100 && adet < 200) {
                    val dilimMs = minOf(d - kb, bitis - imlec); if (dilimMs < 50) break
                    val mi = MediaItem.Builder().setUri(Uri.parse(m.uri))
                        .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(kb).setEndPositionMs(kb + dilimMs).build()).build()
                    mb.addItem(EditedMediaItem.Builder(mi).setRemoveVideo(true).sureli(ctx, onizleme, m.uri, m.sureMs, kb + dilimMs)
                        .setEffects(Effects(listOf<AudioProcessor>(muzikIsleyici(p, m, onizleme, imlec * 1000)), listOf<Effect>())).build())
                    imlec += dilimMs; adet++; kb = 0
                    if (!m.dongu) break
                }
                Kayit.yaz("  Müzik: videoda ${m.videoBasMs} ms'den, şarkının ${m.kaynakBasMs} ms'sinden, $adet parça, geçiş=${m.gecis} ${m.gecisMs} ms, dönüş=${m.donusMs}, son solma=${m.sonSolmaMs}")
                if (adet > 0) diziler += mb.sonaKadar(imlec).build()
            }
        }
        for (sesler in SesSatir.seritler(p.sesler, toplam)) {   // 5.74: kapalı kayıtlar katılmaz; üst üste binenler ayrı dizide, birlikte duyulur
            val b = EditedMediaItemSequence.Builder(listOf<EditedMediaItem>()).experimentalSetForceAudioTrack(true)
            var imlec = 0L; var adet = 0
            for (s in sesler) {
                var bas = s.basMs; var kes = s.kesMs              // 4.82: baştan kırpılan kısım atlanır
                if (bas < imlec) { kes += imlec - bas; bas = imlec }
                val son = minOf(s.basMs + s.sureMs, toplam)
                if (son - bas < 100) continue
                if (bas > imlec) b.addGap((bas - imlec) * 1000)
                val mi = MediaItem.Builder().setUri(Uri.fromFile(File(s.calYol)))
                    .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(kes).setEndPositionMs(kes + (son - bas)).build())
                    .build()
                b.addItem(EditedMediaItem.Builder(mi).sureli(ctx, onizleme, Uri.fromFile(File(s.calYol)).toString(), 0L, kes + (son - bas))
                    .setEffects(Effects(listOf<AudioProcessor>(if (s.sesGirisMs > 0 || s.sesCikisMs > 0) ZarfIsleyici(duyum(s.ses), 1f, emptyList(), bas * 1000,
                        ek = { t -> sesSolma(t - s.basMs, s.sureMs, s.sesGirisMs, s.sesCikisMs) }) else sesIsleyici(duyum(s.ses))), listOf<Effect>())).build())   // 5.33
                imlec = son; adet++
            }
            if (adet > 0) diziler += b.sonaKadar(imlec).build()
        }
        // ---- ses katmanları: her biri ayrı dizi (baştaki boşluk + kırpılmış ses; hız ve seviye) ----
        for (o in p.katmanlar) {
            if (o.tur != "ses" || o.gizli || o.yol.isEmpty()) continue
            val bas = o.basMs.coerceIn(0, toplam); val son = o.sonMs.coerceAtMost(toplam)
            if (son - bas < 100) continue
            val hiz = o.hiz.coerceIn(0.25f, 4f)
            val kaynakSon = (o.kaynakBasMs + ((son - bas) * hiz).toLong()).let { if (o.kaynakSureMs > 0) it.coerceAtMost(o.kaynakSureMs) else it }
            if (kaynakSon - o.kaynakBasMs < 100) continue
            val mi = MediaItem.Builder().setUri(Uri.parse(o.yol))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(o.kaynakBasMs).setEndPositionMs(kaynakSon).build()).build()
            val ap = ArrayList<AudioProcessor>()
            // 5.31 KÖK NEDEN ("kaydedince ses hızlanmış, incelmiş"): önizleme ses katmanını perdeyi koruyarak hızlandırıyor (ExoPlayer hız),
            // dışa aktarma ise SpeedChangingAudioProcessor ile hızlandırıp perdeyi de yükseltiyordu. Artık Sonic: hız = hiz, perde = 1 (ses incelmez).
            if (hiz != 1f) ap += androidx.media3.common.audio.SonicAudioProcessor().apply { setSpeed(hiz); setPitch(1f) }
            // 3.52: müzik olarak eklenen ses katmanı da videoda ses/konuşma varken otomatik kısılır
            val kis = if (o.otoKis) konusmaAraliklari(p, sesKatmanlari = false) else emptyList()
            // 5.24: ses katmanının kendi açılma/kısılması (çizelgedeki köşe tutamaçları)
            // 5.32 KÖK NEDEN ("ayırdığım sesim kısılmakta inat ediyor"): ters orantı yalnız klibin kendi sesine uygulanıyordu; "Sesi ayır" ile
            // ses katmanı olan video sesi müzikle birlikte kısılmıyordu. Artık klipten ayrılan ses katmanı (klipId) da video sesi gibi davranır.
            val vz = if (o.klipId.isNotEmpty()) p.muzik?.takeIf { videoZarfVar(it) } else null
            val ekS: ((Long) -> Float)? = if (o.sesGirisMs > 0 || o.sesCikisMs > 0 || vz != null) { t ->
                sesSolma(t - o.basMs, o.sonMs - o.basMs, o.sesGirisMs, o.sesCikisMs) * (if (vz != null) videoSesKat(vz, t, p.toplamMs) else 1f) } else null
            ap += if (kis.isNotEmpty() || ekS != null) ZarfIsleyici(duyum(o.ses), if (kis.isNotEmpty()) MUZIK_KIS else 1f, kis, bas * 1000, ek = ekS) else sesIsleyici(duyum(o.ses))   // 5.29: kulağa göre
            val b = EditedMediaItemSequence.Builder(listOf<EditedMediaItem>()).experimentalSetForceAudioTrack(true)
            if (bas > 0) b.addGap(bas * 1000)
            b.addItem(EditedMediaItem.Builder(mi).setRemoveVideo(true).sureli(ctx, onizleme, o.yol, o.kaynakSureMs, kaynakSon).setEffects(Effects(ap, listOf<Effect>())).build())
            diziler += b.sonaKadar(bas + ((kaynakSon - o.kaynakBasMs) / hiz).toLong()).build()
            Kayit.yaz("  Ses katmanı: ${o.ad} ${bas}-${son} ms, hız=$hiz, ses=${o.ses}")
        }
        // ---- reels başlık efekt sesleri ----
        // 3.92: şablon yazı katmanlarının efekt sesleri de aynı dizide
        run {
            val gSes = p.giris.sesSeviye * 1.4f
            val anlar = ((if (seritler.isNotEmpty()) Reels.sesAnlari(p.giris, seritler.size, gA, gB).map { Triple(it.first, it.second, gSes) } else emptyList()) +
                KatmanCizim.sesAnlari(p).map { Triple(it.first, it.second, 0.85f) }).filter { it.first in 0 until toplam - 100 }.sortedBy { it.first }
            if (anlar.isNotEmpty()) {
                val b = EditedMediaItemSequence.Builder(listOf<EditedMediaItem>()).experimentalSetForceAudioTrack(true)
                var imlec = 0L
                for ((an, tur, svy) in anlar) {
                    if (an < imlec) continue
                    if (an > imlec) b.addGap((an - imlec) * 1000)
                    val f = Sfx.dosya(ctx, tur)
                    val sure = if (tur == "vuus") 360L else if (tur == "pop") 110L else 70L
                    b.addItem(EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(f))).sureli(ctx, onizleme, Uri.fromFile(f).toString(), 0L, sure)
                        .setEffects(Effects(listOf<AudioProcessor>(sesIsleyici(svy)), listOf<Effect>())).build())
                    imlec = an + sure
                }
                diziler += b.sonaKadar(imlec).build()
            }
        }
        return Composition.Builder(diziler).setHdrMode(hdrKip).build()
    }

    /** Klibin bir parçası: klip içinde ofsMs'den başlayan uzMs'lik kısım (tamMs: klibin ekrandaki tam süresi).
     *  Hareket/yüz kadrajı ve takip yazısı tam klibe göre hesaplanır → parçalar birbirinin kesintisiz devamıdır. */
    private fun parca(ctx: Context, onizleme: Boolean, k: Klip, W: Int, H: Int, logo: Yerlesim?, gecis: List<Effect>, zamanli: List<TextureOverlay>,
                      i: Int, tamMs: Long, ofsMs: Long, uzMs: Long, fps: Int, cizelgeBas: Long, sonEtki: List<Effect> = emptyList(), sesKapali: Boolean = false, tekTuval: Effect? = null,
                      bagliNesneler: List<Nesne> = emptyList()): EditedMediaItem {
        val mib = MediaItem.Builder().setUri(Uri.parse(k.uri))
        val klipSon = (k.basMs + ofsMs + uzMs).coerceAtMost(k.sonMs)
        if (k.foto) mib.setMimeType(MimeTypes.IMAGE_JPEG).setImageDurationMs(uzMs)
        else mib.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(k.basMs + ofsMs).setEndPositionMs(klipSon).build())
        val v = ArrayList<Effect>()
        // 3.49: renk ve ışık (önce: kaynak renklerine uygulanır) · 3.59: filtre aynı LUT'ta
        renkEtkisi(k)?.let { v += it }
        v += YuzGizleEtki.hepsi(k, cizelgeBas, ofsMs)   // 3.83: yüz gizleme — kaynak karede, kadraj/hareketten önce (yüzle birlikte hareket eder)
        val hrk = hareket(k, W, H, i, tamMs, ofsMs, cizelgeBas)   // akıllı kadraj + otomatik hareket
        if (!hareketSonra(k)) hrk?.let { v += it }
        v += Presentation.createForWidthAndHeight(W, H,
            if (k.doldur) Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP else Presentation.LAYOUT_SCALE_TO_FIT)
        if (hareketSonra(k)) hrk?.let { v += it }
        k.renk?.keskinlik?.takeIf { it > 0.005f }?.let { v += KeskinEtki(it) }   // 3.53: çıkış çözünürlüğünde keskinleştirme
        if (k.arkaBulanik > 0.01f) v += BulanikEtki.hepsi(k.arkaBulanik)   // 3.61 / 3.72: arka plan bulanık (dört geçişli, hafif karartmalı)
        v += AnaEtki.olustur(k, W, H, i, tamMs, cizelgeBas, ofsMs)   // 5.83: ana nesne sona doğru bulanıklaşıp saydamlaşır
        v += ArkaEtki.olustur(k, W, H, i, tamMs, cizelgeBas, ofsMs)   // 5.56: arkada yazı / renkli arka plan (efekt ve geçiş bunun üstüne uygulanır)
        if (Efektler.glMi(k.efekt) && k.efektGuc > 0.001f) v += EfektEtki(k.efekt, k.efektGuc)   // 3.59: efekt (vinyet, gren, sinema, parıltı, VHS)
        // 5.03: Bokeh açılış (klip efekti) — klibin ilk 3 sn'si, klip yerel zamanıyla
        if (k.efekt == "bokeh" && k.efektGuc > 0.001f) { val bSaat = Saat(cizelgeBas)
            v += LensBokeh.etkiler(LensCekirdek.us(0.6f)) { t, kisa -> GirisEfekt.klipBokehR(k, bSaat.yerelMs(t) + ofsMs, kisa) } }
        v += gecis
        // Klibin kendi yazısı/takip yazısı klibe aittir (çıkış geçişinde klip ile birlikte kaybolur); zaman çizelgesi
        // katmanları ve logo en üstte, geçişten etkilenmeden kalır.
        val kendi = ArrayList<TextureOverlay>()
        k.yazi?.let { Kaplama.yazi(it, W, H) }?.let { kendi += bindir(it, W, H) }
        if (!k.foto) k.takip?.let { t -> Katman.takipGorsel(t, W, H)?.let { kendi += TakipBindirme(k, t, it, W, H, cizelgeBas, ofsMs) { ms -> Yuz.an(k, W, H, ms.toFloat() / tamMs.coerceAtLeast(1), i, tamMs / 1000f) } } }
        kendi += EtrafBindirme.hepsi(k, W, H, i, tamMs, cizelgeBas, ofsMs)   // 5.79: başın / nesnenin etrafındaki yazılar
        // 4.12: fotoğrafa yapışık kesilen nesne — klibe ait, klibin hareketiyle (yüz turu, yakınlaşma) birlikte gider
        for (ns in bagliNesneler) if (ns.basMs < cizelgeBas + uzMs && ns.sonMs > cizelgeBas)
            Katman.nesne(ns.copy(olcek = NesneBag.tabanOlcek(ns, k, W, H) * NesneBag.payB(ns), x = 0.5f, y = 0.5f), W, H)?.let { y ->
                kendi += BagliNesneBindirme(ns, k, y.bmp, W, H, cizelgeBas, ofsMs, tamMs, i)
            }
        // 3.76: yüz turu — odaklanan kişinin etrafında öne çıkarma çizgisi ve isim kutusu (klibe ait; geçişte klip ile birlikte gider)
        if (k.turEtkin) k.yuzTur?.let { t ->
            if (t.vurgu && TurVurgu.ISIK_ACIK && t.noktalar.any { it.yb > 0f }) kendi += TurHalkaBindirme(k, W, H, cizelgeBas, ofsMs, tamMs)
            if (t.isim && t.noktalar.any { it.ad.isNotBlank() }) kendi += TurIsimBindirme(k, W, H, cizelgeBas, ofsMs, tamMs)
        }
        // 5.03: Parlak silüet efekti (yalnız fotoğraf; ana kişinin hattı bulunduysa) — klibe ait, klibin hareketiyle birlikte
        if (k.foto && k.efekt == "parlak" && k.efektGuc > 0.001f && k.parlakHat.size >= 32) kendi += ParlakBindirme(k, W, H, cizelgeBas, ofsMs, tamMs, i)
        val ust = ArrayList<TextureOverlay>()
        ust += zamanli
        logo?.let { ust += bindir(it, W, H) }
        if (tekTuval != null) {
            if (kendi.isNotEmpty()) v += OverlayEffect(kendi)
            v += tekTuval
            if (ust.isNotEmpty()) v += OverlayEffect(ust)
        } else {
            val kap = ArrayList<TextureOverlay>()
            kap += zamanli; kap += kendi
            logo?.let { kap += bindir(it, W, H) }
            if (kap.isNotEmpty()) v += OverlayEffect(kap)
        }
        v += sonEtki
        if (Duzen.isikTeshis) v += IsikOlcer("klip${i + 1}", cizelgeBas, uzMs, onizleme)   // 4.30 teşhis: öğe sınırlarında parlaklık ölçümü
        val sesli = !k.foto && k.sesVar && !k.sessiz && !sesKapali
        val a: List<AudioProcessor> = if (sesli) klipSesIsleyici(k.ses, cizelgeBas, k, cizelgeBas - ofsMs, tamMs) else listOf()   // 5.23 geçiş zarfı · 5.24 açılma/kısılma
        val b = EditedMediaItem.Builder(mib.build()).setEffects(Effects(a, v))
        if (!k.foto) b.sureli(ctx, onizleme, k.uri, k.kaynakSureMs, klipSon)
        if (k.foto) b.setFrameRate(fps)
        if (!k.foto && !sesli) b.setRemoveAudio(true)
        return b.build()
    }

    /** Klibin renk ayarı + filtresi (tek 3B LUT) — klibin kendi öğesinde ve geçişte gelen klip olarak AYNI. */
    private fun renkEtkisi(k: Klip): androidx.media3.effect.GlEffect? =
        if (k.filtreAcik) RenkLut.etki(k.renk ?: RenkAyar(), k.filtreKod, 1f)
        else k.renk?.takeIf { RenkLut.lutVar(it) }?.let { RenkLut.etki(it) }

    internal fun kodlayici(ctx: Context, kisa: Int, kalite: Float) = DefaultEncoderFactory.Builder(ctx)
        .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitHizi(kisa, kalite)).build())
        // 5.69: Media3 kaydın kodlayıcısını önizlemeden daha önemsiz işaretliyordu (importance=2000); donanım dolunca telefon önce kaydı kapatırdı. Hız ve kaliteyi etkilemez.
        .setCodecPriority(C.PRIORITY_MAX)
        .setEnableFallback(true).build()

    private fun bindir(y: Yerlesim, W: Int, H: Int): TextureOverlay = BitmapOverlay.createStaticBitmapOverlay(
        y.bmp,
        y.ayar(StaticOverlaySettings.Builder(), W, H).setAlphaScale(y.alfa).build()
    )

    /** 5.60 KÖK NEDEN (Arkada: klip hareket ederken başın üstü siyah): hareket, kareye yerleştirmeden ÖNCE kaynağın kendi tuvalinde uygulanıyor;
     *  Sığdır'da yakınlaşınca görüntünün sınırını aşan kısım orada kesiliyor, kenar bandında siyah kalıyordu. Maske ise o yerde kişi
     *  olduğunu biliyor → siyah parça kişi diye gösteriliyordu. Arkada açık ve Sığdır'da hareket, kareye yerleştirdikten sonra
     *  (bütün kare içinde) uygulanır; düzenleme önizlemesi zaten böyleydi. Diğer kliplerde sıra değişmez. */
    private fun hareketSonra(k: Klip) = !k.doldur && k.arkada?.let { (it.asil || it.ana) && it.maske.isNotEmpty() } == true

    /** Fotoğrafta yavaş yakınlaşma (%8; dikey kişi fotoğrafında yüze doğru, bkz. Yuz). Zaman damgası klibin ilk karesinden ölçülür. */
    /** tamMs: klibin ekrandaki tam süresi (geçiş dahil), basMs: bu parçanın klip içindeki başlangıcı (kuyrukta tam − T).
     *  Hareket kapalı ve kadraj ortadaysa efekt eklenmez. */
    private fun hareket(k: Klip, W: Int, H: Int, i: Int, tamMs: Long, basMs: Long, cizelgeBas: Long, dogrudan: Boolean = false): MatrixTransformation? {
        val D = tamMs / 1000f
        val sonra = hareketSonra(k); val (dw, dh) = Geometri.boyut(k, W, H)
        // yerleştirmeden sonra uygulanıyorsa kayma, görüntünün değil karenin boyuna göre yazılır
        fun matris(a: Yuz.An) = if (!sonra) Yuz.matris(a) else android.graphics.Matrix().apply { setScale(a.s, a.s); postTranslate(a.tx * dw / W, a.ty * dh / H) }
        if (!k.kenBurns) { val a = Yuz.an(k, W, H, 0f, i, D); if (Yuz.sabitMi(a)) return null; val m = matris(a); return MatrixTransformation { m } }
        val saat = Saat(cizelgeBas)
        // dogrudan = true: damga doğrudan klip içi zamandır (tek tuval geçişte gelen klip için; bkz. TekTuval.kt)
        return MatrixTransformation { t ->
            val yerel = if (dogrudan) t / 1000f else saat.yerelMs(t).toFloat()
            val f = ((basMs + yerel) / tamMs.coerceAtLeast(1)).coerceIn(0f, 1f)
            matris(Yuz.an(k, W, H, f, i, D))
        }
    }
}

/** Kaydedilen dosyayı denetler: boş/eksik/bozuk dosya "tamamlandı" sayılmaz. */
object Dogrula {
    fun dosya(ctx: Context, uri: Uri, beklenenMs: Long, beklenenBoyut: Long): String? {
        val boy = try { ctx.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L } catch (e: Exception) { -1L }
        if (boy <= 0) return "Dosya boş (0 bayt) ya da açılamadı."
        if (beklenenBoyut > 0 && boy != beklenenBoyut) return "Dosya eksik yazıldı (${Medya.mb(boy)} / ${Medya.mb(beklenenBoyut)})."
        var sure = 0L
        val ex = MediaExtractor()
        try {
            ex.setDataSource(ctx, uri, null)
            var v = false
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) v = true
                if (f.containsKey(MediaFormat.KEY_DURATION)) sure = maxOf(sure, f.getLong(MediaFormat.KEY_DURATION) / 1000)
            }
            if (!v) return "Dosyada görüntü izi yok."
        } catch (e: Exception) {
            return "Dosya okunamadı: ${e.message}"
        } finally {
            ex.release()
        }
        if (sure <= 0) sure = Medya.retrieverSure(ctx, uri)
        if (beklenenMs > 0 && sure < beklenenMs * 0.95 - 700) return "Video eksik: ${sure / 1000} sn (beklenen ${beklenenMs / 1000} sn)."
        val kare = try { Medya.kare(ctx, uri, sure / 2, 64) } catch (e: Exception) { null }
        if (kare == null) return "Videodan görüntü okunamadı."
        return null
    }
}

sealed class DisaDurum {
    object Bos : DisaDurum()
    data class Calisiyor(val yuzde: Int, val kalanSn: Long, val asama: String) : DisaDurum()
    data class Duraklatildi(val mesaj: String, val devamEdebilir: Boolean) : DisaDurum()
    data class Dogrulaniyor(val asama: String) : DisaDurum()
    data class Tamam(val uri: String, val ad: String, val boyut: Long, val sureMs: Long, val sn: Long, val not: String = "") : DisaDurum()
    data class Hata(val mesaj: String, val ayrinti: String) : DisaDurum()
}

/** Dışa aktarma ön plan hizmeti: ekran kapansa da uygulama arka plana geçse de sürer (bildirimde görünür). */
class DisaServisi : Service() {
    companion object {
        val durum = MutableStateFlow<DisaDurum>(DisaDurum.Bos)
        var sonProje: String? = null
        private const val KANAL = "disa"
        private const val NO = 7
        private const val NO_SONUC = 8

        fun baslat(ctx: Context, projeId: String, kisa: Int, kalite: Float) {
            sonProje = projeId
            durum.value = DisaDurum.Calisiyor(0, -1, "hazırlanıyor")
            val i = Intent(ctx, DisaServisi::class.java).setAction("basla").putExtra("p", projeId).putExtra("k", kisa).putExtra("q", kalite)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun devam(ctx: Context) {
            durum.value = DisaDurum.Calisiyor(0, -1, "devam ediliyor")
            ContextCompat.startForegroundService(ctx, Intent(ctx, DisaServisi::class.java).setAction("devam"))
        }

        fun komut(ctx: Context, eylem: String) {
            try { ctx.startService(Intent(ctx, DisaServisi::class.java).setAction(eylem)) } catch (e: Exception) { Kayit.hata("komut $eylem", e) }
        }

        fun sifirla(ctx: Context) {
            ctx.getSharedPreferences("disa", 0).getString("yol", null)?.let { File(it).delete() }
            ctx.getSharedPreferences("disa", 0).edit().clear().apply()
            durum.value = DisaDurum.Bos
        }

        /** Uygulama açılırken: önceki dışa aktarma sistem tarafından kesildiyse kullanıcıya söyle. */
        fun acilisKontrol(ctx: Context) {
            if (durum.value != DisaDurum.Bos) return
            val sp = ctx.getSharedPreferences("disa", 0)
            val yol = sp.getString("yol", null) ?: run {
                // süren ya da yarım iş yok: eski sürümlerden takılı kalmış "Video oluşturuluyor" bildirimi temizlenir (3.37)
                try { ctx.getSystemService(NotificationManager::class.java)?.cancel(NO) } catch (_: Exception) {}
                return
            }
            sonProje = sp.getString("proje", null)
            if (sp.getBoolean("calisiyor", false)) {
                File(yol).delete()
                sp.edit().clear().apply()
                durum.value = DisaDurum.Hata("Önceki dışa aktarma yarıda kesildi (uygulama sistem tarafından kapatıldı).",
                    "Yarım dosya silindi, bozuk video bırakılmadı. Yeniden başlat. Sık oluyorsa: Ayarlar › Uygulamalar › Stüdyo › Pil › Kısıtlamasız.")
            } else {
                val tek = sp.getBoolean("tek", false) && File(yol).exists()
                durum.value = DisaDurum.Duraklatildi("Yarım kalan bir dışa aktarma var.", tek)
            }
        }
    }

    private var transformer: Transformer? = null
    private var kilit: PowerManager.WakeLock? = null
    private val h = Handler(Looper.getMainLooper())
    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val tutucu = ProgressHolder()
    private var t0 = 0L
    private var sonBildirim = 0L
    private var sonYuzde = 0   // 4.65: kayda yazılan son %10 adımı
    private var proje: Proje? = null
    private var yol: File? = null
    private var eskiYol: File? = null
    private var beklenenMs = 0L

    private fun prefs(): SharedPreferences = getSharedPreferences("disa", 0)
    private fun nm(): NotificationManager = getSystemService(NotificationManager::class.java)!!

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "basla" -> {
                deneme = 0; bekleyeniSil()
                val onde = onPlana("Hazırlanıyor…")
                val pid = intent.getStringExtra("p")
                if (!onde) hata("Arka planda çalışma izni alınamadı; dışa aktarma başlatılmadı.", "Ön plan hizmeti reddedildi (hata kaydında ayrıntı var). Bozuk dosya oluşmaması için işlem başlatılmadı.")
                else if (pid == null) hata("Proje bulunamadı.", "") else basla(pid, intent.getIntExtra("k", 1080), intent.getFloatExtra("q", 1f), false, Disa.HDR_COZUCU)
            }
            "devam" -> {
                deneme = 0; bekleyeniSil()
                val onde = onPlana("Devam ediliyor…")
                val sp = prefs()
                val pid = sp.getString("proje", null)
                if (!onde) hata("Arka planda çalışma izni alınamadı; dışa aktarma başlatılmadı.", "Ön plan hizmeti reddedildi (hata kaydında ayrıntı var).")
                else if (pid == null) hata("Devam edilecek dışa aktarma bulunamadı.", "") else basla(pid, sp.getInt("kisa", 1080), sp.getFloat("kalite", 1f), true, sp.getInt("hdrKip", Disa.HDR_COZUCU))
            }
            "duraklat" -> duraklat()
            "iptal" -> iptal()
            else -> if (transformer == null && hazirlikIs?.isActive != true && bekleyen == null) bitir(false, null)
        }
        return START_NOT_STICKY
    }

    /** Ön plana geçer. ServiceCompat KULLANILMAZ: androidx.core, Android 15'in "mediaProcessing" türünü tanımadığı için
     *  türü siler ("type none") ve Android 15+ bunu reddeder → hizmet ön planda olmaz, ekran kapanınca uygulama dondurulur.
     *  @return ön plana geçebildiyse true */
    private fun onPlana(metin: String): Boolean {
        val n = bildirim(metin, 0, false)
        return try {
            when {
                Build.VERSION.SDK_INT >= 35 -> startForeground(NO, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
                Build.VERSION.SDK_INT >= 29 -> startForeground(NO, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                else -> startForeground(NO, n)
            }
            true
        } catch (e: Exception) {
            Kayit.hata("ön plan (mediaProcessing)", e)
            // Yedek: dataSync türü (Android 15'te de geçerli)
            try {
                if (Build.VERSION.SDK_INT >= 29) startForeground(NO, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(NO, n)
                true
            } catch (e2: Exception) {
                Kayit.hata("ön plan (dataSync)", e2); false
            }
        }
    }

    private fun bildirim(metin: String, yuzde: Int, bitti: Boolean): Notification {
        val nm = nm()
        if (nm.getNotificationChannel(KANAL) == null)
            nm.createNotificationChannel(NotificationChannel(KANAL, "Video dışa aktarma", NotificationManager.IMPORTANCE_LOW))
        val ac = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(this, KANAL)
            .setSmallIcon(if (bitti) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_sys_download)
            .setContentTitle(if (bitti) "Stüdyo" else "Video oluşturuluyor")
            .setContentText(metin).setContentIntent(ac).setOnlyAlertOnce(true).setOngoing(!bitti).setAutoCancel(bitti)
        if (!bitti) {
            b.setProgress(100, yuzde, yuzde <= 0)
            b.addAction(0, "Duraklat", PendingIntent.getService(this, 1,
                Intent(this, DisaServisi::class.java).setAction("duraklat"), PendingIntent.FLAG_IMMUTABLE))
        }
        return b.build()
    }

    private fun okunabilir(u: Uri): Boolean = try {
        contentResolver.openFileDescriptor(u, "r")?.use { true } ?: false
    } catch (e: Exception) {
        false
    }

    private var kisa = 1080
    private var kalite = 1f
    private var hdrKip = Disa.HDR_COZUCU
    /** 5.66: kodlayıcı/çözücü açılamadığı için yapılan yeniden denemeler (en çok 2) ve sırada bekleyen deneme. Sorunsuz başlayan kayıtta hiç kullanılmaz. */
    private var deneme = 0
    private var bekleyen: Runnable? = null
    private fun bekleyeniSil() { bekleyen?.let { h.removeCallbacks(it) }; bekleyen = null }

    private fun basla(pid: String, kisa: Int, kalite: Float, devam: Boolean, hdrKip: Int) {
        this.kisa = kisa; this.kalite = kalite; this.hdrKip = hdrKip
        if (transformer != null || hazirlikIs?.isActive == true) return
        val p = Depo.yukle(pid)
        if (p == null) { hata("Proje bulunamadı.", ""); return }
        if (p.klipler.isEmpty()) { hata("Projede klip yok.", ""); return }
        sonProje = pid; proje = p; beklenenMs = p.toplamMs
        val (W, H) = Disa.boyut(p.bicim, kisa)
        val galeri = Disa.galeriDizini()   // 4.43: doğrudan galeri klasörüne (kopya yok)
        val dizin = galeri ?: Disa.ciktiDizini(this)
        val tahmin = Disa.tahminiBayt(p, kisa, kalite)
        val bos = Disa.bosAlan(this)
        val gereken = if (galeri != null) tahmin + 300L * 1024 * 1024 else Disa.gerekenBos(tahmin)
        if (bos in 0 until gereken) {
            hata("Telefonda yer yetersiz.", "Gereken yaklaşık ${Medya.mb(gereken)}, boş ${Medya.mb(bos)}." +
                (if (galeri == null) " (Geçici dosya + galeriye kopya için video boyutunun iki katı yer gerekir.)" else "")); return
        }
        for (kl in p.klipler) if (!okunabilir(Uri.parse(kl.uri))) {
            hata("Bir dosyaya erişilemiyor: ${kl.ad}", "Dosya silinmiş, taşınmış ya da erişim izni kalkmış olabilir. Klibi silip yeniden ekle."); return
        }
        val sp = prefs()
        val eski = if (devam) sp.getString("yol", null)?.let { File(it) }?.takeIf { it.exists() && it.length() > 0 } else null
        // Kaldığı yerden devam (Transformer.resume) yalnız tek diziyle çalışır: müzik, seslendirme, efekt sesi ve üst üste binen geçiş yoksa
        val tek = p.muzik == null && p.sesler.isEmpty() && Gecisler.pencereler(p).isEmpty() &&
            !(p.giris.acik && p.giris.reels && p.giris.efektSes) && KatmanCizim.sesAnlari(p).isEmpty()
        val cikti = File(dizin, (if (galeri != null) ".studyo_yaziliyor_" else "studyo_") + "${System.currentTimeMillis()}.mp4")
        yol = cikti; eskiYol = eski
        sp.edit().putString("proje", pid).putInt("kisa", kisa).putFloat("kalite", kalite).putString("yol", cikti.path)
            .putBoolean("tek", tek).putBoolean("calisiyor", true).putInt("hdrKip", hdrKip).apply()
        kilit = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "studyo:disa").apply {
            setReferenceCounted(false); acquire(6 * 3600_000L)
        }
        Kayit.yaz("Dışa aktarma ${if (eski != null) "DEVAM" else "BAŞLA"}: ${p.klipler.size} klip, ${p.toplamMs / 1000} sn, ${W}x$H, " +
            "${Disa.bitHizi(kisa, kalite) / 1000} kbps, yazım=${if (galeri != null) "doğrudan galeri" else "uygulama klasörü + kopya"}, müzik=${p.muzik != null}, seslendirme=${p.sesler.size}, boş=${Medya.mb(bos)}, tahmin=${Medya.mb(tahmin)}")
        p.klipler.forEach { Kayit.yaz("  ${it.tur} ${it.ad} ${Medya.mb(it.boyutBayt)} ${it.gen}x${it.yuk} ${it.kodek} hdr=${it.hdr} ${it.basMs}-${it.sonMs}") }
        Kayit.yaz("  HDR yöntemi: " + if (hdrKip == Disa.HDR_SDR_GIBI) "SDR gibi oku (yedek)" else "çözücüde SDR'ye çevir")
        // 3.32: geçişler ana videonun içinde tek tuvalde çizilir; önceden hazırlanan parça yok
        Elektrik.olcSifirla()   // 4.45
        BindirmeOlc.sifirla(); sonYuzde = 0   // 4.65: bindirme süreleri ve %10 adım süreleri
        anaVideo(p, W, H, cikti, eski, tek)
    }

    private var hazirlikIs: kotlinx.coroutines.Job? = null

    private fun anaVideo(p: Proje, W: Int, H: Int, cikti: File, eski: File?, tek: Boolean) {
        try {
            val comp = Disa.kompozisyon(this, p, W, H, hdrKip)
            val enc = Disa.kodlayici(this, kisa, kalite)
            val tr = Transformer.Builder(this)
                .setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(enc).addListener(dinleyici)
                // Varsayılan 10 sn: büyük/4K klip geçişlerinde çözücü açılırken haksız yere "MUXING_TIMEOUT" verebiliyor.
                // 60 sn: gerçek takılmayı yine yakalar, sonsuz beklemez.
                .setMaxDelayBetweenMuxerSamplesMs(60_000)
                .setVideoFrameProcessorFactory(Disa.renkIsleyici())   // 4.82: geçiş parlaması kök nedeni (bkz. Disa.renkIsleyici)
                .build()
            transformer = tr; t0 = SystemClock.elapsedRealtime()
            if (eski != null && tek) tr.resume(comp, cikti.path, eski.path)
            else { eski?.delete(); eskiYol = null; tr.start(comp, cikti.path) }
            durum.value = DisaDurum.Calisiyor(0, -1, if (eski != null && tek) "kaldığı yerden devam" else "başladı")
            h.post(ilerleme)
        } catch (e: Exception) {
            Kayit.hata("başlatılamadı", e)
            transformer = null
            hata("Dışa aktarma başlatılamadı.", e.message ?: e.toString())
        }
    }

    private fun sureMetni(sn: Long): String = if (sn >= 3600) "${sn / 3600} sa ${sn % 3600 / 60} dk" else sureYaz(sn * 1000)

    private val ilerleme = object : Runnable {
        override fun run() {
            val tr = transformer ?: return
            val st = tr.getProgress(tutucu)
            if (st == Transformer.PROGRESS_STATE_AVAILABLE) {
                val p = tutucu.progress
                val gecen = (SystemClock.elapsedRealtime() - t0) / 1000
                val kalan = if (p >= 2) gecen * (100 - p) / p else -1
                durum.value = DisaDurum.Calisiyor(p, kalan, "kodlanıyor")
                if (p / 10 > sonYuzde / 10 && p < 100) { sonYuzde = p / 10 * 10; Kayit.yaz("  %$sonYuzde: $gecen sn · bindirmeler ${BindirmeOlc.toplamMs() / 1000} sn") }   // 4.65
                if (SystemClock.elapsedRealtime() - sonBildirim > 1500) {
                    sonBildirim = SystemClock.elapsedRealtime()
                    nm().notify(NO, bildirim("%$p" + if (kalan >= 0) " · kalan ~${sureMetni(kalan)}" else "", p, false))
                }
            }
            h.postDelayed(this, 500)
        }
    }

    private val dinleyici = object : Transformer.Listener {
        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
            h.removeCallbacks(ilerleme); transformer = null
            eskiYol?.delete(); eskiYol = null
            kaydetVeDogrula(exportResult)
        }

        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
            h.removeCallbacks(ilerleme); transformer = null
            val ad = ExportException.getErrorCodeName(exportException.errorCode)
            Kayit.hata("Dışa aktarma hatası $ad", exportException)
            yol?.delete()
            val ayrinti = "$ad: ${exportException.message ?: ""}" + (exportException.cause?.let { " · ${it.javaClass.simpleName}: ${it.message}" } ?: "")
            val p = proje
            exportException.cause?.let { c -> if (c is android.media.MediaCodec.CodecException) Kayit.yaz("  kodek: kod=${c.errorCode} geçici=${c.isTransient} tanı=${c.diagnosticInfo}") }
            val hdrVar = p?.klipler?.any { it.hdr } == true
            if (p != null && hdrVar && hdrKip == Disa.HDR_COZUCU && (ad.contains("DECOD") || ad.contains("VIDEO_FRAME_PROCESSING"))) {
                // Aynı yöntemi tekrar denemek yerine yedek HDR yöntemine geç (bir kez)
                Kayit.yaz("HDR klipte çözücü hatası → yedek yöntemle (HDR'yi SDR gibi oku) otomatik yeniden deneniyor")
                try { kilit?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}
                kilit = null
                prefs().edit().clear().apply()
                durum.value = DisaDurum.Calisiyor(0, -1, "HDR uyumlu yöntemle yeniden deneniyor")
                h.post { basla(p.id, kisa, kalite, false, Disa.HDR_SDR_GIBI) }
                return
            }
            // 5.66 KÖK NEDEN (26.12 kaydı: 8K klipler, önizleme çözücüsü iki kez düştükten 30 sn sonra kayıt açılamadı; birkaç dakika sonra aynı ayarla kaydetti):
            // telefonun video donanımı o an dolu. Aynı ayarlarla, donanım boşalsın diye beklenerek en çok iki kez daha denenir.
            if (p != null && deneme < 2 && (ad == "ERROR_CODE_ENCODER_INIT_FAILED" || ad == "ERROR_CODE_DECODER_INIT_FAILED")) {
                deneme++
                val bekle = deneme * 3000L; val eski = eskiYol?.takeIf { it.exists() && it.length() > 0 }
                Kayit.yaz("Video donanımı meşgul → ${bekle / 1000} sn sonra aynı ayarla yeniden denenecek (${deneme + 1}/3)")
                if (eski != null) prefs().edit().putString("yol", eski.path).apply()      // yarım kalan kayıt sürdürülüyorsa o dosyadan devam
                durum.value = DisaDurum.Calisiyor(0, -1, "telefonun video donanımı meşgul · yeniden deneniyor (${deneme + 1}/3)")
                bekleyen = Runnable { bekleyen = null; try { kilit?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}; kilit = null; basla(p.id, kisa, kalite, eski != null, hdrKip) }.also { h.postDelayed(it, bekle) }
                return
            }
            hata(hataMetni(ad), ayrinti)
        }
    }

    private fun hataMetni(ad: String): String = when {
        ad == "ERROR_CODE_DECODER_INIT_FAILED" || ad == "ERROR_CODE_ENCODER_INIT_FAILED" -> "Telefonun video donanımı meşgul; 3 kez denendi, açılamadı. Stüdyo'yu son uygulamalardan kapatıp aç ve önizlemeyi oynatmadan dışa aktar. Yine olmazsa daha düşük çözünürlük seç."
        ad.contains("DECOD") -> "Videolardan biri bu telefonda çözülemedi (biçim/kodek desteklenmiyor)."
        ad.contains("ENCOD") -> "Seçilen çözünürlükte video kodlayıcı açılamadı. Daha düşük bir çözünürlük seç."
        ad.contains("AUDIO") -> "Ses işlenemedi. Müzik ya da seslendirme dosyasını değiştirip dene."
        ad.contains("VIDEO_FRAME_PROCESSING") -> "Görüntü işlenemedi (efekt, yazı ya da HDR dönüştürme)."
        ad.contains("MUXING") -> "Video dosyası yazılamadı."
        ad.startsWith("ERROR_CODE_IO") -> "Bir dosya okunamadı ya da yazılamadı (silinmiş/taşınmış olabilir ya da yer bitti)."
        else -> "Video oluşturulamadı."
    }

    /** 4.43: Movies/Stüdyo'ya doğrudan yazılmış dosya — yeniden adlandır (aynı klasör, anında) + galeriye tarat. Olmazsa null (kopya yoluna düşer). */
    private fun dogrudanKaydet(f: File, ad: String, r: ExportResult): DisaDurum.Tamam? {
        val boyut = f.length()
        val hedef = File(f.parentFile, ad)
        if (!f.renameTo(hedef)) { Kayit.yaz("Doğrudan kayıt: yeniden adlandırılamadı, kopya yoluna geçiliyor"); return null }
        val kilit = java.util.concurrent.CountDownLatch(1); var uri: Uri? = null
        android.media.MediaScannerConnection.scanFile(this, arrayOf(hedef.path), arrayOf("video/mp4")) { _, u -> uri = u; kilit.countDown() }
        kilit.await(20, java.util.concurrent.TimeUnit.SECONDS)
        val u = uri ?: Uri.fromFile(hedef)
        Kayit.yaz("Doğrudan kayıt: ${hedef.path} ${Medya.mb(boyut)} (kopya yok)" + if (uri == null) " · tarama yanıt vermedi" else "")
        return DisaDurum.Tamam(u.toString(), "Movies/Stüdyo/$ad", boyut, r.durationMs, 0,
            if (hdrKip == Disa.HDR_SDR_GIBI) "HDR klipler yedek yöntemle işlendi (telefonun çözücüsü HDR→SDR çevirisini yapamadı); renkler biraz soluk görünebilir." else "")
    }

    private fun kaydetVeDogrula(r: ExportResult) {
        val f = yol ?: return
        durum.value = DisaDurum.Dogrulaniyor("Dosya doğrulanıyor ve galeriye kaydediliyor…")
        nm().notify(NO, bildirim("Doğrulanıyor…", 100, false))
        val sn = (SystemClock.elapsedRealtime() - t0) / 1000
        kapsam.launch {
            val sonuc = withContext(Dispatchers.IO) { runCatching { galeriyeKaydet(f, r) } }
            withContext(Dispatchers.IO) { f.delete() }
            sonuc.onSuccess { t ->
                prefs().edit().clear().apply()
                durum.value = t.copy(sn = sn)
                Kayit.yaz("TAMAM ${t.ad} ${Medya.mb(t.boyut)} ${t.sureMs} ms, ${sn} sn sürdü · ${Elektrik.olcMetni()}")
                Kayit.yaz("  Bindirmeler (çizim + yükleme): ${BindirmeOlc.metin()}"); BindirmeOlc.kapat()   // 4.65
                proje?.id?.let { TvYayin.ciktiKaydet(this@DisaServisi, it, t.uri, t.ad) }   // 3.73: Projeler ekranında "Televizyonda izle"
                bitir(true, "Kaydedildi: ${t.ad}")
            }.onFailure { e ->
                Kayit.hata("Kaydetme/doğrulama", e)
                hata("Video kaydedilemedi.", e.message ?: e.toString())
            }
        }
    }

    private fun galeriyeKaydet(f: File, r: ExportResult): DisaDurum.Tamam {
        Dogrula.dosya(this, Uri.fromFile(f), beklenenMs, f.length())?.let { throw IllegalStateException(it) }
        val ad = (proje?.ad ?: "Stüdyo").replace(Regex("[\\\\/:*?\"<>|]"), "_").take(60) + "_" +
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
        if (f.name.startsWith(".studyo_yaziliyor_")) dogrudanKaydet(f, ad, r)?.let { return it }   // 4.43: kopyasız
        val cv = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, ad)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Stüdyo")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                val d = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Stüdyo").apply { mkdirs() }
                @Suppress("DEPRECATION")
                put(MediaStore.Video.Media.DATA, File(d, ad).path)
            }
        }
        val koleksiyon = if (Build.VERSION.SDK_INT >= 29) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val uri = contentResolver.insert(koleksiyon, cv) ?: throw IllegalStateException("Galeride kayıt oluşturulamadı.")
        try {
            val o = contentResolver.openOutputStream(uri, "w") ?: throw IllegalStateException("Galeri dosyası açılamadı.")
            o.use { out -> f.inputStream().use { it.copyTo(out, 8 * 1024 * 1024) } }
            Dogrula.dosya(this, uri, beklenenMs, f.length())?.let { throw IllegalStateException(it) }
            if (Build.VERSION.SDK_INT >= 29)
                contentResolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            try { contentResolver.delete(uri, null, null) } catch (_: Exception) {}
            throw e
        }
        return DisaDurum.Tamam(uri.toString(), "Movies/Stüdyo/$ad", f.length(), r.durationMs, 0,
            listOfNotNull(
                if (hdrKip == Disa.HDR_SDR_GIBI) "HDR klipler yedek yöntemle işlendi (telefonun çözücüsü HDR→SDR çevirisini yapamadı); renkler biraz soluk görünebilir." else null
            ).joinToString("\n"))
    }

    private fun duraklat() {
        if (bekleyen != null) { // yeniden deneme beklenirken
            bekleyeniSil()
            prefs().edit().putBoolean("calisiyor", false).putBoolean("tek", false).apply()
            Kayit.yaz("Duraklatıldı (yeniden deneme beklenirken)")
            durum.value = DisaDurum.Duraklatildi("Duraklatıldı. Kayıt henüz başlamamıştı; devam edince baştan başlar.", false)
            bitir(false, null); return
        }
        if (transformer == null && hazirlikIs?.isActive == true) {
            hazirlikIs?.cancel(); hazirlikIs = null
            prefs().edit().putBoolean("calisiyor", false).putBoolean("tek", false).apply()
            Kayit.yaz("Duraklatıldı (geçişler hazırlanırken)")
            durum.value = DisaDurum.Duraklatildi("Duraklatıldı. Hazırlanan geçişler saklandı; devam edince kalanlardan sürer.", false)
            bitir(false, null); return
        }
        val tr = transformer ?: return
        h.removeCallbacks(ilerleme)
        try { tr.cancel() } catch (e: Exception) { Kayit.hata("duraklat", e) }
        transformer = null
        val tek = prefs().getBoolean("tek", false)
        prefs().edit().putBoolean("calisiyor", false).apply()
        Kayit.yaz("Duraklatıldı (tek dizi=$tek)")
        durum.value = DisaDurum.Duraklatildi(
            if (tek) "Duraklatıldı. Kaldığı yerden devam edebilirsin."
            else "Duraklatıldı. Müzik ya da seslendirme olan projelerde devam baştan başlar.", tek)
        bitir(false, null)
    }

    private fun iptal() {
        bekleyeniSil()
        hazirlikIs?.cancel(); hazirlikIs = null
        h.removeCallbacks(ilerleme)
        try { transformer?.cancel() } catch (_: Exception) {}
        transformer = null
        yol?.delete(); eskiYol?.delete()
        sifirla(this)
        Kayit.yaz("İptal edildi")
        bitir(false, null)
    }

    private fun hata(m: String, a: String) {
        h.removeCallbacks(ilerleme)
        transformer = null
        prefs().edit().clear().apply()
        durum.value = DisaDurum.Hata(m, a)
        Kayit.yaz("HATA (kullanıcıya): $m · $a")
        bitir(true, m)
    }

    private fun bitir(goster: Boolean, metin: String?) {
        try { kilit?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}
        kilit = null
        // 3.37: kalıcı "Video oluşturuluyor / Doğrulanıyor…" bildirimi. KÖK NEDEN [Muhtemel]: iş bitince ilerleme bildirimi
        // DETACH ile hizmetten koparılıp aynı numarayla "bitti" bildirimine güncelleniyordu; Android kısa sürede art arda gelen
        // bildirim güncellemelerini sessizce düşürüyor (ilerleme + "Doğrulanıyor" + "bitti" birkaç saniye içinde). Son güncelleme
        // düşünce kopmuş, kaldırılamayan "sürüyor" bildirimi kalıyordu. Artık ilerleme bildirimi hizmetle birlikte KALDIRILIR,
        // sonuç ayrı numarayla 1 sn sonra gösterilir (düşse bile takılı bildirim kalmaz).
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        try { nm().cancel(NO) } catch (_: Exception) {}
        if (goster && metin != null) {
            val n = bildirim(metin, 100, true)
            val yonetici = nm()
            Handler(Looper.getMainLooper()).postDelayed({ try { yonetici.cancel(NO); yonetici.notify(NO_SONUC, n) } catch (_: Exception) {} }, 1000)
        }
        stopSelf()
    }

    /** Android 15: ön plan hizmet süresi dolarsa kontrollü duraklat (dosya bozulmaz). */
    override fun onTimeout(startId: Int, fgsType: Int) {
        Kayit.yaz("Sistem süre sınırı: duraklatılıyor")
        duraklat()
    }

    override fun onDestroy() {
        h.removeCallbacks(ilerleme); bekleyeniSil()
        kapsam.cancel()
        try { kilit?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}
        super.onDestroy()
    }
}

/** 3.48: önizlemede sarma anı — müzik zarf işleyicisi boşaltıldığında (seek) çıktı zamanını buradan alır. Dışa aktarmada 0. */
object MuzikZarf {
    @Volatile var us = 0L
    @Volatile var surum = 0
    fun sar(ms: Long) { us = ms.coerceAtLeast(0) * 1000; surum++ }
}
