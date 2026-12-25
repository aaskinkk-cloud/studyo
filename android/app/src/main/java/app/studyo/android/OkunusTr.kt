package app.studyo.android

import java.text.Normalizer

/** 5.64: film seslerinin (Supertonic) metin hazırlığı. Motor rakamı güvenilir okuyamaz ("%25" anlaşılmaz çıkar): sayı, saat, tarih,
 *  Roma rakamı ve birimler okunuşuyla yazılır. Okur'daki (okur.html › stOkunus) kuralların aynısı; birini değiştirirsen diğerini de değiştir. */
object OkunusTr {
    private val B1 = listOf("", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz")
    private val B2 = listOf("", "on", "yirmi", "otuz", "kırk", "elli", "altmış", "yetmiş", "seksen", "doksan")
    private val B3 = listOf("", "bin", "milyon", "milyar", "trilyon")
    private val AY = listOf("", "ocak", "şubat", "mart", "nisan", "mayıs", "haziran", "temmuz", "ağustos", "eylül", "ekim", "kasım", "aralık")
    private val BIRIM = mapOf("TL" to "lira", "km" to "kilometre", "cm" to "santimetre", "mm" to "milimetre", "kg" to "kilogram", "m²" to "metrekare", "m2" to "metrekare", "m" to "metre")
    private fun uc(n: Int) = listOf(if (n >= 200) B1[n / 100] else "", if (n >= 100) "yüz" else "", B2[n / 10 % 10], B1[n % 10]).filter { it.isNotEmpty() }.joinToString(" ")

    fun sayi(x: String): String {
        if (Regex("^0[0-9]").containsMatchIn(x) || x.length > 15) return x.map { if (it == '0') "sıfır" else B1[it - '0'] }.joinToString(" ")
        var n = x.toLong(); if (n == 0L) return "sıfır"
        val o = ArrayList<String>(); var i = 0
        while (n > 0) { val u = (n % 1000).toInt(); n /= 1000; if (u > 0) o.add(0, (if (i == 1 && u == 1) "" else uc(u) + (if (i > 0) " " else "")) + B3[i]); i++ }
        return o.joinToString(" ")
    }
    private fun sayi(n: Int) = sayi(n.toString())
    private fun sira(x: String): String { val w = sayi(x)
        val e = when (w.last { it in "aeıioöuü" }) { 'a', 'ı' -> "ı"; 'e', 'i' -> "i"; 'o', 'u' -> "u"; else -> "ü" }
        return if (w.endsWith("dört")) w.dropLast(1) + "düncü" else if (w.last() in "aeıioöuü") w + "nc" + e else w + e + "nc" + e }
    private fun ek(w: String, k: String) = if (k.isEmpty()) w else if (w.endsWith("dört") && k[0] in "aeıioöuü") w.dropLast(1) + "d" + k else w + k
    private fun roma(r: String): Int { val q = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100); var t = 0
        for (i in r.indices) { val a = q.getValue(r[i]); t += if (a < (r.getOrNull(i + 1)?.let { q.getValue(it) } ?: 0)) -a else a }; return t }

    private const val E = "(?:['’]([a-zçğıöşü]+))?"
    private const val H = "(?![\\p{L}\\p{N}])"
    private const val O = "(?<![\\p{L}\\p{N}])"
    private class Kural(re: String, val f: (List<String>, String) -> String) { val re = Regex(re) }
    private val KURALLAR = listOf(
        Kural("$O([IVXLC]{1,7})\\.(?=\\s+(?:[a-zçğıöşü]|Dünya Sava|Cihan Harb|Meşrutiyet|Mehmet|Murat|Mahmut|Selim|Osman|Ahmet Han|Mustafa Han|Abdülhami))") { g, _ -> sira(roma(g[1]).toString()) },
        Kural("$O(\\d{1,2})[./](\\d{1,2})[./](\\d{4})$E$H") { g, m -> val a = g[2].toInt(); val gun = g[1].toInt(); if (a in 1..12 && gun <= 31) sayi(gun) + " " + AY[a] + " " + ek(sayi(g[3]), g[4]) else m },
        Kural("$O([01]?\\d|2[0-3])[:.]([0-5]\\d)['’]([a-zçğıöşü]+)$H") { g, _ -> val s = g[1].toInt(); val d = g[2].toInt(); if (d > 0) sayi(s) + " " + (if (d < 10) "sıfır " else "") + ek(sayi(d), g[3]) else ek(sayi(s), g[3]) },
        Kural("$O([01]?\\d|2[0-3]):([0-5]\\d)$H") { g, _ -> val d = g[2].toInt(); sayi(g[1].toInt()) + if (d > 0) (if (d < 10) " sıfır " else " ") + sayi(d) else "" },
        Kural("%\\s?(?=\\d)") { _, _ -> "yüzde " },
        Kural("(\\d)\\s?₺") { g, _ -> g[1] + " lira" },
        Kural("₺\\s?(\\d[\\d.,]*)") { g, _ -> g[1] + " lira" },
        Kural("(\\d)\\s?(TL|km|cm|mm|kg|m²|m2|m)$H") { g, _ -> g[1] + " " + BIRIM.getValue(g[2]) },
        Kural("(\\d)\\.(?=\\d{3}(?!\\d))") { g, _ -> g[1] },
        Kural("$O(\\d+),(\\d+)$E") { g, _ -> val a = g[1].trimStart('0').isNotEmpty()
            if (g[2] == "5" && g[3].isEmpty()) (if (a) sayi(g[1]) + " buçuk" else "yarım") else sayi(g[1]) + " virgül " + ek(sayi(g[2]), g[3]) },
        Kural("(\\d+)\\.(?=\\s+[a-zçğıöşü])") { g, _ -> sira(g[1]) },
        Kural("(\\d)\\s?[-–]\\s?(?=\\d)") { g, _ -> g[1] + " " },
        Kural("(\\d+)$E") { g, _ -> " " + ek(sayi(g[1]), g[2]) + " " },
    )
    fun okunus(m: String): String {
        var t = m
        for (k in KURALLAR) t = k.re.replace(t) { r -> k.f(r.groupValues, r.value) }
        return t.replace(Regex(" +([,.!?;:'’)])"), "$1").replace(Regex("\\s+"), " ").trim()
    }
    /** Motora verilen son biçim: <tr>…</tr>, NFKD (ğ → g + işaret). Boşsa "". */
    fun hazirla(m: String): String {
        var t = okunus(m).replace("´", "'").replace("\u2011", "-").replace("…", "...")
        t = Normalizer.normalize(t, Normalizer.Form.NFKD)
        t = buildString { for (c in t) if (!c.isSurrogate() && c !in '\u2600'..'\u27BF' && c != '©' && c != '\\') append(when (c) {
            '–', '—', '‐' -> '-'; '_', '[', ']', '|', '/', '#', '→', '←' -> ' '; '“', '”', '«', '»' -> '"'; '‘', '’', '`' -> '\''; else -> c }) }
        t = t.replace(Regex(" ([,.!?;:'])"), "$1").replace(Regex("([\"'])\\1+"), "$1").replace(Regex("^\\s*-+\\s*"), "").replace(Regex("\\s+"), " ").trim()
        if (t.none { it.isLetterOrDigit() }) return ""
        if (t.last() !in ".!?;:,'\")]}>") t += "."
        return "<tr>$t</tr>"
    }
    /** Cümlelere böler; uzun cümle noktalama yerinden (en çok ~190 harf). İkinci değer: parçadan sonraki sessizlik (sn). */
    fun parcala(metin: String): List<Pair<String, Float>> {
        val o = ArrayList<Pair<String, Float>>()
        for (par in metin.split(Regex("\\n+"))) {
            val c = par.trim().split(Regex("(?<=[.!?…][\"”’')]{0,2})\\s+(?=[\"“‘'(—–-]?\\s?[\\p{Lu}\\d])")).toMutableList()
            var i = 0
            while (i < c.size - 1) { if (Regex("(?:^|\\s)(?:Dr|Av|Prof|Doç|Sn|No|vb|vs|bkz|yy|[A-ZÇĞİÖŞÜ])\\.$").containsMatchIn(c[i])) { c[i] = c[i] + " " + c.removeAt(i + 1) } else i++ }
            for ((n, s0) in c.withIndex()) { var s = s0.trim()
                while (s.length > 190) { val b = s.substring(0, 171)
                    var k = (b.length - 2 downTo 45).firstOrNull { b[it] in ",;:—–…)" && b[it + 1] == ' ' }?.plus(1) ?: (b.length - 1 downTo 60).firstOrNull { b[it] == ' ' } ?: 170
                    val p = s.substring(0, k); o += (if (p.last() in ",;:.!?…)") p else "$p,") to 0.08f; while (k < s.length && s[k] == ' ') k++; s = s.substring(k) }
                if (s.any { it.isLetterOrDigit() }) o += s to if (n == c.size - 1) 0.45f else 0.3f }
        }
        return o
    }
}
