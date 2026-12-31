@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.studyo.android

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** 5.79: sırayla gelen yazının o andaki karesi (önizleme). Dururken yazının tamamı; oynarken gelen kadarı arka planda çizilir. */
@Composable
internal fun GelenKare(g: YaziGelis?, ms: Float, oynuyor: Boolean): Bitmap? {
    if (g == null) return null
    if (!oynuyor || ms >= g.toplam) return g.tam
    val m by rememberUpdatedState(ms); var b by remember(g) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(g) { snapshotFlow { m }.conflate().collect { t -> b = withContext(Dispatchers.Default) { g.kare(t, ayri = true) } } }
    return b ?: BOS
}
private val BOS: Bitmap by lazy { Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888) }

/** 5.79: Metin › Arkada › Etrafında (yerleşim sohbette onaylandı): yazı listesi · yazı · tarz · yer · geliş · boyut · uzaklık · renk · süre. */
@Composable
internal fun ColumnScope.EtrafIcerik(vm: EditorDurum, k: Klip, a: Arkada) {
    val id = k.id; val secili by vm.etrafSecili.collectAsState(); val dar by vm.etrafDar.collectAsState()
    // yazı yokken boş taslak: ilk harfle birlikte klibe eklenir ("ekle" düğmesine basmak gerekmez)
    var taslak by remember(id) { mutableStateOf(EtrafYazi()) }
    val e = a.etraf.firstOrNull { it.id == secili } ?: a.etraf.firstOrNull() ?: taslak
    fun degis(f: (EtrafYazi) -> EtrafYazi) {
        vm.arkaDegis(id) { x -> if (x.etraf.any { it.id == e.id }) x.copy(etraf = x.etraf.map { if (it.id == e.id) f(it) else it }) else x.copy(etraf = x.etraf + f(e)) }
        if (a.etraf.none { it.id == e.id }) vm.etrafSecili.value = e.id
    }
    fun ekle() {
        a.etraf.firstOrNull { it.metin.isBlank() }?.let { vm.etrafSecili.value = it.id; vm.mesaj.value = "Önce boş yazıyı doldur"; return }
        val dolu = a.etraf.map { it.yer }; val y = EtrafYazi(yer = listOf("sol", "sag", "tac").firstOrNull { it !in dolu } ?: "sol")      // boş kalan yana
        vm.arkaDegis(id) { it.copy(etraf = it.etraf + y) }; vm.etrafSecili.value = y.id
    }
    // ---- yazılar ----
    if (a.etraf.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        @Composable fun Cip(ad: String, on: Boolean, yeni: Boolean = false, f: () -> Unit) = Text(ad, color = if (on || yeni) Renk.turuncu else Renk.yazi, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1,
            modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(if (yeni) Color.Transparent else Renk.kart2).border(if (on) 2.dp else 1.dp, if (on) Renk.turuncu else Renk.cizgi, RoundedCornerShape(18.dp)).clickable(onClick = f).padding(horizontal = 14.dp, vertical = 9.dp))
        a.etraf.forEachIndexed { i, y -> key(y.id) { val m = y.metin.replace('\n', ' ').trim(); Cip("${i + 1} · " + (if (m.isEmpty()) "boş" else if (m.length > 14) m.take(13) + "…" else m), y.id == e.id) { vm.etrafSecili.value = y.id } } }
        Cip("+ Yazı ekle", false, yeni = true) { ekle() }
    }
    val surum by vm.yaziSurum.collectAsState()
    var m by remember(id, e.id, surum) { mutableStateOf(e.metin) }
    OutlinedTextField(m, { m = it; degis { x -> x.copy(metin = it) } }, Modifier.fillMaxWidth(), label = { Text("Yazı (satırlara kendisi böler · Enter = alt satır)") }, minLines = 1, maxLines = 6)
    if (e.stil == "alinti") { var s by remember(id, e.id, surum) { mutableStateOf(e.kim) }
        OutlinedTextField(s, { s = it; degis { x -> x.copy(kim = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text("Söyleyen (isteğe bağlı)") }, singleLine = true) }
    KisiNesne(vm, k, a, true)

    // ---- tarz ----
    Text("Tarz", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Etraf.STILLER.forEach { s ->
            val on = e.stil == s.kod; val sekil = RoundedCornerShape(12.dp)
            val aile = remember(s.kod) { FontFamily(Font(when (s.kod) { "alinti" -> R.font.cormorant_italik; "kalin" -> R.font.bebas_neue; "firca" -> R.font.yesteryear; else -> R.font.mea_culpa })) }
            Column(Modifier.weight(1f).clip(sekil).clickable { degis { it.copy(stil = s.kod, renk = s.renk, renk2 = s.renk2) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(58.dp).clip(sekil).background(Color(0xFF2C1F18)).border(if (on) 2.5.dp else 0.5.dp, if (on) Renk.turuncu else Renk.cizgi, sekil), contentAlignment = Alignment.Center) {
                    Text(s.ornek, color = Color(0xFFFFFAF0), fontFamily = aile, fontSize = if (s.kod == "fisilti") 25.sp else if (s.kod == "kalin") 21.sp else 20.sp, maxLines = 1, softWrap = false) }
                Text(s.ad, color = if (on) Renk.turuncu else Renk.yazi, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 3.dp))
            }
        }
    }
    // ---- yer · geliş ----
    Text("Yeri", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    Secenekler(listOf("sol" to "Sol", "sag" to "Sağ", "tac" to "Taç"), if (e.elle) "" else e.yer, sutun = 3) { v -> degis { it.copy(yer = v, ofsX = 0f, ofsY = 0f, elle = false, sabit = false, kenar = emptyList()) } }
    if (e.elle) Text("✋ Elle yerleşti · nesnenin yanında kenarına uyar, üstünde ortalanır", color = Renk.turkuaz, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
    if (e.elle || e.sabit) AnahtarSatiri("Yeri sabit (kapalıysa nesneyle birlikte gider)", e.sabit) { v -> degis { it.copy(sabit = v) } }
    if (e.metin.isNotBlank() && e.id in dar) Text(if (e.yer == "tac") "Başın üstünde yer dar: yazıyı kısalt ya da Sol / Sağ'ı dene." else "Bu yanda yer dar: yazı küçüldü ya da başın üstüne biniyor. Öbür yanı ya da daha kısa yazıyı dene.", color = Renk.turkuaz, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
    Text("Geliş", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    Secenekler(listOf("kelime" to "Kelime kelime", "birden" to "Birden"), if (e.kelime) "kelime" else "birden", sutun = 2) { v -> degis { it.copy(kelime = v == "kelime") } }
    Kaydirici("Boyut", e.boyut, 0.4f..2f, { "%${(it * 100).roundToInt()}" }) { v -> degis { it.copy(boyut = v) } }
    Kaydirici("Başa uzaklık", e.uzak, 0f..1f, { if (it < 0.12f) "bitişik" else if (it < 0.4f) "yakın" else if (it < 0.7f) "orta" else "uzak" }) { v -> degis { it.copy(uzak = v) } }
    // ---- renk ----
    val s = Etraf.stil(e.stil)
    Text("Renk", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)); RenkSirasi(e.renk) { r -> degis { it.copy(renk = r) } }
    if (s.iki.isNotEmpty()) { Text(s.iki, color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)); RenkSirasi(e.renk2) { r -> degis { it.copy(renk2 = r) } } }
    // ---- süre ----
    if (e.metin.isNotBlank()) {
        val lo = if (k.foto) 0L else k.basMs; val sure = (if (k.foto) k.fotoSureMs else k.sonMs - k.basMs) / 1000f
        val b0 = ((e.basMs - lo) / 1000f).coerceIn(0f, sure); val s0 = if (e.sonMs < 0) sure else ((e.sonMs - lo) / 1000f).coerceIn(0f, sure)
        if (sure > 1f) {
            Kaydirici("Yazı başlangıcı", b0, 0f..sure, { sureOndalik((it * 1000).toLong()) }) { v -> degis { it.copy(basMs = if (v < 0.05f) 0L else lo + (minOf(v, s0 - 0.5f).coerceAtLeast(0f) * 1000).toLong()) } }
            Kaydirici("Yazı bitişi", s0, 0f..sure, { sureOndalik((it * 1000).toLong()) }) { v -> degis { it.copy(sonMs = if (v > sure - 0.05f) -1L else lo + (maxOf(v, b0 + 0.5f).coerceAtMost(sure) * 1000).toLong()) } }
        }
        Text("✋ Ekranda yazıya dokun: sil, düzenle, çoğalt, büyüt, taşı. Bardağın ya da başın yanına götürünce kenarına uyar.", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
    if (a.etraf.isNotEmpty()) DugmeSirasi(*listOfNotNull(
        if (e.ofsX != 0f || e.ofsY != 0f || e.elle || e.sabit) "Yeri otomatik" to { degis { it.copy(ofsX = 0f, ofsY = 0f, elle = false, sabit = false, kenar = emptyList()) } } else null,
        "Bu yazıyı sil" to { vm.etrafSil(id, e.id); taslak = EtrafYazi() },
    ).toTypedArray())
    AcilirNot("Yazı başın ya da nesnenin dış çizgisine kendisi oturur ve onunla birlikte gider. En iyi sonuç, başın yanında boşluk olan çekimlerde çıkar. + Yazı ekle ile aynı klibe başka yazılar koy; her birinin tarzı, yeri, rengi ve süresi ayrıdır, çizelgede kendi satırı vardır.")
}

/** 5.81: ekrandaki ✎ — yazıyı bulunduğu yerde düzenleyen küçük pencere (arkadaki, etrafındaki ve takip yazısı). Değişiklik anında ekranda. */
@Composable
internal fun EkranYaziDiyalog(vm: EditorDurum) {
    val ac by vm.ekranDuzenYazi.collectAsState(); val p by vm.proje.collectAsState()
    val (tur, id) = ac ?: return; val k = p.klipler.firstOrNull { it.id == id }; val eid = tur?.takeIf { KlipEk.etrafMi(it) }?.removePrefix(KlipEk.ETRAF)
    val e = eid?.let { x -> k?.arkada?.etraf?.firstOrNull { it.id == x } }
    val ilk = when { eid != null -> e?.metin; tur == "takip" -> k?.takip?.metin; else -> k?.arkada?.metin }
    fun kapat() { vm.ekranDuzenYazi.value = null; vm.yaziSurum.value++ }
    if (ilk == null) { LaunchedEffect(ac) { kapat() }; return }
    var m by remember(ac) { mutableStateOf(ilk) }; var s by remember(ac) { mutableStateOf(if (tur == "takip") k?.takip?.alt ?: "" else e?.kim ?: "") }
    val odak = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(ac) { kotlinx.coroutines.delay(150); runCatching { odak.requestFocus() } }
    Dialog(onDismissRequest = { kapat() }) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.kart).padding(14.dp)) {
            Text("Yazıyı düzenle", color = Renk.yazi, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(m, { y -> m = y; when { eid != null -> vm.etrafDegis(id, eid) { it.copy(metin = y) }; tur == "takip" -> vm.takipDegis { it.copy(metin = y) }; else -> vm.arkaDegis(id) { it.copy(metin = y) } } },
                Modifier.fillMaxWidth().padding(top = 8.dp).then(Modifier.focusRequester(odak)), label = { Text("Yazı (Enter = alt satır)") }, minLines = 1, maxLines = 6)
            if (tur == "takip" || e?.stil == "alinti") OutlinedTextField(s, { y -> s = y; if (tur == "takip") vm.takipDegis { it.copy(alt = y) } else if (eid != null) vm.etrafDegis(id, eid) { it.copy(kim = y) } },
                Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text(if (tur == "takip") "Alt satır (isteğe bağlı)" else "Söyleyen (isteğe bağlı)") }, singleLine = true)
            Dugme("Tamam", Modifier.fillMaxWidth().padding(top = 10.dp).height(46.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { kapat() }
        }
    }
}
