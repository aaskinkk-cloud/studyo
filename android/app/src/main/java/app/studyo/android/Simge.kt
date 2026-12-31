package app.studyo.android

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size

/** Uygulamanın kendi çizgi simgeleri (24×24). Ek kitaplık yok; APK büyümez. */
object Simgeler {
    private val cizgi = mapOf(
        "geri" to "M19 12H5M12 19l-7-7 7-7",
        // 3.63: kapak düzenleyici
        // 3.67: hareketli yazı (T + hız çizgileri)
        "hareketli_yazi" to "M3 6h11M8.5 6v13M16 10h5M17 14h4M18 18h3",
        // 3.70: ayar arama
        "ara" to "M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM21 21l-4.35-4.35",
        // 3.71: tam ekran / küçült
        "tamekran" to "M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5",
        // 3.73: televizyon
        "tv" to "M3 5h18v11H3zM8 20h8M12 16v4",
        // 3.74: yüz turu · kanca yazısı
        "yuz" to "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM9 10h.01M15 10h.01M8.5 14.5c1.9 1.8 5.1 1.8 7 0",
        // 3.75: ekran sürekli açık (telefon + ışık)
        "ekran_acik" to "M8 3h8a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM11 18h2M12 7v3M10.2 8.5h3.6",
        // 3.81: bağlantı (albüm)
        "baglanti" to "M10 13a5 5 0 0 0 7.5.5l3-3a5 5 0 0 0-7-7l-1.7 1.7M14 11a5 5 0 0 0-7.5-.5l-3 3a5 5 0 0 0 7 7l1.7-1.7",
        "kanca" to "M14 3v11a5 5 0 1 1-10 0v-2M14 3l3 3M4 12l2.5 2.5",
        // 4.74: klip sıralama (takvim · karıştır)
        "takvim" to "M4 6h16v14H4zM4 10h16M8 3v4M16 3v4M8 14h2M14 14h2M8 17h2",
        "karistir" to "M16 3h5v5M4 20L21 3M21 16v5h-5M15 15l6 6M4 4l5 5",
        "kucult" to "M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5",
        "izgara" to "M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z",
        "fotoekle" to "M14 4H5a1 1 0 0 0-1 1v14a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-9M4 17l5-5 4 4 2-2 5 5M18 3v6M15 6h6",
        // 3.53: Renk bölümü ve Kırp
        "palet" to "M12 3a9 9 0 0 0 0 18c1.2 0 2-.8 2-1.8 0-.5-.2-.9-.5-1.2-.3-.3-.5-.7-.5-1.2 0-1 .8-1.8 1.8-1.8H17a4 4 0 0 0 4-4c0-4.4-4-8-9-8zM7.5 11.5h.01M10 7.5h.01M15 7.5h.01",
        "r_palet" to "M12 3a9 9 0 0 0 0 18c1.2 0 2-.8 2-1.8 0-.5-.2-.9-.5-1.2-.3-.3-.5-.7-.5-1.2 0-1 .8-1.8 1.8-1.8H17a4 4 0 0 0 4-4c0-4.4-4-8-9-8zM7.5 11.5h.01M10 7.5h.01M15 7.5h.01",
        "r_beyaz" to "M3 17h18M5 13l3-6 3 4 2-3 4 5M16 5h.01",
        "r_keskin" to "M12 3l9 16H3zM12 9v5M12 17h.01",
        "r_damla" to "M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z",
        "r_termo" to "M10 4a2 2 0 0 1 4 0v9.5a4 4 0 1 1-4 0zM12 9v7",
        "kirp" to "M6 2v14a2 2 0 0 0 2 2h14M2 6h14a2 2 0 0 1 2 2v14",
        "g_hafif" to "M3 15c3-3 5-3 8 0s5 3 8 0M5 9c2-2 4-2 6 0s4 2 6 0",
        "g_akis" to "M3 12c3-5 6-5 9 0s6 5 9 0M16 8l4 4-4 4",
        "h_yakin" to "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14M21 21l-5-5M8 11h6M11 8v6",
        "h_uzak" to "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14M21 21l-5-5M8 11h6",
        "h_sag" to "M4 12h15M13 6l6 6-6 6",
        "h_sol" to "M20 12H5M11 6l-6 6 6 6",
        "h_yukari" to "M12 20V5M6 11l6-6 6 6",
        "h_asagi" to "M12 4v15M6 13l6 6 6-6",
        "h_sabit" to "M4 6h16v12H4zM9 12h6",
        "h_odak" to "M12 3v4M12 17v4M3 12h4M17 12h4M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6",
        "goz" to "M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12zM12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6",
        "gozkapali" to "M3 3l18 18M10.6 6.1A10 10 0 0 1 12 6c6 0 9.5 6 9.5 6a17 17 0 0 1-3 3.6M6.5 7.5C4 9.2 2.5 12 2.5 12s3.5 6 9.5 6a9.6 9.6 0 0 0 4.6-1.2M9.9 9.9a3 3 0 0 0 4.2 4.2",
        "sessiz" to "M11 5L6 9H2v6h4l5 4zM23 9l-6 6M17 9l6 6",
        "sol" to "M15 6l-6 6 6 6",
        "g_yok" to "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM5.6 5.6l12.8 12.8",
        "g_capraz" to "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z",
        "g_kaydir" to "M4 4v16M20 12H9M13 8l-4 4 4 4",
        "g_buyu" to "M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5",
        "g_siyah" to "M21 12.8A9 9 0 1 1 11.2 3 7 7 0 0 0 21 12.8z",
        "g_beyaz" to "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4",
        "g_yakin" to "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM21 21l-4.3-4.3M11 8v6M8 11h6",
        "eksi" to "M5 12h14",
        "kaydet" to "M5 3h11l4 4v14H5zM8 3v5h8V3M8 21v-7h9v7",
        "disa" to "M12 15V3M7 8l5-5 5 5M5 13v8h14v-8",
        "asagi" to "M6 9l6 6 6-6",
        "makas" to "M6 9a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM6 21a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM20 4L8.1 15.9M14.5 14.5L20 20M8.1 8.1L12 12",
        "nota" to "M9 18V5l12-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM21 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z",
        "metin" to "M4 7V4h16v3M9 20h6M12 4v16",
        "yildiz" to "M12 2l3.1 6.3 6.9 1-5 4.9 1.2 6.8-6.2-3.2-6.2 3.2 1.2-6.8-5-4.9 6.9-1z",
        "sihir" to "M15 4V2M15 16v-2M8 9h2M20 9h2M17.8 11.8L19 13M17.8 6.2L19 5M3 21l9-9M12.2 6.2L11 5",
        "gecis" to "M17 2l4 4-4 4M3 11V9a3 3 0 0 1 3-3h15M7 22l-4-4 4-4M21 13v2a3 3 0 0 1-3 3H3",
        "kadraj" to "M6 2v14a2 2 0 0 0 2 2h14M18 22V8a2 2 0 0 0-2-2H2",
        "hareket" to "M5 9l-3 3 3 3M9 5l3-3 3 3M15 19l-3 3-3-3M19 9l3 3-3 3M2 12h20M12 2v20",
        "klip" to "M3 5h18v14H3zM3 10h18M8 5v5M13 5v5M18 5v5",
        "ekle" to "M12 5v14M5 12h14",
        "katman" to "M12 2L2 7l10 5 10-5zM2 17l10 5 10-5M2 12l10 5 10-5",
        "bicim" to "M3 6h18v12H3zM7 10v4M17 10v4",
        "ses" to "M11 5L6 9H2v6h4l5 4zM19 5a10 10 0 0 1 0 14M15.5 8.5a5 5 0 0 1 0 7",
        "mikrofon" to "M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3zM19 10v2a7 7 0 0 1-14 0v-2M12 19v3M8 22h8",
        "takip" to "M12 2v4M12 18v4M2 12h4M18 12h4M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8z",
        "firca" to "M20 4L10.5 13.5M4 21c2.5 0 6.5-.5 6.5-4a3 3 0 0 0-6 0c0 2-1.5 3-.5 4z",   // 5.57
        "arkada" to "M2.5 15L7 4l4.5 11M4 11.5h6M16.5 13a2.7 2.7 0 1 0 0-5.4 2.7 2.7 0 0 0 0 5.4zM11 21a5.5 5.5 0 0 1 11 0",   // 5.56: harfin önünde kişi
        "etraf" to "M12 15a3.2 3.2 0 1 0 0-6.4 3.2 3.2 0 0 0 0 6.4zM6.5 21a5.5 5.5 0 0 1 11 0M3.5 12a8.5 8.5 0 0 1 17 0",   // 5.79: başın çevresinde yay
        "altyazi" to "M3 5h18v14H3zM7 15h4M13 15h4M7 11h2M11 11h6",
        "logo" to "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zM12 12a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM6.2 18.5a7 7 0 0 1 11.6 0",
        "kapak" to "M3 3h18v18H3zM8.5 10a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3zM21 15l-5-5L5 21",
        "uygula" to "M20 6L9 17l-5-5",
        "ileri" to "M9 6l6 6-6 6",
        "gorunum" to "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zM12 2v20",
        "menu" to "M12 6h.01M12 12h.01M12 18h.01",
        "basa" to "M5 5v14",
        "tuval" to "M4 8V4h4M16 4h4v4M20 16v4h-4M8 20H4v-4M8 9h8v6H8z",
        "prompter" to "M4 4h16v12H4zM8 20h8M12 16v4M7 8h10M7 11h7",
        "sag" to "M5 12h14M12 5l7 7-7 7",
        "t_cagri" to "M5 19m-2.5 0a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M6.8 17.2L11 10h10M11 7h8",
        "t_kose" to "M5 19m-2.5 0a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M5 16.5V9h15M8 6h9",
        "t_igne" to "M12 19m-2.5 0a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0M12 16.5V9M9 9h6M8 5h8",
        "t_kutu" to "M4 4h16v8H4zM7 8h10M12 12v5M12 19m-1.5 0a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0",
        "cift" to "M1.5 12.5l4.5 4.5L16 7M10.5 16l1 1L22 7",
        "gerial" to "M9 14L4 9l5-5M4 9h11a5 5 0 0 1 0 10h-3",
        "yinele" to "M15 14l5-5-5-5M20 9H9a5 5 0 0 0 0 10h3",
        "cogalt" to "M9 9h11v11H9zM5 15H4V4h11v1",
        "sil" to "M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14",
        "sure" to "M10 2h4M12 14l3-3M12 22a8 8 0 1 0 0-16 8 8 0 0 0 0 16z",   // 5.06: kronometre
        "yuztara" to "M4 8V5a1 1 0 0 1 1-1h3M16 4h3a1 1 0 0 1 1 1v3M20 16v3a1 1 0 0 1-1 1h-3M8 20H5a1 1 0 0 1-1-1v-3M9 10h.01M15 10h.01M9.5 15a3.5 3.5 0 0 0 5 0",
        "dalga" to "M3 10v4M7 7v10M11 4v16M15 7v10M19 10v4",   // 5.05: ses dalgası
        "konumalt" to "M4 13v6h16v-6M9 16h6",   // 5.05: Altta · Ortada · Üstte
        "konumorta" to "M5 7h14M8 12h8M5 17h14",
        "konumust" to "M4 19h16M7 11l5-5 5 5",
        "bulutindir" to "M4 14.9A7 7 0 1 1 15.7 8h1.8a4.5 4.5 0 0 1 2.5 8.2M12 12v9M8 17l4 4 4-4",   // 5.04
        "kapat" to "M18 6L6 18M6 6l12 12",
        "degistir" to "M21 12a9 9 0 0 1-15 6.7L3 16M3 12a9 9 0 0 1 15-6.7L21 8M21 3v5h-5M3 21v-5h5",
        "yukle" to "M12 3v12M7 10l5 5 5-5M5 21h14",
        "pil" to "M3 8h16v8H3zM21 11v2M6 11v2",
        "kisi" to "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21a8 8 0 0 1 16 0M3 7V3h4M21 7V3h-4",
        "baslik" to "M4 5h9v4H4zM4 11h14v4H4zM4 17h7v3H4z",
        "zil" to "M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9M13.7 21a2 2 0 0 1-3.4 0",
        "kalp" to "M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1-1.1a5.5 5.5 0 0 0-7.8 7.8l1 1.1L12 21l7.8-7.5 1-1.1a5.5 5.5 0 0 0 0-7.8z",
    )
    private val dolu = mapOf(
        "oynat" to "M8 5v14l11-7z",
        "durdur" to "M6 5h4v14H6zM14 5h4v14h-4z",
        "onceki" to "M6 6h2v12H6zM9.5 12L18 18V6z",
        "sonraki" to "M16 6h2v12h-2zM6 18l8.5-6L6 6z",
        "yarim" to "M12 2a10 10 0 0 0 0 20z",
        "g_capraz" to "M12 3a9 9 0 0 0 0 18z",
        "g_erime" to "M4 4h3v3H4zM10 4h3v3h-3zM16 4h3v3h-3zM7 7h3v3H7zM13 7h3v3h-3zM4 10h3v3H4zM10 10h3v3h-3zM16 10h3v3h-3zM7 13h3v3H7zM13 13h3v3h-3zM4 16h3v3H4zM10 16h3v3h-3zM16 16h3v3h-3z",
        "basa" to "M19 6l-10 6 10 6z",
    )
    private val onbellek = HashMap<String, ImageVector>()

    fun al(ad: String): ImageVector = onbellek.getOrPut(ad) {
        val b = ImageVector.Builder(name = ad, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        dolu[ad]?.let { b.addPath(pathData = addPathNodes(it), fill = SolidColor(Color.White)) }
        cizgi[ad]?.let {
            b.addPath(pathData = addPathNodes(it), fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }
        if (ad == "gorunum") b.addPath(pathData = addPathNodes(dolu.getValue("yarim")), fill = SolidColor(Color.White))
        b.build()
    }
}

@Composable
fun Simge(ad: String, renk: Color, boy: Dp = 22.dp, modifier: Modifier = Modifier) =
    Icon(Simgeler.al(ad), contentDescription = null, tint = renk, modifier = modifier.size(boy))
