const {chromium}=require('playwright');const fake=require('./fakeTD');
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],sections:[{id:'S1',project_id:'A1',name:'ADMIN Tasks',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],items:[{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const errs=[];
 for(const [w,h,tag] of [[1400,900,'desk'],[400,800,'phone']]){
 const p=await (await b.newContext({viewport:{width:w,height:h}})).newPage();p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 console.log(tag,'tabs:',await p.$$eval('header.top>.tabs .tab',t=>t.filter(x=>x.offsetWidth).map(x=>x.textContent).join(',')));
 await p.click('#app-menu-btn');await p.waitForTimeout(200);console.log(tag,'menu:',await p.$$eval('#app-menu .pop>button',t=>t.map(x=>x.textContent).join(',')));
 await p.click('#m-routine');await p.waitForTimeout(400);
 console.log(tag,'after Routine:',await p.evaluate(()=>document.body.dataset.view+' menuOpen='+document.querySelector('#app-menu').open+' zones='+(document.querySelector('#zones').offsetHeight>0)));
 await p.click('#tab-board');await p.waitForTimeout(300);console.log(tag,'back to Board:',await p.evaluate(()=>document.body.dataset.view));
 if(tag==='phone'){await p.click('#tab-cal');await p.screenshot({path:'rt_phone.png',clip:{x:0,y:0,width:400,height:60}})}
 }
 console.log('errors',errs);await b.close()})();
