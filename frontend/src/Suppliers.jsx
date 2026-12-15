import React,{useState} from 'react';
import {Pencil,Truck,Plus,Trash2} from 'lucide-react';
import {api} from './api.js';
import {useResource,Resource,Heading,Panel,Table,Button,SearchBox,AddButton,Field,Modal,FormActions,Message,useSubmit} from './components.jsx';
import {filterRows,money,dateTime,businessDate} from './format.js';

function SupplierForm({record,onClose,onSaved}){
 const [form,setForm]=useState(record?{name:record.name,contact:record.contact,email:record.email,address:record.address}:{name:'',contact:'',email:'',address:''});
 const {busy,error,run}=useSubmit();
 return <Modal title={record?'Edit supplier':'Add supplier'} onClose={onClose}><form onSubmit={e=>{e.preventDefault();run(async()=>{await api(record?'/suppliers/'+record.id:'/suppliers',{method:record?'PUT':'POST',body:form});onSaved();});}}>
 <Message error={error}/><div className="form-grid">{[['Supplier name','name',180],['Contact','contact',100],['Email','email',190],['Address','address',500]].map(([label,key,max])=><Field key={key} label={label}><input required={key==='name'} type={key==='email'?'email':'text'} maxLength={max} value={form[key]} onChange={e=>setForm(f=>({...f,[key]:e.target.value}))}/></Field>)}</div><FormActions busy={busy} onClose={onClose}/></form></Modal>;
}
export function Suppliers({readOnly=false}={}){
 const resource=useResource('/suppliers');const [search,setSearch]=useState(''),[edit,setEdit]=useState(null),[message,setMessage]=useState('');
 return <><Heading title="Suppliers" subtitle="Manage supplier contacts and procurement relationships." action={!readOnly&&<AddButton onClick={()=>setEdit({})}>Add supplier</AddButton>}/><Message success={message}/><Panel><div className="toolbar"><SearchBox value={search} onChange={setSearch}/></div><Resource resource={resource}>{data=><Table rows={filterRows(data,search,['name','contact','email'])} columns={[{label:'Supplier',render:r=><strong>{r.name}</strong>},{label:'Contact',key:'contact'},{label:'Email',key:'email'},{label:'Address',key:'address'},...(!readOnly?[{label:'Actions',render:r=><button className="icon-btn" aria-label={'Edit '+r.name} onClick={()=>setEdit(r)}><Pencil size={16}/></button>}]:[])]}/>}</Resource></Panel>
 {!readOnly&&edit&&<SupplierForm record={edit.id?edit:null} onClose={()=>setEdit(null)} onSaved={()=>{setEdit(null);setMessage('Supplier saved.');resource.reload();}}/>}</>;
}
const blank=()=>({medicineId:'',batchNumber:'',manufacturedOn:'',expiresOn:'',purchasePrice:'',sellingPrice:'',quantity:1});
export function Purchases({readOnly=false}={}){
 const suppliers=useResource('/suppliers'),medicines=useResource('/medicines'),history=useResource('/purchases');
 const [supplierId,setSupplier]=useState(''),[referenceNo,setReference]=useState(''),[items,setItems]=useState([blank()]),[success,setSuccess]=useState('');
 const {busy,error,run}=useSubmit();
 const change=(idx,k,v)=>setItems(old=>old.map((x,i)=>i===idx?{...x,[k]:v}:x));
 return <><Heading title="Purchases" subtitle="Record accepted goods receipts and add traceable medicine batches."/>
 <Message error={error||suppliers.error||medicines.error} success={success}/>
 {!readOnly&&<Panel title="Receive stock"><form className="panel-body" onSubmit={e=>{e.preventDefault();run(async()=>{await api('/purchases',{method:'POST',body:{supplierId:Number(supplierId),referenceNo,items:items.map(i=>({...i,medicineId:Number(i.medicineId),purchasePrice:Number(i.purchasePrice),sellingPrice:Number(i.sellingPrice),quantity:Number(i.quantity)}))}});setItems([blank()]);setReference('');setSuccess('Purchase recorded and inventory updated.');history.reload();medicines.reload();});}}>
 <div className="form-grid"><Field label="Supplier"><select required value={supplierId} onChange={e=>setSupplier(e.target.value)}><option value="">Choose supplier</option>{(suppliers.data||[]).map(s=><option value={s.id} key={s.id}>{s.name}</option>)}</select></Field><Field label="Supplier invoice / reference"><input required maxLength={100} value={referenceNo} onChange={e=>setReference(e.target.value)}/></Field></div>
 {items.map((item,i)=><div className="receipt-item" key={i}><div className="receipt-heading"><strong>Batch {i+1}</strong>{items.length>1&&<button className="icon-btn" type="button" aria-label="Remove batch" onClick={()=>setItems(old=>old.filter((_,j)=>j!==i))}><Trash2 size={16}/></button>}</div><div className="form-grid receipt-grid">
 <Field label="Medicine"><select required value={item.medicineId} onChange={e=>change(i,'medicineId',e.target.value)}><option value="">Choose medicine</option>{(medicines.data||[]).map(m=><option key={m.id} value={m.id}>{m.name} ({m.sku})</option>)}</select></Field>
 <Field label="Batch number"><input required maxLength={80} value={item.batchNumber} onChange={e=>change(i,'batchNumber',e.target.value)}/></Field>
 <Field label="Manufacture date"><input type="date" max={businessDate()} required value={item.manufacturedOn} onChange={e=>change(i,'manufacturedOn',e.target.value)}/></Field>
 <Field label="Expiry date"><input required type="date" value={item.expiresOn} onChange={e=>change(i,'expiresOn',e.target.value)}/></Field>
 { [['Purchase price (INR)','purchasePrice',0,.01],['Selling price (INR)','sellingPrice',0,.01],['Quantity','quantity',1,1]].map(([label,k,min,step])=><Field label={label} key={k}><input required type="number" min={min} step={step} max={k==='quantity'?1000000:9999999999.99} value={item[k]} onChange={e=>change(i,k,e.target.value)}/></Field>)}
 </div></div>)}
 <div className="form-actions spread"><Button variant="secondary" onClick={()=>setItems(old=>[...old,blank()])} disabled={items.length>=100||busy}><Plus size={16}/> Add batch</Button><Button type="submit" disabled={busy||suppliers.loading||medicines.loading}><Truck size={17}/>{busy?'Recording…':'Confirm receipt'}</Button></div></form></Panel>}
 <Panel title="Purchase history"><Resource resource={history}>{data=><Table rows={data} columns={[{label:'Reference',key:'reference_no'},{label:'Supplier',key:'supplier_name'},{label:'Received',render:r=>dateTime(r.received_at)},{label:'Total cost',render:r=>money(r.total_cost)}]}/>}</Resource></Panel></>;
}
