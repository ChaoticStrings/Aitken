// The section map in docs/workbench/README.md stays true: every `/* ===` banner in
// workbench.html is named there. No browser: it reads the two files. Banners are the way to
// find code in a 6,600-line file (line numbers drift), so a banner the map doesn't know is a
// section nobody can find. Lower-case banners are subsections inside F. MAP ENGINE and are
// not listed one by one.
import fs from 'fs'; import path from 'path'; import { fileURLToPath } from 'url';
import { LOG, checker } from './helpers.mjs';
const here=path.dirname(fileURLToPath(import.meta.url)), root=path.join(here,'..','..');
const log=LOG(), c=checker(log);
const html=fs.readFileSync(path.join(root,'Prototype','workbench.html'),'utf8').split('\n');
const map=fs.readFileSync(path.join(root,'docs','workbench','README.md'),'utf8');
const names=[];
html.forEach((l,i)=>{
  let m=l.match(/^\/\* =+ (.+?) =+(?: \*\/)?\s*$/), n=null;
  if(m) n=m[1]; else if(/^\/\* =+\s*$/.test(l)) n=html[i+1].trim().split(' -- ')[0];
  if(!n || !/^[A-Z]/.test(n)) return;
  names.push(n.split(':')[0].replace(/ \+ .*$/,'').trim());
});
c('the file has banners to check',names.length>40,names.length);
for(const n of [...new Set(names)]) c('section map names `'+n+'`',map.includes('`'+n+'`'));
c('the map points at DSP MIRROR, the detector copy',map.includes('**`DSP MIRROR`**'));
process.exit(c.done()?1:0);
