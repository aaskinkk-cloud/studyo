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
  for (var it = 0; it < 3; it++) sumieBilateral(R, G, B, w, h, rad, sU, 60);
  for (i = 0; i < n; i++){ R[i] /= 255; G[i] /= 255; B[i] /= 255; }
  sumieRF(R, G, B, w, h, Math.max(2, 80 * K), 0.35);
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
/* 5–6) kâğıt lifi + kenarda kâğıda açılma (yerinde, Float32 kanallar) */
function sumieDoku(R, G, B, w, h, K, rnd){
  var n = w * h, a = new Float32Array(n), b = new Float32Array(n), i;
  for (i = 0; i < n; i++) a[i] = sumieGauss(rnd); a = sumieBlur(a, w, h, Math.max(0.5, 1.2 * K));
  // düşük frekanslı lif: küçük ızgarada üret, büyüt (aynı görünüm, hızlı)
  var sc = Math.max(1, Math.round(3 * K)), lw = Math.max(2, Math.ceil(w / sc)), lh = Math.max(2, Math.ceil(h / sc)), lo = new Float32Array(lw * lh);
  for (i = 0; i < lo.length; i++) lo[i] = sumieGauss(rnd); lo = sumieBlur(lo, lw, lh, Math.max(0.5, 6 * K / sc)); var lb = sumieKubik(lo, lw, lh, w, h);
  var kz = 1 / sc; void b;   // küçük ızgarada bulanık gürültünün sapması sc kat büyük → denkle
  for (var y = 0; y < h; y++) for (var x = 0; x < w; x++){ var p = y * w + x, fb = (a[p] * 0.6 + lb[p] * kz * 0.5) * 3.5;
    var dx = (x - w / 2) / (w / 2), dy = (y - h / 2) / (h / 2), dd = Math.sqrt(dx * dx + dy * dy), fd = Math.min(1, Math.max(0, (dd - 0.85) / 0.6)) * 0.45;
    R[p] = (R[p] + fb) * (1 - fd) + 243 * fd; G[p] = (G[p] + fb) * (1 - fd) + 238 * fd; B[p] = (B[p] + fb) * (1 - fd) + 228 * fd; } }
/* tuvale uygula (kayıt): büyükse 2600'de boyar, büyütür, kâğıt dokusunu tam çözünürlükte ekler; amt < 100 ise orijinalle karıştırır */
function sumieTuvale(cv, o){
  var W = cv.width, H = cv.height, uz = Math.max(W, H), x = cv.getContext('2d', {willReadFrequently: true}), amt = (o.amt == null ? 100 : o.amt) / 100;
  var orj = amt < 1 ? x.getImageData(0, 0, W, H) : null;
  if (uz <= SUMIE_ISLEM){ x.putImageData(sumieIsle(x.getImageData(0, 0, W, H), o), 0, 0); }
  else { var k = SUMIE_ISLEM / uz, w = Math.round(W * k), h = Math.round(H * k), c = document.createElement('canvas'); c.width = w; c.height = h; var cx = c.getContext('2d', {willReadFrequently: true}); cx.imageSmoothingQuality = 'high'; cx.drawImage(cv, 0, 0, w, h);
    cx.putImageData(sumieIsle(cx.getImageData(0, 0, w, h), o, true), 0, 0); x.imageSmoothingEnabled = true; x.imageSmoothingQuality = 'high'; x.drawImage(c, 0, 0, W, H); c.width = 0;
    var im = x.getImageData(0, 0, W, H), d = im.data, n = W * H, R = new Float32Array(n), G = new Float32Array(n), B = new Float32Array(n), i, j;
    for (i = 0, j = 0; i < n; i++, j += 4){ R[i] = d[j]; G[i] = d[j + 1]; B[i] = d[j + 2]; }
    sumieDoku(R, G, B, W, H, uz / SUMIE_REF, sumieRng(11)); for (i = 0, j = 0; i < n; i++, j += 4){ d[j] = R[i]; d[j + 1] = G[i]; d[j + 2] = B[i]; } x.putImageData(im, 0, 0); }
  if (orj){ var y2 = x.getImageData(0, 0, W, H), yd = y2.data, od = orj.data; for (var q = 0; q < yd.length; q += 4){ yd[q] = od[q] + (yd[q] - od[q]) * amt; yd[q + 1] = od[q + 1] + (yd[q + 1] - od[q + 1]) * amt; yd[q + 2] = od[q + 2] + (yd[q + 2] - od[q + 2]) * amt; } x.putImageData(y2, 0, 0); }
  return cv; }
function sumieAyar(s){ var z = s && s.sumie; if (!z || !z.id) return null; var hz = SUMIE_HAZIR.find(function(q){ return q.id === z.id; }) || SUMIE_HAZIR[0];
  return {id: z.id, n: hz.n, amt: z.amt == null ? 100 : z.amt, sat: z.sat == null ? hz.sat : z.sat, ink: z.ink == null ? hz.ink : z.ink}; }
/* --- 2.43: Mürekkep & Sulu Boya — önizleme katmanı, kayıt, filtre paneli --- */
const _sm={key:null,hazir:false,t:0,kk:null};
function sumieGLOku(w,h){ const gl=ED.pipe.gl, rw=Math.min(w,gl.drawingBufferWidth), rh=Math.min(h,gl.drawingBufferHeight), px=new Uint8Array(rw*rh*4); gl.readPixels(0,0,rw,rh,gl.RGBA,gl.UNSIGNED_BYTE,px);
  const im=new ImageData(rw,rh), row=rw*4; for(let y=0;y<rh;y++) im.data.set(px.subarray((rh-1-y)*row,(rh-y)*row),y*row); for(let k=3;k<im.data.length;k+=4) im.data[k]=255; return im; }
function sumieCiz(w,h){ const st=ED.state, ef=effective(st); _glAdim="sulu boya "+w+"×"+h; ED.pipe.render(ef,w,h,{hasMask:st.strokes.length>0,lut3Amt:prepPipe(ef)}); return sumieGLOku(w,h); }
function sumieKarisim(im,orj,amt){ if(amt>=1) return im; const a=im.data,o=orj.data; for(let i=0;i<a.length;i+=4){ a[i]=o[i]+(a[i]-o[i])*amt; a[i+1]=o[i+1]+(a[i+1]-o[i+1])*amt; a[i+2]=o[i+2]+(a[i+2]-o[i+2])*amt; } return im; }
function sumieOnizle(){ let c=$("#smCv"); const z=sumieAyar(ED.state);
  if(!z||cropMode()||ED.showOrig||ED.split||(ED.showMask&&ED.tab==="brush")||(ED.lmShow&&ED.lmOpen)){ if(c) c.hidden=true; return; }
  if(!c){ c=el("canvas",{id:"smCv",class:"tx-cv"}); $("#gl").after(c); c.width=0; }
  const st0=deep(ED.state); st0.sumie=null; st0.texts=[]; const key=JSON.stringify([st0,z.sat,z.ink,z.amt,ED.rec&&ED.rec.id,ED.pW,ED.pH]);
  if(_sm.key!==key){ _sm.key=key; _sm.hazir=false; clearTimeout(_sm.t); _sm.t=setTimeout(()=>sumieHesapla(key),160); }
  c.hidden=!c.width; }
function sumieHesapla(key){ if(_sm.key!==key||!ED.pipe||!ED.state||ED.pipe.gl.isContextLost()) return; const z=sumieAyar(ED.state); if(!z) return;
  const [ow,oh]=outDims(), M=glHafif()?720:1100, k=Math.min(1,M/Math.max(ow,oh)), w=Math.max(8,Math.round(ow*k)), h=Math.max(8,Math.round(oh*k));
  try{ const orj=sumieCiz(w,h); const im=sumieKarisim(sumieIsle(orj,z),orj,z.amt/100); const c=$("#smCv"); if(c){ c.width=im.width; c.height=im.height; c.getContext("2d").putImageData(im,0,0); } _sm.hazir=true; }
  catch(e){ console.warn(e); } finally{ renderNow(); } }
function sumieKucukler(btns){ if(!ED.pipe||!ED.state||ED.pipe.gl.isContextLost()) return; const st0=deep(ED.state); st0.sumie=null; st0.texts=[];
  const key=JSON.stringify([st0,ED.rec&&ED.rec.id]); const boya=()=>btns.forEach(b=>{ const t=_sm.kk&&_sm.kk.c[b._id]; if(t) thumbBoya(b,t); });
  if(_sm.kk&&_sm.kk.key===key){ boya(); return; }
  setTimeout(()=>{ if(!btns[0]||!btns[0].isConnected) return; const [ow,oh]=outDims(), k=Math.min(1,420/Math.max(ow,oh)), w=Math.max(8,Math.round(ow*k)), h=Math.max(8,Math.round(oh*k));
    try{ const orj=sumieCiz(w,h), c={}; const t0=document.createElement("canvas"); t0.width=w; t0.height=h; t0.getContext("2d").putImageData(orj,0,0); c[""]=t0;
      for(const hz of SUMIE_HAZIR){ const t=document.createElement("canvas"); t.width=w; t.height=h; t.getContext("2d").putImageData(sumieIsle(orj,hz),0,0); c[hz.id]=t; }
      _sm.kk={key,c}; boya(); } catch(e){ console.warn(e); } finally{ renderNow(); } },90); }
function sumiePanel(add){ const s=ED.state, z=sumieAyar(s);
  add(el("div",{class:"subhead"},"🖌️ Sulu boya · Sumi-e"));
  const strip=el("div",{class:"presets"});
  const mk=(id,name)=>{ const c=el("canvas",{width:152,height:152}); const on=(z?z.id:"")===id;
    const b=el("button",{class:"pz"+(on?" on":""),"aria-pressed":on,onclick:()=>{ if(!id||on){ s.sumie=null; commit("Sulu boya kaldırıldı"); } else { const hz=SUMIE_HAZIR.find(q=>q.id===id); s.sumie={id,amt:(s.sumie&&s.sumie.amt!=null)?s.sumie.amt:100,sat:hz.sat,ink:hz.ink}; commit("Sulu boya: "+name); } renderPanel(); requestRender(); markTabs(); }},c,name); b._c=c; b._id=id; return b; };
  const items=[mk("","Kapalı"),...SUMIE_HAZIR.map(q=>mk(q.id,q.n))]; strip.append(...items); add(strip);
  if(z){ const hz=SUMIE_HAZIR.find(q=>q.id===z.id)||SUMIE_HAZIR[0];
    add(slider({id:"smamt",label:"Yoğunluk",min:0,max:100,get:()=>s.sumie.amt!=null?s.sumie.amt:100,set:v=>{ s.sumie.amt=v; },def:100,fmt:v=>v+"%",commitLabel:"Sulu boya yoğunluğu"}));
    add(slider({id:"smsat",label:"Renk",min:0,max:120,get:()=>Math.round((s.sumie.sat!=null?s.sumie.sat:hz.sat)*100),set:v=>{ s.sumie.sat=v/100; },def:Math.round(hz.sat*100),fmt:v=>v+"%",commitLabel:"Sulu boya rengi"}));
    add(slider({id:"smink",label:"Mürekkep",min:0,max:100,get:()=>Math.round((s.sumie.ink!=null?s.sumie.ink:hz.ink)*100),set:v=>{ s.sumie.ink=v/100; },def:Math.round(hz.ink*100),fmt:v=>v+"%",commitLabel:"Mürekkep çizgisi"}));
    add(el("p",{class:"note",style:"margin:0"},"Önizleme küçük boyutta hesaplanır; kayıt tam çözünürlükte, sohbetteki örnekle aynı yöntemle yapılır. Yazı ve imza bu efektin üstünde kalır.")); }
  requestAnimationFrame(()=>sumieKucukler(items)); }
