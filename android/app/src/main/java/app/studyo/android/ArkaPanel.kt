@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.studyo.android

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

private val ARKA_RENK = listOf(0xFFFFFFFF, 0xFFFFD34D, 0xFFFF6B6B, 0xFF2EC5D3, 0xFF86C06E, 0xFF111111)

/** 5.56: Metin › Arkada — yazı öndeki kişinin / nesnenin arkasında; istenirse arka plan renge döner. */
@Composable
fun PanelArkada(vm: EditorDurum, k: Klip) {
    val ilerleme by vm.arkaIlerleme.collectAsState()
    val secimde by vm.arkaSecimde.collectAsState()
    val a = k.arkada ?: Arkada()
    val id = k.id
    DisposableEffect(Unit) { vm.arkaPaneli.value = true; onDispose { vm.arkaPaneli.value = false; vm.ekranYazi.value = null } }
    val firca by vm.arkaFirca.collectAsState()
    val resimler by vm.zeminResimleri.collectAsState()
    LaunchedEffect(Unit) { vm.zeminYenile() }
    val resimSec = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { l -> vm.zeminEkle(id, l) }
    Kart("Arkada yazı (bu klipte)", hepsine = if (a.etkin) ({ vm.arkaHepsine(k) }) else null, buna = { vm.mesaj.value = "Yalnız bu klibe uygulandı" }) {
        ilerleme?.let { (f, et) ->
            Text("$et… %${(f * 100).roundToInt()}", color = Renk.yazi, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Renk.turuncu, trackColor = Renk.cizgi)
            Dugme("İptal", Modifier.fillMaxWidth()) { vm.arkaIptal() }
            return@Kart
        }
        if (secimde) {
            Text("Önizlemede önde kalacak kişiye ya da nesneye dokun.", color = Renk.turkuaz, fontWeight = FontWeight.SemiBold)
            Dugme("Vazgeç", Modifier.fillMaxWidth().padding(top = 6.dp)) { vm.arkaSecimde.value = false }
            return@Kart
        }
        if (firca == id && a.maske.isNotEmpty()) { FircaAyarlari(vm, k, a); return@Kart }
        // 5.79: Arkasında · Etrafında (yazı başın ya da nesnenin çevresine oturur)
        val sekme by vm.arkaSekme.collectAsState()
        // 5.81: sayfa açılınca o sayfanın yazısı ekranda seçili gelir (çevresinde düğmeler)
        val seciliE by vm.etrafSecili.collectAsState(); val surumY by vm.yaziSurum.collectAsState()
        LaunchedEffect(id, sekme, seciliE) { vm.ekranYazi.value = if (sekme == "etraf") (a.etraf.firstOrNull { it.id == seciliE } ?: a.etraf.firstOrNull())?.let { KlipEk.ETRAF + it.id } else "ana" }
        LaunchedEffect(id) { if (!a.asil && a.etraf.any { it.metin.isNotBlank() }) vm.arkaSekme.value = "etraf" else if (a.asil && a.etraf.isEmpty()) vm.arkaSekme.value = "arka" }
        Secenekler(listOf("arka" to "Arkasında", "etraf" to "Etrafında"), sekme, sutun = 2) { v -> vm.arkaSekme.value = v }
        if (sekme == "etraf") { EtrafIcerik(vm, k, a); return@Kart }
        fun tara() { vm.arkaDegis(id) { it }; vm.arkaTara(listOf(id)) }

        // ---- yazı ----
        var surum by remember { mutableIntStateOf(0) }       // düğmeyle gelen yazı alanı yeniler; yazarken imleç yerinde kalır
        var m by remember(id, surum, surumY) { mutableStateOf(a.metin) }
        OutlinedTextField(m, { m = it; vm.arkaDegis(id) { x -> x.copy(metin = it) } }, Modifier.fillMaxWidth(), label = { Text("Yazı (Enter = alt satır, en çok 5)") }, minLines = 1, maxLines = 5)
        var hazir by remember { mutableStateOf(false) }
        DugmeSirasi(
            "Giriş başlığından al" to {
                val b = vm.proje.value.giris.baslik.replace('|', '\n').trim()
                if (b.isEmpty()) vm.mesaj.value = "Giriş başlığı boş" else { vm.arkaDegis(id) { it.copy(metin = b) }; surum++ }
            },
            "Hazır başlık seç" to { hazir = !hazir },
        )
        if (hazir) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KonuOneri.hepsi().forEach { b ->
                Text(b, color = Renk.yazi, fontSize = 13.sp, maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Renk.kart2)
                    .clickable { vm.arkaDegis(id) { it.copy(metin = b) }; surum++; hazir = false }.padding(horizontal = 12.dp, vertical = 9.dp))
            }
        }

        KisiNesne(vm, k, a, false)

        // ---- hareket ----
        Text("Hareket", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Secenekler(listOf("duz" to "Düz", "takip" to "Nesneyi takip et"), if (a.takip) "takip" else "duz", sutun = 2) { v -> vm.arkaDegis(id) { it.copy(takip = v == "takip") } }

        // ---- stil ----
        Text("Hazır stil", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Arka.STILLER.forEach { s -> StilKarti(s, a.stil == s.kod) { vm.arkaDegis(id) { if (Arka.bantMi(it.stil) && Arka.bantMi(s.kod)) it.copy(stil = s.kod) else it.copy(stil = s.kod, renk = s.renk, renk2 = s.renk2) } } }
        }
        Kaydirici("Boyut", a.boyut, 0.3f..1.6f, { "%${(it * 100).roundToInt()}" }) { v -> vm.arkaDegis(id) { it.copy(boyut = v) } }
        val s = Arka.stil(a.stil)
        Text(if (s.iki && s.kod != "akan2") "Renk · 1. satır" else "Renk", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        RenkSirasi(a.renk) { r -> vm.arkaDegis(id) { it.copy(renk = r) } }
        if (s.iki) {
            Text(if (s.kod == "akan2") "Renk · fırça darbesi" else "Renk · 2. satır", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            RenkSirasi(a.renk2) { r -> vm.arkaDegis(id) { it.copy(renk2 = r) } }
        }
        if (s.kod == "akan2") {
            AnahtarSatiri("Fırça darbesi", a.darbe) { v -> vm.arkaDegis(id) { it.copy(darbe = v) } }
            AnahtarSatiri("Yazılarak gelsin", a.yazil) { v -> vm.arkaDegis(id) { it.copy(yazil = v) } }
        }
        Kaydirici("Gölge", a.golge, 0f..1f, { if (it < 0.03f) "yok" else "%${(it * 100).roundToInt()}" }) { v -> vm.arkaDegis(id) { it.copy(golge = v) } }

        // ---- arka plan rengi ----
        Text("Arka plan", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZeminKarti("Kendi", null, a.zemin.isEmpty()) { vm.zeminSec(id, "") }
            ResimEkleKarti { resimSec.launch(arrayOf("image/*")) }
            resimler.forEach { y -> key(y) { ResimKarti(y, a.zemin == Arka.RESIM + y) { vm.zeminSec(id, Arka.RESIM + y) } } }
            Arka.ZEMINLER.forEach { z -> ZeminKarti(z.ad, z, a.zemin == z.kod) { vm.zeminSec(id, z.kod) } }
        }
        if (a.zemin.startsWith(Arka.RESIM)) DugmeSirasi("Bu resmi listeden sil" to { vm.zeminSil(id, a.zemin.removePrefix(Arka.RESIM)) })

        // ---- 5.60: yandan ışık çizgisi ----
        Text("Yandan ışık çizgisi", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        Secenekler(listOf("" to "Yok", "sol" to "Solda", "sag" to "Sağda"), a.cizgi, sutun = 3) { v ->
            vm.arkaDegis(id) { it.copy(cizgi = v) }; if (v.isNotEmpty() && a.maske.isEmpty()) tara() }
        if (a.cizgi.isNotEmpty()) {
            RenkSirasi(a.cizgiRenk) { r -> vm.arkaDegis(id) { it.copy(cizgiRenk = r) } }
            Kaydirici("Çizgi kalınlığı", a.cizgiKalin, 0.015f..0.13f, { "%${(it / 0.13f * 100).roundToInt()}" }) { v -> vm.arkaDegis(id) { it.copy(cizgiKalin = v) } }
            Kaydirici("Çizgi ışığı", a.cizgiIsik, 0f..1f, { if (it < 0.03f) "yok" else "%${(it * 100).roundToInt()}" }) { v -> vm.arkaDegis(id) { it.copy(cizgiIsik = v) } }
        }

        // ---- kişi / nesne: taşı, büyüt ----
        if (a.maske.isNotEmpty()) {
            if (a.zemin.isEmpty()) Text("Kişiyi / nesneyi parmakla taşımak ve büyütmek için bir arka plan rengi ya da resmi seç.", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 6.dp))
            else {
                Text("✋ Ekranda kişiyi / nesneyi tutup taşı · iki parmakla büyüt, küçült", color = Renk.turkuaz, fontSize = 12.5.sp, modifier = Modifier.padding(top = 6.dp))
                Kaydirici("Kişi / nesne boyutu", a.nOlcek.coerceIn(0.2f, 3f), 0.2f..3f, { "%${(it * 100).roundToInt()}" }) { v -> vm.arkaDegis(id) { it.copy(nOlcek = v) } }
                if (Arka.donusum(a) != null) DugmeSirasi("Kişiyi / nesneyi ilk yerine al" to { vm.arkaDegis(id) { it.copy(nX = 0f, nY = 0f, nOlcek = 1f) } })
            }
        }

        // ---- süre ----
        if (!k.foto && a.metin.isNotBlank()) {
            val sure = (k.sonMs - k.basMs) / 1000f
            val b0 = ((a.basMs - k.basMs) / 1000f).coerceIn(0f, sure); val s0 = if (a.sonMs < 0) sure else ((a.sonMs - k.basMs) / 1000f).coerceIn(0f, sure)
            if (sure > 1f) {
                Kaydirici("Yazı başlangıcı", b0, 0f..sure, { sureOndalik((it * 1000).toLong()) }) { v -> vm.arkaDegis(id) { it.copy(basMs = if (v < 0.05f) 0L else k.basMs + (min(v, s0 - 0.5f).coerceAtLeast(0f) * 1000).toLong()) } }
                Kaydirici("Yazı bitişi", s0, 0f..sure, { sureOndalik((it * 1000).toLong()) }) { v -> vm.arkaDegis(id) { it.copy(sonMs = if (v > sure - 0.05f) -1L else k.basMs + (maxOf(v, b0 + 0.5f).coerceAtMost(sure) * 1000).toLong()) } }
            }
        }
        if (a.metin.isNotBlank()) Text("✋ Ekranda yazıyı tutup taşı · iki parmakla büyüt", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        if (k.arkada?.asil == true) DugmeSirasi(*listOfNotNull(
            if (a.y >= 0f) "Yeri otomatik" to { vm.arkaDegis(id) { it.copy(x = 0.5f, y = -1f) } } else null,
            "Arkada yazıyı kaldır" to { vm.arkaKaldir(id) },
        ).toTypedArray())
        AcilirNot("Klip bir kez taranır; öndeki kişi ya da nesne telefonda ayrılır, video dışarı gitmez. Yazı, stil ve arka plan sonra yeniden taramadan değişir. Kişilerde kişi motoru, araba, hayvan ya da üründe nesne kesimi çalışır; yanlış seçerse Kesim satırından değiştir. Kalabalık karede önde kalacak olanı \"Nesneyi ekranda seç\" ile dokunarak belirle. En temiz kenar, arka plandan belirgin ayrılan kişilerde çıkar.")
    }
}

/** Kişiyi / nesneyi bulma, seçme, kesim türü ve düzeltme fırçası — Arkasında ve Etrafında ortak (aynı tarama). */
@Composable
internal fun KisiNesne(vm: EditorDurum, k: Klip, a: Arkada, etraf: Boolean) {
    val id = k.id
    fun tara() { vm.arkaDegis(id) { it }; vm.arkaTara(listOf(id)) }
    val maske by produceState<ArkaMaske?>(null, a.maske) { value = withContext(Dispatchers.IO) { ArkaMaske.al(a.maske) } }
    val gerek = Arka.gerekli(a, k)
    val eksik = maske?.let { m -> !k.foto && gerek != null && (!m.kapsar(gerek.first) || !m.kapsar(gerek.last - 100)) } == true
    if (a.maske.isEmpty() || eksik) {
        Dugme(if (etraf) "Başı / nesneyi bul, yazıyı etrafına oturt" else "Kişiyi / nesneyi bul ve arkaya koy", Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { tara() }
        if (eksik) Text("Taranmamış bölüm var (yazı süresi ya da klip uzamış, arka plan eklenmiş); yeniden tara.", color = Renk.turkuaz, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
        else if (etraf) Text("Yazının yeri şu an örnek. Düğmeye basınca klip bir kez taranır; yazı başın kavisine oturur ve onunla gider.", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
        else if (a.metin.isNotBlank()) Text("Yazı şu an önde. Düğmeye basınca klip bir kez taranır ve yazı arkaya geçer.", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
        // 5.67: ne kadarının taranacağı önceden yazılır
        if (!k.foto && (a.metin.isNotBlank() || a.etraf.any { it.metin.isNotBlank() }) && k.sonMs - k.basMs > 10_000) { val ar = Arka.taranacak(a, k); val tam = ar.last - ar.first >= k.sonMs - k.basMs - 200
            Text(if (!tam) "Yalnız yazının göründüğü bölüm taranır: ${sureOndalik(ar.last - ar.first)} / ${sureOndalik(k.sonMs - k.basMs)}"
                else if (a.zemin.isNotEmpty() || a.cizgi.isNotEmpty()) "Arka plan ya da ışık çizgisi açık: klibin tamamı taranır (${sureOndalik(k.sonMs - k.basMs)})"
                else "Klibin tamamı taranır (${sureOndalik(k.sonMs - k.basMs)}). Daha hızlı olsun diye önce aşağıdan Yazı başlangıcı ve Yazı bitişi'ni seç; yalnız o aralık taranır.",
                color = if (tam) Renk.turkuaz else Renk.yesil, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp)) }
    }
    if (!eksik && !k.foto && (maske?.surum ?: 5) < 4) {
        Dugme("Yeniden tara · yeni kişi motoru", Modifier.fillMaxWidth().padding(top = 8.dp).height(46.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { tara() }
        Text("Bu klip eski yöntemle kesilmiş. Yeni motorda kenar titremez, delik ve fazlalık çok azalır.", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
    }
    DugmeSirasi(*listOfNotNull(
        "Nesneyi ekranda seç" to { vm.arkaDegis(id) { it }; vm.player.pause(); vm.arkaSecimde.value = true },
        if (a.hedefX >= 0f) "Öndeki her şey" to { vm.arkaDegis(id) { it.copy(hedefX = -1f, hedefY = -1f, fircalar = emptyList()) }; tara() } else if (a.maske.isNotEmpty()) "Yeniden tara" to { tara() } else null,
    ).toTypedArray())

    if (!k.foto) {
        Text("Kesim", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Secenekler(listOf("" to "Otomatik", "kisi" to "Kişi", "nesne" to "Nesne"), a.kesim, sutun = 3) { v -> if (v != a.kesim) { vm.arkaDegis(id) { it.copy(kesim = v) }; if (a.maske.isNotEmpty()) tara() } }
    }
    if (a.maske.isNotEmpty()) GenisDugme(if (a.fircalar.isEmpty()) "Düzeltme fırçası · eksiği doldur, fazlayı sil" else "Düzeltme fırçası · ${a.fircalar.size} darbe", "firca", Modifier.padding(vertical = 4.dp)) {
        vm.player.pause(); vm.arkaFirca.value = id }
}

/** 5.57: temizleme fırçası ayarları — önizlemede sürükle; her darbe geri alınabilir. */
@Composable
private fun FircaAyarlari(vm: EditorDurum, k: Klip, a: Arkada) {
    val sil by vm.arkaFircaSil.collectAsState(); val boy by vm.arkaFircaBoy.collectAsState(); val yer by vm.arkaFircaYer.collectAsState()
    Text("Düzeltme fırçası", color = Renk.yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Text(if (sil) "Fazla kalan yerin üstünden geç; silinir." else "Eksik ya da delik kalan yerin üstünden geç; geri dolar.", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp))
    Secenekler(listOf("geri" to "Eksiği doldur", "sil" to "Fazlayı sil"), if (sil) "sil" else "geri", sutun = 2) {
        vm.arkaFircaSil.value = it == "sil"; vm.arkaFircaYer.value = if (it == "sil") "tum" else "kisi" }      // eksik yer kişinin üstündedir: onunla gider
    Kaydirici("Fırça boyutu", boy, 0.008f..0.12f, { "%${(it * 100).roundToInt().coerceAtLeast(1)}" }) { vm.arkaFircaBoy.value = it }
    if (!k.foto) {
        Text("Geçerli olduğu yer", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Secenekler(listOf("kisi" to "Kişiyle gitsin", "tum" to "Yerinde kalsın", "an" to "Yalnız bu an"), yer, sutun = 3) { vm.arkaFircaYer.value = it }
        Text(when (yer) { "kisi" -> "Darbe klip boyunca kişiyle birlikte hareket eder."; "tum" -> "Darbe klip boyunca aynı yerde kalır; arka plandaki leke için."; else -> "Darbe bu anın yarım saniye öncesi ve sonrasında geçerli." }, color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
    }
    if (a.fircalar.isNotEmpty()) DugmeSirasi(
        "Son darbeyi geri al" to { vm.arkaDegis(k.id) { it.copy(fircalar = it.fircalar.dropLast(1)) } },
        "Hepsini kaldır" to { vm.arkaDegis(k.id) { it.copy(fircalar = emptyList()) } },
    )
    Dugme("Tamam", Modifier.fillMaxWidth().padding(top = 6.dp).height(46.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { vm.arkaFirca.value = null }
}

/** Stil örneği: yazı arkada, önünde sade bir kişi. */
@Composable
private fun StilKarti(s: ArkaStil, secili: Boolean, sec: () -> Unit) {
    val y by produceState<ArkaYaziResim?>(null, s.kod) { value = withContext(Dispatchers.Default) { runCatching { ArkaYazi.ciz(Arkada(s.ornek, s.kod, s.renk, s.renk2), 300, 300) }.getOrNull() } }
    val sekil = RoundedCornerShape(12.dp)
    Column(Modifier.width(88.dp).clip(sekil).clickable(onClick = sec), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(88.dp).clip(sekil).border(if (secili) 2.5.dp else 0.5.dp, if (secili) Renk.turuncu else Renk.cizgi, sekil)) {
            drawRect(Brush.linearGradient(listOf(Color(0xFF5A7F78), Color(0xFF2F4A46)), Offset.Zero, Offset(size.width, size.height)))
            y?.let { r ->
                val w = r.hw * 2 * size.width; val h = r.hh * 2 * size.height; val o = min(1f, size.height * 0.86f / h)
                drawImage(r.bmp.asImageBitmap(), dstOffset = IntOffset(((size.width - w * o) / 2).roundToInt(), ((size.height * 0.88f - h * o) / 2).roundToInt()), dstSize = IntSize((w * o).roundToInt(), (h * o).roundToInt()))
            }
            val c = size.width; val kisi = Color(0xFF23272E)
            drawCircle(kisi, c * 0.1f, Offset(c * 0.5f, c * 0.66f))
            drawRoundRect(kisi, Offset(c * 0.3f, c * 0.78f), Size(c * 0.4f, c * 0.4f), CornerRadius(c * 0.13f))
        }
        Text(s.ad, color = if (secili) Renk.turuncu else Renk.yazi, fontSize = 12.sp, fontWeight = if (secili) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp, bottom = 2.dp))
    }
}

@Composable
private fun ZeminKarti(ad: String, z: ArkaZemin?, secili: Boolean, sec: () -> Unit) {
    Column(Modifier.width(62.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = sec).padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val c = Modifier.size(38.dp).clip(CircleShape)
        val zem = if (z == null) c.background(Renk.kart2) else c.background(Brush.verticalGradient(0f to Color(z.a), 0.55f to Color(z.b), 1f to Color(z.c)))
        Box(zem.border(if (secili) 2.5.dp else 0.5.dp, if (secili) Renk.turuncu else Renk.cizgi, CircleShape), contentAlignment = Alignment.Center) { if (z == null) Simge("kapak", Renk.soluk, 18.dp) }
        Text(ad, color = if (secili) Renk.turuncu else Renk.yazi, fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 3.dp))
    }
}

/** 5.60: kendi resmini ekle. */
@Composable
private fun ResimEkleKarti(ekle: () -> Unit) {
    Column(Modifier.width(62.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = ekle).padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, Renk.turuncu, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Simge("ekle", Renk.turuncu, 18.dp) }
        Text("Resim ekle", color = Renk.turuncu, fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun ResimKarti(yol: String, secili: Boolean, sec: () -> Unit) {
    val b by produceState<android.graphics.Bitmap?>(null, yol) { value = withContext(Dispatchers.IO) { runCatching { Medya.ornekleCoz(java.io.File(yol), 160) }.getOrNull() } }
    val sekil = RoundedCornerShape(10.dp)
    Column(Modifier.width(62.dp).clip(sekil).clickable(onClick = sec).padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(38.dp).clip(sekil).background(Renk.kart2).border(if (secili) 2.5.dp else 0.5.dp, if (secili) Renk.turuncu else Renk.cizgi, sekil)) {
            b?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(if (secili) 2.5.dp else 0.dp).clip(sekil), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
        }
        Text("Resmim", color = if (secili) Renk.turuncu else Renk.yazi, fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
internal fun RenkSirasi(secili: Long, sec: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // stilin kendi rengi listede yoksa başa gelir (seçili renk hep görünür)
        (if (secili in ARKA_RENK) ARKA_RENK else listOf(secili) + ARKA_RENK).forEach { r ->
            Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(12.dp)).background(Color(r))
                .border(if (secili == r) 2.5.dp else 0.5.dp, if (secili == r) Renk.turuncu else Renk.cizgi, RoundedCornerShape(12.dp)).clickable { sec(r) })
        }
    }
}
