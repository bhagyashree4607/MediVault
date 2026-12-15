import React,{useRef,useState} from 'react';
import {Link,useSearchParams} from 'react-router-dom';
import {Plus,Trash2,Receipt,FileDown,ArrowRight,RefreshCw} from 'lucide-react';
import {api} from './api.js';
import {useResource,Resource,Heading,Panel,Table,Button,SearchBox,Field,Message,Empty,Badge} from './components.jsx';
import {money,filterRows,dateTime} from './format.js';

export default function Billing(){
 const medicines=useResource('/medicines');
 const [search,setSearch]=useState(''),[cart,setCart]=useState([]),[customer,setCustomer]=useState('Walk-in customer'),[discount,setDiscount]=useState(0),[method,setMethod]=useState('CASH'),[quote,setQuote]=useState(null),[busy,setBusy]=useState(false),[error,setError]=useState(''),[invoice,setInvoice]=useState(null),[pending,setPending]=useState(false);
 const retry=useRef(null);
 const resetQuote=()=>{setQuote(null);setInvoice(null);setError('');retry.current=null;};
 const updateCart=(id,qty)=>{resetQuote();setCart(old=>old.map(i=>i.medicineId===id?{...i,quantity:qty}:i));};
 const add=m=>{resetQuote();setCart(old=>old.some(i=>i.medicineId===m.id)?old.map(i=>i.medicineId===m.id?{...i,quantity:Math.min(Number(m.available_stock),Number(i.quantity)+1)}:i):[...old,{medicineId:m.id,name:m.name,quantity:1,stock:Number(m.available_stock),unit:m.unit}]);};
 const body=()=>({items:cart.map(i=>({medicineId:i.medicineId,quantity:Number(i.quantity)})),discountRate:Number(discount)});
 const quoteBill=async()=>{setBusy(true);setError('');setQuote(null);try{setQuote(await api('/billing/quote',{method:'POST',body:body()}));}catch(e){setError(e.message);}finally{setBusy(false);}};
 const checkout=async()=>{setBusy(true);setError('');try{
   const payload=retry.current||{...body(),customerName:customer,paymentMethod:method,requestKey:crypto.randomUUID(),expectedTotal:quote.total};retry.current=payload;
   const result=await api('/invoices',{method:'POST',body:payload});setInvoice(result);setCart([]);setQuote(null);setPending(false);retry.current=null;medicines.reload();
 }catch(e){setError(e.message);if(!e.status||e.status>=500||e.status===401){setPending(true);setError('Checkout result could not be confirmed. Retry the same request or check invoice history; do not start a replacement sale. '+e.message);}else{setPending(false);retry.current=null;setQuote(null);}}finally{setBusy(false);}};
 const locked=busy||pending;
 return <><Heading title="New billing" subtitle="Create invoices with real-time stock validation and FEFO allocation." action={<Link to="/invoices" className="btn secondary"><Receipt size={16}/> Invoice history</Link>}/>
 <Message error={error}/>
 {invoice&&<div className="success-banner"><div><strong>Invoice recorded successfully</strong><p>{invoice.header.invoice_number} · {money(invoice.header.total)}</p></div><a className="btn secondary" href={'/api/invoices/'+invoice.header.id+'/pdf'} target="_blank" rel="noreferrer"><FileDown size={16}/> Open PDF</a></div>}
 <div className="billing-grid"><Panel title="Medicine catalogue"><div className="toolbar"><SearchBox value={search} onChange={setSearch} placeholder="Search by name, SKU or category"/></div>
 <Resource resource={medicines}>{data=><div className="medicine-picker">{filterRows(data,search,['name','sku','category']).length?filterRows(data,search,['name','sku','category']).map(m=><div className="picker-row" key={m.id}><div><strong>{m.name}</strong><small>{m.sku} · {m.category} · {m.available_stock} {m.unit} available</small></div><Button variant="secondary" disabled={locked||m.prescription_required||Number(m.available_stock)<=0} onClick={()=>add(m)}>{m.prescription_required?'Restricted':Number(m.available_stock)<=0?'Unavailable':<><Plus size={15}/> Add</>}</Button></div>):<Empty text="No medicines found" detail="Add medicines and receive stock first."/>}</div>}</Resource>
 </Panel><Panel title="Current invoice" action={<Badge tone="teal">{cart.length} products</Badge>}><div className="panel-body">
 <Field label="Customer name"><input required maxLength={180} disabled={locked} value={customer} onChange={e=>setCustomer(e.target.value)}/></Field>
 {cart.length?cart.map(i=><div className="cart-row" key={i.medicineId}><div><strong>{i.name}</strong><small>{i.stock} {i.unit} available</small></div><input aria-label={'Quantity for '+i.name} type="number" min="1" max={Math.min(i.stock,100000)} step="1" value={i.quantity} disabled={locked} onChange={e=>updateCart(i.medicineId,e.target.value)}/><button aria-label={'Remove '+i.name} className="icon-btn" disabled={locked} onClick={()=>{resetQuote();setCart(old=>old.filter(x=>x.medicineId!==i.medicineId));}}><Trash2 size={16}/></button></div>):<Empty text="Your cart is empty" detail="Select an eligible medicine from the catalogue."/>}
 <div className="form-grid"><Field label="Discount (%)"><input type="number" min="0" max="100" step=".01" value={discount} disabled={locked} onChange={e=>{resetQuote();setDiscount(e.target.value);}}/></Field><Field label="Payment method"><select disabled={locked} value={method} onChange={e=>setMethod(e.target.value)}><option>CASH</option><option>UPI</option><option>CARD</option></select></Field></div>
 {quote&&<div className="quote"><div className="quote-heading">Server-validated batch allocation</div>{quote.lines.map(l=><div className="quote-line" key={l.batchId}><span>{l.medicineName} · {l.batchNumber}<small>{l.quantity} × {money(l.unitPrice)}</small></span><strong>{money(l.total)}</strong></div>)}<div className="totals"><span>Subtotal</span><strong>{money(quote.subtotal)}</strong><span>Discount</span><strong>−{money(quote.discount)}</strong><span>Tax</span><strong>{money(quote.tax)}</strong><span className="grand">Total payable</span><strong className="grand">{money(quote.total)}</strong></div></div>}
 {!pending&&<Button variant="secondary" disabled={busy||!cart.length||cart.some(i=>!Number.isInteger(Number(i.quantity))||Number(i.quantity)<1||Number(i.quantity)>Math.min(i.stock,100000))||discount===''||Number(discount)<0||Number(discount)>100} onClick={quoteBill}><RefreshCw size={16}/> {busy?'Processing…':quote?'Refresh quote':'Calculate bill'}</Button>}
 <Button disabled={busy||(!pending&&(!quote||!customer.trim()))} onClick={checkout}><ArrowRight size={17}/> {pending?'Retry same checkout':'Confirm payment & create invoice'}</Button>
 <p className="muted tiny">Confirm only after receiving the selected payment. Prices and taxes are calculated by the server.</p>
 </div></Panel></div></>;
}

export function Invoices({readOnly=false}={}){
 const resource=useResource('/invoices');const [params,setParams]=useSearchParams(),selected=params.get('id');const [search,setSearch]=useState('');
 return <><Heading title="Invoices" subtitle="Review recorded sales and download printable invoice PDFs." action={!readOnly&&<Link className="btn primary" to="/billing"><Plus size={17}/> New bill</Link>}/><Panel><div className="toolbar"><SearchBox value={search} onChange={setSearch} placeholder="Search invoice or customer…"/></div><Resource resource={resource}>{data=><Table rows={filterRows(data,search,['invoice_number','customer_name','method'])} columns={[{label:'Invoice',render:r=><button className="text-link" onClick={()=>setParams({id:r.id})}>{r.invoice_number}</button>},{label:'Customer',key:'customer_name'},{label:'Date',render:r=>dateTime(r.created_at)},{label:'Payment',key:'method'},{label:'Total',render:r=><strong>{money(r.total)}</strong>},{label:'PDF',render:r=><a className="icon-btn" aria-label="Open invoice PDF" href={'/api/invoices/'+r.id+'/pdf'} target="_blank" rel="noreferrer"><FileDown size={18}/></a>}]}/>}</Resource></Panel>{selected&&<InvoiceDetail id={selected} onClose={()=>setParams({})}/>}</>;
}
import {Modal} from './components.jsx';
function InvoiceDetail({id,onClose}){
 const resource=useResource('/invoices/'+id);
 return <Modal title="Invoice details" onClose={onClose}><Resource resource={resource}>{d=><><p className="muted">{d.header.invoice_number} · {d.header.customer_name}</p><Table rows={d.items} columns={[{label:'Medicine / batch',render:r=><>{r.medicine_name}<small className="cell-sub">{r.batch_number}</small></>},{label:'Qty',key:'quantity'},{label:'Price',render:r=>money(r.unit_price)},{label:'Total',render:r=>money(r.total)}]}/><div className="totals"><span>Subtotal</span><strong>{money(d.header.subtotal)}</strong><span>Discount</span><strong>{money(d.header.discount)}</strong><span>Tax</span><strong>{money(d.header.tax)}</strong><span>Total paid</span><strong>{money(d.header.total)}</strong></div><a className="btn primary" href={'/api/invoices/'+id+'/pdf'} target="_blank" rel="noreferrer"><FileDown size={16}/> Open printable PDF</a></>}</Resource></Modal>;
}
