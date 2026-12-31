package app.studyo.android

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import androidx.media3.common.OverlaySettings
import androidx.media3.effect.StaticOverlaySettings
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class EtrafStil(val kod: String, val ad: String, val renk: Long, val renk2: Long, val ornek: String, /** satır aralığı, en büyük punto (karenin kısa kenarı oranı) */ val ara: Float, val enCok: Float, /** ikinci renk neyin rengi; boş = tek renk */ val iki: String)

/** 5.79: "Etrafında" — yazı başın ya da nesnenin dış çizgisine oturur ve onunla birlikte gider (Arkada taramasının maskesi kullanılır). */
object Etraf {
    val STILLER = listOf(
        EtrafStil("fisilti", "Fısıltı", 0xFFFFFDF8, 0xFFF2C978, "mümkün", 0.84f, 0.17f, ""),
        EtrafStil("alinti", "Alıntı", 0xFFFFFDF8, 0xFFF2C978, "“Gelin”", 0.98f, 0.105f, "Renk · tırnak ve ad"),
        EtrafStil("kalin", "Kalın", 0xFFFFFDF8, 0xFFF2C978, "BİR KÖY", 0.90f, 0.13f, "Renk · 2. satır"),
        EtrafStil("firca", "Fırça", 0xFFFFFFFF, 0xFFFFC83D, "Selam", 0.84f, 0.135f, "Renk · fırça darbesi"),
    )
    fun stil(k: String) = STILLER.firstOrNull { it.kod == k } ?: STILLER[0]
    fun tip(k: String) = when (k) { "alinti" -> Yazilar.alinti; "kalin" -> Yazilar.bebas; "firca" -> Yazilar.yesteryear; else -> Yazilar.fisilti }
    private val TR = java.util.Locale("tr")

    // ---- başın izi (maskeden) ----
    private val izler = object : LinkedHashMap<String, EtrafHesap.Iz?>(4, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, EtrafHesap.Iz?>?) = size > 6 }
    /** Klibin maskesinden bir kez çıkarılır, bellekte kalır. Arka iş parçacığında çağrılır. */
    @Synchronized fun iz(a: Arkada): EtrafHesap.Iz? {
        if (a.maske.isEmpty()) return null
        val an = a.maske + "|" + a.fircalar.hashCode(); if (izler.containsKey(an)) return izler[an]
        val m = ArkaMaske.al(a.maske) ?: return null
        val f = ArkaFircaIz.al(a.fircalar, m.w, m.h); val t = ByteArray(m.w * m.h); val l = ArrayList<EtrafHesap.Kare>(); var son = Long.MIN_VALUE / 2
        for (i in 0 until m.sayi) { if (m.ms[i] - son < 45 && i != m.sayi - 1) continue
            son = m.ms[i]; m.coz(i, t); f?.uygula(m.ms[i], t, m); l += EtrafHesap.kare(m.ms[i], t, m.w, m.h) }
        return EtrafHesap.Iz.kur(l, m.w, m.h, m.surum == Arka.KISI || (a.kesim != "nesne" && a.hedefX < 0f)).also { izler[an] = it }
    }

    fun aralik(e: EtrafYazi, k: Klip): Pair<Long, Long> { val b = if (k.foto) 0L else k.basMs; val s = if (k.foto) k.fotoSureMs else k.sonMs
        return max(b, e.basMs) to (if (e.sonMs < 0) s else min(s, e.sonMs)) }

    /** Yazıyı hazırlar. Klip henüz taranmadıysa karenin ortasında varsayılan bir baş kabul edilir (yazı hemen görünür). */
    fun hazirla(a: Arkada, e: EtrafYazi, k: Klip, W0: Int, H0: Int, bas: Yuz.An): EtrafGorsel? {
        if (e.metin.isBlank()) return null
        val q = min(1f, 1440f / min(W0, H0)); val W = (W0 * q).roundToInt(); val H = (H0 * q).roundToInt(); val kisa = min(W, H).toFloat()   // 4K'da bellek: 1440 ölçeğinde çizilir, karede büyütülür
        val (t0, t1) = aralik(e, k); if (t1 - t0 < 100) return null
        val z = iz(a); val zb = if (k.foto) 0L else t0; val zs = if (k.foto) 0L else t1; val dn = Arka.donusum(a)
        val (dw, dh) = Geometri.boyut(k, W, H); val buy = bas.s * (dn?.get(0) ?: 1f); val px = dw * buy; val py = dh * buy
        val r = z?.an(zb); val basBoy = if (r != null) r.boy * py else kisa * 0.46f
        // ---- dış çizgi (yerel piksel) ----
        val ko = z?.kontur(zb, zs); val taban = if (r != null) r.en * px * 0.18f else kisa * 0.07f
        fun uz(yan: Int): (Float, Float) -> Float = if (ko == null) { y0, y1 ->   // varsayılan baş: elips
            val R = basBoy / 2f; var m = 0f; for (i in 0..4) { val v = ((y0 + (y1 - y0) * i / 4f) - R) / R; if (abs(v) < 1f) m = max(m, kisa * 0.17f * kotlin.math.sqrt(1f - v * v)) }; max(taban, m)
        } else { y0, y1 -> val d = ko[yan]; var m = 0f; val o = EtrafHesap.SATIR / py
            for (j in floor(y0 * o).toInt()..ceil(y1 * o).toInt()) if (j in d.indices && !d[j].isNaN()) m = max(m, d[j] * px)
            max(taban, m) }
        // ---- kare sınırı: baş süre boyunca nereye gidiyorsa orada da sığsın ----
        val kenar = kisa * 0.035f; val lx = ArrayList<Float>(); val ly = ArrayList<Float>()
        if (z != null) for (i in 0..15) { val n = z.an(zb + (zs - zb) * i / 15); val c = Geometri.ciktiya(k, n.cx, n.ust, W, H, bas); val (cx, cy) = Arka.ileri(dn, c.first / W, c.second / H); lx += cx * W; ly += cy * H }
        else { lx += W * 0.5f; ly += H * 0.36f - basBoy * 0.3f }
        lx.sort(); ly.sort(); fun p(l: List<Float>, f: Float) = l[(l.lastIndex * f).roundToInt()]
        val sn = EtrafHesap.Sinir(-(p(lx, 0.1f) - kenar), W - kenar - p(lx, 0.9f), -(p(ly, 0.1f) - kenar), H - kenar - p(ly, 0.9f))
        // ---- yazı ----
        val st = stil(e.stil); val tac = e.yer == "tac"; val alinti = e.stil == "alinti"; val bosluk = kisa * (0.006f + 0.07f * e.uzak.coerceIn(0f, 1f))
        val metin = (if (e.stil == "kalin") e.metin.uppercase(TR) else e.metin).let { if (alinti && tac) "“" + it.trim().trim('"', '“', '”') + "”" + (if (e.kim.isBlank()) "" else "\n— " + e.kim.trim().uppercase(TR)) else if (alinti) it.trim().trim('"', '“', '”') else it }
        val ince = tac && e.stil == "kalin"      // Taç'ta Kalın: aralıklı ince büyük harfler (onaylanan örnek)
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = if (ince) Yazilar.mont600 else tip(e.stil); textSize = 100f; if (ince) letterSpacing = 0.18f; if (e.stil == "fisilti") { if (!tac) textSkewX = -0.12f; style = Paint.Style.FILL_AND_STROKE } }
        val km = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Yazilar.mont600; textSize = 100f; letterSpacing = 0.04f }
        val rr = Rect(); val renk = e.renk.toInt(); val renk2 = e.renk2.toInt(); val boyut = e.boyut.coerceIn(0.4f, 2f)
        class Kel(val sinir: RectF, val ciz: (Canvas) -> Unit, val sil: Boolean = false, val alta: Boolean = false, val sure: Float = 280f)
        val kel = ArrayList<Kel>(); val sigdi: Boolean; val fs: Float
        /** Gölge + (Fısıltı'da) sıcak ışık + yazı. */
        fun cizim(c: Canvas, p: Paint, f: Float, r: Int, yaz: (Paint) -> Unit) {
            p.color = r; if (p.style == Paint.Style.FILL_AND_STROKE) p.strokeWidth = f * 0.011f; p.setShadowLayer(f * 0.15f, 0f, f * 0.05f, if (e.stil == "fisilti") 0x80000000.toInt() else 0xA0000000.toInt()); yaz(p)
            if (e.stil == "fisilti") { p.setShadowLayer(f * 0.10f, 0f, 0f, 0x90FFE1BE.toInt()); yaz(p) }
        }
        if (tac) {
            val l = EtrafHesap.satirlar(metin, e.stil, "tac"); val g = l.map { pt.measureText(it) / 100f }
            val t = EtrafHesap.tac(g, uz(0), uz(1), sn, basBoy, bosluk, kisa * st.enCok * (if (ince) 0.45f else 0.62f), kisa * 0.042f, boyut); sigdi = t.sigdi; fs = t.fs; pt.textSize = fs
            for ((i, s) in l.withIndex()) {
                val R = t.r[i]; val tum = g[i] * fs; val oval = RectF(-R, t.cy - R, R, t.cy + R); val derece = Math.toDegrees((tum / R).toDouble()).toFloat()
                val yol = Path().apply { addArc(oval, -90f - derece / 2f, min(359f, derece + 12f)) }; val yr = if (alinti && i == l.lastIndex && s.startsWith("— ")) renk2 else renk
                val b = R + fs * 1.35f; val yarim = tum / R / 2f; val yb = (if (yarim >= 1.57f) 1f else kotlin.math.sin(yarim)) * b + fs * 0.5f
                val sinir = RectF(-yb, t.cy - b, yb, t.cy - R * kotlin.math.cos(yarim) + fs * 0.6f); var bas0 = 0     // yalnız yayın kapladığı yer
                for (w in s.split(' ')) { val x = pt.measureText(s, 0, bas0); bas0 = min(s.length, bas0 + w.length + 1)
                    kel += Kel(sinir, { c -> cizim(c, pt, fs, yr) { p -> c.drawTextOnPath(w, yol, x, 0f, p) } }) }
            }
        } else {
            val yan = if (e.yer == "sag") 1 else -1; val u = uz(if (yan < 0) 0 else 1); val kim = if (alinti) e.kim.trim().uppercase(TR) else ""
            fun dene(fazla: Int): Pair<List<String>, EtrafHesap.Sonuc> {
                val l = EtrafHesap.satirlar(metin, e.stil, e.yer, fazla)
                val m = l.mapIndexed { i, s -> pt.getTextBounds(s, 0, s.length, rr); EtrafHesap.Murekkep(rr.left / 100f, rr.right / 100f, 1f, st.ara) }.toMutableList()
                if (kim.isNotEmpty()) m += EtrafHesap.Murekkep(0f, 1.9f + km.measureText(kim) / 100f, 0.36f, 1.08f)
                return l to EtrafHesap.yan(m, yan, u, sn, basBoy, bosluk, kisa * st.enCok, kisa * (if (e.stil == "fisilti") 0.055f else 0.045f), boyut, if (alinti) 0.72f else 0f)
            }
            // dar yerde bir-iki satır daha: yalnız yazı belirgin büyüyorsa (her ek satır %14 büyüme ister)
            var en = dene(0); var puan = 0f; if ('\n' !in metin.trim() && e.stil != "fisilti") for (x in 0..3) { val d = if (x == 0) en else dene(x); if (d.first.size < en.first.size + (if (x == 0) 0 else 1) && x > 0) break
                var q2 = d.second.fs * (if (d.second.sigdi) 1f else 0.5f); repeat(x) { q2 *= 0.86f }; if (q2 > puan) { puan = q2; en = d } }
            val (l, s) = en; sigdi = s.sigdi; fs = s.fs; pt.textSize = fs; val pay = fs * 0.42f
            if (alinti) { val q2 = Paint(pt).apply { textSize = fs * 2.2f }; q2.getTextBounds("“", 0, 1, rr); val y = s.y[0] - fs * 0.80f - rr.bottom
                val r0 = Rect().also { pt.getTextBounds(l[0], 0, l[0].length, it) }; val x = s.x[0] + r0.left - rr.left
                val b = RectF(x + rr.left - pay, y + rr.top - pay, x + rr.right + pay, y + rr.bottom + pay); kel += Kel(b, { c -> cizim(c, q2, fs, renk2) { p -> c.drawText("“", x, y, p) } }) }
            for ((i, z2) in l.withIndex()) {
                var b0 = 0; val yr = if (e.stil == "kalin" && i % 2 == 1) renk2 else renk
                for (w in z2.split(' ')) { val x = s.x[i] + pt.measureText(z2, 0, b0); val y = s.y[i]; b0 = min(z2.length, b0 + w.length + 1); val g = pt.measureText(w)
                    kel += Kel(RectF(x - pay, y - fs * 1.35f, x + g + pay, y + fs * 0.85f), { c -> cizim(c, pt, fs, yr) { p -> c.drawText(w, x, y, p) } }) }
            }
            if (kim.isNotEmpty()) { val i = l.size; val f = fs * 0.36f; km.textSize = f; val x = s.x[i]; val y = s.y[i]; val g = f * 1.9f + km.measureText(kim)
                kel += Kel(RectF(x - pay, y - fs, x + g + pay, y + fs * 0.6f), { c -> cizim(c, km, fs * 0.6f, renk2) { p -> c.drawRect(x, y - f * 0.42f, x + f * 1.5f, y - f * 0.30f, p); c.drawText(kim, x + f * 1.9f, y, p) } }) }
            if (e.stil == "firca") { val i = l.lastIndex; pt.getTextBounds(l[i], 0, l[i].length, rr); val x = s.x[i] + rr.left; val g = max(rr.width().toFloat(), fs * 1.2f); val y = s.y[i] + fs * 0.42f; val yol = Darbe.yol(x, y, g, fs * 0.14f); val qp = Paint(Paint.ANTI_ALIAS_FLAG)
                kel += Kel(RectF(x - pay, y - fs * 0.5f - g * 0.08f, x + g + pay, y + fs * 0.4f), { c -> cizim(c, qp, fs * 0.7f, renk2) { p -> c.drawPath(yol, p) } }, sil = true, alta = true, sure = 320f) }
        }
        // ---- parçalar tek görselde; başlangıç köşesi (bx, by) başın üst ortasına göre ----
        val b = RectF(kel[0].sinir); for (x in kel) b.union(x.sinir)
        val bx = floor(b.left); val by = floor(b.top); val gw = ceil(b.right - bx).toInt().coerceIn(2, 3000); val gh = ceil(b.bottom - by).toInt().coerceIn(2, 4000)
        val adim = EtrafHesap.gelisAraligi(kel.size, t1 - t0)
        val g = YaziGelis(gw, gh, kel.mapIndexed { i, x -> YaziParca(if (e.kelime) i * adim else 0f, if (e.kelime) x.sure else 350f, x.sil && e.kelime, RectF(x.sinir).apply { offset(-bx, -by) }, x.alta) { c -> val n = c.save(); c.translate(-bx, -by); x.ciz(c); c.restoreToCount(n) } })
        return EtrafGorsel(e.id, g, bx, by, fs * 0.42f, 1f / q, z, zb, r?.en ?: 1f, bas.s, t0, t1, e.sonMs >= 0 && t1 < (if (k.foto) k.fotoSureMs else k.sonMs), sigdi, basBoy)
    }
}

/** Hazır yazı: görsel + başın izine göre yeri. */
class EtrafGorsel(val id: String, val gelis: YaziGelis, private val bx: Float, private val by: Float, private val pay: Float, private val f: Float, private val iz: EtrafHesap.Iz?, private val refMs: Long,
                  private val refEn: Float, private val basS: Float, val t0: Long, val t1: Long, private val solar: Boolean, val sigdi: Boolean, private val basBoy: Float) {
    /** cx, cy: merkez (0…1), olcek: bitmap pikseli → çıktı pikseli. */
    class Yer(val cx: Float, val cy: Float, val hw: Float, val hh: Float, val olcek: Float)
    fun gorunur(ms: Long) = ms in t0..t1
    fun alfa(ms: Long, tam: Boolean): Float = if (!gorunur(ms)) 0f else if (tam || !solar) 1f else ((t1 - ms) / 250f).coerceIn(0f, 1f)
    fun yer(a: Arkada, k: Klip, ms: Long, an: Yuz.An, W: Int, H: Int, ofsX: Float, ofsY: Float): Yer {
        val n = iz?.an(if (k.foto) 0L else ms); val o: Float; val x: Float; val y: Float
        if (n == null) { o = 1f; x = W * 0.5f; y = H * 0.36f - basBoy * f * 0.3f } else {
            val c = Geometri.ciktiya(k, n.cx, n.ust, W, H, an); val (cx, cy) = Arka.ileri(Arka.donusum(a), c.first / W, c.second / H); x = cx * W; y = cy * H
            o = ((n.en / refEn.coerceAtLeast(0.01f)).coerceIn(0.7f, 1.4f) * an.s / basS.coerceAtLeast(0.01f)).coerceIn(0.5f, 2f) }
        val s = f * o; val g = gelis.gen * s; val yk = gelis.yuk * s; val pp = pay * s
        // kare içinde tut: görünen yazı (gölge payı hariç) kenara dayanır, kesilmez
        fun tut(m: Float, boy: Float, T: Int): Float { val h = boy / 2f - pp; return if (h * 2f >= T) T / 2f else m.coerceIn(h, T - h) }
        val mx = tut(x + (bx + gelis.gen / 2f) * s + ofsX * W, g, W); val my = tut(y + (by + gelis.yuk / 2f) * s + ofsY * H, yk, H)
        return Yer(mx / W, my / H, g / 2f / W, yk / 2f / H, s)
    }
}

/** Etrafındaki yazının bindirmesi (klibin kendi efektlerinde; geçişte klip ile birlikte gider). dogrudan: damga doğrudan klip içi zaman (tek tuval geçişte gelen klip). */
class EtrafBindirme(private val a: Arkada, private val e: EtrafYazi, private val k: Klip, private val g: EtrafGorsel, private val W: Int, private val H: Int, cizelgeBas: Long,
                    private val ofsMs: Long, private val dogrudan: Boolean = false, private val an: (Long) -> Yuz.An) : OlcBindirme() {
    private val saat = Saat(cizelgeBas)
    private fun yerel(us: Long) = if (dogrudan) us / 1000 else saat.yerelMs(us) + ofsMs
    private fun ms(y: Long) = if (k.foto) y else k.basMs + y
    override fun getBitmap(presentationTimeUs: Long): Bitmap { val m = ms(yerel(presentationTimeUs)); return if (g.gorunur(m)) g.gelis.kare((m - g.t0).toFloat()) else g.gelis.tam }
    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val y = yerel(presentationTimeUs); val m = ms(y); val al = g.alfa(m, false)
        if (al <= 0.004f) return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
        val r = g.yer(a, k, m, an(y), W, H, e.ofsX, e.ofsY)
        return Yerlesim(g.gelis.tam, r.cx * 2f - 1f, 1f - r.cy * 2f, 0f, 0f).ayar(StaticOverlaySettings.Builder(), W, H, r.olcek).setScale(r.olcek, r.olcek).setAlphaScale(al).build()
    }
    companion object {
        fun hepsi(k: Klip, W: Int, H: Int, i: Int, tamMs: Long, cizelgeBas: Long, ofsMs: Long, dogrudan: Boolean = false): List<EtrafBindirme> {
            val a = k.arkada ?: return emptyList(); if (a.etraf.none { it.metin.isNotBlank() }) return emptyList()
            fun an(y: Long) = Yuz.an(k, W, H, if (k.kenBurns) y.toFloat() / tamMs.coerceAtLeast(1) else 0f, i, tamMs / 1000f)
            return a.etraf.mapNotNull { e -> try { Etraf.hazirla(a, e, k, W, H, an(0))?.let { EtrafBindirme(a, e, k, it, W, H, cizelgeBas, ofsMs, dogrudan, ::an) } } catch (x: Throwable) { Kayit.hata("etrafında yazı", x); null } }
        }
    }
}
