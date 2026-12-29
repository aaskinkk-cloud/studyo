package app.studyo.android

/** 5.73: Flickr albüm sayfasını okur (Android'siz; FlickrOkuTest ile sınanır). Sayfada herkese gösterilenden fazlası istenmez. */
object FlickrOku {
    private val ALBUM = Regex("""flickr\.com/photos/([^/\s?#]+)/(?:sets|albums)/(\d+)""")
    /** (kullanıcı, albüm no) */
    fun album(adres: String): Pair<String, String>? = ALBUM.find(adres)?.let { it.groupValues[1] to it.groupValues[2] }

    /** Sayfaya gömülü verideki kaçışlı eğik çizgiler düzeltilir. */
    fun duz(html: String): String = html.replace("\\/", "/").replace("\\u002F", "/").replace("\\u002f", "/")

    /** Albümdeki fotoğrafların numaraları, albüm sırasıyla (yalnız "bu albümün içinde" bağlantıları). */
    fun sira(html: String, album: String): List<String> = Regex("/photos/[^/\"'\\s]+/(\\d{5,})/in/album-$album\\b").findAll(html).map { it.groupValues[1] }.distinct().toList()

    /** @param ek boyut eki: o = özgün … b = 1024 … "" = 500 */
    data class Gorsel(val adres: String, val no: String, val ek: String)
    private val GORSEL = Regex("""(?:https?:)?//((?:live|farm\d+|c\d+)\.static\.?flickr\.com/(?:[A-Za-z0-9]+/)+(\d{5,})_[0-9a-f]+(?:_([a-z0-9]{1,2}))?\.(?:jpg|png|gif))""")
    private val DERECE = listOf("o", "6k", "5k", "4k", "3k", "k", "h", "b", "l", "c", "z", "", "w", "n", "m", "q", "t", "s", "sq").withIndex().associate { it.value to it.index }
    private fun derece(e: String) = DERECE[e] ?: 99
    fun gorseller(html: String): Map<String, List<Gorsel>> = GORSEL.findAll(html).map { Gorsel("https://" + it.groupValues[1], it.groupValues[2], it.groupValues[3]) }.distinct().groupBy { it.no }

    /** Denenecek adresler, büyükten küçüğe. 1024 px (_b) sayfada geçmese de küçüklerle aynı anahtarı kullanır; daha büyüklerin anahtarı ayrıdır, yalnız sayfada varsa denenir. */
    fun adaylar(l: List<Gorsel>): List<Gorsel> {
        val k = l.firstOrNull { derece(it.ek) > derece("h") } ?: return l.sortedBy { derece(it.ek) }
        val kok = k.adres.substringBeforeLast('.').removeSuffix(if (k.ek.isEmpty()) "" else "_" + k.ek)
        val turev = listOf("b", "c", "z", "").map { Gorsel(kok + (if (it.isEmpty()) "" else "_$it") + ".jpg", k.no, it) }
        return (l + turev).distinctBy { it.ek }.filter { derece(it.ek) <= derece("") }.sortedBy { derece(it.ek) }
    }
    fun buyukMu(ek: String) = derece(ek) <= derece("h")

    private val SAYI = listOf(Regex("""(\d[\d.,]*)\s+(?:photos?|items?)\b""", RegexOption.IGNORE_CASE), Regex(""""(?:photoCount|totalItems|countPhotos)"\s*:\s*"?(\d+)"""))
    /** Sayfada yazan fotoğraf sayısı (yoksa 0). */
    fun toplam(html: String): Int = SAYI.firstNotNullOfOrNull { r -> r.find(html)?.groupValues?.get(1)?.filter { it.isDigit() }?.toIntOrNull()?.takeIf { it in 1..100_000 } } ?: 0

    /** Albümün bütün fotoğrafları. Sayfa ilk anda yalnız ilk 24 fotoğrafı yazar; eldeki son numarayla ".../with/<no>" istenince
     *  devamı da yazılır (29.12.2026'da 38 fotoğraflık albümde görüldü). Yeni fotoğraf gelmeyene kadar sürer, sonra sonraki sayfaya geçilir.
     *  getir: adresi indirip metnini verir (olmazsa null). */
    suspend fun listele(kullanici: String, album: String, getir: suspend (String) -> String?): Sonuc? {
        val kok = "https://www.flickr.com/photos/$kullanici/albums/$album"
        val sira = LinkedHashSet<String>(); val gorsel = HashMap<String, MutableList<Gorsel>>(); var toplam = 0
        fun al(h: String): Boolean { gorseller(h).forEach { (no, g) -> gorsel.getOrPut(no) { ArrayList() }.let { v -> v += g.filter { it !in v } } }; return sira.addAll(sira(h, album)) }
        for (sayfa in 1..100) {
            val h = duz(getir(if (sayfa == 1) "$kok/" else "$kok/page$sayfa") ?: if (sayfa == 1) return null else break)
            if (sayfa == 1) toplam = toplam(h)
            if (!al(h) || sira.size == toplam) break   // 5.76: sayfada yazan sayıya ulaşıldıysa fazladan sayfa istenmez
            var adim = 0
            while (adim++ < 50 && sira.size != toplam && al(duz(getir("$kok/with/${sira.last()}") ?: break))) { }
            if (sira.size == toplam) break
        }
        return Sonuc(sira.filter { it in gorsel }, gorsel, maxOf(toplam, sira.size))
    }
    class Sonuc(val sira: List<String>, val gorsel: Map<String, List<Gorsel>>, val toplam: Int)
}
