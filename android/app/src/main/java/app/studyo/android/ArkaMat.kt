package app.studyo.android

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/* 5.62 — ARKADA YAZI, KİŞİ KESİMİ: video kesme modelinin (ArkaKisi) verdiği yumuşak maskeyi toparlama.
   Model her karede önceki kareleri de bildiği için kenar titremez; geriye iki iş kalır:
   1) tek karelik parlama / kopma: önceki ve sonraki kare harekete göre taşınır, ikisinin de "yanlış" dediği yer onlara uyar (anlık);
   2) gövde içindeki yarı saydam yerler ve küçük delikler doldurulur, gövdeden uzaktaki sis silinir (saglam).
   Android bağımlılığı yoktur (masaüstünde ölçülür). */
object ArkaMat {
    /** Yarı boy kare: hareket hesabı bunda yapılır (maskeler tam boyda taşınır). */
    fun yarim(k: AkKare): AkKare { val w = k.w / 2; val h = k.h / 2; val o = IntArray(w * h); val p = k.px
        for (y in 0 until h) for (x in 0 until w) { val i = y * 2 * k.w + x * 2; val a = p[i]; val b = p[i + 1]; val c = p[i + k.w]; val d = p[i + k.w + 1]
            // iki kanal bir arada toplanır (R·B ve G)
            val rb = (a and 0xFF00FF) + (b and 0xFF00FF) + (c and 0xFF00FF) + (d and 0xFF00FF); val g = (a and 0xFF00) + (b and 0xFF00) + (c and 0xFF00) + (d and 0xFF00)
            o[y * w + x] = (255 shl 24) or ((rb shr 2) and 0xFF00FF) or ((g shr 2) and 0xFF00) }
        return AkKare(k.ms, o, w, h) }

    /** m (tam boy, b karesinin maskesi) → a karesindeki maske. f: yarı boyda a → b hareketi. */
    fun tasi(m: ByteArray, w: Int, h: Int, f: AkAlan): ByteArray { val iki = AkAlan(f.gw, f.gh, FloatArray(f.dx.size) { f.dx[it] * 2f }, FloatArray(f.dy.size) { f.dy[it] * 2f })
        return ArkaAkis.tasi(m, w, h, iki, AkAlan.ADIM * 2) }

    /** Tek karelik parlama / kopma düzeltmesi. o, s: önceki ve sonraki karenin bu kareye taşınmış maskeleri. Üçünün ortancasına yalnız BÜYÜK sapmada uyulur; ince kenara dokunulmaz. */
    fun anlik(m: ByteArray, o: ByteArray, s: ByteArray): ByteArray = ByteArray(m.size) { i ->
        val a = m[i].toInt() and 255; val b = o[i].toInt() and 255; val c = s[i].toInt() and 255
        val alt = min(b, c); val ust = max(b, c); val orta = if (a < alt) alt else if (a > ust) ust else a
        val f = abs(orta - a); if (f <= 50) m[i] else { val g = min(1f, (f - 50) / 50f); (a + (orta - a) * g).toInt().toByte() } }

    /** Kenara uzaklık (px·3): etiketi `ic` olan piksellerin, olmayanlara 3-4 zincir uzaklığı. */
    private fun uzaklik(ic: BooleanArray, w: Int, h: Int, enCok: Int): IntArray { val d = IntArray(w * h) { if (ic[it]) enCok else 0 }
        for (y in 0 until h) for (x in 0 until w) { val i = y * w + x; var v = d[i]; if (v == 0) continue
            if (x > 0) v = min(v, d[i - 1] + 3)
            if (y > 0) { v = min(v, d[i - w] + 3); if (x > 0) v = min(v, d[i - w - 1] + 4); if (x < w - 1) v = min(v, d[i - w + 1] + 4) }
            d[i] = v }
        for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) { val i = y * w + x; var v = d[i]; if (v == 0) continue
            if (x < w - 1) v = min(v, d[i + 1] + 3)
            if (y < h - 1) { v = min(v, d[i + w] + 3); if (x < w - 1) v = min(v, d[i + w + 1] + 4); if (x > 0) v = min(v, d[i + w - 1] + 4) }
            d[i] = v }
        return d }

    /** Parçalara ayırır; her parça için f(piksel listesi, sayı, kenara değiyor mu). */
    private inline fun parcala(sec: BooleanArray, w: Int, h: Int, f: (IntArray, Int, Boolean) -> Unit) {
        val gor = BooleanArray(w * h); val l = IntArray(w * h)
        for (b in sec.indices) { if (!sec[b] || gor[b]) continue
            var n = 0; var t = 0; var kenar = false; l[t++] = b; gor[b] = true
            while (n < t) { val i = l[n++]; val x = i % w; val y = i / w; if (x == 0 || y == 0 || x == w - 1 || y == h - 1) kenar = true
                if (x > 0 && sec[i - 1] && !gor[i - 1]) { gor[i - 1] = true; l[t++] = i - 1 }
                if (x < w - 1 && sec[i + 1] && !gor[i + 1]) { gor[i + 1] = true; l[t++] = i + 1 }
                if (y > 0 && sec[i - w] && !gor[i - w]) { gor[i - w] = true; l[t++] = i - w }
                if (y < h - 1 && sec[i + w] && !gor[i + w]) { gor[i + w] = true; l[t++] = i + w } }
            f(l, t, kenar) }
    }

    /** Gövdeyi sağlamlaştırır: delik ve yarı saydam iç doldurulur, kopuk leke ve uzak sis silinir; kenarın kendi yumuşaklığı (saç teli) kalır. */
    fun saglam(m: ByteArray, w: Int, h: Int): ByteArray {
        val v = IntArray(w * h) { m[it].toInt() and 255 }; val o = max(w, h) / 1024f
        val ic = BooleanArray(w * h) { v[it] >= 128 }
        // kopuk lekeler (en büyük parçanın %2'sinden küçük) ve zayıf görünen kocaman hayaletler
        var enBuyuk = 0; parcala(ic, w, h) { _, n, _ -> if (n > enBuyuk) enBuyuk = n }
        if (enBuyuk < w * h * 0.0015f) return ByteArray(w * h)
        parcala(ic, w, h) { l, n, _ -> if (n < enBuyuk * 0.02f) for (j in 0 until n) { ic[l[j]] = false; v[l[j]] = min(v[l[j]], 40) } }
        // gövdenin içindeki delikler: küçükse ya da model de kararsızsa dolar; kol-gövde arası gibi gerçek boşluk (büyük ve net) kalır
        val dis = BooleanArray(w * h) { !ic[it] }; val kucuk = max(40f * o * o, enBuyuk * 0.0012f)
        parcala(dis, w, h) { l, n, kenar -> if (!kenar) { var t = 0L; for (j in 0 until n) t += v[l[j]]; val ort = t.toFloat() / n
            if (n < kucuk || ort > 46f && n < enBuyuk * 0.12f) for (j in 0 until n) { ic[l[j]] = true; v[l[j]] = 255 } } }
        val r1 = 9f * o; val r2 = 21f * o; val u1 = 30f * o; val u2 = 72f * o       // px·3: içeride 3-7 px, dışarıda 10-24 px
        val di = uzaklik(ic, w, h, 1000); for (i in dis.indices) dis[i] = !ic[i]; val dd = uzaklik(dis, w, h, 1000)
        return ByteArray(w * h) { i -> var a = v[i]
            if (ic[i]) { val t = (di[i] - r1) / (r2 - r1); if (t > 0f) a = max(a, (128 + 127 * min(1f, t)).toInt()) }
            else { val t = (dd[i] - u1) / (u2 - u1); if (t > 0f) a = (a * (1f - min(1f, t))).toInt() }
            // uçlar tam sayılır: dosya küçülür, zeminde iz kalmaz
            (if (a >= 250) 255 else if (a <= 6) 0 else a).toByte() }
    }

    /** Seçilen kişinin çevresi: komşu iki anahtar karedeki maskelerin birleşimi, pay kadar genişletilmiş (0/1). Model birden çok kişi bulduğunda yalnız seçilen kalır. */
    fun kapi(a: ByteArray, b: ByteArray?, w: Int, h: Int, pay: Int): BooleanArray { val s = BooleanArray(w * h) { (a[it].toInt() and 255) < 100 && (b == null || (b[it].toInt() and 255) < 100) }
        val d = uzaklik(s, w, h, 3 * pay + 3); return BooleanArray(w * h) { d[it] <= 3 * pay } }
    /** kapi başka boydaysa (kw×kh) en yakın noktadan okunur. */
    fun kapidan(m: ByteArray, w: Int, h: Int, kapi: BooleanArray, kw: Int, kh: Int): ByteArray = ByteArray(w * h) { i -> if (kapi[min(kh - 1, (i / w) * kh / h) * kw + min(kw - 1, (i % w) * kw / w)]) m[i] else 0 }

    /** a: ileri, b: geri maske (yarı boy). b'nin açıkça fazla bulduğu DOLGUN parçalar (ince kenar farkı değil) — b'nin değerleriyle; yoksa null. */
    fun parcalar(a: ByteArray, b: ByteArray, w: Int, h: Int): ByteArray? {
        val f = BooleanArray(w * h) { val p = a[it].toInt() and 255; val q = b[it].toInt() and 255; q >= 140 && p < 170 && q - p >= 40 }
        val d = uzaklik(f, w, h, 1000); val dolu = BooleanArray(w * h) { d[it] >= 9 }        // farkın içinde kenardan 3 px uzak nokta: dolgun
        if (dolu.none { it }) return null
        val u = uzaklik(BooleanArray(w * h) { !dolu[it] }, w, h, 1000)                         // çekirdekten 6 px'e kadar: parçanın kendi kenarı
        return ByteArray(w * h) { if (u[it] <= 18) b[it] else 0 } }

    /** Tam boy maskeye yarı boy eksik haritasını katar (yumuşak büyütülür, büyük olan kalır). */
    fun kat(m: ByteArray, w: Int, h: Int, e: ByteArray, ew: Int, eh: Int): ByteArray { val o = m.copyOf()
        for (y in 0 until h) { val fy = ((y + 0.5f) * eh / h - 0.5f).coerceIn(0f, eh - 1f); val y0 = min(fy.toInt(), max(0, eh - 2)); val ty = ((fy - y0) * 16).toInt(); val a = y0 * ew; val b = min(eh - 1, y0 + 1) * ew
            for (x in 0 until w) { val sx = min(ew - 1, x / 2); if (e[a + sx].toInt() == 0 && e[b + sx].toInt() == 0) continue
                val fx = ((x + 0.5f) * ew / w - 0.5f).coerceIn(0f, ew - 1f); val x0 = min(fx.toInt(), max(0, ew - 2)); val x1 = min(ew - 1, x0 + 1); val tx = ((fx - x0) * 16).toInt()
                val u = (e[a + x0].toInt() and 255) * (16 - tx) + (e[a + x1].toInt() and 255) * tx; val v = (e[b + x0].toInt() and 255) * (16 - tx) + (e[b + x1].toInt() and 255) * tx
                val d = (u * (16 - ty) + v * ty) shr 8; val i = y * w + x; if (d > (o[i].toInt() and 255)) o[i] = d.toByte() } }
        return o }

    /** Aradaki (modele verilmemiş, 60 kare/sn) kare: iki yandaki maskelerin bu kareye taşınmış ortalaması. */
    fun orta(a: ByteArray, b: ByteArray): ByteArray = ByteArray(a.size) { (((a[it].toInt() and 255) + (b[it].toInt() and 255) + 1) shr 1).toByte() }
}
