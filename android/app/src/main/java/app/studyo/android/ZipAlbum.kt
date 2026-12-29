package app.studyo.android

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.StatFs
import java.io.Closeable
import java.io.File
import java.io.FileInputStream

/** 5.72 (Ahmet: "Flickr albümlerimi zipli indiriyorum, Stüdyo bunları açsın"): ZIP seçilir ya da paylaşılır, içindeki fotoğraf ve videolar projeye girer. */
object ZipAlbum {
    val TURLER = arrayOf("application/zip", "application/x-zip-compressed", "application/x-zip")
    /** Dosya seçicilerde fotoğraf + video + ZIP. */
    val SECIM = arrayOf("image/*", "video/*") + TURLER

    fun mi(ctx: Context, u: Uri): Boolean {
        val tip = if (u.scheme == ContentResolver.SCHEME_CONTENT) runCatching { ctx.contentResolver.getType(u) }.getOrNull() ?: "" else ""
        if (tip in TURLER) return true
        if (tip.startsWith("image/") || tip.startsWith("video/")) return false
        return Medya.adBoyut(ctx, u).first.endsWith(".zip", ignoreCase = true)
    }
    /** Yeni projenin adı: tek ZIP ise albümün adı. */
    fun projeAdi(ctx: Context, l: List<Uri>): String? = l.singleOrNull()?.takeIf { mi(ctx, it) }?.let { Medya.adBoyut(ctx, it).first.substringBeforeLast('.').trim().take(60).ifEmpty { null } }

    /** Açık ZIP. kapatınca (varsa) geçici kopya silinir. */
    class Acik(val oku: ZipOku, private val kapa: () -> Unit) : Closeable { override fun close() = kapa() }

    fun ac(ctx: Context, u: Uri): Acik {
        // telefondaki dosya kopyalanmadan yerinde okunur
        runCatching {
            val pfd = ctx.contentResolver.openFileDescriptor(u, "r") ?: return@runCatching null
            val fis = FileInputStream(pfd.fileDescriptor)
            try {
                if (pfd.statSize <= 0) throw java.io.IOException("yerinde okunamıyor")
                Acik(ZipOku(fis.channel)) { runCatching { fis.close() }; runCatching { pfd.close() } }
            } catch (e: Throwable) { runCatching { fis.close() }; runCatching { pfd.close() }; throw e }
        }.onFailure { if (it is ZipOku.Bozuk) throw it }.getOrNull()?.let { return it }
        // buluttan gelen dosya: önce telefona alınır
        val boy = Medya.adBoyut(ctx, u).second; yer(ctx, boy.coerceAtLeast(0))
        val f = File(ctx.cacheDir, "zip_" + yeniId() + ".zip")
        try {
            (ctx.contentResolver.openInputStream(u) ?: throw java.io.IOException("dosya okunamadı")).use { g -> f.outputStream().use { g.copyTo(it, 1024 * 1024) } }
            val fis = FileInputStream(f)
            return try { Acik(ZipOku(fis.channel)) { runCatching { fis.close() }; f.delete() } } catch (e: Throwable) { fis.close(); throw e }
        } catch (e: Throwable) { f.delete(); throw e }
    }

    /** Fotoğraflar küçültülüp saklanır (≈4 MB), videolar olduğu gibi. */
    fun gereken(l: List<ZipOku.Oge>): Long = l.sumOf { if (it.tur == "foto") minOf(it.acik, 4_000_000L) else it.acik }
    fun yer(ctx: Context, gerek: Long) {
        val bos = StatFs(ctx.filesDir.path).availableBytes
        if (gerek + 300_000_000L > bos) throw java.io.IOException("yer yetersiz (${Medya.mb(gerek)} gerekiyor, ${Medya.mb(bos)} boş)")
    }

    /** Öğeyi açar: fotoğraf geçici klasöre (hazırlanınca silinir), video uygulamanın kalıcı klasörüne. */
    fun cikar(ctx: Context, z: Acik, o: ZipOku.Oge): File {
        val ad = ZipOku.guvenliAd(o.ad)
        val f = if (o.tur == "video") File(Depo.dizin("medya"), yeniId() + "." + ad.substringAfterLast('.', "mp4").lowercase()) else File(gecici(ctx), ad)
        try { f.outputStream().buffered(256 * 1024).use { z.oku.ac(o, it) } } catch (e: Throwable) { f.delete(); throw e }
        return f
    }
    private fun gecici(ctx: Context) = File(ctx.cacheDir, "zipfoto").apply { mkdirs() }
    fun temizle(ctx: Context) { runCatching { gecici(ctx).deleteRecursively() } }
}
