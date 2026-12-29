package app.studyo.android

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.zip.CRC32
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * 5.72: ZIP albümü okuyucu (Android'siz; ZipOkuTest ile sınanır). Dosyayı kopyalamadan, yerinde okur.
 * Java'nın ZipInputStream'i kullanılmaz: siteler ZIP'i indirirken üretir (boyut sonradan yazılır); sıkıştırılmamış fotoğraf + sonradan yazılan
 * boyut birleşince ZipInputStream hata verir. Burada dosyanın sonundaki içindekiler listesi okunur; 4 GB'tan büyük ZIP (ZIP64) de açılır.
 */
class ZipOku(private val k: FileChannel) {
    /** @param tur "foto" | "video" · yer: dosya bilgisinin ZIP içindeki yeri */
    data class Oge(val ad: String, val tur: String, val yontem: Int, val sikisik: Long, val acik: Long, val crc: Long, val yer: Long, val sifreli: Boolean) {
        /** Klasörsüz ad. */
        val kisaAd: String get() = ad.replace('\\', '/').substringAfterLast('/')
    }
    class Bozuk(m: String) : IOException(m)

    /** ZIP'teki fotoğraf ve videolar, ZIP'teki sırayla. atlanan: fotoğraf/video olmayan dosya sayısı. */
    val ogeler: List<Oge>
    var atlanan = 0; private set

    init { ogeler = listele() }

    private fun oku(yer: Long, n: Int): ByteBuffer {
        val b = ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN); var p = yer
        while (b.hasRemaining()) { val r = k.read(b, p); if (r <= 0) throw Bozuk("ZIP dosyası eksik inmiş ya da bozuk"); p += r }
        b.flip(); return b
    }
    private fun ByteBuffer.u2(i: Int) = getShort(i).toInt() and 0xFFFF
    private fun ByteBuffer.u4(i: Int) = getInt(i).toLong() and 0xFFFFFFFFL

    private fun listele(): List<Oge> {
        val boy = k.size()
        if (boy < 22) throw Bozuk("ZIP dosyası eksik inmiş ya da bozuk")
        // içindekiler listesinin yeri dosyanın sonunda yazar (en çok 64 KB yorumdan önce)
        val n = minOf(boy, 65_557L).toInt(); val son = oku(boy - n, n)
        var e = n - 22
        while (e >= 0 && son.getInt(e) != 0x06054b50) e--
        if (e < 0) throw Bozuk("ZIP dosyası eksik inmiş ya da bozuk")
        var adet = son.u2(e + 10).toLong(); var lb = son.u4(e + 12); var ly = son.u4(e + 16)
        if (adet == 0xFFFFL || lb == 0xFFFFFFFFL || ly == 0xFFFFFFFFL) {      // ZIP64
            val ey = boy - n + e
            if (ey >= 20) { val y = oku(ey - 20, 20)
                if (y.getInt(0) == 0x07064b50) { val z = oku(y.getLong(8), 56)
                    if (z.getInt(0) != 0x06064b50) throw Bozuk("ZIP dosyası bozuk"); adet = z.getLong(32); lb = z.getLong(40); ly = z.getLong(48) } }
        }
        if (lb < 0 || ly < 0 || ly + lb > boy || lb > 200_000_000L) throw Bozuk("ZIP dosyası eksik inmiş ya da bozuk")
        val l = oku(ly, lb.toInt()); val c = ArrayList<Oge>(); var i = 0
        while (i + 46 <= lb && l.getInt(i) == 0x02014b50) {
            val bayrak = l.u2(i + 8); val yontem = l.u2(i + 10); val crc = l.u4(i + 16)
            var sik = l.u4(i + 20); var acik = l.u4(i + 24); val an = l.u2(i + 28); val xn = l.u2(i + 30); val yn = l.u2(i + 32); var yer = l.u4(i + 42)
            if (i + 46 + an + xn > lb) throw Bozuk("ZIP dosyası bozuk")
            val ab = ByteArray(an) { j -> l.get(i + 46 + j) }
            var x = i + 46 + an; val xs = x + xn
            while (x + 4 <= xs) { val id = l.u2(x); val xb = l.u2(x + 2)
                if (id == 1) { var q = x + 4; val qs = minOf(x + 4 + xb, xs)      // ZIP64 alanları yalnız gerekenler, bu sırayla
                    if (acik == 0xFFFFFFFFL && q + 8 <= qs) { acik = l.getLong(q); q += 8 }
                    if (sik == 0xFFFFFFFFL && q + 8 <= qs) { sik = l.getLong(q); q += 8 }
                    if (yer == 0xFFFFFFFFL && q + 8 <= qs) yer = l.getLong(q) }
                x += 4 + xb }
            val ad = adCoz(ab, bayrak and 0x800 != 0); val t = tur(ad)
            if (t != null) c += Oge(ad, t, yontem, sik, acik, crc, yer, bayrak and 1 != 0) else if (!ad.endsWith("/") && !gizli(ad)) atlanan++
            i += 46 + an + xn + yn
        }
        return c
    }

    /** Bir öğeyi dosyaya açar ve sağlamasını (CRC) denetler. */
    fun ac(o: Oge, c: OutputStream) {
        if (o.sifreli) throw Bozuk("şifreli")
        val b = oku(o.yer, 30); if (b.getInt(0) != 0x04034b50) throw Bozuk("ZIP içinde bozuk")
        val veri = o.yer + 30 + b.u2(26) + b.u2(28)
        val ham: InputStream = Parca(veri, o.sikisik)
        val inf = if (o.yontem == 8) Inflater(true) else null
        try {
            val g = when (o.yontem) { 0 -> ham; 8 -> InflaterInputStream(ham, inf, 64 * 1024); else -> throw Bozuk("desteklenmeyen sıkıştırma (${o.yontem})") }
            val t = ByteArray(256 * 1024); val s = CRC32(); var top = 0L
            while (true) { val r = g.read(t); if (r < 0) break; c.write(t, 0, r); s.update(t, 0, r); top += r
                if (top > o.acik) throw Bozuk("ZIP içinde bozuk") }      // yazılan boyuttan büyük çıkan dosya (bozuk ya da kötü niyetli)
            if (top != o.acik || s.value != o.crc) throw Bozuk("ZIP içinde bozuk")
        } finally { inf?.end() }
    }

    private inner class Parca(private var p: Long, private var kalan: Long) : InputStream() {
        override fun read(): Int { val t = ByteArray(1); return if (read(t, 0, 1) < 0) -1 else t[0].toInt() and 0xFF }
        override fun read(b: ByteArray, o: Int, n: Int): Int {
            if (n == 0) return 0; if (kalan <= 0) return -1
            val r = k.read(ByteBuffer.wrap(b, o, minOf(n.toLong(), kalan).toInt()), p)
            if (r <= 0) throw Bozuk("ZIP dosyası eksik inmiş ya da bozuk")
            p += r; kalan -= r; return r
        }
    }

    companion object {
        private val FOTO = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")
        private val VIDEO = setOf("mp4", "mov", "m4v", "3gp", "mkv", "webm")
        /** Mac'in gölge dosyaları ve gizli dosyalar. */
        fun gizli(ad: String): Boolean { val s = ad.replace('\\', '/'); return s.startsWith("__MACOSX/") || s.substringAfterLast('/').startsWith(".") }
        fun tur(ad: String): String? { if (ad.endsWith("/") || gizli(ad)) return null
            return when (ad.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)) { in FOTO -> "foto"; in VIDEO -> "video"; else -> null } }
        /** Ad UTF-8 değilse (eski Windows ZIP'leri) Türkçe Windows harfleriyle okunur. */
        fun adCoz(b: ByteArray, utf8: Boolean): String {
            if (!utf8) try { return Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString() } catch (_: java.nio.charset.CharacterCodingException) {
                return String(b, runCatching { charset("windows-1254") }.getOrDefault(Charsets.ISO_8859_1)) }
            return String(b, Charsets.UTF_8)
        }
        /** Dosya adı olarak güvenli kısa ad (klasör ve özel işaretler atılır, uzantı korunur). */
        fun guvenliAd(ad: String): String { val s = ad.replace('\\', '/').substringAfterLast('/').replace(Regex("[\\p{Cntrl}:*?\"<>|]"), "_")
            val uz = s.substringAfterLast('.', ""); return s.substringBeforeLast('.').take(60).trim('.', ' ').ifEmpty { "dosya" } + if (uz.isEmpty()) "" else ".$uz" }
        private val SAYI = Regex("\\d+|\\D+")
        /** "albüm 2.zip" < "albüm 10.zip" */
        val DOGAL = Comparator<String> { a, b -> val x = SAYI.findAll(a.lowercase()).map { it.value }.toList(); val y = SAYI.findAll(b.lowercase()).map { it.value }.toList()
            for (i in 0 until minOf(x.size, y.size)) { val p = x[i]; val q = y[i]
                val c = if (p[0].isDigit() && q[0].isDigit()) p.trimStart('0').let { m -> val r = q.trimStart('0'); if (m.length != r.length) m.length - r.length else m.compareTo(r) } else p.compareTo(q)
                if (c != 0) return@Comparator c }
            x.size - y.size }
    }
}
