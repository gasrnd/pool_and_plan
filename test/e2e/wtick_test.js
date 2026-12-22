// The list widget's ring: the app opens invisibly with ?snapshot=1&complete=ID, completes the task and hands over a new picture.
const {chromium}=require('playwright');const fake=require('./fakeTD');
const D=n=>{const d=new Date();d.setDate(d.getDate()+n);return d.toISOString().slice(0,10)};
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'T1',content:'Call the bank',project_id:'A1',section_id:'S1',due:{date:D(0)}},{id:'T2',content:'Water plants',project_id:'A1',section_id:'S1',due:{date:D(0)}},
  {id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const errs=[];
 const ctx=await b.newContext({viewport:{width:400,height:800}});const p=await ctx.newPage();p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 const url='file://'+require('path').resolve(__dirname,'../../index.html');
 await p.goto(url);await p.waitForTimeout(300);await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 const h=await ctx.newPage();h.on('pageerror',e=>errs.push(e.message));await h.route('https://api.todoist.com/**',F.handler);
 await h.addInitScript(()=>{window.__snap=null;window.__done=0;window.PPAndroid={setSnapshot(j){window.__snap=j},snapshotDone(){window.__done++},dictate(){},showKeyboard(){}}});
 await h.goto(url+'?snapshot=1&complete=T1');
 for(let i=0;i<40&&!(await h.evaluate(()=>window.__done));i++)await h.waitForTimeout(500);
 console.log('done called:',await h.evaluate(()=>window.__done));
 console.log('closed in Todoist:',F.sent.filter(x=>x.type==='item_close').map(x=>x.args.id));
 const snap=JSON.parse(await h.evaluate(()=>window.__snap)||'{}'),today=(snap.lists||[]).find(l=>l.key==='@today');
 console.log('today in picture:',today&&today.groups.flatMap(g=>g.items.map(x=>x.t)),'count',today&&today.count);
 console.log('errors',errs);await b.close()})();
