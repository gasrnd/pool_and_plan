const {chromium}=require('playwright');const fake=require('./fakeTD');
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'S2',project_id:'A1',name:'ADMIN Waiting',section_order:2},{id:'S3',project_id:'A1',name:'HOME Chores',section_order:3},
  {id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'T1',content:'Call the bank',project_id:'A1',section_id:'S1',priority:1},{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const p=await (await b.newContext({viewport:{width:1500,height:950}})).newPage();const errs=[];p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(3000);
 await p.click('#tab-board');await p.click('text=ADMIN').catch(()=>{});await p.waitForTimeout(300);
 await p.locator('.card',{hasText:'Call the bank'}).click();await p.waitForTimeout(300);
 console.log('menu:',await p.$$eval('#f-loc optgroup, #f-loc > option',l=>l.map(x=>x.tagName==='OPTGROUP'?'['+x.label+': '+[...x.children].map(o=>o.textContent).join(', ')+']':x.textContent).join(' ')));
 console.log('selected:',await p.$eval('#f-loc',x=>x.selectedOptions[0].textContent));
 await p.locator('#dlg').screenshot({path:'loc.png'});
 await p.selectOption('#f-loc',{label:'HOME › Chores'});await p.click('#dlg-save');await p.waitForTimeout(2500);
 const t=F.st.items.find(i=>i.id==='T1');console.log('moved ->',t.section_id,t.project_id);
 // new task into a board without list, then Inbox
 await p.click('#btn-new-task');await p.waitForTimeout(300);await p.fill('#dlg input[name=title]','Fresh task');await p.selectOption('#f-loc',{label:'ADMIN › Waiting'});await p.click('#dlg-save');await p.waitForTimeout(2500);
 const n=F.st.items.find(i=>i.content==='Fresh task');console.log('new ->',n&&n.section_id,n&&n.project_id);
 console.log('errors',errs);await b.close()})();
