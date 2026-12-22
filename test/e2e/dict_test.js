const {chromium}=require('playwright');const fake=require('./fakeTD');
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const p=await (await b.newContext({viewport:{width:1500,height:950}})).newPage();const errs=[];p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 await p.click('#tab-plan');await p.waitForTimeout(300);
 console.log('mic button shown:',await p.isVisible('#btn-mic'),'| order:',await p.evaluate(()=>[...document.querySelector('#btn-mic').parentElement.children].map(x=>x.id||x.className).join(' > ')));
 // as if the widget on the ADMIN board heard this
 await p.evaluate(()=>ppDictated('Llamar a Ana mañana a las 10 p1','b:ADMIN'));await p.waitForTimeout(400);
 console.log('window:',await p.locator('#dlg[open] h2').innerText(),'| text:',await p.inputValue('#dv-text'),'| location:',await p.$eval('#f-loc',x=>x.selectedOptions[0].textContent));
 await p.selectOption('#f-loc',{label:'ADMIN › Tasks'});await p.click('#dlg-save');await p.waitForTimeout(4000);
 const t=F.st.items.find(i=>/Ana/.test(i.content));console.log('in Todoist:',JSON.stringify({c:t.content,due:t.due,p:'P'+(5-t.priority),sec:t.section_id,proj:t.project_id}));
 console.log('toast:',await p.locator('#toast').innerText());
 // Today widget: no date said -> today; morning task gets P2 by the time rule only when it has a time
 await p.evaluate(()=>ppDictated('Comprar pan','b:ADMIN'));await p.waitForTimeout(400);await p.click('#dlg-save');await p.waitForTimeout(4000);
 const t2=F.st.items.find(i=>i.content==='Comprar pan');console.log('Today widget:',JSON.stringify({due:t2.due,proj:t2.project_id,sec:t2.section_id}));
 console.log('errors',errs);await b.close()})();
