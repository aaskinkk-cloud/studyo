package app.studyo.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** 5.23 (Ahmet: "telefondan eklediğim müzikte Instagram gibi kesme, bölüm çaldırma yok"):
 *  ŞARKININ BÖLÜMÜ — bütün şarkının ses dalgası; üstünde videoda çalacak süre kadar pencere. Pencereyi parmakla kaydır (ya da
 *  dalgaya dokun), ▶ Dinle seçili bölümü çalar. Ritim noktaları dalgada çizgi; "Ritme oturt" pencereyi en yakın vuruşa getirir.
 *  BAŞLAMA ANI — müzik videonun başından değil oynatıcının bulunduğu andan başlayabilir.
 *  GEÇİŞ — müzik başlarken video sesi süzülerek kısılır, müzik süzülerek açılır · GERİ DÖNÜŞ — seçilen anda müzik kısılır, video
 *  sesi geri gelir · VİDEO SONU SOLMA — ikisi birlikte söner. Önizleme ve dışa aktarma aynı zarfı kullanır (Model.muzikSolma / videoSesKat). */
/** 5.27 (Ahmet: "Instagram gibi olsun, basit olsun"): şarkının çalacak kısmını seçen ses dalgası. Pencere = videoda çalacak süre.
 *  Pencereyi kaydır ya da dalgaya dokun. otoCal: seçili kısım kendiliğinden döngüde çalar (Instagram'daki gibi), bırakınca yeni yerden. */
@Composable
fun BolumSecici(vm: EditorDurum, p: Proje, m: Muzik, otoCal: Boolean, buyuk: Boolean = false) {
    val ctx = LocalContext.current
    val dalga by produceState<FloatArray?>(null, m.uri) { value = Dalga.oku(ctx, m.uri) }
    val vurus = remember(dalga) { dalga?.let { Dalga.vuruslar(it) } ?: LongArray(0) }
    val d = if (m.sureMs > 0) m.sureMs else (dalga?.size ?: 0) * Dalga.ADIM_MS
    val pencere = (muzikBitis(m, p.toplamMs) - m.videoBasMs).coerceAtLeast(1000).coerceAtMost(d.coerceAtLeast(1000))
    val enCok = (d - pencere).coerceAtLeast(0)
    var bas by remember(m.uri, m.kaynakBasMs) { mutableLongStateOf(m.kaynakBasMs.coerceIn(0, enCok)) }
    var surukle by remember { mutableStateOf(false) }
    fun yaz(v: Long) { val x = v.coerceIn(0, enCok); bas = x; vm.muzikDegis { it.copy(kaynakBasMs = x) } }

    val dinle = remember { ExoPlayer.Builder(ctx).build() }
    var caliyor by remember { mutableStateOf(otoCal) }
    var calKonum by remember { mutableLongStateOf(-1L) }
    DisposableEffect(Unit) { onDispose { dinle.release() } }
    // seçili kısım çalar; otoCal'da sonuna gelince başa sarar; sürüklerken susar, bırakınca yeni yerden
    LaunchedEffect(caliyor, bas, surukle) {
        if (!caliyor || surukle) { dinle.pause(); calKonum = -1; return@LaunchedEffect }
        vm.player.pause()
        if (dinle.currentMediaItem == null) { dinle.setMediaItem(MediaItem.fromUri(m.uri)); dinle.prepare() }
        dinle.volume = 1f; dinle.seekTo(bas); dinle.play()
        val son = bas + minOf(pencere, 30_000)
        while (caliyor) {
            calKonum = dinle.currentPosition
            if (calKonum >= son || dinle.playbackState == androidx.media3.common.Player.STATE_ENDED) {
                if (otoCal) { dinle.seekTo(bas); dinle.play() } else break
            }
            delay(50)
        }
        if (!otoCal) { dinle.pause(); caliyor = false; calKonum = -1 }
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("${sureYaz(bas)} – ${sureYaz(minOf(bas + pencere, d))}", color = Renk.yazi, fontSize = if (buyuk) 18.sp else 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text("${sureYaz(pencere)} çalar", color = Renk.soluk, fontSize = 12.sp)
    }
    val vurgu = Renk.turuncu
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(if (buyuk) 96.dp else 64.dp).clip(RoundedCornerShape(12.dp)).background(Renk.kart2)
        .pointerInput(d, pencere) {
            detectTapGestures { o -> if (d > 0) yaz(((o.x / size.width) * d - pencere / 2f).toLong()) }
        }
        .pointerInput(d, pencere) {
            var gecici = 0L
            detectHorizontalDragGestures(onDragStart = { gecici = bas; surukle = true }, onDragEnd = { surukle = false; yaz(gecici) }, onDragCancel = { surukle = false; yaz(gecici) }) { ch, dx ->
                ch.consume(); if (d > 0) { gecici = (gecici + (dx / size.width * d).toLong()).coerceIn(0, enCok); bas = gecici }
            }
        }) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height; val orta = h / 2f
            if (d <= 0) return@Canvas
            val x0 = bas.toFloat() / d * w; val x1 = (bas + pencere).toFloat() / d * w
            drawRoundRect(vurgu.copy(alpha = 0.22f), Offset(x0, 0f), Size((x1 - x0).coerceAtLeast(2f), h), CornerRadius(10f))
            dalga?.let { dd ->
                var x = 0f
                while (x < w) {
                    val j = ((x / w) * dd.size).toInt().coerceIn(0, dd.size - 1)
                    val y = (dd[j] * h * 0.42f).coerceAtLeast(0.8f)
                    drawRoundRect(if (x in x0..x1) vurgu else Color.White.copy(alpha = 0.45f), Offset(x, orta - y), Size(2f, y * 2), CornerRadius(1f))
                    x += 3.5f
                }
            }
            for (v in vurus) { val x = v.toFloat() / d * w; drawRect(Color.White.copy(alpha = if (x in x0..x1) 0.55f else 0.22f), Offset(x, h - 7f), Size(1.5f, 7f)) }
            drawRoundRect(vurgu, Offset(x0, 0f), Size((x1 - x0).coerceAtLeast(2f), h), CornerRadius(10f), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
            if (calKonum >= 0) { val x = calKonum.toFloat() / d * w; drawRect(Color.White, Offset(x - 1f, 0f), Size(2f, h)) }
        }
    }
    if (!otoCal) DugmeSirasi(
        (if (caliyor) "■ Durdur" else "▶ Dinle") to { caliyor = !caliyor },
        "◀ 1 sn" to { yaz(bas - 1000) }, "1 sn ▶" to { yaz(bas + 1000) },
        "Ritme oturt" to {
            val en = vurus.minByOrNull { kotlin.math.abs(it - bas) }
            if (en != null) { yaz(en); vm.mesaj.value = "Bölüm vuruşa oturdu: ${sureYaz(en)}" } else vm.mesaj.value = "Bu şarkıda belirgin vuruş bulunamadı"
        },
    )
}

/** 5.27: dosyadan müzik eklenince kendiliğinden açılan tek ekran (Instagram gibi): dalgayı kaydır, seçili kısım çalar, Bitti. */
@Composable
fun MuzikHizliEkran(vm: EditorDurum, p: Proje) {
    val acik by vm.muzikHizli.collectAsState()
    val m = p.muzik
    if (!acik || m == null) return
    androidx.compose.ui.window.Dialog(onDismissRequest = { vm.muzikHizli.value = false }) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Renk.kart).padding(18.dp)) {
            Text("Şarkının hangi kısmı çalsın?", color = Renk.yazi, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(m.ad, color = Renk.soluk, fontSize = 13.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 10.dp))
            BolumSecici(vm, p, m, otoCal = true, buyuk = true)
            Text("Turuncu pencereyi parmağınla kaydır; seçtiğin kısım çalar.", color = Renk.soluk, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(14.dp))
            Dugme("Bitti", Modifier.fillMaxWidth().height(52.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { vm.muzikHizli.value = false }
        }
    }
}

@Composable
fun MuzikBolumKarti(vm: EditorDurum, p: Proje, m: Muzik) {
    Kart("Şarkının bölümü") {
        BolumSecici(vm, p, m, otoCal = false)
        Text("Pencereyi parmakla kaydır ya da dalgada bir yere dokun. Alttaki küçük çizgiler ritim noktaları.", color = Renk.soluk, fontSize = 12.sp, lineHeight = 16.sp)
    }

    Kart("Başlama ve geçiş") {
        Etiketli("Müzik videoda başlar", sureYaz(m.videoBasMs))
        DugmeSirasi(
            "Şu an" to { val t = vm.konum.value.coerceIn(0, (p.toplamMs - 1000).coerceAtLeast(0)); vm.muzikDegis { it.copy(videoBasMs = t) }; vm.mesaj.value = "Müzik ${sureYaz(t)} anında başlar" },
            "Videonun başı" to { vm.muzikDegis { it.copy(videoBasMs = 0) } },
        )
        AnahtarSatiri("Video sesinden müziğe geçiş", m.gecis) { v -> vm.muzikDegis { it.copy(gecis = v) } }
        if (m.gecis) {
            TonKaydirici("Geçiş süresi", m.gecisMs / 1000f, 0.5f..5f, 0.5f, Renk.turuncu, { String.format(TR, "%.1f sn", it) }) { v ->
                vm.muzikDegis { it.copy(gecisMs = (v * 1000).toLong()) } }
            TonKaydirici("Geçişten sonra video sesi", m.videoKalan * 100f, 0f..100f, 5f, Renk.turuncu, { if (it < 1f) "kapalı" else "%${it.roundToInt()}" }) { v ->
                vm.muzikDegis { it.copy(videoKalan = v / 100f) } }
        }
        // 5.30: tutamaçlarla açılma/kısılma verilmişse video sesi ters orantılı; müzik tamken kalacak video sesi buradan
        if (!m.gecis && (m.girisMs > 0 || m.cikisMs > 0))
            TonKaydirici("Müzik çalarken video sesi", m.videoKalan * 100f, 0f..100f, 5f, Renk.turuncu, { if (it < 1f) "kapalı" else "%${it.roundToInt()}" }) { v ->
                vm.muzikDegis { it.copy(videoKalan = v / 100f) } }
        Etiketli("Geri dönüş (müzik kısılır, video sesi gelir)", if (m.donusMs >= 0) sureYaz(m.donusMs) else "yok")
        DugmeSirasi(
            "Şu an" to {
                val t = vm.konum.value
                if (t <= m.videoBasMs + 500) vm.mesaj.value = "Geri dönüş, müziğin başladığı andan sonra olmalı"
                else { vm.muzikDegis { it.copy(donusMs = t) }; vm.mesaj.value = "${sureYaz(t)} anında müzik kısılır, video sesi gelir" }
            },
            "Kaldır" to { vm.muzikDegis { it.copy(donusMs = -1) } },
        )
        TonKaydirici("Video sonu solma (müzik + video sesi)", m.sonSolmaMs / 1000f, 0f..6f, 0.5f, Renk.turuncu, { if (it < 0.05f) "yok" else String.format(TR, "%.1f sn", it) }) { v ->
            vm.muzikDegis { it.copy(sonSolmaMs = (v * 1000).toLong()) } }
    }
}
