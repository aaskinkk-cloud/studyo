"""Lightroom koleksiyonu için tablo dosyaları + manifest üretir ve 7.34 bloğunu yeni yöntemle günceller."""
import json, re, numpy as np, os

KOK = '/home/claude/studyo/foto'
# koleksiyon numarası ↔ çıkarılan tablo adı
ESLE = {1: 'vanilla_pop', 23: 'tequila1', 25: 'warm_moody', 31: 'moody_soft', 32: 'orange_black',
        7: 'ot01', 6: 'ot02', 3: 'ot03', 5: 'ot04', 22: 'ot05', 4: 'ot06', 21: 'ot07', 20: 'ot08', 19: 'ot09', 18: 'ot10',
        17: 'ot11', 16: 'ot12', 15: 'ot13', 14: 'ot14', 13: 'ot15', 10: 'ot16', 12: 'ot17', 11: 'ot18', 9: 'ot19', 8: 'ot20'}
KAT = dict(grain=0.6, clarity=0.5, denoise=0.6, vignette=0.8)   # netlik 0,5: uygulamada 0,5/0,7/1,0 denendi, en yakını
GRUP = 61


def xmp(n):
    x = open(f'/home/claude/dng/{n}.dng', 'rb').read().decode('latin1')
    x = x[x.find('<x:xmpmeta'):x.find('</x:xmpmeta>')]
    return dict(re.findall(r'crs:(\w+)="([^"]*)"', x))


def pek(kv):
    f = lambda k: float(kv.get(k, '0').replace('+', '') or 0)
    p = {}
    if f('GrainAmount'): p['grain'] = round(f('GrainAmount') * KAT['grain'])
    if f('Clarity2012'): p['clarity'] = round(f('Clarity2012') * KAT['clarity'])
    if f('LuminanceSmoothing') >= 15: p['denoise'] = round(f('LuminanceSmoothing') * KAT['denoise'])
    if f('PostCropVignetteAmount'): p['vignette'] = round(f('PostCropVignetteAmount') * KAT['vignette'])
    return {k: v for k, v in p.items() if v}


def u8(L): return (np.clip(L, 0, 1) * 255 + 0.5).astype(np.uint8)


os.makedirs(KOK + '/lr', exist_ok=True)
gruplar = {}
man = {}
for num in sorted(ESLE):
    n = ESLE[num]
    L = np.load(f'/home/claude/dng/{n}_lut.npy')            # 33³ (r hızlı, sonra g, sonra b)
    open(f'{KOK}/lr/t{num}.bin', 'wb').write(u8(L).tobytes())
    g = (num - 1) // GRUP
    gruplar.setdefault(g, []).append(num)
    man[str(num)] = pek(xmp(n))
for g, nums in gruplar.items():
    with open(f'{KOK}/lr/k{g}.bin', 'wb') as f:
        for num in nums:
            L = np.load(f'/home/claude/dng/{ESLE[num]}_lut.npy').reshape(33, 33, 33, 3)[::2, ::2, ::2].reshape(-1, 3)
            f.write(u8(L).tobytes())
json.dump({'man': man, 'gr': {str(k): v for k, v in gruplar.items()}}, open('/home/claude/fit/lr_manifest.json', 'w'))
print('tablo', len(man), 'grup', {k: len(v) for k, v in gruplar.items()})
