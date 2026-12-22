// The + window: quick text in the name fills the fields; "Save & add another" / Shift+Enter keeps the window coming.
const {chromium}=require('playwright');const fake=require('./fakeTD');
const D=n=>{const d=new Date();d.setDate(d.getDate()+n);return d.toISOString().slice(0,10)};
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'S2',project_id:'A1',name:'HEALTH Sport',section_order:2},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const errs=[];
 const p=await (await b.newContext({viewport:{width:1500,height:900}})).newPage();p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 await p.click('#tab-board');await p.waitForTimeout(300);
 const add=async(text,how)=>{await p.click('#btn-new-task');await p.waitForTimeout(250);await p.keyboard.type(text);
  if(how==='another')await p.click('#dlg-another');else if(how==='shift')await p.keyboard.press('Shift+Enter');else await p.keyboard.press('Enter');await p.waitForTimeout(400)};
 await add('Swim tomorrow 8:00 1h30 p1');
 await add('Plain task');
 await add('Pay bills friday @admin');
 await add('Stretch 30m /Sport');
 await p.waitForTimeout(2500);
 const it=n=>F.state?F.state.items.find(i=>i.content===n):null;
 
 const find=async n=>p.evaluate(n=>{const r=[...document.querySelectorAll('[data-task]')].find(x=>x.textContent.includes(n));return r?r.textContent.replace(/\s+/g,' ').slice(0,90):null},n);
 const cmds=(F.sent||[]).filter(x=>x.type==='item_add'||(x.type==='item_update'&&x.args.description)).map(x=>({c:x.args.content,due:x.args.due&&(x.args.due.date||x.args.due.string),pr:x.args.priority,lab:x.args.labels,sec:x.args.section_id,dur:x.args.duration,desc:x.args.description}));
 console.log(JSON.stringify(cmds,null,0));
 // Save & add another
 await p.click('#btn-new-task');await p.waitForTimeout(250);await p.keyboard.type('One');await p.click('#dlg-another');await p.waitForTimeout(400);
 console.log('after another: dialog open',await p.$eval('#dlg',d=>d.open),'focus',await p.evaluate(()=>document.activeElement.id),'title empty',await p.$eval('#f-title',e=>e.value===''));
 await p.keyboard.type('Two');await p.keyboard.press('Shift+Enter');await p.waitForTimeout(400);
 console.log('after shift+enter: open',await p.$eval('#dlg',d=>d.open));
 await p.keyboard.type('Three');await p.keyboard.press('Enter');await p.waitForTimeout(400);
 console.log('after enter: open',await p.$eval('#dlg',d=>d.open));
 await p.waitForTimeout(2000);
 console.log('added',(F.sent||[]).filter(x=>x.type==='item_add').map(x=>x.args.content).join(', '));
 console.log('errors',errs);await b.close()})();
