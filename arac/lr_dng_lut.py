"""Önce/sonra çiftinden 33³ 3B LUT çıkarır (düzgünleştirilmiş en küçük kareler) ve ayrılmış piksellerde ΔE2000 ölçer."""
import sys, json, numpy as np, cv2
from scipy.sparse import coo_matrix, identity, vstack
from scipy.sparse.linalg import lsqr
from skimage.color import rgb2lab, deltaE_ciede2000

N = 33


def oku(ad):
    a = cv2.cvtColor(cv2.imread(f'/home/claude/dng/{ad}_ham.png'), cv2.COLOR_BGR2RGB)
    b = cv2.cvtColor(cv2.imread(f'/home/claude/dng/{ad}_lr.png'), cv2.COLOR_BGR2RGB)
    if a.shape != b.shape:
        a = cv2.resize(a, (b.shape[1], b.shape[0]), interpolation=cv2.INTER_AREA)
    return a.astype(np.float64) / 255, b.astype(np.float64) / 255


def agirliklar(x):
    """x: (n,3) 0..1 → 8 düğüm indisi ve trilineer ağırlık."""
    g = np.clip(x, 0, 1) * (N - 1)
    i0 = np.minimum(g.astype(int), N - 2); f = g - i0
    idx = []; w = []
    for dz in (0, 1):
        for dy in (0, 1):
            for dx in (0, 1):
                ii = (i0[:, 2] + dz) * N * N + (i0[:, 1] + dy) * N + (i0[:, 0] + dx)
                ww = (f[:, 0] if dx else 1 - f[:, 0]) * (f[:, 1] if dy else 1 - f[:, 1]) * (f[:, 2] if dz else 1 - f[:, 2])
                idx.append(ii); w.append(ww)
    return np.stack(idx, 1), np.stack(w, 1)


def laplas():
    M = N ** 3; rows = []; cols = []; vals = []; r = 0
    for ax in range(3):
        for z in range(N):
            for y in range(N):
                for x in range(N):
                    c = [x, y, z]
                    if c[ax] == 0 or c[ax] == N - 1: continue
                    a = c.copy(); a[ax] -= 1; b = c.copy(); b[ax] += 1
                    for cc, v in ((a, 1), (c, -2), (b, 1)):
                        rows.append(r); cols.append(cc[2] * N * N + cc[1] * N + cc[0]); vals.append(v)
                    r += 1
    return coo_matrix((vals, (rows, cols)), shape=(r, M)).tocsr()


LAP = None


def kur(X, Y, lam=0.6):
    global LAP
    if LAP is None: LAP = laplas()
    M = N ** 3; n = len(X)
    idx, w = agirliklar(X)
    A = coo_matrix((w.ravel(), (np.repeat(np.arange(n), 8), idx.ravel())), shape=(n, M)).tocsr()
    sc = np.sqrt(n / M)   # veri ve düzgünlük terimlerini dengele
    S = lam * sc * LAP
    # kimliğe çok zayıf çekim: hiç veri olmayan uç bölgeler kimliğe yakın kalsın (aşırı uçlar yumuşar)
    g = np.linspace(0, 1, N); gz, gy, gx = np.meshgrid(g, g, g, indexing='ij')
    ident = np.stack([gx.ravel(), gy.ravel(), gz.ravel()], 1)
    I = 0.02 * sc * identity(M, format='csr')
    K = vstack([A, S, I]).tocsr()
    out = np.zeros((M, 3))
    for c in range(3):
        rhs = np.concatenate([Y[:, c], np.zeros(S.shape[0]), 0.02 * sc * ident[:, c]])
        out[:, c] = lsqr(K, rhs, atol=1e-7, btol=1e-7, iter_lim=3000, x0=ident[:, c])[0]
    return np.clip(out, 0, 1)


def uygula(L, X):
    idx, w = agirliklar(X)
    return (L[idx] * w[..., None]).sum(1)


def calis(ad, merkez=0.80, kaydet=True):
    a, b = oku(ad); H, W = a.shape[:2]
    # merkez bölge (vinyet hariç) · yarı yarıya: 16 px blok satranç tahtası
    yy, xx = np.mgrid[0:H, 0:W]
    m = (np.abs(yy - H / 2) < H * merkez / 2) & (np.abs(xx - W / 2) < W * merkez / 2)
    tahta = ((yy // 16 + xx // 16) % 2 == 0)
    X = a.reshape(-1, 3); Y = b.reshape(-1, 3); mm = m.ravel(); tt = tahta.ravel()
    rng = np.random.default_rng(0)
    egit = np.where(mm & tt)[0]; test = np.where(mm & ~tt)[0]
    if len(egit) > 250000: egit = rng.choice(egit, 250000, replace=False)
    L = kur(X[egit], Y[egit])
    # ölçüm: ayrılmış pikseller
    P = uygula(L, X[test])
    de = deltaE_ciede2000(rgb2lab(P[None]), rgb2lab(Y[test][None]))[0]
    de0 = deltaE_ciede2000(rgb2lab(X[test][None]), rgb2lab(Y[test][None]))[0]
    # gren/keskinlik/gürültü etkisini ayırmak için: tüm görüntüye uygula, ikisini de σ=1,5 yumuşat, aynı ayrılmış piksellerde ölç
    full = uygula(L, X).reshape(H, W, 3).astype(np.float32); bb = b.astype(np.float32)
    fb = cv2.GaussianBlur(full, (0, 0), 1.5).reshape(-1, 3); yb = cv2.GaussianBlur(bb, (0, 0), 1.5).reshape(-1, 3)
    deb = deltaE_ciede2000(rgb2lab(fb[test][None].astype(np.float64)), rgb2lab(yb[test][None].astype(np.float64)))[0]
    sonuc = dict(ad=ad, ort=float(de.mean()), p95=float(np.percentile(de, 95)), filtresiz_ort=float(de0.mean()),
                 yumusak_ort=float(deb.mean()), yumusak_p95=float(np.percentile(deb, 95)))
    if kaydet:
        # son tablo: tüm merkez piksellerle
        hepsi = np.where(mm)[0]
        if len(hepsi) > 400000: hepsi = rng.choice(hepsi, 400000, replace=False)
        Lf = kur(X[hepsi], Y[hepsi])
        np.save(f'/home/claude/dng/{ad}_lut.npy', Lf)
        out = uygula(Lf, X).reshape(H, W, 3)
        cv2.imwrite(f'/home/claude/dng/{ad}_bizim.png', cv2.cvtColor((out * 255 + .5).astype(np.uint8), cv2.COLOR_RGB2BGR))
    return sonuc


if __name__ == '__main__':
    R = [calis(a) for a in sys.argv[1:]]
    for r in R: print(json.dumps(r, ensure_ascii=False))
    json.dump(R, open('/home/claude/dng/olcum_'+sys.argv[1]+'.json', 'w'), ensure_ascii=False)
