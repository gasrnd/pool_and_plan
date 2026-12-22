const {chromium}=require('playwright');const fake=require('./fakeTD');
const D=n=>{const d=new Date();d.setDate(d.getDate()+n);return d.toISOString().slice(0,10)};
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[{id:'T1',content:'Prepare report',project_id:'A1',section_id:'S1',priority:1,due:{date:D(1)+'T10:00:00'}},{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const errs=[];
 for(const [w,h,tag] of [[1500,900,'desk'],[400,800,'phone']]){
 const p=await (await b.newContext({viewport:{width:w,height:h}})).newPage();p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 for(const v of ['plan','board','zones']){await p.click('#tab-'+v);await p.waitForTimeout(400);
  const bx=await p.$eval('#btn-new-task',x=>{const r=x.getBoundingClientRect();return {vis:r.width>0&&r.height>0&&getComputedStyle(x).visibility!=='hidden',x:Math.round(r.x),y:Math.round(r.y),w:Math.round(r.width),prev:x.previousElementSibling&&(x.previousElementSibling.id||x.previousElementSibling.className)}});
  console.log(tag,v,JSON.stringify(bx));await p.screenshot({path:'plus_'+tag+'_'+v+'.png',clip:{x:0,y:0,width:w,height:140}});
  await p.click('#btn-new-task');await p.waitForTimeout(300);console.log('  dialog open:',await p.$eval('dialog[open]',d=>!!d).catch(()=>false));await p.keyboard.press('Escape');await p.waitForTimeout(200)}
 }
 console.log('errors',errs);await b.close()})();
