package app.studyo.android

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.Random
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** 5.64: "Çörtük Elmalar" filminin sesleri — Supertonic 3 (Supertone Inc.; kod MIT, model OpenRAIL-M; ücretsiz, telefonda çalışır).
 *  Uygulamada zaten bulunan ONNX Runtime üstünde doğrudan çalışır; sherpa-onnx (DFKI sesi) ve kişi kesme motoru değişmedi. */
class FilmSesi(d: File) : AutoCloseable {
    /** ince: çocuk sesi filmde 1,17 kat inceltildi. hiz: filmdeki temel hız (1× = filmdeki gibi). */
    class Ses(val kod: String, val ad: String, val no: Int, val hiz: Float = 1f, val ince: Float = 1f)
    companion object {
        const val SR = 44100
        val SESLER = listOf(Ses("anlatici", "Anlatıcı", 6, 0.90f), Ses("esnaf", "Esnaf", 8, 1.04f), Ses("cocuk", "Çocuk", 1, 0.95f, 1.17f),
            Ses("k1", "Kadın 1", 0), Ses("k2", "Kadın 2", 1), Ses("k3", "Kadın 3", 2), Ses("k4", "Kadın 4", 3), Ses("k5", "Kadın 5", 4),
            Ses("e1", "Erkek 1", 5), Ses("e2", "Erkek 2", 7), Ses("e3", "Erkek 3", 9))
        fun bul(kod: String) = SESLER.firstOrNull { it.kod == kod }
        /** Okur deposundaki dosyalar (ad → bayt); iki uygulama aynı kaynağı kullanır. */
        val DOSYALAR = listOf("st3-duration_predictor.onnx" to 3700147L, "st3-text_encoder.onnx" to 36416150L, "st3-vector_estimator.onnx" to 78400833L,
            "st3-vocoder.onnx" to 25991073L, "st3-voice.bin" to 517168L, "st3-indexer.bin" to 262144L)
        val ADRESLER = listOf("https://aaskinkk-cloud.github.io/okur/ses/", "https://raw.githubusercontent.com/aaskinkk-cloud/okur/main/ses/")
        fun hazir(d: File) = DOSYALAR.all { (a, n) -> File(d, a).length() == n }
        private const val HOP = 512 * 6
        private const val KANAL = 144
    }
    private val ort = OrtEnvironment.getEnvironment()
    private fun ac(f: File): OrtSession = OrtSession.SessionOptions().use { s ->
        s.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT); s.setIntraOpNumThreads((Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4))
        ort.createSession(f.path, s) }
    private val sure = ac(File(d, "st3-duration_predictor.onnx")); private val metinK = ac(File(d, "st3-text_encoder.onnx"))
    private val tahmin = ac(File(d, "st3-vector_estimator.onnx")); private val vokoder = ac(File(d, "st3-vocoder.onnx"))
    private val harf = ByteBuffer.wrap(File(d, "st3-indexer.bin").readBytes()).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().let { b -> IntArray(b.remaining()).also { b.get(it) } }
    private val stil = ByteBuffer.wrap(File(d, "st3-voice.bin").readBytes()).order(ByteOrder.LITTLE_ENDIAN).let { it.position(48); it.slice().order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer() }.let { b -> FloatArray(b.remaining()).also { b.get(it) } }
    private val rast = Random()

    private fun t(x: FloatArray, vararg s: Long): OnnxTensor = OnnxTensor.createTensor(ort, FloatBuffer.wrap(x), s)
    private fun OrtSession.Result.dizi(): FloatArray { val b = (get(0) as OnnxTensor).floatBuffer; return FloatArray(b.remaining()).also { b.get(it) } }

    /** Tek cümle → mono ses (44,1 kHz). hiz: okuma hızı, ton: perde (1 = doğal), adim: kalite (8 hızlı, 16 filmdeki). devam() false olursa null. */
    fun oku(cumle: String, ses: Ses, hiz: Float, ton: Float, adim: Int, devam: () -> Boolean = { true }): FloatArray? {
        val m = OkunusTr.hazirla(cumle); if (m.isEmpty()) return FloatArray(0)
        val k = ses.ince * ton; val h = ses.hiz * hiz / k
        val ids = LongArray(m.length) { i -> m[i].code.let { u -> if (u < harf.size) harf[u].toLong() else 0L } }; val n = ids.size.toLong()
        val ac = ArrayList<AutoCloseable>(); fun <T : AutoCloseable> T.tut(): T { ac += this; return this }
        try {
            val a = 50 * 256; val b = 8 * 16
            val ttl = t(stil.copyOfRange(ses.no * a, ses.no * a + a), 1, 50, 256).tut(); val dp = t(stil.copyOfRange(10 * a + ses.no * b, 10 * a + ses.no * b + b), 1, 8, 16).tut()
            val tm = t(FloatArray(ids.size) { 1f }, 1, 1, n).tut(); val ti = OnnxTensor.createTensor(ort, LongBuffer.wrap(ids), longArrayOf(1, n)).tut()
            val sn = max(0.1f, sure.run(mapOf("text_ids" to ti, "style_dp" to dp, "text_mask" to tm)).use { it.dizi()[0] } / h)
            val emb = metinK.run(mapOf("text_ids" to ti, "style_ttl" to ttl, "text_mask" to tm)).tut().get(0) as OnnxTensor
            val wn = max(1, (sn * SR).toInt()); val l = ceil(wn / HOP.toDouble()).toInt()
            val lm = t(FloatArray(l) { 1f }, 1, 1, l.toLong()).tut(); val top = t(floatArrayOf(adim.toFloat()), 1).tut()
            var x = FloatArray(KANAL * l) { rast.nextGaussian().toFloat() }
            for (i in 0 until adim) { if (!devam()) return null
                t(x, 1, KANAL.toLong(), l.toLong()).use { g -> t(floatArrayOf(i.toFloat()), 1).use { cs ->
                    x = tahmin.run(mapOf("noisy_latent" to g, "text_emb" to emb, "style_ttl" to ttl, "latent_mask" to lm, "text_mask" to tm, "current_step" to cs, "total_step" to top)).use { it.dizi() } } } }
            if (!devam()) return null
            val w = t(x, 1, KANAL.toLong(), l.toLong()).use { g -> vokoder.run(mapOf("latent" to g)).use { it.dizi() } }
            var y = if (w.size > wn) w.copyOf(wn) else w
            if (k != 1f) { val w0 = y; y = FloatArray((w0.size / k).toInt()) { i -> val q = i * k; val j = q.toInt(); val f = q - j; w0[min(j, w0.size - 1)] * (1 - f) + (if (j + 1 < w0.size) w0[j + 1] else 0f) * f } }
            /* bütün cümleler aynı yükseklikte (filmdeki gibi), tepe taşmaz */
            var tp = 0.0; var c = 0; var tepe = 0f; for (v in y) { val q = kotlin.math.abs(v); if (q > .01f) { tp += q.toDouble().pow(2); c++ }; if (q > tepe) tepe = q }
            if (c > 0) { val g = min(min(4f, (.13 / sqrt(tp / c)).toFloat()), .97f / tepe); for (i in y.indices) y[i] *= g }
            return y
        } finally { ac.asReversed().forEach { try { it.close() } catch (_: Throwable) {} } }
    }
    override fun close() { sure.close(); metinK.close(); tahmin.close(); vokoder.close() }
}
