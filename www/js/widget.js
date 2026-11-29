'use strict';
/* Feeds the Android home-screen widget. The widget cannot read the app's storage, so after each save the app
   hands the Android side a small summary: conference standings, or the next playoff games, plus tiny logos. */
function widgetData(){
  const U=APP.U;if(!U)return null;const s=U.setup,v=liveView(),tab=tableOf(v),srcs={};
  const use=(key,src)=>{srcs[key]=src;return key;};
  const team=t=>({abbr:t.abbr,color:safeColor(t.color),logo:use(t.id,tSrc(t))});
  const out={league:s.leagueName,year:v.year,universe:U.name,leagueLogo:use('league',lSrc(s))};
  const standings=()=>{const seeds=seedsFor(v,tab);return v.confs.filter(c=>seeds[c.id]).map(c=>{const sd=seeds[c.id],order=sd.seeds.concat(sd.order.filter(id=>!sd.seeds.includes(id)));
    return {name:c.name,cut:sd.seeds.length,rows:order.map(id=>Object.assign(team(vTeam(v,id)),{rec:recStr(tab[id].o)}))};});};
  const played=regGames(v).filter(g=>g.played);
  if(v.phase==='playoffs'&&v.po){
    const open=openPoGames().sort((a,b)=>a.round-b.round||(a.confId?0:1)-(b.confId?0:1));
    out.mode='playoffs';out.title=v.year+' Playoffs';
    out.games=open.slice(0,6).map(g=>{const c=g.confId&&v.confs.find(x=>x.id===g.confId);
      const side=id=>{const t=vTeam(v,id);return Object.assign(team(t),{name:t.name,seed:Object.values(v.po.confs).map(x=>x.seed[id]).find(Boolean)||0,rec:recStr(tab[id].o)});};
      const label=roundLabel(v,g);
      return {label:c?c.name+' · '+label:label,neutral:!!g.neutral,away:side(g.a),home:side(g.h)};});
    out.subtitle=open.length===1?'Next game':'Next matchups';
  }else if(v.phase==='complete'&&v.po&&v.po.champ){
    const ch=vTeam(v,v.po.champ),last=(v.po.order||[]).slice(-1)[0],g=last&&gameById(v,last);
    let line=ch.name;
    if(v.po.runner&&g){const mine=g.h===ch.id?g.hs:g.as,theirs=g.h===ch.id?g.as:g.hs;line+=' beat the '+vTeam(v,v.po.runner).name+' '+mine+'-'+theirs;}
    out.mode='champion';out.title=v.year+' '+s.leagueName+' Champions';out.subtitle=titleLabel(v);out.champion=Object.assign(team(ch),{name:ch.name,line});
  }else{
    out.mode='standings';out.confs=standings();
    const wk=played.length?Math.max(...played.map(g=>g.wk)):0;
    const partial=wk&&regGames(v).some(g=>g.wk===wk&&!g.played);
    out.title=v.year+' Standings';
    out.subtitle=!wk?'No games played yet':partial?'Week '+wk+' in progress':played.length===regGames(v).length?'Final · through Week '+wk:'Through Week '+wk;
  }
  return {data:out,srcs};
}
const widgetLogos={};
/* logos can be large uploads or SVG badges; the widget gets small PNG copies */
function widgetPng(src){
  if(!widgetLogos[src])widgetLogos[src]=new Promise(res=>{const i=new Image();
    i.onload=()=>{try{const c=document.createElement('canvas');c.width=c.height=48;const k=Math.min(48/(i.naturalWidth||48),48/(i.naturalHeight||48)),w=(i.naturalWidth||48)*k,h=(i.naturalHeight||48)*k;
      c.getContext('2d').drawImage(i,(48-w)/2,(48-h)/2,w,h);res(c.toDataURL('image/png').split(',')[1]);}catch(e){res('');}};
    i.onerror=()=>res('');i.src=src;});
  return widgetLogos[src];
}
async function widgetPayload(){
  const w=widgetData();if(!w)return null;const logos={};
  await Promise.all(Object.entries(w.srcs).map(async([k,src])=>{logos[k]=await widgetPng(src);}));
  return JSON.stringify(Object.assign(w.data,{logos}));
}
let widgetLast='',widgetRun=0;
async function pushWidget(){
  if(!IS_NATIVE||!window.Capacitor.Plugins.GridironWidget)return;
  const run=++widgetRun;
  try{const json=await widgetPayload();if(!json||run!==widgetRun||json===widgetLast)return;
    await nativePlugin('GridironWidget').update({data:json});widgetLast=json;}
  catch(e){console.warn('widget update failed',e);}
}
