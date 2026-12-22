const {chromium}=require('playwright');const fake=require('./fakeTD');
const secs=[{id:'SC',project_id:'A1',name:'NOTES Config',section_order:99}];
for(let i=0;i<30;i++)secs.push({id:'S'+i,project_id:'A1',name:'BOARD'+(i%5)+' List'+i,section_order:i});
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],sections:secs,
 items:[{id:'T1',content:'Prepare report',project_id:'A1',section_id:'S0',priority:1},{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const p=await (await b.newContext({viewport:{width:1500,height:950}})).newPage();const errs=[];p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 await p.click('#tab-plan');await p.selectOption('#proj-sel','b:BOARD0');await p.waitForTimeout(500);
 await p.locator('.card',{hasText:'Prepare report'}).click({button:'right'});await p.click('#ctx [data-ctx=move]');await p.waitForTimeout(200);
 const bb=await p.locator('#ctx .ctx-mv').boundingBox();await p.mouse.move(bb.x+50,bb.y+100);
 for(let i=0;i<6;i++){await p.mouse.wheel(0,300);await p.waitForTimeout(100)}
 console.log('menu open after scrolling:',!!(await p.$('#ctx')),'| list scrollTop:',await p.$eval('#ctx .ctx-mv',x=>x.scrollTop));
 const last=p.locator('#ctx [data-ctx=mv]').last();console.log('last item:',await last.textContent());await last.click();await p.waitForTimeout(1500);
 console.log('moved to section:',F.st.items.find(i=>i.id==='T1').section_id);
 await p.mouse.wheel(0,200);console.log('errors',errs);await b.close()})();
