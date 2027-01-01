// Import preview, editing after import, and how roads are drawn by how much we know about them.
// Why: on 2027-01-01 the owner dropped the raw feasibility files (blr.geojson, nh.geojson, pune.geojson)
// instead of the packs. Their contractors sit in a nested list, the dialog only maps flat columns, and
// 3,976 roads landed with "0 named", all drawn full-strength purple. Nothing said so before Import, and
// nothing could be fixed after. This suite replays that with the FICTIONAL converter fixtures.
import fs from 'fs'; import path from 'path'; import { execFileSync } from 'child_process'; import { serve, ROOT } from './harness.mjs'; import { LOG, checker, fresh, finish, Z } from './helpers.mjs';
const log=LOG(), c=checker(log); await serve(8765); setTimeout(()=>{log('HARD TIMEOUT');process.exit(2)},170000);
const OUT='/tmp/atlas-packs-14'; fs.rmSync(OUT,{recursive:true,force:true}); fs.mkdirSync(OUT,{recursive:true});
const DS=path.join(ROOT,'..','..','Datasets'), RAW=path.join(DS,'tests','fixtures');
execFileSync('python3',[path.join(DS,'tools','make_packs.py'),'--data',RAW,'--out',OUT,'--quiet']);
// a second highway pack that shares road ids with the first, as MoRTH and NHAI do on the real data (87 shared lines)
const nh=JSON.parse(fs.readFileSync(OUT+'/datasource_nh_morth.json','utf8'));
fs.writeFileSync(OUT+'/datasource_nh_other.json',JSON.stringify({...nh,source:{...nh.source,name:'Other highway awards (FICTIONAL)'}}));

let dialogs=0;
const {ctx,page,errs}=await fresh(); page.on('dialog',d=>{ dialogs++; d.accept(); });
const ev=(f,a)=>page.evaluate(f,a); const settle=(ms=500)=>page.waitForTimeout(ms);
await page.click('#modeSwitch [data-mode=atlas]'); await settle(600);
const open=async(file)=>{ await page.setInputFiles('#atSrcInput',[file]); await page.waitForSelector('#atModal.on'); await settle(300); };
const go=async()=>{ await page.click('#atmGo'); await page.waitForSelector('#atModal.on',{state:'hidden',timeout:3000}).catch(()=>{}); await settle(700); };
const draft=(file)=>ev(async(t)=>AitkenAtlas.readSourceDraft(new File([t.body],t.name)),{body:fs.readFileSync(file,'utf8'),name:path.basename(file)});
const preview=(file,mapping)=>ev(async([t,m])=>{ const d=await AitkenAtlas.readSourceDraft(new File([t.body],t.name)); const p=AitkenAtlas.previewImport(d,m||undefined); return {s:p.summary,nested:AitkenAtlas.nestedLists(d),roads:p.roads.map(r=>({name:r.name,contractor:r.contractor,match:r.match,props:r.props,tier:AitkenAtlas.roadTier(r)}))}; },[{body:fs.readFileSync(file,'utf8'),name:path.basename(file)},mapping]);
const srcId=(n)=>ev((n)=>{ const e=[...AitkenAtlas.Model.sources.entries()].find(([k,s])=>s.meta.name.includes(n)); return e&&e[0]; },n);
const codes=(s)=>s.warnings.map(w=>w.level+':'+w.code);

log('# the owner\'s accident: a raw file whose contractors are in a nested list');
let p=await preview(RAW+'/blr.geojson');
c('the nested "awards" list is found, with its contractor key',p.nested.length===1&&p.nested[0].field==='awards'&&p.nested[0].key==='contractor'&&p.nested[0].rows===3,p.nested);
c('summary: 3 roads, all lines, 0 would name a contractor',p.s.total===3&&p.s.lines===3&&p.s.withContractor===0&&p.s.confirmed===0&&p.s.baseline===3,p.s);
c('it warns: no contractor, and points at the pack for the nested list',codes(p.s).includes('warn:no-contractor')&&codes(p.s).includes('warn:nested-list')&&/awards/.test(p.s.warnings.find(w=>w.code==='nested-list').text)&&/make_packs/.test(p.s.warnings.find(w=>w.code==='nested-list').text),p.s.warnings);
c('the region is detected before import (Bengaluru)',p.s.regionId==='bengaluru',p.s.regionId);
c('the nested list is not copied into the road record, so held names cannot leak',!/RAVI|SURESH|LAKSHMI|ANIL V/.test(JSON.stringify(p.roads))&&/^4 entries/.test(String(p.roads[0].props.awards)),p.roads[0].props);

log('\n# the same roads from the pack');
p=await preview(OUT+'/datasource_blr_awards.json');
c('pack: 3 roads, 2 confirmed, 1 baseline, no warnings',p.s.total===3&&p.s.confirmed===2&&p.s.baseline===1&&!p.s.warnings.some(w=>w.level==='warn'),p.s);
p=await preview(OUT+'/datasource_nh_morth.json');
c('highways: 1 located section confirmed, 2 whole-highway lines unconfirmed',p.s.confirmed===1&&p.s.unconfirmed===2&&p.s.baseline===0,p.s);
p=await preview(OUT+'/datasource_pune_osm_roads.json');
c('a baseline pack is told apart from a broken mapping: info, not a warning',codes(p.s).includes('info:no-contractor')&&!codes(p.s).includes('warn:no-contractor'),p.s.warnings);

log('\n# a flat file: the preview follows the mapping');
p=await preview(Z+'contractors_geo.geojson');
c('guessed mapping: 6 roads, 5 confirmed, region Pune, no warnings',p.s.total===6&&p.s.confirmed===5&&p.s.regionId==='pune'&&!p.s.warnings.some(w=>w.level==='warn'),p.s);
p=await preview(Z+'contractors_geo.geojson',{name:'road_name',ref:'ref',contractor:''});
c('contractor column unmapped: 0 named and a warning',p.s.withContractor===0&&codes(p.s).includes('warn:no-contractor'),p.s);
p=await preview(Z+'contractors_nogeo.csv');
c('records without geometry are counted and explained',p.s.noGeom===6&&codes(p.s).includes('info:no-geometry'),p.s);

log('\n# the dialog: a preview panel beside the map, with the draft drawn');
await open(RAW+'/blr.geojson');
const ui=await ev(()=>{ const m=document.querySelector('#atModal'), pv=document.querySelector('#atmPreview'), mp=document.querySelector('#atMap').getBoundingClientRect(); const hit=document.elementFromPoint(mp.left+mp.width*0.35,mp.top+mp.height/2);
  return {dock:m.classList.contains('dock'),pv:pv&&pv.innerText,warn:document.querySelector('#atmWarn')&&document.querySelector('#atmWarn').innerText,rows:document.querySelectorAll('#atmSample tr').length,mapVisible:!!hit&&!!hit.closest('#atMap'),draft:AitkenAtlas.Active.draft&&AitkenAtlas.Active.draft.items.length}; });
c('the dialog docks to the side, the map stays visible and clickable',ui.dock&&ui.mapVisible,ui);
c('the preview says how many roads will name a contractor',/0 of 3/.test(ui.pv||''),ui.pv);
c('the warnings are in the dialog, naming the nested list',/awards/.test(ui.warn||'')&&/pack/i.test(ui.warn||''),ui.warn);
c('a sample of the resulting roads is listed (header + 3 rows)',ui.rows===4,ui.rows);
c('all 3 draft roads are drawn on the map',ui.draft===3,ui.draft);
await page.click('#atmCancel'); await settle(400);
c('Cancel: nothing saved and the draft is gone',await ev(()=>AitkenAtlas.Model.sources.size===0&&!AitkenAtlas.Active.draft&&AitkenAtlas.Store.all('SELECT COUNT(*) n FROM roads')[0].n===0));

await open(Z+'contractors_geo.geojson');
await page.selectOption('#atmCon_f',''); await settle(500);
let pv=await ev(()=>({t:document.querySelector('#atmPreview').innerText,w:document.querySelector('#atmWarn').innerText}));
c('changing the mapping updates the preview at once',/0 of 6/.test(pv.t)&&/contractor/i.test(pv.w),pv);
await page.selectOption('#atmCon_f','contractor_name'); await settle(500);
pv=await ev(()=>({t:document.querySelector('#atmPreview').innerText,draft:AitkenAtlas.Active.draft.items.length,blue:AitkenAtlas.Active.draft.items.filter(i=>AitkenAtlas.roadTier(i.road)==='confirmed').length}));
c('and the draft on the map follows (5 of 6 confirmed)',/5 of 6/.test(pv.t)&&pv.draft===6&&pv.blue===5,pv);
await page.selectOption('#atmCon_f',''); await settle(300);
await go();
const flatId=await srcId('contractors_geo');
c('imported with no contractor column, as the owner did: 0 named',await ev((id)=>AitkenAtlas.Model.sources.get(id).meta.nNamed===0,flatId));
c('the draft layer is removed once the real one is drawn',await ev(()=>!AitkenAtlas.Active.draft));

log('\n# how roads are drawn: confirmed bold, unconfirmed dashed, baseline faint');
await open(OUT+'/datasource_nh_morth.json'); await go(); await open(OUT+'/datasource_pune_osm_roads.json'); await go(); await open(OUT+'/datasource_blr_awards.json'); await go();
await ev(()=>AitkenAtlas.map.setView([18.55,73.80],13,{animate:false})); await settle(600);
const sty=await ev(()=>{ const out={}; for(const [id,a] of AitkenAtlas.Active.sources) for(const i of a.items){ const t=AitkenAtlas.roadTier(i.road); (out[t]=out[t]||[]).push({w:i.layer.options.weight,op:i.layer.options.opacity,dash:i.layer.options.dashArray||null,col:i.layer.options.color}); } const cs=getComputedStyle(document.querySelector('#atlas')); return {out,contr:cs.getPropertyValue('--at-contr').trim(),ds:cs.getPropertyValue('--at-ds').trim()}; });
const T=sty.out, mx=(k,f)=>Math.max(...(T[k]||[]).map(f)), mn=(k,f)=>Math.min(...(T[k]||[]).map(f));
c('all three tiers are present',T.confirmed&&T.unconfirmed&&T.baseline,Object.keys(T));
c('confirmed roads: blue, solid, the heaviest',T.confirmed.every(x=>x.col===sty.contr&&!x.dash)&&mn('confirmed',x=>x.w)>mx('baseline',x=>x.w),T);
c('unconfirmed (stretch not located): purple, dashed, lighter than confirmed',T.unconfirmed.every(x=>x.col===sty.ds&&x.dash)&&mx('unconfirmed',x=>x.op)<mn('confirmed',x=>x.op),T.unconfirmed);
c('baseline (no contractor named): thin and faint',mx('baseline',x=>x.op)<=0.25&&mx('baseline',x=>x.w)<mn('confirmed',x=>x.w),T.baseline);
const lg=await ev(()=>document.querySelector('#atLegend').innerText);
c('the legend names the three kinds of dataset road',/Confirmed contractor/i.test(lg)&&/not located/i.test(lg)&&/no contractor named/i.test(lg),lg);

log('\n# overlap and replacement are announced before import');
p=await preview(OUT+'/datasource_nh_other.json');
c('a pack sharing road ids with a loaded one: overlap named with its count',p.s.overlaps.length===1&&p.s.overlaps[0].n===3&&/National highways/.test(p.s.overlaps[0].name)&&codes(p.s).includes('info:overlap'),p.s.overlaps);
p=await preview(OUT+'/datasource_nh_morth.json');
c('re-dropping a loaded pack: "replaces" with the old road count',p.s.replaces&&p.s.replaces.nRoads===3&&codes(p.s).includes('info:replaces'),p.s.replaces);

log('\n# editing a source after import');
const nhId=await srcId('National highways');
await ev((id)=>{ [...document.querySelectorAll('#atSrcList .at-row')].find(r=>r.dataset.id===id||/National highways/.test(r.textContent)).querySelector('[data-act=info]').click(); },nhId); await settle(400);
c('a pack has an Edit button but no re-mapping (it has no columns)',await ev(()=>!!document.querySelector('#atCard [data-card=srcedit]')&&!document.querySelector('#atCard [data-card=srcremap]')));
await page.click('#atCard [data-card=srcedit]'); await settle(300);
await page.fill('#atsName','My highways <img src=x onerror=alert(1)>'); await page.fill('#atsLic','own notes'); await page.fill('#atsUrl','javascript:alert(2)'); await page.fill('#atsRet','2026-12'); await page.fill('#atsNotes','checked by me');
await page.click('#atCard [data-card=srccol][data-v="#E8A33D"]'); await page.click('#atCard [data-card=srcsave]'); await settle(600);
const ed=await ev((id)=>{ const m=AitkenAtlas.Model.sources.get(id).meta; const row=AitkenAtlas.Store.all('SELECT name,license,url,retrieved,notes,meta_json FROM sources WHERE id=?',[id])[0]; const a=AitkenAtlas.Active.sources.get(id); return {m:{name:m.name,lic:m.license,url:m.url,ret:m.retrieved,notes:m.notes,color:m.color},row,list:document.querySelector('#atSrcList').innerText,imgs:document.querySelectorAll('#atSrcList img, #atCard img').length,cols:a.items.map(i=>({t:AitkenAtlas.roadTier(i.road),col:i.layer.options.color}))}; },nhId);
c('name, licence, date and notes are saved (in memory and in SQLite)',ed.m.name.startsWith('My highways')&&ed.row.name===ed.m.name&&ed.row.license==='own notes'&&ed.row.retrieved==='2026-12'&&ed.row.notes==='checked by me',ed);
c('a javascript: link is refused',ed.m.url===''&&ed.row.url==='',ed.m.url);
c('the new name shows in the list as text, never as HTML',/My highways/.test(ed.list)&&ed.imgs===0&&dialogs===0,[ed.imgs,dialogs]);
c('the source colour paints its unconfirmed roads; confirmed stays blue',ed.m.color==='#E8A33D'&&ed.cols.filter(x=>x.t==='unconfirmed').every(x=>x.col==='#E8A33D')&&ed.cols.filter(x=>x.t==='confirmed').every(x=>x.col===sty.contr),ed.cols);

log('\n# changing the column mapping after import');
await ev((id)=>{ [...document.querySelectorAll('#atSrcList .at-row')].find(r=>/contractors_geo/.test(r.textContent)).querySelector('[data-act=info]').click(); },flatId); await settle(400);
c('a mapped file offers "Change mapping"',await ev(()=>!!document.querySelector('#atCard [data-card=srcremap]')));
await page.click('#atCard [data-card=srcremap]'); await page.waitForSelector('#atModal.on'); await settle(300);
c('the dialog opens with the mapping as it was saved (contractor: none)',await ev(()=>document.querySelector('#atmCon_f').value===''&&document.querySelector('#atmName_f').value==='road_name'));
await page.selectOption('#atmCon_f','contractor_name'); await settle(300); await go();
const rm=await ev((id)=>({n:AitkenAtlas.Model.sources.size,named:AitkenAtlas.Model.sources.get(id)&&AitkenAtlas.Model.sources.get(id).meta.nNamed}),flatId);
c('re-mapped in place: same source, now 5 named, no duplicate',rm.named===5&&rm.n===4,rm);

log('\n# everything survives a reload; the store gained a table, not a version');
await ev(()=>AitkenAtlas.Store.flush()); await settle(800);
await page.reload({waitUntil:'domcontentloaded'}); await page.waitForSelector('html[data-atlas-ready="1"]',{timeout:20000}); await settle(1500);
const after=await ev(([nhId,flatId])=>({v:AitkenAtlas.Store.all('PRAGMA user_version')[0].user_version,nh:AitkenAtlas.Model.sources.get(nhId).meta,raw:AitkenAtlas.Store.all('SELECT source_id FROM source_raw').map(r=>r.source_id),flat:AitkenAtlas.Model.sources.get(flatId).meta.nNamed}),[nhId,flatId]);
c('user_version stays 1, so an older Workbench still opens this database',after.v===1,after.v);
c('edited details and colour are back',after.nh.name.startsWith('My highways')&&after.nh.color==='#E8A33D'&&after.nh.notes==='checked by me',after.nh);
c('only the mapped file keeps its original rows (packs need none)',after.raw.length===1&&after.raw[0]===flatId,after.raw);
c('the re-mapping is kept',after.flat===5,after.flat);
await ev((id)=>{ [...document.querySelectorAll('#atSrcList .at-row')].find(r=>/contractors_geo/.test(r.textContent)).querySelector('[data-act=del]').click(); },flatId); await settle(500);
c('removing a source removes its stored rows too',await ev(()=>AitkenAtlas.Store.all('SELECT COUNT(*) n FROM source_raw')[0].n===0));
c('no console or page errors',errs.length===0,errs);
await ctx.close(); process.exit(await finish(c));
