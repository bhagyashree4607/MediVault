import React from 'react';
import {Link} from 'react-router-dom';
import {Pill,Boxes,AlertTriangle,CalendarClock,IndianRupee,TrendingUp,Receipt,ArrowUpRight,PackageCheck} from 'lucide-react';
import {useResource,Resource,Heading,Panel,Table,Badge} from './components.jsx';
import {money,count,dateTime} from './format.js';

export default function Dashboard({readOnly=false}={}){
 const resource=useResource('/dashboard');
 return <><Heading title="Dashboard" subtitle="A real-time view of your pharmacy operations." action={!readOnly&&<Link className="btn primary" to="/billing"><Receipt size={17}/> New bill</Link>}/>
 <Resource resource={resource}>{d=><>
 <div className="metrics">
 {[
  ['Today’s sales',money(d.todaySales),IndianRupee,'teal','Recorded payments today'],
  ['Monthly revenue',money(d.monthlyRevenue),TrendingUp,'blue','Current calendar month'],
  ['Active medicines',count(d.medicineCount),Pill,'purple','Catalogue entries'],
  ['Available stock',count(d.availableStock),Boxes,'teal','Eligible batch units'],
  ['Low stock',count(d.lowStockCount),AlertTriangle,'amber','At or below minimum'],
  ['Near expiry',count(d.nearExpiryCount),CalendarClock,'amber','Within 90 days'],
  ['Expired batches',count(d.expiredBatchCount),CalendarClock,'red','Non-sellable stock'],
  ['Inventory value',money(d.inventoryValue),PackageCheck,'blue','Eligible stock at cost']
 ].map(([label,value,Icon,tone,desc])=><article className="metric" key={label}><div className="metric-top"><span>{label}</span><div className={'metric-icon '+tone}><Icon size={19}/></div></div><strong>{value}</strong><small>{desc}</small></article>)}
 </div>
 <div className="dashboard-grid">
 <Panel title="Sales performance" action={<span className="muted">Last 7 days</span>}>
 <div className="chart-summary"><strong>{money(d.salesTrend.reduce((sum,p)=>sum+Number(p.sales),0))}</strong><span>Recorded sales</span></div>
 <div className="chart">{d.salesTrend.map(p=><div className="bar-group" key={p.date}><span className="bar-value">{money(p.sales)}</span><div className="bar-track"><div title={money(p.sales)} className="bar-fill" style={{height:Math.max(Number(p.sales)>0?5:0,Number(p.sales)/Math.max(1,...d.salesTrend.map(x=>Number(x.sales)))*100)+'%'}}/></div><span>{p.date.slice(5)}</span></div>)}</div>
 </Panel>
 <Panel title="Inventory attention"><div className="attention">
 {[['Low-stock medicines',d.lowStockCount,'amber','/inventory?filter=low'],['Near-expiry batches',d.nearExpiryCount,'amber','/inventory?tab=batches&filter=NEAR_EXPIRY'],['Expired batches',d.expiredBatchCount,'red','/inventory?tab=batches&filter=EXPIRED']].map(([label,value,tone,to])=><Link to={to} className="attention-row" key={label}><span>{label}</span><Badge tone={tone}>{count(value)}</Badge><ArrowUpRight size={16}/></Link>)}
 <div className="attention-note">Only eligible, unexpired batches are allocated during checkout.</div></div></Panel>
 </div>
 <Panel title="Recent invoices" action={<Link to="/invoices" className="text-link">View all <ArrowUpRight size={14}/></Link>}>
 <Table rows={d.recentInvoices} columns={[{label:'Invoice',render:r=><Link className="text-link" to={'/invoices?id='+r.id}>{r.invoice_number}</Link>},{label:'Customer',key:'customer_name'},{label:'Date',render:r=>dateTime(r.created_at)},{label:'Total',render:r=><strong>{money(r.total)}</strong>}]} empty="No invoices recorded"/>
 </Panel></>}</Resource></>;
}
