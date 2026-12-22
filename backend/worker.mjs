import {evaluateRelevance, enhanceWithAI, computeCoupleFairness} from './intelligence.mjs'

// All amounts are whole VND. Basis points and proportional amounts round down.
const sum = xs => xs.reduce((a,b) => a+b,0)
const pos = n => Math.max(n,0)
const portion = (n,a,b) => Number(BigInt(n)*BigInt(a)/BigInt(b))
const ratio = (n,d) => d ? Math.round(n/d*10000) : null
const dateVN = () => new Date(Date.now()+7*3600000).toISOString().slice(0,10)
const days = (a,b) => Math.round((Date.parse(b)-Date.parse(a))/86400000)
function check(ok,status=400,code='invalid_input') {
  if(!ok) throw Object.assign(new Error(code),{status})
}
function amount(n,min=0) {
  check(Number.isSafeInteger(n) && n>=min && n<=1000000000000)
  return n
}
function label(x,max=60) {
  check(typeof x==='string' && x.trim() && x.length<=max)
  return x.trim()
}
function date(x) {
  check(typeof x==='string' && /^20\d\d-\d\d-\d\d$/.test(x) &&
    Number.isFinite(Date.parse(x)) && new Date(x).toISOString().slice(0,10)===x)
  return x
}
function payday(x,after) {
  const d=new Date(x), day=d.getUTCDate()
  for(let offset=1;offset<=1200;offset++){
    const end=new Date(Date.UTC(d.getUTCFullYear(),d.getUTCMonth()+offset+1,0))
    end.setUTCDate(Math.min(day,end.getUTCDate()))
    const next=end.toISOString().slice(0,10)
    if(next>after) return next
  }
  check(false)
}
const later = (a,b)=>a>b?a:b
const types=['bill','essential','debt','reserve','goal','investment','budget']
// Build an editable proposal. Carry previous envelopes, advance due dates and
// use observed discretionary spending to size the shared everyday envelope.
function suggest(s) {
  const {A,B}=s.pending
  if(!A || !B) return null
  const total=A.value+B.value,start=later(A.date,B.date)
  const previous=active(s)
  const items=(previous?.plan.items??[]).filter(i=>i.repeat!==false).map(i=>{
    const {funded,...item}=i
    if(i.type==='debt' && i.outstanding!=null){
      const paid=sum([...s.entries.values()].filter(t=>t.kind==='expense' && t.category===i.name &&
        t.date>=previous.start && t.date<start).map(t=>t.principal??0))
      item.outstanding=pos(i.outstanding-paid)
      if(!item.outstanding) return null
      item.value=Math.min(item.value,item.outstanding)
      item.extra=Math.min(item.extra,item.outstanding-item.value)
    }
    if(item.due && item.due<start) item.due=payday(item.due,new Date(Date.parse(start)-86400000).toISOString().slice(0,10))
    if(['goal','reserve','investment'].includes(item.type)) item.saved=Math.min(1e12,item.saved+funded)
    return item
  }).filter(Boolean)
  const needs=sum(items.filter(i=>['bill','essential','debt'].includes(i.type)).map(i=>i.value+i.extra))
  const available=pos(total-needs)
  const spent=previous?sum([...s.entries.values()].filter(t=>t.kind==='expense' &&
    t.date>=previous.start && t.date<start && !items.some(i=>i.name===t.category && ['bill','essential','debt'].includes(i.type))).map(t=>t.value)):0
  if(!items.some(i=>i.type==='budget') && items.length<99 && !items.some(i=>i.name==='Sinh hoạt chung'))
    items.push({name:'Sinh hoạt chung',type:'budget',value:Math.min(1e12,Math.floor(available/2),spent||Math.floor(available/3))})
  const unassigned=pos(available-sum(items.filter(i=>['budget','goal','investment'].includes(i.type)).map(i=>i.value)))
  let reserve=items.find(i=>i.type==='reserve')
  if(!reserve && items.length<100 && !items.some(i=>i.name==='Dự phòng')){
    reserve={name:'Dự phòng',type:'reserve',saved:0,value:0,target:0}
    items.push(reserve)
  }
  if(reserve){
    reserve.target=reserve.target||Math.min(1e12,Math.max(needs*3,total))
    reserve.value=Math.min(pos(reserve.target-reserve.saved),Math.floor(unassigned/(reserve.saved<needs?2:3)))
  }
  return plan({items},s.pending)
}
function plan(input,salaries) {
  const A=salaries.A.value,B=salaries.B.value,total=A+B
  check(Array.isArray(input.items) && input.items.length<=100)
  const seen=new Set()
  const items=input.items.map(x=>{
    const name=label(x.name)
    check(types.includes(x.type) && !seen.has(name))
    seen.add(name)
    const target=amount(x.target??0), saved=amount(x.saved??0)
    const minimum=amount(x.value)
    const extra=amount(x.extra??0)
    check(!extra || x.type==='debt')
    const outstanding=x.outstanding==null?null:amount(x.outstanding)
    check(outstanding==null || x.type==='debt')
    return {name,outstanding,repeat:x.repeat!==false,type:x.type,value:minimum,extra,target,saved,
      aprBps:amount(x.aprBps??0),due:x.due?date(x.due):null}
  })
  let left=total, gap=0
  // Protect minimum payments first, then extra principal in APR order.
  function take(n) {
    const v=Math.min(left,n)
    left-=v
    return v
  }
  const ordered=items.sort((x,y)=>types.indexOf(x.type)-types.indexOf(y.type)||y.aprBps-x.aprBps)
  for(const x of ordered.filter(x=>['bill','essential','debt'].includes(x.type))){
    x.funded=take(x.value)
    gap+=x.value-x.funded
  }
  for(const x of ordered.filter(x=>x.type==='debt')) x.funded+=take(x.extra)
  for(const x of ordered.filter(x=>x.funded===undefined)){
    const desired=x.target?Math.min(x.value,pos(x.target-x.saved)):x.value
    x.funded=take(desired)
  }
  if(input.mode==='pool' && left){
    check(!seen.has('Chung còn lại'))
    items.push({name:'Chung còn lại',value:left,funded:left,type:'budget',repeat:false,saved:0,target:0})
    left=0
  }
  const shared=total-left
  const mode=input.mode??'income'
  let a
  if(mode==='same') a=A-Math.floor(left/2)
  else if(mode==='adaptive'){
    const netA=pos(A-amount(input.obligationA??0)),netB=pos(B-amount(input.obligationB??0))
    a=netA+netB?portion(shared,netA,netA+netB):Math.floor(shared/2)
    a=Math.min(A,Math.max(shared-B,a))
  }
  else if(mode==='income'||mode==='pool') a=total?portion(shared,A,total):0
  else if(mode==='equal') a=Math.floor(shared/2)
  else if(mode==='fixed') a=amount(input.a)
  else if(mode==='custom'){
    check(amount(input.bps)<=10000)
    a=portion(shared,input.bps,10000)
  } else check(false)
  if(mode==='equal') a=Math.min(A,Math.max(shared-B,a))
  check(a<=A && a<=shared && shared-a<=B,422,'unaffordable_split')
  return {items,mode,shared,gap,total,contribution:{A:a,B:shared-a},
    personal:{A:A-a,B:B-shared+a}, approvals:[]}
}
function state() {
  return {cycles:[],pending:{},draft:null,records:new Map(),recordTrash:new Map(),trash:new Map(),entries:new Map(),refs:new Set()}
}
const active=s=>s.cycles.at(-1)
function apply(s,e) {
  switch(e.op){
    case 'salary': s.pending[e.by]=e.salary; s.draft=null; break
    case 'plan': s.draft=e.plan; break
    case 'approve':
      s.draft.approvals.push(e.by)
      if(s.draft.approvals.length===2){
        const {A,B}=s.pending
        const start=later(A.date,B.date)
        if(active(s)) active(s).end=start
        s.cycles.push({id:e.id,start,next:later(payday(A.date,start),payday(B.date,start)),
          salaries:s.pending,plan:s.draft})
        s.pending={}
        s.draft=null
      }
      break
    case 'record': s.records.set(e.id,e.record); s.recordTrash.delete(e.id); break
    case 'remove': {
      const removed=s.records.get(e.id)
      if(removed) s.recordTrash.set(e.id,{...removed,deleted_at:e.stamp??Date.now()})
      s.records.delete(e.id)
      break
    }
    case 'restore_record': {
      const restored=s.recordTrash.get(e.id)
      if(restored){
        const {deleted_at,...clean}=restored
        s.records.set(e.id,clean)
        s.recordTrash.delete(e.id)
      }
      break
    }
    case 'restore': s.entries.set(e.id,s.trash.get(e.id)); s.trash.delete(e.id); break
    case 'delete': s.trash.set(e.id,s.entries.get(e.id)); s.entries.delete(e.id); break
    case 'put':
      s.entries.set(e.id,e.entry)
      if(e.entry.ref) s.refs.add(e.entry.ref)
  }
}
export function reconcile(entries,row) {
  return entries.filter(t=>t.kind===row.kind && t.value===row.value &&
    Math.abs(days(t.date,row.date))<=1 && t.account===row.account).map(t=>t.id)
}
function command(s,x,by,id,personal,today) {
  const op=x.op, current=active(s)
  if(!personal && op==='salary'){
    const d=date(x.date)
    check(d<=today && (!current||d>current.start))
    return {op,by,salary:{date:d,value:amount(x.value)}}
  }
  if(!personal && op==='plan'){
    check(s.pending.A && s.pending.B,409,'waiting_income')
    return {op,by,plan:x.items===undefined?suggest(s):plan(x,s.pending)}
  }
  if(!personal && op==='approve'){
    check(s.draft && !s.draft.approvals.includes(by),409,'approval_conflict')
    check(!s.draft.gap || x.acceptGap===true,422,'mandatory_shortfall')
    return {op,by,id}
  }
  if(op==='record'||op==='remove'){
    const old=s.records.get(x.id)
    check(!x.id || old && (old.by===by || old.kind==='shopping' || old.kind==='life' && op==='record' && old.assignee!== 'private' && (old.assignee==='both'||old.assignee===by)),403,'forbidden')
    if(op==='remove'){check(old);return {op,by,id:x.id}}
    check(['asset','debt','goal','favorite','shopping','wallet','advance','bill','life'].includes(x.kind))
    check(!old || old.kind===x.kind)
    const record={id:old?.id??id,by:old?.by??by,kind:x.kind,name:label(x.name),value:amount(x.value),
      saved:amount(x.saved??0),due:x.due?date(x.due):null,done:x.done===true}
    if(x.kind==='life'){
      check(['time','household','health','career','relationship','shopping','goals','vault','lifestyle','automation','knowledge'].includes(x.domain))
      check(['both','A','B','private'].includes(x.assignee))
      check(personal?x.assignee==='private':x.assignee!=='private')
      const note=x.note??''
      check(typeof note==='string' && note.length<=4000)
      const time=x.time??''
      check(typeof time==='string' && (time===''||/^([01]\d|2[0-3]):[0-5]\d$/.test(time)))
      const repeat=x.repeat??'none'
      check(['none','daily','weekly','monthly'].includes(repeat))
      const rule=x.rule??'due'
      check(['due','daily-budget','weekly-review'].includes(rule))
      const attachment=x.attachment??''
      check(typeof attachment==='string' && (attachment===''||/^[a-f0-9-]{36}$/.test(attachment)))
      Object.assign(record,{domain:x.domain,assignee:x.assignee,note,time,repeat,remind:x.remind===true,rule,attachment})
      if(old && old.by!==by){
        for(const field of ['name','domain','assignee','note','time','repeat','remind','rule','attachment','value','saved','due'])check(record[field]===old[field],403,'owner_only_edit')
      }
      if(record.done&&record.repeat!=='none'&&record.due){
        const d=new Date(record.due+'T00:00:00Z')
        if(record.repeat==='monthly')record.due=payday(record.due,record.due)
        else {d.setUTCDate(d.getUTCDate()+(record.repeat==='daily'?1:7));record.due=d.toISOString().slice(0,10)}
        record.done=false
      }
    }
    return {op,by,id:record.id,record}
  }
  if(op==='restore'){
    check(s.trash.get(x.id)?.by===by,403,'forbidden')
    return {op,by,id:x.id}
  }
  if(op==='restore_record'){
    check(s.recordTrash.get(x.id)?.by===by,403,'forbidden')
    return {op,by,id:x.id}
  }
  const old=x.id?s.entries.get(x.id):null
  if(x.id) check(old && old.by===by,403,'forbidden')
  if(op==='delete'){
    check(old)
    return {op,by,id:x.id}
  }
  check(op==='put' || op==='match')
  const kind=x.kind,d=date(x.date)
  check(['income','expense','transfer'].includes(kind) && d<=today)
  const account=label(x.account??'Tiền mặt')
  const to=kind==='transfer'?label(x.to):null
  check(account!==to)
  const source=x.source??old?.source??'MANUAL'
  check(['MANUAL','BANK','MOMO','IMPORT'].includes(source))
  const ref=source==='MANUAL'?null:source+':'+label(x.externalId,120)
  const entry={id:old?.id??id,by,date:d,kind,value:amount(x.value,1),account,to,
    category:label(x.category),note:x.note?label(x.note,240):'',source,ref}
  if(x.principal!=null){
    entry.principal=amount(x.principal)
    check(kind==='expense' && entry.principal<=entry.value)
  }
  if(op==='match') return {duplicate:s.refs.has(ref),matches:reconcile([...s.entries.values()],entry)}
  if(old?.ref) check(ref===old.ref)
  if(ref && old?.ref!==ref) {
    check(!s.refs.has(ref),409,'duplicate_import')
    check(x.confirm===true && (!old || reconcile([old],entry).length),422,'confirm_import')
    check(old || x.distinct===true || !reconcile([...s.entries.values()],entry).length,409,'possible_match')
  }
  return {op,by,id:entry.id,entry}
}

export function report(c,all,today,carry,history) {
  const tx=all.filter(t=>t.date>=c.start && (!c.end || t.date<c.end))
  const total=kind=>sum(tx.filter(t=>t.kind===kind).map(t=>t.value))
  const elapsed=c.end?days(c.start,c.end):days(c.start,today)+1
  const remaining=c.end?0:pos(days(today,c.next))
  const income=c.plan.total+total('income'), spent=total('expense')
  const balance=carry+c.plan.shared+total('income')-spent
  const categories=new Map()
  for(const t of tx){
    let group=categories.get(t.category)
    if(!group){
      group={used:0,principal:0,paid:0}
      categories.set(t.category,group)
    }
    if(t.kind==='expense'){
      group.used+=t.value
      if(t.date===today) group.paid+=t.value
    }
    group.principal+=t.principal??0
  }
  const items=c.plan.items.map(x=>{
    const {used=0,principal=0}=categories.get(x.name)??{}
    const saving=['reserve','goal','investment'].includes(x.type)
    const held=saving?x.funded:x.type==='budget'?0:pos(Math.max(x.value,x.funded)-used)

    return {...x,used,held,variance:used-x.funded,
      remainingDebt:x.outstanding==null?null:pos(x.outstanding-principal),
      progressBps:x.target?ratio(x.saved,x.target):null}
  })
  const select=(types,key)=>sum(items.filter(x=>types.includes(x.type)).map(x=>x[key]))
  const saved=select(['reserve','goal','investment'],'funded')
  const fixed=select(['bill'],'value'), debt=select(['debt'],'value')
  const needs=fixed+debt+select(['essential'],'value')
  const reserve=select(['reserve'],'saved')
  const free=balance-sum(items.map(i=>i.held))
  const flexible=spent-sum(items.filter(x=>['bill','essential','debt'].includes(x.type))
    .map(x=>Math.min(x.used,Math.max(x.value,x.funded))))
  // Only today's flexible spend eats into today's allowance. Paying a reserved
  // bill reduces cash and the unpaid obligation together.
  const todaySpent=sum(tx.filter(t=>t.kind==='expense' && t.date===today).map(t=>t.value))
  const coveredToday=sum(items.filter(i=>['bill','essential','debt'].includes(i.type)).map(i=>{
    const paid=categories.get(i.name)?.paid??0
    return Math.min(paid,pos(Math.max(i.value,i.funded)-(i.used-paid)))
  }))
  const usedToday=pos(todaySpent-coveredToday)
  const burn=Math.ceil(flexible/elapsed)
  const projected=free-burn*pos(remaining-1)
  const runway=needs?Math.floor(reserve*10/needs)/10:null
  const alerts=[]
  function alert(level,code,message,impact=0) { alerts.push({level,code,message,impact}) }
  if(free<0) alert('CRITICAL','gap','Thiếu tiền cho kế hoạch. Kiểm tra hóa đơn và giảm khoản tùy chọn.',-free)
  if(projected<0 && free>=0) alert('WARNING','pace','Nếu giữ tốc độ chi này, cuối kỳ sẽ thiếu tiền.',-projected)
  if(!c.end && !remaining) alert('WARNING','late','Đã tới ngày dự kiến. Xác nhận lương trước khi chia kỳ mới.')
  if(runway!==null && runway<1) alert('NOTICE','reserve','Dự phòng chưa đủ một kỳ thiết yếu. Xem lại khoản tích lũy.',needs-reserve)
  const expensive=items.find(i=>i.type==='debt' && i.aprBps>=1800)
  if(expensive && free>0) alert('NOTICE','interest','Xem xét trả thêm khoản lãi cao sau khi kiểm tra phí trả trước và dự phòng.')
  for(const i of items){
    if(i.due && i.due<=today && i.held && ['bill','debt'].includes(i.type))
      alert('WARNING','due','Kiểm tra khoản đến hạn · '+i.name,i.held)
    if(i.type==='budget'){
      const over=Math.ceil(i.used*(elapsed+pos(remaining-1))/elapsed)-i.funded
      if(over>0) alert('WARNING','budget','Dự kiến vượt ngân sách · '+i.name,over)
    }
    if(i.target && i.saved>=i.target) alert('INFO','goal','Đã đạt mục tiêu · '+i.name)
  }
  const previous=history.at(-1)
  for(const i of items.filter(i=>i.type==='budget')){
    const last=previous?.items.find(p=>p.name===i.name && p.type===i.type)
    if(last?.used && elapsed>=3 && i.used/elapsed>1.25*last.used/previous.elapsed){
      alert('NOTICE','category_trend','Chi mỗi ngày tăng so với kỳ trước · '+i.name,
        Math.round(i.used/elapsed-last.used/previous.elapsed))
    }
  }
  if(previous && previous.flexibleBurnPerDay>0 && burn>previous.flexibleBurnPerDay*1.25)
    alert('NOTICE','trend','Mức chi linh hoạt mỗi ngày tăng so với kỳ trước.',burn-previous.flexibleBurnPerDay)
  const incomes=[...history.slice(-5).map(x=>x.income),income]
  const stability=incomes.length<2?null:ratio(Math.min(...incomes),Math.max(...incomes))
  const dimensions={
    liquidity:free>=0,pace:projected>=0,runway:runway===null?null:runway>=1,
    savings:income?saved>0 && free>=0:null,debt:income?debt*3<=income:null,
    fixed:income?fixed*2<=income:null,stable:stability===null?null:stability>=8000,
    goals:items.some(i=>i.type==='goal')?items.filter(i=>i.type==='goal').every(i=>i.funded>=i.value||i.saved+i.funded>=i.target && i.target>0):null
  }
  const measured=Object.values(dimensions).filter(v=>v!==null)
  return {cycleId:c.id,elapsed,remaining,carry,income,spent,balance,free,items,
    cashFlow:balance-carry,flexibleBurnPerDay:burn,projected,runwayCycles:runway,
    plannedSavingsBps:ratio(saved,income),fixedBps:ratio(fixed,income),debtBps:ratio(debt,income),
    stabilityBps:stability,safeToday:remaining?pos(Math.floor(pos(free+usedToday)/remaining)-usedToday):0,
    safeWeek:remaining?portion(pos(free),Math.min(7,remaining),remaining):0,
    health:{dimensions,score:Math.round(100*measured.filter(Boolean).length/measured.length)},
    alerts}
}
// Derived advice contains only information the current profile can read.
export function lifeAdvice(snapshot){
  const result=[],today=snapshot.today
  const add=(id,priority,title,detail,target,scope='shared')=>result.push({id,priority,title,detail,target,scope})
  const dueSoon=new Date(Date.parse(today)+3*86400000).toISOString().slice(0,10)
  const report=snapshot.reports.at(-1)
  if(report){
    if(report.free<0)add('cash-gap',3,'Quỹ chung đang thiếu','Số dư sau dự trù: '+report.free.toLocaleString('vi-VN')+' ₫. Kiểm tra nghĩa vụ và khoản linh hoạt.',3)
    else if(report.projected<0)add('forecast',3,'Có thể thiếu tiền cuối kỳ','Giảm chi linh hoạt khoảng '+Math.ceil(-report.projected/Math.max(1,report.remaining)).toLocaleString('vi-VN')+' ₫ mỗi ngày theo tốc độ đã ghi.',8)
    if(report.remaining && report.safeToday===0)add('daily-cap',2,'Hạn mức hôm nay đã hết','Hãy đối chiếu khoản đã ghi và cân nhắc hoãn chi không thiết yếu.',1)
    for(const a of report.alerts.filter(a=>['due','budget','category_trend'].includes(a.code)).slice(0,6))
      add('finance-'+a.code+'-'+a.message,2,'Kiểm tra ngân sách',a.message,7)
  }
  if(snapshot.stage!=='ACTIVE' && Object.keys(snapshot.pending).length)
    add('payday',2,'Kỳ lương đang chờ','Xem khoản lương đã nhập và phương án phân bổ.',3)
  let slots=new Map()
  for(const scope of ['shared','personal']){
    for(const r of snapshot[scope].records){
      if(r.done)continue
      if(r.kind==='bill'&&r.due&&r.due<=dueSoon)add('bill-'+r.id,r.due<=today?3:2,'Hóa đơn sắp đến hạn',r.name+' · '+r.due,14,scope)
      if(r.kind!=='life')continue
      if(r.assignee!=='both'&&r.assignee!=='private'&&r.assignee!==snapshot.by)continue
      if(r.domain==='automation'){
        if(r.rule==='daily-budget'&&report)add('rule-'+r.id,1,'Nhắc hạn mức chi',report.safeToday.toLocaleString('vi-VN')+' ₫ khả dụng theo sổ hôm nay.',8,scope)
        if(r.rule==='weekly-review'&&new Date(today+'T00:00:00Z').getUTCDay()===0)add('rule-'+r.id,1,'Tổng kết tuần','Xem báo cáo thu chi và việc chưa xong.',7,scope)
      }
      if(r.remind&&r.due&&r.due<=dueSoon)
        add('due-'+r.id,r.due<today?3:r.due===today?2:1,r.due<today?'Việc quá hạn':'Việc sắp đến',r.name+' · '+r.due+(r.time?' '+r.time:''),({time:20,household:21,health:22,career:23,shopping:24,relationship:25,goals:26,vault:27,lifestyle:28,automation:29,knowledge:31})[r.domain]||20,scope)
      if(r.domain==='time'&&r.due&&r.time&&r.due>=today){
        const key=r.due+' '+r.time
        if(slots.has(key))add('slot-'+key,2,'Lịch trùng giờ',key+' · kiểm tra hai lịch đã ghi.',20,scope)
        slots.set(key,r.id)
      }
    }
  }
  const shopping=snapshot.shared.records.filter(r=>!r.done&&(r.kind==='shopping'||r.kind==='life'&&r.domain==='shopping'))
  const total=sum(shopping.map(r=>r.value))
  if(report&&total>Math.max(0,report.free))add('shopping-budget',2,'Danh sách mua vượt tiền khả dụng','Dự kiến '+total.toLocaleString('vi-VN')+' ₫. Xem lại món có thể hoãn.',24)
  if(!result.length)add('review',0,'Chưa có cảnh báo cần xử lý','Dữ liệu dựa trên những gì hai người đã ghi.',7)
  return result.sort((a,b)=>b.priority-a.priority).slice(0,40)
}
function view(shared,privateState,by,today) {
  const reports=[], entries=[...shared.entries.values()]
  let carry=sum(entries.filter(t=>!shared.cycles.length || t.date<shared.cycles[0].start)
    .map(t=>t.kind==='transfer'?0:t.kind==='income'?t.value:-t.value))
  const opening=carry
  for(const c of shared.cycles){
    const r=report(c,entries,today,carry,reports)
    reports.push(r)
    carry=r.balance-sum(r.items.filter(i=>['reserve','investment','goal'].includes(i.type)).map(i=>i.held))
  }
  function ledger(s) {
    const accounts=new Map()
    function add(k,n){accounts.set(k,(accounts.get(k)??0)+n)}
    const rows=[...s.entries.values()].map(t=>{
      add(t.account,t.kind==='income'?t.value:-t.value)
      if(t.to) add(t.to,t.value)
      return {...t,cycleId:shared.cycles.find(c=>t.date>=c.start && (!c.end||t.date<c.end))?.id??null}
    })
    return {rows,records:[...s.records.values()],recordTrash:[...s.recordTrash.values()],trash:[...s.trash.values()],accountMovements:Object.fromEntries(accounts)}
  }
  const personal=ledger(privateState)
  personal.balance=sum(shared.cycles.map(c=>c.plan.personal[by]))+sum(Object.values(personal.accountMovements))
  return {by,today,opening,shared:ledger(shared),personal,cycles:shared.cycles,reports,
    suggestion:suggest(shared),pending:shared.pending,draft:shared.draft,
    stage:shared.draft?'ALLOCATED':shared.pending.A && shared.pending.B?'READY_TO_CLOSE':
      !Object.keys(shared.pending).length && active(shared)?'ACTIVE':'WAITING_INCOME'}
}

const token=()=>crypto.randomUUID().replaceAll('-','')+crypto.randomUUID().replaceAll('-','')
async function hash(x) {
  const bytes=await crypto.subtle.digest('SHA-256',new TextEncoder().encode(x))
  return Array.from(new Uint8Array(bytes),v=>v.toString(16).padStart(2,'0')).join('')
}
async function verifier(proof,salt) {
  check(typeof proof==='string' && /^[a-f0-9]{64}$/.test(proof))
  const encoder=new TextEncoder()
  const k=await crypto.subtle.importKey('raw',encoder.encode(proof),'PBKDF2',false,['deriveBits'])
  const out=await crypto.subtle.deriveBits({name:'PBKDF2',salt:encoder.encode(salt),iterations:100000,hash:'SHA-256'},k,256)
  return btoa(String.fromCharCode(...new Uint8Array(out)))
}
function equal(a,b) {
  if(!a || !b || a.length!==b.length) return false
  let diff=0
  for(let i=0;i<a.length;i++) diff|=a.charCodeAt(i)^b.charCodeAt(i)
  return diff===0
}
async function hasV2Tables(db){
  try {
    await db.prepare('SELECT 1 FROM transactions LIMIT 1').first()
    return true
  } catch { return false }
}
async function projectEvent(db,household,lane,version,event,now){
  try {
    const q=(sql,...args)=>db.prepare(sql).bind(...args)
    const stmts=[]
    if(event.op==='put' && event.entry){
      const e=event.entry
      stmts.push(q(
        `INSERT INTO transactions(household,lane,id,by_role,date,kind,value,account,to_account,category,note,source,ref,principal,deleted,updated_at)
         VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,0,?)
         ON CONFLICT(household,lane,id) DO UPDATE SET
           date=excluded.date,kind=excluded.kind,value=excluded.value,account=excluded.account,to_account=excluded.to_account,
           category=excluded.category,note=excluded.note,source=excluded.source,ref=excluded.ref,principal=excluded.principal,deleted=0,updated_at=excluded.updated_at`,
        household,lane,e.id,e.by,e.date,e.kind,e.value,e.account,e.to??null,e.category,e.note??'',e.source??'MANUAL',e.ref??null,e.principal??null,now
      ))
    } else if(event.op==='delete'){
      stmts.push(q('UPDATE transactions SET deleted=1,updated_at=? WHERE household=? AND lane=? AND id=?',now,household,lane,event.id))
    } else if(event.op==='restore'){
      stmts.push(q('UPDATE transactions SET deleted=0,updated_at=? WHERE household=? AND lane=? AND id=?',now,household,lane,event.id))
    } else if(event.op==='record' && event.record){
      const r=event.record
      stmts.push(q(
        `INSERT INTO life_items(household,lane,id,by_role,kind,domain,name,value,saved,due,time,assignee,repeat,remind,rule,attachment,note,done,deleted_at,updated_at)
         VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,NULL,?)
         ON CONFLICT(household,lane,id) DO UPDATE SET
           domain=excluded.domain,name=excluded.name,value=excluded.value,saved=excluded.saved,due=excluded.due,time=excluded.time,
           assignee=excluded.assignee,repeat=excluded.repeat,remind=excluded.remind,rule=excluded.rule,attachment=excluded.attachment,
           note=excluded.note,done=excluded.done,deleted_at=NULL,updated_at=excluded.updated_at`,
        household,lane,r.id,r.by,r.kind,r.domain??'',r.name,r.value??0,r.saved??0,r.due??null,r.time??'',r.assignee??'both',r.repeat??'none',r.remind?1:0,r.rule??'due',r.attachment??'',r.note??'',r.done?1:0,now
      ))
    } else if(event.op==='remove'){
      stmts.push(q('UPDATE life_items SET deleted_at=?,updated_at=? WHERE household=? AND lane=? AND id=?',now,now,household,lane,event.id))
    } else if(event.op==='restore_record'){
      stmts.push(q('UPDATE life_items SET deleted_at=NULL,updated_at=? WHERE household=? AND lane=? AND id=?',now,household,lane,event.id))
    }
    stmts.push(q(
      `INSERT INTO sync_state(household,lane,version,projection_version,updated_at) VALUES(?,?,?,2,?)
       ON CONFLICT(household,lane) DO UPDATE SET version=excluded.version,updated_at=excluded.updated_at`,
      household,lane,version,now
    ))
    if(typeof db.batch==='function') await db.batch(stmts)
    else for(const s of stmts) await s.run()
  } catch { /* v2 tables optional on unmigrated DB */ }
}
async function loadAckMap(db,household,uid){
  const map=new Map()
  try {
    const rows=(await db.prepare('SELECT id,fingerprint,status,snooze_until FROM smart_alerts WHERE household=? AND target_user=?').bind(household,uid).all()).results
    for(const r of rows) map.set(r.fingerprint,r)
  } catch { /* v2 optional */ }
  return map
}
async function api(req,db,limit,DOCUMENTS,env={}) {
  const url=new URL(req.url), path=url.pathname, get=req.method==='GET'
  if(get && path==='/health') return db.prepare('SELECT 1 AS ok FROM events UNION ALL SELECT 1 LIMIT 1').first()
  const isV2Get=get && ['/v2/bootstrap','/v2/transactions','/v2/insights','/v2/trash','/v2/stream','/v2/export'].includes(path)
  const isV2Ack=req.method==='POST' && /^\/v2\/alerts\/[a-zA-Z0-9_-]+\/ack$/.test(path)
  const isV2Device=req.method==='POST' && path==='/v2/device/register'
  check(get?(path==='/sync' || isV2Get):req.method==='POST',405)
  let x={}
  if(!get){
    const max=path==='/document-upload'?2800000:32768
    check(Number(req.headers.get('content-length')??0)<=max,413)
    const body=await req.text()
    check(body.length<=max,413)
    try { x=JSON.parse(body) } catch { check(false) }
    check(x && typeof x==='object' && !Array.isArray(x))
  }
  const q=(sql,...args)=>db.prepare(sql).bind(...args)
  const now=Date.now(),id=crypto.randomUUID()
  check(['/login','/password','/logout','/revoke','/sync','/write','/document-upload','/document-read'].includes(path) || isV2Get || isV2Ack || isV2Device,404,'closed')
  if(path==='/login'||path==='/password'){
    if(limit) check((await limit.limit({key:req.headers.get('CF-Connecting-IP')??'unknown'})).success,429,'slow_down')
    check(['husband','wife'].includes(x.login))
    const a=await q('SELECT * FROM accounts WHERE login=?',x.login).first()
    check(a,401,'denied')
    check(a.verifier && equal(await verifier(x.proof,a.salt),a.verifier),401,'denied')
    let gen=a.generation
    if(path==='/password'){
      const salt=token(),v=await verifier(x.next,salt)
      const updated=await q('UPDATE accounts SET salt=?,verifier=?,generation=generation+1,activation=NULL WHERE uid=? AND generation=?',salt,v,a.uid,gen).run()
      check(updated.meta.changes,409,'retry')
      gen++
    }
    const session=token()
    await q('DELETE FROM sessions WHERE uid=? AND (generation<>? OR expires<=?)',a.uid,gen,now).run()
    await q('INSERT INTO sessions VALUES(?,?,?,?)',await hash(session),a.uid,gen,now+90*86400000).run()
    return {session,login:a.login}
  }
  const key=req.headers.get('authorization')??''
  check(/^Bearer [a-f0-9]{64}$/.test(key),401,'unauthorized')
  const digestKey=await hash(key.slice(7))
  const user=await q('SELECT s.uid FROM sessions s JOIN accounts a ON a.uid=s.uid AND a.generation=s.generation WHERE s.digest=? AND s.expires>?',digestKey,now).first()
  check(user,401,'unauthorized')
  if(path==='/revoke'){
    await q('DELETE FROM sessions WHERE uid=? AND digest<>?',user.uid,digestKey).run()
    return {ok:true}
  }
  if(path==='/logout'){
    await q('DELETE FROM sessions WHERE digest=?',digestKey).run()
    return {ok:true}
  }
  const uid=user.uid
  const h=await q('SELECT id,a,b FROM households WHERE a=? OR b=?',uid,uid).first()
  check(h,403,'no_household')
  const by=h.a===uid?'A':'B'
  if(isV2Device){
    const deviceId=label(x.deviceId,120)
    const pushToken=typeof x.pushToken==='string'?x.pushToken.slice(0,512):''
    const appVersion=typeof x.appVersion==='string'?x.appVersion.slice(0,40):''
    if(await hasV2Tables(db)){
      await q(
        `INSERT INTO devices(uid,device_id,push_token,platform,app_version,last_seen) VALUES(?,?,?,'android',?,?)
         ON CONFLICT(uid,device_id) DO UPDATE SET push_token=excluded.push_token,app_version=excluded.app_version,last_seen=excluded.last_seen`,
        uid,deviceId,pushToken,appVersion,now
      ).run()
    }
    return {ok:true,pushConfigured:!!env.FCM_SERVER_KEY}
  }
  if(path==='/v2/stream'){
    return {realtime:!!env.HOUSEHOLD_ROOM,mode:env.HOUSEHOLD_ROOM?'websocket':'polling',pollMs:10000}
  }
  if(path==='/document-upload'||path==='/document-read'){
    check(DOCUMENTS,503,'documents_unavailable')
    check(['shared','personal'].includes(x.scope))
    const prefix=h.id+'/'+(x.scope==='shared'?'shared':uid)+'/'
    if(path==='/document-upload'){
      check(typeof x.content==='string' && x.content.length>0 && x.content.length<=2796204)
      check(typeof x.mime==='string'&&['application/pdf','image/jpeg','image/png','text/plain'].includes(x.mime))
      const raw=atob(x.content)
      check(raw.length<=2097152)
      if(limit)check((await limit.limit({key:'document:'+uid})).success,429,'slow_down')
      await DOCUMENTS.put(prefix+id,Uint8Array.from(raw,c=>c.charCodeAt(0)),{customMetadata:{mime:x.mime}})
      return {attachment:id}
    }
    check(typeof x.attachment==='string'&&/^[a-f0-9-]{36}$/.test(x.attachment))
    const file=await DOCUMENTS.get(prefix+x.attachment)
    check(file,404,'file_not_found')
    const bytes=new Uint8Array(await file.arrayBuffer())
    let binary=''
    for(let i=0;i<bytes.length;i+=16384)binary+=String.fromCharCode(...bytes.subarray(i,i+16384))
    return {content:btoa(binary),mime:file.customMetadata.mime}
  }
  if(isV2Ack){
    const alertId=path.split('/')[3]
    const action=x.action
    check(['done','snooze','dismiss'].includes(action))
    const snoozeUntil=action==='snooze'?now+(Number(x.minutes??120)*60000):null
    if(await hasV2Tables(db)){
      const status=action==='snooze'?'snoozed':action==='dismiss'?'dismissed':'done'
      const fingerprint=typeof x.fingerprint==='string'&&x.fingerprint.length<=240?x.fingerprint:alertId
      await q(
        `INSERT INTO smart_alerts(id,household,target_user,domain,severity,score,title,body,action_payload,status,fingerprint,snooze_until,created_at,expires_at)
         VALUES(?,?,?,'system','INFO',0,'','','{}',?,?,?,?,NULL)
         ON CONFLICT(household,target_user,fingerprint) DO UPDATE SET status=excluded.status,snooze_until=excluded.snooze_until`,
        alertId+'_'+uid,h.id,uid,status,fingerprint,snoozeUntil,now
      ).run()
    }
    return {ok:true,id:alertId,action,snoozeUntil}
  }
  if(path==='/v2/transactions' && await hasV2Tables(db)){
    const scope=url.searchParams.get('lane')==='personal'?'personal':'shared'
    const lane=scope==='personal'?uid:'shared'
    const from=url.searchParams.get('from')??'2000-01-01'
    const to=url.searchParams.get('to')??'2099-12-31'
    const cat=url.searchParams.get('category')??''
    const query=(url.searchParams.get('q')??'').trim().toLowerCase()
    const limitN=Math.max(1,Math.min(100,Number(url.searchParams.get('limit')??30)))
    const offsetN=Math.max(0,Number(url.searchParams.get('cursor')??0))
    let sql='SELECT id,by_role AS by,date,kind,value,account,to_account AS "to",category,note,source,ref,principal FROM transactions WHERE household=? AND lane=? AND deleted=0 AND date>=? AND date<=?'
    const args=[h.id,lane,from,to]
    if(cat){sql+=' AND category=?';args.push(cat)}
    if(query){sql+=' AND (lower(note) LIKE ? OR lower(category) LIKE ? OR lower(account) LIKE ?)';args.push(`%${query}%`,`%${query}%`,`%${query}%`)}
    sql+=' ORDER BY date DESC, updated_at DESC LIMIT ? OFFSET ?'
    args.push(limitN+1,offsetN)
    const res=(await q(sql,...args).all()).results
    const hasMore=res.length>limitN
    return {items:res.slice(0,limitN),nextCursor:hasMore?String(offsetN+limitN):null,lane:scope}
  }
  const stamp=dateVN()
  if(get && path==='/sync' && url.searchParams.has('since')){
    const v=await q("SELECT coalesce(max(CASE WHEN lane='shared' THEN version END),0) AS shared,coalesce(max(CASE WHEN lane=? THEN version END),0) AS personal FROM events WHERE household=? AND lane IN ('shared',?)",uid,h.id,uid).first()
    if(url.searchParams.get('since')===[stamp,v.shared,v.personal].join(':')) return {unchanged:true}
  }
  const shared=state(),personal=state(),versions={shared:0,personal:0},changes=[]
  const cursor=k=>Number(url.searchParams.get(k)??0)
  // Replay only caller-visible lanes. The primary key serializes concurrent writers.
  for(const lane of ['shared',uid]){
    const scope=lane==='shared'?'shared':'personal'
    let batch
    do {
      batch=(await q('SELECT version,payload,stamp FROM events WHERE household=? AND lane=? AND version>? ORDER BY version LIMIT 100',
        h.id,lane,versions[scope]).all()).results
      for(const row of batch){
        const event=JSON.parse(row.payload)
        event.stamp=row.stamp
        apply(scope==='shared'?shared:personal,event)
        versions[scope]=row.version
        if(get && path==='/sync' && !url.searchParams.has("snapshot") && row.version>cursor(scope)) changes.push({scope,version:row.version,stamp:row.stamp,event})
      }
    } while(batch.length===100)
  }
  const today=dateVN()
  if(get){
    const snapshot=view(shared,personal,by,today)
    const ackMap=await loadAckMap(db,h.id,uid)
    const insights=await enhanceWithAI(env,evaluateRelevance(snapshot,ackMap,now))
    const advice=lifeAdvice(snapshot)
    const fairness=computeCoupleFairness(snapshot)
    if(path==='/v2/insights') return {today,insights,fairness,aiEnabled:!!env.AI}
    if(path==='/v2/trash') return {
      shared:{entries:snapshot.shared.trash,records:snapshot.shared.recordTrash},
      personal:{entries:snapshot.personal.trash,records:snapshot.personal.recordTrash}
    }
    if(path==='/v2/export') return {
      version:2,exportedAt:new Date(now).toISOString(),household:h.id,by,
      shared:snapshot.shared,personal:snapshot.personal,cycles:snapshot.cycles,reports:snapshot.reports
    }
    if(path==='/v2/bootstrap'){
      const reportNow=snapshot.reports.at(-1)??null
      const allLife=[...snapshot.shared.records.map(r=>({scope:'shared',item:r})),...snapshot.personal.records.map(r=>({scope:'personal',item:r}))]
        .filter(x=>x.item.kind==='life')
      const counts={}
      for(const x of allLife){if(!x.item.done) counts[x.item.domain]=(counts[x.item.domain]??0)+1}
      return {
        version:2,household:h.id,paired:!!h.b,by,today,stage:snapshot.stage,versions,
        hero:reportNow?{safeToday:reportNow.safeToday,safeWeek:reportNow.safeWeek,free:reportNow.free,spent:reportNow.spent,balance:reportNow.balance,remaining:reportNow.remaining,elapsed:reportNow.elapsed,burn:reportNow.flexibleBurnPerDay,projected:reportNow.projected,healthScore:reportNow.health?.score??null}:null,
        bentoCounts:counts,
        agenda:allLife.filter(x=>!x.item.done && x.item.due && x.item.due<=today && (x.item.assignee==='both'||x.item.assignee==='private'||x.item.assignee===by)).slice(0,12),
        smartAlerts:insights.slice(0,6),
        fairness,
        realtime:{websocket:!!env.HOUSEHOLD_ROOM,push:!!env.FCM_SERVER_KEY}
      }
    }
    if(path==='/v2/transactions'){
      const scope=url.searchParams.get('lane')==='personal'?'personal':'shared'
      const rows=snapshot[scope].rows.slice().reverse().sort((a,b)=>b.date.localeCompare(a.date))
      return {items:rows.slice(0,50),nextCursor:null,lane:scope}
    }
    return {household:h.id,paired:!!h.b,versions,changes,...snapshot,advice,insights,fairness}
  }
  check(['shared','personal'].includes(x.scope))
  const own=x.scope==='personal', lane=own?uid:'shared'
  const nonce=label(x.nonce,100), digest=await hash(JSON.stringify(x))
  const prior=()=>q('SELECT version,digest FROM events WHERE actor=? AND nonce=?',uid,nonce).first()
  const duplicate=await prior()
  if(duplicate){
    check(duplicate.digest===digest,409,'nonce_reuse')
    return {version:duplicate.version,replayed:true}
  }
  check(x.base===versions[x.scope],409,'refresh_required')
  const event=command(own?personal:shared,x,by,id,own,today)
  if(x.op==='match') return event
  const version=x.base+1
  check(version<=50000,409,'archive_required')
  const r=await q('INSERT OR IGNORE INTO events VALUES(?,?,?,?,?,?,?,?)',
    h.id,lane,version,uid,nonce,digest,JSON.stringify(event),now).run()
  if(!r.meta.changes){
    const old=await prior()
    check(old?.digest===digest,409,'refresh_required')
    return {version:old.version,replayed:true}
  }
  await projectEvent(db,h.id,lane,version,event,now)
  return {version,event}
}
export async function runScheduled(env){
  if(!env?.DB) return {ok:false}
  const households=(await env.DB.prepare('SELECT id,a,b FROM households').all()).results
  let evaluated=0
  const now=Date.now(),today=dateVN()
  for(const h of households){
    const members=[{uid:h.a,by:'A'},...(h.b?[{uid:h.b,by:'B'}]:[])]
    for(const m of members){
      const shared=state(),personal=state()
      for(const lane of ['shared',m.uid]){
        const target=lane==='shared'?shared:personal
        let v=0,batch
        do {
          batch=(await env.DB.prepare('SELECT version,payload,stamp FROM events WHERE household=? AND lane=? AND version>? ORDER BY version LIMIT 100').bind(h.id,lane,v).all()).results
          for(const row of batch){const ev=JSON.parse(row.payload);ev.stamp=row.stamp;apply(target,ev);v=row.version}
        } while(batch.length===100)
      }
      const snapshot=view(shared,personal,m.by,today)
      const ackMap=await loadAckMap(env.DB,h.id,m.uid)
      const alerts=evaluateRelevance(snapshot,ackMap,now)
      if(await hasV2Tables(env.DB)){
        for(const a of alerts.slice(0,12)){
          await env.DB.prepare(
            `INSERT INTO smart_alerts(id,household,target_user,domain,severity,score,title,body,action_payload,status,fingerprint,snooze_until,created_at,expires_at)
             VALUES(?,?,?,?,?,?,?,?,?,'open',?,NULL,?,?)
             ON CONFLICT(household,target_user,fingerprint) DO UPDATE SET score=excluded.score,title=excluded.title,body=excluded.body,severity=excluded.severity`
          ).bind(a.id+'_'+m.uid,h.id,m.uid,a.domain,a.severity,a.score,a.title,a.body,JSON.stringify(a.action_payload),a.fingerprint,now,now+7*86400000).run()
        }
      }
      evaluated++
    }
  }
  return {ok:true,evaluated,today}
}
export default {
  async fetch(req,env) {
    const response=(body,status)=>Response.json(body,{status,headers:{'Cache-Control':'no-store'}})
    try { return response(await api(req,env.DB,env.REGISTRATION,env.DOCUMENTS,env),200) }
    catch(e){
      if(e.status>=400 && e.status<=503) return response({error:e.message},e.status)
      if(e instanceof TypeError || e instanceof RangeError) return response({error:'invalid_input'},400)
      return response({error:'internal'},500)
    }
  },
  async scheduled(event,env,ctx){
    const work=runScheduled(env)
    if(ctx?.waitUntil) ctx.waitUntil(work)
    else await work
  }
}
