/* Stüdyo çevrimdışı önbelleği. Yalnız kendi önbelleğini (st-) siler; aynı adresteki diğer uygulamalara dokunmaz. */
const P='st-',V=P+'%SURUM%';
const SHELL=['./','manifest.webmanifest','icon.svg','icon-192.png','icon-512.png','icon-maskable.png','foto/','foto/icon-192.png','video/','video/icon-192.png?v=2'];
const imza=x=>x?[x.headers.get('etag')||'',x.headers.get('last-modified')||'',x.headers.get('content-length')||''].join('|'):'';
/* ağdan yeni sayfayı al, önbelleğe yaz; öncekinden farklıysa açık sayfaya bildir */
async function tazele(c,k,url,hit,istemci){
  const res=await fetch(url,{cache:'no-cache',credentials:'same-origin'});
  if(!res||!res.ok)return res;
  const farkli=hit&&imza(hit)!==imza(res);
  await c.put(k,res.clone());
  if(farkli){ const ks=await self.clients.matchAll({type:'window'}); ks.forEach(w=>{ if(anahtar(w.url)===k) w.postMessage({tip:'yeni-surum'}); }); }
  return res;
}
/* sayfa "guncelle" isterse (sürüm dosyası daha yeni diyorsa): sayfayı ağdan alıp önbelleğe yazar, "guncellendi" yanıtlar */
self.addEventListener('message',e=>{ const d=e.data||{}; if(d.tip!=='guncelle'||!d.url)return;
  const k=anahtar(new URL(d.url,self.registration.scope).href);
  e.waitUntil(caches.open(V).then(c=>fetch(k,{cache:'reload',credentials:'same-origin'}).then(res=>res&&res.ok?c.put(k,res):null)).then(()=>{ if(e.source) e.source.postMessage({tip:'guncellendi'}); }).catch(()=>{ if(e.source) e.source.postMessage({tip:'guncellenemedi'}); })); });
const anahtar=u=>{const x=new URL(u);let p=x.pathname;if(p.endsWith('/'))p+='index.html';return x.origin+p;};
self.addEventListener('install',e=>{e.waitUntil(caches.open(V).then(c=>Promise.all(SHELL.map(s=>fetch(s,{cache:'no-cache'}).then(r=>{if(r.ok)return c.put(anahtar(new URL(s,self.registration.scope).href),r)}).catch(()=>{})))).then(()=>self.skipWaiting()))});
self.addEventListener('activate',e=>{e.waitUntil(caches.keys().then(ks=>Promise.all(ks.filter(k=>k.indexOf(P)===0&&k!==V).map(k=>caches.delete(k)))).then(()=>self.clients.claim()))});
/* Paylaş menüsünden gelen dosyalar (POST …/paylas): ayrı önbelleğe yazılır, ana sayfa ?paylas=1 ile açılıp alır */
const PAY='studyo-paylas';
async function paylasAl(r){
  try{
    const fd=await r.formData(),fs=fd.getAll('dosya').filter(f=>f&&typeof f!=='string'&&f.size);
    await caches.delete(PAY);const c=await caches.open(PAY);
    await Promise.all(fs.map((f,i)=>c.put(new URL('__paylas/'+i,self.registration.scope).href,new Response(f,{headers:{'Content-Type':f.type||'application/octet-stream','X-Ad':encodeURIComponent(f.name||('dosya'+i))}}))));
  }catch(x){}
  return Response.redirect(new URL('./?paylas=1',self.registration.scope).href,303);
}
self.addEventListener('fetch',e=>{
  const r=e.request;
  if(r.method==='POST'&&new URL(r.url).pathname.endsWith('/paylas')){e.respondWith(paylasAl(r));return;}
  if(r.method!=='GET')return;
  const u=new URL(r.url);if(u.origin!==location.origin)return;   /* yazı tipleri vb. dış adresler: tarayıcı kendi önbelleği */
  if(u.pathname.indexOf('/yz/')>=0)return;   /* yapay zekâ modeli ve motoru: sayfa kendi önbelleğinde (yz-) tutar, burada kopyalanmaz */
  if(/\/surum\.json$/.test(u.pathname))return;   /* 2.36: sürüm bilgisi hiç önbelleğe alınmaz (her açılışta ağdan, birkaç bayt) */
  if(r.mode==='navigate'||/\.html$/.test(u.pathname)){
    /* 2.36 KÖK NEDEN (telefonda eski sürüm kalıyordu, açılış da yavaştı): önce ağ + 3 sn sınırı vardı. 8 MB'lık fotoğraf sayfası mobilde
       3 sn'de inmeyince her seferinde önbellekteki ESKİ sayfa açılıyor, açılış da her seferinde 3 sn bekliyordu.
       Şimdi: önbellekte varsa HEMEN o açılır (beklemesiz); arkada ağdan yenisi alınır, farklıysa (ETag / Last-Modified / boyut)
       önbelleğe yazılır ve sayfaya "yeni-surum" bildirilir → sayfa ana ekrandaysa kendini yeniler. Önbellekte yoksa ağdan. */
    const k=anahtar(r.url);
    e.respondWith(caches.open(V).then(c=>c.match(k).then(hit=>{
      const net=tazele(c,k,r.url,hit,e.resultingClientId||e.clientId);
      if(hit){e.waitUntil(net.catch(()=>{}));return hit;}
      return net.then(x=>x||caches.match(k));
    })));
    return;
  }
  e.respondWith(caches.open(V).then(c=>c.match(r).then(hit=>{
    const net=fetch(r).then(res=>{if(res&&res.ok)c.put(r,res.clone());return res}).catch(()=>hit);
    return hit||net;
  })));
});
