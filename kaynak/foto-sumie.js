/* ===== 2.43 MÜREKKEP & SULU BOYA (Sumi-e) =====
   Sohbette OpenCV ile yapılan sumie.py'nin birebir JS karşılığı (aynı adımlar, aynı sabitler, sabit tohumlu gürültü):
   1) 3× çift yönlü süzgeç (d=9, σrenk=60, σuzay=9) + kenar koruyan özyinelemeli süzgeç (σs=80, σr=0.35)
   2) HSV: doygunluk × Renk, parlaklık 255·(0.18+0.82·(V/255)^0.85), %12 sıcak kâğıt tonu
   3) üç ölçekli boya birikmesi gürültüsü (±%3)   4) Canny + DoG mürekkep çizgisi, fırça baskısı gürültüsü, × Mürekkep
   5) kâğıt lifi dokusu   6) kenarlarda kâğıda açılma.
   Uzaysal ölçüler 2212 px uzun kenara göredir (sohbetteki örnek fotoğraf); başka boyutta orantılanır.
   Çok büyük kayıtta (uzun kenar > 2600) boya 2600'de hesaplanır, büyütülür; kâğıt dokusu tam çözünürlükte eklenir.
   Durum: ED.state.sumie = {id, amt (yoğunluk %), sat (renk 0–1.2), ink (mürekkep 0–1)} ya da null. */
var SUMIE_HAZIR = [
  /* 2.44: mürekkep yıkama (gri tonlar, krem kâğıt, yalnız kızıl renk kalır, kenarlar kâğıda dağılır) */
  {id: 'yikama', n: 'Mürekkep yıkama', mode: 'yikama', sat: 0.6, ink: 0.8, kenar: 0.6, ton: 0},
  {id: 'kizil', n: 'Kızıl vurgu', mode: 'yikama', sat: 1.1, ink: 0.7, kenar: 0.5, ton: 0},
  {id: 'renkyik', n: 'Renkli yıkama', mode: 'yikama', sat: 0.8, ink: 0.7, kenar: 0.55, ton: 0.6},
  {id: 'kagit', n: 'Kâğıt sisi', mode: 'yikama', sat: 0.35, ink: 0.55, kenar: 0.9, ton: 0},
  /* 2.46: aynı dördü mürekkep sızmasıyla (2.45 kenarı); yukarıdakiler 2.44 görünümünde kalır */
  {id: 'yikama_s', n: 'Mürekkep sızması', mode: 'yikama', sizma: 1, sat: 0.6, ink: 0.8, kenar: 0.6, ton: 0},
  {id: 'kizil_s', n: 'Kızıl sızma', mode: 'yikama', sizma: 1, sat: 1.1, ink: 0.7, kenar: 0.5, ton: 0},
  {id: 'renkyik_s', n: 'Renkli sızma', mode: 'yikama', sizma: 1, sat: 0.8, ink: 0.7, kenar: 0.55, ton: 0.6},
  {id: 'kagit_s', n: 'Kâğıt sızması', mode: 'yikama', sizma: 1, sat: 0.35, ink: 0.55, kenar: 0.9, ton: 0},
  {id: 'sumie', n: 'Sumi-e', sat: 0.68, ink: 0.75},
  {id: 'renkli', n: 'Renkli su', sat: 0.95, ink: 0.40},
  {id: 'murekkep', n: 'Mürekkep', sat: 0.30, ink: 0.95}
];
var SUMIE_REF = 2212, SUMIE_ISLEM = 2600;
function sumieRng(seed){ var a = seed >>> 0; return function(){ a = (a + 0x6D2B79F5) >>> 0; var t = a; t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61); return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }
function sumieGauss(rnd){ var u = 1 - rnd(), v = rnd(); return Math.sqrt(-2 * Math.log(u)) * Math.cos(6.283185307179586 * v); }
/* tek kanallı Gauss bulanıklığı: 3 geçişli kutu yaklaşımı (yatay + dikey) */
function sumieKutu(src, dst, w, h, r, yatay){
  var iarr = 1 / (r + r + 1), x, y, i, ti, li, ri, fv, lv, val;
  if (yatay){ for (y = 0; y < h; y++){ ti = y * w; li = ti; ri = ti + r; fv = src[ti]; lv = src[ti + w - 1]; val = (r + 1) * fv;
      for (x = 0; x < r; x++) val += src[ti + Math.min(x, w - 1)];
      for (x = 0; x < w; x++){ val += src[y * w + Math.min(x + r, w - 1)] - src[y * w + Math.max(x - r - 1, 0)]; dst[y * w + x] = val * iarr; } void li; void ri; void lv; } }
  else { for (x = 0; x < w; x++){ fv = src[x]; val = (r + 1) * fv; for (y = 0; y < r; y++) val += src[Math.min(y, h - 1) * w + x];
      for (y = 0; y < h; y++){ val += src[Math.min(y + r, h - 1) * w + x] - src[Math.max(y - r - 1, 0) * w + x]; dst[y * w + x] = val * iarr; } } }
  void i;
}
function sumieBlur(a, w, h, s){ if (s < 0.3) return a; var n = 3, wIdeal = Math.sqrt(12 * s * s / n + 1), wl = Math.floor(wIdeal); if (wl % 2 === 0) wl--; var wu = wl + 2;
  var m = Math.round((12 * s * s - n * wl * wl - 4 * n * wl - 3 * n) / (-4 * wl - 4)); var t = new Float32Array(a.length), b = Float32Array.from(a);
  for (var k = 0; k < n; k++){ var r = ((k < m ? wl : wu) - 1) / 2; if (r < 1) continue; sumieKutu(b, t, w, h, r, true); sumieKutu(t, b, w, h, r, false); }
  return b; }
/* OpenCV INTER_CUBIC (a = -0.75) ile ızgara büyütme */
function sumieKubik(g, gw, gh, w, h){
  var out = new Float32Array(w * h), A = -0.75;
  function cw(x){ x = Math.abs(x); return x <= 1 ? ((A + 2) * x - (A + 3)) * x * x + 1 : x < 2 ? ((A * x - 5 * A) * x + 8 * A) * x - 4 * A : 0; }
  var sx = gw / w, sy = gh / h, xi = new Int32Array(w * 4), xw = new Float32Array(w * 4);
  for (var x = 0; x < w; x++){ var fx = (x + 0.5) * sx - 0.5, ix = Math.floor(fx), dx = fx - ix; for (var k = 0; k < 4; k++){ xi[x * 4 + k] = Math.min(gw - 1, Math.max(0, ix - 1 + k)); xw[x * 4 + k] = cw(dx - (k - 1)); } }
  for (var y = 0; y < h; y++){ var fy = (y + 0.5) * sy - 0.5, iy = Math.floor(fy), dy = fy - iy, ry = [], wy = [];
    for (var k2 = 0; k2 < 4; k2++){ ry.push(Math.min(gh - 1, Math.max(0, iy - 1 + k2)) * gw); wy.push(cw(dy - (k2 - 1))); }
    for (var x2 = 0; x2 < w; x2++){ var v = 0; for (var j = 0; j < 4; j++){ var rw = 0; for (var q = 0; q < 4; q++) rw += g[ry[j] + xi[x2 * 4 + q]] * xw[x2 * 4 + q]; v += rw * wy[j]; } out[y * w + x2] = v; } }
  return out; }
function sumieGurultu(rnd, w, h, olcek){ // numpy rng.random((h//s+2, w//s+2)) → cv2.resize((w,h), INTER_CUBIC)
  var gw = Math.floor(w / olcek) + 2, gh = Math.floor(h / olcek) + 2, g = new Float32Array(gw * gh); for (var i = 0; i < g.length; i++) g[i] = rnd(); return sumieKubik(g, gw, gh, w, h); }
/* çift yönlü süzgeç — ayrılabilir yaklaşım (yatay + dikey), OpenCV gibi renk farkı = |dR|+|dG|+|dB| */
function sumieBilateral(R, G, B, w, h, rad, sUzay, sRenk){
  var ws = new Float32Array(rad * 2 + 1); for (var i = -rad; i <= rad; i++) ws[i + rad] = Math.exp(-(i * i) / (2 * sUzay * sUzay));
  var wc = new Float32Array(766); for (var c = 0; c < 766; c++) wc[c] = Math.exp(-(c * c) / (2 * sRenk * sRenk));
  var n = w * h, r2 = new Float32Array(n), g2 = new Float32Array(n), b2 = new Float32Array(n);
  function gec(sr, sg, sb, dr, dg, db, yatay){
    for (var y = 0; y < h; y++) for (var x = 0; x < w; x++){ var p = y * w + x, r0 = sr[p], g0 = sg[p], b0 = sb[p], sw = 0, ar = 0, ag = 0, ab = 0;
      for (var k = -rad; k <= rad; k++){ var q; if (yatay){ var xx = x + k; if (xx < 0) xx = -xx; else if (xx >= w) xx = 2 * w - 2 - xx; q = y * w + xx; } else { var yy = y + k; if (yy < 0) yy = -yy; else if (yy >= h) yy = 2 * h - 2 - yy; q = yy * w + x; }
        var d = Math.abs(sr[q] - r0) + Math.abs(sg[q] - g0) + Math.abs(sb[q] - b0); var wt = ws[k + rad] * wc[d > 765 ? 765 : d | 0]; sw += wt; ar += sr[q] * wt; ag += sg[q] * wt; ab += sb[q] * wt; }
      dr[p] = ar / sw; dg[p] = ag / sw; db[p] = ab / sw; } }
  gec(R, G, B, r2, g2, b2, true); gec(r2, g2, b2, R, G, B, false); }
/* kenar koruyan özyinelemeli süzgeç (Gastal & Oliveira, OpenCV edgePreservingFilter RECURS_FILTER) — değerler 0–1 */
function sumieRF(R, G, B, w, h, sS, sR){
  var n = w * h, dH = new Float32Array(n), dV = new Float32Array(n), N = 3, k = sS / sR;
  for (var y = 0; y < h; y++) for (var x = 0; x < w; x++){ var p = y * w + x;
    dH[p] = x > 0 ? 1 + k * (Math.abs(R[p] - R[p - 1]) + Math.abs(G[p] - G[p - 1]) + Math.abs(B[p] - B[p - 1])) : 1;
    dV[p] = y > 0 ? 1 + k * (Math.abs(R[p] - R[p - w]) + Math.abs(G[p] - G[p - w]) + Math.abs(B[p] - B[p - w])) : 1; }
  var vh = new Float32Array(n), vv = new Float32Array(n);
  for (var i = 0; i < N; i++){ var sH = sS * Math.sqrt(3) * Math.pow(2, N - i - 1) / Math.sqrt(Math.pow(4, N) - 1), la = -Math.sqrt(2) / sH;   // a = exp(la); a^d = exp(d·la)
    for (var q = 0; q < n; q++){ vh[q] = Math.exp(dH[q] * la); vv[q] = Math.exp(dV[q] * la); }
    for (var yy = 0; yy < h; yy++){ var o = yy * w, xx, v, p;
      for (xx = 1; xx < w; xx++){ p = o + xx; v = vh[p]; R[p] += v * (R[p - 1] - R[p]); G[p] += v * (G[p - 1] - G[p]); B[p] += v * (B[p - 1] - B[p]); }
      for (xx = w - 2; xx >= 0; xx--){ p = o + xx; v = vh[p + 1]; R[p] += v * (R[p + 1] - R[p]); G[p] += v * (G[p + 1] - G[p]); B[p] += v * (B[p + 1] - B[p]); } }
    for (var y4 = 1; y4 < h; y4++){ var o4 = y4 * w; for (var x4 = 0; x4 < w; x4++){ var p4 = o4 + x4, v3 = vv[p4]; R[p4] += v3 * (R[p4 - w] - R[p4]); G[p4] += v3 * (G[p4 - w] - G[p4]); B[p4] += v3 * (B[p4 - w] - B[p4]); } }
    for (var y5 = h - 2; y5 >= 0; y5--){ var o5 = y5 * w; for (var x5 = 0; x5 < w; x5++){ var p5 = o5 + x5, v4 = vv[p5 + w]; R[p5] += v4 * (R[p5 + w] - R[p5]); G[p5] += v4 * (G[p5 + w] - G[p5]); B[p5] += v4 * (B[p5 + w] - B[p5]); } } } }
/* Canny (L1 büyüklük, 3×3 Sobel), eşikler 40 / 110 */
function sumieCanny(g, w, h, lo, hi){
  var n = w * h, mag = new Float32Array(n), dir = new Uint8Array(n), e = new Uint8Array(n), st = [];
  for (var y = 1; y < h - 1; y++) for (var x = 1; x < w - 1; x++){ var p = y * w + x;
    var gx = (g[p - w + 1] + 2 * g[p + 1] + g[p + w + 1]) - (g[p - w - 1] + 2 * g[p - 1] + g[p + w - 1]);
    var gy = (g[p + w - 1] + 2 * g[p + w] + g[p + w + 1]) - (g[p - w - 1] + 2 * g[p - w] + g[p - w + 1]);
    mag[p] = Math.abs(gx) + Math.abs(gy); var ax = Math.abs(gx), ay = Math.abs(gy);
    dir[p] = ay <= ax * 0.4142 ? 0 : ay >= ax * 2.4142 ? 2 : (gx * gy > 0 ? 3 : 1); }
  for (var y2 = 1; y2 < h - 1; y2++) for (var x2 = 1; x2 < w - 1; x2++){ var q = y2 * w + x2, m = mag[q]; if (m <= lo) continue; var a, b;
    switch (dir[q]){ case 0: a = mag[q - 1]; b = mag[q + 1]; break; case 2: a = mag[q - w]; b = mag[q + w]; break; case 1: a = mag[q - w + 1]; b = mag[q + w - 1]; break; default: a = mag[q - w - 1]; b = mag[q + w + 1]; }
    if (m > a && m >= b){ if (m > hi){ e[q] = 2; st.push(q); } else e[q] = 1; } }
  while (st.length){ var s = st.pop(); for (var dy = -1; dy <= 1; dy++) for (var dx = -1; dx <= 1; dx++){ var t = s + dy * w + dx; if (e[t] === 1){ e[t] = 2; st.push(t); } } }
  var out = new Float32Array(n); for (var i = 0; i < n; i++) out[i] = e[i] === 2 ? 255 : 0; return out; }
/* ana işlem: ImageData (RGBA) → yeni ImageData; o = {sat, ink}; dokuYok = kâğıt dokusu ve kenar açılması eklenmez (büyük kayıtta sonra eklenir) */
function sumieIsle(im, o, dokuYok){
  var w = im.width, h = im.height, n = w * h, d = im.data, K = Math.max(w, h) / SUMIE_REF, rnd = sumieRng(7);
  var R = new Float32Array(n), G = new Float32Array(n), B = new Float32Array(n), gray = new Float32Array(n);
  for (var i = 0, j = 0; i < n; i++, j += 4){ R[i] = d[j]; G[i] = d[j + 1]; B[i] = d[j + 2]; gray[i] = 0.299 * d[j] + 0.587 * d[j + 1] + 0.114 * d[j + 2]; }
  // 1) boya tabanı
  var rad = Math.max(1, Math.round(4 * K)), sU = Math.max(0.8, 9 * K);
  for (var it = 0; it < (o.mode === 'yikama' ? 2 : 3); it++) sumieBilateral(R, G, B, w, h, rad, sU, 60);
  for (i = 0; i < n; i++){ R[i] /= 255; G[i] /= 255; B[i] /= 255; }
  sumieRF(R, G, B, w, h, Math.max(2, (o.mode === 'yikama' ? 40 : 80) * K), 0.35);
  if (o.mode === 'yikama') return sumieYikama(R, G, B, gray, w, h, K, o, rnd, dokuYok);
  // 2) soluk toprak tonları (HSV) + sıcak kâğıt
  var sat = o.sat, gx = [];
  for (i = 0; i < n; i++){ var r = Math.min(1, Math.max(0, R[i])) * 255, g = Math.min(1, Math.max(0, G[i])) * 255, b = Math.min(1, Math.max(0, B[i])) * 255;
    var mx = Math.max(r, g, b), mn = Math.min(r, g, b), V = mx, S = mx > 0 ? (mx - mn) / mx : 0, S2 = Math.min(1, S * sat), V2 = 255 * (0.18 + 0.82 * Math.pow(V / 255, 0.85)), sp = mx - mn;
    var tr = sp > 1e-6 ? (r - mn) / sp : 1, tg = sp > 1e-6 ? (g - mn) / sp : 1, tb = sp > 1e-6 ? (b - mn) / sp : 1;
    R[i] = V2 * (1 - S2 * (1 - tr)) * 0.88 + 232 * 0.12; G[i] = V2 * (1 - S2 * (1 - tg)) * 0.88 + 222 * 0.12; B[i] = V2 * (1 - S2 * (1 - tb)) * 0.88 + 205 * 0.12; }
  void gx;
  // 3) boya birikmesi
  var n1 = sumieGurultu(rnd, w, h, Math.max(2, 120 * K)), n2 = sumieGurultu(rnd, w, h, Math.max(2, 40 * K)), n3 = sumieGurultu(rnd, w, h, Math.max(2, 12 * K)), wash = new Float32Array(n), ort = 0, kv = 0;
  for (i = 0; i < n; i++){ wash[i] = 0.5 * n1[i] + 0.3 * n2[i] + 0.2 * n3[i]; ort += wash[i]; } ort /= n; for (i = 0; i < n; i++) kv += (wash[i] - ort) * (wash[i] - ort); var sd = Math.sqrt(kv / n) + 1e-6;
  for (i = 0; i < n; i++){ var m = 1 + 0.03 * (wash[i] - ort) / sd; R[i] *= m; G[i] *= m; B[i] *= m; }
  // 4) sumi mürekkebi
  var gb = sumieBlur(gray, w, h, Math.max(0.5, 1.1 * K)); for (i = 0; i < n; i++) gb[i] = Math.round(gb[i]);
  var ed = sumieCanny(gb, w, h, 40, 110), dil = new Float32Array(n);
  for (var y = 0; y < h; y++) for (var x = 0; x < w; x++){ var p = y * w + x, v = ed[p]; if (x > 0 && ed[p - 1] > v) v = ed[p - 1]; if (y > 0){ if (ed[p - w] > v) v = ed[p - w]; if (x > 0 && ed[p - w - 1] > v) v = ed[p - w - 1]; } dil[p] = v; }
  var eb = sumieBlur(dil, w, h, Math.max(0.6, 1.4 * K)), g1 = sumieBlur(gb, w, h, Math.max(0.5, 1.5 * K)), g4 = sumieBlur(gb, w, h, Math.max(1, 4 * K));
  var bas = sumieGurultu(rnd, w, h, Math.max(2, 30 * K)), INK = o.ink, ink = new Float32Array(n);
  for (i = 0; i < n; i++){ var dg = Math.min(1, Math.max(0, -(g1[i] - g4[i]) / 18)); var k = Math.min(1, Math.max(0, 0.55 * eb[i] / 255 + 0.45 * dg)) * (0.6 + 0.4 * bas[i]) * INK; ink[i] = k;
    R[i] = R[i] * (1 - k) + 55 * k; G[i] = G[i] * (1 - k) + 50 * k; B[i] = B[i] * (1 - k) + 48 * k; }
  if (!dokuYok) sumieDoku(R, G, B, w, h, K, rnd);
  var out = new ImageData(w, h), od = out.data;
  for (i = 0, j = 0; i < n; i++, j += 4){ od[j] = R[i]; od[j + 1] = G[i]; od[j + 2] = B[i]; od[j + 3] = 255; }
  return out; }

/* ===== 2.44 MÜREKKEP YIKAMA (sumi-e ink wash): gri mürekkep tonları, krem pirinç kâğıdı, yalnız sıcak/kızıl renkler kalır,
   kenarlar kâğıda dağılır (düzensiz leke kenarı, birikmiş mürekkep, altta damla, sıçrama). o = {sat: renk vurgusu 0–1.2, ink: çizgi 0–1, kenar: dağılma 0–1, ton: vurgu genişliği (0 = yalnız kızıl, 1 = turuncu-sarı da)} */
var SUMIE_KAGIT = [239, 231, 218], SUMIE_MUREKKEP = [34, 32, 33];
function sumieSS(a, b, x){ var t = Math.min(1, Math.max(0, (x - a) / (b - a))); return t * t * (3 - 2 * t); }
function sumieYikama(R, G, B, gray, w, h, K, o, rnd, dokuYok){
  var n = w * h, i, P = SUMIE_KAGIT, Q = SUMIE_MUREKKEP, sat = o.sat, kenar = o.kenar == null ? 0.6 : o.kenar, ton = o.ton || 0;
  // boya birikmesi + ince taneleşme
  var n1 = sumieGurultu(rnd, w, h, Math.max(2, 120 * K)), n2 = sumieGurultu(rnd, w, h, Math.max(2, 40 * K)), n3 = sumieGurultu(rnd, w, h, Math.max(2, 12 * K));
  var tn = new Float32Array(n); for (i = 0; i < n; i++) tn[i] = sumieGauss(rnd); tn = sumieBlur(tn, w, h, Math.max(0.5, 1.0 * K));
  var oR = new Float32Array(n), oG = new Float32Array(n), oB = new Float32Array(n), D = new Float32Array(n);
  for (i = 0; i < n; i++){
    var r = Math.min(1, Math.max(0, R[i])), g = Math.min(1, Math.max(0, G[i])), b = Math.min(1, Math.max(0, B[i]));
    var L = 0.299 * r + 0.587 * g + 0.114 * b, mx = Math.max(r, g, b), mn = Math.min(r, g, b), S = mx > 1e-4 ? (mx - mn) / mx : 0;
    // ton → mürekkep yoğunluğu: parlaklar kâğıda açılır, koyular derin mürekkep
    var t = Math.pow(sumieSS(0.0, 0.78, L), 0.75), d = Math.pow(1 - t, 1.25) * 0.84;
    var wz = (0.5 * n1[i] + 0.3 * n2[i] + 0.2 * n3[i] - 0.5) * 2;   // −1…1
    d = Math.min(1, Math.max(0, d * (1 + 0.16 * wz * (0.4 + 2.4 * d * (1 - d))) + tn[i] * 0.05 * d)); D[i] = d;
    var v0 = P[0] * (1 - d) + Q[0] * d, v1 = P[1] * (1 - d) + Q[1] * d, v2 = P[2] * (1 - d) + Q[2] * d;
    // kızıl / toprak tonu vurgusu: ton 345°–35°, yeterli doygunluk
    var hu = 0; if (mx - mn > 1e-4){ if (mx === r) hu = 60 * (((g - b) / (mx - mn)) % 6); else if (mx === g) hu = 60 * ((b - r) / (mx - mn) + 2); else hu = 60 * ((r - g) / (mx - mn) + 4); if (hu < 0) hu += 360; }
    var hd = hu > 180 ? 360 - hu : hu, hw = 1 - sumieSS(14 + 46 * ton, 30 + 50 * ton, hd);
    var ca = Math.min(1, sat * (hw * sumieSS(0.28, 0.6, S) * sumieSS(0.06, 0.22, L) * 0.95 + 0.04));
    var Ls = L + 1e-3, cr = 1 + (r / Ls - 1) * 0.7, cg = 1 + (g / Ls - 1) * 0.7, cb = 1 + (b / Ls - 1) * 0.7;
    oR[i] = v0 * (1 - ca) + Math.min(255, v0 * cr) * ca; oG[i] = v1 * (1 - ca) + Math.min(255, v1 * cg) * ca; oB[i] = v2 * (1 - ca) + Math.min(255, v2 * cb) * ca;
  }
  // mürekkep çizgisi (Canny + DoG), fırça baskısı
  var gb = sumieBlur(gray, w, h, Math.max(0.5, 1.1 * K)); for (i = 0; i < n; i++) gb[i] = Math.round(gb[i]);
  var ed = sumieCanny(gb, w, h, 35, 100), dil = new Float32Array(n);
  for (var y = 0; y < h; y++) for (var x = 0; x < w; x++){ var p = y * w + x, vv = ed[p]; if (x > 0 && ed[p - 1] > vv) vv = ed[p - 1]; if (y > 0){ if (ed[p - w] > vv) vv = ed[p - w]; if (x > 0 && ed[p - w - 1] > vv) vv = ed[p - w - 1]; } dil[p] = vv; }
  var eb = sumieBlur(dil, w, h, Math.max(0.6, 1.4 * K)), g1 = sumieBlur(gb, w, h, Math.max(0.5, 1.5 * K)), g4 = sumieBlur(gb, w, h, Math.max(1, 4 * K)), bas = sumieGurultu(rnd, w, h, Math.max(2, 30 * K));
  for (i = 0; i < n; i++){ var dg = Math.min(1, Math.max(0, -(g1[i] - g4[i]) / 18)), k = Math.min(1, Math.max(0, 0.5 * eb[i] / 255 + 0.5 * dg)) * (0.55 + 0.45 * bas[i]) * o.ink * (0.6 + 0.4 * Math.min(1, D[i] * 1.6)) * 0.85;
    oR[i] = oR[i] * (1 - k) + Q[0] * k; oG[i] = oG[i] * (1 - k) + Q[1] * k; oB[i] = oB[i] * (1 - k) + Q[2] * k; }
  // kenarların kâğıda dağılması
  var Mc = new Float32Array(n);   // 2.45: görüntünün kendisi (sızma / damla / sıçrama hariç) — şeffaf kâğıtta tam opak kalır
  if (kenar > 0.01 && !o.sizma){   // 2.44 görünümü: kenar kâğıda solar (sızma yok)
    var f1 = sumieGurultu(rnd, w, h, Math.max(3, 260 * K)), f2 = sumieGurultu(rnd, w, h, Math.max(2, 90 * K)), f3 = sumieGurultu(rnd, w, h, Math.max(2, 28 * K)), f4 = sumieGurultu(rnd, w, h, Math.max(2, 9 * K));
    var M = new Float32Array(n), mL = 0.02 + 0.05 * kenar, mR = mL, mT = 0.03 + 0.06 * kenar, mB = 0.0 + 0.02 * kenar, bw = 0.14 + 0.16 * kenar;
    for (var y2 = 0; y2 < h; y2++) for (var x2 = 0; x2 < w; x2++){ var q = y2 * w + x2, nx = x2 / w, ny = y2 / h;
      var inr = Math.min((nx - mL) / bw, (1 - mR - nx) / bw, (ny - mT) / (bw * 1.1), (1 - mB - ny) / (bw * 0.7));
      var fb = 0.6 * f1[q] + 0.28 * f2[q] + 0.09 * f3[q] + 0.03 * f4[q] - 0.5;
      var lum = (oR[q] * 0.299 + oG[q] * 0.587 + oB[q] * 0.114) / 255;   // açık alanlar (gök) biraz daha kolay dağılır
      M[q] = sumieSS(0.0, 0.22, inr + fb * (0.45 + 0.45 * kenar) - Math.max(0, lum - 0.75) * 0.5 * kenar); }
    M = sumieBlur(M, w, h, Math.max(0.6, 1.2 * K));
    for (i = 0; i < n; i++){ var m = M[i], band = Math.min(1, m * (1 - m) * 4); band = band * band;
      // ıslak kenarda biriken mürekkep
      var a = band * 0.10 * (0.4 + f3[i]) * Math.min(1, D[i] * 2);
      var rr = oR[i] * (1 - a) + Q[0] * a, gg = oG[i] * (1 - a) + Q[1] * a, bb2 = oB[i] * (1 - a) + Q[2] * a;
      oR[i] = P[0] * (1 - m) + rr * m; oG[i] = P[1] * (1 - m) + gg * m; oB[i] = P[2] * (1 - m) + bb2 * m; Mc[i] = m; }
    // damlalar (altta) ve sıçramalar (kenar boyunca)
    function nokta(cx, cy, rad, al, renk){ var r0 = Math.ceil(rad + 1); for (var yy = Math.max(0, cy - r0); yy <= Math.min(h - 1, cy + r0); yy++) for (var xx = Math.max(0, cx - r0); xx <= Math.min(w - 1, cx + r0); xx++){
        var dd = Math.hypot(xx - cx, yy - cy), aa = al * (1 - sumieSS(rad - 0.8, rad + 0.8, dd)); if (aa <= 0) continue; var qq = yy * w + xx;
        oR[qq] = oR[qq] * (1 - aa) + renk[0] * aa; oG[qq] = oG[qq] * (1 - aa) + renk[1] * aa; oB[qq] = oB[qq] * (1 - aa) + renk[2] * aa; } }
    var damla = Math.round(4 + 10 * kenar);
    for (var j = 0; j < damla; j++){ var dx0 = Math.round(w * (0.12 + 0.76 * rnd())), yb = -1;
      for (var yy2 = h - 1; yy2 > h * 0.5; yy2--){ if (M[yy2 * w + dx0] > 0.55){ yb = yy2; break; } } if (yb < 0) continue;
      var c0 = [oR[yb * w + dx0], oG[yb * w + dx0], oB[yb * w + dx0]], koyu = (c0[0] + c0[1] + c0[2]) / 3; if (koyu > 175) continue;
      var uz = h * (0.015 + 0.07 * rnd() * kenar), gen = Math.max(1, (1.5 + 3 * rnd()) * K * 1.6);
      for (var s2 = 0; s2 < uz; s2 += Math.max(1, gen * 0.5)){ var tt = s2 / uz; nokta(dx0 + Math.round(Math.sin(s2 * 0.02) * K), Math.round(yb + s2), gen * (1 - 0.45 * tt), 0.75 * (1 - 0.6 * tt), c0); }
      nokta(dx0, Math.round(yb + uz), gen * 1.5, 0.6, c0); }
    var sic = Math.round(15 + 45 * kenar), dene = 0;
    while (sic > 0 && dene++ < 20000){ var sx = Math.floor(rnd() * w), sy = Math.floor(rnd() * h), mm = M[sy * w + sx]; if (mm < 0.01 || mm > 0.3) continue;
      var tonA = 0.35 + 0.5 * rnd(), cc = [Q[0] * tonA + P[0] * (1 - tonA), Q[1] * tonA + P[1] * (1 - tonA), Q[2] * tonA + P[2] * (1 - tonA)];
      nokta(sx, sy, Math.max(0.8, (0.6 + Math.pow(rnd(), 3) * 5) * K * 1.4), 0.5 + 0.4 * rnd(), cc); sic--; }
  }
  else if (kenar > 0.01){   // 2.45: mürekkep sızması
    var f1 = sumieGurultu(rnd, w, h, Math.max(3, 260 * K)), f2 = sumieGurultu(rnd, w, h, Math.max(2, 90 * K)), f3 = sumieGurultu(rnd, w, h, Math.max(2, 28 * K)), f4 = sumieGurultu(rnd, w, h, Math.max(2, 9 * K));
    var M = new Float32Array(n), H = new Float32Array(n), mL = 0.02 + 0.05 * kenar, mR = mL, mT = 0.03 + 0.06 * kenar, mB = 0.0 + 0.02 * kenar, bw = 0.14 + 0.16 * kenar;
    var uzan = 0.08 + 0.12 * kenar;   // mürekkebin görüntünün dışına sızma payı
    for (var y2 = 0; y2 < h; y2++) for (var x2 = 0; x2 < w; x2++){ var q = y2 * w + x2, nx = x2 / w, ny = y2 / h;
      var inr = Math.min((nx - mL) / bw, (1 - mR - nx) / bw, (ny - mT) / (bw * 1.1), (1 - mB - ny) / (bw * 0.7));
      var fb = 0.6 * f1[q] + 0.28 * f2[q] + 0.09 * f3[q] + 0.03 * f4[q] - 0.5;
      var lum = (oR[q] * 0.299 + oG[q] * 0.587 + oB[q] * 0.114) / 255;   // açık alanlar (gök) biraz daha kolay dağılır
      var V = inr + fb * (0.45 + 0.45 * kenar) - Math.max(0, lum - 0.75) * 0.5 * kenar;
      M[q] = sumieSS(0.0, 0.22, V);
      // sızan mürekkep: saçaklı (ince gürültü), keskin kenarlı ıslak leke
      H[q] = sumieSS(-0.015, 0.02, V + uzan * (-0.45 + 1.7 * f1[q] + 0.5 * f2[q]) + (f4[q] - 0.5) * 0.16 + (f3[q] - 0.5) * 0.12); }   // büyük gürültü: yer yer sızar, yer yer hiç
    M = sumieBlur(M, w, h, Math.max(0.6, 1.2 * K)); H = sumieBlur(H, w, h, Math.max(0.5, 0.8 * K));
    // sızan mürekkebin rengi: görüntünün çok bulanık hâli + mürekkep (renkler kenara akar)
    var bR = sumieBlur(oR, w, h, Math.max(2, 22 * K)), bG = sumieBlur(oG, w, h, Math.max(2, 22 * K)), bB = sumieBlur(oB, w, h, Math.max(2, 22 * K));
    for (i = 0; i < n; i++){ var m = M[i], band = Math.min(1, m * (1 - m) * 4); band = band * band;
      // ıslak kenarda biriken mürekkep (iç kenar)
      var a = band * 0.38 * (0.45 + f3[i]) * Math.min(1, D[i] * 2 + 0.35);
      var rr = oR[i] * (1 - a) + Q[0] * a, gg = oG[i] * (1 - a) + Q[1] * a, bb2 = oB[i] * (1 - a) + Q[2] * a;
      var hh = H[i] * (1 - m), rim = Math.min(1, H[i] * (1 - H[i]) * 4); rim = rim * rim * (1 - m);
      var dam = Math.pow(1 - Math.abs(2 * f3[i] - 1), 5) * 0.22 + Math.pow(1 - Math.abs(2 * f2[i] - 1), 8) * 0.3;   // karnabahar / damar izleri
      var yog = Math.min(0.92, hh * (0.18 + 0.4 * f2[i] + 0.16 * (f4[i] - 0.5) + dam) + rim * 0.6);   // seyreltik yıkama + damarlar + koyu saçak kenarı
      var hr = bR[i] * 0.45 + Q[0] * 0.55, hg = bG[i] * 0.45 + Q[1] * 0.55, hb = bB[i] * 0.45 + Q[2] * 0.55;
      var pr = P[0] * (1 - yog) + hr * yog, pg = P[1] * (1 - yog) + hg * yog, pb = P[2] * (1 - yog) + hb * yog;
      oR[i] = pr * (1 - m) + rr * m; oG[i] = pg * (1 - m) + gg * m; oB[i] = pb * (1 - m) + bb2 * m; Mc[i] = m; M[i] = Math.max(m, H[i]); }
    // damlalar (altta) ve sıçramalar (kenar boyunca)
    function nokta2(cx, cy, rad, al, renk){ var r0 = Math.ceil(rad + 1); for (var yy = Math.max(0, cy - r0); yy <= Math.min(h - 1, cy + r0); yy++) for (var xx = Math.max(0, cx - r0); xx <= Math.min(w - 1, cx + r0); xx++){
        var dd = Math.hypot(xx - cx, yy - cy), aa = al * (1 - sumieSS(rad - 0.8, rad + 0.8, dd)); if (aa <= 0) continue; var qq = yy * w + xx;
        oR[qq] = oR[qq] * (1 - aa) + renk[0] * aa; oG[qq] = oG[qq] * (1 - aa) + renk[1] * aa; oB[qq] = oB[qq] * (1 - aa) + renk[2] * aa; } }
    var damla = Math.round(4 + 9 * kenar);
    for (var j = 0; j < damla; j++){ var dx0 = Math.round(w * (0.12 + 0.76 * rnd())), yb = -1;
      for (var yy2 = h - 1; yy2 > h * 0.5; yy2--){ if (M[yy2 * w + dx0] > 0.55){ yb = yy2; break; } } if (yb < 0) continue;
      var c0 = [oR[yb * w + dx0], oG[yb * w + dx0], oB[yb * w + dx0]], koyu = (c0[0] + c0[1] + c0[2]) / 3; if (koyu > 200) continue; var kk = 0.35; c0 = [c0[0] * (1 - kk) + Q[0] * kk, c0[1] * (1 - kk) + Q[1] * kk, c0[2] * (1 - kk) + Q[2] * kk];
      var uz = h * (0.03 + 0.11 * rnd() * (0.4 + kenar)), gen = Math.max(1, (1.8 + 3.5 * rnd()) * K * 1.7);
      for (var s2 = 0; s2 < uz; s2 += Math.max(1, gen * 0.5)){ var tt = s2 / uz; nokta2(dx0 + Math.round(Math.sin(s2 * 0.02) * K), Math.round(yb + s2), gen * (1 - 0.45 * tt), 0.85 * (1 - 0.45 * tt), c0); }
      nokta2(dx0, Math.round(yb + uz), gen * 1.5, 0.6, c0); }
    var sic = Math.round(25 + 80 * kenar), dene = 0;
    while (sic > 0 && dene++ < 40000){ var sx = Math.floor(rnd() * w), sy = Math.floor(rnd() * h), mm = M[sy * w + sx]; if (mm > 0.35) continue;
      // kenara yakın olsun: biraz içeride ya da dışarıya fırlamış
      var yak = 0; for (var t3 = 0; t3 < 6; t3++){ var ax = Math.min(w - 1, Math.max(0, sx + Math.round((rnd() - 0.5) * 120 * K))), ay = Math.min(h - 1, Math.max(0, sy + Math.round((rnd() - 0.5) * 120 * K))); if (M[ay * w + ax] > 0.5) yak++; } if (!yak) continue;
      var tonA = 0.45 + 0.5 * rnd(), cc = [Q[0] * tonA + P[0] * (1 - tonA), Q[1] * tonA + P[1] * (1 - tonA), Q[2] * tonA + P[2] * (1 - tonA)];
      var rad0 = Math.max(0.8, (0.7 + Math.pow(rnd(), 2.5) * 9) * K * 1.4); nokta2(sx, sy, rad0, 0.6 + 0.35 * rnd(), cc);
      if (rad0 > 4 * K){ var uydu = 2 + Math.floor(rnd() * 5); for (var u = 0; u < uydu; u++){ var an = rnd() * 6.283, ds = rad0 * (1.6 + rnd() * 3); nokta2(Math.round(sx + Math.cos(an) * ds), Math.round(sy + Math.sin(an) * ds), Math.max(0.7, rad0 * (0.12 + 0.25 * rnd())), 0.7, cc); } }
      sic--; }
  }
  if (!dokuYok){ sumieDoku(oR, oG, oB, w, h, K, rnd, true); }
  var out = new ImageData(w, h), od = out.data;
  for (i = 0; i < n; i++){ var j4 = i * 4; od[j4] = oR[i]; od[j4 + 1] = oG[i]; od[j4 + 2] = oB[i]; od[j4 + 3] = 255; }
  out.maske = kenar > 0.01 ? Mc : null; return out; }
/* 5–6) kâğıt lifi + kenarda kâğıda açılma (yerinde, Float32 kanallar) */
function sumieDoku(R, G, B, w, h, K, rnd, vinyetYok){
  var n = w * h, a = new Float32Array(n), b = new Float32Array(n), i;
  for (i = 0; i < n; i++) a[i] = sumieGauss(rnd); a = sumieBlur(a, w, h, Math.max(0.5, 1.2 * K));
  // düşük frekanslı lif: küçük ızgarada üret, büyüt (aynı görünüm, hızlı)
  var sc = Math.max(1, Math.round(3 * K)), lw = Math.max(2, Math.ceil(w / sc)), lh = Math.max(2, Math.ceil(h / sc)), lo = new Float32Array(lw * lh);
  for (i = 0; i < lo.length; i++) lo[i] = sumieGauss(rnd); lo = sumieBlur(lo, lw, lh, Math.max(0.5, 6 * K / sc)); var lb = sumieKubik(lo, lw, lh, w, h);
  var kz = 1 / sc; void b;   // küçük ızgarada bulanık gürültünün sapması sc kat büyük → denkle
  for (var y = 0; y < h; y++) for (var x = 0; x < w; x++){ var p = y * w + x, fb = (a[p] * 0.6 + lb[p] * kz * 0.5) * 3.5;
    var dx = (x - w / 2) / (w / 2), dy = (y - h / 2) / (h / 2), dd = Math.sqrt(dx * dx + dy * dy), fd = vinyetYok ? 0 : Math.min(1, Math.max(0, (dd - 0.85) / 0.6)) * 0.45;
    R[p] = (R[p] + fb) * (1 - fd) + 243 * fd; G[p] = (G[p] + fb) * (1 - fd) + 238 * fd; B[p] = (B[p] + fb) * (1 - fd) + 228 * fd; } }
/* tuvale uygula (kayıt): büyükse 2600'de boyar, büyütür, kâğıt dokusunu tam çözünürlükte ekler; amt < 100 ise orijinalle karıştırır */
function sumieTuvale(cv, o){
  var W = cv.width, H = cv.height, uz = Math.max(W, H), x = cv.getContext('2d', {willReadFrequently: true}), amt = (o.amt == null ? 100 : o.amt) / 100, mask = null;
  var orj = amt < 1 ? x.getImageData(0, 0, W, H) : null;
  if (uz <= SUMIE_ISLEM){ var r0 = sumieIsle(x.getImageData(0, 0, W, H), o); mask = r0.maske || null; x.putImageData(r0, 0, 0); }
  else { var k = SUMIE_ISLEM / uz, w = Math.round(W * k), h = Math.round(H * k), c = document.createElement('canvas'); c.width = w; c.height = h; var cx = c.getContext('2d', {willReadFrequently: true}); cx.imageSmoothingQuality = 'high'; cx.drawImage(cv, 0, 0, w, h);
    var r1 = sumieIsle(cx.getImageData(0, 0, w, h), o, true); cx.putImageData(r1, 0, 0); x.imageSmoothingEnabled = true; x.imageSmoothingQuality = 'high'; x.drawImage(c, 0, 0, W, H); c.width = 0;
    if (o.seffaf && r1.maske){ var mc = document.createElement('canvas'); mc.width = w; mc.height = h; var mi = new ImageData(w, h); for (var q0 = 0; q0 < w * h; q0++){ var mv = r1.maske[q0] * 255; mi.data[q0 * 4] = mi.data[q0 * 4 + 1] = mi.data[q0 * 4 + 2] = mv; mi.data[q0 * 4 + 3] = 255; }
      mc.getContext('2d').putImageData(mi, 0, 0); var bc = document.createElement('canvas'); bc.width = W; bc.height = H; var bx = bc.getContext('2d', {willReadFrequently: true}); bx.imageSmoothingQuality = 'high'; bx.drawImage(mc, 0, 0, W, H);
      var bd = bx.getImageData(0, 0, W, H).data; mask = new Float32Array(W * H); for (var q1 = 0; q1 < W * H; q1++) mask[q1] = bd[q1 * 4] / 255; mc.width = 0; bc.width = 0; }
    var im = x.getImageData(0, 0, W, H), d = im.data, n = W * H, R = new Float32Array(n), G = new Float32Array(n), B = new Float32Array(n), i, j;
    for (i = 0, j = 0; i < n; i++, j += 4){ R[i] = d[j]; G[i] = d[j + 1]; B[i] = d[j + 2]; }
    sumieDoku(R, G, B, W, H, uz / SUMIE_REF, sumieRng(11), o.mode === 'yikama'); for (i = 0, j = 0; i < n; i++, j += 4){ d[j] = R[i]; d[j + 1] = G[i]; d[j + 2] = B[i]; } x.putImageData(im, 0, 0); }
  if (orj){ var y2 = x.getImageData(0, 0, W, H), yd = y2.data, od = orj.data; for (var q = 0; q < yd.length; q += 4){ yd[q] = od[q] + (yd[q] - od[q]) * amt; yd[q + 1] = od[q + 1] + (yd[q + 1] - od[q + 1]) * amt; yd[q + 2] = od[q + 2] + (yd[q + 2] - od[q + 2]) * amt; } x.putImageData(y2, 0, 0); }
  if (o.seffaf) sumieSeffaf(x, W, H, mask, o.mode === 'yikama');
  return cv; }
/* 2.45: şeffaf kâğıt (yalnız PNG kayıt) — resmin kendisi opak kalır; dışındaki kâğıt saydam olur. Kenardaki sızan mürekkep, damla ve
   sıçrama "renkten saydamlığa" ile ayrıştırılır (piksel = kâğıt·(1−a) + mürekkep·a), kâğıt renginin üstüne konunca önizlemeyle aynı görünür. */
function sumieSeffaf(x, W, H, mask, yikama){ var im = x.getImageData(0, 0, W, H), d = im.data, P = SUMIE_KAGIT;
  for (var i = 0, p4 = 0; p4 < d.length; i++, p4 += 4){
    // resmin kendisi opak kalır: yıkamada leke maskesi, klasikte kenar açılması dışı
    var g = 1; if (yikama){ g = mask ? mask[i] : 1; } else { var px = i % W, py = (i - px) / W, dx = (px - W / 2) / (W / 2), dy = (py - H / 2) / (H / 2); g = 1 - Math.min(1, Math.max(0, (Math.sqrt(dx * dx + dy * dy) - 0.85) / 0.6)); }
    var a = 0; for (var c = 0; c < 3; c++){ var v = d[p4 + c], p = P[c], t = v < p ? (p - v) / p : v > p ? (v - p) / (255 - p) : 0; if (t > a) a = t; }
    if (a < 0.07 && g < 0.5) a = 0;   // kâğıt lifi dokusu benek bırakmasın
    var A = Math.max(g, a); if (A < 0.004){ d[p4] = d[p4 + 1] = d[p4 + 2] = d[p4 + 3] = 0; continue; }
    for (var c2 = 0; c2 < 3; c2++){ var cc = (d[p4 + c2] - P[c2] * (1 - A)) / A; d[p4 + c2] = cc < 0 ? 0 : cc > 255 ? 255 : cc; }
    d[p4 + 3] = Math.round(A * d[p4 + 3]); }
  x.putImageData(im, 0, 0); }
function sumieAyar(s){ var z = s && s.sumie; if (!z || !z.id) return null; var hz = SUMIE_HAZIR.find(function(q){ return q.id === z.id; }) || SUMIE_HAZIR[0];
  return {id: z.id, n: hz.n, mode: hz.mode || '', amt: z.amt == null ? 100 : z.amt, sat: z.sat == null ? hz.sat : z.sat, ink: z.ink == null ? hz.ink : z.ink, kenar: z.kenar == null ? (hz.kenar || 0) : z.kenar, ton: hz.ton || 0, sizma: !!hz.sizma, seffaf: !!z.seffaf}; }
/* --- 2.43: Mürekkep & Sulu Boya — önizleme katmanı, kayıt, filtre paneli --- */
const _sm={key:null,hazir:false,t:0,kk:null};
function sumieGLOku(w,h){ const gl=ED.pipe.gl, rw=Math.min(w,gl.drawingBufferWidth), rh=Math.min(h,gl.drawingBufferHeight), px=new Uint8Array(rw*rh*4); gl.readPixels(0,0,rw,rh,gl.RGBA,gl.UNSIGNED_BYTE,px);
  const im=new ImageData(rw,rh), row=rw*4; for(let y=0;y<rh;y++) im.data.set(px.subarray((rh-1-y)*row,(rh-y)*row),y*row); for(let k=3;k<im.data.length;k+=4) im.data[k]=255; return im; }
function sumieCiz(w,h){ const st=ED.state, ef=effective(st); _glAdim="sulu boya "+w+"×"+h; ED.pipe.render(ef,w,h,{hasMask:st.strokes.length>0,lut3Amt:prepPipe(ef)}); return sumieGLOku(w,h); }
function sumieKarisim(im,orj,amt){ if(amt>=1) return im; const a=im.data,o=orj.data; for(let i=0;i<a.length;i+=4){ a[i]=o[i]+(a[i]-o[i])*amt; a[i+1]=o[i+1]+(a[i+1]-o[i+1])*amt; a[i+2]=o[i+2]+(a[i+2]-o[i+2])*amt; } return im; }
function sumieOnizle(){ let c=$("#smCv"); const z=sumieAyar(ED.state);
  if(!z||cropMode()||ED.showOrig||ED.split||(ED.showMask&&ED.tab==="brush")||(ED.lmShow&&ED.lmOpen)){ if(c) c.hidden=true; return; }
  if(!c){ c=el("canvas",{id:"smCv",class:"tx-cv"}); $("#gl").after(c); c.width=0; }
  const st0=deep(ED.state); st0.sumie=null; st0.texts=[]; const key=JSON.stringify([st0,z.id,z.sat,z.ink,z.amt,z.kenar,ED.rec&&ED.rec.id,ED.pW,ED.pH]);
  if(_sm.key!==key){ _sm.key=key; _sm.hazir=false; clearTimeout(_sm.t); _sm.t=setTimeout(()=>sumieHesapla(key),160); }
  c.hidden=!c.width; }
function sumieHesapla(key){ if(_sm.key!==key||!ED.pipe||!ED.state||ED.pipe.gl.isContextLost()) return; const z=sumieAyar(ED.state); if(!z) return;
  const [ow,oh]=outDims(), M=glHafif()?720:1100, k=Math.min(1,M/Math.max(ow,oh)), w=Math.max(8,Math.round(ow*k)), h=Math.max(8,Math.round(oh*k));
  try{ const orj=sumieCiz(w,h); const im=sumieKarisim(sumieIsle(orj,z),orj,z.amt/100); const c=$("#smCv"); if(c){ c.width=im.width; c.height=im.height; c.getContext("2d").putImageData(im,0,0); } _sm.hazir=true; }
  catch(e){ console.warn(e); } finally{ renderNow(); } }
function sumieKucukler(btns){ if(!ED.pipe||!ED.state||ED.pipe.gl.isContextLost()) return; const st0=deep(ED.state); st0.sumie=null; st0.texts=[];
  const key=JSON.stringify([st0,ED.rec&&ED.rec.id]); const boya=()=>btns.forEach(b=>{ const t=_sm.kk&&_sm.kk.c[b._id]; if(t) thumbBoya(b,t); });
  if(_sm.kk&&_sm.kk.key===key&&SUMIE_HAZIR.every(q=>_sm.kk.c[q.id])){ boya(); return; }
  setTimeout(()=>{ if(!btns[0]||!btns[0].isConnected) return; const [ow,oh]=outDims(), k=Math.min(1,420/Math.max(ow,oh)), w=Math.max(8,Math.round(ow*k)), h=Math.max(8,Math.round(oh*k));
    try{ const orj=sumieCiz(w,h), c={}; const t0=document.createElement("canvas"); t0.width=w; t0.height=h; t0.getContext("2d").putImageData(orj,0,0); c[""]=t0;
      _sm.kk={key,c}; boya(); let i=0; const sira=()=>{ if(_sm.kk.key!==key||!btns[0].isConnected||i>=SUMIE_HAZIR.length) return; const hz=SUMIE_HAZIR[i++];
        try{ const t=document.createElement("canvas"); t.width=w; t.height=h; t.getContext("2d").putImageData(sumieIsle(orj,hz),0,0); c[hz.id]=t; boya(); }catch(e){ console.warn(e); } setTimeout(sira,30); }; setTimeout(sira,30); } catch(e){ console.warn(e); } finally{ renderNow(); } },90); }
function sumiePanel(add){ const s=ED.state, z=sumieAyar(s);
  add(el("div",{class:"subhead"},"🖌️ Sulu boya · Sumi-e"));
  const strip=el("div",{class:"presets"});
  const mk=(id,name)=>{ const c=el("canvas",{width:152,height:152}); const on=(z?z.id:"")===id;
    const b=el("button",{class:"pz"+(on?" on":""),"aria-pressed":on,onclick:()=>{ if(!id||on){ s.sumie=null; commit("Sulu boya kaldırıldı"); } else { const hz=SUMIE_HAZIR.find(q=>q.id===id); s.sumie={id,amt:(s.sumie&&s.sumie.amt!=null)?s.sumie.amt:100,sat:hz.sat,ink:hz.ink}; if(hz.mode) s.sumie.kenar=hz.kenar; commit("Sulu boya: "+name); } renderPanel(); requestRender(); markTabs(); }},c,name); b._c=c; b._id=id; return b; };
  const items=[mk("","Kapalı"),...SUMIE_HAZIR.map(q=>mk(q.id,q.n))]; strip.append(...items); add(strip);
  if(z){ const hz=SUMIE_HAZIR.find(q=>q.id===z.id)||SUMIE_HAZIR[0];
    add(slider({id:"smamt",label:"Yoğunluk",min:0,max:100,get:()=>s.sumie.amt!=null?s.sumie.amt:100,set:v=>{ s.sumie.amt=v; },def:100,fmt:v=>v+"%",commitLabel:"Sulu boya yoğunluğu"}));
    add(slider({id:"smsat",label:hz.mode?"Renk vurgusu":"Renk",min:0,max:120,get:()=>Math.round((s.sumie.sat!=null?s.sumie.sat:hz.sat)*100),set:v=>{ s.sumie.sat=v/100; },def:Math.round(hz.sat*100),fmt:v=>v+"%",commitLabel:"Sulu boya rengi"}));
    add(slider({id:"smink",label:"Mürekkep",min:0,max:100,get:()=>Math.round((s.sumie.ink!=null?s.sumie.ink:hz.ink)*100),set:v=>{ s.sumie.ink=v/100; },def:Math.round(hz.ink*100),fmt:v=>v+"%",commitLabel:"Mürekkep çizgisi"}));
    if(hz.mode) add(slider({id:"smken",label:"Kenar dağılması",min:0,max:100,get:()=>Math.round((s.sumie.kenar!=null?s.sumie.kenar:hz.kenar)*100),set:v=>{ s.sumie.kenar=v/100; },def:Math.round(hz.kenar*100),fmt:v=>v+"%",commitLabel:"Kenar dağılması"}));
    { const sf=!!s.sumie.seffaf; add(el("div",{class:"btn-row"},el("button",{class:"btn"+(sf?" pri":""),"aria-pressed":sf,onclick:()=>{ s.sumie.seffaf=!sf; commit(sf?"Şeffaf kâğıt kapalı":"Şeffaf kâğıt açık"); renderPanel(); if(!sf&&ED.exp.fmt!=="png") toast("Şeffaflık yalnız PNG kayıtta olur (Kaydet › biçim: PNG)."); }},(sf?"✓ ":"")+"Şeffaf kâğıt (PNG)"))); }
    add(el("p",{class:"note",style:"margin:0"},"Önizleme küçük boyutta hesaplanır; kayıt tam çözünürlükte, sohbetteki örnekle aynı yöntemle yapılır. Yazı ve imza bu efektin üstünde kalır.")); }
  requestAnimationFrame(()=>sumieKucukler(items)); }
