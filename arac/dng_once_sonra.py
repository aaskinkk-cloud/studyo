import sys, tifffile, numpy as np, cv2
f=sys.argv[1]; ad=sys.argv[2]
t=tifffile.TiffFile(f); p0=t.pages[0]
alt=list(p0.pages) if p0.pages else []
lin=p0.tags.get('LinearizationTable')
ham=None; on=None
for s in alt:
    ph=s.tags['PhotometricInterpretation'].value; sub=s.tags['NewSubfileType'].value
    if ph==34892 and sub==0 and ham is None: ham=s.asarray()
    if ph==6 and (on is None or s.shape[0]>on.shape[0]): on=s.asarray()
if on is None: on=p0.asarray()
print(f, 'ham',None if ham is None else ham.shape, ham.dtype if ham is not None else '', 'min/max', None if ham is None else (ham.min(),ham.max()), 'önizleme', on.shape, 'linear tablo', lin is not None)
cv2.imwrite(ad+'_ham.png', cv2.cvtColor(ham, cv2.COLOR_RGB2BGR))
cv2.imwrite(ad+'_lr.png', cv2.cvtColor(on, cv2.COLOR_RGB2BGR))
