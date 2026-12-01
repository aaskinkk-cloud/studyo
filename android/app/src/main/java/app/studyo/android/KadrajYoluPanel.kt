package app.studyo.android

import android.graphics.Bitmap
import android.graphics.Paint
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

/** 4.75: Önizleme üstü (Düzenle › Klip › Kadraj yolu, duraklatılmışken): görüntünün TAMAMI (kadraj dışında kalanlar dahil), şu anki
 *  kadraj (beyaz çerçeve, dışı karartılır), numaralı noktalar ve sıra çizgisi. Dokun = o anda o yeri göster (nokta) · numaraya dokun = seç ·
 *  numarayı sürükle = taşı. Videoda arka plan o anki karedir. */
@Composable
fun KadrajYoluKatmani(vm: EditorDurum, p: Proje, i: Int, k: Klip, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val konum by vm.konum.collectAsState()
    val secN by vm.yolSecili.collectAsState()
    val yerel = (konum - vm.baslangic(i)).coerceIn(0L, p.zKlip(i).sureMs)
    // arka plan: fotoğraf bir kez; videoda o anki kare (yenisi gelene kadar eskisi durur — kararmaz)
    var bmp by remember(k.uri) { mutableStateOf<Bitmap?>(null) }
    val kareAn = if (k.foto) 0L else yerel / 200L
    LaunchedEffect(k.uri, kareAn) {
        val b = withContext(Dispatchers.IO) {
            runCatching { if (k.foto) YuzTur.onizlemeResmi(k.uri) else Medya.kare(ctx, Uri.parse(k.uri), k.basMs + yerel, 720) }.getOrNull()
        }
        if (b != null) bmp = b
    }
    val kSon by rememberUpdatedState(k)
    var boyut by remember { mutableStateOf(IntSize.Zero) }
    var surukle by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    val yog = LocalDensity.current
    val (W, H) = remember(p.bicim) { Disa.boyut(p.bicim, 1080) }
    val b = bmp
    fun cerceve(): Pair<Offset, Size> {
        val g = (b?.width ?: k.gen).toFloat().coerceAtLeast(1f)
        val h = (b?.height ?: k.yuk).toFloat().coerceAtLeast(1f)
        val sc = min(boyut.width / g, boyut.height / h)
        val w = g * sc; val hh = h * sc
        return Offset((boyut.width - w) / 2f, (boyut.height - hh) / 2f) to Size(w, hh)
    }
    fun ekrana(x: Float, y: Float): Offset { val (o, s) = cerceve(); return Offset(o.x + x * s.width, o.y + y * s.height) }
    fun goruntuye(e: Offset): Offset? { val (o, s) = cerceve(); if (s.width < 2f) return null
        val x = (e.x - o.x) / s.width; val y = (e.y - o.y) / s.height
        return if (x in -0.05f..1.05f && y in -0.05f..1.05f) Offset(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f)) else null }
    fun yakin(e: Offset, pay: Float): Int? = kSon.yol.sortedBy { it.ms }.withIndex().map { (j, n) -> j to (ekrana(n.x, n.y) - e).getDistance() }
        .filter { it.second < pay }.minByOrNull { it.second }?.first

    Box(modifier.background(Color.Black).onSizeChanged { boyut = it }
        .pointerInput(k.id, i) { detectTapGestures { e ->
            val j = yakin(e, 24.dp.toPx())
            if (j != null) { vm.yolSecili.value = if (vm.yolSecili.value == j) -1 else j; return@detectTapGestures }
            goruntuye(e)?.let { vm.yolNoktaEkle(i, it.x, it.y) }
        } }
        .pointerInput(k.id, i) {
            var j = -1
            detectDragGestures(
                onDragStart = { e -> j = yakin(e, 30.dp.toPx()) ?: -1; if (j >= 0) { vm.yolSecili.value = j; goruntuye(e)?.let { surukle = j to it } } },
                onDragEnd = { surukle?.let { (n, o) -> vm.yolNoktaTasi(i, n, o.x, o.y) }; surukle = null; j = -1 },
                onDragCancel = { surukle = null; j = -1 }) { ch, _ ->
                if (j < 0) return@detectDragGestures
                ch.consume(); goruntuye(ch.position)?.let { surukle = j to it }
            }
        }) {
        if (b != null) {
            val (o, s) = cerceve()
            androidx.compose.foundation.Image(b.asImageBitmap(), null, Modifier.offset { IntOffset(o.x.roundToInt(), o.y.roundToInt()) }
                .size(with(yog) { s.width.toDp() }, with(yog) { s.height.toDp() }))
        }
        Canvas(Modifier.fillMaxSize()) {
            val (o, s) = cerceve(); if (s.width < 2f) return@Canvas
            val noktalar = k.yol.sortedBy { it.ms }.mapIndexed { j, n -> surukle?.takeIf { it.first == j }?.let { n.copy(x = it.second.x, y = it.second.y) } ?: n }
            val (vw, vh) = KadrajYolu.pencere(k, W, H)
            fun pencereRect(cx: Float, cy: Float): Pair<Offset, Size> {
                val x0 = (cx - vw / 2f).coerceIn(0f, 1f - vw); val y0 = (cy - vh / 2f).coerceIn(0f, 1f - vh)
                return Offset(o.x + x0 * s.width, o.y + y0 * s.height) to Size(vw * s.width, vh * s.height)
            }
            // şu anki kadraj: dışı karartılır, çerçeve beyaz
            val (sx, sy) = if (noktalar.isEmpty()) Yuz.odakNokta(k) else KadrajYolu.konum(k.copy(yol = noktalar), yerel / 1000f)
            val (ro, rs) = pencereRect(sx, sy)
            val koyu = Color.Black.copy(alpha = 0.45f)
            fun kr(a: Offset, w: Float, h: Float) { if (w > 0.5f && h > 0.5f) drawRect(koyu, a, Size(w, h)) }
            kr(o, s.width, ro.y - o.y)
            kr(Offset(o.x, ro.y + rs.height), s.width, o.y + s.height - ro.y - rs.height)
            kr(Offset(o.x, ro.y), ro.x - o.x, rs.height)
            kr(Offset(ro.x + rs.width, ro.y), o.x + s.width - ro.x - rs.width, rs.height)
            drawRect(Color.White, ro, rs, style = Stroke(2.dp.toPx()))
            // seçili noktanın göstereceği alan (kesik çerçeve)
            noktalar.getOrNull(secN)?.let { n ->
                val (po, ps) = pencereRect(n.x, n.y)
                drawRect(Renk.turuncu, po, ps, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx()))))
            }
            for (j in 0 until noktalar.size - 1) drawLine(Color.White.copy(alpha = 0.6f), ekrana(noktalar[j].x, noktalar[j].y), ekrana(noktalar[j + 1].x, noktalar[j + 1].y), 1.5.dp.toPx())
            val r = 13.dp.toPx()
            val yazi = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 13.sp.toPx(); typeface = android.graphics.Typeface.DEFAULT_BOLD }
            val zaman = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 10.5.sp.toPx(); color = android.graphics.Color.WHITE
                setShadowLayer(4f, 0f, 1f, android.graphics.Color.BLACK) }
            noktalar.forEachIndexed { j, n ->
                val c = ekrana(n.x, n.y); val on = j == secN
                drawCircle(Color.Black.copy(alpha = 0.35f), r + 3.dp.toPx(), c)
                drawCircle(if (on) Renk.turuncu else Color.White, r, c)
                yazi.color = android.graphics.Color.BLACK
                drawContext.canvas.nativeCanvas.drawText("${j + 1}", c.x, c.y - (yazi.descent() + yazi.ascent()) / 2f, yazi)
                drawContext.canvas.nativeCanvas.drawText(sureOndalik(n.ms) + " sn", c.x, c.y + r + 13.sp.toPx(), zaman)
            }
        }
        // 4.79: yol boşken kısa yönerge; nokta varken yalnız küçük zaman çipi sol üstte (dokunulan yerleri örtmez)
        if (k.yol.isEmpty()) Text("İstediğin ana getir · göstermek istediğin yere dokun",
            color = Color.White, fontSize = 11.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp).clip(RoundedCornerShape(10.dp))
                .background(Color(0x99000000)).padding(horizontal = 9.dp, vertical = 3.dp))
        else Text("${sureOndalik(yerel)} sn", color = Color.White, fontSize = 10.sp, modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
            .clip(RoundedCornerShape(8.dp)).background(Color(0x80000000)).padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

/** 4.75: Düzenle › Klip › Kadraj yolu — hazır yönler, geçiş yumuşaklığı, nokta listesi. ✓✓ bütün kliplere (süreye oranlı) · ✓ yalnız bu klip. */
@Composable
fun KadrajYoluSayfasi(vm: EditorDurum, p: Proje, sec: Int, k: Klip) {
    val secN by vm.yolSecili.collectAsState()
    LaunchedEffect(k.id) { vm.yolSecili.value = -1 }
    Kart("Kadraj yolu · klip ${sec + 1}", hepsine = { vm.yolHepsine(sec) }, buna = { vm.mesaj.value = "Yalnız bu klibe uygulandı" }) {
        Text("Videoyu durdur, istediğin ana getir ve önizlemede göstermek istediğin yere dokun. Kamera o anda oraya varır; noktalar arasında yumuşakça kayar.",
            color = Renk.soluk, fontSize = 12.sp)
        if (k.yol.isNotEmpty() && !k.kenBurns) Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Hareket kapalı (Sabit): yol çalışmıyor.", color = Renk.turuncu, fontSize = 12.sp, modifier = Modifier.weight(1f))
            SimgeDugme("oynat", "Hareketi aç", Modifier.width(84.dp), renk = Renk.turuncu) { vm.klipGuncelleId(k.id) { it.copy(kenBurns = true) } }
        }
        YolBaslik("HAZIR YÖN")
        Row(Modifier.fillMaxWidth()) {
            listOf(Triple("yukari", "Aşağıdan yukarı", "h_yukari"), Triple("asagi", "Yukarıdan aşağı", "h_asagi"),
                Triple("sag", "Soldan sağa", "h_sag"), Triple("sol", "Sağdan sola", "h_sol")).forEachIndexed { j, (y, ad, sm) ->
                SimgeDugme(sm, ad, Modifier.weight(1f), renk = tonRenk(j, "")) { vm.yolHazir(sec, y) }
            }
        }
        YolBaslik("GEÇİŞ")
        Row(Modifier.fillMaxWidth()) {
            KadrajYolu.GECIS.entries.forEachIndexed { j, (g, sn) ->
                SecimKarti(KadrajYolu.GECIS_AD[g] ?: g, if (sn <= 0f) "tüm ara" else String.format(java.util.Locale("tr"), "%.1f sn", sn), k.yolGecis == g,
                    Modifier.weight(1f), sira = j) { vm.yolGecisDegis(sec, g) }
            }
        }
        val l = k.yol.sortedBy { it.ms }
        if (l.isNotEmpty()) {
            YolBaslik("NOKTALAR (${l.size})")
            l.forEachIndexed { j, n ->
                val on = j == secN
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp)).background(if (on) Renk.kart2 else Color.Transparent)
                    .clickable { vm.yolSecili.value = if (on) -1 else j; vm.git(vm.baslangic(sec) + n.ms) }.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(if (on) Renk.turuncu else Renk.yazi), contentAlignment = Alignment.Center) {
                        Text("${j + 1}", color = Renk.zemin, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                    Text("${sureOndalik(n.ms)} sn · ${yerAdi(n)}", color = Renk.yazi, fontSize = 12.5.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    SimgeDugme("oynat", "Git", Modifier.width(50.dp), renk = tonRenk(0, "")) { vm.yolSecili.value = j; vm.git(vm.baslangic(sec) + n.ms) }
                    SimgeDugme("basa", "An=şimdi", Modifier.width(64.dp), renk = tonRenk(2, "")) { vm.yolNoktaSimdi(sec, j) }
                    SimgeDugme("sil", "Sil", Modifier.width(46.dp), renk = Renk.kirmizi) { vm.yolNoktaSil(sec, j) }
                }
            }
            var onay by remember(k.id) { mutableStateOf(false) }
            LaunchedEffect(onay) { if (onay) { kotlinx.coroutines.delay(3000); onay = false } }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                SimgeDugme("oynat", "Baştan oynat", Modifier.weight(1f), renk = tonRenk(1, "")) { vm.git(vm.baslangic(sec)); vm.player.play() }
                SimgeDugme("sil", if (onay) "Emin misin?" else "Yolu kaldır", Modifier.weight(1f), renk = Renk.kirmizi) { if (onay) { vm.yolTemizle(sec); onay = false } else onay = true }
            }
        }
        AcilirNot("Görüntü kareyi doldurur, kamera yalnız kayar (siyah kenar olmaz). İlk noktadan önce ilk noktada, son noktadan sonra son noktada durur. " +
            "Akıcı: iki nokta arasındaki sürenin tamamında yavaşça kayar. Yavaş/Orta/Hızlı: noktaya varmadan o kadar saniye önce kalkar, arada durur. " +
            "Başlarken ve dururken hız yumuşakça artar/azalır; birden geçiş yok. Aynı anın 0,3 sn yakınına dokunmak yeni nokta eklemez, o noktayı taşır. " +
            "Yol varken bu klipte yüz turu ve otomatik hareket uygulanmaz. Klip döndürülürse yol kaldırılır.")
    }
}

private fun yerAdi(n: YolNoktasi): String {
    val d = when { n.y < 0.34f -> "üst"; n.y > 0.66f -> "alt"; else -> "orta" }
    val y = when { n.x < 0.34f -> " sol"; n.x > 0.66f -> " sağ"; else -> "" }
    return d + y
}

@Composable
private fun YolBaslik(metin: String) {
    Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(1.dp).background(Renk.cizgi))
    Text(metin, color = Renk.soluk.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
}
