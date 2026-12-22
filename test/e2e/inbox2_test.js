const {chromium}=require('playwright');const fake=require('./fakeTD');
const T=new Date().toISOString().slice(0,10);
const F1=fake({user:{email:'rm@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'M1',content:'Main inbox task',project_id:'A0',priority:1},{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
const F2=fake({user:{email:'rnd@x'},projects:[{id:'B0',name:'Inbox',inbox_project:true},{id:'B1',name:'pool'}],
 sections:[{id:'R1',project_id:'B1',name:'ADMIN Waiting',section_order:1}],
 items:[{id:'V1',content:'Nadar',project_id:'B0',priority:1,due:{date:T+'T08:00:00'},description:'↔ 1h'},{id:'V2',content:'Comprar pan',project_id:'B0',priority:1,due:{date:T}}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const errs=[];
 const ctx=await b.newContext({viewport:{width:1500,height:900}});
 const key=await (async()=>{const s=require('fs').readFileSync(require('path').resolve(__dirname,'../../src/app.html'),'utf8');return s.match(/TDKEY='([^']+)'/)[1]})();
 await ctx.addInitScript(k=>{if(!localStorage.getItem(k))localStorage.setItem(k,JSON.stringify([{label:'gas_rm',token:'t1'},{label:'gas_rnd',token:'t2'}]))},key);
 const p=await ctx.newPage();p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());
 await p.route('https://api.todoist.com/**',r=>{const a=r.request().headers()['authorization']||'';return (a.includes('t2')?F2:F1).handler(r)});
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(3500);
 await p.click('#tab-plan');console.log('options',await p.$$eval('#proj-sel option',o=>o.map(x=>x.value).join(' ')));await p.selectOption('#proj-sel',await p.$eval('#proj-sel',s=>[...s.options].find(o=>/inbox/i.test(o.value+o.text)).value));await p.waitForTimeout(500);
 console.log('Inbox cards:',await p.$$eval('#side .card',cs=>cs.map(c=>c.textContent.trim().slice(0,30))));
 await p.selectOption('#proj-sel','@today');await p.waitForTimeout(500);
 console.log('Today:',await p.$$eval('#side .card',cs=>cs.map(c=>c.textContent.trim().slice(0,30))));
 console.log('blocks:',await p.$$eval('.blk',cs=>cs.map(c=>c.textContent.trim().slice(0,30))));
 // edit: complete 'Comprar pan' via context menu -> must go to gas_rnd
 await p.locator('#side .card',{hasText:'Comprar pan'}).click({button:'right'});await p.click('#ctx .ctxp[data-p="1"], #ctx [data-ctx="p1"]').catch(()=>{});await p.waitForTimeout(2000);
 console.log('V2 in gas_rnd:',JSON.stringify({pri:F2.st.items.find(i=>i.id==='V2').priority,proj:F2.st.items.find(i=>i.id==='V2').project_id}),'| in gas_rm?',!!F1.st.items.find(i=>i.id==='V2'));
 console.log('errors',errs);await b.close()})();
