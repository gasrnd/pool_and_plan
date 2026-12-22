const {chromium}=require('playwright');const fake=require('./fakeTD');
const D=n=>{const d=new Date();d.setDate(d.getDate()+n);return d.toISOString().slice(0,10)};
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'T1',content:'Prepare report',project_id:'A1',section_id:'S1',priority:1,labels:['work'],description:'Use last month',due:{date:D(1)+'T10:00:00'}},
  {id:'C1',content:'Collect numbers',project_id:'A1',section_id:'S1',parent_id:'T1',priority:1},
  {id:'T2',content:'Water plants',project_id:'A1',section_id:'S1',priority:1},
  {id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const p=await (await b.newContext({viewport:{width:1500,height:950}})).newPage();const errs=[];p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 await p.click('#tab-plan');await p.selectOption('#proj-sel','b:ADMIN');await p.click('#span-3');await p.waitForTimeout(500);
 await p.locator('.card',{hasText:'Prepare report'}).click({button:'right'});await p.waitForTimeout(200);
 console.log('menu:',await p.$$eval('#ctx [data-ctx]',l=>l.map(x=>x.textContent.trim()||x.title).join(' | ')));
 await p.locator('#ctx').screenshot({path:'ctx.png'});
 await p.click('#ctx [data-ctx=dup]');await p.waitForTimeout(2500);
 const copies=F.st.items.filter(i=>i.content==='Prepare report');const cp=copies.find(i=>i.id!=='T1');
 console.log('duplicate:',copies.length,'copies |',cp&&JSON.stringify({due:cp.due,labels:cp.labels,desc:cp.description,sec:cp.section_id}),'| sub copied:',F.st.items.filter(i=>i.content==='Collect numbers').map(i=>i.parent_id).join(','));
 // right-click on a calendar block: priority P1, then Tomorrow
 await p.locator('.blk',{hasText:'Prepare report'}).first().click({button:'right'});await p.waitForTimeout(200);await p.click('#ctx [data-ctx=p1]');await p.waitForTimeout(1500);
 console.log('block -> P1:','P'+(5-F.st.items.find(i=>i.id==='T1').priority));
 await p.locator('.card',{hasText:'Water plants'}).click({button:'right'});await p.click('#ctx [data-ctx=d-today]');await p.waitForTimeout(1500);
 console.log('Water plants -> today:',JSON.stringify(F.st.items.find(i=>i.id==='T2').due));
 await p.locator('.card',{hasText:'Water plants'}).first().click({button:'right'});await p.click('#ctx [data-ctx=d-none]');await p.waitForTimeout(1500);
 console.log('-> no date:',JSON.stringify(F.st.items.find(i=>i.id==='T2').due));
 // delete needs two clicks
 await p.locator('.card',{hasText:'Water plants'}).first().click({button:'right'});await p.click('#ctx [data-ctx=del]');await p.waitForTimeout(200);
 console.log('after one click:',await p.$eval('#ctx [data-ctx=del]',x=>x.textContent),'| still there:',F.st.items.some(i=>i.id==='T2'));
 await p.click('#ctx [data-ctx=del]');await p.waitForTimeout(1500);console.log('after second click, still there:',F.st.items.some(i=>i.id==='T2'));
 // Escape closes
 await p.locator('.card',{hasText:'Prepare report'}).first().click({button:'right'});await p.keyboard.press('Escape');console.log('Escape closes:',!(await p.$('#ctx')));
 // Move to…
 await p.locator('.card',{hasText:'Prepare report'}).first().click({button:'right'});await p.click('#ctx [data-ctx=move]');await p.waitForTimeout(200);
 await p.locator('#ctx').screenshot({path:'ctx_move.png'});
 await p.fill('#ctx .ctx-q','inbox');console.log('filtered:',await p.$$eval('#ctx [data-ctx=mv]:not([hidden])',l=>l.map(x=>x.textContent).join(',')));
 await p.click('#ctx [data-ctx=mv]:not([hidden])');await p.waitForTimeout(1500);console.log('moved ->',F.st.items.find(i=>i.id==='T1').project_id);
 // Add task below
 await p.selectOption('#proj-sel','b:ADMIN');await p.waitForTimeout(300);
 const ord=()=>p.$$eval('.lane .card .card-t',l=>l.map(x=>x.textContent).join(' / '));
 console.log('ADMIN before:',await ord());
 await p.locator('.card',{hasText:'Prepare report'}).first().click({button:'right'}).catch(()=>{});
 console.log('errors',errs);await b.close()})();
