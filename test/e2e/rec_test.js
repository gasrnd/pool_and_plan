const {chromium}=require('playwright');const fake=require('./fakeTD');
const D=n=>{const d=new Date();d.setDate(d.getDate()+n);return d.toISOString().slice(0,10)};
const rec=(date,str)=>({date,string:str,is_recurring:true});
const F=fake({user:{email:'r@x'},projects:[{id:'A0',name:'Inbox',inbox_project:true},{id:'A1',name:'POOL'}],
 sections:[{id:'S1',project_id:'A1',name:'HOME Chores',section_order:1},{id:'SC',project_id:'A1',name:'NOTES Config',section_order:9}],
 items:[
  {id:'W',content:'Weekly (in 3 days)',project_id:'A1',section_id:'S1',priority:1,due:rec(D(3),'every week')},
  {id:'M',content:'Monthly (in 20 days)',project_id:'A1',section_id:'S1',priority:1,due:rec(D(20),'every month')},
  {id:'O',content:'Daily (overdue 2 days)',project_id:'A1',section_id:'S1',priority:1,due:rec(D(-2),'every day')},
  {id:'T',content:'Weekly at 9 (in 2 days)',project_id:'A1',section_id:'S1',priority:1,due:rec(D(2)+'T09:00:00','every week at 9')},
  {id:'E',content:'Dentist',project_id:'A1',section_id:'S1',priority:1,labels:['ev'],due:{date:''+D(4)+''}},{id:'X',content:'Trip',project_id:'A1',section_id:'S1',priority:1,labels:['evS'],due:{date:''+D(5)+''},description:''},{id:'AP',content:'Auto priority',project_id:'A1',section_id:'SC',description:'{"applied":"x"}'}]});
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROME||'/usr/bin/google-chrome'});const errs=[];
 const p=await (await b.newContext({viewport:{width:1500,height:900}})).newPage();p.on('pageerror',e=>errs.push(e.message));
 await p.route('https://fonts.**',r=>r.abort());await p.route('https://api.todoist.com/**',F.handler);
 await p.goto('file://'+require('path').resolve(__dirname,'../../index.html'));await p.waitForTimeout(300);
 await p.fill('#cname','x');await p.fill('#ctoken','t');await p.click('#cbtn');await p.waitForTimeout(2500);
 await p.click('#tab-board');await p.waitForTimeout(300);
 await p.evaluate(()=>window.ppOpen&&ppOpen('list','@days'));await p.waitForTimeout(600);
 console.log('UPCOMING lanes:');console.log((await p.$$eval('.lane',ls=>ls.map(l=>l.querySelector('.lane-h b').textContent+': '+[...l.querySelectorAll('.card .card-t')].map(c=>c.textContent).join(' | ')).filter(x=>!/: $/.test(x)))).join('\n'));
 await p.click('#tab-plan');await p.click('#span-month').catch(()=>{});await p.waitForTimeout(600);
 const chips=await p.$$eval('.chip[data-task],.chip[data-id]',cs=>cs.map(c=>(c.dataset.date||'')+' '+c.textContent.trim()));
 const cnt={};chips.forEach(c=>{const k=c.replace(/^\S+ /,'').replace(/^\d\d:\d\d /,'');cnt[k]=(cnt[k]||0)+1});console.log('MONTH chips per task:',JSON.stringify(cnt));
 console.log('errors',errs);await b.close()})();
