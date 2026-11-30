/* ===== 2.29–2.30 STÜDYO · Karanlık Oda ana ekranı = yerel video Stüdyo ana ekranının (Ana.kt) aynısı =====
   2.30: tek taslak listesi (Son çalışmalarım | ★ Favoriler; 2.31: 3 satır + altta simgeli Tamamını göster / Gizle), alttaki kitaplık yalnız ⋯ › Hazır ayarlarım için,
   "Galeriden seç" gizli (= Yeni fotoğraf), bölüm başlıkları katlanır, Ayarlar ve sürümler en altta.
   Başlık şeridi "Karanlık Oda / Fotoğraf düzenleyici · web" + ⋯ menü (kitaplık, ayarlar, tema, görünüm, sürümler) ·
   sarı "Yeni fotoğraf" + "Video" kartı (dokun = yerel Stüdyo'nun taslak ekranı) · yapışkan "Son çalışmalarım" + Tümü ·
   satır kartları (küçük resim, ad, boyut, tarih, ⋮ = kitaplığın kendi menüsü). Varsayılan görünüm budur.
   2.28 "video düzeni" (logo, büyük başlık, alt gezinme) pasif seçenek olarak durur. */
/* ===== 2.28 STÜDYO · Karanlık Oda ana ekranı — yerel video Stüdyo ana ekranının düzeni =====
   Logo + KARANLIK ODA + tema · büyük başlık · iki kart (Fotoğraf mavi · Video turuncu) · geniş "Video taslaklarım" kartı ·
   "Son çalışmalar" yatay kartlar · alt gezinme (Ana sayfa · Kitaplık · Video · Ayarlar) · en altta sürümler.
   Video kartı / gezinmesi her durumda yerel Stüdyo'nun taslak ekranına döner (Android); yerel yoksa web Kareden Videoya.
   Görünümler: ⚙ Ayarlar › "Ana ekran görünümü" → Stüdyo düzeni (2.29, varsayılan) · Mavi-turuncu (2.28) · 2.26 kartları · Önceki ana ekran.
   2.28 KÖK NEDEN (yeni blok telefonda görünmüyordu): #home bir flex sütunu; 2.27'de .home-wrap'e verilen overflow-x:hidden onun
   en küçük yüksekliğini 0 yaptı, ekran boyuna sıkıştı; içindeki blok (overflow:hidden) de ezilip çizgiye döndü. Şimdi ikisi flex:none. */
(function(){
  if (window.__fAna) return; window.__fAna = 1;
  var GOR = 'studyo.fAnaGor', ESKI = 'studyo.fAnaEski';
  /* 2.41 (Ahmet'in isteği, deneme): tek ana ekran — Stüdyo düzeni. Diğer görünümler menüden kaldırıldı (kod duruyor). */
  function gor(){ return 'yerel'; }
  var css = document.createElement('style');
  css.textContent =
    '#home .home-wrap{flex:none}.fa-blok,.fv-blok{flex:none}' +
    /* --- 2.29 yerel Stüdyo ana ekranı (Ana.kt; renkler Tema.kt gece/gündüz) --- */
    ':root{--fk-zemin:#F2F5F8;--fk-kart:#fff;--fk-kart2:#E6ECF1;--fk-cizgi:#C5D1DB;--fk-yazi:#15212C;--fk-soluk:#5A6E80;--fk-sari:#E8C860;--fk-ink:#1B1204;--fk-turkuaz:#0E9FAD}' +
    '[data-theme="dark"]{--fk-zemin:#121A21;--fk-kart:#1B2833;--fk-kart2:#243444;--fk-cizgi:#2E4153;--fk-yazi:#E6EDF3;--fk-soluk:#8AA0B2;--fk-turkuaz:#2EC5D3}' +
    /* 2.36: üst sistem çubuğu / kamera bölgesi başlık şeridinin renginde (ayrı siyah şerit yok) */
    'html:has(body.fk-acik #home:not([hidden])){background:var(--fk-kart)}' +
    'body.fk-acik #home{background:var(--fk-zemin);overflow-x:hidden}body.fk-acik #home .home-top{display:none}body.fk-acik #home .home-wrap{padding-top:0}' +
    'body.fk-acik:not(.fa-kit) #libBody,body.fk-acik:not(.fa-kit) #home .sec-head:has(#libTabs){display:none}' +
    '.fk-blok{color:var(--fk-yazi);min-width:0}' +
    '.fk-ust{position:relative;display:flex;align-items:center;margin:0 -16px;padding:10px 4px 10px 16px;background:var(--fk-kart)}' +
    '.fk-ust>div{flex:1;min-width:0}.fk-ust h1{margin:0;font-size:22px;line-height:1.25;font-weight:700}.fk-ust p{margin:2px 0 0;font-size:12px;color:var(--fk-soluk);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}' +
    '.fk-uc{flex:none;width:52px;height:48px;border:0;background:none;color:var(--fk-yazi);font:24px/1 var(--f-ui,system-ui,sans-serif);letter-spacing:1px;cursor:pointer;border-radius:12px}' +
    '.fk-menu{position:absolute;right:10px;top:calc(100% - 6px);z-index:30;min-width:240px;max-width:calc(100vw - 20px);background:var(--fk-kart2);border-radius:12px;box-shadow:0 10px 30px rgba(0,0,0,.35);padding:6px 0}' +
    '.fk-menu button{display:block;width:100%;border:0;background:none;color:var(--fk-yazi);text-align:left;font:14px/1.3 var(--f-ui,system-ui,sans-serif);padding:12px 18px;cursor:pointer}.fk-menu button:active{background:rgba(128,140,150,.18)}' +
    '.fk-menu .fk-sur{padding:10px 18px 8px;border-top:1px solid var(--fk-cizgi);margin-top:4px;font-size:12px;line-height:1.55;color:var(--fk-soluk)}' +
    '.fk-kartlar{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px;margin-top:14px}' +
    '.fk-k{height:108px;border:0;border-radius:16px;padding:14px;text-align:left;display:flex;flex-direction:column;justify-content:space-between;cursor:pointer;font:inherit;min-width:0}' +
    /* 2.39: video ana ekranı gibi — Yeni fotoğraf kartı, Son çalışmalarım ve Seç tema rengiyle birlikte (varsayılan sarı) */
    '.fk-yeni{background:var(--fk-vurgu,#F2C94C);color:var(--fk-vurgu-m,#1B1204)}.fk-yeni em{font:700 28px/1 var(--f-ui,system-ui,sans-serif);font-style:normal}.fk-yeni b{font-size:17px}' +
    '.fk-vid{background:var(--fk-kart2);color:var(--fk-yazi)}.fk-vid svg{color:var(--fk-turkuaz);fill:none;stroke:currentColor;stroke-width:1.9;stroke-linecap:round;stroke-linejoin:round}' +
    '.fk-vid b{display:block;font-size:17px}.fk-vid small{display:block;font-size:12px;color:var(--fk-soluk);margin-top:2px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}' +
    '.fk-sb{position:sticky;top:0;z-index:3;background:var(--fk-zemin);display:flex;align-items:center;gap:8px;margin-top:10px;padding:12px 0 8px;border-bottom:.6px solid var(--fk-cizgi)}' +
    '.fk-sb h2{flex:1;margin:0;font-size:16px;font-weight:700}' +
    '.fk-sb button{height:34px;padding:0 15px;border-radius:17px;border:1px solid var(--fk-vurgu,#F2C94C);background:none;color:var(--fk-vurgu,#F2C94C);font:13px var(--f-ui,system-ui,sans-serif);cursor:pointer}' +

    '.fk-liste{display:flex;flex-direction:column;gap:10px;margin-top:10px}' +
    '.fk-r{display:flex;align-items:center;gap:12px;padding:10px;border-radius:14px;background:var(--fk-kart);cursor:pointer;-webkit-touch-callout:none;-webkit-user-select:none;user-select:none}' +
    '.fk-r img{pointer-events:none;-webkit-user-drag:none}' +
    '.fk-r img,.fk-r .fk-bosr{width:96px;height:54px;border-radius:10px;object-fit:cover;flex:none;background:var(--fk-kart2)}' +
    '.fk-r>div{flex:1;min-width:0;display:flex;flex-direction:column;gap:2px}' +
    '.fk-r b{font-size:15px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.fk-r span{font-size:12px;color:var(--fk-soluk);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.fk-r small{font-size:11.5px;color:var(--fk-soluk);opacity:.8}' +
    '.fk-r>button{flex:none;width:34px;height:34px;border:0;border-radius:50%;background:none;color:var(--fk-soluk);font:700 18px/1 var(--f-ui,system-ui,sans-serif);cursor:pointer}' +
    /* 2.31: liste altında simgeli Tamamını göster / Gizle */
    '.fk-gg{display:flex;align-items:center;justify-content:center;gap:8px;width:100%;height:44px;margin-top:2px;border:1px solid var(--fk-cizgi);border-radius:14px;background:var(--fk-kart);color:var(--fk-yazi);font:600 14px var(--f-ui,system-ui,sans-serif);cursor:pointer}' +
    '.fk-gg svg{width:18px;height:18px;fill:none;stroke:var(--fk-vurgu,#FF7A59);stroke-width:2.2;stroke-linecap:round;stroke-linejoin:round;transition:transform .2s}.fk-gg.ac svg{transform:rotate(180deg)}' +
    '.fk-gg small{font-size:12px;color:var(--fk-soluk);font-weight:500}.fk-gg:active{background:var(--fk-kart2)}' +
    '.fk-bos{font-size:13px;color:var(--fk-soluk);margin:10px 0 0}' +
    '.fk-diger{font-size:12px;letter-spacing:2px;color:var(--fk-soluk);margin:28px 0 0;font-weight:700}' +
    /* 2.30 çeki düzen: tek taslak listesi (alttaki kitaplık yalnız Hazır ayarlarım için açılır), "Galeriden seç" = Yeni fotoğraf (gizli),
       bölüm başlıkları katlanır, Ayarlar ve sürümler en altta */
    '.fk-hap{display:flex;gap:6px;flex:1;min-width:0;overflow-x:auto;scrollbar-width:none}.fk-hap::-webkit-scrollbar{display:none}' +
    '.fk-sb .fk-hap button{flex:none;height:34px;padding:0 12px;border-radius:17px;border:1px solid var(--fk-cizgi);background:none;color:var(--fk-yazi);font:600 13.5px var(--f-ui,system-ui,sans-serif);cursor:pointer}' +
    '.fk-sb .fk-hap button.on{background:var(--fk-vurgu,#FF7A59);border-color:var(--fk-vurgu,#FF7A59);color:var(--fk-vurgu-m,#1B1204)}' +
    /* 2.37: "Son çalışmalarım" hapı her zaman sarı; çoklu seçim, favori yıldızı, renk alanı */

    '.fk-secb{flex:none;height:34px;padding:0 14px;border-radius:17px;border:1px solid var(--fk-vurgu,#FF7A59);background:none;color:var(--fk-vurgu,#FF7A59);font:600 13px var(--f-ui,system-ui,sans-serif);cursor:pointer}' +
    '.fk-secbar{display:flex;align-items:center;gap:6px;flex-wrap:wrap;margin-top:10px}.fk-secbar b{flex:1 0 100%;font-size:15px}' +
    '.fk-secbar button{flex:1;min-width:0;height:40px;border-radius:12px;border:1px solid var(--fk-cizgi);background:var(--fk-kart);color:var(--fk-yazi);font:600 13px var(--f-ui,system-ui,sans-serif);cursor:pointer;white-space:nowrap}' +
    '.fk-secbar button.sil{border-color:#EF5350;color:#EF5350}.fk-secbar button:disabled{opacity:.4}' +
    '.fk-r .fk-tik{flex:none;width:24px;height:24px;border-radius:50%;border:1.5px solid var(--fk-soluk);display:grid;place-items:center;font:700 14px/1 var(--f-ui,system-ui);color:var(--fk-vurgu-m,#1B1204)}' +
    '.fk-r.secili{outline:1.5px solid var(--fk-vurgu,#FF7A59);background:color-mix(in srgb,var(--fk-vurgu,#FF7A59) 12%,var(--fk-kart))}.fk-r.secili .fk-tik{background:var(--fk-vurgu,#FF7A59);border-color:var(--fk-vurgu,#FF7A59)}' +
    '.fk-r .fk-yildiz{color:var(--fk-soluk);font-size:19px}.fk-r .fk-yildiz.on{color:var(--fk-sari)}' +
    '.fk-renk{padding:10px 18px 12px;border-bottom:1px solid var(--fk-cizgi);margin-bottom:4px}.fk-renk small{display:block;font-size:12px;color:var(--fk-soluk);margin-bottom:8px}' +
    '.fk-renk div{display:flex;gap:8px;flex-wrap:wrap}.fk-renk button{width:28px;height:28px;padding:0;border-radius:50%;border:0;cursor:pointer;display:grid;place-items:center;font:700 13px/1 var(--f-ui,system-ui)}' +
    '.fk-renk button.on{box-shadow:0 0 0 2.5px var(--fk-yazi)}' +
    '#ayarKutu .fk-renk{padding:10px 4px 12px}' +
    'body.fk-acik #libTabs button:not([data-t="presets"]){display:none}' +
    'body.fk-acik #home .actions>label.act.primary{position:absolute!important;width:1px!important;height:1px!important;min-height:0!important;padding:0!important;overflow:hidden!important;clip:rect(0 0 0 0)!important;opacity:0!important;border:0!important}' +
    'body.fk-acik #home .grp-et{display:flex;align-items:center;justify-content:space-between;cursor:pointer;padding:10px 2px;margin:0;border-bottom:1px solid var(--fk-cizgi);-webkit-tap-highlight-color:transparent;user-select:none}' +
    'body.fk-acik #home .grp-et::after{content:"⌄";font-size:16px;line-height:1;transition:transform .15s}body.fk-acik #home .grp-et.fk-kapali::after{transform:rotate(-90deg)}' +
    'body.fk-acik #home .grp-et.fk-kapali+.actions{display:none!important}' +
    'body.fk-acik #ayarKutu{order:90}body.fk-acik #home .ko-surum{order:99}' +
    /* --- 2.40 Karanlık Oda düzeni (yerel video ana ekranının "Karanlık Oda teması"yla aynı; renkler Tema.kt kor) --- */
    ':root.fkk,:root.fkk[data-theme]{--fk-zemin:#0F1213;--fk-kart:#171B1D;--fk-kart2:#21262A;--fk-cizgi:#2D3337;--fk-yazi:#E8E6E0;--fk-soluk:#8A939A;' +
      '--bg:#0f1213;--surface:#171b1d;--surface-2:#21262a;--line:#2d3337;--text:#e8e6e0;--muted:#8a939a;--stage:#090b0c;color-scheme:dark}' +
    'html.fkk:has(body.fk-acik #home:not([hidden])){background:var(--fk-zemin)}' +
    'body.fkk-acik #home .home-wrap{padding-top:14px}' +
    '.fkk-bas{order:-3;display:flex;align-items:center;gap:12px;color:var(--fk-yazi);min-width:0}' +
    '.fkk-lamba{flex:none;width:22px;height:22px;margin:0 6px;border-radius:50%;background:var(--fk-vurgu,#F2C94C);box-shadow:0 0 0 7px color-mix(in srgb,var(--fk-vurgu,#F2C94C) 18%,transparent),0 0 22px color-mix(in srgb,var(--fk-vurgu,#F2C94C) 55%,transparent)}' +
    '.fkk-bas>div{min-width:0}.fkk-bas h1{margin:0;font:800 30px/1.1 var(--f-disp,var(--f-ui));letter-spacing:-.5px}' +
    '.fkk-bas p{margin:4px 0 0;font-size:12.5px;color:var(--fk-soluk);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}' +
    'body.fkk-acik #ayarKutu{order:-2!important;border:1px solid var(--fk-cizgi);border-radius:18px;background:var(--fk-kart);padding:0 14px}' +
    'body.fkk-acik #ayarKutu>summary{padding:16px 2px;font-weight:700}' +
    'body.fkk-acik .fk-blok.fkk{order:-1}' +
    '.fkk .fkk-yeni{width:100%;border:0;border-radius:26px;padding:20px 22px;text-align:left;cursor:pointer;font:inherit;background:var(--fk-vurgu,#F2C94C);color:var(--fk-vurgu-m,#1B1204);box-shadow:0 10px 26px color-mix(in srgb,var(--fk-vurgu,#F2C94C) 28%,transparent)}' +
    '.fkk .fkk-ik{width:54px;height:54px;border-radius:16px;display:grid;place-items:center;margin-bottom:18px}' +
    '.fkk .fkk-yeni .fkk-ik{background:rgba(0,0,0,.1)}.fkk .fkk-yeni b{display:block;font-size:24px;font-weight:700}.fkk .fkk-yeni span{display:block;margin-top:4px;font-size:15px;line-height:1.35;opacity:.85}' +
    '.fkk .fkk-ikili{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;margin-top:12px}' +
    '.fkk .fkk-k{min-width:0;border:1px solid var(--fk-cizgi);border-radius:26px;background:var(--fk-kart);color:var(--fk-yazi);padding:20px;text-align:left;cursor:pointer;font:inherit}' +
    '.fkk .fkk-k .fkk-ik{background:color-mix(in srgb,var(--fk-vurgu,#F2C94C) 16%,transparent);color:var(--fk-vurgu,#F2C94C)}' +
    '.fkk .fkk-k b{display:block;font-size:20px;font-weight:700}.fkk .fkk-k span{display:block;margin-top:4px;font-size:14px;line-height:1.35;color:var(--fk-soluk)}' +
    '.fkk svg{fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;stroke-linejoin:round}' +
    '.fkk .fkk-k svg{color:inherit}' +
    '.fkk .fk-sb{margin-top:18px;border-bottom:0}' +
    '.fkk .fk-hap{flex:0 1 auto;background:var(--fk-kart2);border-radius:999px;padding:4px;gap:4px}' +
    '.fkk .fk-sb .fk-hap button{border:0!important;background:none!important;color:var(--fk-soluk)!important;font-weight:500}' +
    '.fkk .fk-sb .fk-hap button.on{background:var(--fk-kart)!important;color:var(--fk-yazi)!important;font-weight:600}' +
    '.fkk .fk-sb .fk-secb{margin-left:auto}' +
    '.fkk .fk-r{border:1px solid var(--fk-cizgi);border-radius:18px}.fkk .fk-r img,.fkk .fk-r .fk-bosr{width:128px;height:72px;border-radius:11px}' +
    /* --- 2.28 video düzeni (renkler yerel Stüdyo AS ile aynı) --- */
    ':root{--fv-zemin:#F3F5F7;--fv-kart:#fff;--fv-kart2:#EEF1F4;--fv-cizgi:#DFE4E8;--fv-yazi:#141A1F;--fv-soluk:#5F6C75;--fv-vurgu:#E8681C;--fv-vurgu2:#F39A4C;--fv-alt:#fff;--fv-mavi:#5AA9FF}' +
    '[data-theme="dark"]{--fv-zemin:#121A21;--fv-kart:#1F2B35;--fv-kart2:#283844;--fv-cizgi:#2F3F4B;--fv-yazi:#EEF2F5;--fv-soluk:#93A3AE;--fv-vurgu:#FF8A3D;--fv-vurgu2:#FFB26B;--fv-alt:#0E151B}' +
    'body.fv-acik #home{background:var(--fv-zemin);overflow-x:hidden}body.fv-acik #home .home-top{display:none}body.fv-acik #home .home-wrap{padding-bottom:104px}' +
    'body.fa-dog #home .home-wrap>.studyo-ev{display:none}' +
    'body.fv-acik:not(.fa-kit) #libBody,body.fv-acik:not(.fa-kit) #home .sec-head:has(#libTabs){display:none}' +
    '.fv-blok{color:var(--fv-yazi);min-width:0}.fv-blok svg,.fv-nav svg{fill:none;stroke:currentColor;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round}' +
    '.fv-ust{display:flex;align-items:center;gap:14px;margin:4px 0 0}.fv-logo{width:44px;height:44px;border-radius:13px;flex:none;object-fit:cover}' +
    '.fv-ad{flex:1;min-width:0;font-size:18px;font-weight:800;letter-spacing:.18em;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}' +
    '.fv-ust #themeBtn{flex:none;width:52px;height:52px;border-radius:50%;background:var(--fv-kart);border:1px solid var(--fv-cizgi);color:var(--fv-yazi);display:grid;place-items:center}' +
    '.fv-bas{margin:26px 0 20px}.fv-bas h1{margin:0;font-size:34px;line-height:38px;font-weight:800;letter-spacing:-.02em}.fv-bas p{margin:8px 0 0;font-size:16px;color:var(--fv-soluk)}' +
    '.fv-kartlar{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px}' +
    '.fv-kk{position:relative;overflow:hidden;min-height:220px;border-radius:26px;background:var(--fv-kart);border:1px solid var(--fv-cizgi);color:var(--fv-yazi);padding:22px 16px 22px 20px;text-align:left;display:flex;flex-direction:column;cursor:pointer;font:inherit}' +
    '.fv-kk::after{content:"";position:absolute;right:-36px;top:-36px;width:130px;height:130px;border-radius:50%;background:var(--t);opacity:.12}' +
    '.fv-ik{width:66px;height:66px;border-radius:20px;display:grid;place-items:center;flex:none;position:relative}.fv-kk .fv-ik::before{content:"";position:absolute;inset:0;border-radius:20px;background:var(--t);opacity:.16}' +
    '.fv-kk .fv-ik svg{color:var(--t);position:relative}.fv-kk b{margin-top:auto;padding-top:18px;font-size:22px;font-weight:700}.fv-kk span{margin-top:6px;font-size:15px;line-height:20px;color:var(--fv-soluk)}' +
    '.fv-gk{margin-top:16px;width:100%;display:flex;align-items:center;gap:18px;border:0;border-radius:26px;padding:22px;text-align:left;cursor:pointer;font:inherit;background:linear-gradient(135deg,var(--fv-vurgu2),var(--fv-vurgu));color:#1B0F05;box-shadow:0 8px 22px rgba(232,104,28,.3)}' +
    '.fv-gk .fv-ik{background:rgba(255,255,255,.3)}.fv-gk>div:not(.fv-ik){flex:1;min-width:0}.fv-gk b{display:block;font-size:22px;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.fv-gk span{display:block;margin-top:3px;font-size:15px;line-height:21px;opacity:.85}' +
    '.fv-sb{display:flex;align-items:center;margin:28px 0 12px}.fv-sb h2{flex:1;margin:0;font-size:21px;font-weight:700}.fv-sb button{border:0;background:none;color:var(--fv-vurgu);font:600 16px/1 var(--f-ui,system-ui,sans-serif);padding:4px;cursor:pointer}' +
    '.fv-sira{display:flex;gap:12px;overflow-x:auto;margin:0 -16px;padding:0 16px 4px;scrollbar-width:none;touch-action:pan-x pan-y}.fv-sira::-webkit-scrollbar{display:none}' +
    '.fv-pk{flex:none;width:150px;border:0;background:none;padding:0;text-align:left;color:var(--fv-yazi);cursor:pointer;font:inherit}' +
    '.fv-pk i{display:block;width:150px;height:190px;border-radius:18px;background:var(--fv-kart2) center/cover no-repeat;border:1px solid var(--fv-cizgi)}' +
    '.fv-pk b{display:block;margin-top:7px;font-size:14px;font-weight:400;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.fv-pk small{font-size:12.5px;color:var(--fv-soluk)}' +
    '.fv-bos{border:1.5px solid var(--fv-cizgi);border-radius:18px;padding:18px;text-align:center;font-size:14px;color:var(--fv-soluk)}' +
    '.fv-diger{font-size:12px;letter-spacing:2px;color:var(--fv-soluk);margin:30px 0 0;font-weight:700}' +
    '.fv-nav{position:fixed;left:0;right:0;bottom:0;z-index:40;display:flex;padding:6px 6px calc(6px + env(safe-area-inset-bottom,0px));background:var(--fv-alt);border-top:.8px solid var(--fv-cizgi)}' +
    '.fv-nav button{flex:1;border:0;background:none;border-radius:14px;padding:6px 0;display:flex;flex-direction:column;align-items:center;gap:4px;color:var(--fv-soluk);font:600 12.5px/1 var(--f-ui,system-ui,sans-serif);cursor:pointer}' +
    '.fv-nav button.on{color:var(--fv-yazi);font-weight:700}.fv-nav button.on svg{color:var(--fv-vurgu)}' +
    '.ko-surum{font-size:12px;line-height:1.6;color:var(--muted,#8a96a0);text-align:center;margin:8px 0 0;padding-top:12px;border-top:1px solid rgba(128,140,150,.25)}' +
    /* --- 2.26 kart düzeni (seçenek) --- */
    '.fa-blok{max-width:100%;min-width:0;overflow:hidden}' +
    '.fa-ust{display:flex;align-items:flex-start;justify-content:space-between;gap:10px;margin:4px 0 18px}.fa-ust>div:first-child{min-width:0;flex:1}' +
    '.fa-ust h1{margin:0;font-size:26px;line-height:1.1;font-weight:800;letter-spacing:-.5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}' +
    '.fa-sag{flex:none}.fa-sag .icon-btn{flex:none}' +
    '.fa-ust p{margin:6px 0 0;font-size:13px;color:var(--muted)}' +
    '.fa-vid{flex:none;display:inline-flex;align-items:center;gap:6px;height:40px;padding:0 14px;border-radius:20px;border:1px solid rgba(128,140,150,.35);background:rgba(128,140,150,.12);color:inherit;font:600 13px/1 var(--f-ui,system-ui,sans-serif);cursor:pointer}' +
    '.fa-vid svg,.fa-kart svg{fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;stroke-linejoin:round}' +
    '.fa-kartlar{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;margin-bottom:22px}' +
    '.fa-kart{min-width:0;overflow:hidden;min-height:128px;border:0;border-radius:22px;padding:18px;text-align:left;display:flex;flex-direction:column;justify-content:space-between;cursor:pointer;font:inherit}' +
    '.fa-yeni{background:#E8C860;color:#141414}.fa-yeni b{font-size:19px}' +
    '.fa-video{background:var(--surface-2,#26323f);color:inherit}.fa-video b{font-size:17px}.fa-video small{color:var(--muted);font-size:12px;margin-top:4px;display:block}' +
    '.fa-bas{display:flex;align-items:center;justify-content:space-between;margin:0 0 10px;padding-bottom:10px;border-bottom:1px solid rgba(128,140,150,.25)}' +
    '.fa-bas h2{margin:0;font-size:17px}.fa-bas button{height:34px;padding:0 14px;border-radius:17px;border:1px solid #c9a94a;background:none;color:#e0c25e;font:13px var(--f-ui,system-ui,sans-serif);cursor:pointer}' +
    '.fa-liste{display:flex;flex-direction:column;gap:10px;margin-bottom:26px}' +
    '.fa-satir{display:flex;gap:14px;align-items:center;padding:12px;border-radius:18px;background:var(--surface,#1b2833);border:0;color:inherit;text-align:left;cursor:pointer;font:inherit;width:100%}' +
    '.fa-satir img,.fa-satir .fa-bos{width:104px;height:62px;border-radius:12px;object-fit:cover;flex:none;background:var(--stage,#000)}' +
    '.fa-satir b{display:block;font-size:15px;margin-bottom:4px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}' +
    '.fa-satir span{display:block;font-size:12px;color:var(--muted)}' +
    '.fa-not{font-size:13px;color:var(--muted);margin:0 0 22px}' +
    '.fa-diger{font-size:12px;letter-spacing:2px;color:var(--muted);margin:6px 0 10px;font-weight:700}' +
    'body.fa-acik #home .home-top{display:none}' +
    'body.fa-acik:not(.fa-kit) #libBody,body.fa-acik:not(.fa-kit) #home .sec-head:has(#libTabs){display:none}';
  document.head.appendChild(css);

  /* Video'ya geçiş — 2.28: Android'de HER ZAMAN yerel Stüdyo'nun ana ekranı (taslaklar; en yeni video editörü).
     Yerel uygulama yoksa Chrome kendiliğinden web Kareden Videoya'yı açar (browser_fallback_url). Bilgisayarda web Kareden Videoya.
     (2.27'de web Stüdyo'dan açılınca eski web video açılıyordu — videoda geriye gidiş.) */
  var YEREL = new URLSearchParams(location.search).get('yerel') === '1';
  /* 2.34: fotoğraf ana ekranının vurgu rengi = video ana ekranının rengi (yerel ⋯ › Ana sayfa rengi; yerel uygulama &renk=RRGGBB ile gönderir,
     saklanır; varsayılan mercan). Üstteki iki kart (sarı Yeni fotoğraf, Video) kendi renginde kalır. */
  /* 2.37: fotoğrafın kendi tema rengi (⋯ menüsü ve ⚙ Ayarlar'ın en başı; localStorage['studyo.fotoRenk']) seçildiyse o geçerli; seçilmediyse videonun rengi. */
  var RENKLER = [['FF7A59', 'Mercan'], ['3FC1B8', 'Turkuaz'], ['9B7BF7', 'Mor'], ['4C8DF6', 'Mavi'], ['4CC38A', 'Yeşil'], ['EF5350', 'Kırmızı'], ['F2C94C', 'Sarı'], ['D81A60', 'Pembe'], ['D4D400', 'Limon']];   // 2.42: Tını'daki pembe ve sarı
  function koyuMu(r){ var n = parseInt(r, 16); return (0.299 * (n >> 16 & 255) + 0.587 * (n >> 8 & 255) + 0.114 * (n & 255)) / 255 <= 0.55; }
  /* 2.38 KÖK NEDEN (mavi seçince menüler sarı kalıyordu): tema rengi yalnız ana ekrandaki küçük vurgulara gidiyordu; düzenleyicinin alt menüsü
     (bölümler, haplar, seçili düğmeler) kendi sabit rengini (--st-or) kullanıyordu ve "Son çalışmalarım" sabit sarıydı.
     Şimdi tema rengi hepsine uygulanır; varsayılan sarı (fotoğraf tarafı), videodan gelen renk artık fotoğrafı değiştirmez. */
  function renkUygula(r){ var d = document.documentElement, m = koyuMu(r) ? '#fff' : '#1B1204';
    d.style.setProperty('--fk-vurgu', '#' + r); d.style.setProperty('--fk-vurgu-m', m);
    d.style.setProperty('--st-or', '#' + r); d.style.setProperty('--st-or-ink', m); }
  function gecerliRenk(){ var r = ''; try { r = localStorage.getItem('studyo.fotoRenk') || ''; } catch(e){} return /^[0-9a-f]{6}$/i.test(r) ? r.toUpperCase() : 'F2C94C'; }
  (function(){ var r = (new URLSearchParams(location.search).get('renk') || '').replace(/[^0-9a-f]/ig, '');
    try { if (r.length === 6) localStorage.setItem('studyo.anaRenk', r); } catch(e){}
    renkUygula(gecerliRenk()); })();
  function renkAlani(){
    var g = gecerliRenk(), ad = (RENKLER.filter(function(x){ return x[0] === g; })[0] || [g, 'Özel'])[1];
    var w = document.createElement('div'); w.className = 'fk-renk';
    w.innerHTML = '<small>Tema rengi · ' + ad + '</small><div></div>';
    RENKLER.forEach(function(x){ var b = document.createElement('button'); b.type = 'button'; b.title = x[1]; b.setAttribute('aria-label', 'Tema rengi ' + x[1]);
      b.style.background = '#' + x[0]; b.style.color = koyuMu(x[0]) ? '#fff' : '#1B1204'; if (x[0] === g) { b.className = 'on'; b.textContent = '✓'; }
      b.onclick = function(e){ e.stopPropagation(); try { localStorage.setItem('studyo.fotoRenk', x[0]); } catch(_){} renkUygula(x[0]); sihirUygula();
        document.querySelectorAll('.fk-renk').forEach(function(eski){ eski.replaceWith(renkAlani()); }); };
      w.lastChild.appendChild(b); });
    return w;
  }

  /* ===== 2.42 RENKLİ GİRİŞ (yerel video 4.69 ile aynı): her düğmenin kendi rengi (⋯ › Düğme renkleri), kartlarda renk geçişi ve ışıma,
     başlıkta iki rengin geçişi, arkada düğme renklerinin çok yavaş kayan ışıltısı. ⋯ › "Giriş görünümü" ile önceki (2.41) görünüme dönülür.
     Yalnız giriş sayfası; düzenleyiciye dokunulmaz. localStorage: studyo.fkSihir ('0' = önceki), studyo.fkDugme ({düğme: 'RRGGBB' | '' = tema}). */
  var DUGMELER = [['yeni', 'Yeni fotoğraf'], ['vid', 'Video'], ['son', 'Son çalışmalarım'], ['fav', 'Favoriler'], ['sec', 'Seç']];
  var DVARS = {yeni: 'D81A60', son: 'D4D400'};
  function sihirAcik(){ try { return localStorage.getItem('studyo.fkSihir') !== '0'; } catch(e){ return true; } }
  function dugmeHarita(){ var h = null; try { h = JSON.parse(localStorage.getItem('studyo.fkDugme') || 'null'); } catch(e){} return (h && typeof h === 'object') ? h : Object.assign({}, DVARS); }
  function dugmeRenk(k){ var r = dugmeHarita()[k] || ''; return /^[0-9a-f]{6}$/i.test(r) ? r.toUpperCase() : gecerliRenk(); }
  function sihirUygula(){
    var d = document.documentElement, on = sihirAcik(); d.classList.toggle('fk-sihir', on);
    DUGMELER.forEach(function(x){ var r = dugmeRenk(x[0]); d.style.setProperty('--fd-' + x[0], '#' + r); d.style.setProperty('--fd-' + x[0] + '-m', koyuMu(r) ? '#fff' : '#1B1204'); });
    var h = document.querySelector('#home'); if (h && !h.querySelector(':scope>.fk-akan')) { var a = document.createElement('div'); a.className = 'fk-akan'; a.setAttribute('aria-hidden', 'true'); h.prepend(a); }
  }
  var cssS = document.createElement('style');
  cssS.textContent =
    '.fk-akan{display:none}' +
    'html.fk-sihir body.fk-acik #home{background:var(--fk-zemin)}' +
    'html.fk-sihir body.fk-acik #home>.fk-akan{display:block;position:fixed;inset:0;z-index:0;pointer-events:none;background:' +
      'radial-gradient(60% 45% at 18% 14%,color-mix(in srgb,var(--fd-yeni) 34%,transparent),transparent 70%),' +
      'radial-gradient(55% 45% at 86% 55%,color-mix(in srgb,var(--fd-son) 26%,transparent),transparent 70%),' +
      'radial-gradient(60% 50% at 30% 96%,color-mix(in srgb,var(--fd-vid) 18%,transparent),transparent 70%),var(--fk-zemin);' +
      'background-size:170% 170%;animation:fkAkan 40s ease-in-out infinite alternate}' +
    '@keyframes fkAkan{0%{background-position:0% 0%}50%{background-position:100% 45%}100%{background-position:35% 100%}}' +
    '@media (prefers-reduced-motion:reduce){html.fk-sihir body.fk-acik #home>.fk-akan{animation:none}}' +
    'html.fk-sihir body.fk-acik #home>.home-wrap{position:relative;z-index:1}' +
    /* 2.43: üst boşluk (kamera/durum çubuğu bölgesi) ile başlık tek tasarım — başlık şeridi ayrı renkte değil, akan zemin üstünde */
    'html.fk-sihir body.fk-acik .fk-ust{background:transparent}html.fk-sihir:has(body.fk-acik>#home:not([hidden])){background:var(--fk-zemin,#121A21)}' +
    'html.fk-sihir .fk-ust::after{content:"";position:absolute;left:0;right:0;bottom:0;height:2px;background:linear-gradient(90deg,var(--fd-yeni),var(--fd-son),var(--fd-vid));opacity:.85}' +
    'html.fk-sihir .fk-ust h1{background:linear-gradient(90deg,color-mix(in srgb,var(--fd-yeni) 72%,#fff),color-mix(in srgb,var(--fd-son) 85%,#fff));-webkit-background-clip:text;background-clip:text;color:transparent}' +
    'html.fk-sihir .fk-k{transition:transform .15s}html.fk-sihir .fk-k:active{transform:scale(.97)}' +
    'html.fk-sihir .fk-yeni{background:linear-gradient(135deg,color-mix(in srgb,var(--fd-yeni) 86%,#fff),var(--fd-yeni) 45%,color-mix(in srgb,var(--fd-yeni) 62%,#000));color:var(--fd-yeni-m);box-shadow:0 10px 26px color-mix(in srgb,var(--fd-yeni) 42%,transparent)}' +
    'html.fk-sihir .fk-vid{background:linear-gradient(135deg,color-mix(in srgb,var(--fd-vid) 86%,#fff),var(--fd-vid) 45%,color-mix(in srgb,var(--fd-vid) 62%,#000));color:var(--fd-vid-m);box-shadow:0 10px 26px color-mix(in srgb,var(--fd-vid) 42%,transparent)}' +
    'html.fk-sihir .fk-vid svg{color:inherit}html.fk-sihir .fk-vid small{color:inherit;opacity:.78}' +
    'html.fk-sihir .fk-sb{background:color-mix(in srgb,var(--fk-zemin) 80%,transparent);-webkit-backdrop-filter:blur(10px);backdrop-filter:blur(10px)}' +
    'html.fk-sihir .fk-sb .fk-hap button[data-f="0"]{border-color:color-mix(in srgb,var(--fd-son) 55%,transparent)}' +
    'html.fk-sihir .fk-sb .fk-hap button[data-f="0"].on{background:linear-gradient(135deg,var(--fd-son),color-mix(in srgb,var(--fd-son) 68%,#000));border-color:var(--fd-son);color:var(--fd-son-m)}' +
    'html.fk-sihir .fk-sb .fk-hap button[data-f="1"]{border-color:color-mix(in srgb,var(--fd-fav) 55%,transparent)}' +
    'html.fk-sihir .fk-sb .fk-hap button[data-f="1"].on{background:linear-gradient(135deg,var(--fd-fav),color-mix(in srgb,var(--fd-fav) 68%,#000));border-color:var(--fd-fav);color:var(--fd-fav-m)}' +
    'html.fk-sihir .fk-secb{border-color:var(--fd-sec);color:var(--fd-sec)}' +
    'html.fk-sihir .fk-r,html.fk-sihir .fk-gg{background:color-mix(in srgb,var(--fk-kart) 74%,transparent)}' +
    /* Düğme renkleri penceresi */
    '.fd-pano{position:fixed;inset:0;z-index:9999;background:rgba(0,0,0,.55);display:grid;place-items:center;padding:16px}' +
    '.fd-ic{width:min(420px,100%);max-height:85vh;overflow:auto;background:var(--fk-kart2,#243444);color:var(--fk-yazi,#E6EDF3);border-radius:18px;padding:16px 16px 12px;font:14px var(--f-ui,system-ui,sans-serif)}' +
    '.fd-ic h3{margin:0 0 4px;font-size:18px}.fd-sat{display:flex;align-items:center;gap:8px;margin-top:12px}.fd-sat b{flex:1;font-size:14px}' +
    '.fd-hep{border:1px solid currentColor;background:none;border-radius:999px;padding:4px 10px;font-weight:600;font-size:12px;cursor:pointer}' +
    '.fd-renk{display:flex;gap:5px;overflow-x:auto;padding:6px 2px 4px;scrollbar-width:none}.fd-renk::-webkit-scrollbar{display:none}' +
    '.fd-renk button{flex:none;width:28px;height:28px;border-radius:50%;border:0;padding:0;font:700 12px/1 var(--f-ui,system-ui);cursor:pointer}' +
    '.fd-renk button.on{outline:2.5px solid var(--fk-yazi,#fff);outline-offset:1px}' +
    '.fd-ic p{font-size:11.5px;color:var(--fk-soluk,#8AA0B2);margin:12px 0 8px}' +
    '.fd-tamam{width:100%;height:42px;border:0;border-radius:12px;background:var(--fk-vurgu,#F2C94C);color:var(--fk-vurgu-m,#1B1204);font:700 14px var(--f-ui,system-ui,sans-serif);cursor:pointer}';
  document.head.appendChild(cssS);
  function dugmePaneli(){
    var es = document.querySelector('.fd-pano'); if (es) es.remove();
    var o = document.createElement('div'); o.className = 'fd-pano';
    var h = dugmeHarita(), gr = gecerliRenk();
    var ic = '<div class="fd-ic" role="dialog" aria-label="Düğme renkleri"><h3>Düğme renkleri</h3>';
    DUGMELER.forEach(function(x){
      var sec = /^[0-9a-f]{6}$/i.test(h[x[0]] || '') ? h[x[0]].toUpperCase() : '';
      ic += '<div class="fd-sat"><b>' + x[1] + '</b><button type="button" class="fd-hep" data-k="' + x[0] + '" style="color:#' + dugmeRenk(x[0]) + '">✓✓ Hepsine</button></div><div class="fd-renk" data-k="' + x[0] + '">';
      [['', 'T']].concat(RENKLER.map(function(r){ return [r[0], '']; })).forEach(function(r){
        var c = r[0] || gr, on = r[0] === sec;
        ic += '<button type="button" data-r="' + r[0] + '" aria-label="' + (r[0] ? (RENKLER.filter(function(q){ return q[0] === r[0]; })[0] || ['', ''])[1] : 'Tema rengi') + '" style="background:#' + c + ';color:' + (koyuMu(c) ? '#fff' : '#1B1204') + '"' + (on ? ' class="on"' : '') + '>' + (on ? '✓' : r[1]) + '</button>';
      });
      ic += '</div>';
    });
    ic += '<p>T = tema rengi (⋯ › Tema rengi). ✓ = bu düğmeye · ✓✓ Hepsine = bu düğmenin rengini bütün düğmelere uygular.</p><button type="button" class="fd-tamam">✓ Tamam</button></div>';
    o.innerHTML = ic; document.body.appendChild(o);
    function yaz(hh){ try { localStorage.setItem('studyo.fkDugme', JSON.stringify(hh)); } catch(e){} sihirUygula(); dugmePaneli(); }
    o.querySelectorAll('.fd-renk button').forEach(function(b){ b.onclick = function(){ var hh = Object.assign({}, dugmeHarita()); hh[b.parentNode.dataset.k] = b.dataset.r; yaz(hh); }; });
    o.querySelectorAll('.fd-hep').forEach(function(b){ b.onclick = function(){ var hh = Object.assign({}, dugmeHarita()), v = hh[b.dataset.k] || ''; DUGMELER.forEach(function(x){ hh[x[0]] = v; }); yaz(hh); }; });
    o.querySelector('.fd-tamam').onclick = function(){ o.remove(); };
    o.onclick = function(e){ if (e.target === o) o.remove(); };
  }
  sihirUygula();
  var ANDROID = /Android/i.test(navigator.userAgent);
  function videoya(){
    if (YEREL || ANDROID) {
      var yedek = new URL('../video/', location.href).href;
      var u = 'intent://ana#Intent;scheme=studyo;package=app.studyo.android;S.browser_fallback_url=' + encodeURIComponent(yedek) + ';end';
      try { window.top.location.href = u; } catch(e){ location.href = u; }
      return;
    }
    var P = null; try { if (window.parent !== window) P = window.parent; } catch(e){}
    try { if (P && P.studyoVideoAc) { P.studyoVideoAc(); return; } if (P && typeof P.modulAc === 'function') { P.modulAc('video/', null, 'Kareden Videoya açılıyor…', true); return; } } catch(e){}
    location.href = '../video/';
  }
  function svg(yollar, s){ return '<svg width="' + s + '" height="' + s + '" viewBox="0 0 24 24" aria-hidden="true">' + yollar.map(function(d){ return '<path d="' + d + '"/>'; }).join('') + '</svg>'; }
  /* yerel Stüdyo'daki simgeler (AnaStudyo.kt YOL) */
  var Y = {
    foto: ['M6 4h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3z', 'M7 10a2 2 0 1 0 4 0a2 2 0 1 0-4 0', 'M4 18l5-5 4 3 3-2 4 4'],
    vid: ['M5.5 6h7.5a3 3 0 0 1 3 3v6a3 3 0 0 1-3 3H5.5a3 3 0 0 1-3-3V9a3 3 0 0 1 3-3z', 'M16 10.5l5.5-3v9l-5.5-3z'],
    klaket: ['M4 10h16v9a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z', 'M4 10l1.5-5.5 15 3.5-.5 2', 'M8.5 5.5l2.5 4M13.5 6.6l2.5 4'],
    ev: ['M4 11l8-7 8 7v8a1 1 0 0 1-1 1h-4v-6H9v6H5a1 1 0 0 1-1-1z'],
    klasor: ['M3.5 7a2 2 0 0 1 2-2h4l2 2h7a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z'],
    ayar: ['M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0', 'M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z'],
    ok: ['M9 6l6 6-6 6'], geri: ['M15 18l-6-6 6-6'], arti: ['M12 5v14M5 12h14']
  };
  function kac(s){ return String(s || '').replace(/[<>&"]/g, function(c){ return {'<': '&lt;', '>': '&gt;', '&': '&amp;', '"': '&quot;'}[c]; }); }
  function tarih(t){ try { return new Date(t).toLocaleString('tr-TR', {day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit'}); } catch(e){ return ''; } }
  function neZaman(t){   // yerel Stüdyo ile aynı: Bugün HH:mm · Dün · 5 Kas
    if (!t) return ''; var d = new Date(t), b = new Date(), dun = new Date(); dun.setDate(b.getDate() - 1);
    function ayni(x, y){ return x.toDateString() === y.toDateString(); }
    if (ayni(d, b)) return 'Bugün ' + d.toLocaleTimeString('tr-TR', {hour: '2-digit', minute: '2-digit'});
    if (ayni(d, dun)) return 'Dün';
    return d.toLocaleDateString('tr-TR', {day: 'numeric', month: 'short'});
  }
  function dbHazir(){ return new Promise(function(ok){ (function b(n){ if (typeof DB !== 'undefined' && DB.all) return ok(true); if (n > 600) return ok(false); setTimeout(function(){ b(n + 1); }, 50); })(0); }); }
  async function kayitlar(){ var r = []; await dbHazir(); try { r = (await DB.all()) || []; } catch(e){} r.sort(function(a, b){ return (b.updated || 0) - (a.updated || 0); }); return r; }
  function kitaplik(ac, btn){
    var a = (ac === undefined) ? !document.body.classList.contains('fa-kit') : ac;
    document.body.classList.toggle('fa-kit', a);
    document.querySelectorAll('.fa-tumu,.fv-tumu').forEach(function(b){ b.textContent = a ? 'Kapat' : (b.classList.contains('fv-tumu') ? 'Tümünü gör' : 'Tümü'); });
    if (a) { var l = document.querySelector('#libTabs') || document.querySelector('#libBody'); if (l) setTimeout(function(){ l.scrollIntoView({behavior: 'smooth', block: 'start'}); }, 50); }
  }


  /* ---------- 2.36 güncel sürüm güvencesi ----------
     KÖK NEDEN: telefonda eski sürüm kalıyordu (önbellek). Sayfa her açılışta küçük surum.json'u ağdan okur; kendi sürümü eskiyse
     önbelleği yeniletir ve ana ekrandaysa kendini yeniler (düzenleme açıksa "Yeni sürüm hazır · Yenile" çıkar). Sürüm başına bir kez denenir. */
  function anaEkranda(){ var ed = document.querySelector('#editor'); return !ed || ed.hidden; }
  function yenilemeIste(){
    if (anaEkranda()) { location.reload(); return; }
    if (document.getElementById('koYeni')) return;
    var b = document.createElement('div'); b.id = 'koYeni'; b.setAttribute('role', 'status');
    b.style.cssText = 'position:fixed;left:50%;transform:translateX(-50%);bottom:calc(env(safe-area-inset-bottom,0px) + 90px);z-index:2147483000;background:#1B2833;color:#E6EDF3;border:1px solid #2E4153;padding:10px 10px 10px 16px;border-radius:14px;display:flex;gap:12px;align-items:center;font:600 14px var(--f-ui,system-ui);box-shadow:0 8px 24px rgba(0,0,0,.4)';
    b.innerHTML = '<span>Yeni sürüm hazır</span><button type="button" style="border:0;border-radius:10px;padding:8px 14px;font:inherit;background:var(--fk-vurgu,#FF7A59);color:var(--fk-vurgu-m,#1B1204)">Yenile</button>';
    b.querySelector('button').onclick = function(){ location.reload(); };
    document.body.appendChild(b);
  }
  try { if (navigator.serviceWorker) navigator.serviceWorker.addEventListener('message', function(e){ var d = e.data || {};
    if (d.tip === 'yeni-surum' || d.tip === 'guncellendi') yenilemeIste(); }); } catch(e){}
  function surumDenetle(){
    var m = document.querySelector('meta[name=surum]'), ben = m && m.content; if (!ben) return;
    fetch('../surum.json?t=' + Date.now(), {cache: 'no-store'}).then(function(r){ return r.ok ? r.json() : null; }).then(function(j){
      if (!j || !j.foto || j.foto === ben) return;
      var anahtar = 'ko.yenilendi', denendi = ''; try { denendi = sessionStorage.getItem(anahtar) || ''; } catch(e){}
      if (denendi === j.foto) return;   // bu sürüm için bir kez denendi; döngü yok
      try { sessionStorage.setItem(anahtar, j.foto); } catch(e){}
      var c = navigator.serviceWorker && navigator.serviceWorker.controller;
      if (c) c.postMessage({tip: 'guncelle', url: 'foto/'}); else yenilemeIste();
    }).catch(function(){});
  }
  if (document.readyState === 'complete') setTimeout(surumDenetle, 1500); else addEventListener('load', function(){ setTimeout(surumDenetle, 1500); });

  /* ---------- sürümler (en altta, her görünümde) ---------- */
  var surumOnbellek = null;
  function metaOku(html){ var m = /name="surum" content="([^"]+)"[^>]*data-tarih="([^"]+)"/.exec(html || ''); return m ? m[1] + ' · ' + m[2] : '?'; }
  async function surumler(){
    if (surumOnbellek) return surumOnbellek;
    var m = document.querySelector('meta[name=surum]'), ko = m ? m.content + ' · ' + (m.dataset.tarih || '') : '?';
    var st = '?', kv = '?';
    try { var pm = window.parent !== window && window.parent.document.querySelector('meta[name=surum]'); if (pm) st = pm.content + ' · ' + (pm.dataset.tarih || ''); } catch(e){}
    try { if (st === '?') st = metaOku(await (await fetch('../index.html')).text()); } catch(e){}
    try { kv = metaOku(await (await fetch('../video/index.html')).text()); } catch(e){}
    surumOnbellek = 'Stüdyo (web) ' + st + '<br>Karanlık Oda ' + ko + ' · Kareden Videoya (web) ' + kv +
      '<br>Yerel Stüdyo (Android): sürümü yerel ana ekranda ve ⋯ menüsünde · bu sürüm için en az 4.58';
    return surumOnbellek;
  }
  async function surumYaz(){
    var wrap = document.querySelector('#home .home-wrap'); if (!wrap) return;
    var s = wrap.querySelector('.ko-surum'); if (!s) { s = document.createElement('p'); s.className = 'ko-surum'; }
    if (s !== wrap.lastElementChild) wrap.appendChild(s);   // her zaman en altta
    s.innerHTML = await surumler();
  }

  /* ---------- 2.29 yerel Stüdyo ana ekranı (varsayılan) ---------- */
  var FK = {fav: false, tum: false, sec: null};   // sec: null = seçim kipi kapalı, yoksa seçili kimlikler
  function secCiz(kutu, recs){
    var bar = document.createElement('div'); bar.className = 'fk-secbar';
    var n = FK.sec.size;
    bar.innerHTML = '<b>' + n + ' seçili</b><button type="button" data-a="tum" title="Tümünü seç">✓✓ Tümü</button><button type="button" data-a="kaldir" title="Seçimi kaldır">Temizle</button>' +
      '<button type="button" class="sil" data-a="sil">🗑 Sil' + (n ? ' (' + n + ')' : '') + '</button><button type="button" data-a="bitti">Bitti</button>';
    bar.querySelector('[data-a=tum]').disabled = n === recs.length;
    bar.querySelector('[data-a=kaldir]').disabled = !n; bar.querySelector('[data-a=sil]').disabled = !n;
    bar.onclick = function(e){ var a = e.target.closest('button'); if (!a || a.disabled) return; a = a.dataset.a;
      if (a === 'tum') { recs.forEach(function(r){ FK.sec.add(r.id); }); satirlar(kutu); }
      else if (a === 'kaldir') { FK.sec.clear(); satirlar(kutu); }
      else if (a === 'bitti') { FK.sec = null; satirlar(kutu); }
      else if (a === 'sil') {
        var ids = Array.from(FK.sec), sil = async function(){ for (var i = 0; i < ids.length; i++) { try { await DB.del(ids[i]); } catch(_){} }
          FK.sec = null; try { renderLibrary(); } catch(_){ satirlar(kutu); } try { toast(ids.length + ' fotoğraf kitaplıktan kaldırıldı'); } catch(_){} };
        try { confirmSheet(ids.length + ' fotoğraf kaldırılsın mı?', 'Yalnızca bu uygulamadaki kayıtlar ve düzenlemeler silinir. Telefonundaki orijinal fotoğraflar etkilenmez.', 'Kaldır', sil); }
        catch(_){ if (confirm(ids.length + ' fotoğraf kaldırılsın mı?')) sil(); }
      } };
    kutu.appendChild(bar);
  }
  async function satirlar(kutu){
    var tum = await kayitlar(), recs = FK.fav ? tum.filter(function(r){ return r.fav; }) : tum; kutu.innerHTML = '';
    var sb = document.querySelector('.fk-sb'); if (sb) sb.classList.toggle('secimde', !!FK.sec);
    var sbb = document.querySelector('.fk-secb'); if (sbb) sbb.hidden = !recs.length || !!FK.sec;
    if (FK.sec) { FK.sec.forEach(function(id){ if (!recs.some(function(r){ return r.id === id; })) FK.sec.delete(id); }); secCiz(kutu, recs); }
    if (!recs.length){ kutu.innerHTML = '<p class="fk-bos">' + (FK.fav ? 'Favori yok. Bir fotoğrafın yanındaki ☆ yıldızına dokun.' : 'Henüz fotoğraf yok. “Yeni fotoğraf” ile başla.') + '</p>'; return; }
    var SINIR = 3;   // 2.31: uzun listede 3 satır + altta "Tamamını göster"
    (FK.tum || FK.sec ? recs : recs.slice(0, SINIR)).forEach(function(r){
      var d = document.createElement('div'); d.className = 'fk-r' + (FK.sec && FK.sec.has(r.id) ? ' secili' : ''); d.setAttribute('role', 'button');
      d.setAttribute('aria-label', (r.name || 'Fotoğraf') + (FK.sec ? ' seç' : ' aç'));
      d.innerHTML = (FK.sec ? '<i class="fk-tik">' + (FK.sec.has(r.id) ? '✓' : '') + '</i>' : '') + (r.thumb ? '<img alt="" src="' + kac(r.thumb) + '">' : '<div class="fk-bosr"></div>') +
        '<div><b>' + kac(r.name || 'Fotoğraf') + '</b><span>' + (r.w && r.h ? r.w + '×' + r.h : 'Fotoğraf') + (r.state ? ' · düzenlendi' : '') + '</span><small>' + tarih(r.updated) + '</small></div>' +
        (FK.sec ? '' : '<button type="button" class="fk-yildiz' + (r.fav ? ' on' : '') + '" aria-pressed="' + !!r.fav + '" aria-label="' + (r.fav ? 'Favorilerden çıkar' : 'Favorilere ekle') + '">' + (r.fav ? '★' : '☆') + '</button>' +
          '<button type="button" class="fk-uc3" aria-label="' + kac(r.name || 'Fotoğraf') + ' seçenekleri">⋮</button>');
      var uzun = 0, uzunOldu = false;
      d.addEventListener('pointerdown', function(e){ if (FK.sec || e.target.closest('button')) return; uzunOldu = false;
        uzun = setTimeout(function(){ uzunOldu = true; try { navigator.vibrate && navigator.vibrate(20); } catch(_){} FK.sec = new Set([r.id]); satirlar(kutu); }, 500); });
      /* 2.38 KÖK NEDEN (uzun basınca seçmiyordu): telefonda uzun basış küçük resimde Chrome'un resim menüsünü / metin seçimini açıyordu.
         Resim dokunuş almaz, metin seçilmez; Android'in uzun basış olayı (contextmenu) da seçimi açar. */
      d.addEventListener('contextmenu', function(e){ e.preventDefault(); if (FK.sec) return; clearTimeout(uzun); uzunOldu = true; FK.sec = new Set([r.id]); satirlar(kutu); });
      ['pointerup', 'pointercancel', 'pointerleave', 'pointermove'].forEach(function(t){ d.addEventListener(t, function(e){ if (t === 'pointermove' && Math.abs(e.movementY || 0) < 3) return; clearTimeout(uzun); }); });
      d.onclick = function(e){ if (uzunOldu) { uzunOldu = false; return; } if (e.target.closest('button')) return;
        if (FK.sec) { if (FK.sec.has(r.id)) FK.sec.delete(r.id); else FK.sec.add(r.id); satirlar(kutu); return; }
        try { openRecord(r); } catch(_){} };
      if (!FK.sec) {
        d.querySelector('.fk-yildiz').onclick = async function(){ r.fav = !r.fav; try { await DB.put(r); } catch(_){} satirlar(kutu); favSay(); };
        d.querySelector('.fk-uc3').onclick = function(){ try { recMenu(r); } catch(_){} };
      }
      kutu.appendChild(d);
    });
    if (!FK.sec && recs.length > SINIR) {
      var g = document.createElement('button'); g.type = 'button'; g.className = 'fk-gg' + (FK.tum ? ' ac' : ''); g.setAttribute('aria-expanded', FK.tum);
      g.innerHTML = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 9l6 6 6-6"/></svg>' + (FK.tum ? 'Gizle' : 'Tamamını göster <small>' + (recs.length - SINIR) + ' daha</small>');
      g.onclick = function(){ var ust = kutu.getBoundingClientRect().top; FK.tum = !FK.tum; satirlar(kutu).then(function(){ if (!FK.tum) { var ev = document.querySelector('#home'); if (ev && ust < 0) kutu.scrollIntoView({block: 'start', behavior: 'smooth'}); } }); };
      kutu.appendChild(g);
    }
  }
  function menuKapat(){ var m = document.querySelector('.fk-menu'); if (m) m.remove(); document.removeEventListener('pointerdown', disTik, true); }
  function disTik(e){ if (!e.target.closest('.fk-menu,.fk-uc')) menuKapat(); }
  async function menuAc(ust){
    if (ust.querySelector('.fk-menu')) { menuKapat(); return; }
    var m = document.createElement('div'); m.className = 'fk-menu'; m.setAttribute('role', 'menu');
    m.appendChild(renkAlani());   // 2.37: en başta tema rengi
    /* 2.42: renkli giriş — düğme renkleri ve önceki görünüme dönüş */
    [sihirAcik() ? ['Düğme renkleri…', dugmePaneli] : null,
     [sihirAcik() ? 'Giriş görünümü: renkli ✓ · önceki görünüme dön' : 'Giriş görünümü: önceki · renkli görünümü aç', function(){ try { localStorage.setItem('studyo.fkSihir', sihirAcik() ? '0' : '1'); } catch(e){} sihirUygula(); }]
    ].filter(Boolean).forEach(function(x){ var b = document.createElement('button'); b.type = 'button'; b.setAttribute('role', 'menuitem'); b.textContent = x[0]; b.onclick = function(){ menuKapat(); x[1](); }; m.appendChild(b); });
    var koyu = document.documentElement.getAttribute('data-theme') === 'dark';
    [['Hazır ayarlarım', hazirAyarlar],
     ['Video taslaklarım (Stüdyo)', videoya],
     ['⚙ Ayarlar', function(){ var k = document.querySelector('#ayarKutu'); if (k) { k.open = true; setTimeout(function(){ k.scrollIntoView({behavior: 'smooth', block: 'start'}); }, 50); } }]
    ].concat(false ? [['Ana ekran görünümü…', function(){ var k = document.querySelector('#ayarKutu'); if (k) { k.open = true; var s = k.querySelector('.fa-ayar select'); setTimeout(function(){ (s || k).scrollIntoView({behavior: 'smooth', block: 'center'}); if (s) s.focus(); }, 50); } }]
    ] : []).forEach(function(x){ var b = document.createElement('button'); b.type = 'button'; b.setAttribute('role', 'menuitem'); b.textContent = x[0]; b.onclick = function(){ menuKapat(); x[1](); }; m.appendChild(b); });
    var sr = document.createElement('div'); sr.className = 'fk-sur'; sr.innerHTML = 'Sürümler<br>' + await surumler(); m.appendChild(sr);
    ust.appendChild(m);
    setTimeout(function(){ document.addEventListener('pointerdown', disTik, true); }, 0);
  }
  function hazirAyarlar(){
    var p = document.querySelector('#libTabs [data-t="presets"]'); if (p) p.click();
    kitaplik(true);
  }
  /* bölüm başlıkları (Fotoğraf, Haber · Blog · Logo) katlanır; durum saklanır. Başlığa dokunmak yalnız açar/kapatır. */
  var GK = 'studyo.fGrpKapali';
  function grpKur(){
    var kap = []; try { kap = JSON.parse(localStorage.getItem(GK) || '[]'); } catch(e){}
    document.querySelectorAll('#home .grp-et').forEach(function(h){
      var ad = h.textContent.trim(); h.classList.toggle('fk-kapali', kap.indexOf(ad) >= 0);
      if (h.__fk) return; h.__fk = 1; h.setAttribute('role', 'button'); h.tabIndex = 0;
      h.addEventListener('click', function(e){ if (!document.body.classList.contains('fk-acik')) return; e.preventDefault(); e.stopPropagation();
        var k = h.classList.toggle('fk-kapali'), l = []; try { l = JSON.parse(localStorage.getItem(GK) || '[]'); } catch(_){}
        l = l.filter(function(x){ return x !== ad; }); if (k) l.push(ad); try { localStorage.setItem(GK, JSON.stringify(l)); } catch(_){} });
    });
  }
  function favSay(kutu){ kayitlar().then(function(r){ var n = r.filter(function(x){ return x.fav; }).length;
    var e = document.querySelector('.fkk-fav span'); if (e) e.textContent = n ? n + ' favori fotoğraf' : 'Yıldızlı fotoğraflar'; }); }
  function yerelKur(wrap, ko){
    sihirUygula();   // 2.42: arkadaki akan ışıltı katmanı #home'a eklenir
    var var_ = wrap.querySelector('.fk-blok');
    if (var_ && var_.classList.contains('fkk') !== !!ko) { var_.remove(); var b0 = wrap.querySelector('.fkk-bas'); if (b0) b0.remove(); var_ = null; }
    if (var_) { satirlar(var_.querySelector('.fk-liste')); if (ko) favSay(); return; }
    var blok = document.createElement('div'); blok.className = 'fk-blok' + (ko ? ' fkk' : '');
    if (ko) {   /* 2.40: yerel video ana ekranının "Karanlık Oda teması" düzeni */
      var m = document.querySelector('meta[name=surum]');
      var bas = document.createElement('div'); bas.className = 'fkk-bas';
      bas.innerHTML = '<span class="fkk-lamba" aria-hidden="true"></span><div><h1>Karanlık Oda</h1><p>Fotoğraf düzenleyici · her şey cihazında · sürüm ' + (m ? m.content : '') + '</p></div>';
      blok.innerHTML =
        '<button type="button" class="fkk-yeni fk-yeni"><div class="fkk-ik">' + svg(Y.arti, 30) + '</div><b>Yeni fotoğraf</b><span>Fotoğraflarını seç; birden fazla seçersen toplu düzenleme açılır</span></button>' +
        '<div class="fkk-ikili"><button type="button" class="fkk-k fk-vid"><div class="fkk-ik">' + svg(Y.vid, 28) + '</div><b>Video</b><span>Stüdyo · taslaklarım</span></button>' +
        '<button type="button" class="fkk-k fkk-fav"><div class="fkk-ik"><svg width="28" height="28" viewBox="0 0 24 24" aria-hidden="true"><path d="M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.9l-5.2 2.7 1-5.8-4.3-4.1 5.9-.9z"/></svg></div><b>Favoriler</b><span>Yıldızlı fotoğraflar</span></button></div>' +
        '<div class="fk-sb"><div class="fk-hap" role="tablist"><button type="button" class="on" data-f="0">Son çalışmalarım</button><button type="button" data-f="1">Favoriler</button></div><button type="button" class="fk-secb" hidden>Seç</button></div>' +
        '<div class="fk-liste"></div>';
      var top0 = wrap.querySelector('.studyo-ev');
      if (top0 && top0.parentNode === wrap) top0.after(bas); else wrap.prepend(bas);
      bas.after(blok);
      blok.querySelector('.fkk-fav').onclick = function(){ var b = blok.querySelector('.fk-hap button[data-f="1"]'); if (b) { b.click(); blok.querySelector('.fk-sb').scrollIntoView({behavior: 'smooth', block: 'start'}); } };
      kurOrtak(blok); favSay(); return;
    }
    blok.innerHTML =
      '<div class="fk-ust"><div><h1>Karanlık Oda</h1><p>Fotoğraf düzenleyici · web uygulaması</p></div><button type="button" class="fk-uc" aria-label="Menü" aria-haspopup="menu">⋯</button></div>' +
      '<div class="fk-kartlar"><button type="button" class="fk-k fk-yeni"><em>＋</em><b>Yeni fotoğraf</b></button>' +
      '<button type="button" class="fk-k fk-vid">' + svg(Y.vid, 26) + '<div><b>Video</b><small>Stüdyo · taslaklarım</small></div></button></div>' +
      '<div class="fk-sb"><div class="fk-hap" role="tablist"><button type="button" class="on" data-f="0">Son çalışmalarım</button><button type="button" data-f="1">★ Favoriler</button></div><button type="button" class="fk-secb" hidden>Seç</button></div>' +
      '<div class="fk-liste"></div>';
    var ust = blok.querySelector('.fk-ust');
    ust.querySelector('.fk-uc').onclick = function(){ menuAc(ust); };
    var top = wrap.querySelector('.studyo-ev');
    if (top && top.parentNode === wrap) top.after(blok); else wrap.prepend(blok);
    kurOrtak(blok);
  }
  function kurOrtak(blok){
    blok.querySelector('.fk-yeni').onclick = function(){ var p = document.querySelector('#pickGallery'); if (p) p.click(); };
    blok.querySelector('.fk-vid').onclick = videoya;
    var liste_ = blok.querySelector('.fk-liste');
    blok.querySelector('.fk-secb').onclick = function(){ FK.sec = new Set(); satirlar(liste_); };
    blok.querySelectorAll('.fk-hap button').forEach(function(b){ b.onclick = function(){
      FK.fav = b.dataset.f === '1'; FK.tum = false; FK.sec = null; kitaplik(false);
      blok.querySelectorAll('.fk-hap button').forEach(function(x){ x.classList.toggle('on', x === b); x.setAttribute('aria-selected', x === b); });
      satirlar(liste_); }; });
    satirlar(liste_);
  }

  /* ---------- 2.28 video düzeni (pasif seçenek) ---------- */
  function navKur(ev){
    var n = ev.querySelector('.fv-nav');
    if (gor() !== 'video') { if (n) n.remove(); return; }
    if (n) return;
    n = document.createElement('nav'); n.className = 'fv-nav'; n.setAttribute('aria-label', 'Gezinme');
    [['ev', 'Ana sayfa', function(){ kitaplik(false); ev.scrollTo({top: 0, behavior: 'smooth'}); }],
     ['klasor', 'Kitaplık', function(){ kitaplik(true); }],
     ['vid', 'Video', videoya],
     ['ayar', 'Ayarlar', function(){ var k = document.querySelector('#ayarKutu'); if (k) { k.open = true; setTimeout(function(){ k.scrollIntoView({behavior: 'smooth', block: 'start'}); }, 50); } }]
    ].forEach(function(x, i){
      var b = document.createElement('button'); b.type = 'button'; if (!i) b.className = 'on';
      b.innerHTML = svg(Y[x[0]], 27) + x[1]; b.onclick = x[2]; n.appendChild(b);
    });
    ev.appendChild(n);
  }
  async function sira(kutu){
    var recs = await kayitlar(); kutu.innerHTML = '';
    if (!recs.length){ kutu.outerHTML = '<div class="fv-sira"><div class="fv-bos" style="flex:1">Henüz çalışma yok. Yukarıdan fotoğraf seçerek başla.</div></div>'; return; }
    recs.slice(0, 12).forEach(function(r){
      var b = document.createElement('button'); b.type = 'button'; b.className = 'fv-pk'; b.setAttribute('aria-label', (r.name || 'Fotoğraf') + ' aç');
      b.innerHTML = '<i' + (r.thumb ? ' style="background-image:url(&quot;' + kac(r.thumb) + '&quot;)"' : '') + '></i><b>' + kac(r.name || 'Fotoğraf') + '</b><small>' + (r.fav ? '★ · ' : '') + neZaman(r.updated) + '</small>';
      b.onclick = function(){ try { openRecord(r); } catch(e){} };
      kutu.appendChild(b);
    });
  }
  function videoKur(wrap){
    var var_ = wrap.querySelector('.fv-blok');
    if (var_) { var s = var_.querySelector('.fv-sira'); if (s) sira(s); return; }
    var blok = document.createElement('div'); blok.className = 'fv-blok';
    blok.innerHTML =
      '<div class="fv-ust"><img class="fv-logo" alt="" src="icon-192.png"><div class="fv-ad">KARANLIK ODA</div></div>' +
      '<div class="fv-bas"><h1>Fotoğrafını düzenle.</h1><p>Fotoğraf ve video, tek bir yerde.</p></div>' +
      '<div class="fv-kartlar">' +
        '<button type="button" class="fv-kk fv-yeni" style="--t:var(--fv-mavi)"><div class="fv-ik">' + svg(Y.foto, 34) + '</div><b>Fotoğraf</b><span>Galeriden seç · filtre, ışık, HSL, kırp</span></button>' +
        '<button type="button" class="fv-kk fv-vk" style="--t:var(--fv-vurgu)"><div class="fv-ik">' + svg(Y.vid, 34) + '</div><b>Video</b><span>Taslaklarına dön · kes, müzik, metin, geçiş</span></button>' +
      '</div>' +
      '<button type="button" class="fv-gk"><div class="fv-ik">' + svg(Y.klaket, 30) + '</div><div><b>Video taslaklarım</b><span>Stüdyo video editörü · son projeler</span></div>' + svg(Y.ok, 26) + '</button>' +
      '<div class="fv-sb"><h2>Son çalışmalar</h2><button type="button" class="fv-tumu">Tümünü gör</button></div>' +
      '<div class="fv-sira"></div><div class="fv-diger">DİĞER</div>';
    blok.querySelector('.fv-yeni').onclick = function(){ var p = document.querySelector('#pickGallery'); if (p) p.click(); };
    blok.querySelector('.fv-vk').onclick = videoya;
    blok.querySelector('.fv-gk').onclick = videoya;
    blok.querySelector('.fv-tumu').onclick = function(){ kitaplik(); };
    var top = wrap.querySelector('.studyo-ev');
    if (top && top.parentNode === wrap) top.after(blok); else wrap.prepend(blok);
    var tb = document.querySelector('#themeBtn'); if (tb) blok.querySelector('.fv-ust').appendChild(tb);
    sira(blok.querySelector('.fv-sira'));
  }

  /* ---------- 2.26 kart düzeni (seçenek, aynen) ---------- */
  async function liste(kutu){
    var recs = await kayitlar(); kutu.innerHTML = '';
    if (!recs.length){ var n = document.createElement('p'); n.className = 'fa-not'; n.textContent = 'Henüz düzenlenmiş fotoğraf yok. “Yeni fotoğraf” ile başla.'; kutu.appendChild(n); return; }
    recs.slice(0, 6).forEach(function(r){
      var b = document.createElement('button'); b.type = 'button'; b.className = 'fa-satir'; b.setAttribute('aria-label', (r.name || 'Fotoğraf') + ' aç');
      var g = r.thumb ? '<img alt="" src="' + kac(r.thumb) + '">' : '<div class="fa-bos"></div>';
      b.innerHTML = g + '<div style="min-width:0;flex:1"><b>' + kac(r.name || 'Fotoğraf') + '</b><span>' + (r.w && r.h ? r.w + '×' + r.h + ' · ' : '') + (r.fav ? '★ · ' : '') + '</span><span>' + tarih(r.updated) + '</span></div>';
      b.onclick = function(){ try { openRecord(r); } catch(e){} };
      kutu.appendChild(b);
    });
  }
  function kartKur(wrap){
    var var_ = wrap.querySelector('.fa-blok');
    if (var_) { liste(var_.querySelector('.fa-liste')); return; }
    var blok = document.createElement('div'); blok.className = 'fa-blok';
    var surum = (document.querySelector('#home .sub') || {}).textContent || '';
    blok.innerHTML =
      '<div class="fa-ust"><div><h1>Karanlık Oda</h1><p>Fotoğraf düzenleyici · ' + (surum.match(/sürüm [0-9.]+/) || [''])[0] + '</p></div>' +
      '<div class="fa-sag" style="display:flex;gap:8px;align-items:center"><button type="button" class="fa-vid">' + svg(Y.vid, 18) + 'Video ›</button></div></div>' +
      '<div class="fa-kartlar"><button type="button" class="fa-kart fa-yeni">' + svg(Y.arti, 34) + '<b>Yeni fotoğraf</b></button>' +
      '<button type="button" class="fa-kart fa-video">' + svg(Y.vid, 22) + '<div><b>Video</b><small>Stüdyo · Kareden Videoya</small></div></button></div>' +
      '<div class="fa-bas"><h2>Son çalışmalarım</h2><button type="button" class="fa-tumu">Tümü</button></div>' +
      '<div class="fa-liste"></div><div class="fa-diger">DİĞER</div>';
    blok.querySelector('.fa-vid').onclick = videoya;
    blok.querySelector('.fa-video').onclick = videoya;
    blok.querySelector('.fa-yeni').onclick = function(){ var p = document.querySelector('#pickGallery'); if (p) p.click(); };
    blok.querySelector('.fa-tumu').onclick = function(){ kitaplik(); };
    if (YEREL) blok.querySelector('.fa-vid').innerHTML = svg(Y.geri, 18) + 'Video';
    var top = wrap.querySelector('.studyo-ev');
    if (top && top.parentNode === wrap) top.after(blok); else wrap.prepend(blok);
    var tb = document.querySelector('#themeBtn'); if (tb) blok.querySelector('.fa-sag').appendChild(tb);
    liste(blok.querySelector('.fa-liste'));
  }

  function kur(){
    var ev = document.querySelector('#home'), wrap = document.querySelector('#home .home-wrap'); if (!wrap) return false;
    var g = gor(), tb = document.querySelector('#themeBtn'), ht = wrap.querySelector('.home-top');
    var fv = wrap.querySelector('.fv-blok'), fa = wrap.querySelector('.fa-blok'), fk = wrap.querySelector('.fk-blok');
    if (g !== 'video' && fv) { fv.remove(); fv = null; }
    if (g !== '226' && fa) { fa.remove(); fa = null; }
    var yk = g === 'yerel' || g === 'ko';
    if (!yk && fk) { fk.remove(); menuKapat(); var kb = wrap.querySelector('.fkk-bas'); if (kb) kb.remove(); }
    document.body.classList.toggle('fk-acik', yk);
    document.body.classList.toggle('fkk-acik', g === 'ko');
    document.documentElement.classList.toggle('fkk', g === 'ko');
    document.body.classList.toggle('fv-acik', g === 'video');
    document.body.classList.toggle('fa-acik', g === '226');
    document.body.classList.toggle('fa-dog', YEREL && g !== 'eski');
    if (g === 'eski' || yk) { if (g === 'eski') document.body.classList.remove('fa-kit'); if (tb && ht && tb.parentNode !== ht) ht.appendChild(tb); }
    if (g === 'eski') {}
    else if (yk) { yerelKur(wrap, g === 'ko'); grpKur(); }
    else if (g === 'video') videoKur(wrap);
    else kartKur(wrap);
    navKur(ev);
    surumYaz();
    return true;
  }
  /* Ayarlar kutusu: ana ekran görünümü seçimi (önceki görünümler korunur) */
  function ayar(){
    var k = document.querySelector('#ayarKutu'); if (!k || k.querySelector('.fa-ayar')) return;
    var sm = k.querySelector('summary'); if (sm) sm.after(renkAlani()); else k.prepend(renkAlani());   // 2.37: Ayarlar'ın en başında tema rengi
    var l = document.createElement('label'); l.className = 'fa-ayar'; l.style.cssText = 'display:flex;align-items:center;gap:8px;padding:10px 4px;font-size:14px;flex-wrap:wrap';
    l.innerHTML = 'Ana ekran görünümü <select style="font:inherit;padding:6px 8px;border-radius:10px"><option value="yerel">Stüdyo düzeni (yerel video ana ekranı gibi)</option><option value="ko">Karanlık Oda düzeni (videonun Karanlık Oda teması gibi)</option><option value="video">Mavi-turuncu düzen (2.28)</option><option value="226">2.26 kart düzeni</option><option value="eski">Önceki ana ekran</option></select>';
    var s = l.querySelector('select'); s.value = gor();
    s.onchange = function(){ try { localStorage.setItem(GOR, s.value); localStorage.removeItem(ESKI); } catch(e){} kur(); };
    l.hidden = true; k.appendChild(l);   // 2.41: tek ana ekran (seçim gizli)
    /* 2.29: düzenleyicide alt panel fotoğrafın üstüne açılsın (fotoğraf küçülmez) — tutamaktaki düğmeyle aynı */
    var u = document.createElement('label'); u.className = 'ko-ust-ayar'; u.style.cssText = 'display:flex;align-items:center;gap:8px;padding:10px 4px;font-size:14px';
    u.innerHTML = '<input type="checkbox"> Alt panel fotoğrafın üstüne açılsın (fotoğraf küçülmez, panel ekranın tamamına kadar çekilir)';
    var uc = u.querySelector('input'); uc.checked = document.documentElement.classList.contains('ko-ust');
    uc.onchange = function(){ if (window.koPanUst) window.koPanUst(uc.checked); };
    k.appendChild(u);
    /* 2.35: koyu tema artık video ana ekranının renklerinde; önceki grafit koyu tema seçenek olarak */
    var gr = document.createElement('label'); gr.className = 'ko-grafit-ayar'; gr.style.cssText = 'display:flex;align-items:center;gap:8px;padding:10px 4px;font-size:14px';
    gr.innerHTML = '<input type="checkbox"> Önceki koyu tema (grafit) — kapalıyken video ekranıyla aynı lacivert-gri';
    var gc = gr.querySelector('input'); gc.checked = document.documentElement.classList.contains('ko-grafit');
    gc.onchange = function(){ document.documentElement.classList.toggle('ko-grafit', gc.checked); try { localStorage.setItem('studyo.koGrafit', gc.checked ? '1' : '0'); } catch(e){} };
    gr.hidden = true; k.appendChild(gr);   // 2.41: tek koyu tema (seçim gizli)
    document.documentElement.classList.remove('ko-grafit', 'fkk'); try { localStorage.setItem('studyo.koGrafit', '0'); } catch(e){}
  }
  /* 2.33 KÖK NEDEN (videodan gelince önce eski ana ekran görünüyordu): yeni ekran, kitaplık veritabanı hazır olana kadar (300 ms aralıkla) bekleyip
     sonra kuruluyordu; o arada sayfanın kendi eski ana ekranı çiziliyordu. Şimdi ekran hemen kurulur (liste veritabanı hazır olunca dolar),
     <head>'deki ko-ana-bekle sınıfı da eski ekranın ilk karede görünmesini engeller; kurulunca kalkar. */
  function hazir(){ document.documentElement.classList.remove('ko-ana-bekle'); }
  /* 2.41: tek tema — fotoğraf hep koyu (Gündüz/Gece seçeneği kaldırıldı) */
  try { document.documentElement.setAttribute('data-theme', 'dark'); localStorage.setItem('ko-theme', JSON.stringify('dark')); } catch(e){}
  addEventListener('load', function(){ try { if (typeof applyTheme === 'function') applyTheme('dark'); } catch(e){} });
  function dene(n){ if (!document.querySelector('#home .home-wrap')) { if ((n || 0) < 200) return setTimeout(function(){ dene((n || 0) + 1); }, 25); hazir(); return; }
    try { kur(); } catch(e){} hazir(); try { ayar(); } catch(e){} }
  dene(0);
  /* editörden ana ekrana dönünce liste yenilenir. 2.33: bu kod artık ana ekranın hemen arkasında (sayfanın başında) çalışır;
     renderLibrary ve bölüm başlıkları sonra tanımlandığı için sarma ve yeniden kurma sayfa ayrıştırılınca yapılır. */
  function sar(){ try { var oRL = window.renderLibrary; if (typeof oRL === 'function' && !oRL.__fAna) { window.renderLibrary = function(){ var r = oRL.apply(this, arguments); try { kur(); } catch(e){} return r; }; window.renderLibrary.__fAna = 1; } } catch(e){}
    try { kur(); } catch(e){} }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', sar); else sar();
  var ev = document.querySelector('#home');
  if (ev && window.MutationObserver) new MutationObserver(function(){ if (!ev.hidden) kur(); }).observe(ev, {attributes: true, attributeFilter: ['hidden']});
})();
