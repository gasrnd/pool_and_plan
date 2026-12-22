const {chromium}=require('playwright');const fake=require('./fakeTD');
const D=n=>{const d=new Date();d.setDate(d.getDate()+n);return d.toISOString().slice(0,10)};
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'T1',content:'Prepare report',project_id:'A1',section_id:'S1',priority:1,description:'↔ 2h',due:{date:D(1)+'T10:00:00'}},
  {id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const p=await (await b.newContext({viewport:{width:1500,height:950}})).newPage();const errs=[];p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 await p.click('#tab-plan');await p.selectOption('#proj-sel','b:ADMIN');await p.click('#span-3');await p.waitForTimeout(500);
 const blk=p.locator('.blk',{hasText:'Prepare report'}).first();
 console.log('before:',await blk.locator('.blk-h').textContent());
 const r=await blk.locator('.rs-t').boundingBox();
 await p.mouse.move(r.x+r.width/2,r.y+2);await p.mouse.down();
 for(let i=1;i<=10;i++)await p.mouse.move(r.x+r.width/2,r.y+2-i*9);
 await p.mouse.up();await p.waitForTimeout(2000);
 const b2=p.locator('.blk',{hasText:'Prepare report'}).first();
 console.log('after top drag up:',await b2.locator('.blk-h').textContent(),'| todoist:',JSON.stringify(F.st.items.find(i=>i.id==='T1').due),F.st.items.find(i=>i.id==='T1').description);
 await b2.screenshot({path:'rs.png'});
 // bottom still works
 const r2=await b2.locator('.rs:not(.rs-t)').boundingBox();
 await p.mouse.move(r2.x+r2.width/2,r2.y+3);await p.mouse.down();for(let i=1;i<=8;i++)await p.mouse.move(r2.x+r2.width/2,r2.y+3-i*5);await p.mouse.up();await p.waitForTimeout(1500);
 console.log('after bottom drag:',await p.locator('.blk',{hasText:'Prepare report'}).first().locator('.blk-h').textContent());
 console.log('errors',errs);await b.close()})();
