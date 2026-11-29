package app.studyo.android

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 4.69: giriş sayfasının renkli görünümü — her düğmenin kendi rengi, kartlarda renk geçişi, arka planda yavaş akan ışıltı.
 *  "Önceki görünüm" seçilince her şey 4.68'deki gibi (tek ana sayfa rengi, düz zemin). */
object DugmeRenk {
    val ADLAR = listOf("yeni" to "Yeni video", "foto" to "Fotoğraf", "son" to "Son çalışmalarım", "arsiv" to "Arşiv", "sec" to "Seç")
    /** varsayılan: Yeni video = Pembe, Son çalışmalarım = Limon, diğerleri ana sayfa rengi (-1) */
    private val VARS = mapOf("yeni" to AnaRenk.PEMBE, "son" to AnaRenk.LIMON)
    val harita = mutableStateMapOf<String, Int>()
    var yeniGorunum by mutableStateOf(true)

    private fun sp(ctx: Context) = ctx.getSharedPreferences("ayar", 0)
    fun yukle(ctx: Context) {
        val s = sp(ctx)
        ADLAR.forEach { (k, _) -> harita[k] = s.getInt("dr_$k", VARS[k] ?: -1) }
        yeniGorunum = s.getBoolean("anaSihir", true)
    }
    fun sec(ctx: Context, k: String, i: Int) { harita[k] = i; sp(ctx).edit().putInt("dr_$k", i).apply() }
    fun hepsine(ctx: Context, i: Int) { ADLAR.forEach { (k, _) -> sec(ctx, k, i) } }
    fun gorunumSec(ctx: Context, b: Boolean) { yeniGorunum = b; sp(ctx).edit().putBoolean("anaSihir", b).apply() }

    fun renk(k: String): Color {
        if (!yeniGorunum) return AnaRenk.c
        val i = harita[k] ?: -1
        return if (i < 0 || i >= AnaRenk.SECENEK.size) AnaRenk.c else Color(AnaRenk.SECENEK[i].first)
    }
    /** renk üstündeki yazı: açık renkte koyu, koyu renkte beyaz */
    fun yazi(c: Color): Color = if (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue > 0.55f) Color(0xFF1B1204) else Color.White
    fun yazi(k: String): Color = yazi(renk(k))
    /** kart dolgusu: yeni görünümde çapraz renk geçişi (açık → koyu ton), öncekinde düz renk */
    fun dolgu(k: String): Brush {
        val c = renk(k)
        return if (yeniGorunum) Brush.linearGradient(listOf(lerp(c, Color.White, 0.12f), c, lerp(c, Color.Black, 0.38f))) else Brush.linearGradient(listOf(c, c))
    }
}

/** Renkli kart: yeni görünümde renkli gölge (ışıma) + renk geçişi; öncekinde [eski] düz renk. */
fun Modifier.sihirKart(k: String, sekil: Shape, eski: Color): Modifier =
    if (DugmeRenk.yeniGorunum) {
        val c = DugmeRenk.renk(k)
        this.shadow(12.dp, sekil, ambientColor = c, spotColor = c).clip(sekil).background(DugmeRenk.dolgu(k))
    } else this.clip(sekil).background(eski)

/** Arka plan: koyu zeminde düğme renklerinin çok yavaş kayan yumuşak ışıltısı (göz yormaz; yalnız giriş sayfasında çizilir). */
@Composable
fun AkanZemin(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "akanZemin")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(19000, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b by t.animateFloat(0f, 1f, infiniteRepeatable(tween(27000, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    val c1 = DugmeRenk.renk("yeni"); val c2 = DugmeRenk.renk("son"); val c3 = DugmeRenk.renk("foto")
    val zemin = Renk.zemin
    Canvas(modifier) {
        drawRect(zemin)
        val w = size.width; val h = size.height; val r = maxOf(w, h) * 0.7f
        drawRect(Brush.radialGradient(listOf(c1.copy(alpha = 0.30f), Color.Transparent), Offset(w * (0.05f + 0.55f * a), h * (0.04f + 0.22f * b)), r))
        drawRect(Brush.radialGradient(listOf(c2.copy(alpha = 0.24f), Color.Transparent), Offset(w * (0.95f - 0.6f * b), h * (0.45f + 0.3f * a)), r))
        drawRect(Brush.radialGradient(listOf(c3.copy(alpha = 0.16f), Color.Transparent), Offset(w * (0.2f + 0.6f * b), h * (0.95f - 0.2f * a)), r * 0.9f))
    }
}

/** Başlık: yeni görünümde iki düğme renginin geçişiyle yazılır. */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
@Composable
fun SihirBaslik(metin: String) {
    if (DugmeRenk.yeniGorunum) Text(metin, fontSize = 22.sp, fontWeight = FontWeight.Bold,
        style = TextStyle(brush = Brush.linearGradient(listOf(lerp(DugmeRenk.renk("yeni"), Color.White, 0.25f), lerp(DugmeRenk.renk("son"), Color.White, 0.15f)))))
    else Text(metin, color = Renk.yazi, fontSize = 22.sp, fontWeight = FontWeight.Bold)
}

/** ⋯ › Düğme renkleri: her düğmeye renk (Tema = ana sayfa rengi). ✓ = bu düğmeye uygula · ✓✓ = bu rengi bütün düğmelere uygula. */
@Composable
fun DugmeRenkPenceresi(ctx: Context, kapat: () -> Unit) {
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text("Düğme renkleri") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DugmeRenk.ADLAR.forEach { (k, ad) ->
                    val secili = DugmeRenk.harita[k] ?: -1
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(ad, color = Renk.yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("✓✓ Hepsine", color = DugmeRenk.renk(k), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).border(1.dp, DugmeRenk.renk(k).copy(alpha = 0.6f), CircleShape)
                                .clickable { DugmeRenk.hepsine(ctx, secili) }.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (listOf(-1) + AnaRenk.SECENEK.indices.toList()).forEach { i ->
                            val c = if (i < 0) AnaRenk.c else Color(AnaRenk.SECENEK[i].first)
                            val on = i == secili
                            Box(Modifier.size(30.dp).clip(CircleShape).background(c).border(if (on) 2.5.dp else 0.dp, if (on) Renk.yazi else Color.Transparent, CircleShape)
                                .clickable { DugmeRenk.sec(ctx, k, i) }, contentAlignment = Alignment.Center) {
                                Text(if (on) "✓" else if (i < 0) "T" else "", color = DugmeRenk.yazi(c), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text("T = ana sayfa rengi (⋯ › Ana sayfa rengi). Renkli görünüm kapalıyken bütün düğmeler ana sayfa rengindedir.",
                    color = Renk.soluk, fontSize = 11.5.sp, modifier = Modifier.padding(top = 12.dp))
            }
        },
        confirmButton = { TextButton(onClick = kapat) { Text("✓ Tamam") } },
    )
}
