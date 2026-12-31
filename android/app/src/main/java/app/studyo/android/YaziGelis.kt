package app.studyo.android

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** 5.79: sırayla gelen yazının bir parçası (kelime, satır ya da fırça darbesi). bas/sure: ms. sil = true: soldan sağa yazılır; false: belirir.
 *  sinir: çizimin kapladığı yer (gölge dahil). alta: önceki parçaların altına çizilir. */
class YaziParca(val bas: Float, val sure: Float, val sil: Boolean, val sinir: RectF, val alta: Boolean = false, val ciz: (Canvas) -> Unit)

/** Parçalı yazı görseli: gen×yuk, istenirse bütünü eğik (derece). Önizleme ve dışa aktarma aynı çizimi kullanır.
 *  Hız: gelmiş parçalar bir kez çizilip biriktirilir; her karede yalnız o an gelen parça çizilir. Bir örnek tek iş parçacığında kullanılır. */
class YaziGelis(val gen: Int, val yuk: Int, private val parcalar: List<YaziParca>, private val aci: Float = 0f) {
    val toplam: Float = parcalar.maxOfOrNull { it.bas + it.sure } ?: 0f
    private fun yeni() = Bitmap.createBitmap(gen, yuk, Bitmap.Config.ARGB_8888)
    private inline fun egik(c: Canvas, f: () -> Unit) { val n = c.save(); if (aci != 0f) c.rotate(aci, gen / 2f, yuk / 2f); f(); c.restoreToCount(n) }
    private fun koy(c: Canvas, p: YaziParca, f: Float) = egik(c) {
        if (f >= 1f && !p.alta) { p.ciz(c); return@egik }
        val s = p.sinir; val kp = Paint().apply { if (!p.sil && f < 1f) alpha = (f * f * (3f - 2f * f) * 255f).roundToInt(); if (p.alta) xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OVER) }
        val n = c.saveLayer(s, kp); p.ciz(c)
        if (p.sil && f < 1f) {   // yumuşak, hafif eğik kenar soldan sağa ilerler
            val yum = s.height() * 0.22f; val x = s.left + (s.width() + yum * 2f) * f - yum; val e = s.height() * 0.18f
            c.drawRect(s, Paint().apply { shader = LinearGradient(x - yum, s.centerY() - e * 0.3f, x, s.centerY() + e * 0.3f, 0xFF000000.toInt(), 0, Shader.TileMode.CLAMP); xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        }
        c.restoreToCount(n)
    }
    /** Yazının tamamı. */
    val tam: Bitmap by lazy { yeni().also { b -> val c = Canvas(b); for (p in parcalar) koy(c, p, 1f) } }

    private var birikim: Bitmap? = null; private val gelen = HashSet<Int>(); private var son = -1f; private var tampon: Bitmap? = null
    /** ms: yazının başlangıcından beri geçen süre. ayri = true: her seferinde yeni bitmap (ekrana çizilen önizleme); false: tek tampon yeniden kullanılır (dışa aktarma). */
    @Synchronized fun kare(ms: Float, ayri: Boolean = false): Bitmap {
        if (ms >= toplam) return tam
        if (ms < son) { gelen.clear(); birikim?.eraseColor(0) }
        son = ms
        val b0 = birikim ?: yeni().also { birikim = it }; val c0 = Canvas(b0)
        for ((i, p) in parcalar.withIndex()) if (i !in gelen && ms >= p.bas + p.sure) { koy(c0, p, 1f); gelen += i }
        val o = if (ayri) yeni() else (tampon ?: yeni().also { tampon = it }).also { it.eraseColor(0) }
        val c = Canvas(o); c.drawBitmap(b0, 0f, 0f, null)
        for ((i, p) in parcalar.withIndex()) if (i !in gelen && ms > p.bas) koy(c, p, ((ms - p.bas) / p.sure.coerceAtLeast(1f)).coerceIn(0f, 1f))
        return o
    }
}

/** 5.79: kuru fırça darbesi — soldan dolu başlar, sağda incelip kıllara ayrılır (sohbette onaylanan örnek). */
object Darbe {
    /** (x, y): darbenin sol ucu, en: uzunluk, kal: en kalın yer. Her kıl kapalı bir şerittir; aynı ölçüde hep aynı biçim. */
    fun yol(x: Float, y: Float, en: Float, kal: Float): Path {
        val r = java.util.Random(5L); fun u(a: Float, b: Float) = a + (b - a) * r.nextFloat()
        val o = Path(); val n = 30; val N = 60
        for (j in 0 until n) {
            val v = (j + 0.5f) / n * 2f - 1f
            val bas = 0.004f + (1f - sqrt(max(0f, 1f - v * v * 0.96f))) * 0.035f + u(0f, 0.006f)
            val son = 1f - (0.01f + 0.30f * r.nextFloat().pow(1.6f)) * (0.35f + kotlin.math.abs(v) * 0.85f)
            val kop = if (r.nextFloat() < 0.45f) List(2) { u(0.5f, 0.9f) to u(0.02f, 0.07f) } else emptyList()
            val px = FloatArray(N + 1); val py = FloatArray(N + 1); val pk = FloatArray(N + 1); var m = 0
            fun kapat() { if (m > 2) {
                fun e(i: Int) = min(1f, min(i, m - 1 - i) / 3f + 0.15f)
                o.moveTo(px[0], py[0] - pk[0] * e(0)); for (i in 1 until m) o.lineTo(px[i], py[i] - pk[i] * e(i))
                for (i in m - 1 downTo 0) o.lineTo(px[i], py[i] + pk[i] * e(i)); o.close() }; m = 0 }
            for (i in 0..N) { val t = bas + (son - bas) * i / N
                if (kop.any { t > it.first && t < it.first + it.second }) { kapat(); continue }
                px[m] = x + t * en; py[m] = y + en * 0.075f * (sin((1f - t) * PI.toFloat() * 0.55f) - 0.98f) + v * kal * 0.5f * (1f - 0.66f * t.pow(1.5f)) * (0.72f + 0.28f * min(1f, t / 0.06f))
                pk[m] = kal / n * (0.86f - 0.40f * t); m++ }
            kapat()
        }
        return o
    }
}

/** 5.79: yeni "Akan" — Yesteryear, hafif yukarı eğik, satırlar kenetli, altta fırça darbesi; istenirse yazılarak gelir. Arkada ve Takip aynı çizimi kullanır. */
object AkanCiz {
    const val ACI = -7f
    private const val ARA = 0.80f       // satır aralığı (punto)
    private const val KAY = 0.12f       // alt satırın sağa kayması (en uzun satırın oranı)
    /** fs: punto. en verilirse yazı o ene sığacak en büyük puntoyla çizilir (tavan: fs). */
    fun kur(sat: List<String>, fs0: Float, en: Float?, renk: Int, darbeRenk: Int, darbe: Boolean, yazil: Boolean, golge: Float, golgeRenk: Int, enBoy: Float = Float.MAX_VALUE): YaziGelis? {
        if (sat.isEmpty()) return null
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Yazilar.yesteryear; color = renk; textSize = 100f }
        val r = android.graphics.Rect(); class S(val s: String, val sol: Float, val sag: Float)
        val l = sat.map { p.getTextBounds(it, 0, it.length, r); S(it, r.left / 100f, r.right / 100f) }
        val uzun = l.maxOf { it.sag - it.sol }.coerceAtLeast(0.1f); val kay = uzun * KAY
        val tumEn = l.withIndex().maxOf { (i, s) -> i * kay + s.sag - s.sol } + if (darbe) 0.1f * uzun else 0f
        val tumBoy = 0.78f + (l.size - 1) * ARA + if (darbe) 0.62f else 0.28f
        var fs = if (en != null) min(fs0, en / tumEn) else fs0
        if (fs * tumBoy > enBoy) fs = enBoy / tumBoy
        val pay = fs * 0.34f; val g = tumEn * fs + pay * 2; val y = tumBoy * fs + pay * 2
        val a = Math.toRadians(kotlin.math.abs(ACI).toDouble()); val gw = (g * kotlin.math.cos(a) + y * sin(a)).toFloat(); val yh = (y * kotlin.math.cos(a) + g * sin(a)).toFloat()
        val ox = (gw - g) / 2f + pay; val oy = (yh - y) / 2f + pay
        p.textSize = fs; if (golge > 0.02f) p.setShadowLayer(fs * 0.12f, 0f, fs * 0.05f, golgeRenk)
        val parca = ArrayList<YaziParca>(); var t = 0f
        for ((i, s) in l.withIndex()) {
            val x = ox + i * kay * fs; val tb = oy + (0.78f + i * ARA) * fs; val sure = if (yazil) (90f + 45f * s.s.length).coerceIn(220f, 620f) else 1f
            parca += YaziParca(if (yazil) t else 0f, sure, true, RectF(x - pay, tb - fs * 1.1f, x + (s.sag - s.sol) * fs + pay, tb + fs * 0.62f)) { c -> c.drawText(s.s, x - s.sol * fs, tb, p) }
            t += sure * 0.9f
        }
        if (darbe) {
            val son = l.last(); val i = l.lastIndex; val x = ox + i * kay * fs - 0.02f * fs; val w = max((son.sag - son.sol) * 1.06f, uzun * 0.7f) * fs; val yy = oy + (0.78f + i * ARA + 0.44f) * fs
            val yol = Darbe.yol(x, yy, w, fs * 0.15f)
            val q = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darbeRenk; if (golge > 0.02f) setShadowLayer(fs * 0.08f, 0f, fs * 0.03f, golgeRenk) }
            parca += YaziParca(if (yazil) t else 0f, if (yazil) 320f else 1f, true, RectF(x - pay, yy - fs * 0.4f - w * 0.08f, x + w + pay, yy + fs * 0.4f), alta = true) { c -> c.drawPath(yol, q) }
        }
        return YaziGelis(kotlin.math.ceil(gw).toInt().coerceIn(2, 4000), kotlin.math.ceil(yh).toInt().coerceIn(2, 4000), parca, ACI)
    }
}
