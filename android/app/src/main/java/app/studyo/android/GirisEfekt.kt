package app.studyo.android

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.media3.common.OverlaySettings
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.StaticOverlaySettings
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** 4.42: açılış efektleri — büyük nokta açılışı, logonun büyüyerek gelip gitmesi, "Bu videoda izleyecekleriniz" özeti.
 *  Önizleme ve dışa aktarma AYNI çizim işlevlerini kullanır (oranlar karenin kısa kenarına göre). */
object GirisEfekt {
    const val NOKTA_MS = 1500L
    val RENKLER = listOf(0xFFFFC107.toInt(), 0xFFFF7043.toInt(), 0xFF4FC3F7.toInt(), 0xFF66BB6A.toInt(), 0xFFEC407A.toInt(), 0xFFFFFFFF.toInt())

    fun logoToplam(g: Giris) = g.logoGelMs + g.logoKalMs + g.logoGitMs
    /** 4.80 (A7): Halka bokeh gücü (1 = tam bulanık + halkalar, 0 = net). Sürenin ilk %35'i tam, sonra yumuşakça netleşir. ms: ilk klibin içi. */
    fun bokehK(g: Giris, ms: Long): Float {
        if (!g.bokeh || ms < 0) return 0f
        val sure = g.bokehMs.coerceAtLeast(500L).toFloat(); val t = ms / sure
        if (t >= 1f) return 0f
        if (t <= 0.35f) return 1f
        val x = ((t - 0.35f) / 0.65f).coerceIn(0f, 1f)
        return 1f - x * x * (3f - 2f * x)
    }
    private fun h1(n: Float): Float { val v = kotlin.math.sin(n * 12.9898f) * 43758.5453f; return v - kotlin.math.floor(v) }
    /** Önizleme için halkalar (dışa aktarmadaki GL hesabının aynısı): her biri [x, y, yarıçap, saydamlık] — piksel cinsinden. */
    fun bokehHalkalar(g: Giris, ms: Long, w: Float, h: Float): List<FloatArray> {
        val k = bokehK(g, ms); if (k <= 0.001f || g.bokehYog <= 0.001f) return emptyList()
        val kisa = min(w, h); val yx = w / kisa * 0.5f; val yy = h / kisa * 0.5f; val z = ms / 1000f
        val sayi = kotlin.math.floor(6f + g.bokehYog.coerceIn(0f, 1f) * 22f).toInt()
        return (0 until sayi).map { i ->
            val f = i.toFloat()
            var mx = (h1(f * 1.37f + 0.11f) * 2f - 1f) * yx * 1.05f; var my = (h1(f * 2.71f + 0.53f) * 2f - 1f) * yy * 1.05f
            mx += kotlin.math.sin(z * 0.6f + f) * 0.012f; my += kotlin.math.cos(z * 0.5f + f * 1.3f) * 0.012f - z * 0.015f * (0.5f + h1(f + 9.1f))
            val r = (0.05f + 0.12f * h1(f * 3.17f + 0.29f)) * g.bokehBoy.coerceIn(0.3f, 2.5f)
            floatArrayOf(w / 2f + mx * kisa, h / 2f + my * kisa, r * kisa, k * (0.45f + 0.4f * h1(f * 5.3f)) * 0.75f)
        }
    }
    fun logoBas(g: Giris) = if (g.nokta) NOKTA_MS - 200L else 200L
    /** Giriş başlığının başladığı an: önce nokta, sonra logo, sonra başlık. */
    fun baslikBas(g: Giris): Long = when { g.logoBuyu -> logoBas(g) + logoToplam(g); g.nokta -> NOKTA_MS - 300L; else -> 200L }
    fun logoAralik(p: Proje): Pair<Long, Long>? = if (p.giris.logoBuyu) logoBas(p.giris).let { it to it + logoToplam(p.giris) } else null
    fun logoAn(g: Giris, ms: Long): LogoGecis.An? = if (!g.logoBuyu) null else LogoGecis.anSure(ms - logoBas(g), g.logoGelMs, g.logoKalMs, g.logoGitMs)
    fun ozetAralik(p: Proje): Pair<Long, Long>? {
        if (!p.ozet.acik || p.ozet.maddeListe.isEmpty() && p.ozet.baslik.isBlank()) return null
        val a = if (p.giris.acik) Zaman.girisAralik(p).second else (logoAralik(p)?.second ?: baslikBas(p.giris))
        val b = (a + p.ozet.sureMs).coerceAtMost(p.toplamMs)
        return if (b > a) a to b else null
    }
    // ---------- 4.86: FRAGMAN süsleri (önizleme ve dışa aktarma aynı katmanda) ----------
    const val IRIS_KAPA = 350L      // fragmanın son anlarında ortadan büyüyen siyah nokta ekranı kapatır
    const val IRIS_AC = 750L        // ardından nokta ortadan halka gibi açılıp videoyu gösterir
    const val BASLA_GEC = 450L      // açılış yazısı irisin açılmasından bu kadar sonra
    const val BASLA_SURE = 2300L    // açılış yazısı + büyük logo birlikte (varsayılan)
    /** 4.89: açılış yazısının süresi elle ayarlanır (1–6 sn) */
    fun baslaSure(f: Fragman): Long = f.baslaMs.coerceIn(1000L, 6000L)
    /** Fragman kesitlerinin zaman çizelgesindeki aralığı (bitişik kesitler). */
    fun fragmanAralik(p: Proje): Pair<Long, Long>? {
        val i0 = p.klipler.indexOfFirst { it.fragman }; if (i0 < 0) return null
        var a = 0L; for (i in 0 until i0) a += p.zKlip(i).sureMs
        var b = a; var i = i0
        while (i < p.klipler.size && p.klipler[i].fragman) { b += p.zKlip(i).sureMs; i++ }
        return if (b > a) a to b else null
    }
    /** Fragman süslerinin çizildiği aralıklar (bant · iris · açılış yazısı) — dışa aktarmada bindirmenin hangi kliplere ekleneceği. */
    fun fragmanEfAraliklari(p: Proje): List<Pair<Long, Long>> {
        val (a, b) = fragmanAralik(p) ?: return emptyList(); val f = p.fragman; val top = p.toplamMs
        return listOfNotNull(
            if (f.yaziAcik && f.yazi.isNotBlank()) a to b else null,
            if (f.iris) (b - IRIS_KAPA).coerceAtLeast(a) to (b + IRIS_AC).coerceAtMost(top) else null,
            if (f.baslaAcik && f.basla.isNotBlank()) (b + BASLA_GEC).coerceAtMost(top) to (b + BASLA_GEC + baslaSure(f)).coerceAtMost(top) else null,
        ).filter { it.second > it.first }
    }
    /** Bu anda nokta, özet ya da fragman süsü çiziliyor mu (önizlemede Canvas'ı boşuna kurmamak için). */
    fun gorunur(p: Proje, ms: Long): Boolean = (p.giris.nokta && ms in 0..NOKTA_MS) || ozetAralik(p)?.let { ms in it.first..it.second } == true ||
        fragmanEfAraliklari(p).any { ms in it.first..it.second }
    fun ciz(c: Canvas, w: Float, h: Float, p: Proje, ms: Long): Boolean {
        var d = false
        fragmanAralik(p)?.let { (a, b) ->
            val f = p.fragman
            if (f.yaziAcik && f.yazi.isNotBlank() && ms in a..b) { fragmanBantCiz(c, w, h, f, ms - a, b - a); d = true }
            if (f.iris && ms in (b - IRIS_KAPA)..(b + IRIS_AC)) { irisCiz(c, w, h, ms - b); d = true }
            if (f.baslaAcik && f.basla.isNotBlank() && ms in (b + BASLA_GEC)..(b + BASLA_GEC + baslaSure(f))) {
                baslaCiz(c, w, h, f, ms - b - BASLA_GEC, if (f.logo) buyukLogo(p, w, h) else null); d = true }
        }
        ozetAralik(p)?.let { (a, b) -> if (ms in a..b) { ozetCiz(c, w, h, p.ozet, ms - a, b - a); d = true } }
        if (p.giris.nokta && ms in 0..NOKTA_MS) { noktaCiz(c, w, h, ms, p.giris.noktaRenk); d = true }
        return d
    }

    private val boya = Paint(Paint.ANTI_ALIAS_FLAG)
    private val yol = Path()
    private fun geri(k: Float): Float { val x = k.coerceIn(0f, 1f) - 1f; val c1 = 1.70158f; return 1f + (c1 + 1f) * x * x * x + c1 * x * x }

    /** Siyah ekranda renkli büyük nokta zıplayarak gelir → ekranı doldurur → ortadan halka gibi açılıp videoyu gösterir. */
    fun noktaCiz(c: Canvas, w: Float, h: Float, y: Long, renk: Int) {
        if (y < 0 || y > NOKTA_MS) return
        val kisa = min(w, h); val cx = w / 2f; val cy = h / 2f; val R = hypot(w, h) / 2f + 4f; val r1 = kisa * 0.32f
        boya.style = Paint.Style.FILL; boya.color = renk
        when {
            y < 450 -> { c.drawColor(Color.BLACK); c.drawCircle(cx, cy, r1 * geri(y / 450f).coerceAtLeast(0f), boya) }
            y < 850 -> { val k = (y - 450) / 400f; val e = k * k * (3f - 2f * k); c.drawColor(Color.BLACK); c.drawCircle(cx, cy, r1 + (R - r1) * e, boya) }
            else -> {
                val k = ((y - 850) / (NOKTA_MS - 850f)).coerceIn(0f, 1f); val e = 1f - (1f - k) * (1f - k) * (1f - k); val r = R * e
                yol.reset(); yol.fillType = Path.FillType.EVEN_ODD
                yol.addRect(0f, 0f, w, h, Path.Direction.CW); yol.addCircle(cx, cy, r, Path.Direction.CW)
                boya.alpha = (255 * (1f - 0.5f * k)).toInt(); c.drawPath(yol, boya)
                boya.style = Paint.Style.STROKE; boya.strokeWidth = kisa * 0.014f; boya.color = Color.WHITE; boya.alpha = (220 * (1f - k)).toInt()
                c.drawCircle(cx, cy, r, boya); boya.style = Paint.Style.FILL
            }
        }
    }

    private val bantB = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); color = Color.WHITE; letterSpacing = 0.04f }
    private val baslaB = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); color = Color.WHITE; textAlign = Paint.Align.CENTER }

    /** 4.86: fragman boyunca sol altta popüler bant: renkli hap içinde ▶ + BÜYÜK HARF yazı (soldan kayarak gelir), altında fragmanın
     *  ilerleyişini gösteren ince çizgi; sonda yumuşak kaybolur. */
    fun fragmanBantCiz(c: Canvas, w: Float, h: Float, f: Fragman, y: Long, sure: Long) {
        if (y < 0 || y > sure) return
        val gir = (y / 450f).coerceIn(0f, 1f); val cik = ((sure - y) / 300f).coerceIn(0f, 1f); val a = min(gir, cik)
        if (a <= 0f) return
        val e = 1f - (1f - gir) * (1f - gir) * (1f - gir)
        val kisa = min(w, h); val ts = kisa * 0.042f
        if (f.bantStil == "sade") { bantSadeCiz(c, w, h, f, y, sure, a, e); return }
        bantB.textSize = ts
        val metin = f.yazi.trim().uppercase(TR)
        var tw = bantB.measureText(metin)
        val enCok = w * 0.78f; if (tw > enCok) { bantB.textSize = ts * enCok / tw; tw = enCok }
        val t = bantB.textSize; val bh = t * 2.0f; val pad = t * 0.75f; val ucgen = t * 0.62f
        val genis = pad + ucgen + t * 0.55f + tw + pad
        val x0 = kisa * 0.05f - (1f - e) * (genis + kisa * 0.06f); val y1 = h - kisa * 0.08f; val y0 = y1 - bh
        boya.style = Paint.Style.FILL
        boya.color = Color.BLACK; boya.alpha = (70 * a).toInt(); kutu.set(x0 + t * 0.12f, y0 + t * 0.18f, x0 + genis + t * 0.12f, y1 + t * 0.18f); c.drawRoundRect(kutu, bh / 2, bh / 2, boya)
        boya.color = f.renk; boya.alpha = (240 * a).toInt(); kutu.set(x0, y0, x0 + genis, y1); c.drawRoundRect(kutu, bh / 2, bh / 2, boya)
        val cy = (y0 + y1) / 2f; val tx = x0 + pad
        yol.reset(); yol.fillType = Path.FillType.WINDING
        yol.moveTo(tx, cy - ucgen * 0.58f); yol.lineTo(tx + ucgen, cy); yol.lineTo(tx, cy + ucgen * 0.58f); yol.close()
        boya.color = Color.WHITE; boya.alpha = (255 * a).toInt(); c.drawPath(yol, boya)
        bantB.alpha = (255 * a).toInt(); c.drawText(metin, tx + ucgen + t * 0.55f, cy + t * 0.36f, bantB)
        val cizY = y1 + t * 0.45f; val cizH = (kisa * 0.0045f).coerceAtLeast(2f); val pr = (y.toFloat() / sure).coerceIn(0f, 1f)
        boya.color = Color.WHITE; boya.alpha = (90 * a).toInt(); c.drawRect(x0 + bh * 0.35f, cizY, x0 + genis - bh * 0.35f, cizY + cizH, boya)
        boya.color = f.renk; boya.alpha = (255 * a).toInt(); c.drawRect(x0 + bh * 0.35f, cizY, x0 + bh * 0.35f + (genis - bh * 0.7f) * pr, cizY + cizH, boya)
    }

    /** 4.87: sade bant — arka plan yok: vurgu renginde küçük ▶, gölgeli beyaz yazı, altında ince ilerleyiş çizgisi; soldan süzülür. */
    private fun bantSadeCiz(c: Canvas, w: Float, h: Float, f: Fragman, y: Long, sure: Long, a: Float, e: Float) {
        val kisa = min(w, h); val ts = kisa * 0.046f
        bantB.textSize = ts
        val metin = f.yazi.trim().uppercase(TR)
        var tw = bantB.measureText(metin)
        val enCok = w * 0.8f; if (tw > enCok) { bantB.textSize = ts * enCok / tw; tw = enCok }
        val t = bantB.textSize; val ucgen = t * 0.6f; val genis = ucgen + t * 0.5f + tw
        val x0 = kisa * 0.06f - (1f - e) * kisa * 0.08f; val taban = h - kisa * 0.1f; val cy = taban - t * 0.36f
        yol.reset(); yol.fillType = Path.FillType.WINDING
        yol.moveTo(x0, cy - ucgen * 0.58f); yol.lineTo(x0 + ucgen, cy); yol.lineTo(x0, cy + ucgen * 0.58f); yol.close()
        boya.style = Paint.Style.FILL; boya.color = f.renk; boya.alpha = (255 * a).toInt()
        boya.setShadowLayer(t * 0.18f, 0f, t * 0.06f, Color.argb((160 * a).toInt(), 0, 0, 0)); c.drawPath(yol, boya); boya.clearShadowLayer()
        bantB.setShadowLayer(t * 0.2f, 0f, t * 0.07f, Color.argb((190 * a).toInt(), 0, 0, 0))
        bantB.alpha = (255 * a).toInt(); c.drawText(metin, x0 + ucgen + t * 0.5f, taban, bantB); bantB.clearShadowLayer()
        val cizY = taban + t * 0.5f; val cizH = (kisa * 0.004f).coerceAtLeast(2f); val pr = (y.toFloat() / sure).coerceIn(0f, 1f)
        boya.color = Color.WHITE; boya.alpha = (70 * a).toInt(); c.drawRect(x0, cizY, x0 + genis, cizY + cizH, boya)
        boya.color = f.renk; boya.alpha = (255 * a).toInt(); c.drawRect(x0, cizY, x0 + genis * pr, cizY + cizH, boya); boya.alpha = 255
    }

    /** 4.86: siyah nokta (iris) — y < 0: ortadan büyüyen siyah nokta ekranı kapatır (fragmanın son anları); y ≥ 0: siyah ekran ortadan
     *  halka gibi açılıp videoyu gösterir (ince beyaz halka ile). */
    fun irisCiz(c: Canvas, w: Float, h: Float, y: Long) {
        if (y < -IRIS_KAPA || y > IRIS_AC) return
        val kisa = min(w, h); val cx = w / 2f; val cy = h / 2f; val R = hypot(w, h) / 2f + 4f
        boya.style = Paint.Style.FILL; boya.color = Color.BLACK; boya.alpha = 255
        if (y < 0) {
            val k = ((y + IRIS_KAPA) / IRIS_KAPA.toFloat()).coerceIn(0f, 1f); val e = k * k * (3f - 2f * k)
            c.drawCircle(cx, cy, R * e, boya)
        } else {
            val k = (y / IRIS_AC.toFloat()).coerceIn(0f, 1f); val e = 1f - (1f - k) * (1f - k) * (1f - k); val r = R * e
            yol.reset(); yol.fillType = Path.FillType.EVEN_ODD
            yol.addRect(0f, 0f, w, h, Path.Direction.CW); yol.addCircle(cx, cy, r, Path.Direction.CW)
            c.drawPath(yol, boya)
            boya.style = Paint.Style.STROKE; boya.strokeWidth = kisa * 0.012f; boya.color = Color.WHITE; boya.alpha = (210 * (1f - k)).toInt()
            c.drawCircle(cx, cy, r, boya); boya.style = Paint.Style.FILL; boya.alpha = 255
            yol.fillType = Path.FillType.WINDING
        }
    }

    // büyük logo (giriş "logo büyüt" ile aynı kaynak ve şekil) — yol/boyut değişmedikçe bir kez çözülür
    private var lgAnahtar = ""; private var lgBmp: Bitmap? = null
    @Synchronized fun buyukLogo(p: Proje, w: Float, h: Float): Bitmap? {
        val yol = p.gecisLogoYol; if (yol.isEmpty()) return null
        val an = "$yol|${p.gecis.logoSekil}|${w.toInt()}x${h.toInt()}"
        if (an != lgAnahtar) { lgAnahtar = an; lgBmp = runCatching<Bitmap?> { LogoGecis.bitmap(yol, p.gecis.logoSekil, w.toInt(), h.toInt()) }.getOrNull() }
        return lgBmp
    }
    private val logoB = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val haleB = Paint(Paint.ANTI_ALIAS_FLAG)

    /** 4.86: açılış — siyah nokta açılırken ortada büyük logo yumuşakça büyüyerek belirir (arkasında koyu hale, çevresinde vurgu
     *  renginde ince halka yayılır), altında açılış yazısı ("Başlıyoruz") aşağıdan süzülür, vurgu çizgisi uzar; sonda logo hafif
     *  büyüyerek, yazıyla birlikte videoya karışıp kaybolur. Logo yoksa yalnız yazı ortada. */
    fun baslaCiz(c: Canvas, w: Float, h: Float, f: Fragman, y: Long, logo: Bitmap? = null) {
        val S = baslaSure(f)
        if (y < 0 || y > S) return
        val gir = (y / 380f).coerceIn(0f, 1f); val cik = ((S - y) / 520f).coerceIn(0f, 1f); val a = min(gir, cik)
        if (a <= 0f) return
        val e = 1f - (1f - gir) * (1f - gir) * (1f - gir)
        val kisa = min(w, h); var ts = kisa * (if (logo != null) 0.085f else 0.11f) * (0.86f + 0.14f * e)
        baslaB.textSize = ts
        val metin = f.basla.trim(); var tw = baslaB.measureText(metin)
        if (tw > w * 0.86f) { ts *= w * 0.86f / tw; baslaB.textSize = ts; tw = w * 0.86f }
        val cx = w / 2f; var cy = h / 2f
        if (logo != null) {
            val L = kisa * 0.34f                                   // logonun ekrandaki büyüklüğü
            val lGir = ((y - 60) / 520f).coerceIn(0f, 1f)          // irisle birlikte biraz önde başlar
            val lE = 1f - (1f - lGir) * (1f - lGir) * (1f - lGir)
            val lA = min(lGir, cik); val sonBuyu = 1f + 0.08f * (1f - cik)
            val olc = (0.72f + 0.28f * lE) * sonBuyu
            val lcy = h / 2f - ts * 0.9f
            // koyu yumuşak hale: logo ve yazı her videonun üstünde okunsun
            haleB.shader = android.graphics.RadialGradient(cx, h / 2f, L * 1.25f, intArrayOf(Color.argb((150 * lA).toInt(), 0, 0, 0), Color.argb(0, 0, 0, 0)), null, android.graphics.Shader.TileMode.CLAMP)
            c.drawCircle(cx, h / 2f, L * 1.25f, haleB); haleB.shader = null
            // vurgu renginde dışa yayılan ince halka (bir kez)
            val hk = ((y - 120) / 900f).coerceIn(0f, 1f)
            if (hk in 0.001f..0.999f) {
                boya.style = Paint.Style.STROKE; boya.strokeWidth = kisa * 0.008f * (1f - hk); boya.color = f.renk; boya.alpha = (200 * (1f - hk) * lA).toInt()
                c.drawCircle(cx, lcy, L * 0.5f * (1f + 0.55f * hk), boya); boya.style = Paint.Style.FILL; boya.alpha = 255
            }
            val s = L * olc / max(logo.width, logo.height)
            val lw = logo.width * s; val lh = logo.height * s
            kutu.set(cx - lw / 2f, lcy - lh / 2f, cx + lw / 2f, lcy + lh / 2f)
            logoB.alpha = (255 * lA).toInt(); c.drawBitmap(logo, null, kutu, logoB)
            cy = lcy + L * 0.5f + ts * 0.9f + (1f - e) * ts * 0.6f   // yazı logonun altından süzülerek yerine oturur
        }
        baslaB.setShadowLayer(ts * 0.12f, 0f, ts * 0.05f, Color.argb((170 * a).toInt(), 0, 0, 0))
        baslaB.alpha = (255 * a).toInt(); c.drawText(metin, cx, cy + ts * 0.35f, baslaB)
        baslaB.clearShadowLayer()
        val cz = ((y - 200) / 500f).coerceIn(0f, 1f); val cizE = 1f - (1f - cz) * (1f - cz)
        val yari = tw * 0.32f * cizE; val cizY = cy + ts * 0.62f
        boya.style = Paint.Style.FILL; boya.color = f.renk; boya.alpha = (255 * a).toInt()
        kutu.set(cx - yari, cizY, cx + yari, cizY + kisa * 0.009f); c.drawRoundRect(kutu, kisa * 0.005f, kisa * 0.005f, boya)
    }

    private val baslikB = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    private val maddeB = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL); color = Color.WHITE }
    private val kutu = RectF()

    /** Koyu yarı saydam kart: başlık (vurgu renginde) + maddeler sırayla soldan kayarak gelir; kart yumuşak girer/çıkar. */
    fun ozetCiz(c: Canvas, w: Float, h: Float, o: Ozet, y: Long, sure: Long) {
        if (y < 0 || y > sure) return
        val m = o.maddeListe.take(6)
        val kisa = min(w, h)
        val gA = min((y / 400f).coerceIn(0f, 1f), ((sure - y) / 400f).coerceIn(0f, 1f))
        if (gA <= 0f) return
        if (o.ofsX != 0f || o.ofsY != 0f) { c.save(); c.translate(o.ofsX * w, o.ofsY * h); try { ozetCiz(c, w, h, o.copy(ofsX = 0f, ofsY = 0f), y, sure) } finally { c.restore() }; return }   // 4.43
        var ts = kisa * 0.062f * o.olcek; var mt = kisa * 0.05f * o.olcek
        baslikB.textSize = ts; maddeB.textSize = mt
        var pad = kisa * 0.045f
        val enGenis = maxOf(if (o.baslik.isBlank()) 0f else baslikB.measureText(o.baslik), m.maxOfOrNull { maddeB.measureText(it) + mt * 1.3f } ?: 0f)
        val sinir = w * 0.86f - 2 * pad
        if (enGenis > sinir && enGenis > 0f) { val f = sinir / enGenis; ts *= f; mt *= f; baslikB.textSize = ts; maddeB.textSize = mt }
        val genis = (if (o.baslik.isBlank()) 0f else baslikB.measureText(o.baslik)).coerceAtLeast(m.maxOfOrNull { maddeB.measureText(it) + mt * 1.3f } ?: 0f)
        val bY = if (o.baslik.isBlank()) 0f else ts * 1.35f
        val ph = pad * 2 + bY + m.size * mt * 1.6f
        val pw = genis + pad * 2
        val x0 = w * 0.07f; val y0 = (h - ph) / 2f + (1f - gA) * kisa * 0.03f
        boya.style = Paint.Style.FILL; boya.color = 0xC0101418.toInt(); boya.alpha = (0xC0 * gA).toInt()
        kutu.set(x0, y0, x0 + pw, y0 + ph); c.drawRoundRect(kutu, kisa * 0.03f, kisa * 0.03f, boya)
        boya.color = o.renk; boya.alpha = (255 * gA).toInt()
        kutu.set(x0, y0 + pad * 0.8f, x0 + kisa * 0.012f, y0 + ph - pad * 0.8f); c.drawRect(kutu, boya)
        var yy = y0 + pad
        if (o.baslik.isNotBlank()) { baslikB.color = o.renk; baslikB.alpha = (255 * gA).toInt(); c.drawText(o.baslik, x0 + pad, yy + ts, baslikB); yy += bY }
        for (i in m.indices) {
            val ka = ((y - (500L + i * 350L)) / 350f).coerceIn(0f, 1f)
            if (ka <= 0f) break
            val a = ka * gA; val dx = (1f - ka) * mt * 1.5f
            val satY = yy + mt * 1.6f * i + mt * 1.15f
            boya.color = o.renk; boya.alpha = (255 * a).toInt(); c.drawCircle(x0 + pad + dx + mt * 0.32f, satY - mt * 0.35f, mt * 0.2f, boya)
            maddeB.alpha = (255 * a).toInt(); c.drawText(m[i], x0 + pad + dx + mt * 1.0f, satY, maddeB)
        }
    }
}

/** 4.42: kare kare çizilen tam ekran bindirme (büyük nokta · özet); her kare zaman çizelgesi anına göre çizilir. */
class GirisEfektBindirme(private val p: Proje, private val klipBasMs: Long, W: Int, H: Int) : OlcBindirme() {
    private val saat = Saat(klipBasMs)
    private val bmp = Bitmap.createBitmap(W.coerceAtLeast(2), H.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
    private val bos = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private val cv = Canvas(bmp)
    private var sonMs = Long.MIN_VALUE
    private var gorunur = false
    private fun hazirla(t: Long) {
        val ms = klipBasMs + saat.yerelMs(t)
        if (ms == sonMs) return
        sonMs = ms
        if (!GirisEfekt.gorunur(p, ms)) { gorunur = false; return }
        bmp.eraseColor(0)
        gorunur = GirisEfekt.ciz(cv, bmp.width.toFloat(), bmp.height.toFloat(), p, ms)
        bmp.prepareToDraw()
    }
    override fun getBitmap(presentationTimeUs: Long): Bitmap { hazirla(presentationTimeUs); return if (gorunur) bmp else bos }
    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        hazirla(presentationTimeUs)
        return if (!gorunur) StaticOverlaySettings.Builder().setAlphaScale(0f).build() else StaticOverlaySettings.Builder().build()
    }
}
