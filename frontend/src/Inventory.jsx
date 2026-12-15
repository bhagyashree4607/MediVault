import React,{useState} from 'react';
import {useSearchParams,Link} from 'react-router-dom';
import {Pencil,Archive,PackagePlus} from 'lucide-react';
import {api} from './api.js';
import {useResource,Resource,Heading,Panel,Table,Badge,Button,SearchBox,AddButton,Field,Modal,FormActions,Message,useSubmit} from './components.jsx';
import {money,date,count,filterRows,labels,dateTime} from './format.js';

const initial={sku:'',name:'',category:'',manufacturer:'',composition:'',unit:'unit',minimumStock:10,taxRate:0,prescriptionRequired:false};
function MedicineForm({record,onClose,onSaved}){
 const [form,setForm]=useState(record?{sku:record.sku,name:record.name,category:record.category,manufacturer:record.manufacturer,composition:record.composition,unit:record.unit,minimumStock:record.minimum_stock,taxRate:record.tax_rate,prescriptionRequired:record.prescription_required}:initial);
 const {busy,error,run}=useSubmit();
 const set=(k,v)=>setForm(f=>({...f,[k]:v}));
 return <Modal title={record?'Edit medicine':'Add medicine'} onClose={onClose}><form onSubmit={e=>{e.preventDefault();run(async()=>{await api(record?'/medicines/'+record.id:'/medicines',{method:record?'PUT':'POST',body:{...form,minimumStock:Number(form.minimumStock),taxRate:Number(form.taxRate)}});onSaved();});}}>
 <Message error={error}/><div className="form-grid">
 { [['Medicine name','name',180],['SKU / code','sku',64],['Category','category',100],['Manufacturer','manufacturer',180],['Composition','composition',500],['Stock unit','unit',40]].map(([label,k,max])=><Field key={k} label={label}><input required={k!=='composition'} maxLength={max} value={form[k]} onChange={e=>set(k,e.target.value)}/></Field>)}
 <Field label="Minimum stock"><input type="number" min="0" max="100000000" required value={form.minimumStock} onChange={e=>set('minimumStock',e.target.value)}/></Field>
 <Field label="Tax rate (%)"><input type="number" min="0" max="100" step=".01" required value={form.taxRate} onChange={e=>set('taxRate',e.target.value)}/></Field>
 </div><label className="checkbox"><input type="checkbox" checked={form.prescriptionRequired} onChange={e=>set('prescriptionRequired',e.target.checked)}/> Prescription required (blocked from MVP checkout)</label>
 <FormActions busy={busy} onClose={onClose}/></form></Modal>;
}
export default function Inventory({readOnly=false}={}){
 const [params,setParams]=useSearchParams();
 const tab=params.get('tab')||'medicines',filter=params.get('filter')||'all';
 const [search,setSearch]=useState(''),[edit,setEdit]=useState(null),[archive,setArchive]=useState(null),[message,setMessage]=useState(''),[sort,setSort]=useState('name');
 const {busy,error,run}=useSubmit();
 const resource=useResource(tab==='batches'?'/batches':tab==='ledger'?'/inventory/transactions':'/medicines');
 const change=(t,f='all')=>{setSearch('');setParams({tab:t,filter:f});};
 return <><Heading title="Inventory" subtitle="Manage your medicine catalogue, stock batches and movement history." action={!readOnly&&<div className="actions"><Link to="/purchases" className="btn secondary"><PackagePlus size={17}/> Receive stock</Link><AddButton onClick={()=>setEdit({})}>Add medicine</AddButton></div>}/>
 <Message success={message}/><div className="tabs">{[['medicines','Medicines'],['batches','Medicine batches'],['ledger','Stock ledger']].map(([key,label])=><button key={key} className={tab===key?'selected':''} onClick={()=>change(key)}>{label}</button>)}</div>
 <Panel><div className="toolbar"><SearchBox value={search} onChange={setSearch} placeholder="Search medicine, SKU or batch…"/>
 {tab!=='ledger'&&<select aria-label="Filter stock" value={filter} onChange={e=>setParams({tab,filter:e.target.value})}><option value="all">All statuses</option>{tab==='medicines'?<option value="low">Low stock</option>:Object.entries(labels).map(([k,v])=><option value={k} key={k}>{v}</option>)}</select>}
 {tab==='medicines'&&<select aria-label="Sort by" value={sort} onChange={e=>setSort(e.target.value)}><option value="name">Name A–Z</option><option value="stock">Lowest stock</option></select>}</div>
 <Resource resource={resource}>{data=>{
 if(tab==='medicines'){
 const rows=filterRows(data,search,['name','sku','category','manufacturer']).filter(r=>filter!=='low'||Number(r.available_stock)<=r.minimum_stock).sort((a,b)=>sort==='stock'?Number(a.available_stock)-Number(b.available_stock):a.name.localeCompare(b.name));
 return <Table rows={rows} columns={[{label:'Medicine',render:r=><><strong>{r.name}</strong><small className="cell-sub">{r.sku} · {r.manufacturer}</small></>},{label:'Category',key:'category'},{label:'Available stock',render:r=><><strong>{count(r.available_stock)}</strong> {r.unit}<small className="cell-sub">Min {r.minimum_stock}</small></>},{label:'Status',render:r=><Badge tone={Number(r.available_stock)<=r.minimum_stock?'amber':'green'}>{Number(r.available_stock)<=r.minimum_stock?'Low stock':'In stock'}</Badge>},{label:'Tax / restriction',render:r=><>{r.tax_rate}% {r.prescription_required&&<small className="cell-sub">Prescription required</small>}</>},...(!readOnly?[{label:'Actions',render:r=><div className="row-actions"><button aria-label={'Edit '+r.name} className="icon-btn" onClick={()=>setEdit(r)}><Pencil size={16}/></button><button aria-label={'Archive '+r.name} className="icon-btn" onClick={()=>setArchive(r)}><Archive size={16}/></button></div>}]:[])]}/>;
 }
 if(tab==='batches')return <Table rows={filterRows(data,search,['medicine_name','sku','batch_number']).filter(r=>filter==='all'||r.expiry_status===filter)} columns={[{label:'Medicine',render:r=><><strong>{r.medicine_name}</strong><small className="cell-sub">{r.batch_number}</small></>},{label:'Manufactured',render:r=>date(r.manufactured_on)},{label:'Expiry',render:r=>date(r.expires_on)},{label:'Quantity',key:'quantity'},{label:'Cost',render:r=>money(r.purchase_price)},{label:'Sell price',render:r=>money(r.selling_price)},{label:'Status',render:r=><Badge tone={r.expiry_status==='VALID'?'green':r.expiry_status==='NEAR_EXPIRY'?'amber':'red'}>{labels[r.expiry_status]}</Badge>}]}/>;
 return <Table rows={filterRows(data,search,['medicine_name','batch_number','movement'])} columns={[{label:'Medicine',render:r=><><strong>{r.medicine_name}</strong><small className="cell-sub">{r.batch_number}</small></>},{label:'Movement',key:'movement'},{label:'Quantity',render:r=><Badge tone={r.quantity_change>0?'green':'neutral'}>{r.quantity_change>0?'+':''}{r.quantity_change}</Badge>},{label:'Recorded by',key:'performed_by_name'},{label:'Date',render:r=>dateTime(r.created_at)}]}/>;
 }}</Resource></Panel>
 {!readOnly&&edit&&<MedicineForm record={edit.id?edit:null} onClose={()=>setEdit(null)} onSaved={()=>{setEdit(null);setMessage('Medicine saved.');if(tab!=='medicines')change('medicines');else resource.reload();}}/>}
 {!readOnly&&archive&&<Modal title="Archive medicine" onClose={()=>setArchive(null)}><p>Archive {archive.name}? Historical records remain intact. All physical stock must be zero.</p><Message error={error}/><div className="form-actions"><Button variant="secondary" onClick={()=>setArchive(null)}>Cancel</Button><Button variant="danger" disabled={busy} onClick={()=>run(async()=>{await api('/medicines/'+archive.id,{method:'DELETE'});setArchive(null);setMessage('Medicine archived.');resource.reload();})}>Archive</Button></div></Modal>}
 </>;
}
