const symbols = ['HYPE','BTC','SOL','XYZ100'];
const grid = document.querySelector('#grid');
const statusEl = document.querySelector('#status');
const intervalEl = document.querySelector('#interval');
const cards = new Map();

for (const symbol of symbols) {
  const card = document.createElement('section'); card.className = 'chart-card';
  card.innerHTML = `<div class="chart-head"><span class="symbol">${symbol}${symbol==='XYZ100'?' · NAS':''}</span><span class="price"></span></div><canvas></canvas>`;
  grid.append(card); cards.set(symbol, card);
}

function formatPrice(value) {
  return new Intl.NumberFormat('pt-PT',{minimumFractionDigits:value<100?2:1,maximumFractionDigits:value<1?5:2}).format(value);
}

function draw(card, candles) {
  const canvas=card.querySelector('canvas'), rect=canvas.getBoundingClientRect(), dpr=devicePixelRatio||1;
  canvas.width=Math.max(1,rect.width*dpr); canvas.height=Math.max(1,rect.height*dpr);
  const ctx=canvas.getContext('2d'); ctx.scale(dpr,dpr);
  const w=rect.width,h=rect.height,p={l:12,r:62,t:48,b:24};
  const visible=candles.slice(-Math.max(20,Math.floor((w-p.l-p.r)/6)));
  if(!visible.length) return;
  const lo=Math.min(...visible.map(x=>x.low)), hi=Math.max(...visible.map(x=>x.high)), range=hi-lo||1;
  const y=v=>p.t+(hi-v)/range*(h-p.t-p.b), step=(w-p.l-p.r)/visible.length, body=Math.max(2,Math.min(7,step*.65));
  ctx.strokeStyle='#19252d';ctx.lineWidth=1;
  for(let i=0;i<5;i++){const yy=p.t+i*(h-p.t-p.b)/4;ctx.beginPath();ctx.moveTo(p.l,yy);ctx.lineTo(w-p.r,yy);ctx.stroke();ctx.fillStyle='#647681';ctx.font='11px system-ui';ctx.fillText(formatPrice(hi-i*range/4),w-p.r+7,yy+4)}
  visible.forEach((c,i)=>{const x=p.l+(i+.5)*step, up=c.close>=c.open, color=up?'#27e0a3':'#f05874';ctx.strokeStyle=color;ctx.fillStyle=color;ctx.beginPath();ctx.moveTo(x,y(c.high));ctx.lineTo(x,y(c.low));ctx.stroke();const top=y(Math.max(c.open,c.close)),bh=Math.max(1,Math.abs(y(c.open)-y(c.close)));ctx.fillRect(x-body/2,top,body,bh)});
  const first=visible[0],last=visible.at(-1),change=(last.close/first.open-1)*100,price=card.querySelector('.price');
  price.innerHTML=`${formatPrice(last.close)} <span class="change ${change>=0?'up':'down'}">${change>=0?'+':''}${change.toFixed(2)}%</span>`;
  ctx.fillStyle='#647681';ctx.fillText(new Date(first.time).toLocaleString('pt-PT',{day:'2-digit',month:'short'}),p.l,h-7);ctx.textAlign='right';ctx.fillText(new Date(last.time).toLocaleString('pt-PT',{hour:'2-digit',minute:'2-digit'}),w-p.r,h-7);ctx.textAlign='left';
}

let latest={}, candlesLoading=false, pricesLoading=false;
async function loadCandles() {
  if (candlesLoading) return;
  candlesLoading=true;
  statusEl.textContent='A atualizar…'; document.querySelector('#refresh').disabled=true;
  try {const res=await fetch(`/api/dashboard?interval=${intervalEl.value}&limit=220`,{cache:'no-store'});if(!res.ok)throw new Error((await res.json()).message||`HTTP ${res.status}`);latest=await res.json();symbols.forEach(s=>draw(cards.get(s),latest[s]||[]));statusEl.textContent=`Atualizado ${new Date().toLocaleTimeString('pt-PT')}`}
  catch(e){statusEl.textContent='Erro de ligação';console.error(e)}finally{document.querySelector('#refresh').disabled=false;candlesLoading=false}
}

async function loadPrices() {
  if (pricesLoading) return;
  pricesLoading=true;
  try {
    const res=await fetch(`/api/prices?_=${Date.now()}`,{cache:'no-store'});
    if(!res.ok) throw new Error(`HTTP ${res.status}`);
    const prices=await res.json();
    symbols.forEach(symbol=>{
      const candles=latest[symbol]; if(!candles?.length || prices[symbol]==null) return;
      const candle=candles.at(-1), value=prices[symbol];
      candle.close=value; candle.high=Math.max(candle.high,value); candle.low=Math.min(candle.low,value);
      draw(cards.get(symbol),candles);
    });
    statusEl.textContent=`Live ${new Date().toLocaleTimeString('pt-PT')}`;
  } catch(e) { statusEl.textContent='Preço em reconexão…'; console.error(e); }
  finally { pricesLoading=false; }
}

document.querySelector('#refresh').addEventListener('click',loadCandles);intervalEl.addEventListener('change',loadCandles);
new ResizeObserver(()=>symbols.forEach(s=>latest[s]&&draw(cards.get(s),latest[s]))).observe(grid);
loadCandles().then(loadPrices);
setInterval(loadPrices,1_000);
setInterval(loadCandles,60_000);
