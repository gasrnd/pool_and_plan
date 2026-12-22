const {chromium}=require('playwright');const fake=require('./fakeTD');
const D=n=>{const d=new Date();d.setDate(d.getDate()+n);return d.toISOString().slice(0,10)};
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'T1',content:'Prepare report',project_id:'A1',section_id:'S1',priority:1,due:{date:D(0)+'T10:00:00'}},{id:'E',content:'Dentist',project_id:'A1',section_id:'S1',labels:['ev'],priority:1,due:{date:D(1)}},{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const errs=[];
 for(const [w,h,tag] of [[400,800,'phone'],[1400,900,'desk']]){
 const p=await (await b.newContext({viewport:{width:w,height:h}})).newPage();p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 const st=()=>p.evaluate(()=>{const v=e=>{const x=document.querySelector(e);if(!x)return 'none';const r=x.getBoundingClientRect();return r.width>0&&r.height>0?Math.round(r.height)+'px':'hidden'};return 'view='+document.body.dataset.view+' side='+v('#side')+' cal='+v('#cal')+' plus='+v('#btn-new-task')+' tabCal='+v('#tab-cal')});
 console.log(tag,'start:',await st());
 if(tag==='phone'){await p.click('#tab-cal');await p.waitForTimeout(400);console.log(tag,'Calendar tab:',await st());await p.screenshot({path:'calv.png'});
  await p.click('#tab-board');await p.waitForTimeout(300);console.log(tag,'Board tab:',await st());
  await p.evaluate(d=>ppOpen('day',d,'cal',''),D(1));await p.waitForTimeout(500);console.log(tag,'from cal widget (day):',await st());
  await p.evaluate(()=>ppOpen('list','@today','list','@today'));await p.waitForTimeout(400);console.log(tag,'from list widget:',await st());
  await p.click('#tab-plan');await p.waitForTimeout(300);console.log(tag,'Plan tab:',await st());}
 else{await p.evaluate(d=>ppOpen('day',d,'cal',''),D(1));await p.waitForTimeout(500);console.log(tag,'from cal widget:',await st());}
 }
 console.log('errors',errs);await b.close()})();
