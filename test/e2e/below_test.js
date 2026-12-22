const {chromium}=require('playwright');const fake=require('./fakeTD');
const mk=(id,c,o)=>({id:id,content:c,project_id:'A1',section_id:'S1',priority:1,child_order:o});
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[mk('A','Alpha',1),mk('B','Bravo',2),mk('C','Charlie',3),{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const p=await (await b.newContext({viewport:{width:1500,height:950}})).newPage();const errs=[];p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 await p.click('#tab-board');await p.click('text=ADMIN').catch(()=>{});await p.selectOption('#sort-sel','manual');await p.waitForTimeout(300);
 const ord=()=>p.$$eval('.lane .card .card-t',l=>l.map(x=>x.textContent).join(' / '));
 await p.locator('.card',{hasText:'Bravo'}).click({button:'right'});await p.click('#ctx [data-ctx=below]');await p.waitForTimeout(300);
 await p.fill('#dlg input[name=title]','New one');await p.click('#dlg-save');await p.waitForTimeout(5000);
 console.log('after Add below Bravo:',await ord());
 await p.locator('.card',{hasText:'Alpha'}).click({button:'right'});await p.click('#ctx [data-ctx=above]');await p.waitForTimeout(300);await p.keyboard.press('Escape');await p.waitForTimeout(300);
 await p.click('#btn-new-task');await p.fill('#dlg input[name=title]','Plain new');await p.click('#dlg-save');await p.waitForTimeout(2500);
 console.log('cancelled Add above, then normal New task:',await ord());
 console.log('errors',errs);await b.close()})();
