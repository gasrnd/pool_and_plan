const {chromium}=require('playwright');const fake=require('./fakeTD');
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'T1',content:'Prepare report',project_id:'A1',section_id:'S1',priority:1},{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
const ups=[],notes=[];
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const errs=[];
 const p=await (await b.newContext({viewport:{width:1400,height:900},permissions:['clipboard-read','clipboard-write']})).newPage();p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());
 await p.route('https://api.todoist.com/**',r=>{if(r.request().url().includes('/uploads')){const body=r.request().postDataBuffer()||Buffer.from('');const m=body.toString('latin1').match(/filename="([^"]+)"/);ups.push(m&&m[1]);return r.fulfill({json:{file_name:m&&m[1],file_type:'image/png',file_url:'data:image/png;base64,iVBORw0KGgo=',resource_type:'image',file_size:body.length}})}const pd=r.request().postData()||'';if(pd.includes('note_add')){try{const q=new URLSearchParams(pd);const c=JSON.parse(q.get('commands')||'[]');c.filter(x=>x.type==='note_add').forEach(x=>notes.push(x.args.item_id))}catch(e){try{JSON.parse(pd).commands.filter(x=>x.type==='note_add').forEach(x=>notes.push(x.args.item_id))}catch(e2){notes.push('?')}}}return F.handler(r)});
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 await p.click('#tab-plan');await p.selectOption('#proj-sel','b:ADMIN');await p.waitForTimeout(400);
 const paste=(withText)=>p.evaluate(wt=>{const png=Uint8Array.from(atob('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=='),c=>c.charCodeAt(0));
   const dt=new DataTransfer();dt.items.add(new File([png],'image.png',{type:'image/png'}));if(wt)dt.setData('text/plain','hello');
   const t=document.activeElement||document.body;t.dispatchEvent(new ClipboardEvent('paste',{clipboardData:dt,bubbles:true,cancelable:true}))},withText);
 // existing task
 await p.locator('.card',{hasText:'Prepare report'}).click();await p.waitForTimeout(400);
 console.log('buttons:',await p.$$eval('#att-box .att-add',x=>x.map(y=>y.textContent)));
 await p.click('#f-title');await paste(false);await p.waitForTimeout(1500);
 console.log('uploaded:',ups,'| note_add on T1:',JSON.stringify(notes));
 console.log('shown:',await p.$$eval('#att-box .att-n',x=>x.map(y=>y.textContent)));
 await paste(true);await p.waitForTimeout(800);console.log('with text too (in a field) -> uploads still',ups.length);
 await p.keyboard.press('Escape');await p.waitForTimeout(300);
 // new task
 await p.click('#btn-new-task');await p.waitForTimeout(400);await p.fill('#f-title','Receipt photo');
 await p.click('#f-title');await paste(false);await p.waitForTimeout(500);
 console.log('pending shown:',await p.$$eval('#att-box .att-n',x=>x.map(y=>y.textContent)), await p.$eval('#att-box',x=>x.textContent.includes('Uploaded when you save')));
 await p.click('#dlg-save');
 await p.waitForTimeout(4000);
 const nt=F.st.items.find(i=>i.content==='Receipt photo');
 console.log('new task in todoist:',!!nt,'| uploads:',ups.length,'| notes:',JSON.stringify(notes.map(x=>x===(nt&&nt.id)?'NEW:'+x:x)));
 await p.locator('.card',{hasText:'Prepare report'}).click();await p.waitForTimeout(400);
 await p.evaluate(async()=>{const c=document.createElement('canvas');c.width=c.height=4;const bl=await new Promise(r=>c.toBlob(r,'image/png'));await navigator.clipboard.write([new ClipboardItem({'image/png':bl})])});
 await p.click('[data-act=attPaste]');await p.waitForTimeout(1500);console.log('button paste -> uploads:',ups.length,ups[ups.length-1]);
 console.log('errors',errs);await b.close()})();
