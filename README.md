# Stüdyo

Fotoğraf ve video düzenleyici. **Karanlık Oda** ile **Kareden Videoya**'yı tek uygulamada birleştirir. Tasarımda InShot'un sade düzeni örnek alındı. Tarayıcıda çalışır (PWA). Dosyalar telefondan dışarı gönderilmez.

**Güncel sürüm:** Web 3.04 · 31.12.2026 (Karanlık Oda 7.54, Kareden Videoya 9.16) · yerel Android uygulaması 4.90 (`yerel-android` dalı). Sürümler Karanlık Oda ana ekranının ⋯ menüsünde ve en altında yazar.

**Android APK (tek, yerel video uygulaması):** https://github.com/aaskinkk-cloud/studyo/releases/download/yerel/studyo-yerel.apk

## 3.04 (31.12.2026): Cam görünüm (Karanlık Oda 7.54)

- Ahmet'in Selfi ekranı örneğinden: koyu, fotoğrafın rengine boyanan sahne, ince cam çerçeve, fotoğrafın altında zoom kapsülü; altta yumuşak gri panel, altın renkli seçili sekme, simgeli bölmeli seçici, halkalı renk düğmeleri, ortası işaretli renkli kaydırıcı, değer rozeti ve her ayarda sıfırla.
- Aynı arayüzü kullanan **bütün araçlara** uygulandı (Otomatik, Filtreler, Kırp, Kenarlık, Işık, Renk, Efektler, Drone, Detay, Bulanıklaştır, Rötuş, Metin, Katman, HSL, Eğriler, HDR, Selfi, Fırça, Geçmiş, Kaydet). Adlar, işlevler ve sıra değişmedi. "Kes" ayrı tam ekran araçtır, ona dokunulmadı.
- Düzenleyicinin ⋯ menüsü: **Panel görünümü: Cam · Düzenli · Klasik** (`localStorage['ko.panelGor']`, varsayılan Cam) ve Cam'de **Panel rengi: Koyu / Açık** (`studyo.koEdTema`, varsayılan açık). Giriş sayfasının teması bundan etkilenmez.
- Düzeltme: Selfi › Kadraj düğmeleri bütün sekmelerde görünüyordu (gizlenen satırı `display:grid !important` geri açıyordu).
- Teknik: dosyanın sonundaki `stCam` betiği; `html.st-cam` yalnız düzenleyici açıkken vardır. `slider()`, `chips()` ve `paintTrack()` sarılır (yalnız sınıf, simge ve renk eklenir). `koTema.cevir()` `st-cam` kurallarını çevirmez.
- Doğrulama: masaüstü Chrome'da 360, 412 ve 1200 px; aynı ayarlarla kaydedilen fotoğraf eski sürümle piksel piksel aynı.

## 3.03 (24.12.2026): Açık temanın pastelleri daha gri (Karanlık Oda 7.53)

- Ahmet'in seçimi: bölüm renkleri bir kademe daha grileşti (özgün doygunluğun %38'i; 7.52'de %60). Alt menü, sekmeler ve zemin birlikte değişir. Koyu tema aynı.

## 3.02 (24.12.2026): Açık temada menü düzeltmeleri (Karanlık Oda 7.52)

- Filtreler'in küçük resimli şeridinde resimlerin arkasına düşen renkli yuvarlaklar kalktı; "Klasik" panel görünümünde sekme yazıları hapın içine ortalandı ve kenar boşluğu verildi.
- Başlıktaki fırça ve kare (görünüm) simgeleri ince çizgili (iki temada da).
- Pastel bölüm renkleri daha grimsi (doygunluk %40 azaltıldı); zemin, menü düğmeleri ve sekmeler birlikte değişir.
- Açık anahtarlar (ör. Otomatik Düzelt) artık koyu renkte görünür; ana menünün üstündeki çift çizgi teke indi.
- Teknik: `koTema.cevir()` çevrilen kuralları `:where()` ile yazar; özgüllük değişmediği için `:checked` / `.on` kuralları ezilmez.

## 3.01 (24.12.2026): Karanlık Oda'ya açık tema (Karanlık Oda 7.51)

- Ahmet'in isteği: "Karanlık Oda'ya da açık tema ekle, Stüdyo örneğindeki gibi". Yerel Stüdyo'nun Pastel temasının renkleri kullanıldı: açık zemin, beyaz kartlar, koyu arduvaz vurgu, pastel dolgulu alt menü düğmeleri; zemin açık bölümün rengine hafifçe boyanır.
- Seçim: giriş ⋯ menüsü, ⚙ Ayarlar ve düzenleyicinin ⋯ menüsünde **Tema: Koyu tema / Açık tema**. Varsayılan koyu. Seçim `localStorage['studyo.koTema']` içinde saklanır, ilk karede uygulanır.
- Teknik: `html.ko-acik` + `data-theme="light"`. Koyu zemine göre sabit yazılmış renkler `koTema.cevir()` ile stil kurallarından okunup açık karşılığına çevrilir; sonradan eklenen stiller de kapsanır. `#stage` (fotoğraf üstü) ve Bloğum'un kendi açık renkleri çevrilmez.
- 2.41'deki "hep koyu" kilidi kaldırıldı; tema için tek kaynak `ko-acik` sınıfıdır (`applyTheme` buna bakar).

## 3.00 (22.12.2026): Filtreler sadeleşti (Karanlık Oda 7.50)

- Ahmet'in isteğiyle silindi: **Lightroom koleksiyonu** (7.34, Drive'dan 425 preset), **Drive DNG tabloları** (7.45–7.46, `foto/lr/` dahil), **📌 Örneklerimden** (7.43–7.44). Hepsi birbirine benziyordu.
- Kalanlar: Hazır ayarlarım, Stil kopyala, ⭐ Favoriler · 🔍 Ara, Sulu boya, 📷 Senin fotoğraflarından, Kamp, Mevsim ve hava, Sonbahar, Çiçek, Lightroom tarzı (eski), kış filtreleri; Kenarlık ayrı araçta, dokunulmadı.
- Silinen bir filtre favorilerde ya da kayıtlı bir düzenlemede seçiliyse artık uygulanmaz (filtre yok sayılır).

## 2.99 (18.12.2026): Sulu boya › girintili çıkıntılı hale kenarları (Karanlık Oda 7.49)

- Ahmet "girintili çıkıntılı olsun" dedi; sohbette 4 kenar örneği gösterildi, hepsi istendi. Sulu boya şeridine eklendi (Pastel hale'den sonra): **Dalgalı hale** (yumuşak, iniş çıkışlı) · **Fırça hale** (kısa düzensiz fırça darbeleri) · **Yırtık kâğıt hale** (keskin tırtıklı) · **Bulut hale** (yuvarlak kar topakları).
- Hepsi aynı ton ve netlik (Pastel hale); yalnız kenar biçimi farklı (`kt`). Kenar: elips uzaklığı + açıya bağlı çok frekanslı gürültü (girinti) + alan gürültüsü; bulutta kenar boyunca 46 topak. Beyaz çerçeve kaydırıcısı sınırı içe/dışa kaydırır. Pastel hale (düz oval) seçenek olarak kaldı.
- Kayıt tam çözünürlükte; 12 MP fotoğrafta ≈4–5 sn (masaüstü ölçümü).

## 2.98 (18.12.2026): Sulu boya › Pastel hale; filtre başlığı sade (Karanlık Oda 7.48)

- **Yeni: Filtreler › Sulu boya › Pastel hale** (Ahmet'in kar fotoğrafı örneği): pastel leylak ton (açıklar leylak, gölgeler mavi-mor), ayrıntı netliği, kenarları yumuşak, hafif düzensiz beyaz oval çerçeve. Örnekten ölçüldü: çerçeve elips uzaklığı ≈0,7'de başlar, ≈0,95'te tam beyaz. Kaydırıcılar: Yoğunluk · Renk · Netlik · Beyaz çerçeve. Kayıt tam çözünürlükte (küçültülmez; `sumieHale`).
- **Filtreler başlığındaki uzun filtre adı kaldırıldı** (başlık kırılıp "Fi" kalıyordu). Seçili filtre şeritte işaretli ve altında adı yazılı.

## 2.97 (18.12.2026): Filtre küçük resimleri Lightroom boyutunda (Karanlık Oda 7.47)

- **Pro düzeninde Filtreler şeridi** (Ahmet'in Lightroom ekranı örnek): kare küçük resim ekran genişliğinin ≈%30'u (412 px telefonda ≈124 px; 96–160 px arası), aralık ≈%4 (≈16 px), altında 13 px ad. Satırda ~3 resim, şerit yana kayar. Önceki: 72 px.
- Küçük resimler 160 yerine 240 px çiziliyor (büyük karede bulanık kalmasın); tuval 152 → 240. Lightroom koleksiyonu dahil bütün filtre şeritleri.
- Diğer görünümler (Klasik, Pastel kart/ızgara/liste) değişmedi.

## 2.96 (12.12.2026): Lightroom koleksiyonu gerçek Lightroom tablolarıyla (Karanlık Oda 7.46)

- **Ne değişti:** Filtreler › Lightroom koleksiyonundaki (7.34, 425 hazır ayar) DNG'lerden içinde önce/sonra fotoğrafı olanlar artık kaydırıcı çevirisiyle değil, Lightroom'un gerçek çıktısından çıkarılmış 33³ tabloyla uygulanıyor.
- **İlk adım 25 hazır ayar:** 1, 3–23, 25, 31, 32 numaralar (Vanilla Pop, Tequila Sunrise 1, Warm White Moody, moody soft, Orange&Black ve 20'lik orange-teal paketi). Adları, numaraları, favorileri ve klasörleri aynı kaldı.
- **☁ Lightroom (Drive) kaldırıldı:** 7.45'teki bu bölüm, aynı 5 hazır ayarın ikinci kopyasıydı.
- **Ölçüm (aynı 25 fotoğraf, uygulamanın kendi işleme hattı, Lightroom çıktısına karşı, gren/keskinlik ayrılmış):**
  - Eski yöntemde ortalama ΔE 7,1; 25'in 25'i hedef dışı.
  - Yeni yöntemde ortalama ΔE 1,8; 16'sı birebir, 9'u yaklaşık.
  - Yaklaşık kalanların hepsinde çok güçlü netlik var (+45…+100). Netlik yerel bir etki; uygulamanın netlik hesabı Lightroom'unkiyle aynı değil. Netlik katsayısı 0,5 / 0,7 / 1,0 ile denendi; en yakını 0,5.
  - 20'lik paketin hepsi aynı tek fotoğraftan yapılmış; fotoğrafta olmayan renkler komşulardan doldurulur.
- **Tablolar index.html'in dışında:** `foto/lr/tN.bin` 33³ (uygulanan filtre için, 108 KB), `foto/lr/kG.bin` grubun 17³ küçük resim paketi. İlk kullanımda indirilir ve önbelleğe (`lr-tablo-v1`) konur; sonra çevrimdışı çalışır. İndirilemezse tek uyarı verilir ve 15 sn yeniden denenmez.
- **Otomatik beyaz dengesi:** Lightroom'da olmadığı için tablolu filtrelerde varsayılan olarak kapalı. 7.34 çözümünde ve 7.36 filtre kutusunda (aynı mantığı paylaşan iki yer) düzeltildi; kutudan istenirse yine açılabilir.
- **Araç:** `arac/` klasöründe DNG'den önce/sonra çıkarma, tablo kurma ve ölçme betikleri.

| Hazır ayar | ΔE ort. | En kötü %5 | Sonuç |
|---|---|---|---|
| 1 · Vanilla Pop | 1.46 | 3.80 | birebir |
| 3 · 03 | 2.02 | 4.45 | yaklaşık |
| 4 · 06 | 1.61 | 3.63 | birebir |
| 5 · 04 | 2.12 | 4.23 | yaklaşık |
| 6 · 02 | 1.94 | 4.61 | birebir |
| 7 · 01 | 2.93 | 8.59 | yaklaşık |
| 8 · 20 | 1.28 | 2.72 | birebir |
| 9 · 19 | 2.47 | 6.55 | yaklaşık |
| 10 · 16 | 1.86 | 4.02 | birebir |
| 11 · 18 | 1.54 | 3.26 | birebir |
| 12 · 17 | 2.10 | 4.85 | yaklaşık |
| 13 · 15 | 1.90 | 4.30 | birebir |
| 14 · 14 | 2.15 | 4.35 | yaklaşık |
| 15 · 13 | 1.20 | 2.68 | birebir |
| 16 · 12 | 1.89 | 3.79 | birebir |
| 17 · 11 | 2.43 | 5.93 | yaklaşık |
| 18 · 10 | 2.16 | 5.29 | yaklaşık |
| 19 · 09 | 1.90 | 4.17 | birebir |
| 20 · 08 | 1.73 | 3.71 | birebir |
| 21 · 07 | 2.27 | 5.10 | yaklaşık |
| 22 · 05 | 1.46 | 3.24 | birebir |
| 23 · Tequila Sunrise 1 | 1.13 | 3.06 | birebir |
| 25 · Warm White 05 Moody | 0.54 | 2.13 | birebir |
| 31 · moody soft | 1.55 | 3.53 | birebir |
| 32 · Orange&Black | 0.64 | 1.65 | birebir |

## 2.95 (12.12.2026): Filtreler › ☁ Lightroom (Drive) — gerçek Lightroom çıktısından 5 filtre (Karanlık Oda 7.45)

- **Yeni bölüm ☁ Lightroom (Drive):** Ahmet'in Google Drive'ındaki Lightroom Mobile DNG hazır ayarlarından 5 tanesi: Tequila Sunrise 1, Vanilla Pop, Orange & Black, Moody Soft, Warm White · Moody. Küçük resimleriyle, "📌 Örneklerimden"in arkasında.
- **Yöntem:** Bu DNG'ler JPEG'den yapılmış (UniqueCameraModel = JPEG, profil Embedded). İçlerinde asıl fotoğraf (önce) ve Lightroom'un ayarlı çıktısı (sonra) aynı kadrajda duruyor. Her çiftten 33³ 3B LUT çıkarıldı: düzgünleştirilmiş en küçük kareler, boş renk hücreleri komşulardan, vinyet payı için kenarlar hariç.
- **Renk dışı etkiler:** Gren, netlik, gürültü azaltma ve vinyet, hazır ayarın kendi XMP değerlerinden mevcut kaydırıcılarla eklendi. Tablolar koda gömülü (silinip kurulsa da kaybolmaz).
- **Doğrulama (gerçek önce/sonra):**
  - Ayrılmış piksellerde (tablo hiç görmedi) ΔE2000 ortalaması 0,8–2,7.
  - Gren ve keskinlik ayrılınca (σ=1,5) ortalama 1,1–1,6, en kötü %5'lik dilim 3,1–3,8.
  - Uygulamanın kendi işleme hattında, Lightroom çıktısına karşı: ortalama 0,54–1,55, en kötü %5'lik dilim 1,6–3,8. Hepsi hedefte (ortalama < 2, en kötü %5 < 5).
- **Hazır ayarlar:** İçe aktar · Dışa aktar · .atn / Hald satırı en üste taşındı (düzenleyicide ve kitaplıkta).

## 2.94 (12.12.2026): 📌 Örneklerimden — 20 filtre elle yeniden tasarlandı (Karanlık Oda 7.44)

- **Neden:** 7.43'teki otomatik uydurulan filtreler silik çıktı ve birbirine benziyordu; örneklerle ilgileri zayıftı. Kök neden: örneklerin "önce" hâli olmadığı için türetilen "sahte önce" görünümün çoğunu zaten taşıyordu, filtreye yalnız küçük bir artık kaldı. Ölçüm de döngüseldi (filtre kendi sahte öncesine karşı ölçülmüştü).
- **Yeni yöntem:** Her örneğin ayırt edici özelliği ayrı bir tarif olarak elle kuruldu:
  - Seçici renk: Kitap · koyu orman, Matara · kırmızı vurgu, Fincan · koyu yeşil, Gül · turuncu güz, Mor çiçek.
  - Camgöbeği gölge + turuncu: Fırtına çayı.
  - Mor/lavanta tonu: Patika · lavanta, Yağmurlu nehir · mor.
  - Soluk film: Ayna.
  - Sarı vurgu: Kuru dere · sarı güz, Çay · altın yaprak.
  - Camgöbeği gök: Nehir · turkuaz gök, Çınar · camgöbeği.
  - Canlı bahar: Demlik, Çimende çaydanlık, Bahar ağacı.
  - HDR: Güz yolu, Meydan.
- **Tarif (Lab):** pozlama · gama · kontrast · siyah kaldırma · beyaz sınırı · genel doygunluk · 8 ton bandında doygunluk / ton kayması / parlaklık · koyu yerlerde doygunluk azaltma · gölge/orta/ışık renk sapması. Renk dışı etkiler (netlik, doku, HDR, pus, vinyet, gren) mevcut kaydırıcılarla eklenir.
- **Yapı:** Tarifler koda gömülü (uygulama silinip kurulsa da kaybolmaz). Kimlikler aynı kaldı, favoriler ve klasörler korunur.
- **Doğrulama:**
  - JS ile Python modeli birebir aynı sonucu veriyor.
  - 33³ LUT aradeğer farkı ortalama 0,6/255.
  - Her filtre uygulamanın kendi işleme hattında 3 deneme fotoğrafına uygulanıp örnekle yan yana karşılaştırıldı; karşılaştırma tablosu onaylandı.
- **Bilinen sınırlar:**
  - Mor çiçek: sarıya yakın çimen tam griye dönmüyor (çiçek tozunun sarısı korunuyor).
  - Kâğıt/kabartma dokusu yalnız doku kaydırıcısıyla yaklaşık veriliyor.
  - Arka plan bulanıklığı yok.

## 2.93 (12.12.2026): Filtreler › 📌 Örneklerimden — 20 yaklaşık filtre (Karanlık Oda 7.43)

- **Yeni bölüm:** Filtreler'de "📷 Senin fotoğraflarından"ın hemen arkasında **📌 Örneklerimden**. Üst sekmelerde kendi görsel kutusu var, her filtrenin küçük resmi açık fotoğrafla çizilir.
- **Kaynak:** Ahmet'in en çok kullandığı Lightroom düzenlemelerinden 17 fotoğraf ve 3 video karesi. Örneklerin yalnız "sonra" hâli vardı. Bu yüzden filtrelerin **hepsi yaklaşık**; birebir LUT çıkarılamaz.
- **Yöntem:**
  - Her örnekten ölçülerek yumuşak bir "sahte önce" üretildi. Tonlar seviyelendi, gölge/orta/ışık renk sapması alındı, ton bantlarının doygunluğu doğal düzeye çekildi.
  - Sahte önce → sonra arasına Lab uzayında düzgün bir renk modeli uyduruldu: 9 düğümlü ton eğrisi, 8 ton bandında doygunluk / ton kayması / parlaklık, gölge-orta-ışık renk sapması.
  - Seçici renk örneklerinde (yeşili griye çekip kırmızıyı/moru bırakanlar) bant doygunlukları elle sınırlandı. Renk alanı dışına çıkan renkler kanal kırpması yerine doygunluk azaltılarak içeri alınır (ton kayması ve patlama olmaz).
  - Model parametreleri **koda gömülü**. 33³ 3B LUT sayfada üretilir, kitaplığa yazılmaz. Uygulama silinip kurulsa da filtreler kaybolmaz.
- **Renk dışı etkiler:** gren, vinyet ve netlik mevcut kaydırıcılarla eklendi; değerler göz kararıdır. Kâğıt/kabartma dokusu (3 örnek) ve arka plan bulanıklığı filtreye girmedi.
- **Altyapı:** Kar · turuncu ailesinin altyapısı kullanıldı. Yoğunluk, Nerede uygulansın, Favoriler, Ara, ✎ Adını değiştir ve 📁 Klasöre taşı aynen çalışır. Ayar kartında Yoğunluk · Renk · Siyahlar · Ayrıntı var. Bu filtrelerde "Beyaz (kar)" kaydırıcısı gösterilmez.
- **Doğrulama:**
  - Uygulamadaki çıktı Python modeliyle karşılaştırıldı (renk dışı etkisi olmayan filtrelerde ΔE2000 ort. 0,3).
  - Sahte önceye uygulanan filtre ile örnek arasındaki ΔE2000 değeri ort. 0,9–2,9, en kötü %5'lik dilimde 1,7–5,3.
  - Başka fotoğraflarda (portre, fincan, gece, çimen, nehir) aşırı kayma ve kırpılma denetlendi.
- **Filtreler:** Nehir · turkuaz gök, Eski ev · sulu boya, Güz yolu · HDR, Ayna · soluk film, Çimende çaydanlık, Kasaba · mavi gök, Kitap · koyu orman, Çay · altın yaprak, Fırtına çayı, Meydan · berrak mavi, Gül · turuncu güz, Mor çiçek · seçici renk, Bahar ağacı · mavi akşam, Yağmurlu nehir · mor, Patika · lavanta, Çınar · camgöbeği, Kuru dere · sarı güz, Demlik · canlı bahar, Matara · kırmızı vurgu, Fincan · koyu yeşil.

## 2.92 (12.12.2026): Düzenli panel görünümü — tüm araç panellerinde tek arayüz standardı (Karanlık Oda 7.42)

- **Ortak bileşenler (bütün paneller):**
  - Bölüm sekmeleri kapsül seçici olur (ör. Hazır ayarlar | İnce ayar). Sekme çoksa kapsül şerit yana kayar.
  - Seçenekler hap biçimindedir; seçili hap vurgu rengiyle dolar.
  - Büyük seçenekler başlık + açıklamalı karttır.
  - Aç/kapa anahtarları kaydırmalı anahtardır.
  - Kaydırıcı değeri sağda rozet içinde durur.
  - Düğme satırları hizalı ızgaradır, boş hücre kalmaz.
  - Başlıkta araç simgesi + ad + Sıfırla kapsülü + ⓘ bulunur.
- **İstisna:** Filtreler'in resimli bölüm sekmeleri kendi biçiminde kalır.
- **Otomatik:**
  - Öneriler yana kayan seçim kartlarıdır: Akıllı Otomatik + Doğal DSLR · {sahne} dengesi · {sahne} + filtre · Büyüt (2×) ve kaydet. Seçilen kart çerçeveyle işaretlenir.
  - Otomatik Düzelt ve Perspektif Düzleştir yan yana aç/kapa anahtarıdır. Kapatınca o düzeltme geri alınır; düzleştirme, açı ve perspektifi sıfırlar.
- **Detay:**
  - Hazır ayarlar | İnce ayar bölümleri var.
  - Seçili hazır ayar için **Etki Yoğunluğu** (%0–150) ve durum yazısı eklendi (ör. "Doğal Keskinlik modu aktif. Detayları ve kenar netliğini dengeler."). Yoğunluk düzenlemeyle saklanır.
- **Eski görünüm:** ⋯ › Panel görünümü ile Klasik görünüme dönülür (`ko.duzen`). İşlevler iki görünümde de aynıdır.
- **Test:** Gerçek Chrome'da yapıldı.
  - Bütün paneller görsel olarak gözden geçirildi.
  - Otomatik Düzelt aç/kapa (ışık, beyaz dengesi, kontrast 100 → 0), Perspektif Düzleştir aç/kapa (0,2° → 0), kart seçimi denendi.
  - Detay: DSLR Netliği seçilip yoğunluk %50 yapıldı (keskinlik 30 → 15), sekme değişince seçim ve yoğunluk korundu.
  - Klasik görünüme geçiş denendi. Sayfa hatası yok.

## 2.91 (12.12.2026): Drone ana menüde; kar zenginleşti, yağmur eklendi; Filtreler yeniden düzenlendi (Karanlık Oda 7.41)

- **Drone ana menüde:**
  - Alt araç çubuğunda Efektler'in hemen sağında, kendi bölümü var. Efektler'deki eski Drone bölümü kaldırıldı; aynı iş tek yerde duruyor.
  - Basit modda da görünür.
- **Drone paneli:**
  - Panel satırları: Hareket · Yağış (Yok / Kar / Yağmur) · Yoğunluk (Hafif / Orta / Yoğun) · Kenar kararması ve süre.
  - Yağış "Yok" seçiliyken Yoğunluk satırı pasif olur.
  - 7.40'ta kaydedilen seçimler korunarak yeni yapıya çevrilir.
- **Kar (zenginleşti):**
  - Tanelerin saydamlığı farklı.
  - Rüzgârla savrulma var.
  - Önde iri ve yumuşak (bulanık) taneler var.
  - "Orta" yoğunluk, 7.40'taki karın tane sayısını, boyunu ve hızını korur. Hafif ×0,5, Yoğun ×1,8.
- **Yağmur (yeni):**
  - Damlalar üç katmanda, eğik çizgiler halinde yağar. Eğim rüzgârla değişir. Hafif bir pus da eklenir.
  - Her damla koyu ince bir gölge ve açık bir özle çizilir. Böylece karda ve gökyüzünde de, koyu zeminde de görünür.
- **Filtreler:**
  - Bölüm sırası: Hazır ayarlarım · Stil kopyala ("Ayarları birebir çıkar" ve stil kontrolleriyle birlikte) · Favoriler · Ara · … · Lightroom.
  - Panelin sonundaki "Bulanıklaştır ›" bağlantısı kaldırıldı. Bulanıklaştır ana menüde zaten var.
  - Lightroom filtreleri (Lightroom tarzı + 425'lik koleksiyon) tek bir **Lightroom** bölümünde toplandı. Her koleksiyon açılır-kapanır başlıktır, kapalı başlar ve açık bırakılanlar hatırlanır. Ara, kapalı koleksiyonlardaki filtreleri de bulur.
- **Test:** Gerçek Chrome'da yapıldı:
  - Araç çubuğu sırası, Drone paneli, Filtreler bölüm sekmeleri ve Lightroom açılır başlıkları kontrol edildi.
  - Sinematik + yoğun kar ve Derinlik + yağmur videoları üretilip karelere bakıldı.
  - Sayfa hatası yok.

## 2.90 (12.12.2026): Efektler › Drone videosu — tek fotoğraftan drone çekimi gibi MP4 (Karanlık Oda 7.40)

- **Yer:** Efektler panelinin altında **Drone videosu** bölümü. Alt araç çubuğu değişmedi.
- **Dört hareket:**
  - **Sinematik:** Yüze yakın başlar, derinlik hissiyle geri çekilir, sonra yamaca doğru yükselir. Varsayılan 14 sn, kar yağışı ve kenar kararması açık.
  - **Derinlik:** Derinlik hissiyle geri çekilir. Kişi ve önündekiler arka plana göre daha hızlı küçülür.
  - **Yükselme:** Yüze yakın başlar, yukarıya, yamaca doğru kayar. Öndeki zemin aşağı akar.
  - **Uzaklaşma:** Hafif dönüşle düz uzaklaşma.
  - Derinlik, Yükselme ve Uzaklaşma varsayılan olarak 10 sn ve sadedir.
- **Seçenekler:** Kar, Kenar (kenar kararması), süre 10 / 14 / 20 sn. Son seçim hatırlanır.
- **Çıktı:**
  - Dikey fotoğraf 1080×1920, yatay fotoğraf 1920×1080, kareye yakın fotoğraf 1080×1080.
  - Video H.264 MP4 olarak 30 fps kaydedilir. H.264 yoksa VP9 kullanılır.
  - Bitince tam ekran önizleme açılır: Yeniden · Paylaş · İndir.
  - Görüntü fotoğrafın sınırları içinde kalır; fotoğrafın dışında kalan alan üretilmez.
- **Nasıl çalışır:**
  - Kişi yapay zekâ ile ayrılır ve ayrı katman olarak taşınır. Kişinin arkasında kalan boşluk çevre renkleriyle doldurulur.
  - Arka plan zemin düzleminin derinliğiyle kayar (parallaks).
  - Çizim WebGL2 ile, kodlama WebCodecs ile yapılır. Hepsi telefonda çalışır; dosya dışarı gönderilmez.
  - Hareket formülleri sohbette onaylanan Python/OpenCV sürümünün birebir aktarımıdır.
- **Yeni model (`yz/model/insan.*`):**
  - U²-Net human segmentation kullanılır; rembg'nin `u2net_human_seg` modelidir.
  - Ağırlıklar fp16 olarak 5 parçada saklanır (~88 MB). İlk kullanımda iner, sonra önbellekte kalır.
  - Mevcut ISNet nesne modeli bu iş için uygun değildi: kişiyle birlikte önündeki kütüğü de seçiyordu ve katmanlarda hayalet görüntü oluşuyordu.
  - `yz/motor.js`: `stYZ.insan(tuval)` eklendi. Model yükleyici model yapılandırması alacak şekilde genelleştirildi; Kes'in davranışı değişmedi.
- **Test:**
  - Gerçek Chrome'da (başsız) uygulamanın kendisiyle dört hareketin hepsi üretildi. Onaylanan Python videolarıyla kare kare karşılaştırıldı.
  - Fark yalnızca başlangıç noktasındadır: yüz noktası otomatik bulunuyor (birkaç piksel kayma), hareket ve katmanlar aynı.
  - Yatay fotoğrafla 1920×1080 çıktı denendi.
  - Tarayıcıdaki fp16 model, Python'daki rembg maskesini aynen verdi (ortalama fark 0,002/255).

## 2.89 (11.12.2026): Katmanlar — arka plana ve ön plana ayrı efekt; kesilen nesneyi esnek yerleştirme (Karanlık Oda 7.39)

- **Katman yapma:** Kes › Kaydet sayfasında yeni bir düğme var: **Düzenlemede katman yap**. Düzenlenmiş fotoğraf (kırpma dahil) yeni temel olur, kesim maskesi saklanır ve normal düzenlemeye dönülür. ↶ ile katman öncesine geri dönülebilir.
- **Katman seçimi:** Başlıkta **[Arka | Ön | ✕]** düğmeleri görünür.
  - Işık, Renk ve Efekt kaydırıcıları, eğriler, HSL ve filtreler yalnız seçili katmana uygulanır. Öteki katmanın ayarları saklanır, katmanlar arasında geçince geri gelir. Seçilen katman bir an vurgu rengiyle parlar.
  - Arka plan katmanında **Arka plan bulanıklığı** bütün arka planı eşit biçimde bulanıklaştırır; nesne net kalır.
  - Kırpma, yazılar, leke silme ve fırça iki katmanda ortak çalışır.
  - ✕ katmanları kaldırır. İki kez dokunulur; öteki katmanın ayarları silinir.
- **Onayla:** Katman varken filtre yalnız seçili katmana işlenir.
- **Kaydetme:** Kayıt, paylaşım ve kitaplık çıktıları iki katmanı tam çözünürlükte birleştirir.
- **Kesilen nesneyi başka fotoğrafa yerleştirme ("Fotoğraf" arka planı):**
  - Önizleme büyüdü: ekranın yaklaşık yarısı (28vh → 52vh) ve daha net.
  - İki parmakla aynı anda büyütülür, döndürülür ve taşınır. Dik açılarda döndürme kendiliğinden hizalanır.
  - Bir parmak kalkınca kalan parmakla, nesne sıçramadan sürüklemeye devam edilir.
  - Nesne boyu %5–500 arasında ayarlanabilir; önceden %20–250'ydi.
  - Yeni ayar ve düğmeler: Döndür kaydırıcısı, ↔ Aynala, Ortala, Konumu sıfırla.
- **Test:** Sentetik bir kesimle denendi. Arka plan gri yapıldı, ön plan ısıtıldı; önizlemede ve tam çözünürlük çıktıda ön plan sıcak, arka plan gri çıktı. Onayla yalnız seçili katmana uygulandı, ↶ ile katman öncesine dönüldü.

## 2.88 (11.12.2026): Filtre klasörleri, ad değiştirme, uzun basınca favori, belirgin tutmaç (Karanlık Oda 7.38)

- **Panel tutmacı:**
  - Sürükleme daha seri: panel artık her parmak hareketinde değil, ekran karesi başına bir kez güncelleniyor. Pahalı yeniden yerleşim yalnız bırakınca yapılıyor.
  - Tutmaç noktası daha büyük ve daha açık renkli; sürüklerken vurgu rengine dönüyor.
- **Panel üstteyken fotoğrafı yukarı sürükleme:** Panel fotoğrafın üstündeyken, panelin altında kalan kısmı görmek için fotoğrafı parmakla yukarı sürükleyebilirsin. En fazla altta kalan kısım kadar kayar; aşağı sürükleyince geri gelir. Sağa-sola kaydırınca filtre değiştirme eskisi gibi çalışıyor.
- **Favori:**
  - Filtreye uzun basınca favoriye eklenir, yeniden uzun basınca çıkar. Telefon hafifçe titrer ve bilgi yazısı çıkar.
  - Köşedeki ★ artık dokunmaya tepki vermiyor (istemeden basılıyordu) ve yalnız favorilerde görünüyor.
  - Kısa dokunuş eskisi gibi filtreyi uygular.
- **Ad değiştirme ve klasörler:** Seçili filtrenin ayar kutusunda ✎ Adını değiştir ve 📁 Klasöre taşı düğmeleri var.
  - Klasöre taşırken var olan bir klasörü seçebilir, ＋ Yeni klasör açabilir ya da filtreyi klasörden çıkarabilirsin.
  - Her klasör, üst sekmelerde Favoriler ve Ara'dan sonra kendi sekmesi olarak görünür.
  - Taşınan filtre eski bölümünden kalkar; Favoriler'de ve Ara'da görünmeye devam eder. Kaydırarak filtre değiştirirken de atlanır.
  - Klasör sekmesinde klasörün adını değiştirebilir ya da klasörü silebilirsin (silmek için iki kez dokunulur). Silinen klasördeki filtreler eski yerlerine döner.
  - Adı değiştirilen filtre, Ara'da özgün adıyla da bulunur. Bu bilgiler bu cihazda saklanır (`studyo.filtreKlasor`).
- **Başlık düğmeleri:** Onayla (✓) ve fırça artık ↶ gibi küçük, yuvarlak simgeler; tam ekranda da öyle. Diğer bölümlerdeki Sıfırla ve Uygula yazıları küçüldü.

## 2.87 (10.12.2026): Titreme ve parlama düzeltmesi (Karanlık Oda 7.37)

- **Başlıkta Onayla ile 🖌 yer değiştiriyordu.** İki düğme her 0,4 saniyede yer değiştirdiği için başlık titriyordu. Artık 🖌, Onayla ve ↶ düğmelerinin sonunda sabit duruyor.
- **Bölüm düzeni kendini sürekli yeniden kuruyordu.** Bu sorun daha eskiden beri vardı. Düzen, kendi yazdığı "gizli" bilgisini değişiklik sanıp saniyede yaklaşık 7 kez yeniden çalışıyordu. Her turda başlık satırı bir sonraki karede yeniden ölçülüp zıplıyordu; sekmelerdeki küçük resimler de silinip yeniden çiziliyordu. Bu yüzden titreme ve parlama oluyordu. Artık değişmeyen bilgi değişiklik sayılmıyor, ölçüm aynı karede yapılıyor ve küçük resim geçici olarak yoksa öncekisi korunuyor.
- **Tam ekranda fırça açıkken alttaki Onayla çubuğu yanıp sönüyordu.** Düzeltildi.
- **Onaylanmış filtreyi fırçayla silerken takılma oluyordu.** Görüntü her parmak hareketinde baştan karıştırılıyordu. Artık saniyede en çok yaklaşık 12 kez karıştırılıyor; parmağı kaldırınca son hal mutlaka çiziliyor.
- **Test:** Filtre seçiliyken, onaydan sonra, fırça açıkken ve tam ekranda 3'er saniye boyunca sayfadaki değişiklikler sayıldı. Hiçbirinde boşuna yapılan bir değişiklik kalmadı. Önceden 3 saniyede yaklaşık 1000 değişiklik oluyordu.

## 2.86 (10.12.2026): Filtre ayar kutusu · 🖌 fırçayla silme · RAW (DNG) banyo (Karanlık Oda 7.36)

- **Her filtrenin altında ayar kutusu:** Hangi bölümde olursa olsun, seçilen filtrenin şeridinin altında bir ayar kutusu açılır. İçinde dört ayar var: Yoğunluk, Beyaz dengesi (otomatik, 0–150%), Siyahlar (derinlik) ve Ayrıntı. Kutuda ayrıca 🖌 Fırçayla sil düğmesi ile silinenleri geri getiren bir düğme bulunur.
  - Lightroom filtrelerinde beyaz dengesi %100'den başlar.
  - Kar · turuncu ailesinin kendi kutusu olduğu gibi duruyor.
- **🖌 düğmesi:** Başlıkta Onayla'nın yanında, tam ekranda ise altta durur. İnce bir fırça çubuğu açar: Sil / Geri boya, Boyut, Opaklık, Bitti.
  - Seçili filtre varsa: filtrenin etkisi, boyadığın yerden opaklık kadar kalkar. Onayla bu silmeyi de fotoğrafa işler; önceden işlemiyordu.
  - Seçili filtre yoksa ve daha önce onaylanmış bir filtre varsa: boyadığın yerde onaydan önceki fotoğraf opaklık kadar geri gelir. Bitti'ye basınca fotoğrafa işlenir; ↶ ile geri alınabilir.
- **RAW (DNG) banyo:** Telefonun Pro modda çektiği DNG artık gömülü önizlemeden değil, ham veriden geliştiriliyor. Dış kütüphane kullanılmıyor ve ilk seferdeki soru kaldırıldı.
  - Sırasıyla şunlar yapılıyor:
    1. Siyah ve beyaz seviyesi ayarlanır.
    2. Objektif gölgelenmesi düzeltilir (DNG GainMap).
    3. Kameranın beyaz dengesi uygulanır.
    4. Bayer renk ayrıştırması yapılır (Malvar-He-Cutler); Linear DNG ise bu adım atlanır.
    5. Kamera renk matrisiyle sRGB'ye çevrilir.
    6. Parlak yerler sıkıştırılarak kurtarılır, gölgeler hafifçe açılır, doymuş piksellerde renk kayması önlenir.
    7. Yön ve varsayılan kırpma uygulanır.
  - 20 MP'den büyük RAW'lar 2×2 birleştirilerek yarım boyutta geliştirilir.
  - JPEG XL sıkıştırmalı DNG'ler (Expert RAW) tarayıcıda çözülemiyor; bunlarda gömülü önizleme açılır.
  - Doğrulama: bilinen bir fotoğraftan üretilen deneme DNG'leri geliştirilip asıl fotoğrafla karşılaştırıldı. Ortalama fark: Bayer 3,6/255, Linear 1,3/255.

## 2.85 (10.12.2026): Filtreler › ★ Favoriler ve 🔍 Ara (Karanlık Oda 7.35)

- Her filtrenin küçük resminin sağ üst köşesinde bir ☆ var. Ona dokununca ★ olur ve filtre **Favoriler** sekmesine eklenir; yeniden dokununca çıkar. Küçük resmin kendisine dokunmak eskisi gibi filtreyi uygular.
- Filtreler'in ilk iki sekmesi artık **Favoriler** ve **Ara**.
- Ara sekmesinde yazdıkça bütün filtreler süzülür, Lightroom koleksiyonu da dahil. Türkçe ve İngilizce eş anlamlılar birlikte aranır: kar = snow = kış = winter = ayaz … Film, sonbahar, gün batımı, moody, pastel gibi aramalar da aynı şekilde çalışır.
- Kış filtrelerinin adında "kar" geçmese de (Şeker & Baharat, Tatil, Nordik…) bunlar kar aramasında çıkar.
- Bir arama sonucuna dokununca arama kutusundaki yazı ve sonuçlar yerinde kalır.
- Favoriler bu cihazda saklanır (`studyo.filtreFav`).
- Düzeltme: başlıktaki "✓ Onayla" düğmesi yanındaki düğmenin üstüne taşıyordu.

## 2.84 (10.12.2026): Lightroom koleksiyonu — 425 preset kalıcı filtre (Karanlık Oda 7.34)

- Drive'daki "lightroom" klasöründeki presetler (DNG, XMP, lrtemplate, CUBE) uygulamanın içine gömüldü. Filtreler › **Lightroom 1–65 … 397–457** bölümlerinde (7 sekme) duruyor. Telefonun hafızasına bağlı olmadıkları için kaybolmazlar.
- Her filtre önce **otomatik beyaz dengesi** yapar, sonra presetin ayarlarını uygular (ışık, renk, HSL, ton eğrisi, renk dengesi, gren). CUBE presetleri 17³ LUT olarak gömülü (ortalama sapma 1/255'ten az).
- Kendi otomatik beyaz dengen de açıksa ikisi toplanmaz; büyük olan kullanılır.
- Filtre adındaki numara, karşılaştırma sayfalarındaki sarı numarayla aynı.
- Küçük resimler, bölümü açtığında çizilir (425 küçük resim birden çizilmez).
- Kaydırarak filtre değiştirme ve "✓ Onayla" bu bölümlerde de çalışır. Mevcut filtrelerin hiçbiri silinmedi.
- Eklenmeyenler:
  - 10 MB'tan büyük 32 dosya: Drive bağlantısı bunları indirmiyor.
  - İki .atn dosyası: bunlar Photoshop eylemi, Lightroom ayarı değil.
- Sayfa boyutu yaklaşık 360 KB arttı.

## 2.83 (10.12.2026): "Kar · berrak" filtresi (Karanlık Oda 7.33)
- Filtreler › Senin fotoğraflarından, kış filtrelerinin başında: **Kar · berrak**. Beğenilen görünüm (başka bir yapay zekanın ilk park fotoğrafına yaptığı düzenleme) orijinalle karşılaştırılıp ölçüldü: 40 noktalı ton eğrisi (kar parlaklığına göre), kar hafif soğuk beyaz, renkli yerlerde doygunluk ×1,5 (kar/gri korunur).
- Ölçülen sonuç: kar 224·228·239 (hedef 225·231·241), ton dağılımı ±1/255. Kar rengi ölçümü 7.29 kış filtreleriyle aynı (her fotoğrafta önce kardaki gri/mavi döküm nötrlenir).
- JS formülü Python örneğiyle karşılaştırıldı (ortalama fark 0,56/255); uygulamada küçük resim ve grafik kartı yolu aynı sonucu veriyor. Telefonda denenmedi.

## 2.82 (10.12.2026): Filtreleri üst üste uygulama — "✓ Onayla" (Karanlık Oda 7.32)
- Filtre seçiliyken **✓ Onayla**: filtre fotoğrafın kendisine tam çözünürlükte işlenir (JPG %97 / PNG). Yalnız filtre işlenir; Işık, Renk, kırpma, yazı vb. ayarlar ayrı ve değiştirilebilir kalır. Sonra seçilen filtre bu yeni fotoğrafın üstüne uygulanır; istenildiği kadar tekrarlanır.
- **↶ Onayı geri al**: son onayı geri alır, o filtreyi yeniden seçili getirir (en çok 8 adım saklanır, kayıtta tutulur). Orijinal dosyan değişmez; kitaplıktaki kayıt güncellenir.
- Düğmeler: Filtreler panelinin başlığında (filtre adının yanında) ve tam ekranda fotoğrafın altında (filtre adı etiketi onların üstünde). Onaydan sonra seçili bölüm sekmesi korunur.
- Not: onay fotoğrafı yeniden açtığı için üstteki genel Geri al geçmişi o noktadan başlar; onayı geri almak için ↶ kullanılır. 16 MP üstü fotoğraflarda işlenen kopya 16 MP ile sınırlanır (dışa aktarmadaki sınırla aynı).
- Masaüstü Chrome'da denendi: Kar · parlak onay → Tatil seç → onay → geri al (Tatil yeniden seçili, önceki fotoğraf geri). Telefonda denenmedi.

## 2.81 (10.12.2026): Filtre kaydırma tam ekranda da çalışır (Karanlık Oda 7.31)
- Sorun: fotoğraf tam ekrandayken kaydırınca "Önce üstten bir filtre bölümü seç" çıkıyordu. Kök neden: tam ekranda panel gizli, kod yalnız görünür şeridi arıyordu.
- Çözüm: bölüm, üst sekmede seçili kategoriden bulunur (panel görünmese de); o da yoksa seçili filtrenin şeridi, o da yoksa son kaydırılan şerit.
- Kaydırmada süre sınırı kaldırıldı (yavaş kaydırma ve meşgul işlemcide de çalışır). Tam ekranda filtre adı etiketi alta alındı (Araçlar / Tam ekrandan çık düğmelerinin altında kalmasın).
- Masaüstü Chrome'da tam ekran ve normal görünümde, bölüm değişimiyle denendi. Telefonda denenmedi.

## 2.80 (10.12.2026): Filtreler · fotoğrafı sağa-sola kaydırarak filtre değiştirme (Karanlık Oda 7.30)
- Filtreler sekmesinde fotoğrafın üstünde tek parmakla yatay kaydırma: **sola → sonraki filtre, sağa → önceki**. Sıra, üst sekmede seçili bölümün şerididir; bölüm değişince o bölümün filtrelerinde gezer. Uçta durur ("Bölümün son/ilk filtresi").
- Şeritteki düğmenin kendisi tetiklenir (dokunarak seçmeyle aynı sonuç, ayar kartı dahil); seçilen küçük resim şeritte ortaya kayar. Fotoğrafın üstünde kısa süre filtre adı ve sırası (ör. "İlkbahar 2 / 19") görünür.
- Yalnız fotoğraf yakınlaştırılmamışken, tek parmakta ve fırça/maske aracı kapalıyken çalışır; kısa ve dikey hareketler sayılmaz (eşik: ekran genişliğinin %12'si). Süre olayın gerçek zamanından ölçülür (işlemci meşgulken de kaydırma kaybolmaz).
- İlk kez Filtreler açılınca bir kez ipucu gösterilir. Dokunarak seçme aynen duruyor.
- Masaüstü Chrome'da telefon boyutunda denendi (ileri, geri, kısa hareket, bölüm değişimi). Telefonda denenmedi.

## 2.79 (10.12.2026): 12 kış filtresi (Karanlık Oda 7.29)
- Filtreler › Senin fotoğraflarından, Çay · bal kırmızısı'ndan sonra: **Kar · parlak, Kar · sıcak, Kar · buz, Kar · film, Kar · pastel, Kar · canlı, Şeker & Baharat, Tatil, Nordik, Beyaz Noel, Kış, Ayaz** — 10.12.2026 sohbetinde oyun parkı fotoğrafına uygulanan düzenlemelerin birebir aynısı (JS formülü Python örneğiyle karşılaştırıldı: ortalama fark < 0,6/255).
- Fotoğrafa göre ölçüm: parlak ve renksiz pikseller (kar) bulunur; kardaki gri/mavi döküm nötrlenir ve kar parlaklığı filtrenin hedefine getirilir. Ölçüm LUT kimliğine yazılır, fotoğraf değişince LUT yenilenir.
- Renk dönüşümü 33³ 3B LUT (Kar · turuncu altyapısı); Beyaz Noel'de ışıma, Kar · film'de gren mevcut ayarlarla eklenir.
- Her filtrenin ayar kartı: Yoğunluk · Beyaz (kar) (beyaz dengesi + aydınlatma gücü) · Renk (renk/ton farklarının gücü) · Siyahlar · Ayrıntı.
- Altyapı: Kar · turuncu bloğunda FT dışarı açıldı (window.stKtFT), LUT kimliğine isteğe bağlı fotoğraf ölçümü eklendi; mevcut iki filtrenin davranışı değişmedi.
- Masaüstü Chrome'da (grafik kartı yolu ve küçük resim yolu) denendi. Telefonda denenmedi.

## 2.78 (09.12.2026): Altyazı · "Pembe vurgu" — kelime kelime okuma (Kareden Videoya 9.16)
- Altyazı › Görünüm'e yeni stil **Pembe vurgu** (kelime kelime): satırın bütün kelimeleri beyaz, kalın yumuşak serifli yazı tipiyle; o an okunan kelimenin arkasında renkli yuvarlak kutu. Kutu bir kelimeden ötekine kayarak geçer, kayarken hafif saydamlaşır; satır değişince yerinde belirir. Satır açılışında hafif büyüme.
- Yazı tipi **Fraunces Yumuşak**: Fraunces (SIL OFL) 900 kalınlık, SOFT 100, opsz 9 sabitlenip latin + latin-ext olarak dosyaya gömüldü (≈33 KB; internetsiz çalışır, Türkçe harfler tam).
- Kelime zamanları: altyazı sesle hizalanmışsa kelimelerin gerçek başlangıcı, değilse hece sayısına göre bölüştürülür (Kısa video stiliyle aynı mantık). Pembe vurguda altyazılar da kısa parçalara (en çok 4 kelime) bölünür.
- Renk satırına **Fuşya** eklendi; Pembe vurgu seçilince renk sarıdaysa fuşyaya geçer. Diğer renkler de seçilebilir; açık renk kutuda kelime koyu yazılır.
- Masaüstü Chrome'da kare kare denendi. Telefonda ve dışa aktarılan videoda denenmedi.

## 2.77 (09.12.2026): Parmak yazısı daha geniş ve derin (Karanlık Oda 7.28)
- Parmak yazısı (Patrick Hand) seçiliyken oluk varsayılanı daha geniş (parmak genişliği ≈ harf yüksekliğinin 1/7'si); diğer yazı tiplerinde aynı kaldı.
- Kenardaki kabarık kar daha belirgin ve düzensiz; oluğun tabanında fotoğrafın dokusu yumuşar (sıkışmış kar).
- Bulutlu ışıkta oluk daha koyu ve derin (önceki sürümde soluk kalıyordu).
- Bulutlu çatı fotoğrafında ve yapay güneşli karda denendi, masaüstü Chrome. Telefonda denenmedi.

## 2.76 (09.12.2026): Parmak yazısı yazı tipi · bulutlu ışık (Karanlık Oda 7.27)
- Yeni yazı tipi **Patrick Hand** (yuvarlak, tek kalınlıkta el yazısı; SIL OFL, dosyaya gömülü, Türkçe harfler tam). Gömülü yazı panelinde **Parmak yazısı** düğmesi (El yazısı / Düz'ün önünde); yazı tipi listesinde de var. "Kara gömülü" şablonu artık bununla açılır.
- Parmak stilinde **Işık: Otomatik · Güneşli · Bulutlu**. Otomatik: yazının çevresindeki kar düz ve donuksa bulutlu sayılır; bulutlu ışıkta gölge yumuşak ve açık, oluk tabanı hafif koyu (güneşli fotoğraftaki keskin mavi gölge bulutlu karda lacivert çizgi gibi duruyordu).
- Gerçek bir bulutlu kar fotoğrafında (çatı) denendi, masaüstü Chrome. Telefonda denenmedi.

## 2.75 (09.12.2026): Gömülü yazı · "Parmak" stili — karda parmakla yazılmış gibi (Karanlık Oda 7.26)
- Gömülü yazının yeni varsayılan stili **Parmak**: harfin orta çizgisi çıkarılır, üstünden sabit kalınlıkta yuvarlak oluk açılır; iki yanda itilen kardan kabarık dudak oluşur. Işık sol üstten alçak açıyla: oluğun ışığa bakan duvarı bembeyaz, dudakların düşürdüğü gölge karda mavi (Kum/Duvar/Ahşap'ta yüzeye uygun renk). Kenarlar hafif düzensiz.
- Metin sekmesinde Yüzey seçiminin hemen altında: **Parmak / Baskı (önceki)** ve **Parmak kalınlığı** (%40–220). Önceki 7.25 görünümü "Baskı (önceki)" olarak duruyor. ✓✓ stili ve kalınlığı da tüm gömülü yazılara uygular.
- Kırmızı ♥ kalp önceki yolla (renkli baskı) çizilmeye devam eder.
- Masaüstü Chrome'da (headless) karlı zeminde Dancing Script ve Montserrat ile denendi; 1200×800'de ≈0,3 sn. Telefonda denenmedi.

## 2.74 (09.12.2026): Gömülü yazı — "Kara gömülü" şablonu (Karanlık Oda 7.25)
- Metin › Yazı şablonları › **Kara gömülü**: "Ahmet Aşkın" (Dancing Script, kalın) yüzeye bastırılmış/oyulmuş gibi; t harfinin üstüne küçük kırmızı ♥ (ayrı katman, sürüklenir).
- Yazı çizilmez, alttaki fotoğrafın kendi pikselleri gölgelenir: ışık sol üstten (oyuğun üst kenarı gölge, alt kenarı ışık), tabanda yüzeye göre gölge rengi, kenarlar dokuyla hafif bozulur, oyuğa yer yer tane serpilir.
- Gömülü yazı seçiliyken Metin sekmesinin başında: **Yüzey** Kar · Duvar · Kum · Ahşap · **Opaklık** · **Derinlik** · **Eğim** (kalp yazıyla birlikte döner) · **El yazısı / Düz** (Montserrat) · **♥ Kalp** aç/kapat · ✓✓ tüm gömülü yazılara uygula · ✓ uygula.
- Renkli gömülü katman (kalp) oyuğu kendi rengiyle doldurur; doku ve gölge üstünde görünür.
- Masaüstü Chrome'da 412 px'de karlı fotoğrafla denendi (önizleme ve tam boy dışa aktarım). Telefonda denenmedi.

## 2.73 (07.12.2026): Yeni filtre "Çay · bal kırmızısı" (Karanlık Oda 7.24)
- Filtreler › Senin fotoğraflarından, Kar · turuncu'nun hemen yanında. Çay rengini turuncu ile kırmızı arasına (18°) toplar; koyu çayı açar (çok siyah değil), parlak yerleri hafif bastırır (çok açık değil), aşırı doygun rengi yumuşatır, soluk sıcak tonları zenginleştirir. Yeşil/mavi tonlara dokunmaz.
- Beyazlar Kar · turuncu ile aynı işlenir: kar fotoğraflarına da uygulanır, kar ve çay fotoğrafları birlikte paylaşıldığında aynı aileden görünür.
- Kendi ayarları (seçiliyken şeridin altında): Yoğunluk · Beyaz (kar) · Bal kırmızısı · Siyahlar (varsayılan 20) · Ayrıntı (varsayılan 30). Önizleme, kayıt ve hazır ayar Kar · turuncu ile aynı yoldan.
- Örnek renkler: koyu çay (40,12,8) → (66,25,13); orta çay (90,25,10) → (99,34,13); turuncu (230,120,30) → (223,102,32).
- Masaüstü Chrome'da 412 px'de karlı fotoğrafla denendi; çay fotoğrafıyla denenmedi (örnek yok). Telefonda denenmedi.

## 2.72 (07.12.2026): Kar · turuncu önizlemesi · kendi ayarları (Karanlık Oda 7.23)
- **"Fotoğrafa uyguluyor ama önizlemede siyah":** filtre küçük resmi, renk dönüşümünü artık grafik kartı yerine işlemcide aynı formülle uygular (telefonda grafik kartındaki tablo küçük resimde siyah çıkıyordu). Filtreler sekme kutuları, küçük resim çizildikçe tazelenir; henüz çizilmemiş (siyah) resmi kopyalamaz.
- **Siyahlar daha derin, hafif ayrıntı (varsayılan):** Siyahlar −20, Kontrast +6, Netlik +16, Yapı +14, Keskinlik +12 (Yoğunluk ile birlikte ölçeklenir). Aynı fotoğrafta koyu bölgelerin ortalaması 24,8 → 18,9.
- **Kendi ayarların:** Kar · turuncu seçiliyken şeridin hemen altında kart: Yoğunluk · Beyaz (kar) %0–200 · Turuncu %0–200 · Siyahlar 0–100 · Ayrıntı 0–100. Ayarlar düzenlemeyle ve "Mevcut düzenlemeyi kaydet" ile hazır ayara saklanır. Siyahlar 0 + Ayrıntı 0 = sohbetteki düzenlemenin birebiri (fark 0,89/255).
- Masaüstü Chrome'da 412 px'de denendi. Telefonda denenmedi.

## 2.71 (07.12.2026): Kar · turuncu telefonda siyah görünmez (Karanlık Oda 7.22)
- **"Kar · turuncu simsiyah görünüyor":** filtrenin renk tablosu 65³ boyuttaydı; telefonda bu tablo yüklenemeyince grafik kartı boş tabloyu siyah okuyor (olası neden; masaüstünde sorun çıkmıyordu). Tablo, telefonda çalıştığı bilinen Sarı Sonbahar ile aynı boya (33³) indirildi; sonuç farkı yine gözle ayırt edilmez (0,89/255).
- Güvenlik: tablo yine yüklenemezse fotoğraf siyaha dönmez, değişmeden kalır ve "bu cihazda yüklenemedi" uyarısı çıkar.
- Masaüstü Chrome'da denendi. Telefonda denenmedi.

## 2.70 (07.12.2026): "Kar · turuncu" filtresi · Filtreler'de görsel sekmeler (Karanlık Oda 7.21)
- **Kar · turuncu** (Filtreler › Senin fotoğraflarından, ilk sırada): sohbette karlı Trabzon hurması fotoğrafına yapılan düzenlemenin birebir aynısı. Turuncu tonlarda doygunluk ×1,45 ve parlaklık ×1,10; beyazlarda gri/mavi ton giderilir, kar parlatılır (patlatmadan). Uzamsal işlem olmadığı için 65³ 3B LUT olarak sayfada üretilir; Yoğunluk ve "Nerede uygulansın" çalışır.
- Aynı fotoğrafla denendi: uygulamanın dışa aktarımı ile sohbetteki sonuç arasındaki ortalama fark 0,86/255 (gözle ayırt edilmez; farkın çoğu JPEG sıkıştırması).
- **Filtreler sayfasının üst sekmeleri** düz yazı yerine küçük resimli kutular (kategorinin ilk filtresi o fotoğrafta), altında ad; seçili kutu adaçayı çerçeveli. Resmi olmayan sekmeler (Stil kopyala, Hazır ayarlarım…) simgeli kutu.
- Üstteki **Ayarları birebir çıkar / Başka fotoğrafın stilini kopyala / Orman hüznü** düğmeleri kart görünümünde (simge kutusu, başlık, iki satır açıklama, ›).
- Önceki yazılı sekmeler silinmedi: ⚙ Ayarlar › Görünüm › Filtre sekmeleri: **Yazı (önceki)**.
- Masaüstü Chrome'da 412 px'de denendi. Telefonda denenmedi.

## 2.69 (06.12.2026): Stüdyo'nun Karanlık Oda'sı eski adrese yönlenmez (Karanlık Oda 7.20)
- **Kök neden:** eski Karanlık Oda'nın "Cloudflare'e geç" tercihi (`ko:tercih=cf`) aynı github.io kökünde paylaşılıyor; bu kopya açılışta onu görüp eski karanlik-oda adresine gidiyordu. Yönlendirme ve "Cloudflare'e geç" düğmesi artık yalnız `/karanlik-oda/` yolunda çalışır.
- APK 4.90'dan itibaren ana ekrandaki "Karanlık Oda" kartı bu editörü (studyo/foto) açar.

## 2.68 (05.12.2026): Kenarlık açıkken yazılar ve imzalar görünür (Karanlık Oda 7.19)
- **"İmza yazısı eklediğimde fotoğrafta görünmüyor, kaydedince görünüyor", kök neden:** yazılar fotoğrafın üstündeki ayrı tuvalde (#txCv) çiziliyor; kenarlık önizlemesi yalnız fotoğrafı (#gl) alıp ikisinin üstünü örtüyordu. Dışa aktarmada yazılar fotoğrafa önceden basıldığı için orada görünüyordu. Artık önizlemede de fotoğraf + yazılar birlikte kâğıda basılır; yazı taşınınca/değişince önizleme tazelenir.
- Masaüstü Chrome'da 360 px'de denendi: Polaroid kenarlıkta imza yazısı görünüyor, yazı taşınınca önizleme değişiyor. Telefonda denenmedi.

## 2.67 (05.12.2026): Kaydırınca panel yana kaymaz · Kenarlık Kırp'ın yanında (Karanlık Oda 7.18)
- **"Menüyü kaydırınca sayfa da kayıyor", kök neden:** seçenek satırının (ör. Kırp oranları) taşması başka bir kuralca ezildiği için gizlenmiyordu; satır panelden geniş kalıyor (360 px ekranda 398 px), panel de yana kayıyordu. Satırın taşması gizlendi, panel yalnız dikey kayar, kayan şeritlerin sonuna gelince hareket panele/sayfaya geçmez.
- **Kenarlık** alt çubukta Kırp'ın hemen yanına alındı (önce Katman'dan sonra, çok sağdaydı).
- Önceki 3 katmanlı menü (ana menü › bölümler › sekmeler) silinmedi: ⚙ Ayarlar › Görünüm › Düzen: **Önceki**.
- Masaüstü Chrome'da 360 px'de denendi: altı araçta panel genişliği 360/360; önceki denemeler (Kırp ✕/✓, aç/kapa, filtre ikili) geçiyor. Telefonda denenmedi.

## 2.66 (05.12.2026): Yeni kenarlık "Eğik baskı · renkli zemin" (Karanlık Oda 7.17)
- Gönderilen örnek görseldeki çerçeve (önce/sonra bölmesi olmadan): kırık beyaz kenar, baskı -1,8° eğik, mercan rengi düz zemin, aşağı düşen yumuşak gölge. Kenarlık › Hazır kenarlıklar'da; zemin rengi, kalınlık, gölge diğer kenarlıklar gibi ayarlanır. Önizleme ve dışa aktarma aynı çiziciyle (kenarSahne). Gölge dönüşümden bağımsız hep aşağı düşer.
- Masaüstü Chrome'da çizildi (1200×900 → 1502×1202) ve panelde görüldü. Telefonda denenmedi.

## 2.65 (05.12.2026): Metin sekmelerinde seçili işaret düzeldi (Karanlık Oda 7.16)
- **"İmza'ya dokununca Yazı seçili görünüyor", kök neden:** ＋ Yazı sekme satırının içine konuyordu; satır seçili sekmeyi sıra numarasıyla işaretlediği için işaret bir kayıyordu (İmza → ＋ Yazı, İmza yazısı → İmza, Yazı şablonları → İmza yazısı). İçerik doğru açılıyor, yalnız işaret yanlıştı. Artık ＋ Yazı satırın dışında, solunda ayrı düğme; seçili sekme rengini taşımaz, ince çizgiyle ayrılır.
- Masaüstü Chrome'da 360 px'de denendi: İmza, İmza yazısı, Yazı şablonları sırayla seçildi, işaret her seferinde doğru sekmede. Telefonda denenmedi.

## 2.64 (05.12.2026): Alt çubukta simgeler geri · Metin'de görünüm seçeneği (Karanlık Oda 7.15)
- **Alt çubukta yalnız yazı vardı, kök neden:** çubuk, sekmeler (simgelerin alındığı yer) kurulmadan oluşturulunca simgesiz kalıyordu; 7.14'te çubuk bir kez kurulduğu için hiç düzelmiyordu. Artık simge sonradan gelirse eklenir.
- **Çubuk stili önceki ana menü gibi:** 24 px simge, altında 11 px yazı, seçili adaçayı, nokta simgenin sağ üstünde.
- **Metin › imzalar ve hazır yazılar:** başlıktaki görünüm düğmesiyle Şerit → Yan yana ikili → Alt alta; seçim saklanır (Filtreler'deki düğmenin aynısı).
- Masaüstü Chrome'da 360 px'de denendi (simgeler silinip yeniden çizildi: 21/21 geri geldi; üç görünüm). Telefonda denenmedi.

## 2.63 (05.12.2026): Düğmeler anında tepki verir · panel kendiliğinden kapanmaz · Kırp'ta fotoğraf tepede · filtreler büyük ikili (Karanlık Oda 7.14)
- **Geç tepki / yanlış düğme, kök neden:** Pro araç çubuğu her panel yenilenişinde baştan kuruluyordu; dokunurken düğme silinince tıklama kayboluyor ya da yeni kurulan başka düğmeye düşüyordu. Artık çubuk bir kez kurulur, sonra yalnız seçili/nokta/görünürlük güncellenir. Ayrıca panelin otomatik yukarı gelmesi animasyonsuz yapılır; düğmeler dokunurken yer değiştirmez.
- **Menüler aşağıda (kapalı) başlıyordu, kök neden:** açılışta ve araç geçişinde program içi tıklama, açık sekmeye denk gelince paneli kapatıyordu. Artık paneli yalnız sen kapatırsın (açık araca kendin dokununca ya da aşağı sürükleyince); program içi tıklama yalnız açar.
- **Kırp'ta fotoğraf tepede sabit:** ortalanmıyor; köşe tutamaçları için üstte 28 px pay.
- **Filtreler › büyük iki sütun:** başlıkta görünüm düğmesi (Şerit ↔ Büyük ikili); seçim saklanır.
- Masaüstü Chrome'da 360 px'de denendi: açılışta panel açık; araç geçişlerinde aynı düğme nesnesi kalıyor; açık araca gerçek dokunuş kapatıp açıyor; Kırp'ta fotoğraf üstte; büyük ikili iki sütun. Telefonda denenmedi.

## 2.62 (05.12.2026): Pro düzende bozulmalar giderildi (Karanlık Oda 7.13)
- **Kök neden:** önceki düzende seçilen kayıtlı görünüm (Liste / Izgara / Kart, düğme düzeni) Pro'ya sızıyordu. Telefonda Liste kayıtlı olduğu için imza karoları alt alta ve adları dışarıda, Detay'daki hazır ayarlar ortalı uzun bir sütun, filtre şeritleri bozuk görünüyordu. Pro kuralları artık kayıtlı görünümden bağımsız (daha güçlü seçici + yön açıkça satır). Kayıtlı görünüm silinmedi; Önceki düzene dönünce aynen geçerli.
- Masaüstü Chrome'da 360 px'de Liste, Kart, Izgara, Şerit görünümleri zorlanarak denendi: imza karoları, filtre şeridi, oranlar ve Detay hazır ayarları her birinde tek sıra. Telefonda denenmedi.

## 2.61 (05.12.2026): Pro düzen tamamlandı · "＋ Yazı" geri geldi (Karanlık Oda 7.12)
- **Kendi yazını ekleme (＋ Yazı):** 7.11'de Pro araç çubuğuna konmamıştı (önceki düzende Metin bölümündeki "Yazı" hapıydı). Artık Metin panelinde sekme satırının en başında adaçayı **＋ Yazı**: yeni yazı açar, yazı alanı odaklanır (klavye); ardından Metin · Stil · Efekt · Konum · Mockup · Kaynaştır sekmeleri. Yazı seçiliyken başlıktaki "Yeni yazı / imza" ile yenisine geçilir.
- **İçerikteki çerçeveli/hap düğmeler** (Otomatik düzelt, Kırpmayı düzenle…): düğme görünümü yok; birincil adaçayı yazı, diğerleri soluk yazı, silme kırmızı.
- **Büyük kart düğmeler** (Efektler › Bulanıklaştır, Filtreler › Ayarları birebir çıkar…): sade satır. Ayar grubu kartları çerçevesiz.
- **Filtreler:** Lightroom ön ayar şeridi: 72 px kare görsel, altında ince ad, tek sıra kayar; seçili olan adaçayı çerçeve. Pro'da görünüm düğmesi gizli (tek görünüm).
- **İmza ve yazı şablonları:** tek sıra kayan küçük karolar, çerçevesiz.
- Masaüstü Chrome'da 360 px'de denendi (Filtreler, Efektler, Otomatik, Metin, ＋ Yazı → yeni yazı + klavye). Telefonda denenmedi.

## 2.60 (05.12.2026): Pro düzen (Lightroom) — iki katman, tek tasarım kuralı (Karanlık Oda 7.11)
Onaylanan taslak (05.12.2026, 3 ekran) uygulandı. Yalnız görünüm değişti; işlevler aynı. Önceki düzen: ⚙ Ayarlar › Görünüm › Düzen: **Önceki**.
- **En fazla iki katman:** altta tek sıra kayan araç çubuğu (simge + ince yazı), araca dokununca üstünde paneli. Bölümler, bölüm hapları ve alt bantlar (sekmeler, kaydırıcı sırası) Pro'da yok.
- **Araç sırası (onaylı):** Otomatik · Filtreler · Kırp · Işık · Renk · Efektler · Detay · Bulanıklaştır · Rötuş · Metin · Katman; ardından hiçbir araç kaybolmasın diye HSL · Eğriler · HDR · Kenarlık · Selfi · Fırça · Kes · Geçmiş · Kabataş Haber; en sonda Kaydet. Kitaplığa kaydet: üst çubuk ⋯ menüsünde.
- **Panel:** kaydırıcılar Lightroom gibi alt alta (seçim satırı ve sayfalama yok, panel kayar). Başlıkta yalnız ad ve küçük simgeler; ✓ yok (değişiklik anında uygulanır). Açık araca tekrar dokununca panel kapanır, yine dokununca açılır.
- **Alt sekmeler** (ör. Kırp: Oran · Hazır ölçüler · Özel piksel ölçüsü; Metin: İmza · İmza yazısı · Yazı şablonları) panelin içinde, başlığın altında düz yazı.
- **Seçenekler hap değil:** tek sıra küçük ince yazı; oranlarda küçük şekil (Serbest kesik çizgi, 1:1 kare, 16:9 yatay…).
- **Kırp kendi ekranında:** araç çubuğu yerine ✕ · Kırp · ✓. ✕ kırpmaya girmeden önceki hâline döner; ✓ kırpmayı uygular; ikisi de önceki araca döner. Sıfırla başlıkta.
- Masaüstü Chrome'da 360 px'de denendi: araç çubuğu, aç/kapa, Işık listesi, Kırp ✕ (geri döndü) ve ✓ (900×900 uygulandı), Metin sekmeleri, Pro ↔ Önceki geçişi. Telefonda denenmedi.

## 2.59 (05.12.2026): Panel fotoğrafın bittiği yerden başlar · başlık düğmeleri üst satırda · Efektler sırası altta (Karanlık Oda 7.10)
- **Panel fotoğrafın bittiği yerden başlar:** fotoğraf genişliğe sığdığında altında boş şerit kalıyordu; panel artık kendiliğinden yukarı gelir, tutma satırı zoom şeridinin hemen altında durur (kırpmada tutamaç payı kadar boşluk kalır). Boşluk ölçülmez, fotoğrafın en-boy oranından hesaplanır; panel geçişi bitmeden hesaplanmaz (döngü yok). Sürüklediğin yükseklik taban kalır: fotoğraf sığmazsa panel o yüksekliğe kadar geri iner. Panel üstte modunda ve klavye açıkken çalışmaz.
- **Tutma satırına dokunmak paneli kapatmaz.** Panel kapalıyken dokununca açılır. Sürükleme aynen çalışır.
- **Başlık satırına çoklu düğme:** yalnız düğmelerden oluşan satırlar (en çok 3 düğme; ör. Kırp: Sıfırla + Kırpmayı uygula) de içerikten başlık satırına çıktı; bir satır kazanıldı. Dar başlıkta "Kırpmayı uygula" → "Uygula" (tam adı ipucunda). Birincil düğme adaçayı, diğerleri soluk; başlık "K…" diye kesilmez. Seçim/giriş kutusu olan satırlar içerikte kalır.
- **Kaydırıcı sırası altta:** Efektler (Solukluk · Vinyet · Grain), Işık (Pozlama · Parlaklık · …) gibi bölümlerde içerik başındaki seçim satırı alt menü bandına, ana menünün üstüne taşındı; panel yukarı çekilmeden görünür. Katmanlı/Düz menü biçimine uyar.
- Masaüstü Chrome'da 360 px'de denendi (Işık, Efektler, Kırp; Uygula çalışıyor; dokun = aç, kapatmıyor; önceki menü/üst çubuk denemeleri geçiyor). Telefonda denenmedi.

## 2.58 (05.12.2026): Üst çubuk düğmesiz, küçük ince simgeler (Karanlık Oda 7.09)
- 7.08'deki kapsül (zemin + çerçeve) ve hap şeklindeki "Dışa Aktar" kaldırıldı: üst çubukta düğme görünümü yok. Simgeler küçük (19 px) ve ince; **Dışa Aktar** düz adaçayı yazı. Diziliş aynı: ‹ · ↶ ↷ ↻ · 👁 ⧉ ⋯ · Dışa Aktar. Dokununca hafif adaçayı iz.
- Önceki çubuk: ⚙ Ayarlar › Görünüm › Üst çubuk: **Önceki**.
- Masaüstü Chrome'da 360 px'de denendi; telefonda denenmedi.

## 2.57 (05.12.2026): Katmanlı alt menü · gruplu üst çubuk · kayan bantlar artık geri sıçramıyor (Karanlık Oda 7.08)
- **Üst çubuk (Gruplu, yeni, varsayılan):** solda ‹; ortada ↶ geri al · ↷ ileri al · ↻ orijinal tek ince kapsülde; sağda 👁 önizle · ⧉ karşılaştır · ⋯ · **Dışa Aktar**. "Basit" yazılı hap çubuktan kalktı, **⋯ › Basit mod**'a taşındı. Pasif düğmeler kapsülü bozmadan soluk görünür. Sistem çubuğu (telefonun saat/pil satırı) üst çubukla aynı renge boyanır, arada ayrı bant kalmaz. Önceki çubuk: ⚙ Ayarlar › Görünüm › Üst çubuk: **Önceki**.
- **Yükleme notu:** 11:46'da elle yüklenen dosya `foto/index (7).html` adıyla gitmişti (telefon indirirken ada "(7)" ekledi); uygulama `foto/index.html` dosyasını açtığı için değişiklik görünmüyordu. O dosya silindi.
- **Kaydırınca bant "mıknatıs gibi" geri dönüyordu, kök neden:** panel her yenilendiğinde (kaydırıcı, seçim, yazı değişikliği) bantlar yeniden kuruluyor ve seçili öğe zorla ortaya / görünür alana çekiliyordu (`hapOrtala`, alt çubuk `ciz`). Artık ortalama yalnız seçim **değişince** yapılır. Yeniden kurulurken kaydırma konumu korunur. Üç bantta da geçerli (sekmeler, bölümler, ana çubuk).
- **Katmanlı menü (yeni, varsayılan):** üstte küçük çipler (sekmeler), ortada hap sekmeler (bölümler; seçili olan dolu adaçayı), altta simgeli ana çubuk. Bantlar arasında ince ayraç. Noktalar tek renk (adaçayı).
- **Tekrar eden adlar:** üst banttaki bir sekme orta banttaki bir adla aynıysa farklı gösterilir: "Yazı" → "İçerik", "Mockup" → "Yüzey". Yalnız görünen ad değişir; kod içindeki adlar aynı.
- **Önceki görünüm duruyor:** ⚙ Ayarlar › Görünüm › Menü (Pastel): **Katmanlı (yeni)** / **Düz (önceki)**.
- Masaüstü Chrome'da 360 px'de denendi: ana çubuk başa kaydırılıp panel iki kez yenilendi, eski sürümde 0 → 103 geri sıçradı, yeni sürümde 0'da kaldı; seçim değişince seçili öğe yine görünür alana geliyor; Katmanlı ↔ Düz geçişi ve ad ayıklama doğru. Telefonda denenmedi.

## 2.56 (05.12.2026): Yeni sürüm kendiliğinden açılır (Karanlık Oda 7.07)
- **Kök neden ("yeni sürüm uygulanmadı"):** APK'nın Fotoğraf kartı editörü doğrudan açıyor (`?yerel=1&studyo=1`). Sayfa sürüm farkını görünce "düzenleme açık" sanıyor, kendini yenilemek yerine yalnız "Yeni sürüm hazır · Yenile" uyarısı gösteriyordu. Artık fotoğraf yüklenmemişse de kendiliğinden yenilenir. Fotoğraf açıkken uyarı eskisi gibi (yarım iş kaybolmaz).
- **Not:** APK ana ekranındaki **"Karanlık Oda"** geniş kartı ayrı `karanlik-oda` reposunu açar (6.70, 27.11.2026). Stüdyo'daki fotoğraf editörünün (7.x) değişiklikleri orada yoktur. Güncel editör: **Fotoğraf** kartı.

## 2.55 (05.12.2026): Seçili menü yalnız renkle (Karanlık Oda 7.06)
- 2.54'teki konum noktaları kaldırıldı. Seçili menü üç seviyede de (sekmeler, bölümler, ana çubuk) yalnız adaçayı rengiyle gösterilir. Nokta ve alt çizgi yok; satır yüksekliği kaplanmaz; bantlar daha ince.
- Masaüstü Chrome'da 360 px'de denendi; telefonda denenmedi.

## 2.54 (05.12.2026): Sade menü bantları ve konum noktası · kaydırma ve dokunma gecikmesi (kök neden) · fotoğraf tepede sabit · yazıyı ekrandan sil (Karanlık Oda 7.05)
- **Kaydırma geç tepki veriyordu, kök neden:** kaydırıcı kolaylığı kodu belgenin tamamına pasif olmayan `touchmove` dinleyicisi koyuyordu. Tarayıcı her parmak hareketinde kaydırmadan önce JavaScript'i bekliyordu; fotoğraf çizilirken kaydırma takılıyordu. Artık dinleyici pasif. Kaydırıcı tutulunca panel kaydırması geçici kilitlenir, bırakınca açılır. Düğmelerde `touch-action: manipulation` ile çift dokunuş beklemesi yok; dokunuşa anında görsel tepki var.
- **Menüler (Pastel):** üç seviye sade ve hiyerarşik. Üst bant (sekmeler) en küçük ve ince; orta bant bölümler; altta ana çubuk. Düğme görünümü yok (çerçeve, zemin yok). Seçili öğe renkle ve altındaki ince noktayla gösterilir; her seviyede nerede olduğun belli. Sığan bant ortalanır; sığmayan kayar, kenarları silikleşir; seçili öğe ortaya kayar.
- **Başlık satırı:** Sıfırla, Yeni yazı / imza düğme görünümünde değil; küçük ince yazı.
- **"Alt menülerin bir kısmı görünmüyor", kök neden:** Kırp gibi çok düğmeli başlık satırı dar başlık yuvasına sığmıyor, düğmeler kesiliyordu. Artık yalnız tek düğme başlığa taşınır; çok düğmeli satır içerikte tam genişlikte kalır.
- **Fotoğraf en tepede sabit:** panel aşağı sürüklenince fotoğraf aşağı kaymaz. Zoom şeridi fotoğrafın hemen altında.
- **Görünüm düğmesi** yalnız değiştireceği bir şey (küçük resimler, düğme sıraları) olan sayfalarda görünür.
- **Tek satır etiketler:** "Kare olarak kilitle (genişlik = yükseklik)" → "Kare kilitle (1:1)"; "Kademeli alan derinliği…" → "Kademeli derinlik"; "Etkinin uygulanmadığı yeri…" → "Etkisiz yeri kırmızı göster"; "Seçim sınırını karınca çizgisiyle göster" → "Seçim sınırını göster"; "İçini bulanıklaştır (dışı net kalsın)" → "İçini bulanıklaştır". Tam metin basılı tutunca ipucunda.
- **Ekrandaki yazıyı sil:** seçili yazının sol üstünde kırmızı ✕ tutamacı (döndürme tutamacıyla aynı yükseklikte).
- Masaüstü Chrome'da 360 px ve 277 px'de denendi: kaydırıcıyı parmakla sürükleme (0 → 27; panel kilitlenip açıldı), ✕ ile silme (1 → 0), tutamaçlar ve iki parmak, Yazı düğmesi ve yazıya dokun = düzenle, tek görünüm düğmesi, panel sürükleme, Klasik ↔ Pastel. Telefonda denenmedi.

## 2.53 (05.12.2026): Bütün menüler altta · tek satır başlık · zoom şeridi fotoğrafın altında · Yazı düğmesi (Karanlık Oda 7.04)
Bu bölümdeki değişiklikler Pastel görünümde geçerli; Klasik görünüm aynen duruyor (⚙ Ayarlar › Görünüm).
- **Panel geri itiyordu, kök neden:** 7.02'de eklenen "panel en çok ekranın yarısı" sınırı. Panel yukarı sürüklenince geri itiliyordu. Sınır kaldırıldı; panel %72'ye kadar serbest sürüklenir.
- **Bütün menüler altta (alt menü sistemi):** ana çubuk → üstünde bölüm hapları (2. seviye) → üstünde sekmeler (3. seviye). Bantlar düğmesiz, küçük ve okunur yazılı; sağa-sola kayar. Seçili bölüm altı çizili, seçili sekme hafif adaçayı zeminli. Tek araçlı bölümde hap bandı görünmez.
- **İki satır kazanıldı:**
  - Panelin tutma çubuğu artık başlık satırı: ⌃ · başlık · Sıfırla · ⓘ · görünüm · ✓.
  - İçeriğin başında tek başına satır kaplayan "Sıfırla" (ve Yazı'daki "Yeni yazı / imza", Kırp düğmeleri) küçülerek bu satıra taşındı.
  - Tutma çubuğundaki düğmeye dokunmak paneli açıp kapatmaz.
- **Tek görünüm düğmesi:** Görünüm (Izgara/Kart/Liste/Şerit) ve Düğme düzeni (şerit/liste/ikili) ayrı iki düğmeydi. Artık tek düğme sırayla dolaşır: Kart · ikili düğme → Izgara · yan yana → Liste · alt alta → Şerit.
- **Zoom:** fotoğrafın altında ayrı, 26 px'lik ince şerit (solda tam ekran, sağda − 1× + Sığdır). Fotoğraf şeridin üstüne yerleşir; şerit fotoğrafı hiç örtmez. İki parmak, çift dokunuş ve tek dokunuşla tam ekran aynen çalışır.
- **Metin › Yazı (en başta):** sıfırdan yazı penceresi. Seçili düz yazı varsa onu, yoksa yeni yazı açar; Metin sekmesi açılır, yazı alanı odaklanır (klavye). Boyut, renk, eğim vb. Stil · Efekt · Konum sekmelerinde. Hap vurgusu doğru: düz yazıda "Yazı", Mockup sekmesinde "Mockup", imza ve şablonlarda "Yazı · İmza".
- **Fotoğraftaki yazıya dokun = düzenle:** herhangi bir bölümdeyken yazıya dokununca Metin açılır ve yazı seçilir. Seçili yazıya tekrar dokunup bırakınca yazı alanı odaklanır (klavye). Sürükleme taşır.
- **Kök neden (küçük yazıda düzenleme açılmıyordu):** köşe tutamaçlarının dokunma alanı küçük yazının ortasını kapsıyordu; ortaya dokunuş "boyut değiştir" sayılıyordu. Köşe artık yalnız dokunuş köşeye ortadan yakınsa seçilir.
- Masaüstü Chrome'da 360 px ve 277 px'de denendi: Yazı düğmesi, başka bölümden yazıya dokunma, ikinci dokunuşta klavye, tek görünüm düğmesinin 4 durumu, paneli %72'ye sürükleme, başlıktaki ⓘ'ye dokununca panelin açık kalması, tutamaçlar ve iki parmak, tek dokunuşla tam ekran, Klasik ↔ Pastel. Telefonda denenmedi.

## 2.52 (04.12.2026): Yazı ayarları bölümlere ayrıldı · ekranda yazı tutamaçları, iki parmakla büyüt/döndür (Karanlık Oda 7.03)
- **Kök neden ("ayarları nerede bulacağıma şaşırıyorum"):** Yazı panelinin her sekmesinde ayarlar başlıksız tek liste halinde alt alta diziliyordu (ör. Efekt: gölgenin 5 ayarı, kontur, arka plan kutusunun 4 ayarı peş peşe). Artık sekmelerin içi akordiyon bölümler: dokun = aç/kapa, ad değiştirme yok, açık bölümler hatırlanır, ilk açılışta her sekmenin ilk bölümü açık.
  - **Metin:** Yazı · Hizalama ve harf
  - **Stil:** Hazır stiller · Boyut ve aralık · Renk
  - **Efekt:** Gölge · Kontur · Arka plan kutusu
  - **Konum:** Döndür ve eğ · Nesnenin arkası
  - Mockup ve Kaynaştır tek konulu; olduğu gibi. Eski tek liste yazı düzeni seçenek olarak duruyor.
- **Ekrandaki yazı:** seçili yazının çevresinde kesikli çerçeve; dört köşede tutamaç (sürükle = büyüt/küçült), üstte ↻ tutamacı (sürükle = döndür; 0°, 90°, 180° yakınında oturur). Yazının içinden sürükleme taşımaya devam eder. Serbest mockup tutamaçları aynen.
- **İki parmak:** Metin bölümünde bir yazı seçiliyken iki parmak yazıyı büyütür ve döndürür; fotoğraf yakınlaşmaz. Yazı seçili değilken iki parmak eskisi gibi fotoğrafı yakınlaştırır.
- Paneldeki "paneli üste al" düğmesinin bölüm haplarıyla 7 px üst üste binmesi giderildi.
- Masaüstü Chrome'da 360 px'de denendi: köşe ile boyut 0,08 → 0,14; ↻ ile 90°; iki parmak dokunuşuyla büyütme ve 16° döndürme, fotoğraf yakınlığı değişmedi. Pastel ve Klasik görünümde akordiyonlar denendi. Telefonda denenmedi.

## 2.51 (04.12.2026): Pastel görünüm, tüm bölümlerde tek tip menü düzeni (Karanlık Oda 7.02)
Ahmet'in örnek kodu ve ekran görüntüleri referans alındı.
- **Tek tip düzen (bütün bölümler):** bölüm hapları (yalnız birden çok araç varsa, panelin içinde, ince) → başlık ve ✓ → yazılı, altı çizili alt sekmeler → içerik → alt çubuk.
- **Kaldırılan tekrarlar:** tek araçlı bölümlerde (Filtreler, Efektler, Bulanıklaştır) başlığı tekrarlayan büyük sarı çubuk yok. Fotoğrafı örten beş ayrı zoom kutusu sol altta tek yüzen hapta.
- **Renkler:** koyu arduvaz zemin, adaçayı (#9EC5B8) vurgu, kum (#D8C39E), kırık beyaz. Ayar grupları kenarlıklı, yuvarlak kartlarda.
- **Filtreler:** Kart görünümü referanstaki gibi: iki sütun, üstte görsel, altta kum rengi etiket. Yeni görünümün ilk açılışında varsayılan; ⊞ ile Izgara, Liste ve Şerit duruyor.
- **Fotoğraf küçülmüyor:** panel en çok ekranın yarısı. Kayıtlı sürükleme oranı Klasik görünüm için korunur.
- **Kök neden ("Dışa Aktar" taşıyordu):** 3.0 menü kuralı üst çubuk simgelerine `min-width:34px !important` veriyordu; büyük yazı boyutunda simgeler küçülemiyor, Dışa Aktar ekrandan taşıyordu. Artık simgeler 26 px'e kadar küçülür (her iki görünümde). Panel başlığı sığmazsa "…" ile kısalır, simgelerle çakışmaz.
- **Eski görünüm:** ⚙ Ayarlar › Görünüm › Klasik. Hiçbir işlev silinmedi.
- Masaüstü Chrome'da 360 px ve büyük yazı için zorlanmış 277 px genişlikte Filtreler, Otomatik, Renk, Rötuş ve Yazı bölümlerinde düğme çakışması ölçüldü (yok). Klasik ↔ Pastel geçişi ve Kenarlık önizlemesi denendi. Telefonda denenmedi.

## 2.50 (04.12.2026): Kalkık kâğıt kenarlığı gerçekten kalkık · önizleme = kayıt (Karanlık Oda 7.01)
- **Kök neden ("Kalkık kâğıt düz duruyor"):** (1) önizleme CSS gölgesiyle yaklaşıktı ve kalkık köşeyi hiç çizmiyordu; (2) dışa aktarmada kâğıt düz kalıyor, köşelerin altına yalnız silik bir gölge konuyordu.
- Artık önizleme ve kayıt **aynı çizimle** (`kenarSahne`) yapılır. **Kalkık kâğıt** (referans 3: beyaz kenar, gri radyal zemin): kâğıt alt köşelerden gerçekten bükülür, köşeler yukarı kalkar, fotoğraf da kâğıtla birlikte eğilir. Kalkan köşelerin altına zemine düşen kavisli gölge, köşelerde hafif ışık var. **Polaroid** ve **İnce** de ekranda kayıttaki gibi görünür.
- Kenarlık açıkken fotoğraf, kâğıt ve zemin boşluğu sahneye sığacak kadar küçülür. Dokunma ve çizim eşlemesi değişmez.
- Masaüstü Chrome'da telefon genişliğinde (360 px) üç kenarlık için önizleme ve dışa aktarma karşılaştırıldı; telefonda denenmedi.

## 2.49 (04.12.2026): Mockup görünür — kendi düğmesi (Karanlık Oda 7.00)
- Alt çubuk **Metin** › üstteki sıra: **Yazı · İmza · Mockup · Katman**. Mockup'a dokun = seçili yazı (yoksa son yazı; hiç yazı yoksa "Yazı" eklenir) seçilir, Yazı paneli doğrudan **Mockup** sekmesinde açılır.
- Mockup biçimleri (Düz · Serbest · Duvar / tabela / kutu · Şişe / bardak · Yuvarlak / oval · Kumaş) yana kaymaz, hepsi alt alta satırlarda görünür.

## 2.48 (04.12.2026): düğmeler üst üste binmiyor (Karanlık Oda 6.99)
- **Kök neden:** 2.47'de alt çubuk düğmelerine ve tam satıra inen Yazı sekmelerine sabit en küçük genişlik verilmişti; telefonda yazı boyutu büyükken uzun etiketler ("Bulanıklaştır", "Kaynaştır") düğmeden taşıp yandakinin üstüne biniyordu. Düğmeler artık yazısı kadar genişler, sığmayan sıra yana kayar. 340 px + büyük yazıyla taşma/örtüşme ölçümü: yok.
- Kenarlık yeri: alt çubuk **Düzenle** › üstteki hap sırasında **Kenarlık** (Otomatik · Kırp · Kenarlık · Işık…).

## 2.47 (03.12.2026): Filtreler · Efektler · Bulanıklaştır ana menüde · Yazı sekmeleri görünür · Düğme düzeni · Yazı geliştirmeleri · Fotoğraf kenarlığı (Karanlık Oda 6.98)
- **Ana menü (alt çubuk):** Düzenle · **Filtreler** · Renk · **Efektler** · **Bulanıklaştır** · Rötuş · Metin · Kaydet. Çubuk yana kayar; seçili bölüm ortaya gelir, kenarlarda solma devamı gösterir. Filtreler Renk'ten, Efektler Rötuş'tan çıktı.
- **Bulanıklaştır** kendi bölümü: akıllı (maskeli) bulanıklaştırma + klasik odak bulanıklığı. Aynı ayar daha önce hem Efektler'de hem Filtreler'de vardı (çakışma); oralarda artık "Bulanıklaştır ›" kısayolu var. Ayarlar ve kayıtlı düzenlemeler aynı.
- **Mockup / Kaynaştır — kök neden:** Yazı panelinin bölüm sekmeleri başlık satırına sığmıyordu; "Yüzey" sekmesi ⓘ ⊞ ✓ düğmelerinin altında, görünmeyen kaydırma alanında kalıyordu, Mockup ve Kaynaştır da onun içinde iç içe seçimdi. Artık **Mockup** ve **Kaynaştır** ayrı sekme; sekmeler sığmayınca kendi tam genişlik satırına iner (hiçbiri gizli kalmaz, düğmelerle üst üste binmez). Eski tek liste yazı düzeni seçenek olarak duruyor.
- **Düğme düzeni (tüm bölümler, kalıcı):** Rötuş ve diğer menülerdeki küçük düğmeler için üç görünüm: **Yan yana şerit** (önceki) · **Alt alta liste** · **İkili büyük düğme**. Panel başlığındaki düğme ile ya da ⚙ Ayarlar › Düğme düzeni'nden. İkili düzende tek kalan düğme satırı kaplar (boş hücre yok).
- **Yazı:** Stil › **Hazır stiller** (12: Klasik, Konturlu, Sarı kutu, Neon, Alıntı, Etiket, Gün batımı, Yay başlık, Sinema, Kâğıt, Retro, İnce zarif — seçili yazının görünümünü değiştirir, metni/konumu değil) · **Satır aralığı** · **Degrade dolgu** (üst/alt renk, ⇅ çevir) · Hizalamaya **İki yana** · Efekt › gölgede **renk, bulanıklık, uzaklık, açı** · konturda **renk** · **Arka plan kutusu** (renk, saydamlık, köşe yuvarlaklığı, iç boşluk; eski "Bant zemin" aynı görünümle buna geçer) · Konum › **Eğri yazı (yay)** ⌒/⌣ (kutu, gölge, kontur birlikte eğilir). Eski yazılar aynen görünür.
- **Fotoğraf kenarlığı (yeni):** Düzenle › **Kenarlık**. Hazırlar: **Polaroid** (beyaz kenar, alt pay, alt-sağa ince keskin gölge, açık gri zemin) · **İnce · yumuşak gölge** · **Kalkık kâğıt** (gri radyal degrade zemin, alt köşeler kalkık gölge). Ayarlar: kenar kalınlığı, kenar rengi, gölge yönü ve yumuşaklığı, zemin rengi, radyal degrade zemin. Dışa aktarmada tuvalde birebir çizilir (önizleme CSS ile yaklaşık). **Esnek yapı:** kenarlıklar `KENAR_PRESET` veri listesinde; yeni örnek = tek kayıt eklemek.
- `kaynak/esitle.py` çalıştırılmadı; Stüdyo'nun foto ekleri (nesne kesme, LUT, ISNet) yerinde. Masaüstü Chrome'da (380 px) denendi; telefonda denenmedi.

## 2.46 (30.11.2026): yıkama filtrelerinin 2.44 görünümü geri geldi, sızmalılar ayrıca eklendi (Karanlık Oda 6.97)
- Ahmet'in isteği: önceki görünüm kalsın, yenisi ilave olsun. **Mürekkep yıkama · Kızıl vurgu · Renkli yıkama · Kâğıt sisi** yine 2.44'teki gibi (kenar kâğıda solar, ince damla/sıçrama).
- 2.45'teki mürekkep sızması aynı ayarlarla **4 yeni hazır ayar** olarak: **Mürekkep sızması · Kızıl sızma · Renkli sızma · Kâğıt sızması** (`sizma: 1`). Sıra: Kapalı, 4 yıkama, 4 sızma, Sumi-e, Renkli su, Mürekkep.
- Şeffaf kâğıt (PNG) ve kaydırıcılar hepsinde aynı. Daha önce 2.45 ile kaydedilmiş bir düzenleme (ör. "Mürekkep yıkama") artık 2.44 görünümüyle açılır; sızmalı hâl için "Mürekkep sızması" seçilmeli.
- Test (node + yerel sunucu): iki görünüm üç örnek fotoğrafta, sızmalı PNG saydamlığı; hata yok. Telefonda denenmedi.

## 2.45 (30.11.2026): Sulu boya › "Şeffaf kâğıt (PNG)" · kenarlarda mürekkep gibi sızma (Karanlık Oda 6.96)
- **Şeffaf kâğıt (PNG):** Sulu boya ayarlarında anahtar (✓ açık). Yalnız **PNG** kayıtta geçerli: resmin kendisi opak kalır, dışındaki krem kâğıt **saydam** olur; kenardaki sızan mürekkep, damla ve sıçramalar yarı saydam mürekkep olarak kalır ("renkten saydamlığa" ayrıştırma — saydam PNG kâğıt renginin üstüne konunca ekrandakiyle aynı; test farkı 0,13/255). Klasik üç hazır ayarda kenar açılması dışı saydam olur. JPG kayıtta zemin kâğıt rengi kalır (açınca PNG değilse uyarı çıkar). Önizleme kâğıtlı görünür.
- **Mürekkep gibi dağılma (yıkama hazır ayarları):** kenar artık sadece kâğıda solmuyor; görüntünün dışına **seyreltik mürekkep sızıyor** — yer yer uzun, yer yer hiç (büyük ölçekli gürültü), saçaklı keskin ıslak kenar, kenarı koyu halka, içinde karnabahar / damar izleri; sızan mürekkep görüntünün renklerini taşır (bulanık renk + mürekkep). İç kenarda biriken mürekkep 4 kat belirgin. Sıçramalar daha çok ve daha iri, büyük damlanın çevresinde küçük uydu damlacıklar; damlalar daha uzun ve koyu. "Kenar dağılması" kaydırıcısı hepsini birlikte büyütür / küçültür.
- Test (yerel sunucu + node): Venedik / Petra / Kabataş evi örnekleri, PNG saydamlığı (dış kâğıt saydam, resim opak, %66 tam opak / %10 tam saydam), JPG değişmedi; hata yok. Telefonda denenmedi.

## 2.44 (30.11.2026): Sulu boya bölümüne "mürekkep yıkama" filtreleri (Karanlık Oda 6.95) · video 4.70 geri alındı
- Ahmet'in gösterdiği örneklere (Venedik gondolu, Petra — yapay zekâ görüntü modeliyle yeniden çizilmiş) göre **4 yeni hazır ayar**, bölümün başında: **Mürekkep yıkama** (renk vurgusu %60, mürekkep %80, kenar %60), **Kızıl vurgu** (%110 / %70 / %50), **Renkli yıkama** (turuncu-sarı da kalır; %80 / %70 / %55), **Kâğıt sisi** (%35 / %55 / %90). Eski üçü (Sumi-e, Renkli su, Mürekkep) aynen, sonda.
- Yöntem (`sumieYikama`, `kaynak/foto-sumie.js`): 2× çift yönlü süzgeç + daha hafif kenar koruyan süzgeç (detay kalsın); ton → mürekkep yoğunluğu (parlaklar krem pirinç kâğıdına #EFE7DA açılır, koyular derin mürekkep #222021); orta tonlarda boya birikmesi ve taneleşme; yalnız kızıl/toprak tonları (ton 345°–30°, doygun) renkli kalır, "Renkli yıkama"da turuncu-sarıya genişler; Canny + DoG ince mürekkep çizgisi (açık alanlarda da); kenarlar düzensiz leke kenarıyla kâğıda dağılır (ıslak kenarda biriken mürekkep, altta damlalar, kenar boyunca sıçramalar; açık gök daha kolay dağılır); kâğıt lifi dokusu.
- **Kaydırıcılar:** Yoğunluk · Renk vurgusu · Mürekkep · **Kenar dağılması** (yeni; %0 = kenarlar dağılmaz). Küçük resimler sırayla hesaplanır (panel donmaz).
- Örneklerdeki dikey yazı ve kırmızı mühür eklenmedi (ilk istekte "yazı yok" denmişti). Örnekler yapay zekâyla yeniden çizildiği için fırça darbeleri ve sadeleştirme birebir elde edilemez; filtre fotoğrafın piksellerini işler.
- **Video (yerel 4.71):** 4.70'teki "önizlemeye tek dokunuş = tam ekran" Ahmet'in isteğiyle geri alındı; dokunmak yine dur / oynat. Fotoğraftaki tek dokunuşla tam ekran (2.43) duruyor.
- Test (yerel sunucu + node): üç örnek fotoğrafta (Venedik, Petra, Kabataş evi) dört hazır ayar, önizleme katmanı, tam çözünürlük kayıt; hata yok. Telefonda denenmedi.

## 2.43 (30.11.2026): Filtreler › "Sulu boya · Sumi-e" · fotoğrafa tek dokunuş = tam ekran · üst/alt sistem çubuğu temayla aynı (Karanlık Oda 6.94)
- **Filtreler › 🖌️ Sulu boya · Sumi-e** (yeni bölüm, panelde kendi sekmesi): **Kapalı · Sumi-e · Renkli su · Mürekkep**. Sohbette Ahmet'in fotoğrafına uygulanan OpenCV betiğinin (`sumie.py`) birebir JS karşılığı: 3× çift yönlü süzgeç + kenar koruyan özyinelemeli süzgeç, soluk toprak tonları ve %12 sıcak kâğıt, boya birikmesi gürültüsü, Canny + DoG mürekkep çizgisi, kâğıt lifi dokusu, kenarda kâğıda açılma. Hazır ayarlar sohbetteki üç görselle aynı: Sumi-e (renk %68, mürekkep %75), Renkli su (%95 / %40), Mürekkep (%30 / %95).
- **İnce ayar:** Yoğunluk (orijinalle karışım), Renk (doygunluk), Mürekkep (çizgi koyuluğu); çift dokunuş / ↺ = hazır ayarın değeri. Diğer filtrelerle birlikte kullanılabilir (en son uygulanır); yazı ve imza efektin üstünde kalır. Seçili tutunca Filtreler sekmesinde nokta yanar.
- **Sonuç:** kayıt tam çözünürlükte; uzun kenar 2600 px'e kadar boya o boyutta hesaplanır (sohbetteki 1659×2212 örnekte Python çıktısıyla ortalama piksel farkı ≈ 6/255, fark yalnız rastgele kâğıt/boya dokusunun deseninden), daha büyük fotoğrafta boya 2600'de hesaplanıp büyütülür, kâğıt dokusu tam çözünürlükte eklenir. Önizleme küçük boyutta (1100 px, hafif modda 720) hesaplanır, ayar değişince ~0,2 sn sonra yenilenir. Kayıtta birkaç saniye sürebilir. Kod: `kaynak/foto-sumie.js` (kopyası `foto/index.html` içinde).
- **Tek dokunuşla tam ekran:** düzenleyicide fotoğrafa **bir kez** dokun → tam ekran (üst çubuk, panel ve alt menüler gizlenir); **tekrar dokun** → eski yerine. Çift dokunuş yakınlaştırma, basılı tutunca orijinali gösterme, kırpma ve fırça / rötuş gibi araçlar açıkken dokunma aynen çalışır (araç açıkken tek dokunuş tam ekran yapmaz). Dokunuşla açılınca tarayıcının tam ekran API'si çağrılmaz (Chrome "Tam ekrandan çıkmak için…" uyarısı çıkmaz). Tam ekranda alt menü şeridi (`#stFGrup`) artık gizli (önceden ⛶ ile açılınca da görünüyordu); "Araçlar" ile açılır.
- **Sistem çubukları:** renkli giriş sayfasında "Karanlık Oda" başlığı ayrı renkli şerit değil, kamera / durum çubuğu bölgesiyle aynı akan zemin üstünde (alt renk çizgisi duruyor). Tam ekranda üst ve alt sistem çubuğu bölgesi önizleme zemininin renginde (önceden ayrı lacivert bant). Önceki giriş görünümü seçeneği değişmedi.
- Test (yerel sunucu, telefon boyutu + kamera bölgesi taklidi): üç hazır ayar ve kaydırıcılar, önizleme katmanı, tam çözünürlük kayıt, tek / ikinci / çift dokunuş, üst-alt çubuk renkleri; hata yok. Telefonda denenmedi.

## 2.42 (29.11.2026): renkli giriş sayfası — her düğmeye ayrı renk, yavaş akan arka plan, Pembe ve Limon (Karanlık Oda 6.93)
- Yerel video 4.69 ile aynı tasarım. **Tema rengine** Tını'daki **Pembe** (#D81A60) ve **Limon** (#D4D400) eklendi.
- **⋯ › Düğme renkleri…:** Yeni fotoğraf, Video, Son çalışmalarım, Favoriler, Seç için ayrı renk (T = tema rengi). ✓ = o düğmeye, ✓✓ Hepsine = o rengi bütün düğmelere. Varsayılan: Yeni fotoğraf = Pembe, Son çalışmalarım = Limon, diğerleri tema rengi.
- **Sihirli dokunuş:** kartlarda çapraz renk geçişi ve renkli ışıma, basınca hafif küçülme; başlık iki rengin geçişiyle; başlık altında renk çizgisi; arkada düğme renklerinin 40 sn'de bir çok yavaş kayan ışıltısı (hareket azaltma açıksa durur); yapışkan şerit buzlu cam, satır kartları yarı saydam. Yalnız giriş sayfası.
- **Önceki görünüm:** ⋯ › "Giriş görünümü: renkli ✓ · önceki görünüme dön" (2.41 görünümü aynen).
- Kod: `kaynak/foto-ana.js` (2.42 RENKLİ GİRİŞ bölümü; kopyası `foto/index.html` içinde). Telefonda denenmedi.

## 2.41 (28.11.2026): sadeleştirme denemesi — tek ana ekran, tek tema
- Ahmet'in isteği (deneme): yalnız iki sürüm kalır — **fotoğraf:** bu web Karanlık Oda, Stüdyo düzeni ana ekranı, koyu tema; **video:** yerel uygulama (InShot teması, tek ana sayfa). Geçişler ve renk seçimi aynen.
- Fotoğraf: ana ekran görünümü seçimi (mavi-turuncu 2.28, 2.26, önceki, Karanlık Oda düzeni), "Önceki koyu tema (grafit)" ve ⋯ menüsündeki Gündüz/Gece teması kaldırıldı; hep koyu açılır. **Kod silinmedi** (seçimler gizli), deneme beğenilirse ayrıca temizlenecek.
- **Eski APK'lar:** studyo deposundaki eski `android` sürümü (studyo.apk) ve karanlik-oda deposundaki `android` (karanlik-oda.apk) ile `derleme-gunlugu` sürümleri bu oturumdan silinemedi (GitHub bu oturum türüne sürüm silme izni vermiyor); Ahmet elle silecek. kareden-videoya deposunda APK yok.
- Test: eski seçimler kayıtlıyken (ko düzeni, grafit, gündüz) açılış → Stüdyo düzeni, koyu, ⋯ menüsü: Hazır ayarlarım · Video taslaklarım · Ayarlar; hata yok. Telefonda denenmedi.

## 2.40 (28.11.2026): fotoğraf ana ekranına "Karanlık Oda düzeni" (videonun Karanlık Oda teması gibi)
- ⚙ Ayarlar › Ana ekran görünümü › **Karanlık Oda düzeni**: yerel video ana ekranının "Karanlık Oda teması"yla aynı yerleşim ve renkler (grafit #0F1213 / #171B1D / #21262A, yazı #E8E6E0): lamba + büyük "Karanlık Oda" başlığı ve sürüm · açılır **Ayarlar** kutusu (başlığın hemen altında) · tam genişlikte **＋ Yeni fotoğraf** kartı · altında **Video** (taslaklara) ve **Favoriler** (sayısıyla) kartları · tek kutuda **Son çalışmalarım | Favoriler** + **Seç** · büyük küçük resimli taslak kartları (☆, ⋮, 3 satır + Tamamını göster, uzun bas = seçim). Vurgu tema rengiyle (varsayılan sarı).
- Bu düzende düzenleyici ve alt bölümler de grafit renklerde. Videoya/fotoğrafa geçişler aynı (değişmedi). Diğer görünümler (Stüdyo düzeni varsayılan, mavi-turuncu, 2.26, önceki) aynen.
- Test: Karanlık Oda düzeni seçildi → sıra başlık · Ayarlar · kartlar · Fotoğraf bölümü; Favoriler kartı 1 favori gösterdi ve listeyi süzdü; Stüdyo düzenine dönüş temiz; yatay taşma yok; hata yok. Telefonda denenmedi.

## 2.39 (28.11.2026): Yeni fotoğraf kartı, Son çalışmalarım ve Seç tema rengiyle birlikte
- Video ana ekranı gibi: **＋ Yeni fotoğraf** kartı, seçili **Son çalışmalarım** hapı ve **Seç** düğmesi seçilen tema rengini alır (varsayılan sarı).
- Kök neden (Seç düğmesi tema rengini almıyordu): 2.29'dan kalan `.fk-sb button` (sabit altın sarısı) ve gündüz temasındaki sabit renk kuralı daha güçlü seçiciyle tema rengini eziyordu; ikisi tema rengine bağlandı.
- Haplar biraz daraltıldı (12 px iç boşluk, 13,5 px yazı): "★ Favoriler" artık kesilmez.
- Test (412×915, 2,6× yoğunluk, gündüz): varsayılan sarı → kart, hap ve Seç sarı; Yeşil seçilince üçü yeşil; hap satırında taşma yok; hata yok. Telefonda denenmedi.

## 2.38 (28.11.2026): tema rengi tüm menülere · uzun basınca seçim
- **Kök neden (mavi seçince menüler sarı kalıyordu):** tema rengi yalnız ana ekrandaki küçük vurgulara gidiyordu; düzenleyicinin alt menüsü (bölümler, haplar, seçili düğmeler) sabit `--st-or` rengini kullanıyordu, "Son çalışmalarım" da sabit sarıydı. Şimdi seçilen tema rengi `--st-or` / `--st-or-ink` ve ana ekran vurgularının hepsine uygulanır. Varsayılan sarı; videodan gelen renk fotoğrafı artık değiştirmez.
- **Kök neden (uzun basınca seçmiyordu):** telefonda uzun basış küçük resimde Chrome'un resim menüsünü / metin seçimini açıyordu. Satırda resim dokunuş almaz, metin seçilmez, `-webkit-touch-callout:none`; Android'in uzun basış olayı (`contextmenu`) ve 500 ms zamanlayıcı seçim kipini açar (kısa titreşim) → üstte Tümü · Temizle · Sil · Bitti (videodaki gibi).
- Test: varsayılan sarı; Mavi → ana ekran hapı ve düzenleyici alt menüsü mavi; videodan mercan gelse de mavi; dokunmatik uzun basış (CDP touch) → 1 seçili, düzenleyici açılmadı; hata yok. Telefonda denenmedi.

## 2.37 (28.11.2026): fotoğraf taslaklarında çoklu seçip silme · favori yıldızı · tema rengi
- **Seç / sil:** "Son çalışmalarım" başlığında **Seç** (ya da bir satıra uzun bas) → satırlarda seçim halkası, üstte **n seçili · ✓✓ Tümü · Temizle · 🗑 Sil (n) · Bitti**. Sil onay ister; yalnız uygulamadaki kayıt ve düzenleme silinir, telefondaki orijinal fotoğraf kalır. Seçim kipinde tüm liste görünür.
- **Favori:** her satırda ☆/★ yıldız (dokun = favorilere ekle/çıkar); "★ Favoriler" hapı bunları listeler.
- **"Son çalışmalarım" hapı her zaman sarı.**
- **Tema rengi:** ⋯ menüsünün ve ⚙ Ayarlar'ın en başında renk alanı (Mercan · Turkuaz · Mor · Mavi · Yeşil · Kırmızı · Sarı). Seçilince fotoğraf tarafında o renk geçerli (`localStorage['studyo.fotoRenk']`) ve videodan gelen renk onu ezmez; hiç seçilmediyse videonun rengi.
- Test: 6 kayıtla yıldız → Favoriler 1; Seç → 2 satır seçildi → Sil (onay) → 4 kaldı; Tümü 4/4; uzun bas seçim açtı; Mor seçildi, videodan turkuaz gelse de mor kaldı; Ayarlar'ın başında renk alanı; önceki testler; hata yok. Telefonda denenmedi.

## 2.36 (28.11.2026): telefonda eski sürüm kalmaz · açılış beklemesiz · üst çubuk temalı
- **Kök neden (2.34–2.35 telefona gelmedi, sarı haplar ve eski renkler duruyordu; açılış da yavaştı):** `sw.js` sayfaları "önce ağ, 3 sn'de gelmezse önbellek" ile açıyordu. 8,4 MB'lık fotoğraf sayfası mobilde 3 sn'de inmediği için her seferinde önbellekteki **eski** sayfa açılıyor, her açılış da 3 sn bekliyordu.
- **Şimdi (`sw.js` + `kaynak/sw.js`):** önbellekte varsa sayfa **hemen** açılır; arkada ağdan yenisi alınır, farklıysa (ETag / Last-Modified / boyut) önbelleğe yazılır ve sayfaya `yeni-surum` bildirilir. Önbellekte yoksa ağdan.
- **Fotoğraf sayfası** bildirimi alınca ana ekrandaysa kendini yeniler; düzenleme açıksa "Yeni sürüm hazır · Yenile" çıkar.
- **Ek güvence — `surum.json` (kökte, hiç önbelleğe alınmaz):** sayfa açıldıktan 1,5 sn sonra okunur; `foto` sürümü sayfanınkinden farklıysa servis çalışanına "guncelle" der, önbellek ağdan yenilenir, sayfa yenilenir. Sürüm başına bir kez (döngü yok). **Her sürümde `surum.json` da güncellenir.**
- **Üst sistem çubuğu:** fotoğraf ana ekranında kamera bölgesi başlık şeridinin renginde (ayrı siyah şerit yoktu kuralı).
- Not: bu sürümün kendisi telefona eski servis çalışanı üzerinden gelir; uygulamayı 1–2 kez kapatıp açınca yeni düzen devreye girer, sonraki sürümler kendiliğinden gelir.
- Test (yerel sunucu): kontrollü sayfada 2. açılış önbellekten anında, sunucuda yeni sürüm (deneme 6.99) varken sayfa kendini yeniledi ve yeni sürüm göründü; önceki testler tekrar; hata yok. Telefonda denenmedi.

## 2.35 (28.11.2026): Karanlık Oda koyu teması = video ana ekranının renkleri
- Koyu temanın zemin, kart, çizgi ve yazı renkleri video ana ekranıyla (yerel `Tema.kt` gece) aynı lacivert-gri: zemin #121A21, kart #1B2833, ikinci kart #243444, çizgi #2E4153, yazı #E6EDF3, soluk #8AA0B2; önizleme zemini #0B1117; `theme-color` #121A21. Ana ekran, Ayarlar, Kamera/Toplu kartları ve düzenleyici aynı renklere geçer.
- **Düğmeler değişmedi:** vurgu/düğme renkleri (`--accent` turuncu, sarı Yeni fotoğraf, Haber/Blog kartları) aynen. Gündüz teması aynen.
- **Önceki görünüm:** ⚙ Ayarlar › "Önceki koyu tema (grafit)" (`localStorage['studyo.koGrafit']`, ilk karede uygulanır).
- Sürüm notunda gereken yerel sürüm 4.58.
- Test: koyu temada zemin/kart renkleri, grafit seçeneği aç-kapa ve yenileme sonrası korunması, gündüz teması değişmeden; hata yok. Telefonda denenmedi.

## 2.34 (28.11.2026): fotoğraf ekranı videonun rengini alır · üstte panelde fotoğraf boşluksuz ortalanır
- **Renk:** fotoğraf ana ekranının vurgu rengi (seçili hap, Tamamını göster simgesi) = video ana ekranının rengi. Yerel 4.58 `&renk=RRGGBB` gönderir; saklanır (`localStorage['studyo.anaRenk']`), varsayılan mercan. Üstteki iki kart (sarı Yeni fotoğraf, Video) kendi renginde. `?git=foto` yönlendirmesi de rengi taşır.
- **Üstte panel:** fotoğraf boyutu sabit; dikeyde panelin üstünde kalan alana ortalanır, panel fotoğrafı kapatacak kadar çekilince üst çubuğun hemen altından başlar (2.33'te hep en üstteydi → panel küçükken fotoğrafın altında koca boşluk kalıyordu). Sürüklerken yerleşim anında güncellenir. (`ustTop`, `layoutView`)
- Test: renk parametresi (#3FC1B8) uygulandı ve saklandı; panel kapalı/600/350/120 px'te fotoğrafın üst-alt boşlukları eşit, kaplayınca üst boşluk 0; ana ekranda sürümlerin altında yalnız 40 px kenar boşluğu; önceki testler tekrar; hata yok. Telefonda denenmedi.

## 2.33 (28.11.2026): Videodan gelince eski fotoğraf ana ekranı artık hiç görünmez
- **Kök neden:** `foto/index.html` 8,4 MB; yeni ana ekranın kodu dosyanın en sonundaydı ve ayrıca kitaplık veritabanını 300 ms aralıklarla bekliyordu. Telefon dosyayı sonuna kadar okuyana dek sayfanın kendi eski ana ekranı (Galeriden seç, Kamera, Haber…) görünüyor, sonra yenisi üstüne kuruluyordu.
- **Çözüm:** (1) katman kopyası ana ekran bölümünün hemen arkasına taşındı (`</section>` sonrası; aslı yine `kaynak/foto-ana.js`) — ilk karede kurulur; (2) ekran veritabanını beklemeden kurulur, liste veritabanı hazır olunca dolar; `renderLibrary` sarması ve katlanır başlıklar sayfa ayrıştırılınca bağlanır; (3) `<head>`'de `ko-ana-bekle` sınıfı yeni ekran kurulana kadar eski ekranı gizler (3 sn güvenlik; "Önceki ana ekran" seçiliyse gizlemez).
- **Not:** bu katmanın kopyası artık `foto/index.html` sonunda değil, ana ekran bölümünün arkasında.
- Test (yavaş ağ 400 KB/s ve hızlı ağ, her karede ölçüm): eski ana ekranın göründüğü kare 0; ana ekran, göster/gizle, favoriler, katlanır başlıklar, hazır ayarlar, galeri, üstte panel, video geçişi tekrar denendi; hata yok. Telefonda denenmedi.

## 2.32 (28.11.2026): Videodan fotoğrafa doğrudan geçiş (arkada ikinci ekran yok)
- **Kök neden (geç açılıyordu):** yerel uygulamanın Fotoğraf kartı `?git=foto` ile önce Stüdyo web ana sayfasını yüklüyor, fotoğraf ekranı onun içinde ikinci sayfa (çerçeve) olarak açılıyordu → iki sayfa yükleniyor, arada eski arayüz görünüyordu.
- Şimdi `index.html` (ve `kaynak/kabuk.html`) `<head>`'in ilk satırında `?git=foto` görülünce hiçbir şey çizilmeden `foto/?yerel=1` açılır (`location.replace`): tek sayfa, en son fotoğraf ana ekranı. Geri tuşu yerel video ana ekranına döner. Yerel uygulamaya dokunulmadı.
- Test (412×915): `?git=foto` → doğrudan `foto/?yerel=1…`, tek çerçeve, fotoğraf ana ekranı 0,65 s'de; Video kartı → `intent://ana…`; hata yok. Telefonda denenmedi.

## 2.31 (28.11.2026): Son çalışmalarım 3 satır + "Tamamını göster / Gizle"
- Uzun listede 3 satır görünür; altında simgeli düğme **⌄ Tamamını göster · n daha** → tümü açılır, düğme **⌃ Gizle** olur (simge döner). Gizleyince liste başına kayar. Favoriler'de de aynı. Üstteki "Tümü · n" hapı kaldırıldı (tek düğme, liste altında).
- Test (412×915): 9 kayıt → 3 satır, göster → 9, gizle → 3; Favoriler (3 kayıt) düğmesiz; hata yok. Telefonda denenmedi.

## 2.30 (28.11.2026): Karanlık Oda ana ekranında çeki düzen · üstte panelde fotoğraf en üstten başlar
- **Tek taslak listesi:** "Son çalışmalarım" ekranda bir kez. Başlıkta haplar **Son çalışmalarım · ★ Favoriler**; fazlası aynı listede açılır (2.31'de 3 satır + altta Tamamını göster / Gizle). Alttaki eski kitaplık listesi bu görünümde gösterilmez; yalnız **⋯ › Hazır ayarlarım** onu hazır ayarlar sekmesiyle açar (haplardan birine dokununca kapanır).
- **Tekrarlar kaldırıldı:** "Galeriden seç" kartı gizli (aynı işi **＋ Yeni fotoğraf** yapıyor; dosya girişi yerinde, çoklu seçim → toplu düzenleme aynen). Kamera ve Toplu düzenle duruyor. "DİĞER" yazısı yok.
- **Katlanır başlıklar:** Fotoğraf · Haber · Blog · Logo başlıklarına dokun → aç/kapat (durum saklanır; başlık menü açmaz). **⚙ Ayarlar** ve sürümler en altta.
- **Panel fotoğrafın üstündeyken** fotoğraf üst çubuğun hemen altından başlar (üstte boşluk yok; boyutu aynı). Kırpma ekranında ve seçenek kapalıyken eski ortalama. (`layoutView`)
- Test (412×915, Android kimliği): 9 kayıtla 6 satır → Tümü 9 → Favoriler 3; başlık katlama ve saklama; Hazır ayarlarım açılıp kapanıyor; Yeni fotoğraf galeriyi açıyor; üstte panelde fotoğraf üstü = üst çubuk altı (40 px), kapatınca ortalı (281 px); hata yok. Telefonda denenmedi.

## 2.29 (28.11.2026): Karanlık Oda ana ekranı = yerel video Stüdyo ana ekranı · panel fotoğrafın üstüne (seçenek)
- **Ana ekran (varsayılan):** yerel uygulamanın video ana ekranının (`Ana.kt`) aynısı: üstte şerit "Karanlık Oda · Fotoğraf düzenleyici" + **⋯** menü · sarı **＋ Yeni fotoğraf** · yanında **Video** kartı ("Fotoğraf" kartının yerinde; dokun = yerel Stüdyo'nun taslak ekranı) · yapışkan **Son çalışmalarım** + **Tümü** · satır kartları (küçük resim, ad, boyut · düzenlendi · ★, tarih, **⋮** = kitaplığın kendi menüsü: Aç, Yeniden adlandır, Kopya, Kaldır). Renkler `Tema.kt` gece/gündüz.
- **⋯ menü:** Kitaplık · Video taslaklarım · Ayarlar · Gece/Gündüz teması · Ana ekran görünümü · **Sürümler** (Stüdyo web, Karanlık Oda, Kareden Videoya, yerel için gereken en düşük sürüm). Sürümler ayrıca ekranın en altında.
- 2.28'deki mavi-turuncu düzen (büyük başlık, alt gezinme) pasif: ⚙ Ayarlar › "Ana ekran görünümü" › Mavi-turuncu (2.28). 2.26 kartları ve önceki ana ekran da orada.
- **Alt panel fotoğrafın üstüne (seçenek):** panel tutamağının solundaki düğme (ya da ⚙ Ayarlar › "Alt panel fotoğrafın üstüne açılsın"). Açıkken panel önizleme alanının üstüne biner, fotoğraf küçülmez; tutamakla ekranın tamamına kadar (%95) çekilir. Kapalıyken eski davranış (panel fotoğrafı yukarı iter, en çok %72). `localStorage['ko.panUst']`.
- Düzeltme: yeni ekranlardaki `font: … inherit` kısaltmaları geçersizdi (yazı boyutları uygulanmıyordu, ör. küçük "＋"); `var(--f-ui)` ile düzeltildi.
- Test (412×915, Android kimliği, gece): ana ekran, ⋯ menü ve sürümler, Video → `intent://ana…`, yatay taşma yok; düzenleyicide üstte panel: önizleme 766 px kalırken panel 641 px'e çekildi, kapatınca eski davranış, ayar yenilemeden sonra korunuyor; hata yok. Telefonda denenmedi.

## 2.28 (28.11.2026): Karanlık Oda ana ekranı yerel video Stüdyo düzeninde · video her zaman yerel · sürümler en altta
- **Kök neden (yeni ana ekran telefonda görünmüyordu, yalnız bir çizgi kalıyordu):** `#home` bir flex sütunu; 2.27'de `.home-wrap`'e verilen `overflow-x:hidden` onun en küçük yüksekliğini 0 yaptı, sütun ekran boyuna sıkıştı, içindeki blok (`overflow:hidden`) ezildi. Şimdi `.home-wrap` ve blok `flex:none`; yatay taşma `#home` üzerinde kapalı.
- **Yeni düzen (yerel `AnaStudyo.kt` ile aynı renk, ölçü, simge):** logo + KARANLIK ODA + tema düğmesi · "Fotoğrafını düzenle." · iki kart **Fotoğraf** (mavi, galeriden seç) · **Video** (turuncu, taslaklara dön) · geniş turuncu **Video taslaklarım ›** · **Son çalışmalar** yatay kartlar (150×190, Bugün/Dün/tarih), **Tümünü gör** kitaplığı açar · alt gezinme **Ana sayfa · Kitaplık · Video · Ayarlar**. Eski bölümler (Fotoğraf, Haber · Blog · Logo, Ayarlar, kitaplık) altta "DİĞER" başlığıyla aynen.
- **Video düğmeleri (kart, geniş kart, alt gezinme):** Android'de her zaman yerel Stüdyo'nun ana ekranına (taslaklar) döner — web Stüdyo'dan açılsa bile (2.27'de bu durumda eski web video açılıyordu). Yerel uygulama yoksa Chrome web Kareden Videoya'yı açar (`browser_fallback_url`); bilgisayarda web Kareden Videoya.
- **Sürümler:** ana ekranın en altında Stüdyo (web), Karanlık Oda, Kareden Videoya (web) sürümleri sayfaların kendi meta'sından okunur; yerel uygulama sürümü yerel ana ekranda/⋯ menüsünde (bu sürüm için en az 4.56). Web Stüdyo ana sayfasındaki sürüm notu da artık elle değil meta'dan (orada "Karanlık Oda 6.67" diye eski kalmıştı).
- **Önceki görünümler:** ⚙ Ayarlar › "Ana ekran görünümü": Video Stüdyo düzeni (yeni) · 2.26 kart düzeni · Önceki ana ekran (`localStorage['studyo.fAnaGor']`; eski `studyo.fAnaEski` okunur).
- Kod: `kaynak/foto-ana.js` (+ `foto/index.html` içindeki kopyası; 2.33'ten beri ana ekran bölümünün arkasında), `index.html` + `kaynak/kabuk.html` (sürüm notu), `sw.js`. Yerel uygulamaya dokunulmadı.
- Test (412×915, Android kimliği, gündüz/gece): blok tam boy, yatay taşma yok, Video → `intent://ana…`, Kitaplık/Ayarlar düğmeleri, üç görünüm arasında geçiş, son çalışmalar satırı; hata yok. Telefonda denenmedi.

## 2.27 (28.11.2026): Karanlık Oda ana ekranı düzeltmeleri
- **Video düğmeleri (kök neden):** yerel uygulamaya dönüş Chrome'un eklediği BROWSABLE kategorisiyle eşleşmeyen bir niyetle deneniyordu → büyük kart boşa gidiyor, üstteki düğme başka sayfa açıyordu; ayrıca "yerelden açıldı" bilgisi kabuktan okunuyordu (önbellekteki eski kabukta yok). Şimdi bilgi Karanlık Oda'nın kendi adresinde (`foto/?yerel=1`), dönüş yerel uygulamanın kendi bağlantısıyla (`studyo://ana`, yerel 4.56). Web Stüdyo içinde Video, en yeni Kareden Videoya'yı (`video/`) açar.
- **Çift taslak:** alttaki kitaplık yeni ekranda gizli; **Tümü** açar/kapatır (favoriler, hazır ayarlar, liste görünümleri orada).
- **Taşma (sağa sola kayma):** başlık küçüldü ve tek satırda kısalır, kart ızgarası `minmax(0,1fr)`, satır resimleri küçüldü, ana ekranda yatay taşma kapatıldı.

## 2.26 (28.11.2026): Karanlık Oda yeni ana ekranı · yerel Stüdyo'dan doğrudan açılış
- **Yeni ana ekran** (yerel Stüdyo ana ekranına benzer): başlık "Karanlık Oda" + sağda sade **Video ›** düğmesi (tema düğmesi yanında); iki büyük kart **Yeni fotoğraf** (sarı, galeriden seç) · **Video** (Stüdyo · Kareden Videoya); **Son çalışmalarım**: kitaplıktaki son 6 fotoğraf, Kareden Videoya taslakları gibi küçük resimli satırlar (dokun = aç), **Tümü** kitaplığa iner. Önceki ana ekranın tamamı (Ayarlar, Fotoğraf kartları, Haber · Blog · Logo, kitaplık) altta "DİĞER" başlığıyla aynen.
- **Yerelden doğrudan:** yerel Stüdyo'nun "Fotoğraf" kartı `?git=foto` ile açar → web ana sayfası görünmeden Karanlık Oda gelir; "Stüdyo · Video" düğmesi ve geri tuşu yerel ana ekrana döner.
- Web Stüdyo içinde açıldığında Video düğmesi Kareden Videoya'yı açar, "‹ Stüdyo" eskisi gibi.
- **Önceki görünüm:** ⚙ Ayarlar › "Önceki ana ekran" (`localStorage['studyo.fAnaEski']`).
- Kod: `kaynak/foto-ana.js` (yeni; `foto/index.html` sonunda kopyası, elle eşitlenir — `esitle.py` artık çalıştırılmaz), `index.html` + `kaynak/kabuk.html` (DOGRUDAN, `studyoVideoAc`, `yerele`). Telefonda denenmedi.

## 2.25 (28.11.2026): "Senin fotoğraflarından" filtreleri · kendi fontunu yükle
- **Filtreler › 📷 Senin fotoğraflarından** (ilk sekme): Ahmet'in 7 referans fotoğrafından — Kitap & kahve · loş oda, Türk kahvesi · güz ışığı, Kahve · turkuaz fincan, Eski çarşı · mat yeşil, Sokak dükkânı · soğuk mat, Antika köşe · sıcak film, Elma · güz bahçesi. Her biri referansın 33 noktalı ışıklık dağılımını, 3 ton bölgesindeki renk ortalaması/yayılımını, mat siyahını ve grenini taşır (uygulamanın kendi `styleStats` ölçüsü); sabit ayar değil, her fotoğrafa uyarlanır (ışık %90, renk %95). Yoğunluk ve "Nerede uygulansın" diğer filtrelerdeki gibi.
- Tek bir fotoğrafa birebir uyum için: Stil kopyala › "Ayarları birebir çıkar" (2.23).
- **Yazı · İmza › İmza yazısı › Kendi fontunu yükle (.ttf / .otf / .woff):** lisansı sende olan bir fontu (ör. satın alınmış imza fontu) yüklersin; cihazda saklanır (`localStorage['ko:kfont']`, en fazla 1,5 MB), her açılışta yüklenir, İmza yazısı listesinin başına ve Font listesine eklenir. Yüklenince Türkçe harfler (ğ Ğ ş Ş İ ı ç ö ü) denetlenir, eksikse bildirilir. "Yüklenenleri yönet" ile silinir.
- Test: 7 filtre küçük resimleri ve uygulama (elma fotoğrafına "Türk kahvesi"); font yükleme → "Türkçe harfler tam", sayfa yenilenince font yeniden yüklü; hata yok. Telefonda denenmedi.

## 2.24 (27.11.2026): liste görünümleri · imza yazısı (12 yeni el yazısı fontu)
- **Görünüm düğmesi** (panel başlığında, Filtreler ve Yazı · İmza'da): dokundukça **Izgara → Kart → Liste → Şerit**. Kart: 2 sütun büyük önizleme; Liste: küçük resim + ad satırı (Lightroom "Kayıtlı Hazır Ayarlar" gibi); Şerit: eski yatay. Filtreler, yazı şablonları, imza yazıları ve logolu imzalara uygulanır; tercih saklanır (`localStorage['studyo.fGorunum']`).
- **Yazı · İmza › İmza yazısı:** adını yaz (saklanır, varsayılan "Ahmet Aşkın"), 15 el yazısı fontunda önizlenir; dokun → fotoğrafın sağ altına imza olarak eklenir, sonra Metin/Stil/Efekt sekmeleriyle düzenlenir.
- **Yeni fontlar (12):** Alex Brush, Babylonica, Comforter, Corinthia, Ephesis, Hurricane, Inspiration, Meow Script, Ms Madi, Sacramento, Updock, Waterfall (+ mevcut Great Vibes, Allura, Mr Dafoe). Hepsi Türkçe harfleri (ç ğ ı İ ö ş ü â) içerir (cmap ile denetlendi); Latin + Latin Genişletilmiş-A alt kümesi woff2, dosyanın içinde, internet gerekmez. Lisans: SIL Open Font License 1.1 (Google Fonts). Yazı menüsündeki Font listesinde de var.
- Örnek görsellerdeki "Signature" / "Signaturia" ticari fontlardır, eklenmedi; en yakın ücretsiz karşılıkları Ms Madi, Sacramento, Babylonica, Inspiration, Corinthia.
- Türkçe harfi eksik olduğu için eklenmeyenler: Mrs Saint Delafield, Herr Von Muellerhoff, Monsieur La Doulaise.
- Test (412×915, koyu): dört görünüm Yazı ve Filtreler'de; imza yazısı eklendi (Alex Brush, "Ahmet Aşkın" doğru çizildi); hata yok. Telefonda denenmedi.

## 2.23 (27.11.2026): Filtreler › "Ayarları birebir çıkar"
- Referans fotoğraf seçilir; ışıklık dağılımı (9 nokta), renk dengesi, doygunluk, 8 renk bandı (ton/doygunluk/parlaklık) ve vinyet ölçülür. Sonra bu fotoğraf küçük boyutta uygulamanın kendi motoruyla tekrar tekrar çizilir ve ayarlar adım adım referansa yaklaştırılır (koordinat inişi, ~400 deneme, birkaç saniye).
- Sonuç **görünür kaydırıcılara** yazılır: Işık (Pozlama, Kontrast, Parlak alanlar, Gölgeler, Beyazlar, Siyahlar, Solukluk) · Renk (Sıcaklık, Renk tonu, Canlılık, Doygunluk) · HSL (8 renk × 3) · ana ton eğrisi (3 düğüm) · Vinyet · Gren (gürültü farkından). Filtre katmanı kaldırılır; elle ince ayar yapılabilir.
- Kart: referans küçük resmi, "Fark %… kapandı", **Eşleştirme gücü** %0–150. Sonuç "Birebir: <ad>" adıyla Hazır ayarlarım'a kaydedilir (toplu düzenlemede de kullanılır).
- Eski "Başka fotoğrafın stilini kopyala" (toptan aktarım) aynen duruyor.
- Panelde görünen "Choose File" kutusu gizlendi (bölüm sekmeleri gizli dosya girişini görünür yapıyordu).
- Kod: `foto/index.html` › `stilCikar`, `scOlc`, `scKayip`, `scGuc`, `scKart`.
- Test (yapay referans: +%35 kontrast, %20 az doygun, sıcak, %8 koyu): fark %84 kapandı, 3,9 sn (yazılım grafik birimiyle); hata yok. Telefonda denenmedi.

## 2.22 (27.11.2026): filtreler ızgara · seçince yer kaybolmaz
- **Filtreler ızgara (dikey):** bütün filtre grupları (Kamp, Mevsim ve hava, Sonbahar, Çiçek, Lightroom tarzı) 4 sütunlu küçük resim ızgarası; panel aşağı kayar. Panel başlığındaki düğme ızgara ↔ şerit (eski yatay görünüm) arasında geçer (`localStorage['studyo.fIzgara']`).
- **Seçince başa dönmüyor:** kök neden `renderPanel()` her seçimde paneli sıfırdan kurup en üste, şeritleri en sola alıyordu. Artık aynı araçta kalındıkça panelin dikey yeri ve şeritlerin yatay yeri korunur (filtre, renk, şablon, imza... bütün paneller).
- Test (412×915): Lightroom tarzı, panel 150 px aşağıda → Sepya'ya dokun → panel 150 px'de, aynı bölümde; hata yok. Telefonda denenmedi.

## 2.21 (27.11.2026): panel kaydırması yerinde kalır · kapalı panelde tutamak · sade üst çubuk
- **Kaydırınca panel başa dönüyordu:** kök neden `foto-arayuz.js` her yeniden ölçümde (değer yazısı değişince, panel boyutu değişince) paneli en üste kaydırıyordu. Artık yalnız araç ya da bölüm sekmesi değişince başa döner.
- **✓ ile panel kapanınca / ilk açılışta tutamak kayboluyordu:** kapalı panel artık 26 px'lik tutamak şeridi olarak kalır; yukarı sürükle ya da dokun → panel açılır.
- **Üst çubuk:** küçük simgeler (19 px), küçük yazı (12 px), tek renk ve tek tip; Dışa Aktar ve Basit aynı ince çerçeveli hap. Sığmazsa sağa-sola kayar, taşmaz. Dosya adı kısaltılır.
- Test (412×915, koyu tema): ilk açılışta tutamak görünür; dokun → açılır; ✓ → tutamak kalır; yukarı sürükle → açılır; üst çubuk taşmıyor. Telefonda denenmedi.

## 2.20 (27.11.2026): fotoğraf paneli kayar, sayfa yok · açıklamalar gizli · Haber Metin'den çıktı
- **Panel küçülünce ayarlar kaybolmuyor:** sayfalara bölme kaldırıldı; bütün ayarlar alt alta, panel parmakla yukarı-aşağı kayar, kenarda kaydırma çubuğu görünmez. Kök neden: sayfalama panel küçülünce ayarları gizli sayfalara taşıyordu. Kaydırıcılar (3+) ad sırası + tek kaydırıcı olarak kalır; bölüm sekmeleri (3. katman) aynı.
- **Açıklamalar varsayılan gizli:** panel başlığındaki ⓘ hepsini gösterir/gizler (tercih saklanır); gösterilince tek satır, dokununca tamamı. Başlık satırı inceltildi: daha geniş düzenleme alanı.
- **Metin bölümü yanlışlıkla Kabataş Haber'i açıyordu:** bölüm son açılan aracı hatırlıyordu, Haber tam ekran bir araç olduğu için bölüme dokunmak onu açıyordu. Haber artık Kaydet bölümünde ("Kabataş Haber") ve hiçbir bölüm simgesi onu ya da Kes'i kendiliğinden açmaz. Metin › Yazı · İmza · Katman.
- Test (412×915, panel tutamakla küçültülmüş): 17 araçta en alttaki ayar kaydırınca görünüyor; hata yok. Telefonda denenmedi.

## 2.19 (27.11.2026): fotoğraf panelleri sığıyor
- **Açıklamalar tek satır:** paneldeki bütün açıklama notları tek satır görünür (sonunda ⌄); dokununca tamamı açılır, yine dokununca kapanır.
- **HSL:** renk noktaları tek sıra ve küçük; renk seçimi + Ton/Doygunluk/Parlaklık + kaydırıcı aynı sayfada, fotoğrafı küçültmeye gerek yok. Kök neden: tek ara başlık ("Kırmızı") akordeona dönüşüp kaydırıcılarını ayrı sayfaya itiyordu; tek başlıklı panellerde başlık artık akordeon değil (bütün araçlar için geçerli).
- Sıfırla/Tümü düğmeleri küçültüldü.
- Test (412×915): 15 araçta (Kes, Haber ekranı ve Kitaplığa kaydet dışında) hiçbir ayar panelin altında kalmıyor; hata yok. Telefonda denenmedi.

## 2.18 (27.11.2026): fotoğraf editöründe yeni düzen (video editörünün 2.16 düzeni)
- **Alt çubuk 5 bölüm:** Düzenle · Renk · Rötuş · Metin · Kaydet. Seçili bölümün araçları hemen üstte hap düğmeler (hep görünür):
  - Düzenle › Otomatik · Kırp · Işık · Detay · HDR
  - Renk › Filtreler · Renk · HSL · Eğriler
  - Rötuş › Selfi · Rötuş · Fırça · Kes (yapay zekâ) · Efektler
  - Metin › Yazı · İmza · Katman
  - Kaydet › Geçmiş · Kitaplığa kaydet (hemen kaydeder; otomatik kayıt da sürer) · Dışa aktar · Kabataş Haber (2.20'den beri)
- Açık bölümün simgesine yine dokununca panel kapanır, fotoğraf tam boy. Her bölüm son açılan aracı hatırlar (`localStorage['studyo.fGrup']`). Düzenlenmiş araçta hap ve bölüm simgesinde nokta.
- Panel içi: araç adı + ✓, bölüm sekmeleri (3. katman), kaydırıcılar tek tek; seçili öğeler turuncu, Dışa Aktar turuncu (video editörüyle aynı renkler).
- Haplar Karanlık Oda'nın kendi sekme düğmelerine basar; 18 araç ve işlevleri aynen yerinde, hiçbiri kaldırılmadı. Basit mod gizlediği araçların hapını da gizler.
- **Önceki düzen:** ⚙ Ayarlar › Editör düzeni › "Tek sıra (önceki)" (`localStorage['studyo.fYeni']`).
- Kod: `kaynak/foto-yeni.js`, `foto/index.html` içindeki kopyası.
- Test (412×915): her bölüm/hap doğru aracı açıyor, yeniden dokununca panel kapanıyor, Kitaplığa kaydet, Kes ekranı açılıyor. Hata yok. Telefonda denenmedi.

## 2.17 (27.11.2026): fotoğraf editöründe Yazı menüsü sekmeli
- Bir yazı seçiliyken panel üstte beş sekmedir: **Metin** (yazı kutusu, font, kalınlık/italik, hizalama, BÜYÜK HARF, Çoğalt/Sil) · **Stil** (çok satırlı şablonda Stil ve Vurgu rengi; Boyut, Yazı rengi, Opaklık, Harf aralığı) · **Efekt** (Gölge, Kontur, Bant zemin) · **Konum** (Döndür, Nesnenin arkasına) · **Yüzey** → üçüncü katman **Şekil** (mockup: düz/serbest/duvar/şişe/oval/kumaş + perspektif) | **Kaynaştır** (otomatik uyum, ışık, doku, gren, aşınma).
- Kök neden (alttaki ayarların kaybolması): ayarlar başlıksız tek uzun blok hâlindeydi; sayfalama ara başlığı bir sayfada, ayarını (ör. Vurgu rengi renkleri) öbür sayfada bırakabiliyordu. Artık ara başlık ve ayarı tek kutu; her sekme panel yüksekliğine sığıyor (412×915 testinde her sekmede tüm ayarlar görünür).
- **Eski düzen:** Metin sekmesinin sonundaki "Eski yazı düzeni (tek liste)" düğmesi; geri dönüş için "Yeni sekmeli yazı düzeni". Tercih saklanır.
- Yalnız Stüdyo'nun `foto/` kopyasında (Karanlık Oda 6.71). Not: `kaynak/esitle.py` yeniden çalıştırılırsa bu değişiklik ezilir; Karanlık Oda'nın ana hattı artık Stüdyo içindeki kopyadır.

## 3.1 (13.11.2026): web editördeki özellikler yerel editöre taşındı
**İndir:** https://github.com/aaskinkk-cloud/studyo/releases/download/android/studyo.apk — üstüne kurulur.
**Test (13.11.2026, Galaxy S25 Ultra, Ahmet):** geçiş, şablon, altyazı, kapak, takip eden yazı, nesne kesme, gündüz teması ve dışa aktarma — başarılı.

Sırayla (önizlemede de, dışa aktarmada da aynı çizim ve aynı zaman hesabı):
1. **Geçiş** (Görünüm › Geçiş): Yok · Siyahtan · Beyaz parlama · Yakınlaşarak; süre 0,3–2 sn; "videoyu siyahtan açarak başlat". Klip sınırında giden klibin sonu ve gelen klibin başı efektlenir; videonun sonu asla karartılmaz. Zaman çizelgesi değişmez (seslendirme kaymaz). *Yok:* iki klibin üst üste bindiği geçişler (çapraz, kaydırma, silinme) — Media3'te çoklu video dizisi gerektiriyor; ayrı adımda.
2. **Şablon** (Görünüm › Şablon): hazır paketler (YouTube · Reels · Sinema); giriş başlığı (Sinematik, Alt bant, Kutulu, Neon, Renkli bant; başlık `|` ile satır, alt başlık, süre); abone hatırlatıcı (videonun %10–90'ında, 4 sn); kapanış kartı (aydınlık degrade, yuvarlak logo, kanal adı, Beğen · Abone ol · Paylaş ya da sade; 2–8 sn, videonun sonuna eklenir). *Yok:* web'deki 12 reels stili, efekt sesleri, ışıklı boncuklar, çekim tarihi bandı.
3. **Altyazı** (Metin › Altyazı): "şu anda ekle" (3 sn), her klibe bir satır, başı/sonu = şu an, git, sil; SRT yükle/kaydet; görünüm: koyu kutu / kenarlı / sarı kenarlı, alt/orta/üst, boyut. *Yok:* otomatik konuşma→yazı (ücretsiz cihaz içi Türkçe tanıma modeli gerekiyor).
4. **Kapak** (Yayın › Kapak): önizlemedeki kare ya da **6 öneri** (netlik + pozlamaya göre); yazı (`*vurgu*`, `|` satır), Kalın kenarlı / Kutulu / Renkli bant, konum, 5 vurgu rengi, boyut, canlandır + kenar karartma, logo; JPG → Pictures/Stüdyo (yazma doğrulanır).
5. **Takip eden yazı** (Metin › Takip): önizlemede noktaya dokun → nokta klibin sonuna kadar kare kare izlenir (şablon eşleme, ışık değişimine dayanıklı, titreme süzgeci; video belleğe alınmaz, kareler küçük gruplar halinde çözülür). Yazı + alt satır, boyut, renk, kutu. Zamanlar kaynak dosyaya göre tutulur; klibi sonradan kırpsan da kaymaz.
6. **Nesne kesme** (Düzenle › Nesne): fotoğraftan ana nesne Google ML Kit Subject Segmentation ile kesilir (ücretsiz, cihaz içinde; model Play Hizmetleri ile bir kez iner), saydam kenarlar kırpılır, videonun üstüne katman olarak eklenir; önizlemede parmakla sürükle, boyut, yumuşak gölge, başı/sonu = şu an. *Yok:* web'deki ISNet kalitesi ve videodan (hareketli) nesne kesme.
7. **Gündüz teması**: Ana sayfa ⋯ › Gündüz teması (gece teması silinmedi, aynı menüden geri dönülür; seçim hatırlanır).

Kod: `Cizim.kt` (başlık/hatırlatıcı/altyazı/kapanış/kapak çizimleri, geçiş hesabı, zamanlı bindirmeler), `Katman.kt` (geometri, takip ve nesne bindirmeleri), `Takipci.kt`, `Nesneci.kt`, `Paneller.kt` (yeni paneller + katmanlı önizleme), `res/layout/oynatici.xml` (TextureView: önizlemede ölçekleme çalışsın diye).

## 3.0 (13.11.2026): yerel Android uygulaması — büyük videolar
**İndir:** https://github.com/aaskinkk-cloud/studyo/releases/download/android/studyo.apk — mevcut Stüdyo'nun üstüne kurulur (aynı paket ve imza), kaldırmak gerekmez.

- **Kök neden (web sürümü):** dışa aktarma `Mp4Muxer.ArrayBufferTarget` + `fastStart: 'in-memory'` ile çıkan videonun TAMAMINI tarayıcı belleğinde biriktiriyor, sesi de tek parça `AudioBuffer` olarak karıştırıyordu; sonra Blob indirmesi yapılıyordu. Bu yüzden ~200 MB üstünde bellek/indirme sınırına takılıp siyah ekran, donma ya da kaydedilmeyen dosya oluşuyordu. Yama ile çözülmez; 3.0'da video yolu tarayıcıdan tamamen çıkarıldı.
- **Yeni mimari:** Kotlin + Jetpack Compose + Media3 1.8.1.
  - İçe aktarma: Storage Access Framework (kalıcı okuma izni). Videolar **kopyalanmaz, belleğe alınmaz**; yerinden akışla okunur. Boyut sınırı yok. Paylaşımla gelen ve kalıcı izni olmayan dosya, yer kontrolüyle parça parça uygulamaya kopyalanır.
  - Her videonun kodeki eklerken denetlenir (MediaExtractor + MediaCodecList); telefonun çözemediği biçim eklenmez, nedeni yazılır. HDR klipler dışa aktarmada SDR'ye çevrilir.
  - Fotoğraflar en fazla 3840 px'e örneklenerek açılır (200 MP fotoğraf bile belleği taşırmaz), yönü EXIF'ten düzeltilir.
  - Önizleme: ExoPlayer (klip sırası, kırpma, klip sesi, müzik, seslendirme eşzamanlı). Yazı ve logo önizlemede de dışa aktarmadaki bitmapin aynısıyla çizilir.
  - Dışa aktarma: Media3 Transformer, **ön plan hizmeti** (ekran kapansa da sürer, bildirimde % ve kalan süre, Duraklat). Çıktı doğrudan diske akar. H.264 + AAC MP4; 720p / 1080p / 2K / 4K (telefonun kodlayıcısı desteklemiyorsa kart kapalı ve yazılı).
  - **Kayıt güvenliği:** başlamadan önce boş alan denetlenir (video boyutunun iki katı + 300 MB). Bittikten sonra dosya **doğrulanır** (boyut > 0, görüntü izi var, süre beklenenin ≥ %95'i, ortadan kare okunuyor), galeriye (Movies/Stüdyo) kopyalanır, **kopya tekrar doğrulanır**; ancak o zaman "Kaydedildi" denir. Hatalı/eksik dosya galeride bırakılmaz.
  - **Yarıda kalma:** Duraklat ya da Android'in süre sınırı → dosya düzgün kapatılır; müzik/seslendirme yoksa **kaldığı yerden devam** (Transformer.resume), varsa baştan. Uygulama sistem tarafından öldürülürse yarım dosya silinir ve açılışta söylenir.
  - **3.0.1 — HDR düzeltmesi (13.11.2026):** Samsung'un HDR (HLG, 10 bit HEVC) videolarında "ERROR_CODE_DECODING_FAILED" alınıyordu. Kök neden: Media3 görüntü hattının renk ayarını **ilk klibe** göre kurar; OpenGL ile HDR→SDR çevirisi yalnız ilk klip HDR ise açılır. Fotoğraf/SDR klip + HDR klip karışınca HDR klip SDR hattına 10 bit girer ve çözücü düşer. Çözüm: her HDR klip **kendi çözücüsünde** SDR'ye çevrilir (tüm girişler aynı renk düzeninde). Telefon bunu yapamazsa hata gösterilmeden önce **bir kez, farklı yöntemle** (HDR'yi SDR gibi okuma) otomatik yeniden denenir; sonuç ekranında bu belirtilir. Aynı yöntem tekrar denenmez.
  - **3.0.2 — arka plan düzeltmesi (13.11.2026, hata kaydından):** Ön plan hizmeti hiç başlamıyordu: `InvalidForegroundServiceTypeException: Starting FGS with type none`. Kök neden: `androidx.core` ServiceCompat, Android 15'in `mediaProcessing` türünü tanımadığı için türü siliyor; Android 15+ türsüz hizmeti reddediyor. Sonuç: ekran kapanınca/arka planda uygulama dondurulabiliyor, uzun 4K işlerde `MUXING_TIMEOUT` (10 sn örnek yazılmadı) görülüyordu. Çözüm: `Service.startForeground(id, bildirim, tür)` doğrudan çağrılıyor (olmazsa `dataSync`); ön plan alınamazsa işlem **başlatılmıyor** ve açık hata veriliyor. Takılma bekçisi 10 → 60 sn (gerçek takılmayı yine yakalar).
  - Dışa aktarma sırasında önizleme oynatıcısı donanım çözücüleri bırakır (büyük 4K/HEVC dosyalarda çakışma olmasın diye).
  - Hata kaydı: Ana sayfa ⋯ › Hata kaydını paylaş (her ekleme ve dışa aktarmanın dosya boyutu, kodek, çözünürlük, hata kodu).
- **Video editörü (yerel):** üstte Kaydet (turkuaz) + Dışa Aktar (turuncu); ⏮ ▶ ⏭ + zaman çubuğu; büyük klip resimleri şeridi; altta 5 bölüm (Düzenle · Görünüm · Ses · Metin · Yayın) ve hap düğmeler:
  - Düzenle › Klip (kırp, fotoğraf süresi, sola/sağa, çoğalt, sil – iki adım) · Ekle · Biçim (16:9 / 9:16 / 1:1)
  - Görünüm › Kadraj (Sığdır/Doldur, tümüne uygula) · Hareket (fotoğrafta yavaş yakınlaşma)
  - Ses › Klip sesi (sessiz, %0–150) · Müzik (ses, tekrar) · Seslendirme (o andan kayıt, kayıt listesi, ses, sil)
  - Metin › Yazı (klip başına; üst/orta/alt, boyut, renk, arka kutu, tümüne kopyala)
  - Yayın › Logo (4 köşe, boyut, opaklık, yuvarlak) · Dışa aktar
  - Ana sayfa: Yeni video · **Fotoğraf + önceki Stüdyo (web)** · Son çalışmalarım (aç, çoğalt, adını değiştir, sil – onaylı).
- **Korunanlar:** fotoğraf editörü (Karanlık Oda), önceki web video editörü ve web'deki tüm projeler olduğu gibi duruyor; "Fotoğraf + önceki Stüdyo" düğmesi bunları 2.x'teki gibi Chrome ile açar (web projeleri Chrome'un deposunda, APK güncellemesinden etkilenmez). Paylaş menüsünden gelen dosya için "Yeni video projesi" ya da "Fotoğraf editörü (web)" seçilir.
- **Yerel editörde (henüz) olmayanlar:** web video editöründeki şablonlar, geçiş efektleri, altyazı, kapak, nesne kesme (yapay zekâ), takip eden yazı, gündüz teması. Bunlar web editöründe duruyor.
- Kod: `android/app/src/main/java/app/studyo/android/` — `Disa.kt` (kompozisyon, ön plan hizmeti, doğrulama, galeriye kayıt), `EditorDurum.kt` (proje + önizleme), `Medya.kt` (inceleme, küçük resim, fotoğraf hazırlama), `Kaplama.kt` (yazı/logo), `Editor.kt`, `DisaEkrani.kt`, `Ana.kt`, `Tema.kt`, `Depo.kt`, `Model.kt`. APK'yı GitHub Actions derler (`.github/workflows/android.yml`).
- **Test durumu (13.11.2026, Galaxy S25 Ultra, Ahmet):** geçti.
  - 11 klip (çoğu HDR HEVC + 224 MB H.264), 6:31, 2K → 939 MB, 46 sn.
  - 31 klip (24 HDR HEVC + 412/344/224/184 MB H.264), 26:03, 2K → 3,94 GB, 3 dk 27 sn; galeride oynadı.
  - Aynı 31 klip, 4K Yüksek (64 Mbit/sn) → 11,62 GiB (~12,5 GB), 25:56, 7 dk 15 sn; doğrulandı.
  - Oynatma, renk/ses, ekran kapalı çalışma, müzik/seslendirme, Duraklat → kaldığı yerden devam: başarılı.
  - Düzeltilenler: 3.0.1 HDR (karışık SDR/HDR projede çözücü hatası), 3.0.2 ön plan hizmeti türü + takılma bekçisi.

### 3.0 cihaz test listesi
Her boyut için (50 MB, 200 MB, 500 MB, 1 GB, 2 GB):
1. **İçe aktar:** Ekle › dosyayı seç. Klip şeritte görünmeli; Klip panelinde boyut/kodek doğru yazmalı.
2. **Düzenle:** kırp (başı ve sonu), yazı ekle, logo ekle, 5 sn seslendirme kaydet, müzik ekle. Önizleme takılmadan oynamalı.
3. **Kaydet:** Dışa aktar › 1080p › Videoyu oluştur. Ekranı kapat, 1 dk sonra aç: işlem sürmeli. Sonunda "✓ Kaydedildi ve doğrulandı".
4. **Yeniden oynat:** ▶ Oynat; Galeri › Movies/Stüdyo'da dosya oynamalı, süre ve ses doğru olmalı.
5. Ayrıca bir kez: müziksiz projede Duraklat → Kaldığı yerden devam.
Sorun çıkarsa: Ana sayfa ⋯ › **Hata kaydını paylaş** ve kaydı gönder.

## 2.16 (08.11.2026): video editöründe yeni düzen (tasarım paketi, 8 ekran)
- Plan: "Stüdyo Video — Ayrıntılı Sayfa Planı" belgesi (eskizdeki 8 ekran, Stüdyo'nun gerçek düğmelerine eşlenmiş). Kapsam yalnız video bölümü; fotoğraf bölümü değişmedi.
- **Alt çubuk 5 bölüm:** Düzenle · Görünüm · Ses · Metin · Yayın. Seçili bölümün alt başlıkları hemen üstte hap düğmeler olarak hep görünür (gizli menü yok):
  - Düzenle › Çizelge (panel kapalı, zaman çizelgesi) · Klipler · Tuval · Nesne
  - Görünüm › Şablon · Efekt ve geçiş
  - Ses › Müzik · Seslendirme
  - Metin › Yazı · Altyazı
  - Yayın › Logo · Kapak · Bilgiler · Dışa aktar
  - Açık bölümün simgesine yine dokununca panel kapanır. Her bölüm en son açılan hapı hatırlar (`localStorage['studyo.vGrup']`).
  - Haplar Kareden Videoya'nın kendi düğmelerine basar; eski 14 düğme gizli ama yerinde. Eski "Doldur" kısayolu klip araçlarındaki Doldur ile aynı işlev.
- **Üst çubuk:** **Kaydet** (turkuaz; projeyi hemen cihaza kaydeder, otomatik kayıt da sürer) + **Dışa Aktar** (turuncu).
- **Oynatıcı satırı:** ⏮ önceki klip · ▶ · ⏭ sonraki klip; zaman çizelgesi de o ana kayar. Tek satır.
- **Paneller:** turuncu dolgu başlıklar yerine sakin koyu kartlar; açık bölüm başlığı turuncu yazı + sol çizgi. Ana eylem düğmeleri turuncu.
- **Dışa aktarma:** çözünürlük 4 büyük kart; Çözünürlük, Kalite ve Video oluştur kartları ilk girişte açık; "Videoyu oluştur" tam genişlik; "Başka cihaza taşı" en altta. Motor ve seçenekler aynı.
- **Video ana sayfası:** "Son çalışmalarım" şeridi (kapak, süre, ad, klip sayısı, tarih). Karta dokun = aç; ⋯ › Aç · Çoğalt · Sil (iki adımlı onay). Çoğalt aynı dosyaları kullanan yeni bir taslak kaydı yazar, yer kaplamaz.
- **Önceki düzen silinmedi:** ⋯ menüsü › **Önceki düzene geç** (geri: **Yeni düzene geç**; `localStorage['studyo.vYeni']`).
- Eskizde olup eklenmeyenler (Stüdyo'da karşılığı yok, süs düğme konmadı): taç/premium, şablon galerisi ve arama, ses efektleri, yinele, YouTube'a doğrudan yükleme, su işareti, proje adı değiştirme.
- Kod: `kaynak/video-yeni.js` (yeni), `video/index.html` içindeki kopyası; `esitle.py` bu dosyayı ekler ve `__kv.taslakYenile` kancasını açar. Kareden Videoya'nın işlevleri ve kayıt biçimi değişmedi.
- Test (sunucuda, 412×915 ve 1280×800): her hap doğru paneli/aracı açıyor; Kaydet; ⏮/⏭ ve çizelge kayması; klip araçları; son çalışmalarda aç/çoğalt/sil; önceki düzene geçiş ve dönüş; gündüz teması; geniş ekranda eski görünüm etkilenmiyor. Hata yok. Telefonda (APK) denenmedi.

## 2.15 (08.11.2026): video editöründe üç düzeltme
- **Takip eden yazı:** önizlemede noktaya dokununca ekranın altında **yazı kutusu kendiliğinden açılır**, klavye gelir (Yazı + Alt satır). Takip arkada sürer, ilerlemesi kutuda görünür. **Tamam** ile kapanır; **Yazı stili, renk…** Klip bölümündeki takip ayarlarını açar. Eskiden yazı alanı Klip bölümünün altında, kapalı bir akordeonun içinde kalıyordu ve bulunamıyordu. "Yazıyı sonra bölümde gir" diyen yanıltıcı ipucu düzeltildi.
- **Önizleme boyu:** oynatıcı satırının (▶) altındaki **tutamacı sürükle**: aşağı = büyüt, yukarı = küçült; **çift dokun** = varsayılan boy. Seçim hatırlanır (`localStorage['studyo.pvk']`). Not: yatay video dik telefonda zaten tam genişlikteyse daha fazla büyüyemez; küçültme her zaman çalışır.
- **Alt menüler:** araç çubuğu (Tuval…Doldur) ve klip araçları (Düzenle…Tamam) yana kayan, yarım kesik tek sıra yerine **iki düzgün sıra**; boş hücre yok.
- Kod: `kaynak/video-arayuz.js` (sonundaki 2.15 bloğu), `video/index.html` içindeki kopyası. Kareden Videoya'nın işlevleri ve kayıt biçimi değişmedi.

## 2.14 (08.11.2026): video editöründe sade düzen (menü arkasında menü yok)
- **Neden:** video ekranında üç katman üst üste çalışıyordu: alttaki bölüm (Klip, Şablon…) → bölüm içi sekmeler (Hızlı yol / Sıra ve klip / Yeni klipler / Tümü) → ara başlık sırası → sayfa sırası ve tek tek kaydırıcı. Bir ayara 3-4 adımda ulaşılıyordu; bir yerde yazı da alttaki şeridin arkasında yarım kalıyordu.
- **Sade düzen (varsayılan):** alttan bir bölüme dokununca o bölümün tüm ayarları **tek sayfada, alt alta** durur. Bölüm içi sekmeler, ara başlık sırası, sayfa sırası ve tek tek kaydırıcı yok. Bölümler başlığına dokununca açılır-kapanır (akordeon). Uzun seçenek şeritleri yana kaymaz, düzgün satırlara sarılır. Bölüm başlığı kartın iki kenarına kadar uzanır.
- **Eski sekmeli düzen silinmedi:** ⋯ menüsü › **Sekmeli düzene geç** (geri: **Sade düzene geç**). Seçim hatırlanır (`localStorage['studyo.vSade']`).
- Hiçbir işlev kaldırılmadı; öğeler taşınmaz, yalnız gizleme kalktı. Fotoğraf editörü (Karanlık Oda) değişmedi.
- Kod: `kaynak/video-arayuz.js` (sonundaki blok; sayfalama `aktif()` sade düzende çalışmaz), `video/index.html` içindeki kopyası.
- Test (sunucuda, 412×915, iki fotoğraflı proje): Klip ve Şablon bölümlerinde sekme sırası yok, gizli öğe 0; Sekmeli düzene geçince sekmeler ve gizleme geri geldi, tekrar Sade'ye geçince kalktı. Hata yok. Telefonda denenmedi.

## 2.13 (08.11.2026): APK'da tam ekran uyarısı yok · gizli önizleme tek dokunuşla geri
- **"Tam ekrandan çıkmak için yukarıdan sürükleyip…" uyarısı:** Stüdyo APK'sı bir Trusted Web Activity'dir; sayfayı telefondaki Chrome'un kendisi açar (WebView değil). Uyarı, sayfa tam ekran isteği gönderince Chrome'un kendisinden çıkıyordu (önizleme gizliyken ⛶ düğmesi sayfa tam ekranı istiyordu). APK'da (ve kurulu uygulamada) sayfa zaten tam ekran olduğu için artık hiçbir tam ekran isteği gönderilmez → uyarı çıkmaz. Önizleme tam ekranı CSS ile aynen çalışır. Chrome sekmesinde eski davranış aynı.
  - Tanıma: açılışta `document.referrer` = `android-app://…` (oturum boyunca `sessionStorage['studyo.apk']`), ya da `display-mode` fullscreen/standalone. Kod: `kaynak/kopru.js` (sonundaki blok), foto ve video sayfalarındaki kopyası.
- **Gizlenen önizleme:** önizleme gizliyken oynatıcı satırındaki ⛶ düğmesi **turuncu göz** olur; dokununca önizleme geri gelir, düğme yine ⛶ olur. Eskiden "Önizlemeyi göster" yalnız Katman bölümünün üstünde ince yazıydı; Şablon vb. bölümdeyken bulunamıyordu. Kod: `kaynak/video-arayuz.js` (sonundaki blok), `video/index.html` içindeki kopyası.
- APK yeniden kurulmaz; sayfa güncellemesi yeter (Stüdyo'yu kapatıp aç).
- Test (sunucuda, 412×915): önizleme gizle → düğme "Önizlemeyi göster" (göz) → dokun → önizleme geri, düğme "Tam ekran". APK işaretiyle sayfa tam ekran isteği gönderilmedi. Hata yok. Telefonda denenmedi.

## 2.12 (08.11.2026): Kes › Sil ve Koru kenara sadık (akıllı kenar)
- **Akıllı kenar** (varsayılan açık, Sil ve Koru'da): fırçanın ortasındaki renk örneklenir. Dairenin içinde yalnız bu renge benzeyen ve keskin renk sıçraması (kenar çizgisi) aşılmadan ulaşılabilen yerler etkilenir. Sil arka planı alır, nesneye girmez; Koru nesneyi geri getirir, arka plana taşmaz. Benzerlik azaldıkça etki yumuşak azalır, kenar tırtıklı kalmaz.
  - Yapay zekânın emin olduğu sınır da duvar sayılır: arka plandan başlayan Sil, yapay zekânın kesin nesne dediği yere girmez (Koru tersi).
  - Kullanım: fırçanın **ortasını** silinecek/korunacak renkte tut; dairenin kenarı nesneye değse de o kısım etkilenmez. Akıllı kenar açıkken imleç turuncudur.
  - **Hassasiyet** (0–100, varsayılan 45): az siliyorsa artır, kenarı aşıyorsa azalt.
  - Sınır: arka planla aynı renkteki ya da çok bulanık kenarda (beyaz tabak + açık zemin gibi) ayıracak bir şey yoktur; orada yakınlaştırıp küçük fırça ya da Akıllı kenar kapalı kullan.
  - Çok renkli nesnede Koru o anki renge göre çalışır: desenin (kırmızı benek gibi) üstünden de geç.
- **Akıllı kenar kapalı** = eski davranış (dairenin içindeki her yer), seçenek olarak duruyor.
- **İmleç parmağın üstünde** (varsayılan açık): fırça parmağın biraz yukarısında çalışır, parmak gördüğün yeri kapatmaz. Parmağın yeri küçük beyaz noktayla gösterilir. İlk dokunuşta boyamaz: imleci görürsün, kaydırınca başlar; kısa dokunuş tek damga basar.
- **Büyüteç** (varsayılan açık): fırçalarken köşede fırçanın altındaki yer büyütülmüş görünür (parmak sol üstteyse sağ üste geçer).
- **Titreme süzgeci:** fırça parmağı hafif gecikmeyle izler, kenar boyunca düzgün iz bırakır.
- **Kenar rötuşu:** akıllı darbe bitince değişen yerdeki sert alfa basamakları 1 piksel yumuşatılır.
- Ayarlar (akıllı kenar, hassasiyet, imleç, büyüteç) hatırlanır. Cam fırçası ve Kenar aracı değişmedi.
- Kod: `kaynak/foto-nesne.js` (`akilliHarita`, `firca`, `rotus`, `buyutecCiz`), `foto/index.html` içindeki kopyası. Kayıt biçimi değişmedi.
- Test (sunucuda): yeşil zemin önünde bulanık kenarlı beyaz tabak, içinde kırmızı desen. Kenar boyunca Sil: nesneden 0 piksel gitti, arka plan kenara kadar temizlendi (kenar geçişi 1 piksel). Koru: kenar dışına 0 piksel taştı. En büyük fırçada damga başına ~22 ms (bilgisayarda). Telefonda denenmedi.

## 2.11 (08.11.2026): galeriden "Paylaş → Stüdyo"
- Telefonun galerisinde (ya da dosya yöneticisinde) fotoğraf/video seçip **Paylaş** deyince listede **Stüdyo** çıkar.
  - Yalnız fotoğraf: Karanlık Oda editöründe açılır (birden çok fotoğraf → toplu düzenleme).
  - İçinde video varsa: video editöründe açılır (fotoğraflar da klip olarak eklenir).
- **APK'yı yeniden kurmak gerekir:** Paylaş menüsündeki kayıt APK'nın içindedir. İndirme: https://github.com/aaskinkk-cloud/studyo/releases/download/android/studyo.apk
- Güncellemeden sonra Stüdyo'yu **bir kez normal aç** (yeni önbellek yüklensin), sonra paylaş.
- "Birlikte aç" menüsü eklenmedi: Chrome, Android'de web uygulamasına dosya ilişkilendirmeyi desteklemiyor.
- Nasıl çalışır: APK dosyayı `/studyo/paylas` adresine gönderir (Web Share Target). `sw.js` bunu yakalar, dosyaları ayrı bir önbelleğe (`studyo-paylas`) yazar, ana sayfayı `?paylas=1` ile açar. Ana sayfa dosyaları alır, önbelleği siler ve ilgili editörün kendi dosya seçicisine verir. Dosyalar telefondan çıkmaz.
- Kod: `android/…/AndroidManifest.xml` (SEND/SEND_MULTIPLE, `METADATA_SHARE_TARGET`), `strings.xml` (`share_target`), `kaynak/sw.js`, `kaynak/kabuk.html` (`paylasimAl`), `kaynak/esitle.py` (web manifestine `share_target`).
- Test (sunucuda): galeri paylaşımı gibi bir fotoğraf POST edildi → fotoğraf editörü açıldı, ara önbellek silindi, hata yok. Telefonda denenmedi.

## 2.10 (07.11.2026): menüler başlığın arkasında kalmıyor · videodan kişi kesme 2 kat hızlı
- **Hata:** Görünüm · Efekt (ve diğer bölümlerde) alt sekme sırası panel başlığının üstüne çıkıp arkasında yarım kalıyordu. Neden: telefon döndürülünce, tam ekrana girip çıkınca ya da pencere boyu değişince panel kabuğu yeniden kuruluyor, başlık en sona ekleniyordu. Başlık artık hep en üste eklenir (`esitle.py` kancası). Test: geniş ekrana geçip dönünce sıra başlık › sekmeler.
- **Videodan kişi kesme hızı** (Nesne panelinde ayar, varsayılan Hızlı):
  - **Hızlı · 5 kare/sn:** işlenecek kare yarıya iner, süre yaklaşık yarıya düşer. Aradaki kareler iki maskenin karışımıyla doldurulur, hareket akıcı kalır.
  - **Akıcı · 10 kare/sn:** eski davranış; hızlı hareketli kişide daha doğru.
  - İki modda da sıradaki kareye atlama artık yapay zekâ çalışırken yapılır; bu da her karede biraz zaman kazandırır.
  - Çizimde iki işlenmiş kare arasındaki maskeler karıştırılır (Akıcı modda da daha yumuşak).
- Model boyutu (1024) küçültülemedi: ISNet modelinde sabit boyutlu ara katmanlar var; 768 px'te çalışmadı (denendi).
- Test (sunucuda, grafik birimi yok): 3 sn'lik videoda Hızlı mod 16 kare işledi (Akıcı 31 kare), kesilen kişi önizlemede doğru göründü, hata yok.

## 2.9 (07.11.2026): cam fırçası otomatik
- Nesne kesilince cam bölgesi **kendiliğinden fırçalanır**: fotoğraf editörü › Kes ve video editörü › Nesne (fotoğraftan eklenen nesne, ayrı parçalar, fotoğraf klibinden kesilen). Videodan kesilen hareketli kişide uygulanmaz.
- **1) Çay bardağı:** nesnede çay bandı (koyu kırmızı-kehribar) aranır. Çay seviyesinin üstünde, çayın genişliği boyunca kalan kısım cam sayılır; ten rengi ve çay renkli pikseller hariç. Parlamalar ve kenar çizgileri fırçanın kendisi gibi korunur. Çay ve tabak olduğu gibi kalır.
- **2) Çay yoksa genel tahmin:** nesnenin iç kısmında (kenardan uzak) çevredeki arka plana çok benzeyen yerler cam sayılır. Böyle yerler nesnenin %6–85'i değilse hiçbir şey uygulanmaz. Genel tahmin daha çok hata yapar: arka planla aynı renkteki opak nesneyi (beyaz masada beyaz fincan gibi) cam sanabilir.
- **Düzeltme:** fotoğrafta ↶ Geri al (tek adım), fazla giden yer Koru, eksik yer Cam fırçası. Videoda Nesne › Cam › Geri al.
- **Ayar:** Cam fırçası seçiliyken **✨ Camı otomatik bul** (istediğin an yeniden uygula) ve **Kesince otomatik: açık/kapalı** (video: Yeni nesnede otomatik). Ayar iki editörde ortak, hatırlanır; varsayılan açık.
- Kod: `yz/motor.js` › `stYZ.camBul` (ortak motor), `kaynak/foto-nesne.js`, `kaynak/video-nesne.js`. Kayıt biçimi değişmedi (fotoğrafta alfa + cam haritası, videoda `_c` haritası).
- Test (sunucuda): yeşillik önünde ince belli çay bardağı (çay, tabak, parlama çizgisi). Fotoğraf editöründe ve video Nesne'de çayın üstü saydamlaştı; parlama, ağız çizgisi, çay ve tabak kaldı. Yapay sahnelerde: boş cam genel yöntemle bulundu, düz renkli opak nesneye uygulanmadı. Gerçek fotoğrafla telefonda denenmedi.

## 2.8 (07.11.2026): yazıya dokun → ekranda düzenle · rastgele hareket yönü · müzik düğmeleri sabit
- **Önizlemede yazıya tek dokunuş:** başlık, alt başlık, ek yazılar, vurgu bantları, kanca, abone hatırlatıcı, kapanış yazıları, altyazı ve Metin yazıları.
  - İlgili bölüm açılır: alt menü sekmesi, ara sekme, ikinci sıra ve sayfa kendiliğinden seçilir; alan ortalanıp parlar.
  - Önizlemenin üstünde **düzenleme kutusu** çıkar (yazıyı örtmez, klavyenin altında kalmaz). Yazdıkça hem alan hem görüntü anında değişir. **✓ Bitti**, Enter ya da dışarı dokunmak kapatır.
  - Çift dokunuş eskisi gibi tam ekran; sürükleme eskisi gibi kadraj. Nesne, Metin, Tuval, Odak panelleri açıkken ve logo sekmesinde devre dışı.
  - Nasıl bulunur: her aday yazı bir anlığına değiştirilir, dokunulan yerdeki piksel farkı en büyük olan seçilir (çizim yolundan bağımsız). Tarih rozeti gibi yazı alanı olmayan öğeler bulunmaz.
- **Hareket efekti › Otomatik artık rastgele yönlü** (klip başına sabit; önizleme ve video aynı):
  - Dikey fotoğraf aşağı ya da yukarı kayar. Kadrajın en üstteyse bile kadrajına varış ya da kadrajından ayrılış seçilerek iki yön de olur.
  - Yüzlü dikey fotoğraf: yüze iki yanda yer varsa üstten ya da alttan varır.
  - Yatay fotoğraf: yaklaşır ya da uzaklaşır.
  - Aynı yön üst üste üçten fazla gelmez. Hepsi aynı yöne gitsin istenirse Aşağıdan yukarı / Yukarıdan aşağı / Hep yaklaş seçenekleri aynen duruyor.
- **Müzik (ve diğer) bölümlerde düğmelerin kendi kendine kayması giderildi:** sayfa sırası yalnız bölüm/sayfa seçilince ya da panel boyu değişince yeniden kurulur; liste dolarken, süre yazısı değişirken kurulmaz. Panelin kaydırma yeri de artık sıfırlanmaz.
- Kod: `kaynak/video-ek.js` (yeni; Kareden Videoya kapanışının içine eklenir), `kaynak/video-arayuz.js` (sayfalama), `esitle.py` (ekleme).
- Test (sunucuda, 412×915): başlığa ve abone yazısına dokunma → doğru bölüm ve alan, kutudan yazınca alan ve görüntü değişti; çift dokunuşta kutu açılmadı; 8 dikey fotoğrafta yönler karışık; müzik panelinde içerik 10 kez değişti, sayfalar 0 kez yeniden kuruldu. Hata yok. Telefonda denenmedi.

## 2.7 (07.11.2026): Sıra ve seçili klip tek ekranda
- Video editörü › Klip: **Sıra** ile **Seçili klip** sekmeleri birleşti → **Sıra ve klip**. Yukarıdan aşağı: büyük klip şeridi · seçili klip çubuğu · klibin ayarları (Süre · Kadraj · Hareket · Takip yazı) · Katmanlar. Bu sekme sayfalara bölünmez, kaydırılır.
- **Büyük klip resimleri:** şeritteki kareler 74 → 118 px, net çizilir. Klip katmanındaki bloklar 30 → 60 px; klibin resmi blok boyunca yan yana tekrarlanır.
- **Her klipte düğmeler** (şeritte, karenin altında): 🔊 ses aç/kapat (yalnız video; kısıksa üstünde % yazar) · ⧉ çoğalt · 🗑 sil. Sil yanlışlıkla silmeye karşı iki dokunuş ister: seçili olmayan klipte ilk dokunuş klibi seçer, ikincisi siler. Hepsi ↶ Geri al ile geri alınır (ses hariç; ses tek dokunuşla geri açılır).
- **Seçili klip çubuğu:** Sola · Sağa · Sessiz/Sesi aç · Çoğalt · Böl · Sil, sağ üstte Çoklu seçim. Videoda altında **Klibin sesi** kaydırıcısı (%0–150; %0 = kapalı). Böl: oynatma çizgisi seçili klibin dışındaysa klibi ortasından böler.
- Klip katmanında sesi kapalı (kırmızı) ya da kısık videoda sağ altta ses simgesi.
- Eski "Sıra" ara başlığı (Sola al · Sağa al · Çoğalt · Kaldır) bu sekmede gizlendi; işlevleri çubukta. Kayıt biçimi değişmedi (`c.vol`, `c.mute` zaten vardı).
- Kod: `kaynak/video-sira.js` (Kareden Videoya kapanışının içine eklenir), `esitle.py` içinde iki küçük kanca (sekme birleştirme, `st-sk` sınıfı), `kaynak/video-arayuz.js` (bu sekmede sayfalama kapalı).
- Test (sunucuda, 412×915): 2 video + 2 fotoğraf; şeritten ses kapat, çubuktan %40, seçili olmayan klipte sil (önce seçti, sonra sildi), çoğalt, katman simgeleri, diğer sekmelerde şerit/çubuğun gizlenmesi. Hata yok. Telefonda denenmedi.

## 2.6 (06.11.2026): Nesne paneli sade, önizleme büyük
- Video editörü › Nesne paneli bölümlere ayrıldı: **Ayar · Efekt · Arka plan · Cam fırçası · Diğer**. Her seferinde yalnız seçili bölüm görünür; panel yaklaşık 650 px'ten 270 px'e indi, önizleme artık panelin altında kalmıyor.
- **▾ Paneli küçült:** yalnız başlık satırı kalır, önizleme ekranın ortasına iner. ▴ ile geri açılır.
- **Cam fırçası** açılınca nesne listesi gizlenir; panelde yalnız fırça düğmeleri ve boyut kaydırıcısı kalır.
- **Parmakla düzenleme:** panel açıkken önizlemenin herhangi bir yerinde sürükleyince seçili nesne taşınır (nesnenin tam üstüne basmak gerekmez). İki parmakla büyüt, küçült, döndür; **çift dokun: ortala**. Panel açıkken tarayıcının sayfa kaydırma/yakınlaştırması önizlemede kapalı, iki parmak hareketi nesneye gider.
- Son açılan bölüm hatırlanır. Kayıt biçimi değişmedi.
- Kod: `kaynak/video-nesne.js`.

## 2.5 (06.11.2026): cam fırçası videoda da
- Video editörü › Nesne panelinde seçili nesnede **Cam fırçası** var. Videodan kesilen kişi/nesne ile fotoğraftan eklenen nesnenin ikisinde de çalışır.
- Açıkken önizlemede nesnenin üstünden fırçayla geçilir. Fırça boyu %2–25; nesneyi sürüklemek için fırçayı kapat.
- Fırçalanan yerde arkadaki görüntü silinir, nötr cam tonu kalır. Opaklık %10'a iner; yeni arka plan camın içinden görünür.
- Parlamalar her karenin kendi ışığından hesaplanır, bu yüzden videoda kıpırdayan ışık doğal kalır.
- Harita nesnenin kendi kutusundadır (384×384). Nesne taşınır, büyütülür ya da döndürülürse fırçalanan yer onunla gider.
- Sabit duran bardakta tek fırçalama bütün karelere uygulanır. Bardak hareket ederse fırçalanan yer onu izlemez; bu durumda nesnenin kutusuna göre kalır.
- **Fırçayı geri al** (15 adım) ve **Cam fırçasını temizle** düğmeleri var. Harita projeyle saklanır (`_c`).
- Önizleme ve dışa aktarma aynı.
- Test: çay bardağı fotoğrafı videoya nesne olarak eklendi. Üst kısım fırçalanınca arkadaki çiçek ve yeşillik camın içinden göründü, parlamalar kaldı. Fırçayı geri al son darbeyi kaldırdı, kayıt doğrulandı. Önceki Nesne testleri tekrarlandı.

## 2.4 (06.11.2026): cam fırçası
- Fotoğraf editörü › Kes'te 5. araç: **Cam** (fırça).
- Camın arkasından manzara görünen kısmının üstünden geçilince o bölge cam sayılır:
  - Arkadaki görüntü silinir; renk nötr açık cam tonuna çekilir.
  - Parlamalar ve kenar çizgileri kalır (yerel ortalamadan belirgin aydınlık, beyazımsı pikseller). Geri kalanın opaklığı %10'a iner.
  - Böylece yeni arka plan camın içinden görünür.
- Yalnız azaltır: nesne olmayan yere etki etmez. Fazla gidilen yer **Koru** ile geri gelir.
- Geri al / ileri al / ↺ cam fırçasını da kapsar (alfa ve cam haritası birlikte saklanır).
- Kaydetme, ayrı nesne PNG'leri ve arka plan seçeneklerinin hepsi cam fırçasını uygular.
- Otomatik "Saydam nesne" modu (2.3) ayrıca durur. Camın arkası çevresine benziyorsa iş görür; benzemiyorsa (ağaç, eşya) cam fırçası kullanılır.
- Test: kullanıcının gönderdiği çay bardağı fotoğrafında, bardağın üstünde görünen ağaçlar fırçayla silindi. Gökyüzü arka planı camın içinden göründü, kenar parlamaları kaldı. Kenar, geri al, karşılaştır, ayrı nesne testleri tekrarlandı.
- Videoda cam fırçası 2.5'te eklendi.

## 2.3 (06.11.2026): saydam nesne (cam, bardak) modu
- **Sorun:** Yapay zekâ nesneyi "var / yok" diye ayırır; camın yarı saydam olduğunu bilmez. Camın içinden görünen eski arka plan kesilen parçada kalıyordu ve yeni arka plan camın içinden görünmüyordu.
- **Çözüm (ortak motor `saydamlastir`):**
  - Nesnenin arkasındaki temiz arka plan, çevredeki arka plan piksellerinden tahmin edilir; düşük çözünürlükte içe doğru doldurulur.
  - Nesnenin bu tahmine benzeyen pikselleri (camın boş kısmı) saydamlaşır. Farklı olanlar (çay, kenar, parlama) kalır.
  - Fotoğrafta camdan geçen arka plan rengi pikselden ayrıştırılır, böylece yeni arka plan camın içinden görünür.
  - Yalnız istenince açılır. Her zaman açık olsaydı arka plana benzeyen opak nesneleri (beyaz duvar önünde beyaz gömlek) yanlışlıkla saydam yapardı.
- **Fotoğraf editörü › Kes › Kenar · cam:**
  - **Saydam nesne (cam, bardak)** düğmesi ve **Saydamlık** kaydırıcısı (10–100).
  - Geri al, ileri al ya da sıfırla cam modunu kapatır.
- **Video editörü › Nesne panelinde "Yeni kesimlerde saydam nesne (cam, bardak)"** (açık/kapalı, hatırlanır):
  - Fotoğraftan ekleme, fotoğraf klibinden ve video klibinden kesme bu ayarla yapılır.
  - Videoda her karede uygulanır; renk ayrıştırması yapılmaz, yalnız saydamlık.
- **Test:**
  - Birim: yapay bardakta camın içi opaklığı %100 → %34; çay ve kenar tam; siyah zeminde camın içi karardı.
  - Uygulama: bardağın üstü opak olarak işaretlendiğinde cam modu opaklığı 255 → 46 (Saydamlık 90'da 23) yaptı; çay 254 kaldı. Fotoğraf arka planlı JPG indirildi.
  - Önceki fotoğraf ve video testleri tekrarlandı.
- **Sınır:** Camın arkasındaki arka plan, çevresindekinden çok farklıysa (camın arkasında ayrı bir nesne ya da gökyüzü parçası) o kısım kalır. Fotoğrafta **Sil** fırçasıyla giderilir; videoda fırça yok.

## 2.2 (06.11.2026): videoda kişi takibi editörde, arka plan bulanıklaştırmada yapay zekâ
- **Video editörü › video klip › Kişiyi kes:**
  - Video klipte de çalışır. Klibin kullanılan bölümü 10 kare/sn hızında kare kare kesilir.
  - İlk karedeki en büyük nesne izlenir. Takip yöntemi test sayfasıyla aynıdır: örtüşme, uzak parça eleme, yumuşatma, kenar hafif daraltma.
  - İlerleme ve kalan süre gösterilir. **İptal** edilirse o ana kadar işlenen kısım kullanılır; işlenmemiş kısımda kişi gösterilmez.
  - Maskeler projeyle saklanır (384×384, `studyo-nesne` veritabanında `_m`). Önizleme ve dışa aktarma modele ihtiyaç duymaz: her karede klibin canlı görüntüsü o anın maskesiyle kesilir.
  - Arkası varsayılan olarak aynı videonun bulanık hâlidir; Nesne panelinden fotoğraf da konabilir ya da kapatılabilir. Kişi taşınır, büyütülür, döndürülür.
  - En uzun 60 sn işlenir (600 kare).
  - Telefonda beklenen süre: kare başına ~1,1 sn (test sayfası ölçümü). 10 sn'lik klip yaklaşık 2 dakika sürer.
- **Fotoğraf editörü › Efektler › Akıllı bulanıklaştırma:**
  - "Ana nesneyi otomatik seç" artık yapay zekâ (ISNet) maskesiyle seçer. Eskiden renk, netlik ve yüz ipuçlarıyla tahmin ediyordu.
  - Seçim aynı biçimde kalır: fırçayla ekle/çıkar, karınca çizgisi, "Nerede bulanıklaşsın" seçenekleri.
  - "Nesneyi çerçevele" eski yolla çalışır. Yapay zekâ yüklenemezse eski yönteme döner.
- Test (sunucu, grafik birimi yok, deneme için 1 kare/sn):
  - 4 sn'lik videoda 5 kare 69 sn'de işlendi.
  - Önizlemede ve 1920×1080 dışa aktarmada nesne net, arkası aynı videonun bulanık hâli.
  - Veritabanı kaydı doğrulandı.
  - Fotoğrafta akıllı bulanıklaştırma: seçim yapay zekâ ile (%63 alan), saç kenarı net, arka plan bulanık.
- Sınır: video klipte izlenecek nesne seçilemiyor; ilk karedeki en büyük nesne alınıyor. Dokunarak seçme sonraki adım.
- Motor: `yz/motor.js`'e ortak `takipci` (video takibi) eklendi. Video editörü bunu kullanır.
- Kareden Videoya kopyasına kanca: nesne çizimine klibin kare kaynağı (`getSrc`) geçirilir; `__kv`'ye `klipKaynak` ve `klipAn` (klibin kaynak zamanı) eklendi.

## Video takip testi (06.11.2026): `yz/video.html`
**Adres:** https://aaskinkk-cloud.github.io/studyo/yz/video.html
- Amaç: videoda nesne takibini editöre eklemeden önce telefonda hızını ve kararlılığını ölçmek.
- Yöntem (gerçek model, kare kare):
  1. Her kare ISNet ile kesilir.
  2. İlk karede dokunulan nesne, sonraki karelerde önceki maskeyle örtüşen parçalar seçilerek izlenir.
  3. Nesne kaybolursa son bilinen yeri tutulur, geri gelince yeniden yakalanır.
  4. Küçük kare-kare farkları yumuşatılır (titreme azalır); büyük değişim (hareket) aynen alınır.
  5. Aradaki kareler komşu iki maskeden tamamlanır.
- Ayarlar: 5 / 10 / 15 kare/sn; ilk 5 / 10 / 20 sn.
- Ölçümler:
  - çalışan motor, kare başına süre, toplam süre,
  - 1 dakikalık video tahmini,
  - nesnenin bulunamadığı kare sayısı,
  - kareler arası kararlılık (IoU).
- Sonuç oynatılır; zemin dama / yeşil / siyah / maske / orijinal seçilebilir, yavaş oynatma var.
- Motor: `yz/motor.js`'e çok kareli `oturum` eklendi; model bir kez yüklenir, iş bitince kapatılır. Kesme fonksiyonu aynı yükleyiciyi kullanır.
- SAM 2.1 kullanılmadı: video bellek yapısı ve boyutuyla telefon tarayıcısında gerçekçi değil; bilgisayar ya da ücretli sunucu gerektirir.
- **Telefon ölçümü (06.11.2026, S25 Ultra, 1080×1920, 15 sn, 10 kare/sn):** grafik birimi; kare başına 1,1 sn; 101 kare 2 dk 21 sn; nesne kaybı 0/101; kararlılık %95. Kullanıcı gözlemi: kopma yok, ara sıra arka plan sızıyor.
- **Sızma düzeltmesi (aynı gün):**
  - Ara anlarda iki maske, kesişime yakın birleştirilir. Eski konumda yarı saydam iz kalmaz.
  - Boşalan yer hemen boşalır; yumuşatma yalnız iki karede de dolu olan yerlerde uygulanır.
  - Önceki maskeden çok uzaktaki parçalar (kişiye yapışık arka plan) atılır. Kare başına hareket payı yaklaşık %4 ekrandır. Sıçrayan yanlış eşleşmeler "kayıp" sayılır.
  - "Kenar: olduğu gibi / hafif daralt (varsayılan) / daralt" ayarı eklendi.
- Sunucu testi (grafik birimi yok): 4 karelik deneme videosunda kare başına 12,8 sn (işlemci), nesne kaybı 0/4, kararlılık %94. Telefonda grafik birimiyle çok daha hızlı olması beklenir; asıl ölçüm telefonda.

## 2.1 (06.11.2026): ⋯ menüsü panelin altında kalmıyor
- Video editöründe önizlemenin altındaki **⋯** (Diğer) menüsünde Klasik görünüm, Tema, Yeni video ve Basit mod var. Bu menü, bir bölüm paneli açıkken panelin arkasında kalıyordu.
- Neden: menü önizleme bölümünün içinde duruyordu ve o bölüm paneli üstte çiziyordu.
- Çözüm: menü sayfanın en üst katmanına taşındı. Konumu, düğmeleri ve davranışı aynı kaldı.
- Test: Klip paneli açıkken menüdeki 4 düğmenin de üstte olduğu doğrulandı.

## 2.0 (06.11.2026): talimattaki eksik küçük maddeler (kesme kalitesi ve kontroller)
Yapay zekâ talimatı madde madde yeniden denetlendi; takip, sanatsal geçişler ve saydam video dışındaki eksikler tamamlandı.
- **Ortak motor (`yz/motor.js`), fotoğraf ve video aynı işlevleri kullanır:**
  - `parcalar`: maskedeki ayrı nesneleri bulur. Kırıntılar elenir, en çok 8–12 nesne, büyükten küçüğe. Yumuşak kenar pikselleri en yakın nesneye katılır.
  - `incelt`: kenarı daraltır / genişletir ve yumuşatır.
  - `renkTemizle`: yarı saydam kenar piksellerinin rengini nesnenin kendi rengine çeker. Eski arka planın rengi yeni bir arka plan önünde hale ya da kontur bırakmaz.
  - Kesme sonucu (video Nesne) bu temizlikten geçer.
- **Fotoğraf editörü › Kes:**
  - **Kenar** aracı (4. araç): "Daralt ⟷ Genişlet" ve "Yumuşaklık". Daraltma arka plan kalıntısını yer, genişletme kesik kenarı geri verir. Geri alınabilir.
  - **Kenar rengini temizle** (açık gelir): kaydederken uygulanır.
  - **Karşılaştır** (üstte göz): basılı tutunca orijinal fotoğraf, bırakınca kesilmiş hâl.
  - Kaydet sayfasında **Ayrı nesneler (N)**: fotoğrafta birden çok nesne kaldıysa küçük resimleri görünür. Dokunulan nesne ayrı saydam PNG olarak iner; "Her nesneyi ayrı saydam PNG indir" ile hepsi iner.
- **Video editörü › Nesne:**
  - Fotoğrafta birden çok nesne bulunursa sorulur: **N ayrı katman** ya da **Tek katman**.
  - Ayrı katmanlar fotoğraftaki yerlerine göre dizilir. Her biri ayrı taşınır, büyütülür, döndürülür, zamanlanır.
  - **Geri al / İleri al** (panel başlığında, 30 adım): konum, boyut, açı, görünürlük, hareket, zaman, arka plan, gölge/ayna/gizle, ekleme ve silme. Sürükleme ve kaydırıcı hareketi tek adım sayılır.
  - Silinen nesnenin görüntüsü panel kapanınca veritabanından silinir; o zamana kadar geri alınabilir.
- **Test:**
  - Birim testi: iki kare ve bir kırıntı → iki nesne. Daraltma/genişletme piksel sayısı. Kenardaki yeşil taşma nesnenin rengine çekildi.
  - Fotoğraf: kenar daralt/genişlet/sıfır (piksel sayısı birebir geri geldi), geri al, karşılaştır, iki nesneli fotoğrafta 2 ayrı PNG ve tüm PNG.
  - Video: iki nesneli fotoğraftan "2 ayrı katman", hareket değiştir → geri al, sil → geri al → ileri al, panel kapanınca görüntü temizliği.
  - 1.9 testleri tekrarlandı; bütün sayfa betiklerinde sözdizimi hatası yok.
- **Hâlâ yok:**
  - Videoda takip.
  - Sanatsal geçişler.
  - Saydam video çıktısı.
  - Nesnelerin zaman çizelgesi satırı.
  - İnsan için özel matting modeli.
  - Kuş tüyü ve dal testleri: gerçek fotoğrafla yapılmadı.

## 1.9 (06.11.2026): kesilen nesnenin arkasına fotoğraf
- **Fotoğraf editörü › Kes › Bitti:**
  - Arka plan seçeneklerine **Fotoğraf** eklendi; telefondan bir fotoğraf seçilir. Tekrar dokununca "değiştir".
  - Seçilen fotoğraf çıktının tuvali olur (uzun kenar en çok 2048 px). Nesne onun üstüne konur.
  - Önizlemede nesne sürüklenir; iki parmakla ya da "Nesne boyu" kaydırıcısıyla (%20–250) büyütülür.
  - Asıl fotoğrafın altına değen nesne (insan, gövde) yeni fotoğrafın da altına oturur; havada kesik kenar kalmaz.
  - Bütün arka plan seçeneklerinde Kaydet sayfasında küçük bir **önizleme** var (çıktının aynısı).
  - Çıktı: JPG indir ya da Kitaplığa yeni fotoğraf olarak ekle.
- **Video editörü › Nesne:**
  - Her nesnede arka plan sırası: **Arka plan yok · Bulanık** (yalnız klipten kesilende) **· Arkaya fotoğraf**.
  - Seçilen fotoğraf ekranı doldurur (uzun kenar en çok 1920 px), nesnenin görünür olduğu süre boyunca arkasında durur. Girişte ve çıkışta yumuşak geçiş var.
  - Nesne silinince arka plan fotoğrafı da silinir.
- Düzeltme: Kaydet sayfası uzun olunca yukarıdan taşıyordu; artık kendi içinde kayar.
- Test:
  - Fotoğrafta arka fotoğraf seçme, sürükleme, boyut ve JPG indirme denendi.
  - Videoda arka fotoğraf seçme, kayıt (veritabanında `_af` görüntüsü), önizleme ve "Arka plan yok"a dönüş denendi.
  - Önceki kesme, nesne, kayıt ve yeniden açma testleri tekrarlandı.

## 1.8 (06.11.2026): fotoğraf editöründe yapay zekâ ile nesne kesme
- Fotoğraf editörünün araç çubuğunda yeni araç: **Kes** (Filtreler'in yanında).
- Kesilen görüntü **düzenlenmiş fotoğraftır**: ışık, renk, filtre ve kırpma dahil. Karanlık Oda'nın kendi tam çözünürlük çizimi kullanılır; uzun kenar en çok 2048 px.
- Kesme ayrı bir ekranda açılır:
  - **Dokun, seç:** tutmak istediğin nesneye dokun. Yalnız o nesne kalır, fotoğraftaki diğer ayrık parçalar silinir.
  - **Koru** (fırça): yanlışlıkla silinen yeri geri getirir.
  - **Sil** (fırça): kalmasın istediğin yeri kaldırır.
  - Fırça boyu %1–20 arası. "Yumuşak fırça" açıkken kenar geçişi yumuşak olur.
  - İki parmakla yakınlaştırma ve kaydırma; ince kenar işi için.
  - Geri al / İleri al (12 adım), ↺ yapay zekânın ilk sonucuna dönüş.
  - Zemin: Dama / Siyah / Beyaz / Yeşil. Kenar hatası farklı zeminde daha kolay görülür. "Maskeyi göster": siyah-beyaz maske.
- **Bitti → Kaydet:**
  - Arka plan: Saydam, Beyaz, Siyah, Bulanık (aynı fotoğrafın bulanık hâli) ya da Renk (renk seçici).
  - "Boşlukları kırp": nesnenin çevresi kırpılır (açık gelir).
  - **Saydam PNG indir** ya da **JPG indir**.
  - **Kitaplığa yeni fotoğraf olarak ekle:** sonuç yeni bir fotoğraf olarak açılır, Karanlık Oda araçlarıyla düzenlemeye devam edilir. Asıl fotoğraf ve düzenlemesi değişmez. Saydam seçiliyse saydam yerler beyaz olur.
- Geri tuşu önce Kaydet sayfasını, sonra kesme ekranını kapatır.
- Grafik birimi: kesme ekranı yalnız 2B tuval kullanır. Tam çözünürlük çizimi için açılan geçici grafik bağlamı, yapay zekâ başlamadan kapatılır. Model işi bitince bellekten çıkar.
- Kod: `kaynak/foto-nesne.js`. `yz/motor.js`'e tam boy maske seçeneği (`ham`) eklendi.
- Test (sunucuda, grafik birimi yok):
  - Kesme işlemciyle 19 sn sürdü (model indirme dahil).
  - Dokun-seç, sil fırçası, geri al (piksel sayısı birebir geri geldi) ve koru fırçası denendi.
  - Saydam PNG ve bulanık arka planlı JPG indirildi.
  - Kitaplığa ekleme sonrası yeni fotoğraf editörde açıldı.
  - Video Nesne aracının testleri tekrarlandı.
  - Bütün sayfa betiklerinin sözdizimi denetlendi.

## 1.7 (06.11.2026): seçili klipteki kişiyi kes
- Zaman çizelgesinde bir fotoğraf klibine dokununca açılan araç çubuğunda yeni düğme: **Kişiyi kes** (Düzenle'nin yanında). Aynı iş Nesne panelinde ✂ düğmesiyle de yapılır.
- Ne yapar:
  - Klibin fotoğrafındaki kişiyi ya da nesneyi yapay zekâ ile keser.
  - Klibin arkasını aynı fotoğrafın **bulanık hâliyle** doldurur. Dikey fotoğrafın çerçevesi ve kenar çizgileri kaybolur.
  - Kişi tam görünür: yükseklik ekranın %85'i, yatayda klipteki yerine yakın. Fotoğrafın altına değiyorsa ekranın altına oturur. Hafif gölge açık.
- Nesne **kendi klibine bağlıdır.** Klip taşınır, kısaltılır ya da uzatılırsa birlikte gider. Klip silinirse görünmez.
- Klip geçişlerinde yumuşakça belirir ve kaybolur.
- Nesne panelinde bu tür nesnede Başlangıç/Bitiş yerine **Bulanık arka plan** (aç/kapat) var. Kapatınca kişi klibin kendi görüntüsünün üstünde kalır.
- Sürükleme, iki parmakla boyut ve açı, Gölge, Ayna, Gizle, PNG kaydet, Sil: diğer nesnelerle aynı.
- Bir klipten bir kez kesilir. Yeniden kesmek için önce mevcut nesneyi sil.
- Video kliplerde çalışmaz; uyarı verir. Videoda kişiyi kare kare takip ederek kesme sonraki adım.
- Düzeltme: Stüdyo'nun `window.__kv` erişimi Kareden Videoya'nın kendi `__kv` nesnesinin üstüne yazılıyordu; artık birleştiriliyor.
- Test: iki fotoğraflı projede klip seçip kesme (işlemciyle 16–18 sn), önizleme karşılaştırması, 1920×1080 dışa aktarma (geçiş anı dahil). 1.6'nın serbest nesne, kayıt ve yeniden açma testleri tekrarlandı.

## 1.6 (06.11.2026): video editöründe yapay zekâ ile "Nesne" katmanı
- Video editörünün alt menüsünde yeni araç: **Nesne** (Metin'in yanında).
- **Fotoğraftan nesne kes ve ekle:**
  - Telefondan bir fotoğraf seçilir.
  - Yapay zekâ (ISNet) kişiyi ya da nesneyi arka planından ayırır, boş kenarları kırpar.
  - Sonuç videonun üstüne katman olarak konur. Örnek: dikey bir fotoğraftaki kişi yatay videoya.
- **Katman ayarları:**
  - Önizlemede sürükleyerek taşıma; ortaya gelince yapışır.
  - İki parmakla büyütme, küçültme ve döndürme.
  - Kaydırıcılar: Boyut, Açı, Görünürlük.
  - Gölge, Ayna (yatay çevirme), Ortala, Gizle (silmeden kapatma).
  - Giriş hareketi: Sabit, Belirerek, Kayarak (yakın kenardan), Yaklaşarak, Süzülerek. Hareketli girişlerde nesne bitişte yumuşakça kaybolur.
  - Zaman: Başlangıç ve Bitiş için "şu an" (zaman çizelgesindeki yer), Baştan, Kliplerin sonuna. Varsayılan: videonun başından kliplerin sonuna. Kapanış ekranının üstüne binmez.
  - Birden çok nesne eklenebilir.
  - PNG kaydet: kesilmiş nesne saydam arka planlı olarak indirilir.
  - Sil: iki dokunuşla.
- Nesne, klip ve geçişlerin üstünde, yazı, altyazı ve logonun altında çizilir. Önizleme ile dışa aktarılan video aynıdır.
- **Motor:** `yz/motor.js` (deneme sayfasıyla aynı model ve aynı önbellek; deneme sayfasında model indirildiyse yeniden inmez).
  - Önce grafik birimi, olmazsa işlemci.
  - Model yalnız ekleme sırasında yüklenir, sonra bellekten çıkar. Önizleme ve dışa aktarma modele ihtiyaç duymaz.
- **Kayıt:**
  - Katmanlar ve kesilmiş görüntüler ayrı bir veritabanında (`studyo-nesne`), proje kimliğine bağlı.
  - Kareden Videoya'nın kayıt biçimi değişmedi. Bu yüzden projeyi eski Kareden Videoya uygulamasında açarsan nesneler orada görünmez.
- **Cloudflare adresinde:** motor ve model GitHub adresinden yüklenir. Motor dosyası Cloudflare'in 25 MB sınırını aşıyor.
- **Kod:**
  - `kaynak/video-nesne.js`.
  - Kareden Videoya kopyasına 2 küçük kanca (`esitle.py`): çizim döngüsünde nesne çağrısı; nesne görünürken kare önbelleği kullanılmaz.
  - `window.__kv`'ye proje kimliği, oynatma konumu, kaydetme ve yenileme erişimi eklendi.
- **Test (sunucuda, grafik birimi yok):**
  - Ekleme, işlemciyle 15–22 sn sürdü; model indirme dahil.
  - Sürükleme, kayıt, projeyi kapatıp yeniden açınca geri gelme, başka araç açılınca panelin kapanması denendi.
  - 1920×1080 MP4 dışa aktarıldı. Karelerde nesne gölgesiyle görünüyor, ilk saniyede beliriyor, kapanış ekranında yok.
- **Henüz yok (sonraki adımlar):**
  - Videodaki hareketli nesneyi takip etme.
  - Nesne kenarından sanatsal geçişler.
  - Nesne katmanlarının zaman çizelgesinde ayrı satırı.
  - (Seçili fotoğraf klibinden kesme 1.7'de eklendi.)

## Yapay zekâ deneme sayfası (05.11.2026): `yz/`
**Adres:** https://aaskinkk-cloud.github.io/studyo/yz/
- Amaç: nesne kesme modelini telefonda gerçekten denemek (hız, kenar kalitesi), sonra editörlere eklemek. Ana sayfada bağlantısı yok; editörlere ve kitaplığa dokunmaz.
- Model seçimi (ölçüldü):
  - **ISNet (DIS, Apache-2.0):** asıl model. 1024×1024 girdi. Ağırlıklar fp16 olarak 88 MB (5 parça), tarayıcıda fp32'ye açılır; sonuç fp32 modelle aynı (ortalama alfa farkı 0,001).
  - **U²-Net küçük (Apache-2.0):** 5 MB, hızlı ama kenarları zayıf; karşılaştırma için.
  - BiRefNet (MIT) kenarda daha iyi ama elenmiş: en küçük sürümü bile 1024 girdide 6 GB'tan fazla bellek istedi (sunucuda bellek yetmedi). Telefonda çalışması gerçekçi değil.
  - RVM (GPL) ve RMBG-1.4 (ticari olmayan lisans) lisans yüzünden kullanılmadı.
- Motor: ONNX Runtime Web 1.30.0. Önce telefonun grafik birimi (WebGPU), olmazsa işlemci (WASM).
- Model yalnız "Fotoğraf seç"e basınca yüklenir, iş bitince bellekten çıkarılır. İndirilen model `yz-model-1` önbelleğinde saklanır; Stüdyo güncellemeleri onu silmez. Sayfadaki düğmeyle silinebilir.
- Önbellek (`sw.js`): `/yz/` altındaki dosyalar Stüdyo önbelleğine kopyalanmaz.
- Sunucu testi (grafik birimi yok, 2 çekirdek): işlemciyle kesme 12–13 sn. Tarayıcı sonucu Python'daki referansla aynı (ortalama alfa farkı 0,5 / 255). WebGPU yolu doğru çalışıyor; hızı ancak telefonda ölçülebilir.
- Cloudflare'e konmadı: motor dosyası 26,8 MB, Cloudflare'in dosya başına 25 MB sınırını aşıyor.

## 1.5 (05.11.2026): "Sarı Sonbahar" filtresi
- Fotoğraf editörü › Filtreler › **Lightroom tarzı** şeridinin sonunda yeni filtre: **Sarı Sonbahar**. Yeşil yaprakları altın sarısına, yerdeki yaprakları kızıl-kahveye çevirir; gölgeler hafif açık ve sıcak.
- Nasıl yapıldı: aynı fotoğrafın yeşil aslı ile senin altın düzenlemen piksel piksel eşlendi, aradaki renk dönüşümü 33×33×33 bir **3B LUT** olarak çıkarıldı. Karanlık Oda'nın HSL kaydırıcıları yeşili altına çeviremediği için (ton kaydırma −100'de bile yetmiyor) LUT kullanıldı.
- Yoğunluk kaydırıcısı ve "Nerede uygulansın" maskesi diğer filtrelerdeki gibi çalışır; filtre hazır ayara da kaydedilebilir.
- Filtrenin LUT verisi sayfanın içinde gömülü (`kaynak/foto-lut.js`); kitaplığa ya da veritabanına yazılmaz.
- Sınırlar:
  - Dönüşüm tek bir fotoğraftan öğrenildi. Başka orman ve yeşil sahnelerde benzer sonuç verir; o fotoğrafta bulunmayan renklerde (mavi gökyüzü, ten) etki daha tahminîdir.
  - Bu filtreyle düzenlenen fotoğrafı eski Karanlık Oda uygulamasında açarsan filtre orada görünmez; öbür ayarlar korunur.
- Test: önizleme, filtre küçük resmi ve tam çözünürlüklü dışa aktarma ayrı ayrı denendi. Dışa aktarılan görüntü ile LUT'un hesaplandığı referans arasındaki ortalama fark 5,2 (0–255 ölçeğinde).

## 1.4 (01.11.2026): ana sayfada Karanlık Oda kartı
- Kareden Videoya kartının üstünde mavi **Karanlık Oda** kartı: dokununca galeri açılmaz, doğrudan Karanlık Oda'nın kendi ana sayfası (kitaplık, hazır ayarlar, toplu düzenleme, haber, blog, logolar) açılır.
- "Fotoğraf araçları"ndaki "Kitaplık · hazır ayarlar" aynı işi yaptığı için kaldırıldı (6 araç, 3×2).
- Fotoğraf / Video kartları galeriyi açıp doğrudan editöre götürür; Karanlık Oda / Kareden Videoya kartları uygulamanın kendi ana sayfasını açar.

## 1.3 (01.11.2026): bölümler üstte simgeli sekmeler, altta yalnız seçilen bölüm (iki editörde de)
Amaç: panellerde aşağı doğru kaydırma olmasın, ekran sakin kalsın. Yalnız görünüm değişti; hiçbir araç, ayar, algoritma ya da kayıt değişmedi. Öğeler taşınmaz ve silinmez, yalnız gizlenip gösterilir.
- **Fotoğraf editörü:**
  - Her panelin bölümleri panel başlığında (✓'nin yanında) simgeli sekmeler oldu, örneğin Selfi: Kadraj · Kişi ve arka plan · Arka plan · Güzellik · Saç. Altta yalnız seçilen bölüm görünür.
  - "Menü bölümleri: Tümü açık / Tümü kapalı / Akordeon" seçimi artık gerekmediği için Stüdyo'da gizli.
- **Video editörü:**
  - 1. sıradaki simgeli bölümler zaten vardı.
  - 2. sıradaki ara başlıklara (Genel · Ek yazı 1 · Ek yazı 2, Çözünürlük · Kare hızı · Kalite …) simge eklendi.
- **İkisinde ortak:**
  - **3 ya da daha fazla kaydırıcı** olan yerlerde InShot "Ayarlama" düzeni: simgeli adlar sırası, altta tek kaydırıcı. Örnekler: Işık (Pozlama · Parlaklık · Kontrast …), Detay › İnce ayar, Selfi › Güzellik, Müzik › Şarkılar. Değiştirilmiş kaydırıcının adında turuncu nokta görünür.
  - **Ekrana sığmayan bölüm otomatik sayfalara bölünür.** Sayfalar üstte simgeli bir sırada, içindeki ilk ayarın adıyla. Örnek: Şablon › Başlık › Genel, yaklaşık 5 ekran boyundan 6 sayfaya indi. Sayfa sınırı panelin gerçek yüksekliğine göre hesaplanır; paneli büyütürsen sayfa sayısı azalır.
  - Açıklama notu, ait olduğu ayarla aynı sayfada kalır.
  - **Uzun ızgaralar yatay şerit oldu:** filtre küçük resimleri, yazı/imza şablonları, stil ve kapak önerileri, oran ve hazır seçenek grupları.
  - Seçtiğin bölüm, sayfa ve kaydırıcı hatırlanır.
- **Kolaj iptal edildi:** video modülünün ana ekranındaki "Kolaj · Yakında" kartı gösterilmiyor.
- Kod: `kaynak/sayfala.js` (ortak), `kaynak/foto-arayuz.js`, `kaynak/video-arayuz.js`.
- Test: iki editörün bütün panel, bölüm ve sayfaları tek tek açılıp ölçüldü (fotoğraf 87, video 87 durum). Kalan küçük kaydırmalar:
  - Eğri tuvali (14 px).
  - Klip › Sıra (klip şeridi ve katman listesi; uygulamanın kendi zaman çizelgesi, sayfalanmadı).
  - Birkaç yerde 2–11 px.

## Android uygulaması (APK) — 2.0 (01.11.2026): Chrome motoruyla (Trusted Web Activity)
**İndir:** https://github.com/aaskinkk-cloud/studyo/releases/download/android/studyo.apk

- **Neden değişti:** 1.x, sayfayı Android'in yerleşik tarayıcısıyla (WebView) gösteriyordu. Fotoğraf editöründe "Telefonun grafik birimi önizlemeyi durdurdu" hatası çıkıyordu (Karanlık Oda APK'sındaki sorunun aynısı). 2.0 sayfayı **telefondaki Chrome'un kendisiyle** açıyor; fotoğraf motoru Chrome'daki gibi çalışır.
- **Veriler Chrome'daki Stüdyo ile ortak:** aynı kitaplık, aynı taslaklar. Yedekle taşımaya gerek yok.
- Kalıcı tam ekran (sticky-immersive): tuşlar kaydırınca görünür, sonra gizlenir.
- Kaydetme ve dosya seçme Chrome'un kendisiyle yapılır; dosyalar İndirilenler'e iner.
- GitHub'daki her güncelleme kendiliğinden gelir; APK'yı yeniden kurmak gerekmez.
- **Doğrulama:** `https://aaskinkk-cloud.github.io/.well-known/assetlinks.json` (`aaskinkk-cloud.github.io` deposu). Bu dosya imza anahtarının parmak izini içerir; doğrulama yapılamazsa sayfa yine açılır ama üstte ince bir adres çubuğu görünür.
- **Gereken:** telefonda Chrome yüklü olmalı. Cloudflare yedeğine kendiliğinden geçiş bu sürümde yok; GitHub açılmazsa Cloudflare adresi Chrome'dan açılır.
- 1.x'in üstüne kurulur (aynı imza). 1.x'in kendi (WebView) içinde yaptığın projeler 2.0'da görünmez; varsa önce 1.x'te dışa aktar.
- Kaynak `android/` (android-browser-helper 2.5.0); APK'yı GitHub Actions derler.

## 1.1 (01.11.2026): fotoğraf editörü InShot düzeninde, fotoğraftan videoya geçiş
- **Fotoğraf editörü** (yalnız görünüm değişti; araçlar, paneller ve algoritmalar aynı):
  - Altta tek sıra, kaydırılabilir araç çubuğu: Otomatik, Kırp, Filtreler, Işık, Renk, HSL, Eğriler, Detay, Efektler, Selfi, Yazı·İmza, Katman, HDR, Rötuş, Fırça, Haber, Geçmiş, Kaydet. Kategori çubuğu kaldırıldı.
  - Fotoğraf açılınca önizleme tam boy. Araca dokununca panel açılır; başlığında araç adı ve **✓** var. ✓ paneli kapatır; Kırp, Rötuş ve Fırça'da kipten de çıkar, kırpma o anda kaydedilir.
  - Üst çubuk: ← · orijinal · geri al / ileri al · karşılaştır · bölünmüş görünüm · Basit · 🎬 · **Dışa Aktar**.
- **Bu fotoğrafla video yap** (🎬 üst çubukta ve Dışa Aktar panelinin başında):
  - Düzenlenmiş fotoğraf tam çözünürlükte JPG yapılır, düzenleme önce kitaplığa kaydedilir, ardından video editörü bu fotoğrafla açılır.
  - Geri tuşu yine ana sayfaya döner; arada fazladan adım kalmaz.
- Ana sayfa kartlarındaki başlıklar kısaldı (Fotoğraf / Video); iki satıra bölünmüyor.
- Görünüm katmanı ayrı bir dosyada: `kaynak/foto-arayuz.js`. Karanlık Oda'nın kodu değişmedi.

## 1.0 (01.11.2026): ilk sürüm
- **Ana sayfa:** Fotoğraf düzenle, Video düzenle, Kareden Videoya, Son çalışmalar, Fotoğraf araçları (Kamera, Toplu düzenle, Kitaplık · hazır ayarlar, Kabataş Haber, Hızlı haber, Bloğum, Logolar).
- **Alt menü:**
  - **Ana sayfa**
  - **Projelerim:** fotoğraf ve video projeleri birlikte; Tümü / Fotoğraf / Video / ★ Favoriler süzgeci.
  - **Taslaklar:** dışa aktarılmamış videolar ve düzenlemesi süren fotoğraflar.
  - **Ayarlar:** gece/gündüz teması, depolama, eski uygulamalara bağlantı.
- **Projeler:**
  - Dokununca açılır ve kaldığı yerden devam eder.
  - ✕ ile silinir (iki dokunuş). Video taslakları Kareden Videoya'nın kendi silme işleviyle silinir, artık dosyalar da temizlenir.
- **Geri tuşu:** önce uygulamanın içinde bir adım geri gider (editör → kitaplık / taslaklar), sonra Stüdyo ana sayfasına döner.
- **Tema:** Stüdyo'da seçilen gece/gündüz, fotoğraf ve video ekranlarına da uygulanır.

## Nasıl çalışır (özellik kaybı olmaması için)
- `foto/` = Karanlık Oda'nın, `video/` = Kareden Videoya'nın **değiştirilmemiş** kopyası. Hiçbir araç, algoritma ya da kayıt biçimi yeniden yazılmadı. Kopyalara yalnız şu küçük eklemeler yapılır (`kaynak/esitle.py`):
  1. `window.STUDYO=1` bayrağı.
  2. Uygulamanın kendi önbellek (service worker) kaydı Stüdyo içinde atlanır; önbelleği Stüdyo yönetir.
  3. Karanlık Oda'nın GitHub → Cloudflare yönlendirmesi Stüdyo içinde atlanır.
  4. Kareden Videoya'da proje açma/silme işlevlerine dışarıdan erişim (`window.__kv`).
  5. Sayfa sonunda **Stüdyo köprüsü** (`kaynak/kopru.js`): tema, seçilen dosyaları uygulamanın kendi dosya seçicisine verme, proje açma, geri tuşu, "‹ Stüdyo" düğmesi.
  6. Fotoğraf modülüne yerleşik LUT filtreleri (`kaynak/foto-lut.js`, 1.5: Sarı Sonbahar).
- Ana sayfada seçilen dosyalar uygulamanın kendi seçicisine verilir. Böylece içe aktarma da her zamanki yoldan geçer (birden çok fotoğraf → toplu düzenleme).
- Aynı anda yalnız bir modül açık tutulur, ana sayfaya dönünce bellekten çıkar.

## Veriler
- Stüdyo, eski uygulamalarla **aynı adreste** durur: GitHub'da `aaskinkk-cloud.github.io`, Cloudflare'de `ahmet-uygulamalar.pages.dev`.
- Bu yüzden fotoğraf kitaplığı (`karanlik-oda` veritabanı) ve video taslakları (`kareden-videoya` veritabanı) eski uygulamalarla **ortaktır**. Hiçbir şey taşınmaz ya da kopyalanmaz; birinde yaptığın değişiklik diğerinde de görünür.
- Stüdyo ana sayfası bu veritabanlarını yalnız okur. Veritabanı yoksa boş bir tane oluşturmaz.
- Android uygulamaları (APK) kendi ayrı verisini tutar.

## Eski uygulamalar
Karanlık Oda (`/karanlik-oda/`) ve Kareden Videoya (`/kareden-videoya/`) olduğu gibi, ayrı uygulama olarak çalışmaya devam eder. Stüdyo onların dosyalarına yazmaz.

## Güncelleme (eski uygulamalarda yapılan değişiklikleri Stüdyo'ya almak)
```
python3 kaynak/esitle.py <karanlik-oda klasörü> <kareden-videoya klasörü> . <sürüm> <tarih>
```
Betik, beklenen yerler değişmişse hata verip durur; yarım ya da bozuk kopya üretmez.

## Geliştirme kuralı
Eski iki uygulama dondurulmuştur (Karanlık Oda 6.67, Kareden Videoya 9.15). Yeni geliştirmeler yalnız Stüdyo'da yapılır. Kayıt biçimine yalnız ekleme yapılır, var olan alanlar değiştirilmez; böylece eski uygulamalar aynı projeleri açmaya devam eder.

## Durum
Kolaj iptal edildi. Yapay zekâ: videoya nesne yerleştirme (1.6), klipten kişi kesme (1.7), fotoğraf editöründe kesme (1.8) tamam. Sırada: videoda hareketli kişiyi takip, sonra nesne kenarından sanatsal geçişler.
