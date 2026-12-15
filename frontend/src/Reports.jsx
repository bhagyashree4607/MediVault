import React,{useState} from 'react';
import {Download} from 'lucide-react';
import {useResource,Resource,Heading,Panel,Table,Field,Button,Badge} from './components.jsx';
import {money,count,date,businessDate,labels,csvCell} from './format.js';
function download(rows){
 if(!rows.length)return;
 const keys=Object.keys(rows[0]);

 const csv=[keys.map(csvCell).join(','),...rows.map(r=>keys.map(k=>csvCell(r[k])).join(','))].join('\r\n');
 const url=URL.createObjectURL(new Blob([csv],{type:'text/csv;charset=utf-8'}));const a=document.createElement('a');a.href=url;a.download='medchain-report.csv';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);
}
export default function Reports(){
 const today=businessDate();const [from,setFrom]=useState(today.slice(0,7)+'-01'),[to,setTo]=useState(today),[range,setRange]=useState({from:today.slice(0,7)+'-01',to:today}),[tab,setTab]=useState('salesByDay');
 const resource=useResource('/reports?from='+range.from+'&to='+range.to);
 return <><Heading title="Reports" subtitle="Review sales, stock levels and expiry records from your database."/>
 <Panel><form className="toolbar" onSubmit={e=>{e.preventDefault();setRange({from,to});}}><Field label="From"><input type="date" required value={from} onChange={e=>setFrom(e.target.value)}/></Field><Field label="To"><input type="date" required min={from} value={to} onChange={e=>setTo(e.target.value)}/></Field><Button type="submit">Apply dates</Button><Button variant="secondary" onClick={()=>{setFrom(today);setTo(today);setRange({from:today,to:today});}}>Today</Button><Button variant="secondary" onClick={()=>{setFrom(today.slice(0,7)+'-01');setTo(today);setRange({from:today.slice(0,7)+'-01',to:today});}}>This month</Button></form></Panel>
 <Resource resource={resource}>{d=><><div className="summary-strip"><div><span>Sales in selected period</span><strong>{money(d.totalSales)}</strong></div><div><span>Low-stock medicines</span><strong>{count(d.lowStock.length)}</strong></div><div><span>Expiry attention</span><strong>{count(d.expiry.length)}</strong></div></div>
 <div className="tabs">{[['salesByDay','Daily sales'],['inventory','Inventory summary'],['lowStock','Low stock'],['expiry','Expiry alerts']].map(([key,label])=><button className={tab===key?'selected':''} key={key} onClick={()=>setTab(key)}>{label}</button>)}</div>
 <Panel title="Report records" action={<Button variant="secondary" disabled={!d[tab].length} onClick={()=>download(d[tab])}><Download size={16}/> Export CSV</Button>}>
 {tab==='salesByDay'?<Table rows={d[tab]} columns={[{label:'Date',render:r=>date(r.sale_date)},{label:'Invoices',key:'invoices'},{label:'Revenue',render:r=>money(r.revenue)}]}/>:tab==='expiry'?<Table rows={d[tab]} columns={[{label:'Medicine',key:'medicine_name'},{label:'Batch',key:'batch_number'},{label:'Expiry',render:r=>date(r.expires_on)},{label:'Quantity',key:'quantity'},{label:'Status',render:r=><Badge tone={r.expiry_status==='NEAR_EXPIRY'?'amber':'red'}>{labels[r.expiry_status]}</Badge>}]}/>:<Table rows={d[tab]} columns={[{label:'Medicine',key:'name'},{label:'SKU',key:'sku'},{label:'Category',key:'category'},{label:'Available',key:'available_stock'},{label:'Physical quantity',key:'total_stock'},{label:'Minimum',key:'minimum_stock'}]}/>}
 </Panel></>}</Resource></>;
}
