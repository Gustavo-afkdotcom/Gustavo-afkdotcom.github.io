/* Núcleo de Sobremesa. Cada juego se registra con App.game({...}):
   id, name, tag (una línea), color, art (SVG 160x120), min/max jugadores, kids (sirve con niños), mins (duración),
   rules[], opts[{k,label,vals:[[valor,texto]],def}], init(g) arma el estado, view(g) devuelve los elementos de la pantalla.
   g se guarda completo en cada cambio: solo datos simples, nada de funciones. */
const $svg=s=>{const t=document.createElement('template');t.innerHTML=s.trim();return t.content.firstChild};
const h=(tag,p,...kids)=>{const e=document.createElement(tag);for(const k in p||{}){const v=p[k];if(k.startsWith('on'))e[k]=v;else if(k==='class')e.className=v;else if(k==='style')e.style.cssText=v;else if(k in e&&k!=='list')e[k]=v;else e.setAttribute(k,v)}
  e.append(...kids.flat(9).filter(x=>x!=null&&x!==false));return e};
const App={
  KEY:'sobremesa-v1',games:[],D:{},
  S:{v:1,players:[],next:1,night:{},used:{},opt:{},filter:'all',scr:'players',id:null,g:null},
  game(d){this.games.push(d)},
  get def(){return this.games.find(x=>x.id===this.S.id)},
  save(){try{localStorage.setItem(this.KEY,JSON.stringify(this.S))}catch(e){}},
  name(i){return this.S.players[i].n},
  boot(){try{const o=JSON.parse(localStorage.getItem(this.KEY));if(o&&o.v===1)Object.assign(this.S,o)}catch(e){}
    if(this.S.id&&!this.def){this.S.scr='home';this.S.id=null}
    if(this.S.g?.t)this.S.g.t.run=false;
    document.addEventListener('visibilitychange',()=>{if(document.hidden)this.pause()});
    document.addEventListener('pointerdown',()=>this.audio(),{capture:true});
    this.render();if('serviceWorker'in navigator&&location.protocol==='https:')navigator.serviceWorker.register('sw.js').catch(()=>{})},
  to(scr){this.S.scr=scr;this.up();scrollTo(0,0)},
  up(){this.save();this.render()},
  render(){const d=this.def,s=this.S.scr,home=s==='home'||s==='players';document.body.className=home?'home':'';
    document.body.style.setProperty('--bg',home||!d?'#2b0a30':d.color);
    document.querySelector('#app').replaceChildren(...[this['scr_'+s]()].flat(9).filter(Boolean));this.paint()},
  /* Saca un elemento al azar sin repetir entre partidas. Devuelve su posición en la lista */
  take(key,list,ok=()=>true){let u=this.S.used[key]||=[];const all=list.map((_,i)=>i).filter(i=>ok(list[i])),free=all.filter(i=>!u.includes(i));
    if(!free.length){this.S.used[key]=u=u.filter(i=>!all.includes(i))}const f=free.length?free:all,i=f[Math.random()*f.length|0];u.push(i);return i},
  shuffle(a){for(let i=a.length-1;i>0;i--){const j=Math.random()*(i+1)|0;[a[i],a[j]]=[a[j],a[i]]}return a},
  num:n=>Math.round(n).toLocaleString('es-CO'),
  /* Sonido */
  audio(){try{this.ac||=new(window.AudioContext||webkitAudioContext)();if(this.ac.state==='suspended')this.ac.resume()}catch(e){}},
  tone(f,d,type='sine',at=0){try{const a=this.ac;if(!a)return;const o=a.createOscillator(),g=a.createGain(),t=a.currentTime+at;o.type=type;o.frequency.value=f;g.gain.setValueAtTime(.13,t);g.gain.exponentialRampToValueAtTime(.001,t+d);o.connect(g).connect(a.destination);o.start(t);o.stop(t+d)}catch(e){}},
  ok(){this.tone(660,.1);this.tone(990,.17,'sine',.09)},no(){this.tone(140,.4,'sawtooth')},
  /* Cronómetro: vive en g.t; al recargar o cambiar de app queda en pausa */
  timer(sec){this.S.g.t={left:sec*1000,all:sec*1000,run:false};this.play()},
  play(){const t=this.S.g?.t;if(!t)return;clearInterval(this.iv);t.run=true;const end=Date.now()+t.left;let last=0;
    try{navigator.wakeLock?.request('screen').then(w=>{this.wl=w}).catch(()=>{})}catch(e){}
    this.iv=setInterval(()=>{const g=this.S.g;if(!g||g.t!==t||!t.run)return this.halt();t.left=Math.max(0,end-Date.now());this.paint();
      const s=Math.ceil(t.left/1000);if(s!==last){last=s;this.save();if(s&&s<=5)this.tone(880,.09,'square')}
      if(!t.left){this.halt();g.t=null;this.tone(180,.9,'sawtooth');try{navigator.vibrate?.([300,100,300])}catch(e){}this.def.timeup(g);this.up()}},100);this.up()},
  halt(){clearInterval(this.iv);try{this.wl?.release()}catch(e){}this.wl=null},
  pause(){const t=this.S.g?.t;if(t?.run){t.run=false;this.halt();this.up()}},
  stop(){this.halt();if(this.S.g)this.S.g.t=null},
  paint(){const t=this.S.g?.t;if(!t)return;const c=document.querySelector('[data-clock]'),b=document.querySelector('[data-bar]');if(c)c.textContent=Math.ceil(t.left/1000);if(b)b.style.width=t.left/t.all*100+'%'},
  clock(){const t=this.S.g.t;return h('div',{class:'clock'},h('b',{role:'timer','data-clock':''}),h('div',{class:'bar'},h('i',{'data-bar':''})),h('button',{onclick:()=>t.run?this.pause():this.play()},t.run?'Pausa':'Seguir'))},
  /* Piezas de pantalla */
  btn(t,f,c='',x={}){return h('button',{class:c,onclick:f,...x},t)},
  score(){return h('div',{class:'score'},this.S.g.pts.map((p,i)=>h('div',{},h('b',{},p),this.name(i))))},
  who(t,i,dark){return h('div',{class:'who'+(dark?' dark':'')},t,[i].flat().map(k=>h('b',{},this.name(k))))},
  step(v,min,max,f){return h('div',{class:'step'},h('button',{'aria-label':'Menos',disabled:v<=min,onclick:()=>f(v-1)},'−'),h('b',{},v),h('button',{'aria-label':'Más',disabled:v>=max,onclick:()=>f(v+1)},'+'))},
  /* Pantalla intermedia para que nadie más mire */
  pass(i,why,f){return[h('div',{class:'mid col'},this.who('Pásale el celular a',i,true),h('p',{class:'center'},why)),this.btn('Soy '+this.name(i),f,'big')]},
  ask(title,...btns){const d=document.querySelector('#dlg');d.replaceChildren(h('div',{class:'col'},h('h2',{},title),btns.map(([t,f,c])=>this.btn(t,()=>{d.close();f?.()},c||''))));d.showModal()},
  /* Pantallas */
  scr_players(){const S=this.S,list=S.draft||=(S.players.length?S.players.map(p=>({...p})):[1,2,3].map(()=>({id:0,n:''}))),ok=()=>list.filter(p=>p.n.trim()).length>=2;
    let go;const chk=()=>{go.disabled=!ok()};
    go=this.btn('Listo',()=>{const seen={};S.players=list.filter(p=>p.n.trim()).map(p=>{let n=p.n.trim();if(seen[n]){seen[n]++;n+=' '+seen[n]}else seen[n]=1;return{id:p.id||S.next++,n}});delete S.draft;this.to('home')},'big end',{style:'background:var(--go);color:var(--ink)'});
    const v=[h('h1',{},'¿Quiénes juegan?'),h('p',{},'Entre 2 y 8. Casi todos los juegos son desde 3. Pónganse en el orden en que están sentados.'),
      list.map((p,i)=>h('div',{class:'row'},h('input',{id:'p'+i,value:p.n,maxLength:12,placeholder:'Jugador '+(i+1),'aria-label':'Jugador '+(i+1),autocomplete:'off',oninput:e=>{p.n=e.target.value;this.save();chk()}}),list.length>2&&h('button',{class:'dark',style:'background:#532a59','aria-label':'Quitar jugador '+(i+1),onclick:()=>{list.splice(i,1);this.up()}},'Quitar'))),
      list.length<8&&this.btn('Agregar jugador',()=>{list.push({id:0,n:''});this.up();document.querySelector('#p'+(list.length-1)).focus()},'',{style:'background:#532a59;color:#fff'}),go];
    chk();return v},
  scr_home(){const S=this.S,n=S.players.length,f=S.filter,show=this.games.filter(g=>f==='all'||(f==='kids'?g.kids:g.mins<=10));
    const fits=g=>n>=g.min&&n<=g.max;
    return[h('div',{class:'head'},h('h1',{},'Sobremesa'),h('button',{style:'background:#532a59;color:#fff',onclick:()=>this.to('players')},'Jugadores')),
      h('div',{class:'night'},S.players.map(p=>h('button',{onclick:()=>this.to('players')},h('b',{},S.night[p.id]||0),p.n))),
      h('div',{class:'chips'},[['all','Todos'],['kids','Con niños'],['fast','Rápidos']].map(([k,t])=>h('button',{'aria-pressed':f===k,onclick:()=>{S.filter=k;this.up()}},t))),
      h('div',{class:'tiles'},show.map(g=>h('button',{style:'--c:'+g.color,disabled:!fits(g),onclick:()=>{S.id=g.id;S.g=null;this.to('lobby')}},$svg(g.art),h('b',{},g.name),h('span',{},fits(g)?g.tag:n<g.min?`Desde ${g.min} jugadores`:`Hasta ${g.max} jugadores`)))),
      Object.values(S.night).some(Boolean)&&this.btn('Empezar una noche nueva',()=>this.ask('¿Borrar los puntos de la noche?',['Sí, empezar de cero',()=>{S.night={};this.up()},'big'],['No']),'link',{style:'color:#fff'})]},
  scr_lobby(){const d=this.def,S=this.S,o=S.opt[d.id]||={};for(const x of d.opts)o[x.k]??=x.def;const cov=$svg(d.art);cov.setAttribute('class','cover');
    return[h('div',{class:'head'},this.btn('Volver',()=>this.to('home')),h('span',{},`Unos ${d.mins} minutos`)),cov,h('h1',{},d.name),h('p',{},d.tag),
      d.opts.map(x=>h('div',{class:'opt'},h('span',{},x.label),x.vals.map(([v,t])=>h('button',{'aria-pressed':o[x.k]===v,onclick:()=>{o[x.k]=v;this.up()}},t)))),
      this.btn('Empezar',()=>this.begin(),'big'),h('ul',{class:'rules'},d.rules.map(r=>h('li',{},r)))]},
  begin(){const n=this.S.players.length;this.S.g={n,opt:{...this.S.opt[this.S.id]},pts:Array(n).fill(0),round:0,ph:'ready',t:null};this.def.init(this.S.g);this.to('play')},
  scr_play(){const g=this.S.g,d=this.def;return[h('div',{class:'head'},h('b',{},d.name),this.btn('Salir',()=>{this.pause();this.ask('¿Terminar aquí?',['Seguir jugando',null,'big'],['Terminar y sumar puntos',()=>this.finish()],['Salir sin sumar',()=>{this.stop();this.S.g=null;this.to('home')}])})),d.view(g)]},
  /* Puntos de la noche: 3, 2 y 1 según el puesto. Los empatados reciben lo mismo */
  finish(){this.stop();const g=this.S.g;g.won=g.pts.map(p=>g.pts.every(x=>x===0)?0:Math.max(0,3-g.pts.filter(x=>x>p).length));
    g.won.forEach((w,i)=>{const id=this.S.players[i].id;this.S.night[id]=(this.S.night[id]||0)+w});this.ok();this.to('over')},
  scr_over(){const g=this.S.g,m=Math.max(...g.pts),lo=Math.min(...g.pts,0),w=g.pts.map((p,i)=>p===m?this.name(i):0).filter(Boolean);
    return[h('h1',{},w.length===1?`¡Ganó ${w[0]}!`:w.length===g.n?'¡Empate total!':'Empate: '+w.join(' y ')),
      h('div',{class:'pod end'},g.pts.map((p,i)=>h('div',{class:p===m?'w':'',style:`height:${35+65*(p-lo)/((m-lo)||1)}%`},h('b',{},p),this.name(i)))),
      h('div',{class:'box'},h('b',{},'Puntos de la noche'),this.S.players.map((p,i)=>h('div',{class:'head'},p.n,h('span',{},`${this.S.night[p.id]||0}  (+${g.won[i]})`)))),
      this.btn('Otro juego',()=>{this.S.g=null;this.to('home')},'big'),this.btn('Revancha',()=>this.begin())]},
};
