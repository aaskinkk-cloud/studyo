package app.studyo.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun sn(ms: Long) = String.format(Locale("tr"), "%.1f sn", ms / 1000f)
private fun yuzdeS(v: Float) = "%${(v * 100).roundToInt()}"

/** 5.84 — Süre ve belirginlik tek şeritte: alttaki iki kol baş ve son, üstteki iki nokta belirmenin bittiği ve solmanın başladığı an.
 *  Sürüklerken video o ana gider; boş yere dokunmak / kaydırmak videoyu sarar. Dolgu, dışa aktarmadaki gerçek belirginliktir (nesne ekranda değilken boş).
 *  Zamanlar zaman çizelgesinin zamanıdır; hesap [SeritHesap]. */
@Composable
internal fun SureSeridi(vm: EditorDurum, anahtar: Any, s0: SeritAn, lo: Long, hi: Long, egri: (SeritAn, Long) -> Float, bitti: (SeritAn) -> Unit) {
    val t by vm.konum.collectAsState()
    var gec by remember(anahtar) { mutableStateOf<SeritAn?>(null) }; var kol by remember(anahtar) { mutableIntStateOf(-1) }
    LaunchedEffect(gec, kol) { if (gec != null && kol < 0) { kotlinx.coroutines.delay(120); gec = null } }      // bırakınca kayıtlı değere dönülür
    val s = gec ?: s0; val sG by rememberUpdatedState(s0); val loG by rememberUpdatedState(lo); val hiG by rememberUpdatedState(max(hi, lo + 1)); val bittiG by rememberUpdatedState(bitti)
    val renk = Renk.turuncu; val z0 = Renk.kart2; val z1 = Renk.cizgi; val yazi = Renk.yazi; val zemin = Renk.kart
    Canvas(Modifier.fillMaxWidth().padding(top = 6.dp).height(78.dp).pointerInput(anahtar) {
        val pay = PAY.dp.toPx(); val ustL = UST.dp.toPx(); val yakin = 28.dp.toPx()
        awaitEachGesture {
            val d = awaitFirstDown(requireUnconsumed = false); val b = sG; val u = (hiG - loG).toFloat(); val gen = size.width - 2 * pay
            fun x(ms: Long) = pay + (ms - loG) / u * gen
            fun an(px: Float) = (loG + ((px - pay) / gen * u).toLong()).coerceIn(loG, hiG)
            fun deger(q: SeritAn, k: Int) = when (k) { 0 -> q.bas; 1 -> q.son; 2 -> q.bel; else -> q.sol }
            var sonGit = 0L
            fun git(ms: Long, hemen: Boolean = false) { val simdi = System.currentTimeMillis(); if (hemen || simdi - sonGit > 60) { sonGit = simdi; vm.git(ms) } }
            fun sec(l: List<Int>): Int? { val e = l.map { it to abs(x(deger(b, it)) - d.position.x) }; val a = e.minOf { it.second }; if (a > yakin) return null
                val y = e.filter { it.second < a + 1f }; return if (y.size > 1) (if (d.position.x > x(deger(b, y[0].first))) y.last().first else y.first().first) else y[0].first }
            val ust = d.position.y < ustL; val k = sec(if (ust) listOf(2, 3) else listOf(0, 1)) ?: sec(if (ust) listOf(0, 1) else listOf(2, 3))
            if (k != null) {
                d.consume(); kol = k; val fark = x(deger(b, k)) - d.position.x; var y = b; var oynadi = false
                try {
                    while (true) { val c = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break; c.consume(); if (!c.pressed) break
                        if (!oynadi && abs(c.position.x - d.position.x) < viewConfiguration.touchSlop / 2) continue
                        oynadi = true; y = SeritHesap.tut(b, k, an(c.position.x + fark), loG, hiG); gec = y; git(if (k == 1) y.son - 40 else deger(y, k)) }
                } finally { kol = -1 }
                if (y != b) bittiG(y); git(if (k == 1) max(y.bas, y.son - 40) else deger(y, k) + 1, true)
            } else {
                val e = awaitHorizontalTouchSlopOrCancellation(d.id) { c, _ -> c.consume() }
                if (e == null) { if (currentEvent.changes.none { it.pressed }) git(an(d.position.x), true) }
                else { git(an(e.position.x)); var sonX = e.position.x; horizontalDrag(e.id) { c -> c.consume(); sonX = c.position.x; git(an(sonX)) }; git(an(sonX), true) }
            }
        }
    }) {
        val pay = PAY.dp.toPx(); val y0 = UST.dp.toPx() + 4.dp.toPx(); val y1 = size.height - 2.dp.toPx(); val u = max(hi - lo, 1L).toFloat(); val gen = size.width - 2 * pay
        fun x(ms: Long) = pay + ((ms - lo) / u).coerceIn(0f, 1f) * gen
        val xb = x(s.bas); val xs = x(s.son); val kose = CornerRadius(6.dp.toPx())
        drawRoundRect(z0, Offset(pay, y0), Size(gen, y1 - y0), kose)
        val h = (y1 - y0) / 4f; if (xs > xb) { var i = 0; while (xb + i * h < xs) { for (j in 0..3) if ((i + j) % 2 == 0) drawRect(z1, Offset(xb + i * h, y0 + j * h), Size(min(h, xs - xb - i * h), h)); i++ } }
        val N = 72; if (xs > xb) drawRect(Brush.horizontalGradient(*Array(N + 1) { i -> val o = i / N.toFloat(); o to renk.copy(alpha = 0.8f * egri(s, s.bas + (o * (s.son - s.bas)).toLong()).coerceIn(0f, 1f)) }, startX = xb, endX = xs), Offset(xb, y0), Size(xs - xb, y1 - y0))
        val xl = x(s.bel); val xr = x(s.sol); val ya = y0 - 12.dp.toPx()
        drawPath(Path().apply { moveTo(xb, y1); lineTo(xl, ya); lineTo(xr, ya); lineTo(xs, y1) }, yazi, style = Stroke(2.dp.toPx()))
        if (t in lo..hi) drawLine(yazi, Offset(x(t), y0 - 3.dp.toPx()), Offset(x(t), y1), 1.5.dp.toPx())
        for ((i, xx) in listOf(xb, xs).withIndex()) { val g = (if (kol == i) 14 else 11).dp.toPx()
            drawRoundRect(zemin, Offset(xx - g / 2 - 1.5.dp.toPx(), y0 - 2.dp.toPx()), Size(g + 3.dp.toPx(), y1 - y0 + 4.dp.toPx()), CornerRadius(g / 2)); drawRoundRect(renk, Offset(xx - g / 2, y0 - 2.dp.toPx()), Size(g, y1 - y0 + 4.dp.toPx()), CornerRadius(g / 2)); drawRoundRect(zemin, Offset(xx - 1.dp.toPx(), (y0 + y1) / 2 - 7.dp.toPx()), Size(2.dp.toPx(), 14.dp.toPx())) }
        for ((i, xx) in listOf(xl, xr).withIndex()) { val r = (if (kol == i + 2) 10 else 8).dp.toPx(); drawCircle(renk, r, Offset(xx, ya)); drawCircle(Color.White, r - 2.5.dp.toPx(), Offset(xx, ya)) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(sureOndalik(s.bas), color = Renk.yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(sn(s.son - s.bas) + (if (s.bel > s.bas) " · belirme ${sn(s.bel - s.bas)}" else "") + (if (s.son > s.sol) " · solma ${sn(s.son - s.sol)}" else ""), color = Renk.soluk, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(horizontal = 4.dp))
        Text(sureOndalik(s.son), color = Renk.yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}
private const val PAY = 14; private const val UST = 28

/** Kesilen nesnenin / takip resminin süresi, belirmesi, solması ve belirginliği (Metin › Takip › Resim ve Nesne › Kesilenler ortak). */
@Composable
internal fun SureNesne(vm: EditorDurum, p: Proje, n: Nesne) {
    val j = p.klipler.indexOfFirst { it.id == n.klipId }; val k = p.klipler.getOrNull(j); val kb = if (k != null) vm.baslangic(j) else 0L; val ks = if (k != null) kb + p.zKlip(j).sureMs else p.toplamMs
    // takip resmi dokunulan andan önce başlayamaz, nesne dönmemek üzere kaybolduysa ondan sonra süremez
    val tk = n.takipli && k != null; val b0 = k?.basMs ?: 0L
    val lo = if (tk) min(n.basMs, max(kb, kb + n.iz.first().ms - b0)) else min(kb, n.basMs); val hi = if (tk) max(lo + SeritHesap.EN_AZ, IzHesap.izSon(n.iz).let { if (it == Long.MAX_VALUE) ks else min(ks, kb + it - b0) }) else max(ks, n.sonMs)
    fun yaz(s: SeritAn) = vm.nesneDegis(n.id) { SeritHesap.nesneye(it, s) }
    val s0 = SeritHesap.nesneden(n)
    SureSeridi(vm, n.id, s0, lo, hi, { s, ms -> IzHesap.belirginlik(SeritHesap.nesneye(n, s), ms) * (if (tk) IzHesap.gorunurluk(n.iz, b0 + ms - kb) else 1f) }) { yaz(it) }
    fun uc(kol: Int) { val a = vm.anlik(); val y = if (tk) a.coerceIn(lo, hi) else a.coerceAtLeast(0)
        yaz(SeritHesap.tut(s0, kol, y, if (tk) lo else 0L, if (tk) hi else max(p.toplamMs, y))); vm.mesaj.value = if (tk && kol == 0 && a < lo - 60) "Takip dokunduğun anda başlıyor; resim oradan görünür" else if (kol == 0) "Resim burada başlar" else "Resim burada biter" }
    DugmeSirasi("Başı = şu an" to { uc(0) }, "Sonu = şu an" to { uc(1) }, (if (tk) "Takip boyunca" else "Klip boyunca") to { if (tk) yaz(SeritHesap.tut(SeritHesap.tut(s0, 0, lo, lo, hi), 1, hi, lo, hi)) else vm.nesneKlipBoyunca(n.id) })
    TonKaydirici("Belirginlik", n.saydam, 0.05f..1f, 0.01f, Renk.turuncu, ::yuzdeS) { v -> vm.nesneDegis(n.id) { it.copy(saydam = v) } }
}

/** ✓✓: süre dışındaki belirginlik ayarları bütün kesilenlere. */
internal fun belirginlikHepsine(vm: EditorDurum, n: Nesne) {
    vm.guncelle { q -> q.copy(nesneler = q.nesneler.map { it.copy(saydam = n.saydam, belir = n.belir, belBas = (it.basMs + n.belBas - n.basMs).coerceAtLeast(0), belSure = n.belSure, belIlk = n.belIlk, solSure = n.solSure) }) }
    vm.mesaj.value = "Belirginlik, belirme ve solma tüm kesilenlere uygulandı" }

/** Takip yazısının süresi ve belirginliği. ✓✓ bütün takip yazılarına (süre hariç). */
@Composable
internal fun SureYaziKarti(vm: EditorDurum, p: Proje, k: Klip, t: Takip) {
    val i = p.klipler.indexOfFirst { it.id == k.id }; if (i < 0) return
    val d = vm.baslangic(i) - k.basMs      // kaynak zamanı → çizelge zamanı
    val lo = max(k.basMs, min(t.basMs, t.noktalar.firstOrNull()?.ms ?: t.basMs)); val hi = max(lo + SeritHesap.EN_AZ, min(k.sonMs, IzHesap.izSon(t.noktalar)))
    val oto = min(Katman.takipSon(t.copy(sonMs = -1)), hi); val son = min(Katman.takipSon(t), hi)
    val e = SeritHesap.yazidan(t, son); val g = e.copy(bas = max(e.bas, lo), bel = max(e.bel, max(e.bas, lo)), sol = max(e.sol, max(e.bas, lo)))      // bölünen klibin ikinci parçasında yazı klibin başından görünür
    fun yeni(s: SeritAn): Takip { val q = if (s.bas == g.bas) s.copy(bas = e.bas, bel = if (s.bel == g.bel) e.bel else s.bel) else s; val y = SeritHesap.yaziya(t, son, q)
        return if (y.sonMs >= hi - 20 && oto >= hi - 60) y.copy(sonMs = -1) else y }
    fun yaz(s: SeritAn) = vm.klipGuncelleId(k.id) { x -> val y = yeni(s); x.copy(takip = x.takip?.copy(basMs = y.basMs, sonMs = y.sonMs, belSure = y.belSure, solSure = y.solSure)) }
    fun kay(s: SeritAn, f: Long) = SeritAn(s.bas + f, s.son + f, s.bel + f, s.sol + f)
    Kart("Süre ve belirginlik", buna = { vm.mesaj.value = "Bu yazıya uygulandı" },
        hepsine = { vm.guncelle { q -> q.copy(klipler = q.klipler.map { x -> x.copy(takip = x.takip?.copy(saydam = t.saydam, belSure = t.belSure, solSure = t.solSure)) }) }; vm.mesaj.value = "Belirginlik, belirme ve solma tüm takip yazılarına uygulandı" }) {
        SureSeridi(vm, k.id, kay(g, d), lo + d, hi + d, { s, ms -> val y = yeni(kay(s, -d)); IzHesap.yazi(y, s.son - d, ms - d) }) { yaz(kay(it, -d)) }
        fun uc(kol: Int) { yaz(SeritHesap.tut(g, kol, (vm.anlik() - d).coerceIn(lo, hi), lo, hi)); vm.mesaj.value = if (kol == 0) "Yazı burada başlar" else "Yazı burada biter" }
        DugmeSirasi("Başı = şu an" to { uc(0) }, "Sonu = şu an" to { uc(1) }, "Otomatik bitiş" to { vm.klipGuncelleId(k.id) { x -> x.copy(takip = x.takip?.copy(sonMs = -1)) }; vm.mesaj.value = "Nesne kaybolunca biter" })
        TonKaydirici("Belirginlik", t.saydam, 0.05f..1f, 0.01f, Renk.turuncu, ::yuzdeS) { v -> vm.klipGuncelleId(k.id) { x -> x.copy(takip = x.takip?.copy(saydam = v)) } }
        AcilirNot("Şeritte alttaki iki kol yazının başı ve sonu, üstteki iki nokta belirmenin bittiği ve solmanın başladığı yerdir. Boş yere dokunmak videoyu o ana götürür.")
        if (t.noktalar.isNotEmpty() && t.noktalar.all { it.g } && t.noktalar.last().ms < k.sonMs - 400) Text("Nesne ekrandan çıkınca gizlenip dönünce yeniden görünmesi için bu yazıyı bir kez yeniden takip et.", color = Renk.turkuaz, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
