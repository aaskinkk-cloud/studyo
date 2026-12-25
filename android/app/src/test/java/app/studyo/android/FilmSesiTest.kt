package app.studyo.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.Normalizer

class FilmSesiTest {
    @Test fun okunus() {
        fun o(a: String, b: String) = assertEquals(b, Normalizer.normalize(OkunusTr.hazirla(a), Normalizer.Form.NFC).removeSurrounding("<tr>", "</tr>"))
        o("Nüfusun %25'i oradaydı.", "Nüfusun yüzde yirmi beşi oradaydı.")
        o("Toplam 12.450 lira ödedi, 3,5 saat bekledi.", "Toplam on iki bin dört yüz elli lira ödedi, üç buçuk saat bekledi.")
        o("Dr. Ahmet Bey 15:30'da geldi", "Dr. Ahmet Bey on beş otuzda geldi.")
        o("XIV. yüzyılda yapıldı.", "on dördüncü yüzyılda yapıldı.")
        o("24.12.2026 tarihinde 4'ü gitti.", "yirmi dört aralık iki bin yirmi altı tarihinde dördü gitti.")
    }
    /** Film sesleri gerçek modelle üretilir (FILM_SES klasörü verilmişse); süre ve ses düzeyi denetlenir, dosyalar incelenmek üzere yazılır. */
    @Test fun sesUret() {
        val d = System.getenv("FILM_SES")?.let { File(it) }; assumeTrue(d != null && FilmSesi.hazir(d))
        FilmSesi(d!!).use { f -> for (s in FilmSesi.SESLER) {
            val c = "Ağacın dibine geldiğimde, elmaların uzaktan göründüğünden daha güzel olduğuna şahit oldum."
            val t0 = System.nanoTime(); val x = f.oku(c, s, 1f, 1f, 16)!!; val sn = x.size / 44100f
            println("SES ${s.kod} $sn sn, uretim ${(System.nanoTime() - t0) / 1e9}")
            assertTrue("${s.kod} süre $sn", sn in 4f..11f); val tepe = x.maxOf { kotlin.math.abs(it) }; assertTrue("${s.kod} tepe $tepe", tepe in 0.2f..0.98f)
            val b = ByteBuffer.allocate(x.size * 4).order(ByteOrder.LITTLE_ENDIAN); x.forEach { b.putFloat(it) }; File(d, "cikti_${s.kod}.f32").writeBytes(b.array())
        } }
    }
}
