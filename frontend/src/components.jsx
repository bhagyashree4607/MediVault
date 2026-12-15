import React,{useState,useEffect,useCallback,useRef} from 'react';
import {AlertCircle,Search,Plus,X,CheckCircle2,PackageOpen,LoaderCircle} from 'lucide-react';
import {api} from './api.js';
export function useResource(path){
  const [data,setData]=useState(null),[error,setError]=useState(''),[loading,setLoading]=useState(true);
  const request=useRef(0);
  const reload=useCallback(async()=>{const id=++request.current;setLoading(true);setError('');try{const result=await api(path);if(request.current===id)setData(result);}catch(e){if(request.current===id)setError(e.message);}finally{if(request.current===id)setLoading(false);}},[path]);
  useEffect(()=>{reload();return()=>{request.current++;};},[reload]);
  return {data,error,loading,reload};
}
export function Button({children,onClick,variant='primary',type='button',disabled=false,...props}){
  return <button className={'btn '+variant} type={type} onClick={onClick} disabled={disabled} {...props}>{children}</button>;
}
export function Heading({title,subtitle,action}){return <div className="page-heading"><div><h1>{title}</h1><p>{subtitle}</p></div>{action}</div>;}
export function Panel({children,title,action,className=''}){return <section className={'panel '+className}>{title&&<header className="panel-head"><h2>{title}</h2>{action}</header>}{children}</section>;}
export function Message({error,success}){return error?<div role="alert" className="message error"><AlertCircle size={17}/>{error}</div>:success?<div role="status" className="message success"><CheckCircle2 size={17}/>{success}</div>:null;}
export function Loading(){return <div className="empty"><LoaderCircle className="spin" size={24}/> Loading workspace…</div>;}
export function Empty({text='No records yet',detail='Add a record to get started.'}){return <div className="empty"><PackageOpen size={30}/><strong>{text}</strong><span>{detail}</span></div>;}
export function Resource({resource,children}){if(resource.loading)return <Loading/>;if(resource.error)return <div><Message error={resource.error}/><Button variant="secondary" onClick={resource.reload}>Retry</Button></div>;return children(resource.data);}
export function Field({label,children}){return <label className="field"><span>{label}</span>{children}</label>;}
export function SearchBox({value,onChange,placeholder='Search records…'}){return <div className="search"><Search size={17}/><input aria-label={placeholder} placeholder={placeholder} value={value} onChange={e=>onChange(e.target.value)}/></div>;}
export function Badge({children,tone='neutral'}){return <span className={'status '+tone}>{children}</span>;}
export function Table({columns,rows,empty='No matching records'}){
  return rows.length?<div className="table-scroll"><table><thead><tr>{columns.map(c=><th key={c.label}>{c.label}</th>)}</tr></thead><tbody>{rows.map((r,index)=><tr key={r.id??r.sale_date??index}>{columns.map(c=><td key={c.label}>{c.render?c.render(r):r[c.key]}</td>)}</tr>)}</tbody></table></div>:<Empty text={empty} detail="Records will appear here as you use MedChain."/>;
}
export function Modal({title,children,onClose}){
  const ref=useRef(null);
  useEffect(()=>{ref.current.showModal();},[]);
  return <dialog ref={ref} className="modal" onCancel={e=>{e.preventDefault();onClose();}}><header><h2>{title}</h2><button className="icon-btn" aria-label="Close dialog" onClick={onClose}><X size={20}/></button></header><div className="modal-body">{children}</div></dialog>;
}
export function FormActions({busy,onClose,label='Save record'}){return <div className="form-actions"><Button variant="secondary" onClick={onClose} disabled={busy}>Cancel</Button><Button type="submit" disabled={busy}>{busy?'Saving…':label}</Button></div>;}
export function useSubmit(){const [busy,setBusy]=useState(false),[error,setError]=useState('');const run=async(fn)=>{setError('');setBusy(true);try{await fn();}catch(e){setError(e.message);}finally{setBusy(false);}};return {busy,error,run};}
export function AddButton({children,onClick}){return <Button onClick={onClick}><Plus size={17}/>{children}</Button>;}
