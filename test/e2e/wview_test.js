const {chromium}=require('playwright');const fake=require('./fakeTD');
const D=n=>{const d=new Date();d.setDate(d.getDate()+n);return d.toISOString().slice(0,10)};
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'T1',content:'Prepare report',project_id:'A1',section_id:'S1',priority:1,due:{date:D(0)+'T10:00:00'}},{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const errs=[];
 const p=await (await b.newContext({viewport:{width:400,height:800}})).newPage();p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 const state=()=>p.evaluate(()=>document.body.dataset.view+' / '+document.querySelector('#proj-sel').value+' / dialog:'+(document.querySelector('dialog[open] h2,dialog[open] .dlg-title')||{}).textContent);
 const tid=await p.$eval('.card[data-task]',x=>x.dataset.task);
 await p.click('#tab-zones');
 await p.evaluate(()=>ppOpen('list','@today','list','@today'));await p.waitForTimeout(400);console.log('list widget header (Today):',await state());
 await p.click('#tab-zones');
 await p.evaluate(t=>ppOpen('task',t,'list','b:ADMIN'),tid);await p.waitForTimeout(400);console.log('list widget row (ADMIN):',await state());await p.keyboard.press('Escape');
 await p.evaluate(t=>ppOpen('task',t,'cal',''),tid);await p.waitForTimeout(400);console.log('calendar widget block:',await state());await p.keyboard.press('Escape');
 await p.click('#tab-board');
 await p.evaluate(d=>ppOpen('day',d,'cal',''),new Date().toISOString().slice(0,10));await p.waitForTimeout(400);console.log('calendar widget day:',await state());
 await p.evaluate(()=>ppView('list','@days'));await p.waitForTimeout(400);console.log('list widget mic (Upcoming):',await state());
 await p.screenshot({path:'wview.png'});
 console.log('errors',errs);await b.close()})();
