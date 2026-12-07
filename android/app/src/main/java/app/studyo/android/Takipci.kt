package app.studyo.android

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Videoda bir noktayı kare kare izler. Video belleğe alınmaz: kareler küçük gruplar halinde çözülür, küçültülüp gri tona çevrilir.
 *
 *  4.95 — After Effects nokta izleyicisinin (Track Point) mantığı:
 *  • Özellik bölgesi (feature region) = noktanın çevresindeki yama; arama bölgesi (search region) = beklenen konum çevresi.
 *  • Eşleme: sıfır ortalamalı normalize çapraz korelasyon (ZNCC). Işık/parlaklık değişimine dayanıklıdır ve 0…1 arası
 *    bir GÜVEN değeri verir (AE'deki "confidence"). Güven düşükse kare kayıp sayılır, nokta tahminle sürer.
 *  • Hareket tahmini: arama bölgesi son hızla öngörülen yere ortalanır (hızlı el hareketinde nokta kaçmaz).
 *  • Kaba → ince: yarım çözünürlükte geniş arama, tam çözünürlükte ±3 piksel inceltme, parabolle alt piksel konum.
 *  • Uyarlama ("Adapt feature"): güven yüksekse şablon yavaşça güncellenir (dönme/ölçek değişimine uyum); ilk şablon
 *    da saklanır ve onunla eşleşme iyiyse ona dönülür — uzun izlemelerde biriken kayma (drift) böylece sıfırlanır.
 *  • Dokusuz (düz renk) yere dokunulduysa özellik bölgesi büyütülür (AE'de kullanıcının kutuyu büyütmesi). */
object Takipci {
    private const val GEN = 480
    private const val KABUL = 0.55f      // bu güvenin altı = kayıp
    private const val UYARLA = 0.80f     // bu güvenin üstü = şablonu güncelle
    private const val CAPA = 0.72f       // ilk şablon bu güvenle bulunursa ona dönülür (kayma düzeltme)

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

    /** Yarım çözünürlük (2×2 ortalama) — kaba arama katmanı. */
    private fun yarim(g: Gri): Gri {
        val w = g.w / 2; val h = g.h / 2
        val o = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) { val i = 2 * y * g.w + 2 * x; o[y * w + x] = (g.v[i] + g.v[i + 1] + g.v[i + g.w] + g.v[i + g.w + 1]) * 0.25f }
        return Gri(w, h, o)
    }

    private fun icinde(g: Gri, cx: Int, cy: Int, r: Int) = cx - r >= 0 && cy - r >= 0 && cx + r < g.w && cy + r < g.h

    /** Sıfır ortalamalı, birim uzunluklu şablon; dokusuzsa (std küçük) null. */
    private fun sablonAl(g: Gri, cx: Int, cy: Int, r: Int): FloatArray? {
        if (!icinde(g, cx, cy, r)) return null
        val n = 2 * r + 1
        val o = FloatArray(n * n)
        var ort = 0f
        for (j in 0 until n) for (i in 0 until n) { val v = g.v[(cy - r + j) * g.w + (cx - r + i)]; o[j * n + i] = v; ort += v }
        ort /= o.size
        var kare = 0f
        for (i in o.indices) { o[i] -= ort; kare += o[i] * o[i] }
        val norm = sqrt(kare)
        if (norm / sqrt(o.size.toFloat()) < 1.5f) return null
        for (i in o.indices) o[i] /= norm
        return o
    }

    private fun birimle(t: FloatArray) {
        var ort = 0f; for (v in t) ort += v; ort /= t.size
        var kare = 0f; for (i in t.indices) { t[i] -= ort; kare += t[i] * t[i] }
        val n = sqrt(kare).coerceAtLeast(1e-6f); for (i in t.indices) t[i] /= n
    }

    /** ZNCC: −1…1 (1 = birebir). Şablon birim ve sıfır ortalamalı olduğundan pencerenin yalnız varyansı gerekir. */
    private fun zncc(g: Gri, t: FloatArray, cx: Int, cy: Int, r: Int): Float {
        if (!icinde(g, cx, cy, r)) return -1f
        val n = 2 * r + 1
        var top = 0f; var kare = 0f; var nokta = 0f
        for (j in 0 until n) {
            val sat = (cy - r + j) * g.w + (cx - r); val ts = j * n
            for (i in 0 until n) { val v = g.v[sat + i]; top += v; kare += v * v; nokta += v * t[ts + i] }
        }
        val varyans = kare - top * top / (n * n)
        if (varyans < 1e-3f) return -1f
        return nokta / sqrt(varyans)
    }

    /** (cx, cy) çevresinde ±a ızgara arama; en iyi (x, y, skor). */
    private fun ara(g: Gri, t: FloatArray, cx: Int, cy: Int, r: Int, a: Int): Triple<Int, Int, Float> {
        var en = -2f; var bx = cx; var by = cy
        for (y in max(r, cy - a)..min(g.h - r - 1, cy + a)) for (x in max(r, cx - a)..min(g.w - r - 1, cx + a)) {
            val f = zncc(g, t, x, y, r); if (f > en) { en = f; bx = x; by = y }
        }
        return Triple(bx, by, en)
    }

    /** Skor tepesine parabol uydur: alt piksel kayma (−0,5…0,5). */
    private fun altPiksel(g: Gri, t: FloatArray, x: Int, y: Int, r: Int, c0: Float): Pair<Float, Float> {
        val l = zncc(g, t, x - 1, y, r); val rr = zncc(g, t, x + 1, y, r); val u = zncc(g, t, x, y - 1, r); val d = zncc(g, t, x, y + 1, r)
        val px = l + rr - 2 * c0; val py = u + d - 2 * c0
        val ox = if (l > -1f && rr > -1f && px < -1e-4f) (0.5f * (l - rr) / px).coerceIn(-0.5f, 0.5f) else 0f
        val oy = if (u > -1f && d > -1f && py < -1e-4f) (0.5f * (u - d) / py).coerceIn(-0.5f, 0.5f) else 0f
        return ox to oy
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
            var sablon: FloatArray? = null      // uyarlanan şablon (tam çözünürlük)
            var sablon2: FloatArray? = null     // uyarlanan şablon (yarım çözünürlük)
            var capa: FloatArray? = null        // ilk şablon (kayma düzeltme)
            var R = 10; var R2 = 5
            var fx = 0f; var fy = 0f            // alt piksel konum (tam çözünürlük)
            var vx = 0f; var vy = 0f            // kare başına hız (tahmin)
            var kayip = 0
            var sonIyi = 0
            var kayipMs = 0L
            var oncekiMs = -1L
            fun bitti() = kayipMs >= 700   // ≈0,7 sn kayıp = nesne/sahne bitti → izleme orada biter (3.42)

            fun isle(b: Bitmap, ms: Long) {
                val dondur = (b.height > b.width) != dikeyGoster && k.gen != k.yuk
                val g = griYap(b, donus, dondur)
                val g2 = yarim(g)
                if (sablon == null) {
                    // özellik bölgesi: dokusuzsa büyüt (en fazla 1,8 kat)
                    var rr = (g.w * 0.04f).roundToInt().coerceIn(8, 22)
                    val cx = (x * g.w).roundToInt(); val cy = (y * g.h).roundToInt()
                    var t: FloatArray? = null
                    while (t == null && rr <= 40) { t = sablonAl(g, cx.coerceIn(rr, g.w - rr - 1), cy.coerceIn(rr, g.h - rr - 1), rr); if (t == null) rr = (rr * 1.25f).roundToInt() + 1 }
                    if (t == null) { rr = (g.w * 0.04f).roundToInt().coerceIn(8, 22); t = FloatArray((2 * rr + 1) * (2 * rr + 1)) }   // tamamen düz: yine de dene
                    R = rr; R2 = (rr / 2).coerceAtLeast(4)
                    fx = cx.toFloat().coerceIn(R.toFloat(), (g.w - R - 1).toFloat()); fy = cy.toFloat().coerceIn(R.toFloat(), (g.h - R - 1).toFloat())
                    sablon = t; capa = t.copyOf()
                    sablon2 = sablonAl(g2, (fx / 2).roundToInt(), (fy / 2).roundToInt(), R2) ?: FloatArray((2 * R2 + 1) * (2 * R2 + 1))
                    sonuc += TakipNokta(ms, x, y); sonIyi = sonuc.size; oncekiMs = ms
                    return
                }
                val s = sablon ?: return; val s2 = sablon2 ?: return; val c = capa ?: return
                // 1) öngörülen konum çevresinde yarım çözünürlükte geniş arama
                val tx = fx + vx; val ty = fy + vy
                val a2 = if (kayip > 0) 40 else 22                        // tam çözünürlükte ±44 / ±80 piksel
                val (hx, hy, _) = ara(g2, s2, (tx / 2).roundToInt(), (ty / 2).roundToInt(), R2, a2)
                // 2) tam çözünürlükte ±3 inceltme — uyarlanan ve ilk şablonla
                val (bx, by, sk) = ara(g, s, hx * 2, hy * 2, R, 3)
                val (cx2, cy2, skC) = ara(g, c, hx * 2, hy * 2, R, 3)
                val capaIyi = skC >= CAPA && skC >= sk - 0.04f
                val (mx, my, guven) = if (capaIyi) Triple(cx2, cy2, skC) else Triple(bx, by, sk)
                if (guven >= KABUL) {
                    val (ox, oy) = altPiksel(g, if (capaIyi) c else s, mx, my, R, guven)
                    val nx = mx + ox; val ny = my + oy
                    // hız: yumuşatılmış son yer değiştirme
                    vx = vx * 0.5f + (nx - fx) * 0.5f; vy = vy * 0.5f + (ny - fy) * 0.5f
                    fx = nx; fy = ny; kayip = 0; kayipMs = 0
                    if (capaIyi) { System.arraycopy(c, 0, s, 0, s.size) }     // kayma sıfırlandı
                    else if (guven >= UYARLA) {
                        sablonAl(g, mx, my, R)?.let { yeni -> for (i in s.indices) s[i] = s[i] * 0.85f + yeni[i] * 0.15f; birimle(s) }
                    }
                    if (guven >= UYARLA) sablonAl(g2, (fx / 2).roundToInt(), (fy / 2).roundToInt(), R2)?.let { yeni -> for (i in s2.indices) s2[i] = s2[i] * 0.85f + yeni[i] * 0.15f; birimle(s2) }
                } else {
                    // kayıp: nokta azalan hızla sürer (kısa örtülmelerde yazı takılıp kalmaz)
                    kayip++; if (oncekiMs >= 0) kayipMs += ms - oncekiMs
                    vx *= 0.6f; vy *= 0.6f
                    fx = (fx + vx).coerceIn(R.toFloat(), (g.w - R - 1).toFloat()); fy = (fy + vy).coerceIn(R.toFloat(), (g.h - R - 1).toFloat())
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
                sonuc.clear(); sablon = null; sablon2 = null; capa = null; vx = 0f; vy = 0f; kayip = 0; kayipMs = 0; oncekiMs = -1; sonIyi = 0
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
