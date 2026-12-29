package app.studyo.android

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 5.72: ZIP albümü okuyucu. */
class ZipOkuTest {
    private fun <T> ac(b: ByteArray, f: (ZipOku) -> T): T { val d = File.createTempFile("zip", ".zip")
        try { d.writeBytes(b); return FileInputStream(d).use { f(ZipOku(it.channel)) } } finally { d.delete() } }
    private fun ZipOku.oku(i: Int) = ByteArrayOutputStream().also { ac(ogeler[i], it) }.toByteArray()
    private val a = ByteArray(300_000) { (it * 31 % 251).toByte() }; private val b = ByteArray(70_000) { (it % 7).toByte() }
    private fun zip(vararg l: Pair<String, ByteArray>) = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z -> for ((ad, v) in l) { z.putNextEntry(ZipEntry(ad)); z.write(v); z.closeEntry() } } }.toByteArray()

    /** Sitelerin indirirken ürettiği biçim: sıkıştırılmamış, boyut verinin ARDINDAN yazılır. */
    private fun akisZip(ad: String, v: ByteArray): ByteArray {
        val n = ad.toByteArray(); val crc = CRC32().apply { update(v) }.value.toInt()
        fun buf(k: Int, f: ByteBuffer.() -> Unit) = ByteBuffer.allocate(k).order(ByteOrder.LITTLE_ENDIAN).apply(f).array()
        val yerel = buf(30) { putInt(0x04034b50); putShort(20); putShort(0x0808); putShort(0); putInt(0); putInt(0); putInt(0); putInt(0); putShort(n.size.toShort()); putShort(0) }
        val sonra = buf(16) { putInt(0x08074b50); putInt(crc); putInt(v.size); putInt(v.size) }
        val lb = 46 + n.size; val ly = 30 + n.size + v.size + 16
        val liste = buf(46) { putInt(0x02014b50); putShort(20); putShort(20); putShort(0x0808); putShort(0); putInt(0); putInt(crc); putInt(v.size); putInt(v.size); putShort(n.size.toShort()); putShort(0); putShort(0); putShort(0); putShort(0); putInt(0); putInt(0) }
        val son = buf(22) { putInt(0x06054b50); putShort(0); putShort(0); putShort(1); putShort(1); putInt(lb); putInt(ly); putShort(0) }
        return yerel + n + v + sonra + liste + n + son
    }

    @Test fun fotografVeVideolarZiptekiSirayla() = ac(zip("Köy Albümü/düğün_123_o.jpg" to a, "Köy Albümü/oku.txt" to b, "__MACOSX/._x.jpg" to b, "a.PNG" to b, "film.MP4" to b)) { z ->
        assertEquals(listOf("düğün_123_o.jpg", "a.PNG", "film.MP4"), z.ogeler.map { it.kisaAd }); assertEquals(listOf("foto", "foto", "video"), z.ogeler.map { it.tur })
        assertEquals(1, z.atlanan); assertArrayEquals(a, z.oku(0)); assertArrayEquals(b, z.oku(1))
    }
    @Test fun boyutuSonradanYazilanZipAcilir() = ac(akisZip("foto_1_o.jpg", a)) { z -> assertArrayEquals(a, z.oku(0)) }
    @Test fun yarimInenZipAnlasilirHataVerir() {
        val t = zip("a.jpg" to a, "b.jpg" to b)
        val m = runCatching { ac(t.copyOf(t.size / 2)) { it.ogeler.size } }.exceptionOrNull()
        assertTrue(m is ZipOku.Bozuk && m.message!!.contains("eksik inmiş"))
    }
    @Test fun bozukFotografYakalanirDigeriOkunur() {
        val t = akisZip("a.jpg", a); t[1000] = (t[1000] + 1).toByte()
        ac(t) { z -> assertTrue(runCatching { z.oku(0) }.exceptionOrNull() is ZipOku.Bozuk) }
    }
    @Test fun adlar() {
        assertEquals("kac.jpg", ZipOku.guvenliAd("../../kac.jpg")); assertEquals("a_b.jpg", ZipOku.guvenliAd("x\\a:b.jpg"))
        assertEquals("Şefin.jpg", ZipOku.adCoz(byteArrayOf(0xDE.toByte(), 'e'.code.toByte(), 'f'.code.toByte(), 'i'.code.toByte(), 'n'.code.toByte(), '.'.code.toByte(), 'j'.code.toByte(), 'p'.code.toByte(), 'g'.code.toByte()), false))
        assertEquals(listOf("albüm 1.zip", "albüm 2.zip", "albüm 10.zip"), listOf("albüm 10.zip", "albüm 2.zip", "albüm 1.zip").sortedWith(ZipOku.DOGAL))
        assertEquals(null, ZipOku.tur("klasor.jpg/")); assertEquals(null, ZipOku.tur(".gizli.jpg"))
    }
}
