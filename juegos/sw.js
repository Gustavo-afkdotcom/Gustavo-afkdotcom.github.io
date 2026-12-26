/* Con internet usa siempre lo más nuevo; sin internet, la última copia guardada */
const C='sobremesa',F=['./','app.css','manifest.webmanifest','icono.png','js/nucleo.js',...['boca','nave','sintonia','cuantas','farol'].map(x=>`js/datos/${x}.js`),...['boca','nave','sintonia','cuantas','farol','plano','parejas'].map(x=>`js/juegos/${x}.js`)];
self.addEventListener('install',e=>e.waitUntil(caches.open(C).then(c=>c.addAll(F)).then(()=>self.skipWaiting())));
self.addEventListener('activate',e=>e.waitUntil(self.clients.claim()));
self.addEventListener('fetch',e=>{if(e.request.method!=='GET')return;e.respondWith(fetch(e.request).then(r=>{if(r.ok){const k=r.clone();caches.open(C).then(c=>c.put(e.request,k))}return r}).catch(()=>caches.match(e.request,{ignoreSearch:true}).then(r=>r||Response.error())))});
