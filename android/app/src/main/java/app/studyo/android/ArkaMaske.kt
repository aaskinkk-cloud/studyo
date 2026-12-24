package app.studyo.android

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/* 5.56 — ARKADA YAZI: öndeki kişinin / nesnenin kare kare maskesi (tek dosya).
   Tarama bir kez yapılır (ArkaTara); önizleme ve dışa aktarma AYNI dosyayı okur → ekranda görülen, kaydedilenle aynıdır.
   Dosya: "ARK1", en, boy, kare sayısı; her kare: zaman (kaynak ms), ağırlık merkezi x/y, en üst nokta, alan (0…1), sıkıştırılmış 8 bit maske.
   Bu dosyada Android bağımlılığı yoktur (hesap masaüstünde de sınanır). */

/** Taramada toplanan bir kare. */
class ArkaKare(val ms: Long, var x: Float, var y: Float, var ust: Float, var alan: Float, var veri: ByteArray)

/** Yumuşatılmış nesne konumu: merkez (0…1), en üst nokta (0…1), boy ölçüsü (alanın karekökü). */
class ArkaIz(val x: Float, val y: Float, val ust: Float, val s: Float)

class ArkaMaske private constructor(val w: Int, val h: Int, val ms: LongArray, private val veri: Array<ByteArray>,
                                    x: FloatArray, y: FloatArray, ust: FloatArray, alan: FloatArray) {
    val sayi: Int get() = ms.size
    private val iz: Array<ArkaIz>?     // hiçbir karede nesne yoksa null

    init {
        val var_ = BooleanArray(ms.size) { alan[it] > EN_AZ_ALAN }
        iz = if (var_.none { it }) null else {
            val s = FloatArray(ms.size) { sqrt(alan[it]) }
            for (d in listOf(x, y, ust, s)) doldur(d, var_)
            val a = yumusat(x); val b = yumusat(y); val c = yumusat(ust); val e = yumusat(s)
            Array(ms.size) { ArkaIz(a[it], b[it], c[it], e[it]) }
        }
    }

    /** Boş karelerin konumu en yakın dolu karelerden (arada kalan doğrusal) tamamlanır. */
    private fun doldur(d: FloatArray, v: BooleanArray) {
        var once = -1
        for (i in d.indices) if (v[i]) {
            if (once < 0) for (j in 0 until i) d[j] = d[i]
            else for (j in once + 1 until i) d[j] = d[once] + (d[i] - d[once]) * (ms[j] - ms[once]) / (ms[i] - ms[once]).toFloat()
            once = i
        }
        if (once >= 0) for (j in once + 1 until d.size) d[j] = d[once]
    }

    /** Zamanda ortalanmış Gauss: bütün kareler önceden bilindiği için yazı nesnenin GERİSİNDE KALMAZ (gecikmesiz), titremez. */
    private fun yumusat(d: FloatArray): FloatArray = FloatArray(d.size) { i ->
        var t = 0f; var a = 0f
        for (yon in intArrayOf(-1, 1)) {
            var j = if (yon < 0) i else i + 1
            while (j in d.indices) {
                val dt = abs(ms[j] - ms[i]).toFloat(); if (dt > 3f * SIGMA_MS) break
                val g = exp(-dt * dt / (2f * SIGMA_MS * SIGMA_MS)); t += d[j] * g; a += g; j += yon
            }
        }
        t / a
    }

    /** t anından önceki (ya da ona eşit) son kare; hepsinden önceyse 0. */
    fun sira(t: Long): Int { val i = ms.binarySearch(t); return (if (i >= 0) i else -i - 2).coerceIn(0, ms.size - 1) }

    /** Tarama bu anı kapsıyor mu (klip sonradan uzatıldıysa yeni kısım taranmamıştır). */
    fun kapsar(t: Long): Boolean = ms.size == 1 || (t >= ms.first() - PAY_MS && t <= ms.last() + PAY_MS)

    /** İki kare arasındaki oran: 0 = önceki kare, 1 = sonraki. */
    fun oran(t: Long, i: Int): Float = if (i >= ms.size - 1) 0f else ((t - ms[i]).toFloat() / (ms[i + 1] - ms[i]).coerceAtLeast(1)).coerceIn(0f, 1f)

    fun konum(t: Long): ArkaIz? {
        val z = iz ?: return null
        val i = sira(t); val f = oran(t, i); val a = z[i]; if (f <= 0f) return a
        val b = z[i + 1]
        return ArkaIz(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f, a.ust + (b.ust - a.ust) * f, a.s + (b.s - a.s) * f)
    }

    /** i. karenin maskesi (w×h bayt; 0 = arka plan, 255 = öndeki nesne). */
    fun coz(i: Int, cikti: ByteArray = ByteArray(w * h)): ByteArray { ac(veri[i], cikti); return cikti }

    companion object {
        const val EN_AZ_ALAN = 0.002f
        private const val SIGMA_MS = 110f
        private const val PAY_MS = 250L
        private const val IMZA = 0x41524B31   // "ARK1"

        fun sikistir(m: ByteArray): ByteArray {
            val d = Deflater(Deflater.BEST_SPEED); d.setInput(m); d.finish()
            val o = ByteArrayOutputStream(m.size / 16 + 64); val b = ByteArray(16384)
            while (!d.finished()) { val n = d.deflate(b); o.write(b, 0, n) }
            d.end(); return o.toByteArray()
        }
        fun ac(v: ByteArray, cikti: ByteArray) {
            val f = Inflater(); f.setInput(v); var n = 0
            while (n < cikti.size && !f.finished()) { val k = f.inflate(cikti, n, cikti.size - n); if (k == 0 && (f.needsInput() || f.needsDictionary())) break; n += k }
            f.end()
        }

        /** Maskeden kare bilgisi. Güveni düşük (< 90) kalıntılar konuma katılmaz. */
        fun olc(ms: Long, m: ByteArray, w: Int, h: Int): ArkaKare {
            var sx = 0.0; var sy = 0.0; var n = 0; var ust = -1; val esikSatir = max(2, w / 80)
            for (y in 0 until h) { var satir = 0
                for (x in 0 until w) if ((m[y * w + x].toInt() and 255) >= 128) { sx += x; satir++ }
                if (satir > 0) { sy += y.toDouble() * satir; n += satir }
                if (ust < 0 && satir >= esikSatir) ust = y }
            return if (n == 0) ArkaKare(ms, 0.5f, 0.5f, 0.5f, 0f, sikistir(m))
            else ArkaKare(ms, ((sx / n + 0.5) / w).toFloat(), ((sy / n + 0.5) / h).toFloat(), max(0, ust).toFloat() / h, n.toFloat() / (w * h), sikistir(m))
        }

        /** Bir-iki karelik kopmalar (model o karede nesneyi kaçırdı) önceki kareyle kapatılır: yazı bir an öne atlayıp göz kırpmaz. */
        fun onar(l: List<ArkaKare>) {
            for (i in 1 until l.size) {
                val o = l[i - 1].alan; if (o < EN_AZ_ALAN || l[i].alan >= o * 0.45f) continue
                val sonra = (i + 1..min(i + 2, l.size - 1)).any { l[it].alan >= o * 0.6f }
                if (sonra) { val a = l[i - 1]; l[i].x = a.x; l[i].y = a.y; l[i].ust = a.ust; l[i].alan = a.alan; l[i].veri = a.veri }
            }
        }

        fun yaz(f: File, w: Int, h: Int, l: List<ArkaKare>) {
            f.parentFile?.mkdirs(); val g = File(f.path + ".tmp")
            DataOutputStream(g.outputStream().buffered()).use { o ->
                o.writeInt(IMZA); o.writeInt(w); o.writeInt(h); o.writeInt(l.size)
                for (k in l) { o.writeLong(k.ms); o.writeFloat(k.x); o.writeFloat(k.y); o.writeFloat(k.ust); o.writeFloat(k.alan); o.writeInt(k.veri.size); o.write(k.veri) }
            }
            if (!g.renameTo(f)) { f.delete(); if (!g.renameTo(f)) throw java.io.IOException("Maske dosyası yazılamadı") }
        }

        fun oku(f: File): ArkaMaske? {
            if (!f.isFile) return null
            DataInputStream(f.inputStream().buffered()).use { d ->
                if (d.readInt() != IMZA) return null
                val w = d.readInt(); val h = d.readInt(); val n = d.readInt()
                if (w !in 8..4096 || h !in 8..4096 || n !in 1..200_000) return null
                val ms = LongArray(n); val x = FloatArray(n); val y = FloatArray(n); val u = FloatArray(n); val a = FloatArray(n)
                val v = Array(n) { i -> ms[i] = d.readLong(); x[i] = d.readFloat(); y[i] = d.readFloat(); u[i] = d.readFloat(); a[i] = d.readFloat()
                    ByteArray(d.readInt()).also { d.readFully(it) } }
                return ArkaMaske(w, h, ms, v, x, y, u, a)
            }
        }

        private val bellek = object : LinkedHashMap<String, ArkaMaske>(4, 0.75f, true) {
            override fun removeEldestEntry(e: MutableMap.MutableEntry<String, ArkaMaske>?): Boolean = size > 4
        }
        /** Dosyadan (bellekte tutarak). Dosya bozuk ya da yoksa null. */
        fun al(yol: String): ArkaMaske? {
            if (yol.isEmpty()) return null
            synchronized(bellek) { bellek[yol] }?.let { return it }
            val m = try { oku(File(yol)) } catch (_: Exception) { null } ?: return null
            synchronized(bellek) { bellek[yol] = m }
            return m
        }
    }
}

/** Dokunularak seçilen nesnenin kareler boyunca izlenmesi: her karede ayrı nesnelerin küçük izleri (KG×KH) örtüşmeyle birbirine bağlanır. */
object ArkaBag {
    const val KG = 48; const val KH = 48
    fun kucuk(m: ByteArray, w: Int, h: Int): BooleanArray = BooleanArray(KG * KH) { i ->
        (m[((i / KG) * h / KH + h / (2 * KH)).coerceAtMost(h - 1) * w + ((i % KG) * w / KG + w / (2 * KG)).coerceAtMost(w - 1)].toInt() and 255) >= 128 }
    fun ortusme(a: BooleanArray, b: BooleanArray): Float { var k = 0; var t = 0
        for (i in a.indices) { if (a[i] && b[i]) k++; if (a[i] || b[i]) t++ }
        return if (t == 0) 0f else k.toFloat() / t }

    /** @return her karede seçilen nesnenin sırası (-1 = o karede yok). bas: dokunulan kare, nesne: dokunulan nesnenin sırası. */
    fun bagla(kareler: List<List<BooleanArray>>, bas: Int, nesne: Int): IntArray {
        val s = IntArray(kareler.size) { -1 }; s[bas] = nesne
        for (yon in intArrayOf(1, -1)) {
            var son = kareler[bas][nesne]; var i = bas + yon
            while (i in kareler.indices) {
                var en = -1; var enO = 0.12f
                kareler[i].forEachIndexed { j, m -> val o = ortusme(son, m); if (o > enO) { enO = o; en = j } }
                if (en >= 0) { s[i] = en; son = kareler[i][en] }     // kaybolursa son görüldüğü yerde beklenir
                i += yon
            }
        }
        return s
    }

    /** Dokunulan noktaya düşen (yoksa en yakın) nesne; hiç nesne yoksa -1. */
    fun noktada(l: List<BooleanArray>, x: Float, y: Float): Int {
        val px = (x * KG).toInt().coerceIn(0, KG - 1); val py = (y * KH).toInt().coerceIn(0, KH - 1)
        val ic = l.indices.filter { l[it][py * KG + px] }.minByOrNull { j -> l[j].count { it } }   // iç içeyse küçük olan
        if (ic != null) return ic
        var en = -1; var enD = (KG * KG / 16)
        l.forEachIndexed { j, m -> for (i in m.indices) if (m[i]) { val dx = i % KG - px; val dy = i / KG - py; val d = dx * dx + dy * dy; if (d < enD) { enD = d; en = j } } }
        return en
    }
}
