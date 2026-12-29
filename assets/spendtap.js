'use strict'
const $=s=>document.querySelector(s)
const esc=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))
const appearanceOptions=['System','Light','Dark']
function applyAppearance(){
 const dark=Device.darkMode()
 document.documentElement.dataset.theme=dark?'dark':'light'
 for(const button of document.querySelectorAll('[data-theme-choice]')){
  button.setAttribute('aria-pressed',String(Number(button.dataset.themeChoice)===(dark?2:1)))
 }
}
const apps=['Rapido','Uber','Zomato','Swiggy']
const appName=i=>apps[i]
const colors=['#ffcc42','#272b45','#ed5269','#ff893e']
const paths={
sun:'M12 2V4M12 20V22M4.93 4.93L6.34 6.34M17.66 17.66L19.07 19.07M2 12H4M20 12H22M4.93 19.07L6.34 17.66M17.66 6.34L19.07 4.93M17 12A5 5 0 1 1 7 12A5 5 0 1 1 17 12',
moon:'M21 13.4A9 9 0 1 1 10.6 3A7.2 7.2 0 0 0 21 13.4Z',
logo:'M4 20V14H7V20ZM11 20V9H14V20ZM18 20V4H21V20ZM4 4H7V7H4Z',
lock:'M5 10H19V21H5ZM8 10V7A4 4 0 0 1 16 7V10M12 14V17',
home:'M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z',
scan:'M3 9V4H8M16 4H21V9M3 15V20H8M16 20H21V15M2 12H22',
list:'M5 3H19V21L15 18L12 21L9 18L5 21ZM9 8H15M9 12H13',
users:'M16 21V19A4 4 0 0 0 12 15H6A4 4 0 0 0 2 19V21M9 11A4 4 0 1 0 9 3A4 4 0 1 0 9 11M22 21V19A4 4 0 0 0 19 15.1M16 3.1A4 4 0 0 1 16 10.9',
share:'M18 8A3 3 0 1 0 18 2A3 3 0 1 0 18 8M6 15A3 3 0 1 0 6 9A3 3 0 1 0 6 15M18 22A3 3 0 1 0 18 16A3 3 0 1 0 18 22M8.6 13.5L15.4 17.5M15.4 6.5L8.6 10.5',
spark:'M12 2L14.5 9.5L22 12L14.5 14.5L12 22L9.5 14.5L2 12L9.5 9.5Z',
right:'M9 6L15 12L9 18',close:'M6 6L18 18M18 6L6 18',plus:'M12 5V19M5 12H19',
shield:'M12 2L21 6V11Q21 18 12 22Q3 18 3 11V6ZM8 12L11 15L16 9',
ride:'M3 15V11L6 5H18L21 11V17H3ZM3 11H21M6 17V20M18 17V20M7 14H8M16 14H17',
food:'M5 3V9Q8 13 11 9V3M8 3V21M19 3Q14 5 15 14H19M19 3V21'}
const icon=(name,n=21)=>`<svg width="${n}" height="${n}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.85" stroke-linejoin="round" stroke-linecap="round"><path d="${paths[name]}"/></svg>`
const btn=(id,t,cls='btn')=>`<button class="${cls}" data-do="${id}">${t}</button>`
const avatar=i=>`<span class="avatar" style="background:${colors[i]};color:${i?'white':'#242637'}">${icon(i<2?'ride':'food')}</span>`
const pad=n=>String(n).padStart(2,'0')
const iso=d=>d.getFullYear()+'-'+pad(d.getMonth()+1)+'-'+pad(d.getDate())
const today=()=>iso(new Date())
const format=d=>new Date(d+'T12:00:00').toLocaleDateString('en-IN',{day:'numeric',month:'short',year:'numeric'})
const money=v=>(v<0?'−':'')+'₹'+(Math.abs(v)/100).toLocaleString('en-IN',{minimumFractionDigits:v%100?2:0,maximumFractionDigits:2})
const compactMoney=v=>{const r=Math.abs(v)/100;return r>=100000?(r/100000).toFixed(1).replace(/\.0$/,'')+'L':r>=1000?(r/1000).toFixed(r>=10000?0:1).replace(/\.0$/,'')+'k':r?String(Math.round(r)):''}
const scanHints=['Open Rapido → My Rides and tap Start here.','Open Uber → Activity and tap Start here. SpendTap reads visible trips as you scroll.','Open Zomato → Your Orders and tap Start here.','Open Swiggy → Orders and tap Start here. SpendTap reads visible orders as you scroll.']
const excluded=r=>r.amount<0||r.excluded===true
const sum=rows=>rows.reduce((s,r)=>s+(excluded(r)?0:r.amount),0)
const valid=r=>Number.isInteger(r.app)&&appName(r.app)&&typeof r.date==='string'&&/^\d{4}-\d\d-\d\d$/.test(r.date)&&iso(new Date(r.date+'T12:00:00'))===r.date&&r.date<=today()&&typeof r.time==='string'&&/^((?:[01]\d|2[0-3]):[0-5]\d)?$/.test(r.time)&&Number.isSafeInteger(r.amount)&&r.amount!==0&&Math.abs(r.amount)<=999999999
const similar=(a,b)=>a.app===b.app&&a.date===b.date&&a.amount===b.amount&&(!a.time||!b.time||a.time===b.time)
const previous=n=>{let d=new Date();return iso(new Date(d.getFullYear(),d.getMonth()-n,1))}
let rows=[],batch=[],page=0,period=0,start=previous(0),end=today(),merchant=-1,limit=50,query='',timeout
let splits={friends:[],items:[]}
let splitDraft={receiptIdx:-1,title:'',date:today(),total:0,payer:'me',selected:new Set(),mode:'equal',custom:{},updateReceipt:false}
function equalShares(totalPaise,count){
 const base=Math.floor(totalPaise/count),rem=totalPaise-base*count
 return Array.from({length:count},(_,i)=>base+(i===0?rem:0))
}
const friendName=id=>id==='me'?'You':(splits.friends.find(f=>f.id===id)?.name||'Friend')
const uid=p=>p+Date.now().toString(36)+Math.random().toString(36).slice(2,6)
function saveSplits(next){
 if(Device.saveSplits&&!Device.saveSplits(JSON.stringify(next)))throw Error('Could not save splits securely.')
 splits=next
}
function computeBalances(){
 const bal={}
 for(const f of splits.friends)bal[f.id]=0
 for(const item of splits.items){
  const settled=new Set(item.settled||[])
  if(item.payer==='me'){
   for(const s of item.shares){
    if(s.who!=='me'&&!settled.has(s.who))bal[s.who]=(bal[s.who]||0)+s.paise
   }
  }else if(bal[item.payer]!==undefined&&!settled.has(item.payer)){
   const mine=item.shares.find(s=>s.who==='me')
   if(mine)bal[item.payer]-=mine.paise
  }
 }
 return bal
}
function splitShareText(item){
 const lines=[item.title+' · '+format(item.date),'Total: '+money(item.total)+' (paid by '+friendName(item.payer)+')']
 for(const s of item.shares){
  const done=s.who!==item.payer&&(item.settled||[]).includes(s.who)
  lines.push('• '+friendName(s.who)+': '+money(s.paise)+(done?' (paid)':''))
 }
 lines.push('Shared via SpendTap')
 return lines.join('\n')
}
function friendReminderText(fid){
 const name=friendName(fid),bal=computeBalances()[fid]||0
 const lines=[]
 for(const item of splits.items){
  const settled=new Set(item.settled||[])
  if(settled.has(fid))continue
  if(item.payer==='me'){
   const s=item.shares.find(x=>x.who===fid)
   if(s)lines.push('• '+item.title+' ('+format(item.date)+'): '+name+' owes '+money(s.paise))
  }else if(item.payer===fid){
   const m=item.shares.find(x=>x.who==='me')
   if(m)lines.push('• '+item.title+' ('+format(item.date)+'): You owe '+money(m.paise))
  }
 }
 if(!lines.length)return name+' — all settled up! (SpendTap)'
 const head=bal>0?'Hi '+name+', split summary (you owe '+money(bal)+'):':bal<0?'Hi '+name+', split summary (I owe '+money(-bal)+'):':'Hi '+name+', our splits are even:'
 return [head,...lines,'Shared via SpendTap'].join('\n')
}
function computeInsights(sel){
 const active=sel.filter(r=>!excluded(r))
 const out=[]
 const total=sum(sel)
 if(active.length){
  const avg=Math.round(total/active.length)
  const byApp=apps.map((name,i)=>({name,v:sum(active.filter(r=>r.app===i))})).sort((a,b)=>b.v-a.v)
  if(byApp[0].v>0){
   const pct=total>0?Math.round(100*byApp[0].v/total):0
   out.push({html:'Top app: <strong>'+byApp[0].name+'</strong> ('+money(byApp[0].v)+' · '+pct+'% of spend)',plain:'Top app: '+byApp[0].name+' ('+money(byApp[0].v)+', '+pct+'%)'})
  }
  out.push({html:'Average purchase: <strong>'+money(avg)+'</strong> across '+active.length+' entr'+(active.length===1?'y':'ies'),plain:'Average purchase: '+money(avg)+' ('+active.length+' entries)'})
  const largest=active.reduce((a,b)=>b.amount>a.amount?b:a,active[0])
  out.push({html:'Largest: <strong>'+appName(largest.app)+' · '+money(largest.amount)+'</strong> on '+format(largest.date),plain:'Largest: '+appName(largest.app)+' '+money(largest.amount)+' on '+format(largest.date)})
  const weekend=active.filter(r=>{const d=new Date(r.date+'T12:00:00').getDay();return d===0||d===6})
  const wSum=sum(weekend)
  if(total>0&&wSum>0){
   const wp=Math.round(100*wSum/total)
   out.push({html:'Weekend spend: <strong>'+wp+'%</strong> ('+money(wSum)+' on Sat–Sun)',plain:'Weekend spend: '+wp+'% ('+money(wSum)+')'})
  }
 }
 if(!period){
  const thisM=previous(0).slice(0,7),lastM=previous(1).slice(0,7)
  const curV=sum(rows.filter(r=>r.date.slice(0,7)===thisM))
  const prevV=sum(rows.filter(r=>r.date.slice(0,7)===lastM))
  if(prevV>0){
   const diff=curV-prevV,pct=Math.round(Math.abs(100*diff/prevV))
   const word=diff>0?'higher':'lower'
   out.push({html:'This month is <strong>'+pct+'% '+word+'</strong> than last month ('+money(curV)+' vs '+money(prevV)+')',plain:'This month: '+money(curV)+' ('+pct+'% '+word+' than last month '+money(prevV)+')'})
  }
 }
 const bal=computeBalances()
 const owedToMe=Object.values(bal).filter(v=>v>0).reduce((a,b)=>a+b,0)
 const iOwe=Object.values(bal).filter(v=>v<0).reduce((a,b)=>a-b,0)
 if(owedToMe>0||iOwe>0){
  const parts=[]
  if(owedToMe>0)parts.push('friends owe you <strong>'+money(owedToMe)+'</strong>')
  if(iOwe>0)parts.push('you owe <strong>'+money(iOwe)+'</strong>')
  out.push({html:'Pending splits: '+parts.join(' · '),plain:'Pending splits: '+(owedToMe>0?'friends owe '+money(owedToMe):'')+(owedToMe>0&&iOwe>0?', ':'')+(iOwe>0?'you owe '+money(iOwe):'')})
 }
 return out
}
function save(data){
 if(!data.every(valid)||!Device.save(JSON.stringify(data)))throw Error('Could not save securely. Check dates and storage.')
 rows=data
}
function notice(t){
 clearTimeout(timeout)
 const p=$('dialog[open] .error')||$('#notice')
 p.textContent=t;timeout=setTimeout(()=>p.textContent='',3400)
}
function sheet(t,body){
 let el=$('dialog')
 el.innerHTML=`<div class="row"><h2>${t}</h2>${btn('dismiss',icon('close'),'icon')}</div>${body}<p class="error"></p>`
 if(!el.open)el.showModal()
 el.scrollTop=0
}
function closeSheet(){if($('dialog').open)$('dialog').close()}
function goBack(){
 if($('dialog').open)closeSheet()
 else if(page)go(0)
 else return false
 return true
}
function go(i){closeSheet();page=i;limit=50;query='';render();window.scrollTo(0,0)}
function filterDates(r){
 if(!period)return true
 if(period===1)return r.date>=previous(0)
 if(period===2)return r.date>=previous(0).slice(0,4)+'-01-01'
 return r.date>=start&&r.date<=end
}
const filters=()=>'<div class="chips">'+['All time','Month','Year','Custom'].map((x,i)=>btn('period:'+i,x,period===i?'on':'')).join('')+'</div>'+(period===3?'<div class="filter-note"><small>'+format(start)+' – '+format(end)+'</small>'+btn('clearfilter','Clear','link')+'</div>':'')
const reviewBanner=()=>batch.length?btn('go:3',batch.length+' suggestions to review '+icon('right',16),'btn soft'):''
function dashboard(){
 const sel=rows.filter(filterDates)
 const total=sum(sel)
 const values=apps.map((_,i)=>sum(sel.filter(r=>r.app===i)))
 const counts=apps.map((_,i)=>sel.filter(r=>r.app===i&&!excluded(r)).length)
 const count=sel.filter(r=>!excluded(r)).length
 const exc=sel.length-count
 const peak=Math.max(...values.map(Math.abs),1)
 const points=[5,4,3,2,1,0].map(i=>({d:previous(i),v:sum(rows.filter(r=>r.date.slice(0,7)===previous(i).slice(0,7)))}))
 const high=Math.max(...points.map(p=>Math.abs(p.v)),1)
 const insights=computeInsights(sel)
 return '<h1>Spending overview</h1>'+filters()+reviewBanner()+
 `<div class="hero"><div class="row"><span class="caption">COMPLETED SPEND</span>${icon('logo',22)}</div>
 <div class="num">${money(total)}</div><small>${count} purchase${count===1?'':'s'}${exc?' · '+exc+' excluded':''}</small>
 <div class="split"><div><small>Rides</small><strong>${money(values[0]+values[1])}</strong></div><div><small>Food & orders</small><strong>${money(values[2]+values[3])}</strong></div></div></div>
 ${!rows.length?'<div class="card empty"><span class="icon">'+icon('scan',22)+'</span><h2>Start with one history</h2><p>Scan your history or add a receipt.</p>'+btn('go:2',icon('scan')+' Scan history')+'</div>':''}
 ${insights.length?'<div class="card"><div class="row"><h2 class="inline">'+icon('spark',16)+' Smart summary</h2>'+btn('sharesummary',icon('share',14)+' Share','link')+'</div><div class="insights">'+insights.map(x=>'<div class="insight"><span>'+x.html+'</span></div>').join('')+'</div></div>':''}
 <div class="card"><div class="row"><h2>By app</h2>${btn('new','+ Add receipt','link')}</div>
 ${apps.map((a,i)=>{const share=total>0?Math.round(100*values[i]/total):0;return btn('app:'+i,`${avatar(i)}<div class="fill"><div class="row"><strong>${a}</strong><strong>${money(values[i])}</strong></div>
 <small>${counts[i]?counts[i]+' entr'+(counts[i]===1?'y':'ies')+(total>0?' · '+share+'%':''):'No entries'}</small>
 <div class="track"><i style="width:${100*Math.abs(values[i])/peak}%;background:${colors[i]}"></i></div></div>${icon('right',15)}`,'line')}).join('')}</div>
 <div class="card"><h2>Last six months</h2><small>All apps · Tap a month to see receipts</small><div class="bars">
 ${points.map((p,i)=>btn('bar:'+i,'<span class="bar-val">'+compactMoney(p.v)+'</span><div><i style="height:'+Math.max(3,100*Math.abs(p.v)/high)+'%;background:'+(p.v<0?'#ee8194':i===5?'#5445cf':'#bdb9fa')+'"></i></div>'+new Date(p.d+'T12:00:00').toLocaleDateString('en',{month:'short'}),'')).join('')}</div></div>`
}
function ledger(){
 return '<div class="row"><h1>Receipts</h1>'+btn('new','+ Add','link')+'</div>'+filters()+
 '<div class="chips">'+['All',...apps].map((x,i)=>btn('merchant:'+(i-1),x,merchant===i-1?'on':'')).join('')+'</div><div class="search-wrap"><input id="find" placeholder="Search app, amount or date" autocomplete="off"><button id="clearsearch" class="search-clear" data-do="clearsearch" aria-label="Clear search" hidden>'+icon('close',14)+'</button></div><div id="results"></div>'
}
function results(){
 const cb=$('#clearsearch');if(cb)cb.hidden=!query
 const data=rows.map((r,i)=>({...r,i})).filter(r=>filterDates(r)&&(merchant===-1||r.app===merchant)&&[appName(r.app),r.date,r.time,format(r.date),String(Math.abs(r.amount)/100),money(r.amount)].join(' ').toLowerCase().includes(query)).sort((a,b)=>(b.date+b.time).localeCompare(a.date+a.time))
 const visible=data.slice(0,limit)
 const groups=[]
 for(const r of visible){
  const m=r.date.slice(0,7)
  if(!groups.length||groups[groups.length-1].m!==m)groups.push({m,items:[]})
  groups[groups.length-1].items.push(r)
 }
 const monthLabel=m=>new Date(m+'-01T12:00:00').toLocaleDateString('en-IN',{month:'long',year:'numeric'})
 $('#results').innerHTML=!visible.length?'<div class="card empty"><span class="icon">'+icon('list',22)+'</span><h3>No matching receipts</h3><p>Try another filter or add a receipt.</p>'+(period===3||merchant!==-1||query?btn('clearfilter','Clear filters','btn soft'):'')+'</div>':
 '<div class="card"><div class="row"><h2>'+money(sum(data))+'</h2><small>'+data.length+' entr'+(data.length===1?'y':'ies')+'</small></div></div>'+
 groups.map(g=>'<div class="month-head"><span>'+monthLabel(g.m)+'</span><strong>'+money(sum(data.filter(x=>x.date.slice(0,7)===g.m)))+'</strong></div><div class="card">'+
 g.items.map(r=>btn('edit:'+r.i,avatar(r.app)+'<div class="fill">'+appName(r.app)+'<small>'+format(r.date)+' '+r.time+'</small></div><span>'+money(r.amount)+(excluded(r)?'<small>Excluded</small>':'')+'</span>'+icon('right',14),'line')).join('')+'</div>').join('')+
 (limit<data.length?btn('more','Load more ('+(data.length-limit)+' left)','btn soft'):'')
}
function scan(){
 const on=Device.connected()
 return '<h1>Scan history</h1>'+reviewBanner()+
 `<div class="card"><div class="row"><h2>History reader</h2><span class="pill ${on?'':'warn'}">${on?'Enabled':'Off'}</span></div>
 <p>Reads visible receipts during a scan.</p>
 ${on?btn('disable','Disable reader','btn soft'):btn('settings','Open Accessibility settings')}
 <small style="margin-top:9px">Enable SpendTap under Installed apps.</small></div>
 <h2>Choose an app</h2><div class="grid" style="margin:12px 0">${apps.map((a,i)=>btn('start:'+i,avatar(i)+a,'')).join('')}</div>
 <div class="card"><h2>How to capture receipts</h2>
 <p>Open your history, tap <b>Start here</b>, scroll, then tap <b>Review</b>.</p>
 ${btn('new','Add a receipt manually','btn soft')}</div>`
}
function review(){
 const allOn=batch.length>0&&batch.every(r=>r.checked)
 const hasDup=batch.some(r=>r.duplicate)
 return '<div class="row"><h1>Review scan</h1>'+btn('discard','Discard','link')+'</div><p>Check dates and amounts before saving. Tap any receipt to edit it.</p>'+
 '<div class="card"><div id="summary"></div><div class="review-tools">'+btn('toggleall',allOn?'Clear selection':'Select all','btn soft')+(hasDup?btn('skipdups','Skip duplicates','btn soft'):'')+'</div>'+btn('accept','Save selected')+'</div><div class="card">'+
 batch.map((r,i)=>`<div class="line"><input type="checkbox" data-check="${i}" aria-label="Include receipt" ${r.checked?'checked':''}><button class="fill row" data-do="fix:${i}"><span class="fill"><span class="row">${appName(r.app)}<strong>${money(r.amount)}</strong></span><small style="text-align:left">${format(r.date)} ${r.time}</small>${r.duplicate?'<span class="pill warn">Possible duplicate</span>':''}</span>${icon('right',14)}</button></div>`).join('')+'</div>'+btn('accept','Save selected')
}
function splitsPage(){
 const bal=computeBalances()
 const owedToMe=Object.values(bal).filter(v=>v>0).reduce((a,b)=>a+b,0)
 const iOwe=Object.values(bal).filter(v=>v<0).reduce((a,b)=>a-b,0)
 const net=owedToMe-iOwe
 return '<div class="row"><h1>Splits</h1>'+btn('newsplit','+ New split','link')+'</div>'+
 `<div class="hero"><div class="row"><span class="caption">OFFLINE BALANCES</span>${icon('users',22)}</div>
 <div class="num">${net===0?'₹0':(net>0?'+':'')+money(net)}</div><small>${net>0?'Overall friends owe you':net<0?'Overall you owe friends':'Everyone is settled up'}</small>
 <div class="split"><div><small>Owed to you</small><strong>${money(owedToMe)}</strong></div><div><small>You owe</small><strong>${money(iOwe)}</strong></div></div></div>`+
 '<div class="card"><div class="row"><h2>Friends</h2>'+btn('addfriend','+ Add friend','link')+'</div>'+
 (splits.friends.length?splits.friends.map(f=>{
  const b=bal[f.id]||0
  return '<div class="line" style="display:block"><div class="row"><div class="fill"><strong>'+esc(f.name)+'</strong><small>'+(b>0?'owes you':b<0?'you owe':'settled up')+'</small></div><span class="'+(b>0?'pos':b<0?'neg':'')+'">'+(b===0?'₹0':money(Math.abs(b)))+'</span></div>'+
  '<div class="split-actions">'+(b!==0?btn('wabal:'+f.id,icon('share',14)+' WhatsApp','btn wa')+btn('settle:'+f.id,'Settle up','btn soft'):'')+btn('delfriend:'+f.id,'Remove','btn red')+'</div></div>'
 }).join(''):'<p>Add friends once, then split any bill completely offline.</p>')+'</div>'+
 '<div class="card"><div class="row"><h2>Recent splits</h2><small>'+splits.items.length+' total</small></div>'+
 (splits.items.length?splits.items.slice().sort((a,b)=>b.date.localeCompare(a.date)).map(it=>{
  const pendingCount=it.shares.filter(s=>s.who!==it.payer&&!(it.settled||[]).includes(s.who)).length
  return '<div class="line" style="display:block"><div class="row"><div class="fill"><strong>'+esc(it.title)+'</strong><small>'+format(it.date)+' · Paid by '+esc(friendName(it.payer))+' · '+it.shares.length+' ways</small></div><div class="end"><strong>'+money(it.total)+'</strong><div style="margin-top:4px">'+(pendingCount?'<span class="pill warn">'+pendingCount+' unsettled</span>':'<span class="pill">Settled</span>')+'</div></div></div>'+
  '<small style="margin-top:6px">'+it.shares.map(s=>esc(friendName(s.who))+': '+money(s.paise)).join(' · ')+'</small>'+
  '<div class="split-actions">'+btn('wasplit:'+it.id,icon('share',14)+' WhatsApp','btn wa')+btn('cpsplit:'+it.id,'Copy','btn soft')+btn('delsplit:'+it.id,'Delete','btn red')+'</div></div>'
 }).join(''):'<div class="empty"><span class="icon">'+icon('users',22)+'</span><h3>No splits yet</h3><p>Open any receipt and tap Split bill, or tap + New split above.</p></div>')+'</div>'
}
function summary(){const selected=batch.filter(r=>r.checked);$('#summary').innerHTML='<div class="row"><h2>'+money(sum(selected))+'</h2><small>'+selected.length+' / '+batch.length+' selected</small></div>'}
function themeSwitch(){
 const isDark=Device.darkMode()
 return '<div class="theme-switch" role="group" aria-label="Appearance">'+[
  {mode:1,label:'Light mode',iconName:'sun',selected:!isDark},
  {mode:2,label:'Dark mode',iconName:'moon',selected:isDark}
 ].map(choice=>`<button type="button" data-do="theme:${choice.mode}" data-theme-choice="${choice.mode}" aria-label="${choice.label}" aria-pressed="${choice.selected}">${icon(choice.iconName,20)}</button>`).join('')+'</div>'
}
function render(){
 $('header').innerHTML='<div class="brand"><span class="logo">'+icon('logo')+'</span>SpendTap</div><div class="header-tools">'+themeSwitch()+`<button type="button" class="icon-btn" data-do="privacy" aria-label="Privacy and security">${icon('shield',20)}</button></div>`
 const navItems=[{label:'Overview',ico:'home',go:0,on:page===0},{label:'Receipts',ico:'list',go:1,on:page===1},{label:'Splits',ico:'users',go:4,on:page===4},{label:'Scan',ico:'scan',go:2,on:page===2||page===3}]
 $('nav').innerHTML=navItems.map(n=>btn('go:'+n.go,icon(n.ico)+n.label,n.on?'primary':'')).join('')
 $('main').innerHTML=[dashboard,ledger,scan,review,splitsPage][page]()
 if(page===1)results()
 if(page===3)summary()
}
function edit(r,id){
 sheet(id==='new'?'Add receipt':'Edit receipt',
 '<label>App<select id="app">'+apps.map((x,i)=>'<option value="'+i+'" '+(i===r.app?'selected':'')+'>'+x+'</option>').join('')+'</select></label>'+
 '<label>Amount in ₹<input type="text" inputmode="decimal" id="money" placeholder="0.00" value="'+(r.amount?(Math.abs(r.amount)/100).toFixed(r.amount%100?2:0):'')+'"></label>'+
 '<div class="date-quick">'+btn('quickdate:0','Today','')+btn('quickdate:1','Yesterday','')+'</div>'+
 '<div class="split"><div><label>Date<input type="date" id="date" max="'+today()+'" value="'+r.date+'"></label></div><div><label>Time (optional)<input type="time" id="time" value="'+r.time+'"></label></div></div>'+
 '<label>Status<select id="type"><option value="paid">Completed</option><option value="excluded" '+(excluded(r)?'selected':'')+'>Excluded · cancelled, refunded or failed</option></select></label><small>Exclude the original purchase if refunded.</small>'+
 btn('save:'+id,'Save receipt')+(id.startsWith('edit')&&!excluded(r)?btn('split:'+id.split(':')[1],'Split bill with friends','btn soft'):'')+(id.startsWith('edit')?btn('delete:'+id.split(':')[1],'Delete receipt','btn red'):''))
}
function openSplitSheet(){
 const d=splitDraft
 const people=[{id:'me',name:'You'},...splits.friends]
 const chosen=[...new Set(['me',...d.selected])]
 sheet('Split bill',
 '<label>Title<input type="text" id="spt-title" maxlength="80" placeholder="Dinner / Ride" value="'+esc(d.title)+'"></label>'+
 '<div class="split"><div><label>Total (₹)<input type="text" inputmode="decimal" id="spt-total" placeholder="0.00" value="'+(d.total?(d.total/100).toFixed(d.total%100?2:0):'')+'"></label></div><div><label>Date<input type="date" id="spt-date" max="'+today()+'" value="'+d.date+'"></label></div></div>'+
 '<label>Paid by<select id="spt-payer">'+people.map(p=>'<option value="'+p.id+'" '+(p.id===d.payer?'selected':'')+'>'+esc(p.name)+'</option>').join('')+'</select></label>'+
 '<div class="row"><label style="margin:12px 0 0">Split with</label>'+btn('addfriend','+ Friend','link')+'</div>'+
 (splits.friends.length?'<div class="split-list">'+splits.friends.map(f=>'<label class="split-item"><input type="checkbox" data-spfriend="'+f.id+'" '+(d.selected.has(f.id)?'checked':'')+'>'+esc(f.name)+'</label>').join('')+'</div>':'<p>Add a friend to split this bill.</p>')+
 '<div class="chips">'+btn('spmode:equal','Equal',d.mode==='equal'?'on':'')+btn('spmode:custom','Custom',d.mode==='custom'?'on':'')+'</div>'+
 '<div id="spt-custom">'+(d.mode==='custom'?chosen.map(id=>'<div class="custom-row"><span>'+esc(friendName(id))+'</span><input type="text" inputmode="decimal" data-spamt="'+id+'" placeholder="0.00" value="'+(d.custom[id]||'')+'"></div>').join(''):'')+'</div>'+
 '<div id="spt-preview" class="split-preview"></div>'+
 (d.receiptIdx>=0?'<label class="inline"><input type="checkbox" id="spt-update" '+(d.updateReceipt?'checked':'')+'>Update SpendTap receipt to my share</label>':'')+
 btn('savesplit','Save split')+btn('saveshare',icon('share',16)+' Save & share on WhatsApp','btn wa'))
 updateSplitPreview()
}
function buildSplitShares(){
 const d=splitDraft
 const rawTotal=$('#spt-total')?$('#spt-total').value.trim():''
 const total=rawTotal&&/^\d{1,7}(\.\d{1,2})?$/.test(rawTotal)?Math.round(Number(rawTotal)*100):d.total
 d.total=total
 const participants=['me',...Array.from(d.selected)]
 if(d.payer!=='me'&&!participants.includes(d.payer))participants.push(d.payer)
 if(total<=0||participants.length<2)return {error:'Enter a valid total and select at least 1 friend.'}
 if(d.mode==='equal'){
  const eq=equalShares(total,participants.length)
  // Put payer at index 0 so payer absorbs remainder paise.
  const ordered=[d.payer,...participants.filter(x=>x!==d.payer)]
  return {total,shares:ordered.map((who,i)=>({who,paise:eq[i]}))}
 }
 let sumP=0
 const shares=[]
 for(const who of participants){
  const v=(d.custom[who]||'').trim()
  if(!/^\d{1,7}(\.\d{1,2})?$/.test(v))return {error:'Enter valid custom amounts for everyone.'}
  const p=Math.round(Number(v)*100)
  sumP+=p;shares.push({who,paise:p})
 }
 if(sumP!==total)return {error:'Custom shares total '+money(sumP)+' (must equal '+money(total)+').'}
 return {total,shares}
}
function updateSplitPreview(){
 const el=$('#spt-preview');if(!el)return
 const res=buildSplitShares()
 if(res.error){el.innerHTML=esc(res.error);return}
 el.innerHTML='<strong>'+money(res.total)+'</strong> · '+res.shares.length+' ways (paid by '+esc(friendName(splitDraft.payer))+')<br>'+
 res.shares.map(s=>esc(friendName(s.who))+': <strong>'+money(s.paise)+'</strong>').join(' · ')
}
function persistSplit(shareNow){
 splitDraft.title=($('#spt-title')?.value||'').trim()||'Shared bill'
 splitDraft.date=$('#spt-date')?.value||today()
 splitDraft.payer=$('#spt-payer')?.value||'me'
 const built=buildSplitShares()
 if(built.error)throw Error(built.error)
 const item={id:uid('s'),title:splitDraft.title,date:splitDraft.date,total:built.total,payer:splitDraft.payer,shares:built.shares,settled:[]}
 const next={friends:splits.friends.slice(),items:[item,...splits.items]}
 saveSplits(next)
 if(splitDraft.receiptIdx>=0&&splitDraft.updateReceipt&&rows[splitDraft.receiptIdx]){
  const mine=built.shares.find(s=>s.who==='me')
  if(mine&&mine.paise>0){
   const copy=rows.slice()
   copy[splitDraft.receiptIdx]={...copy[splitDraft.receiptIdx],amount:mine.paise}
   save(copy)
  }
 }
 if(shareNow)Device.shareText?.(splitShareText(item),'com.whatsapp')
 go(4)
 notice(shareNow?'Split saved · opening WhatsApp':'Split saved offline')
}
function action(cmd){
 const [a,b,c]=cmd.split(':'),i=Number(b)
 switch(a){
 case 'dismiss':closeSheet();break
 case 'go':merchant=-1;go(i);break
 case 'privacy':
 sheet('Privacy & security','<div class="card"><div class="inline">'+icon('lock')+'<h2>100% offline & encrypted</h2></div><p>Receipts and splits are encrypted on this device with Android Keystore. SpendTap has no Internet permission.</p><p>Sharing opens WhatsApp or your share sheet with only the text you choose.</p></div>'+btn('appearance','Appearance · '+appearanceOptions[Device.appearance()],'btn soft')+btn('lock','Lock now')+(Device.connected()?btn('disable','Disable history reader','btn soft'):'')+btn('wipe','Erase local data','btn red'));break
 case 'appearance':
 sheet('Appearance',appearanceOptions.map((label,index)=>btn('theme:'+index,label+(Device.appearance()===index?' · selected':''),'btn soft')).join(''));break
 case 'theme':
 Device.setAppearance(i)
 applyAppearance();closeSheet();break
 case 'disable':Device.disable();closeSheet();setTimeout(render,600);break
 case 'settings':Device.settings();break
 case 'lock':Device.lockNow();break
 case 'wipe':sheet('Erase all data?','<p>Saved receipts, friends and splits will be permanently deleted.</p>'+btn('erase','Erase everything','btn red'));break
 case 'erase':save([]);saveSplits({friends:[],items:[]});batch=[];Device.discard();go(0);break
 case 'period':
 if(i===3)sheet('Date range','<label>From<input type="date" id="from" value="'+start+'"></label><label>Through<input type="date" id="to" value="'+end+'"></label>'+btn('range','Apply dates'))
 else{period=i;go(page)}break
 case 'range':
 if(!$('#from').value||!$('#to').value||$('#from').value>$('#to').value)throw Error('Choose a valid date range.')
 start=$('#from').value;end=$('#to').value;period=3;go(page);break
 case 'clearfilter':period=0;merchant=-1;go(page);break
 case 'clearsearch':query='';limit=50;if($('#find'))$('#find').value='';results();break
 case 'quickdate':{const d=new Date();d.setDate(d.getDate()-i);if($('#date'))$('#date').value=iso(d);break}
 case 'toggleall':{const target=!batch.every(r=>r.checked);batch.forEach(r=>r.checked=target);render();break}
 case 'skipdups':batch.forEach(r=>{if(r.duplicate)r.checked=false});render();break
 case 'sharesummary':{
  const sel=rows.filter(filterDates)
  const ins=computeInsights(sel)
  const text=['SpendTap summary ('+(period===3?format(start)+' – '+format(end):['All time','This month','This year'][period])+')','Total: '+money(sum(sel)),...ins.map(x=>'• '+x.plain)].join('\n')
  Device.shareText?.(text,'')
  break}
 case 'bar':start=previous(5-i);end=iso(new Date(new Date(start+'T12:00:00').getFullYear(),Number(start.slice(5,7)),0));period=3;merchant=-1;go(1);break
 case 'app':case 'merchant':merchant=i;go(1);break
 case 'more':limit+=50;results();break
 case 'new':edit({app:Math.max(0,merchant),amount:0,date:today(),time:''},'new');break
 case 'edit':edit(rows[i],cmd);break
 case 'fix':edit(batch[i],cmd);break
 case 'split':{
  const r=rows[i];if(!r||excluded(r))throw Error('Only completed receipts can be split.')
  splitDraft={receiptIdx:i,title:appName(r.app)+' order',date:r.date,total:r.amount,payer:'me',selected:new Set(),mode:'equal',custom:{},updateReceipt:false}
  openSplitSheet();break}
 case 'newsplit':
  splitDraft={receiptIdx:-1,title:'',date:today(),total:0,payer:'me',selected:new Set(),mode:'equal',custom:{},updateReceipt:false}
  openSplitSheet();break
 case 'addfriend':
  sheet('Add friend','<label>Name<input type="text" id="fname" maxlength="40" placeholder="Rahul" autocomplete="off"></label>'+btn('savefriend','Add friend'));break
 case 'savefriend':{
  const name=($('#fname')?.value||'').trim()
  if(!name)throw Error('Enter a friend name.')
  const id=uid('f')
  saveSplits({friends:[...splits.friends,{id,name}],items:splits.items})
  if(page===4&&!splitDraft.total){closeSheet();render();notice('Added '+name)}
  else{splitDraft.selected.add(id);openSplitSheet()}
  break}
 case 'delfriend':{
  const b2=computeBalances()[b]||0
  if(b2!==0)throw Error('Settle up with '+friendName(b)+' first before removing.')
  saveSplits({friends:splits.friends.filter(f=>f.id!==b),items:splits.items})
  render();notice('Friend removed');break}
 case 'spmode':
  splitDraft.title=($('#spt-title')?.value||splitDraft.title)
  splitDraft.date=($('#spt-date')?.value||splitDraft.date)
  splitDraft.payer=($('#spt-payer')?.value||splitDraft.payer)
  if($('#spt-total')&&/^\d{1,7}(\.\d{1,2})?$/.test($('#spt-total').value.trim()))splitDraft.total=Math.round(Number($('#spt-total').value.trim())*100)
  splitDraft.mode=b;openSplitSheet();break
 case 'savesplit':persistSplit(false);break
 case 'saveshare':persistSplit(true);break
 case 'wasplit':{
  const it=splits.items.find(x=>x.id===b);if(it)Device.shareText?.(splitShareText(it),'com.whatsapp');break}
 case 'cpsplit':{
  const it=splits.items.find(x=>x.id===b);if(it){Device.copyText?.(splitShareText(it));notice('Split copied');}break}
 case 'wabal':Device.shareText?.(friendReminderText(b),'com.whatsapp');break
 case 'settle':{
  const next={friends:splits.friends,items:splits.items.map(it=>{
   const involves=(it.payer==='me'&&it.shares.some(s=>s.who===b))||(it.payer===b&&it.shares.some(s=>s.who==='me'))
   if(!involves)return it
   const set=new Set(it.settled||[]);set.add(b)
   return {...it,settled:[...set]}
  })}
  saveSplits(next);render();notice('Settled up with '+friendName(b));break}
 case 'delsplit':
  saveSplits({friends:splits.friends,items:splits.items.filter(x=>x.id!==b)})
  render();notice('Split deleted');break
 case 'save':{
 const value=$('#money').value.trim()
 if(!/^\d{1,7}(\.\d{1,2})?$/.test(value))throw Error('Enter a rupee amount with up to two decimals.')
 const r={app:+$('#app').value,date:$('#date').value,time:$('#time').value,amount:Math.round(Number(value)*100),excluded:$('#type').value==='excluded'}
 if(!valid(r)||r.app>=apps.length)throw Error('Check the amount and date. Future purchases are excluded.')
 if(b==='fix'){if(r.excluded){batch.splice(+c,1);if(!batch.length){Device.discard();go(0);return}}else batch[+c]={...r,checked:false};markDuplicates(false)}
 else{
 const copy=rows.slice()
 if(!r.excluded&&copy.some((x,j)=>j!==Number(c)&&similar(x,r))&&!$('#duplicateOK')?.checked){
 if(!$('#duplicateOK'))$('dialog .error').insertAdjacentHTML('beforebegin','<label class="inline"><input id="duplicateOK" type="checkbox">Keep this possible duplicate</label>')
 throw Error('A similar receipt exists. Confirm to keep both.')
 }
 if(b==='new')copy.push(r);else copy[+c]=r
 save(copy);markDuplicates(false)
 }
 closeSheet();render();notice(b==='fix'?'Updated. Select to include.':'Receipt saved');break}
 case 'delete':sheet('Remove this receipt?',btn('remove:'+i,'Delete permanently','btn red'));break
 case 'remove':save(rows.filter((_,j)=>j!==i));markDuplicates(false);closeSheet();render();break
 case 'start':
 if(batch.length){go(3);notice('Finish this review first.');break}
 if(!Device.connected()){notice('Enable the history reader first.');break}
 sheet('Scan '+apps[i]+'?', '<p>'+(scanHints[i]||'Open your history and tap Start here.')+'</p>'+btn('launch:'+i,'Open '+apps[i]));break
 case 'launch':closeSheet();Device.start(i);break
 case 'discard':sheet('Discard suggestions?',btn('clear','Discard this scan','btn red'));break
 case 'clear':Device.discard();batch=[];go(0);break
 case 'accept':{
 const picked=batch.filter(x=>x.checked)
 if(!picked.length)throw Error('Select receipts first.')
 sheet('Confirm '+money(sum(picked))+'?', '<p>Save '+picked.length+' receipts and discard the rest?</p>'+(picked.some(x=>x.duplicate)?'<p class="error">Selection includes possible duplicates.</p>':'')+btn('commit','Confirm and save'));break}
 case 'commit':{
 const picked=batch.filter(x=>x.checked).map(({app,date,time,amount})=>({app,date,time,amount}))
 save(rows.concat(picked));Device.discard();batch=[];period=0;go(0);notice(picked.length+' receipts saved');break}
 }
}
function markDuplicates(initial){
 batch.forEach((r,i)=>{
 const dup=rows.some(x=>similar(x,r))||batch.slice(0,i).some(x=>similar(x,r))
 if(initial||dup&&!r.duplicate)r.checked=false
 r.duplicate=dup
 })
}
document.addEventListener('click',e=>{
 const el=e.target.closest('[data-do]')
 if(el)try{action(el.dataset.do)}catch(err){notice(err.message)}
})
document.addEventListener('input',e=>{
 if(e.target.id==='find'){query=e.target.value.trim().toLowerCase();limit=50;results()}
 if(e.target.dataset.check!==undefined){batch[+e.target.dataset.check].checked=e.target.checked;summary()}
 if(e.target.id==='spt-total')updateSplitPreview()
 if(e.target.dataset.spamt!==undefined){splitDraft.custom[e.target.dataset.spamt]=e.target.value;updateSplitPreview()}
})
document.addEventListener('change',e=>{
 if(e.target.dataset.spfriend!==undefined){
  const id=e.target.dataset.spfriend
  if(e.target.checked)splitDraft.selected.add(id);else splitDraft.selected.delete(id)
  if(splitDraft.mode==='custom')openSplitSheet();else updateSplitPreview()
 }
 if(e.target.id==='spt-payer'){splitDraft.payer=e.target.value;updateSplitPreview()}
 if(e.target.id==='spt-update')splitDraft.updateReceipt=e.target.checked
})
function init(){
 applyAppearance()
 try{
 rows=JSON.parse(Device.load())
 if(!Array.isArray(rows)||!rows.every(valid))throw Error()
 try{const sp=JSON.parse(Device.loadSplits?.()||'{"friends":[],"items":[]}');if(Array.isArray(sp.friends)&&Array.isArray(sp.items))splits=sp}catch(ignored){}
 batch=JSON.parse(Device.candidates()).filter(x=>valid(x)&&x.app<apps.length)
 markDuplicates(true)
 if(batch.length)page=3
 const hint=Device.scanHint?.()
 if(!batch.length&&hint)page=2
 render()
 if(!batch.length&&hint)notice(hint)
 }catch(e){$('main').textContent='Could not open your encrypted ledger. No changes saved. Lock and reopen SpendTap.'}
}
init()