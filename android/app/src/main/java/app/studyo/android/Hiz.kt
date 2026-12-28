package app.studyo.android

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 3.70: klip hızı. KÖK TASARIM: hız zaman çizgisine hesap olarak girmez (geçiş, katman, takip, dışa aktarma ve akıcı önizleme
 *  klip süresini her yerde kendi hesaplıyor; araya hız çarpanı sokmak titreme/kayma riskidir). Bunun yerine klibin seçili aralığı
 *  Media3'ün ses+görüntü birlikte hız etkisiyle (Effects.createExperimentalSpeedChangingEffect) BİR KEZ yeni dosyaya işlenir;
 *  sonra her yer onu normal bir klip olarak görür. Özgün dosya silinmez (1× = geri döner). */
object HizIsleyici {
    val HIZLAR = listOf(0.25f, 0.5f, 0.75f, 1f, 1.5f, 2f, 3f, 4f)
    fun yaz(h: Float): String = (if (h == h.toInt().toFloat()) h.toInt().toString() else h.toString().replace('.', ',')) + "×"

    /** 4.72: don = saat yönünde döndürme (0/90/180/270); sonMs < 0 = dosyanın tamamı (kırpma yok); hiz = 1 → hız etkisi eklenmez.
     *  5.70 KÖK NEDEN ("Döndürülemedi: Codec exception … width=7680"): yalnız döndürmede bile görüntü baştan H.264'e kodlanıyordu; telefon 8K H.264 kodlayamıyor.
     *  Yalnız döndürmede görüntü artık YENİDEN KODLANMAZ: dosyaya "şu yöne çevir" bilgisi yazılır (telefonun dikey çekimleri de böyle saklanır) → kalite kaybı yok, saniyeler sürer.
     *  Olmazsa (alışılmadık dosya) ve hız değişiminde yeniden kodlanır; kısa kenar en çok 2160 olur (dışa aktarma da en çok 4K). */
    suspend fun isle(ctx: Context, uri: String, basMs: Long, sonMs: Long, hiz: Float, sesli: Boolean, don: Int = 0, ilerle: (Int) -> Unit): File {
        val yalnizDon = kotlin.math.abs(hiz - 1f) <= 0.001f && sonMs < 0 && don % 360 != 0
        if (yalnizDon) {
            val (boyut, bos) = withContext(Dispatchers.IO) {
                (runCatching { ctx.contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.use { it.statSize } }.getOrNull() ?: 0L) to Depo.dizin("hiz").usableSpace }
            if (boyut > 0 && bos < boyut + 300_000_000L) throw java.io.IOException("yer yetersiz · ${Medya.mb(boyut + 300_000_000L)} boş alan gerekir")
            try { return kodla(ctx, uri, basMs, sonMs, hiz, sesli, don, true, ilerle) }
            catch (e: ExportException) { Kayit.hata("kodlamadan döndürme olmadı, yeniden kodlanacak", e) }
        }
        return kodla(ctx, uri, basMs, sonMs, hiz, sesli, don, false, ilerle)
    }

    /** Uzun kodek dökümü yerine kısa, anlaşılır neden (ayrıntı hata kaydında durur). */
    fun neden(e: Throwable?): String = when {
        e is ExportException -> { val ad = ExportException.getErrorCodeName(e.errorCode).removePrefix("ERROR_CODE_")
            if (ad.startsWith("ENCOD") || ad.startsWith("DECOD")) "telefonun video donanımı bu videoyu işleyemedi ($ad). Stüdyo'yu kapatıp açıp yeniden dene." else "video işlenemedi ($ad)" }
        else -> e?.message ?: e?.javaClass?.simpleName ?: "bilinmeyen hata"
    }

    private suspend fun kodla(ctx: Context, uri: String, basMs: Long, sonMs: Long, hiz: Float, sesli: Boolean, don: Int, kodlamadan: Boolean, ilerle: (Int) -> Unit): File =
        withContext(Dispatchers.Main) {
            val kisa = if (kodlamadan) 0 else withContext(Dispatchers.IO) { Medya.incele(ctx, Uri.parse(uri)).let { minOf(it.gen, it.yuk) } }
            val cikti = File(Depo.dizin("hiz"), yeniId() + ".mp4")
            val mib = MediaItem.Builder().setUri(Uri.parse(uri))
            if (sonMs >= 0) mib.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(basMs).setEndPositionMs(sonMs).build())
            val mi = mib.build()
            val hizli = kotlin.math.abs(hiz - 1f) > 0.001f
            val etki = if (hizli) Effects.createExperimentalSpeedChangingEffect(SabitHiz(hiz.coerceIn(0.25f, 4f))) else null
            val sesler: List<AudioProcessor> = if (sesli && etki != null) listOf(etki.first) else listOf()
            val goruntu = ArrayList<Effect>()
            if (etki != null) goruntu += etki.second
            val d = ((don % 360) + 360) % 360
            // Media3 açıyı saat yönünün tersine alır: saat yönünde d derece = 360 - d
            if (d != 0) goruntu += ScaleAndRotateTransformation.Builder().setRotationDegrees((360 - d).toFloat()).build()
            if (kisa > 2160) goruntu += Presentation.createForShortSide(2160)
            val eb = EditedMediaItem.Builder(mi).setEffects(Effects(sesler, goruntu))
            if (!sesli) eb.setRemoveAudio(true)
            val comp = Composition.Builder(listOf(EditedMediaItemSequence.Builder(listOf(eb.build())).build()))
                .setHdrMode(if (kodlamadan) Composition.HDR_MODE_KEEP_HDR else Disa.HDR_COZUCU).build()
            Kayit.yaz("Hız: ${yaz(hiz)} döndürme=$d° $basMs-$sonMs ms ses=$sesli ${if (kodlamadan) "kodlamadan" else "yeniden kodlanır, kısa kenar $kisa"} → ${cikti.name}")
            suspendCancellableCoroutine { c ->
                val h = Handler(Looper.getMainLooper())
                val tutucu = ProgressHolder()
                var tr: Transformer? = null
                val izle = object : Runnable {
                    override fun run() {
                        val t = tr ?: return
                        if (t.getProgress(tutucu) == Transformer.PROGRESS_STATE_AVAILABLE) ilerle(tutucu.progress)
                        h.postDelayed(this, 500)
                    }
                }
                val t = Transformer.Builder(ctx)
                    .also { if (!kodlamadan) it.setVideoMimeType(MimeTypes.VIDEO_H264) }.setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            h.removeCallbacks(izle); if (c.isActive) c.resume(cikti)
                        }
                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            h.removeCallbacks(izle); cikti.delete()
                            if (c.isActive) c.resumeWithException(exportException)
                        }
                    }).build()
                tr = t
                c.invokeOnCancellation { h.post { h.removeCallbacks(izle); try { t.cancel() } catch (_: Exception) {}; cikti.delete() } }
                t.start(comp, cikti.path)
                h.post(izle)
            }
        }
}

/** 4.72: fotoğraf döndürme — döndürülmüş kopya uygulama klasörüne yazılır (özgün dosyaya dokunulmaz). */
object DondurIsleyici {
    private fun ac(ctx: Context, uri: String): java.io.InputStream {
        val u = Uri.parse(uri)
        return if (u.scheme == null || u.scheme == "file") java.io.FileInputStream(u.path ?: uri) else ctx.contentResolver.openInputStream(u) ?: error("fotoğraf açılamadı")
    }
    /** @return (döndürülmüş dosyanın uri'si, genişlik, yükseklik) */
    fun foto(ctx: Context, uri: String, derece: Int): Triple<String, Int, Int> {
        val b = ac(ctx, uri).use { android.graphics.BitmapFactory.decodeStream(it) } ?: error("fotoğraf okunamadı")
        val m = android.graphics.Matrix().apply { postRotate(derece.toFloat()) }   // Android tuvalinde artı açı = saat yönü
        val r = android.graphics.Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
        val f = File(Depo.dizin("foto"), yeniId() + "_d$derece.jpg")
        f.outputStream().use { r.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it) }
        val w = r.width; val h = r.height
        if (r !== b) b.recycle()
        r.recycle()
        Kayit.yaz("Fotoğraf döndürüldü: $derece° → ${f.name} ${w}x$h")
        return Triple(Uri.fromFile(f).toString(), w, h)
    }
    /** özgüne dönerken: dosyanın kendisi ve ölçüsü */
    fun olcu(ctx: Context, uri: String): Triple<String, Int, Int> {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ac(ctx, uri).use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
        return Triple(uri, o.outWidth.coerceAtLeast(1), o.outHeight.coerceAtLeast(1))
    }
}
