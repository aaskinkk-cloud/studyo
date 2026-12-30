package app.studyo.android

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import androidx.media3.common.Effect
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.MatrixTransformation
import androidx.media3.common.OverlaySettings
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.StaticOverlaySettings
import kotlin.math.max
import kotlin.math.min

/** Yazı bloğu: bir ya da birkaç satırlık metin, isteğe bağlı zemin rengi ve kontur. */
class Blok(
    val metin: CharSequence, val boy: Float, val renk: Int, val zemin: Int? = null,
    val kalin: Boolean = true, val kontur: Float = 0f, val golge: Int? = 0xAA000000.toInt(),
    val aralik: Float = 0f, val agir: Boolean = false, val parilti: Int? = null,
    /** 4.95: verilirse kalın/ağır yerine bu yazı tipi kullanılır (takip yazısı stilleri). */
    val tip: Typeface? = null,
    /** 5.78: satır aralığı çarpanı (fırça yazıda satırlar sıkı) */
    val satir: Float = 1.04f,
)

object Cizim {
    // 3.60: kalın yazılar Montserrat 900 / Archivo 800 (önce sistem yazısı)
    private val AGIR: Typeface get() = Yazilar.mont900

    private fun boya(b: Blok): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = b.renk; textSize = b.boy; letterSpacing = b.aralik
        typeface = if (b.tip != null) b.tip else if (b.agir) AGIR else if (b.kalin) Yazilar.archivo800 else Typeface.DEFAULT
        when {
            b.parilti != null -> setShadowLayer(b.boy * 0.35f, 0f, 0f, b.parilti)
            b.golge != null && b.zemin == null -> setShadowLayer(b.boy * 0.10f, 0f, b.boy * 0.05f, b.golge)
        }
    }

    private fun duzen(m: CharSequence, p: TextPaint, gen: Int, sol: Boolean, satir: Float = 1.04f): StaticLayout =
        StaticLayout.Builder.obtain(m, 0, m.length, p, gen.coerceAtLeast(10))
            .setAlignment(if (sol) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, satir).setIncludePad(false).build()

    private fun genislik(l: StaticLayout): Float {
        var w = 1f
        for (i in 0 until l.lineCount) w = max(w, l.getLineWidth(i))
        return w
    }

    /** Blokları alt alta dizer; her blok kendi zemini ile. */
    fun bloklar(liste: List<Blok>, enGen: Int, sol: Boolean = false, bosluk: Float = 0.25f): Bitmap? {
        val ogeler = liste.filter { it.metin.isNotBlank() }
        if (ogeler.isEmpty()) return null
        class Ol(val b: Blok, val p: TextPaint, val l: StaticLayout, val lw: Float, val pad: Float)
        val olc = ogeler.map { b ->
            val p = boya(b)
            val pad = if (b.zemin != null) b.boy * 0.38f else b.boy * 0.15f + b.kontur
            val l = duzen(b.metin, p, (enGen - 2 * pad).toInt(), sol, b.satir)
            Ol(b, p, l, genislik(l), pad)
        }
        val gen = olc.maxOf { it.lw + 2 * it.pad }.toInt().coerceAtLeast(2)
        val ara = olc.first().b.boy * bosluk
        val yuk = (olc.sumOf { (it.l.height + 2 * it.pad).toDouble() } + ara * (olc.size - 1)).toInt().coerceAtLeast(2)
        val bmp = Bitmap.createBitmap(gen, yuk, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        var y = 0f
        for (o in olc) {
            val bw = o.lw + 2 * o.pad
            val bh = o.l.height + 2 * o.pad
            val x0 = if (sol) 0f else (gen - bw) / 2f
            o.b.zemin?.let { z -> c.drawRoundRect(RectF(x0, y, x0 + bw, y + bh), o.b.boy * 0.22f, o.b.boy * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = z }) }
            val enG = o.l.width
            c.save()
            c.translate(x0 + o.pad - if (sol) 0f else (enG - o.lw) / 2f, y + o.pad)
            if (o.b.kontur > 0f) {
                val kp = TextPaint(o.p).apply { style = Paint.Style.STROKE; strokeWidth = o.b.kontur; strokeJoin = Paint.Join.ROUND; color = 0xFF000000.toInt(); clearShadowLayer() }
                duzen(o.b.metin.toString(), kp, enG, sol, o.b.satir).draw(c)
            }
            o.l.draw(c)
            c.restore()
            y += bh + ara
        }
        return bmp
    }

    // ---------------- Giriş başlığı ----------------
    /** 4.40: parmakla taşınan giriş başlığı — yerleşim kaydırılır (önizleme ve dışa aktarma aynı). */
    fun giris(g: Giris, W: Int, H: Int): Yerlesim? = giris0(g, W, H)?.let { y ->
        if (g.ofsX == 0f && g.ofsY == 0f) y else Yerlesim(y.bmp, y.zx + g.ofsX * 2f, y.zy - g.ofsY * 2f, y.kx, y.ky, y.alfa) }
    private fun giris0(g: Giris, W: Int, H: Int): Yerlesim? {
        if (!g.acik) return null
        // 3.60: klasik stiller web Kareden Videoya'daki çizimle (KlasikCiz, profesyonel yazı tipleri); önceki çizim aşağıda duruyor
        if (!g.stil.startsWith("r_")) return KlasikCiz.ciz(g, W, H)?.let { Yerlesim(it, 0f, 0f, 0f, 0f) }
        val k = min(W, H).toFloat() * g.olcek.coerceIn(0.5f, 2f)   // 3.58: yazı boyutu
        val bas = g.baslik.replace("|", "\n").trim()
        val alt = g.alt.trim()
        val en = (W * 0.88f).toInt()
        return when (g.stil) {
            "altbant" -> bloklar(listOf(
                Blok(bas, k * 0.055f, 0xFF1B1204.toInt(), zemin = 0xFFF5A524.toInt()),
                Blok(alt, k * 0.036f, 0xFF1B2833.toInt(), zemin = 0xEEFFFFFF.toInt(), kalin = false),
            ), (W * 0.75f).toInt(), sol = true, bosluk = 0.12f)?.let { Yerlesim(it, -1f + 2f * 0.05f, -1f + 2f * 0.12f, -1f, -1f) }
            "kutulu" -> bloklar(listOf(
                Blok(bas, k * 0.07f, 0xFFFFFFFF.toInt(), zemin = 0xAA000000.toInt()),
                Blok(alt, k * 0.038f, 0xFFE6EDF3.toInt(), zemin = 0xAA000000.toInt(), kalin = false),
            ), en)?.let { Yerlesim(it, 0f, 0f, 0f, 0f) }
            "neon" -> bloklar(listOf(
                Blok(bas, k * 0.085f, 0xFFB8FBFF.toInt(), parilti = 0xFF00E5FF.toInt(), aralik = 0.04f),
                Blok(alt, k * 0.04f, 0xFFFFFFFF.toInt(), parilti = 0xFFFF4FD8.toInt(), kalin = false, aralik = 0.12f),
            ), en)?.let { Yerlesim(it, 0f, 0f, 0f, 0f) }
            "bantlar" -> bloklar(listOf(
                Blok(bas, k * 0.065f, 0xFF111111.toInt(), zemin = 0xFFFFD400.toInt(), agir = true),
                Blok(alt, k * 0.042f, 0xFFFFFFFF.toInt(), zemin = 0xFFE53935.toInt()),
            ), en, bosluk = 0.15f)?.let { Yerlesim(it, 0f, -0.3f, 0f, 0f) }
            "minimal" -> bloklar(listOf(
                Blok(bas, k * 0.06f, 0xFFFFFFFF.toInt(), kalin = false, aralik = 0.08f, golge = 0x99000000.toInt()),
                Blok(alt, k * 0.034f, 0xFFF5A524.toInt(), kalin = false, aralik = 0.2f, golge = 0x99000000.toInt()),
            ), en, bosluk = 0.4f)?.let { Yerlesim(it, 0f, -1f + 2f * 0.1f, 0f, -1f) }
            else -> bloklar(listOf(   // sinematik
                Blok(bas, k * 0.085f, 0xFFFFFFFF.toInt(), aralik = 0.06f, agir = true),
                Blok(alt, k * 0.04f, 0xFFE8E8E8.toInt(), kalin = false, aralik = 0.18f),
            ), en)?.let { Yerlesim(it, 0f, 0f, 0f, 0f) }
        }
    }

    // ---------------- Abone hatırlatıcı ----------------
    fun hatirlatici(h: Hatirlatici, W: Int, H: Int, logo: Logo? = null, kanal: String = ""): Yerlesim? {
        if (!h.acik) return null
        val k = min(W, H).toFloat() * h.olcek.coerceIn(0.5f, 2f)   // 4.43: boyut
        if (h.stil != "klasik") return hatirlaticiKart(h, W, H, logo, kanal)
        return bloklar(listOf(
            Blok("▶  " + h.yazi.ifBlank { "Abone ol" }, k * 0.05f, 0xFFFFFFFF.toInt(), zemin = 0xFFE53935.toInt()),
            Blok(h.kucuk, k * 0.03f, 0xFF1B2833.toInt(), zemin = 0xEEFFFFFF.toInt(), kalin = false),
        ), (W * 0.6f).toInt(), sol = true, bosluk = 0.15f)?.let { Yerlesim(it, -1f + 2f * 0.05f + h.ofsX * 2f, -1f + 2f * 0.2f - h.ofsY * 2f, -1f, -1f) }
    }

    /** Koyu hap kartın iki hâli (ABONE OL / 🔔 Abone olundu; genişlik aynı, kart zıplamaz) + dokunma noktası.
     *  dx, dy: düğmenin merkezi (bitmap içinde 0…1). */
    class HatKart(val normal: Bitmap, val abone: Bitmap, val nokta: Bitmap, val dx: Float, val dy: Float, val ox: Float = 0f, val oy: Float = 0f)   // 4.43: ox/oy parmakla taşıma

    fun hatirlaticiKartSet(h: Hatirlatici, W: Int, H: Int, logo: Logo?, kanal: String): HatKart {
        val k = min(W, H).toFloat() * h.olcek.coerceIn(0.5f, 2f)   // 4.43: boyut
        val bas = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = k * 0.040f; color = 0xFFFFFFFF.toInt(); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val alt = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = k * 0.027f; color = 0xFFB9C0C7.toInt() }
        val dg = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = k * 0.034f; color = 0xFFFFFFFF.toInt(); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); letterSpacing = 0.04f }
        val dg2 = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = k * 0.033f; color = 0xFFFFFFFF.toInt(); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val t1 = h.yazi.ifBlank { "Kanalıma abone ol" }; val t2 = h.kucuk; val t3 = h.dugme.ifBlank { "ABONE OL" }.uppercase(TR); val t4 = "Abone olundu"
        val cap = k * 0.105f; val pad = k * 0.022f; val ara = k * 0.022f
        val zil = k * 0.034f
        val dgH = k * 0.072f
        val dgW = max(dg.measureText(t3) + k * 0.06f, zil + k * 0.012f + dg2.measureText(t4) + k * 0.06f)
        val metinW = max(bas.measureText(t1), if (t2.isBlank()) 0f else alt.measureText(t2))
        val w = (pad + cap + ara + metinW + ara * 1.6f + dgW + pad).toInt(); val hh = (cap + pad * 2).toInt()
        val cx = pad + cap / 2f; val cy = hh / 2f
        val dxp = w - pad - dgW; val rc = RectF(dxp, cy - dgH / 2f, dxp + dgW, cy + dgH / 2f)
        fun kart(abone: Boolean): Bitmap {
            val b = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888); val c = Canvas(b)
            c.drawRoundRect(RectF(0f, 0f, w.toFloat(), hh.toFloat()), hh / 2f, hh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6161A1F.toInt() })
            val lg = yuvarlakLogo(logo, cap.toInt())
            if (lg != null) c.drawBitmap(lg, pad, (hh - cap) / 2f, null) else {
                c.drawCircle(cx, cy, cap / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9EEF2.toInt() })
                val harf = kanal.trim().take(1).uppercase(TR).ifEmpty { "▶" }
                val hp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B2833.toInt(); textSize = cap * 0.5f; typeface = AGIR; textAlign = Paint.Align.CENTER }
                c.drawText(harf, cx, cy + hp.textSize * 0.36f, hp)
            }
            val tx = pad + cap + ara
            if (t2.isBlank()) c.drawText(t1, tx, cy + bas.textSize * 0.36f, bas) else {
                c.drawText(t1, tx, cy - k * 0.004f, bas)
                c.drawText(t2, tx, cy + alt.textSize * 1.15f, alt)
            }
            if (!abone) {
                c.drawRoundRect(rc, dgH / 2f, dgH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF2E3B.toInt() })
                c.drawText(t3, rc.centerX() - dg.measureText(t3) / 2f, cy + dg.textSize * 0.36f, dg)
            } else {
                c.drawRoundRect(rc, dgH / 2f, dgH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF3A3F46.toInt() })
                val icW = zil + k * 0.012f + dg2.measureText(t4)
                val x0 = rc.centerX() - icW / 2f
                zilCiz(c, x0 + zil / 2f, cy, zil)
                c.drawText(t4, x0 + zil + k * 0.012f, cy + dg2.textSize * 0.36f, dg2)
            }
            return b
        }
        // dokunma noktası: beyaz nokta + ince halka (parmak izi)
        val nr = k * 0.03f
        val nb = Bitmap.createBitmap((nr * 2 + 4).toInt(), (nr * 2 + 4).toInt(), Bitmap.Config.ARGB_8888)
        Canvas(nb).apply {
            val m = nb.width / 2f
            drawCircle(m, m, nr, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FFFFFF })
            drawCircle(m, m, nr * 0.55f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF2FFFFFF.toInt(); setShadowLayer(nr * 0.2f, 0f, 0f, 0x66000000) })
        }
        // nokta düğmenin sağ alt yarısına basar (örnekteki gibi)
        return HatKart(kart(false), kart(true), nb, (rc.centerX() + dgW * 0.12f) / w, (cy + dgH * 0.18f) / hh, h.ofsX, h.ofsY)
    }

    private fun zilCiz(c: Canvas, x: Float, y: Float, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        val path = android.graphics.Path().apply {
            moveTo(x - s * 0.42f, y + s * 0.28f)
            quadTo(x - s * 0.36f, y - s * 0.46f, x, y - s * 0.46f)
            quadTo(x + s * 0.36f, y - s * 0.46f, x + s * 0.42f, y + s * 0.28f)
            close()
        }
        c.drawPath(path, p)
        c.drawRoundRect(RectF(x - s * 0.5f, y + s * 0.22f, x + s * 0.5f, y + s * 0.34f), s * 0.06f, s * 0.06f, p)
        c.drawCircle(x, y + s * 0.44f, s * 0.1f, p)
    }

    /** Kartın durağan hâli (sol orta). */
    private fun hatirlaticiKart(h: Hatirlatici, W: Int, H: Int, logo: Logo?, kanal: String): Yerlesim {
        val s = hatirlaticiKartSet(h, W, H, logo, kanal)
        return Yerlesim(s.normal, -1f + 2f * (HatAnim.SOL + s.ox), 1f - 2f * (HatAnim.ORTA_Y + s.oy), -1f, 0f)
    }

    // ---------------- Altyazı ----------------
    fun altyazi(metin: String, st: AltyaziStil, W: Int, H: Int): Yerlesim? {
        if (metin.isBlank()) return null
        val k = min(W, H).toFloat()
        val boy = st.boyut * k
        if (st.stil == "bant") {
            // 3.49: boydan boya ince, yarı saydam siyah bant; altta kenara sıfır (üstte seçilirse üst kenara)
            val p = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = boy; color = 0xFFFFFFFF.toInt()
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL) }
            val lay = android.text.StaticLayout.Builder.obtain(metin, 0, metin.length, p, (W * 0.92f).toInt()).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setMaxLines(2).build()
            val pad = (boy * 0.32f).toInt()
            val bmp = Bitmap.createBitmap(W, lay.height + pad * 2, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            c.drawColor(0x8C000000.toInt())
            c.save(); c.translate(W * 0.04f, pad.toFloat()); lay.draw(c); c.restore()
            return when (st.konum) {
                "ust" -> Yerlesim(bmp, 0f, 1f, 0f, 1f)
                "orta" -> Yerlesim(bmp, 0f, 0f, 0f, 0f)
                else -> Yerlesim(bmp, 0f, -1f, 0f, -1f)
            }
        }
        val b = when (st.stil) {
            "kenarli" -> Blok(metin, boy, 0xFFFFFFFF.toInt(), kontur = boy * 0.16f, golge = null)
            "sari" -> Blok(metin, boy, 0xFFFFD400.toInt(), kontur = boy * 0.16f, golge = null)
            else -> Blok(metin, boy, 0xFFFFFFFF.toInt(), zemin = 0xB3000000.toInt(), kalin = false)
        }
        val bmp = bloklar(listOf(b), (W * 0.9f).toInt()) ?: return null
        val m = 0.07f
        return when (st.konum) {
            "ust" -> Yerlesim(bmp, 0f, 1f - 2f * m, 0f, 1f)
            "orta" -> Yerlesim(bmp, 0f, 0f, 0f, 0f)
            else -> Yerlesim(bmp, 0f, -1f + 2f * m, 0f, -1f)
        }
    }

    /** Kısa video altyazısı: kelimeler kalın, kenarlı; o an söylenen kelime vurgu renginde. */
    fun altyaziKelimeli(k: List<Kelime>, idx: Int, st: AltyaziStil, W: Int, H: Int): Yerlesim? {
        if (k.isEmpty()) return null
        val sb = SpannableStringBuilder()
        k.forEachIndexed { i, w ->
            if (i > 0) sb.append(' ')
            val a = sb.length; sb.append(w.metin)
            if (i == idx) sb.setSpan(ForegroundColorSpan(st.vurgu.toInt()), a, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val boy = st.boyut * 1.15f * min(W, H)
        val bmp = bloklar(listOf(Blok(sb, boy, 0xFFFFFFFF.toInt(), kontur = boy * 0.17f, golge = null, agir = true)), (W * 0.86f).toInt()) ?: return null
        val m = 0.12f
        return when (st.konum) {
            "ust" -> Yerlesim(bmp, 0f, 1f - 2f * m, 0f, 1f)
            "orta" -> Yerlesim(bmp, 0f, 0f, 0f, 0f)
            else -> Yerlesim(bmp, 0f, -1f + 2f * m, 0f, -1f)
        }
    }

    /** O an gösterilecek altyazı (satır + kelime vurgusu) — önizleme ve çıktı aynı fonksiyonu kullanır. */
    fun altyaziAn(satirlar: List<Altyazi>, ms: Long): Pair<Altyazi, Int>? {
        val s = satirlar.firstOrNull { ms >= it.basMs && ms < it.sonMs && it.metin.isNotBlank() } ?: return null
        val idx = if (s.kelimeler.isEmpty()) -1 else s.kelimeler.indexOfLast { it.basMs <= ms }.coerceAtLeast(0)
        return s to idx
    }

    fun altyaziCiz(s: Altyazi, idx: Int, st: AltyaziStil, W: Int, H: Int, ms: Long = -1L): Yerlesim? =
        if (st.stil == "pembe") altyaziPembe(s, if (ms >= 0L) ms else s.sonMs, st, W, H)
        else if (st.stil == "kisa" && s.kelimeler.isNotEmpty()) altyaziKelimeli(s.kelimeler, idx, st, W, H) else altyazi(s.metin, st, W, H)

    // ---------------- 4.96: Pembe vurgu (kelime kelime okuma) ----------------
    // Bütün kelimeler beyaz (Fraunces Yumuşak); o an okunan kelimenin arkasında renkli yuvarlak kutu. Kutu kelimeden kelimeye
    // kayar (kayarken hafif saydam); satır değişince yerinde belirir. Kelime zamanı yoksa süre hece sayısına göre bölüştürülür.
    // Kayma 160 ms, 6 adım: her adım ayrı bitmap (önbellek anahtarı pembeAnahtar), önizleme ve çıktı aynı fonksiyonu kullanır.
    private const val KAY_MS = 160L
    private const val KAY_ADIM = 6
    private fun hece(w: String): Float = max(1f, w.count { it in "aeıioöuüâîûAEIİOÖUÜÂÎÛ" } + w.count { it.isDigit() } * 1.5f)

    /** Kelimeler ve başlangıç anları (ms): konuşmadan hizalıysa kendi zamanları, değilse hece oranı. */
    fun pembeZaman(s: Altyazi): Pair<List<String>, List<Long>> {
        if (s.kelimeler.isNotEmpty()) return s.kelimeler.map { it.metin } to s.kelimeler.map { it.basMs }
        val ws = s.metin.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (ws.isEmpty()) return ws to emptyList()
        val ag = ws.map { hece(it) + 0.3f }; val top = ag.sum().coerceAtLeast(0.01f); val dur = (s.sonMs - s.basMs).coerceAtLeast(1L)
        var ak = 0f
        return ws to ag.map { a -> val t = s.basMs + (dur * ak / top).toLong(); ak += a; t }
    }
    private fun pembeAn(bas: List<Long>, ms: Long): Pair<Int, Int> {
        val i = bas.indexOfLast { it <= ms + 30L }.coerceAtLeast(0)
        val q = (((ms - bas[i]).coerceIn(0L, KAY_MS) * KAY_ADIM) / KAY_MS).toInt()
        return i to q
    }
    /** Önbellek anahtarı: satır + etkin kelime + kayma adımı. */
    fun pembeAnahtar(s: Altyazi, ms: Long): String {
        val bas = pembeZaman(s).second; if (bas.isEmpty()) return s.id
        val (i, q) = pembeAn(bas, ms); return "${s.id}#$i#$q"
    }

    fun altyaziPembe(s: Altyazi, ms: Long, st: AltyaziStil, W: Int, H: Int): Yerlesim? {
        val (ws, bas) = pembeZaman(s); if (ws.isEmpty() || bas.size != ws.size) return null
        val boy = st.boyut * 1.22f * min(W, H).toFloat()
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = boy; color = 0xFFFFFFFF.toInt(); typeface = Yazilar.fraunces }
        val gw = ws.map { p.measureText(it) }
        val bos = p.measureText(" ") * 1.05f; val enGen = W * 0.86f
        val satir = ArrayList<ArrayList<Int>>(); satir.add(ArrayList()); var gen = 0f
        ws.indices.forEach { i ->
            if (gen > 0f && gen + bos + gw[i] > enGen) { satir.add(ArrayList()); gen = 0f }
            satir.last().add(i); gen += (if (gen > 0f) bos else 0f) + gw[i]
        }
        val lh = boy * 1.3f; val pad = boy * 0.5f
        val bmpW = (W * 0.92f).toInt().coerceAtLeast(2); val bmpH = (satir.size * lh + pad * 2f).toInt().coerceAtLeast(2)
        val xs = FloatArray(ws.size); val ys = FloatArray(ws.size); val li = IntArray(ws.size)
        satir.forEachIndexed { l, L ->
            val sw = L.sumOf { gw[it].toDouble() }.toFloat() + bos * (L.size - 1)
            var x = (bmpW - sw) / 2f; val b = pad + lh * l + lh * 0.5f + boy * 0.3f
            L.forEach { i -> xs[i] = x; ys[i] = b; li[i] = l; x += gw[i] + bos }
        }
        val (aktif, q) = pembeAn(bas, ms)
        val kq = q.toFloat() / KAY_ADIM
        val e = 1f - (1f - kq) * (1f - kq) * (1f - kq)
        val px = boy * 0.16f; val ust = boy * 0.86f; val alt = boy * 0.34f; val rad = boy * 0.14f
        fun kut(i: Int) = RectF(xs[i] - px, ys[i] - ust, xs[i] + gw[i] + px, ys[i] + alt)
        val hedef = kut(aktif); var kutu = hedef; var ka = 1f
        if (kq < 1f) {
            if (aktif > 0 && li[aktif - 1] == li[aktif]) {
                val o = kut(aktif - 1)
                kutu = RectF(o.left + (hedef.left - o.left) * e, hedef.top, o.right + (hedef.right - o.right) * e, hedef.bottom); ka = 0.72f + 0.28f * e
            } else {
                val s1 = 0.86f + 0.14f * e; val cx = hedef.centerX(); val cy = hedef.centerY(); val hw = hedef.width() * s1 / 2f; val hh = hedef.height() * s1 / 2f
                kutu = RectF(cx - hw, cy - hh, cx + hw, cy + hh); ka = 0.4f + 0.6f * e
            }
        }
        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
        val renk = st.vurgu.toInt()
        val kp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = renk; alpha = (255f * ka).toInt().coerceIn(0, 255); setShadowLayer(boy * 0.1f, 0f, boy * 0.03f, 0x40000000) }
        c.drawRoundRect(kutu, rad, rad, kp)
        val r = (renk shr 16) and 255; val g = (renk shr 8) and 255; val bb = renk and 255
        val acik = (0.2126f * r + 0.7152f * g + 0.0722f * bb) / 255f > 0.72f
        ws.indices.forEach { i ->
            val ustte = i == aktif && kq > 0.5f && acik
            p.color = if (ustte) 0xFF16171A.toInt() else 0xFFFFFFFF.toInt()
            if (ustte) p.clearShadowLayer() else p.setShadowLayer(boy * 0.14f, 0f, boy * 0.045f, 0x80000000.toInt())
            c.drawText(ws[i], xs[i], ys[i], p)
        }
        val m = 0.12f
        return when (st.konum) {
            "ust" -> Yerlesim(bmp, 0f, 1f - 2f * m, 0f, 1f)
            "orta" -> Yerlesim(bmp, 0f, 0f, 0f, 0f)
            else -> Yerlesim(bmp, 0f, -1f + 2f * m, 0f, -1f)
        }
    }

    private fun yuvarlakLogo(l: Logo?, cap: Int): Bitmap? {
        if (l == null || l.yol.isEmpty()) return null
        val k = BitmapFactory.decodeFile(l.yol) ?: return null
        val s = cap.toFloat() / min(k.width, k.height)
        val o = Bitmap.createBitmap(cap, cap, Bitmap.Config.ARGB_8888)
        val sh = BitmapShader(k, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        sh.setLocalMatrix(Matrix().apply { setScale(s, s); postTranslate(-(k.width * s - cap) / 2f, -(k.height * s - cap) / 2f) })
        Canvas(o).drawCircle(cap / 2f, cap / 2f, cap / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = sh })
        return o
    }

    // ---------------- Kapanış kartı (aydınlık; karanlık bitiş yok) ----------------
    /** Hızlı bulanıklaştırma: çok küçültüp iki adımda büyütür (yumuşak, bellek dostu). */
    private fun bulanik(k: Bitmap, W: Int, H: Int): Bitmap {
        val s = max(W.toFloat() / k.width, H.toFloat() / k.height)
        val sw = (W / s).toInt().coerceIn(1, k.width); val sh = (H / s).toInt().coerceIn(1, k.height)
        val kirp = Bitmap.createBitmap(k, (k.width - sw) / 2, (k.height - sh) / 2, sw, sh)
        val kucuk = Bitmap.createScaledBitmap(kirp, (W / 28).coerceAtLeast(2), (H / 28).coerceAtLeast(2), true)
        val orta = Bitmap.createScaledBitmap(kucuk, (W / 6).coerceAtLeast(2), (H / 6).coerceAtLeast(2), true)
        return Bitmap.createScaledBitmap(orta, W, H, true)
    }

    private fun yolCiz(c: Canvas, d: String, cx: Float, cy: Float, boy: Float, renk: Int) {
        val yol = androidx.core.graphics.PathParser.createPathFromPathData(d)
        c.save(); c.translate(cx - boy / 2f, cy - boy / 2f); c.scale(boy / 24f, boy / 24f)
        c.drawPath(yol, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = renk })
        c.restore()
    }

    /** Cam kartlı kapanış: son karenin bulanık hâli üstünde logo, teşekkür ve Beğen · Abone ol · Paylaş kartları. Karanlık bitiş yok. */
    private fun kapanisCam(kp: Kapanis, logo: Logo?, W: Int, H: Int, arka: Bitmap?): Bitmap {
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val k = min(W, H).toFloat()
        if (arka != null) {
            c.drawBitmap(bulanik(arka, W, H), 0f, 0f, null)
            c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply { color = 0x40000000 })
        } else c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), intArrayOf(0xFF2EC5D3.toInt(), 0xFF6FB7C9.toInt(), 0xFFF5A524.toInt()), null, Shader.TileMode.CLAMP)
        })
        c.save(); icerikDonustur(c, kp, W, H)   // 4.43: içerik taşınır/büyür, arka plan yerinde
        val dikey = H > W
        var y = H * (if (dikey) 0.14f else 0.06f)
        // logo (yoksa kanal adının baş harfi) — sarı halkalı
        val cap = (k * 0.17f).toInt()
        val cx = W / 2f
        c.drawCircle(cx, y + cap / 2f, cap / 2f + k * 0.008f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFC107.toInt() })
        val lg = yuvarlakLogo(logo, cap)
        if (lg != null) c.drawBitmap(lg, cx - cap / 2f, y, null) else {
            c.drawCircle(cx, y + cap / 2f, cap / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF14202B.toInt() })
            val harf = kp.kanal.trim().take(1).uppercase(TR).ifEmpty { "★" }
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFC107.toInt(); textSize = cap * 0.55f; typeface = AGIR; textAlign = Paint.Align.CENTER }
            c.drawText(harf, cx, y + cap / 2f + p.textSize * 0.36f, p)
        }
        y += cap + k * 0.04f
        // teşekkür yazısı + sarı kıvrım
        bloklar(listOf(Blok(kp.yazi.ifBlank { "İzlediğin için teşekkürler!" }, k * 0.075f, 0xFFFFFFFF.toInt(), agir = true, golge = 0x99000000.toInt())), (W * 0.9f).toInt())?.let { t ->
            c.drawBitmap(t, (W - t.width) / 2f, y, null)
            y += t.height
            val sw = t.width * 0.45f
            val yol = android.graphics.Path().apply { moveTo(cx - sw / 2, y + k * 0.012f); quadTo(cx, y - k * 0.012f, cx + sw / 2, y + k * 0.004f) }
            c.drawPath(yol, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFC107.toInt(); style = Paint.Style.STROKE; strokeWidth = k * 0.011f; strokeCap = Paint.Cap.ROUND })
            y += k * 0.05f
        }
        // kartlar
        val kartlar = listOf(
            Triple("Beğen", "Videoyu beğenerek\nbize destek ol", 0xFF2196F3.toInt()) to "M1 21h4V9H1v12zm22-11c0-1.1-.9-2-2-2h-6.31l.95-4.57.03-.32c0-.41-.17-.79-.44-1.06L14.17 1 7.59 7.59C7.22 7.95 7 8.45 7 9v10c0 1.1.9 2 2 2h9c.83 0 1.54-.5 1.84-1.22l3.02-7.05c.09-.23.14-.47.14-.73v-2z",
            Triple("Abone olundu", "Kanalımıza abone\nolmayı unutma", 0xFFE53935.toInt()) to "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z",
            Triple("Paylaş", "Bu videoyu paylaş", 0xFFFFB300.toInt()) to "M12 8V4l8 8-8 8v-4H4V8z",
        )
        val ara = k * 0.03f
        val kw: Float; val kh: Float
        if (dikey) { kw = W * 0.78f; kh = k * 0.30f } else { kw = (W * 0.88f - ara * 2) / 3f; kh = min(H - y - k * 0.05f, k * 0.42f) }
        kartlar.forEachIndexed { i, (m, yol) ->
            val x0 = if (dikey) (W - kw) / 2f else (W - (kw * 3 + ara * 2)) / 2f + i * (kw + ara)
            val y0 = if (dikey) y + i * (kh + ara) else y
            val rc = RectF(x0, y0, x0 + kw, y0 + kh)
            c.drawRoundRect(rc, k * 0.035f, k * 0.035f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF })
            c.drawRoundRect(rc, k * 0.035f, k * 0.035f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF; style = Paint.Style.STROKE; strokeWidth = k * 0.003f })
            val rozet = kh * (if (dikey) 0.26f else 0.2f)
            val ic = kh * 0.12f   // 5.14: rozet kartın içinde, soldan iç boşluklu (eskiden sol çizginin üstüne taşıyordu)
            val rx = if (dikey) x0 + ic + rozet else rc.centerX()
            val ry = if (dikey) rc.centerY() else y0 + kh * 0.08f + rozet
            c.drawCircle(rx, ry, rozet, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = m.third })
            yolCiz(c, yol, rx, ry, rozet * 1.15f, 0xFFFFFFFF.toInt())
            val metin = bloklar(listOf(
                Blok(m.first, k * 0.05f, 0xFFFFFFFF.toInt(), agir = true, golge = 0x66000000),
                Blok(m.second, k * 0.028f, 0xE6FFFFFF.toInt(), kalin = false, golge = 0x66000000),
            ), (if (dikey) kw - ic * 3.2f - rozet * 2f else kw * 0.94f).toInt(), sol = dikey, bosluk = 0.12f)
            metin?.let { t ->
                if (dikey) c.drawBitmap(t, rx + rozet + ic * 1.2f, rc.centerY() - t.height / 2f, null)
                else c.drawBitmap(t, rc.centerX() - t.width / 2f, ry + rozet + kh * 0.05f, null)
            }
        }
        c.restore()
        return b
    }

    /** 4.43: kapanış kartının içeriğine parmakla verilen kayma ve boyut (merkez çevresinde). */
    private fun icerikDonustur(c: Canvas, kp: Kapanis, W: Int, H: Int) {
        c.translate(kp.ofsX * W, kp.ofsY * H)
        val s = kp.olcek.coerceIn(0.5f, 2f); if (s != 1f) c.scale(s, s, W / 2f, H / 2f)
    }
    fun kapanis(kp: Kapanis, logo: Logo?, W: Int, H: Int, arka: Bitmap? = null): Bitmap {
        if (kp.stil == "cam") return kapanisCam(kp, logo, W, H, arka)
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val k = min(W, H).toFloat()
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), intArrayOf(0xFF2EC5D3.toInt(), 0xFF6FB7C9.toInt(), 0xFFF5A524.toInt()), null, Shader.TileMode.CLAMP)
        })
        c.save(); icerikDonustur(c, kp, W, H)   // 4.43
        var y = H * (if (H > W) 0.26f else 0.14f)
        yuvarlakLogo(logo, (k * 0.3f).toInt())?.let { lg ->
            c.drawCircle(W / 2f, y + lg.height / 2f, lg.height / 2f + k * 0.012f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
            c.drawBitmap(lg, (W - lg.width) / 2f, y, null)
            y += lg.height + k * 0.05f
        }
        bloklar(listOf(
            Blok(kp.kanal, k * 0.075f, 0xFFFFFFFF.toInt(), agir = true, golge = 0x66000000),
            Blok(kp.yazi, k * 0.045f, 0xFFFFFFFF.toInt(), kalin = false, golge = 0x66000000),
        ), (W * 0.9f).toInt())?.let { t -> c.drawBitmap(t, (W - t.width) / 2f, y, null); y += t.height + k * 0.06f }
        if (kp.stil == "cta") {
            val etiketler = listOf("👍 Beğen" to 0xFFFFFFFF.toInt(), "🔔 Abone ol" to 0xFFE53935.toInt(), "↗ Paylaş" to 0xFFFFFFFF.toInt())
            var boy = k * 0.045f
            fun haplar(): List<Bitmap> = etiketler.mapNotNull { (m, z) ->
                bloklar(listOf(Blok(m, boy, if (z == 0xFFE53935.toInt()) 0xFFFFFFFF.toInt() else 0xFF1B2833.toInt(), zemin = z)), W)
            }
            var hp = haplar()
            val aralik = k * 0.03f
            while (hp.sumOf { it.width } + aralik * 2 > W * 0.94f && boy > k * 0.02f) { boy *= 0.88f; hp = haplar() }
            var x = (W - (hp.sumOf { it.width } + aralik * 2)) / 2f
            for (h in hp) { c.drawBitmap(h, x, y, null); x += h.width + aralik }
        }
        c.restore()
        return b
    }

    // ---------------- Kapak (küçük resim) ----------------
    fun kapakBoyut(bicim: String): Pair<Int, Int> = when (bicim) { "9:16" -> 1080 to 1920; "1:1" -> 1080 to 1080; else -> 1280 to 720 }

    /** *yıldız* içindeki kelimeler vurgu renginde. */
    private fun vurgulu(metin: String, @Suppress("UNUSED_PARAMETER") taban: Int, vurgu: Int): CharSequence {
        val sb = SpannableStringBuilder()
        var acik = false
        var bas = 0
        for (ch in metin) {
            if (ch == '*') {
                if (acik) sb.setSpan(ForegroundColorSpan(vurgu), bas, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) else bas = sb.length
                acik = !acik
            } else sb.append(if (ch == '|') '\n' else ch)
        }
        if (acik) sb.setSpan(ForegroundColorSpan(vurgu), bas, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sb
    }

    /** 5.54: giriş başlığının tam göründüğü an (şablon kartları ve kapak aynı çizimi kullanır). */
    fun girisCiz(c: Canvas, g: Giris, W: Int, H: Int): Boolean {
        if (g.reels) {
            val ss = Reels.seritler(g, W, H)
            for (sr in ss) c.drawBitmap(sr.bmp, (sr.cx + 1f) / 2f * W - sr.bmp.width / 2f, (1f - sr.cy) / 2f * H - sr.bmp.height / 2f, null)
            return ss.isNotEmpty()
        }
        val y = giris(g, W, H) ?: return false
        val (x0, y0) = y.solUst(W, H)
        c.drawBitmap(y.bmp, x0, y0, Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = (y.alfa * 255).toInt().coerceIn(0, 255) })
        return true
    }

    fun kapak(kp: Kapak, kaynak: Bitmap?, logo: Logo?, W: Int, H: Int, yazili: Boolean = true): Bitmap {
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        if (kaynak != null) {
            val s = max(W.toFloat() / kaynak.width, H.toFloat() / kaynak.height)
            val sw = (W / s).toInt(); val sh = (H / s).toInt()
            val sx = (kaynak.width - sw) / 2; val sy = (kaynak.height - sh) / 2
            val p = Paint(Paint.FILTER_BITMAP_FLAG)
            if (kp.canli) p.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply {
                setSaturation(1.35f)
                val kt = 1.08f; val o = -0.04f * 255
                postConcat(ColorMatrix(floatArrayOf(kt, 0f, 0f, 0f, o, 0f, kt, 0f, 0f, o, 0f, 0f, kt, 0f, o, 0f, 0f, 0f, 1f, 0f)))
            })
            c.drawBitmap(kaynak, Rect(sx, sy, sx + sw, sy + sh), Rect(0, 0, W, H), p)
            if (kp.canli) c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
                shader = RadialGradient(W / 2f, H / 2f, max(W, H) * 0.75f, intArrayOf(0x00000000, 0x00000000, 0x8C000000.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            })
        } else {
            c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), 0xFF243444.toInt(), 0xFF2EC5D3.toInt(), Shader.TileMode.CLAMP) })
        }
        val sinir = if (kp.yazi.isBlank() || kp.yerSifir() == kp) null else kapakSinir(kp, W, H)
        if (yazili) {
            if (sinir == null) kapakYaziCiz(c, kp, W, H) else {
                val (ox, oy) = kapakYeri(kp, sinir)
                c.save(); c.translate(ox * W, oy * H); c.scale(kp.olcek, kp.olcek, sinir.centerX() * W, sinir.centerY() * H)
                kapakYaziCiz(c, kp, W, H); c.restore()
            }
        }
        if (kp.logo) yuvarlakLogo(logo, (min(W, H) * 0.16f).toInt())?.let { lg ->
            val m = min(W, H) * 0.04f; var sagda = kp.stil.startsWith("r_")
            // 5.55: taşınan yazı logonun köşesine gelirse logo öbür üst köşeye geçer (orası boşsa)
            if (sinir != null) {
                val (ox, oy) = kapakYeri(kp, sinir); val gw = sinir.width() * kp.olcek * W / 2; val gh = sinir.height() * kp.olcek * H / 2
                val cx = (sinir.centerX() + ox) * W; val cy = (sinir.centerY() + oy) * H
                fun carpar(sag: Boolean): Boolean { val lx = if (sag) W - lg.width - m else m
                    return cx - gw < lx + lg.width && cx + gw > lx && cy - gh < m + lg.height && cy + gh > m }
                if (carpar(sagda) && !carpar(!sagda)) sagda = !sagda
            }
            c.drawBitmap(lg, if (sagda) W - lg.width - m else m, m, null)
        }
        return b
    }

    /** Kapak yazısını kendi yerinde (taşınmamış, ölçeksiz) çizer. */
    fun kapakYaziCiz(c: Canvas, kp: Kapak, W: Int, H: Int) {
        val k = min(W, H).toFloat()
        val boy = kp.boyut * k
        val vurgu = kp.vurgu.toInt()
        if (kp.stil.startsWith("r_")) {
            // 3.60: Reels kapakları da girişle aynı profesyonel çizim (kendi yerinde)
            // 5.54 KÖK NEDEN ("yazının stili kapakta bozuluyor"): çizim satır ve bantları '|' ile ayırır, kapak ise '\n' tutuyordu → hepsi tek satıra yapışıyordu
            ReelsCiz.tumunuCiz(c, ReelsCiz.ogeler(kp.stil, kp.yazi.replace('\n', '|'), kp.bant.replace('\n', '|'), W, H, kp.boyut / 0.11f, when (kp.konum) { "ust" -> 0.3f; "orta" -> 0.5f; else -> 0.68f }))
            return
        }
        if (kp.stil == "giris" && kp.giris != null) { kp.girisYazi()?.let { girisCiz(c, it, W, H) }; return }   // 5.54: ekrandaki giriş başlığının aynısı
        val blok = when (kp.stil) {
            "kutulu" -> Blok(vurgulu(kp.yazi, 0xFFFFFFFF.toInt(), vurgu), boy, 0xFFFFFFFF.toInt(), zemin = 0xCC000000.toInt(), agir = true)
            "bant" -> Blok(vurgulu(kp.yazi, 0xFF111111.toInt(), 0xFFE53935.toInt()), boy, 0xFF111111.toInt(), zemin = vurgu, agir = true)
            else -> Blok(vurgulu(kp.yazi, 0xFFFFFFFF.toInt(), vurgu), boy, 0xFFFFFFFF.toInt(), kontur = boy * 0.14f, agir = true, golge = 0xCC000000.toInt())
        }
        bloklar(listOf(blok), (W * 0.92f).toInt())?.let { t ->
            val m = k * 0.06f
            val y = when (kp.konum) { "ust" -> m; "orta" -> (H - t.height) / 2f; else -> H - t.height - m }
            c.drawBitmap(t, (W - t.width) / 2f, y, null)
        }
    }

    /** 5.55: yazı bloğunun kendi yerindeki sınırları (karenin oranı 0…1); yazı yoksa null. Küçük bir çizimde dolu pikseller aranır. */
    fun kapakSinir(kp: Kapak, W: Int, H: Int): RectF? {
        val o = 320f / max(W, H); val w = (W * o).toInt().coerceAtLeast(8); val h = (H * o).toInt().coerceAtLeast(8)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.scale(w.toFloat() / W, h.toFloat() / H); kapakYaziCiz(c, kp, W, H)
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h); b.recycle()
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
        for (y in 0 until h) for (x in 0 until w) if (px[y * w + x] ushr 24 > 40) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
        return if (x1 < x0) null else RectF(x0.toFloat() / w, y0.toFloat() / h, (x1 + 1f) / w, (y1 + 1f) / h)
    }

    /** 5.55: bloğun kayması (kare oranı): elle taşınmışsa ofs; hazır yerdeyse kenardan %4 payla yaslanır. */
    fun kapakYeri(kp: Kapak, s: RectF): Pair<Float, Float> {
        if (kp.yer.isEmpty()) return kp.ofsX to kp.ofsY
        val gw = s.width() * kp.olcek / 2; val gh = s.height() * kp.olcek / 2; val m = 0.04f
        val x = when { kp.yer.endsWith("sol") -> m + gw; kp.yer.endsWith("sag") -> 1f - m - gw; else -> 0.5f }
        val y = when { kp.yer.startsWith("ust") -> m + gh; kp.yer.startsWith("alt") -> 1f - m - gh; else -> 0.5f }
        return x - s.centerX() to y - s.centerY()
    }
}

/** Zaman çizelgesindeki bir aralıkta görünen öğe (giriş başlığı, hatırlatıcı). Yumuşak giriş/çıkış: 300 ms. */
object Zaman {
    fun solma(ms: Long, a: Long, b: Long, yumusak: Long = 300): Float {
        if (ms < a || ms > b) return 0f
        return min(1f, min((ms - a).toFloat() / yumusak, (b - ms).toFloat() / yumusak)).coerceIn(0f, 1f)
    }

    /** Giriş başlığı ve hatırlatıcının zaman aralıkları (ms). */
    fun girisAralik(p: Proje): Pair<Long, Long> = (if (p.giris.basMs >= 0) p.giris.basMs.coerceIn(0, (p.toplamMs - 500).coerceAtLeast(0)) else GirisEfekt.baslikBas(p.giris))
        .let { a -> a to (a + p.giris.sureMs).coerceAtMost(p.toplamMs) }   // 4.42: nokta/logo varsa sonra · 5.68: elle taşınmışsa orada
    /** 5.68: başlığın kendi yerindeki bitişi — ardından gelenler (özet, fragman) başlık elle taşınınca yerinden oynamasın. */
    fun girisOtoSon(p: Proje): Long = (GirisEfekt.baslikBas(p.giris) + p.giris.sureMs).coerceAtMost(p.toplamMs)
    fun hatirlaticiAralik(p: Proje): Pair<Long, Long> {
        val a = (p.klipMs * p.hatirlatici.anOran).toLong().coerceIn(0, (p.toplamMs - p.hatirlatici.sureMs).coerceAtLeast(0))
        return a to a + p.hatirlatici.sureMs
    }
}

/** Kare zamanını klibin kendi zamanına çevirir (ilk karenin damgası sıfır kabul edilir). */
class Saat(private val basMs: Long = 0L) {
    // Dışa aktarma: ilk karenin damgası sıfır kabul edilir (3.x'te cihazda doğrulanmış yol, değişmedi).
    // Akıcı önizleme (CompositionPlayer): damgalar kompozisyon zamanıdır; ileri sarınca ilk kare klibin başı değildir,
    // bu yüzden yerel zaman = damga − klibin kompozisyondaki başlangıcı.
    private val mutlak = ZamanKipi.onizleme
    private var t0 = -1L
    fun yerelMs(t: Long): Long {
        if (mutlak) return (t / 1000 - basMs).coerceAtLeast(0)
        if (t0 < 0) t0 = t; return (t - t0) / 1000
    }
}

/** Kompozisyon kurulurken hangi zaman kipinin kullanılacağı (Saat nesneleri kurulurken okunur). */
object ZamanKipi {
    // İş parçacığına özel: önizleme kompozisyonu arka planda kurulurken aynı anda dışa aktarma kurulsa da karışmaz.
    private val yerel = ThreadLocal<Boolean>()
    var onizleme: Boolean
        get() = yerel.get() == true
        set(v) { yerel.set(v) }
}

/** Zaman çizelgesinde belli aralıkta görünen bindirme (her klibe ayrı örnek). */
class ZamanliBindirme(private val y: Yerlesim, private val klipBasMs: Long, private val a: Long, private val b: Long, private val W: Int, private val H: Int) : OlcBindirme() {
    private val saat = Saat(klipBasMs)
    override fun getBitmap(presentationTimeUs: Long): Bitmap = y.bmp
    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val ms = klipBasMs + saat.yerelMs(presentationTimeUs)
        return y.ayar(StaticOverlaySettings.Builder(), W, H).setAlphaScale(y.alfa * Zaman.solma(ms, a, b)).build()
    }
}

/** Altyazı: o andaki satırın bitmapini verir; satır yoksa görünmez. */
class AltyaziBindirme(private val klipBasMs: Long, private val satirlar: List<Altyazi>, private val st: AltyaziStil, private val W: Int, private val H: Int) : OlcBindirme() {
    private val saat = Saat(klipBasMs)
    private val bos: Bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private val onbellek = HashMap<String, Yerlesim?>()
    private var simdiki: Yerlesim? = null
    private fun guncelle(t: Long) {
        val ms = klipBasMs + saat.yerelMs(t)
        val an = Cizim.altyaziAn(satirlar, ms)
        simdiki = an?.let { (s, i) ->
            val anahtar = when (st.stil) { "kisa" -> "${s.id}#$i"; "pembe" -> Cizim.pembeAnahtar(s, ms); else -> s.id }
            if (onbellek.size > 40) onbellek.clear()
            onbellek.getOrPut(anahtar) { Cizim.altyaziCiz(s, i, st, W, H, ms) }
        }
    }
    override fun getBitmap(presentationTimeUs: Long): Bitmap { guncelle(presentationTimeUs); return simdiki?.bmp ?: bos }
    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        guncelle(presentationTimeUs)
        val y = simdiki
        return if (y == null) StaticOverlaySettings.Builder().setAlphaScale(0f).build()
        else y.ayar(StaticOverlaySettings.Builder(), W, H).build()
    }
}

/** Geçişler: klibin başında/sonunda kararma, beyaz parlama ya da yakınlaşma. Son klibin sonu asla karartılmaz. */
object Gecisler {
    /** 3.59: aci (derece), bulanik/silme/sizma (0…1) ve giris (geçiş klibin başında mı) yeni kenar geçişleri için. */
    class An(val renk: Float, val beyaz: Boolean, val olcek: Float, val aci: Float = 0f, val bulanik: Float = 0f, val silme: Float = 0f,
             val sizma: Float = 0f, val giris: Boolean = false, val nokta: Float = 0f)   // 4.51: nokta (büyük nokta geçişi, 0…1)
    private val YOK = An(0f, false, 1f)
    /** 3.59: popüler kenar geçişleri (üst üste binmez; klip sınırında). */
    val YENI_KENAR = setOf("dondur", "bulanik", "silme", "dalis", "sizma", "nokta")
    /** Doğrusal rampa yerine yumuşak eğri: başta ve sonda hız sıfıra iner, ani kırılma (titreme hissi) olmaz. */
    private fun yumusak(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

    /** yerel: klip içi ms. gG: bu klibin başındaki geçiş, gC: sonundaki geçiş (klip başına seçilebilir).
     *  Üst üste binen türler (erime/çapraz/kaydırma/büyüme) burada değil, iki dizi ile yapılır. */
    fun hesapla(gG: Gecis, gC: Gecis, yerel: Long, sure: Long, giris: Boolean, cikis: Boolean, siyahtan: Boolean): An {
        if (siyahtan && yerel < 900) return An(yumusak(1f - yerel / 900f), false, 1f)
        var k = 0f; var tur = "yok"; var gir = false
        if (giris && !gG.cakisma && gG.tur != "yok") {
            val L = (gG.sureMs / 2).coerceAtLeast(100)
            if (yerel < L) { val kk = 1f - yerel.toFloat() / L; if (kk > k) { k = kk; tur = gG.tur; gir = true } }
        }
        if (cikis && !gC.cakisma && gC.tur != "yok") {
            val L = (gC.sureMs / 2).coerceAtLeast(100)
            if (yerel > sure - L) { val kk = (yerel - (sure - L)).toFloat() / L; if (kk > k) { k = kk; tur = gC.tur; gir = false } }
        }
        k = yumusak(k.coerceIn(0f, 1f))
        return when (tur) {
            "siyah" -> An(k, false, 1f)
            "beyaz" -> An(k, true, 1f)
            "yakin" -> An(k * k * 0.7f, true, 1f + 0.35f * k)
            // 3.59: popüler geçişler
            "dondur" -> An(k * 0.45f, false, 1f + 0.6f * k, aci = (if (gir) -1f else 1f) * 100f * k, giris = gir)
            "dalis" -> An(k * k * 0.55f, false, 1f + 0.9f * k, giris = gir)
            "bulanik" -> An(k * 0.12f, true, 1f + 0.05f * k, bulanik = k, giris = gir)
            "silme" -> An(0f, false, 1f, silme = k, giris = gir)
            "sizma" -> An(k * 0.2f, true, 1f, sizma = k, giris = gir)
            // 4.51: büyük nokta — giden klipte renkli nokta ortadan büyüyüp ekranı doldurur, gelen klipte ortadan halka gibi açılır
            "nokta" -> An(0f, false, 1f, nokta = k, giris = gir)
            else -> YOK
        }
    }

    /** Üst üste binen geçiş pencereleri: (giden klip sırası, başlangıç ms, süre ms). Çıktı ve önizleme aynı listeyi kullanır. */
    fun pencereler(p: Proje): List<Triple<Int, Long, Long>> {
        val o = ArrayList<Triple<Int, Long, Long>>()
        var t = 0L
        for (i in p.klipler.indices) {
            t += p.zKlip(i).sureMs          // sonraki klibin (ya da kapanışın) başladığı an
            val T = p.ortusme(i)
            if (T > 0) o += Triple(i, t, T)
        }
        return o
    }

    /** Üst üste binen geçişte üst katmanın (giden klibin kuyruğu) durumu; f: 0→1. */
    class Ust(val alfa: Float, val zx: Float, val kx: Float, val olcek: Float)
    fun ustKatman(tur: String, f: Float): Ust {
        val e = f * f * (3f - 2f * f)
        return when (tur) {
            "erime" -> Ust(1f, 0f, 0f, 1f)                         // saydamlık maskeyle (Erime): üst katman tam opak
            "kaydir" -> Ust(1f, -e, e, 1f)                       // sola kayarak çıkar
            "yakincapraz" -> Ust(1f - e, 0f, 0f, 1f + 0.25f * e)  // büyüyerek solar
            else -> Ust(1f - e, 0f, 0f, 1f)                       // çapraz
        }
    }

    /** Önizleme için: zaman çizelgesindeki bir an. */
    fun onizleme(p: Proje, ms: Long): An {
        val n = p.klipler.size + if (p.kapanisMs > 0) 1 else 0
        if (n == 0) return YOK
        var t = ms; var i = 0
        while (i < n) {
            val d = if (i < p.klipler.size) p.zKlip(i).sureMs else p.kapanisMs
            if (t < d || i == n - 1) return hesapla(p.gecisAt(i - 1), p.gecisAt(minOf(i, p.klipler.size - 1)), t, d, i > 0, i < n - 1, i == 0 && p.gecis.siyahtanAc)
            t -= d; i++
        }
        return YOK
    }

    fun etkiler(gG: Gecis, gC: Gecis, sure: Long, giris: Boolean, cikis: Boolean, siyahtan: Boolean, basMs: Long = 0L, W: Int = 16, H: Int = 9, noktaRenk: Int = 0xFFFFC107.toInt()): List<Effect> {
        val tekG = giris && !gG.cakisma && gG.tur != "yok"; val tekC = cikis && !gC.cakisma && gC.tur != "yok"
        if (!tekG && !tekC && !siyahtan) return emptyList()
        val saat = Saat(basMs)
        val e = ArrayList<Effect>()
        e += RgbMatrix { t, _ ->
            val a = hesapla(gG, gC, saat.yerelMs(t), sure, giris, cikis, siyahtan)
            val s = 1f - a.renk
            val o = if (a.beyaz) a.renk else 0f
            floatArrayOf(s, 0f, 0f, 0f, 0f, s, 0f, 0f, 0f, 0f, s, 0f, o, o, o, 1f)
        }
        val olcekli = setOf("yakin", "dondur", "dalis", "bulanik")
        if ((tekG && gG.tur in olcekli) || (tekC && gC.tur in olcekli)) {
            val saat2 = Saat(basMs)
            val w = W.toFloat().coerceAtLeast(1f); val h = H.toFloat().coerceAtLeast(1f)
            e += MatrixTransformation { t ->
                val a = hesapla(gG, gC, saat2.yerelMs(t), sure, giris, cikis, siyahtan)
                // 3.59: döndürme piksel uzayında (en-boy oranı bozulmaz): NDC → piksel → döndür → NDC
                Matrix().apply { setScale(w, h); postRotate(a.aci); postScale(1f / w, 1f / h); postScale(a.olcek, a.olcek) }
            }
        }
        val glKenar = setOf("bulanik", "silme", "sizma", "nokta")
        if ((tekG && gG.tur in glKenar) || (tekC && gC.tur in glKenar)) {
            val saat3 = Saat(basMs)
            e += KenarEtki(noktaRenk) { t -> hesapla(gG, gC, saat3.yerelMs(t), sure, giris, cikis, siyahtan) }
        }
        return e
    }
}


/** "Abone ol" kartının canlanması (örnek video gibi): soldan kayarak açılır → nokta düğmeye basar → "🔔 Abone olundu" → solarak kapanır.
 *  Önizleme ve dışa aktarma aynı hesabı kullanır. ms: kart başladıktan sonra geçen süre (0…sure). */
object HatAnim {
    const val SOL = 0.04f          // sol kenardan pay (karenin oranı)
    const val ORTA_Y = 0.66f       // kartın dikey merkezi (karenin oranı) — sol orta
    class An(val dx: Float, val alfa: Float, val abone: Boolean, val nokta: Float, val bas: Float)

    private fun geriTasma(x: Float): Float { val c1 = 1.2f; val c3 = c1 + 1f; val t = x - 1f; return 1f + c3 * t * t * t + c1 * t * t }

    /** dx: kartın kaydığı miktar (karenin genişliğine oran, eksi = solda). kartOran: kart genişliği / W. */
    fun an(ms: Long, sure: Long, kartOran: Float): An? {
        if (ms < 0 || ms > sure) return null
        val t = ms.toFloat()
        val giris = (t / 520f).coerceIn(0f, 1f)
        val e = if (giris >= 1f) 1f else geriTasma(giris)
        val dx = -(1f - e) * (kartOran + SOL + 0.02f)
        val cikis = ((sure - t) / 350f).coerceIn(0f, 1f)
        val alfa = min((t / 120f).coerceIn(0f, 1f), cikis)
        // dokunma: 1300 ms'de belirir, 1650'de basar, 1750'de "Abone olundu", 2300'de kaybolur
        val nokta = when {
            t < 1300f -> 0f
            t < 1450f -> (t - 1300f) / 150f
            t < 2100f -> 1f
            t < 2350f -> 1f - (t - 2100f) / 250f
            else -> 0f
        }
        val bas = if (t in 1600f..1800f) 0.82f else 1f
        return An(dx, alfa, t >= 1720f, nokta * alfa, bas)
    }
}

/** Dışa aktarma: canlı "Abone ol" kartı (kart + dokunma noktası iki ayrı bindirme). */
class HatirlaticiBindirme(private val kart: Cizim.HatKart, private val klipBasMs: Long, private val a: Long, private val sure: Long,
                          private val W: Int, private val H: Int, private val nokta: Boolean) : OlcBindirme() {
    private val saat = Saat(klipBasMs)
    private val bos: Bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private fun an(t: Long): HatAnim.An? = HatAnim.an(klipBasMs + saat.yerelMs(t) - a, sure, kart.normal.width.toFloat() / W)
    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val x = an(presentationTimeUs) ?: return bos
        return if (nokta) kart.nokta else if (x.abone) kart.abone else kart.normal
    }
    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val x = an(presentationTimeUs) ?: return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
        val solX = (HatAnim.SOL + x.dx + kart.ox) * W           // kartın sol kenarı (px) · 4.43: ox/oy parmakla taşıma
        val zy = (1f - 2f * (HatAnim.ORTA_Y + kart.oy)).coerceIn(-1f, 1f)
        if (!nokta) {
            // Media3 çapaları −1…1 aralığında olmalı (3.12–3.17: kart kayarak girerken çapa −1'in altına düşüyor,
            // dışa aktarma IllegalArgumentException ile duruyordu). Kart soldan taşarken karenin sol kenarı sabit çapa olur,
            // kaydırma kartın kendi çapasıyla yapılır.
            val cw = kart.normal.width.toFloat()
            val (zx, kx) = if (solX >= 0f) (solX / W * 2f - 1f).coerceIn(-1f, 1f) to -1f
                           else -1f to (-1f - 2f * solX / cw).coerceIn(-1f, 1f)
            return StaticOverlaySettings.Builder().setBackgroundFrameAnchor(zx, zy).setOverlayFrameAnchor(kx, 0f)
                .setAlphaScale(x.alfa.coerceIn(0f, 1f)).build()
        }
        if (x.nokta <= 0.001f) return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
        val nx = solX + kart.dx * kart.normal.width
        // kartın dikey merkezi ORTA_Y; düğme merkezi kartın içinde dy (aşağı = NDC'de eksi)
        val ny = zy - (kart.dy - 0.5f) * kart.normal.height / H * 2f
        return StaticOverlaySettings.Builder().setBackgroundFrameAnchor((nx / W * 2f - 1f).coerceIn(-1f, 1f), ny.coerceIn(-1f, 1f)).setOverlayFrameAnchor(0f, 0f)
            .setScale(x.bas, x.bas).setAlphaScale(x.nokta.coerceIn(0f, 1f)).build()
    }
}
