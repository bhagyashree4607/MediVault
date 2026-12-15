import React,{useEffect,useState} from 'react';
import {Routes,Route,NavLink,Navigate,useLocation} from 'react-router-dom';
import {HeartPulse,LayoutDashboard,Boxes,Receipt,FileText,Truck,ShoppingCart,ChartColumn,UsersRound,LogOut,Menu,X,ShieldCheck,ArrowRight,PackageCheck,CalendarClock} from 'lucide-react';
import {api} from './api.js';
import {Button,Field,Message,Loading} from './components.jsx';
import Dashboard from './Dashboard.jsx';
import Inventory from './Inventory.jsx';
import Billing,{Invoices} from './Billing.jsx';
import {Suppliers,Purchases} from './Suppliers.jsx';
import Reports from './Reports.jsx';
import Users from './Users.jsx';
import './styles.css';
const navigation=[['/','Dashboard',LayoutDashboard],['/inventory','Inventory',Boxes],['/billing','New billing',Receipt],['/invoices','Invoices',FileText],['/suppliers','Suppliers',Truck],['/purchases','Purchases',ShoppingCart],['/reports','Reports',ChartColumn],['/users','Team accounts',UsersRound]];
function Brand(){return <div className="brand"><span className="brand-icon"><HeartPulse size={28} strokeWidth={2.3}/></span><div><strong>MedChain</strong><small>PHARMACY WORKSPACE</small></div></div>;}
export function Login({onLogin}){
 const [email,setEmail]=useState(''),[password,setPassword]=useState(''),[busy,setBusy]=useState(false),[error,setError]=useState('');
 return <main className="login-screen"><section className="login-art"><Brand/><div className="login-copy"><div className="login-eyebrow"><ShieldCheck size={18}/> Secure pharmacy operations</div><h1>Better connected.<br/>Better managed.</h1><p>One workspace for medicines, inventory, billing and procurement.</p><div className="login-benefits"><span><PackageCheck/> Batch-level stock tracking</span><span><Receipt/> Seamless pharmacy billing</span><span><CalendarClock/> Proactive expiry monitoring</span></div></div><footer>MedChain · Pharmacy management system</footer></section>
 <section className="login-form-wrap"><form className="login-form" onSubmit={async e=>{e.preventDefault();setBusy(true);setError('');try{onLogin(await api('/auth/login',{method:'POST',body:{email,password}}));}catch(e){setError(e.message);}finally{setBusy(false);}}}><div className="login-mobile"><Brand/></div><h2>Welcome back</h2><p>Sign in to your pharmacy workspace.</p><Message error={error}/><Field label="Email address"><input autoComplete="username" type="email" required maxLength={190} value={email} placeholder="you@example.com" onChange={e=>setEmail(e.target.value)}/></Field><Field label="Password"><input autoComplete="current-password" type="password" required value={password} onChange={e=>setPassword(e.target.value)}/></Field><Button type="submit" disabled={busy}>{busy?'Signing in…':'Sign in'}<ArrowRight size={17}/></Button><p className="muted tiny">New employees must be registered by an administrator.</p></form></section></main>;
}
export function Workspace({user,onLogout}){
 const [open,setOpen]=useState(false),[logoutError,setLogoutError]=useState('');const location=useLocation();
 useEffect(()=>{setOpen(false);},[location.pathname]);
 const readOnly=user.role==='REVIEWER';
 const visible=navigation.filter(n=>(n[0]!=='/users'||user.role==='ADMIN')&&(!readOnly||n[0]!=='/billing'));
 return <div className="workspace"><aside className={'sidebar '+(open?'open':'')}><Brand/><div className="nav-caption">WORKSPACE</div><nav>{visible.map(([to,label,Icon])=><NavLink key={to} end={to==='/'} to={to}><Icon size={19}/>{label}</NavLink>)}</nav><div className="sidebar-bottom"><div className="account"><div className="avatar">{user.name.slice(0,1).toUpperCase()}</div><div><strong>{user.name}</strong><small>{user.role==='ADMIN'?'Administrator':readOnly?'Reviewer (read-only)':'Pharmacist'}</small></div></div><button className="logout" onClick={async()=>{try{await api('/auth/logout',{method:'POST'});onLogout();}catch(e){setLogoutError(e.message);}}}><LogOut size={18}/> Sign out</button></div></aside>
 {open&&<button className="mobile-overlay" aria-label="Close navigation" onClick={()=>setOpen(false)}/>}
 <div className="content"><header className="topbar"><button className="icon-btn mobile-menu" aria-label="Open navigation" onClick={()=>setOpen(!open)}>{open?<X/>:<Menu/>}</button><div className="breadcrumb">Workspace <span>/</span> {visible.find(n=>n[0]===location.pathname)?.[1]||'Overview'}</div><div className="topbar-right"><span className="connection"><span/> Pharmacy workspace</span><div className="avatar mini">{user.name.slice(0,1).toUpperCase()}</div></div></header><main className="page"><Message error={logoutError}/>{readOnly&&<div className="success-banner" role="status">Read-only review · Synthetic demonstration data · Business records cannot be modified.</div>}<Routes><Route path="/" element={<Dashboard readOnly={readOnly}/>}/><Route path="/inventory" element={<Inventory readOnly={readOnly}/>}/><Route path="/billing" element={readOnly?<Navigate to="/" replace/>:<Billing/>}/><Route path="/invoices" element={<Invoices readOnly={readOnly}/>}/><Route path="/suppliers" element={<Suppliers readOnly={readOnly}/>}/><Route path="/purchases" element={<Purchases readOnly={readOnly}/>}/><Route path="/reports" element={<Reports/>}/><Route path="/users" element={user.role==='ADMIN'?<Users allowReviewer={user.reviewerEnabled}/>:<Navigate to="/" replace/>}/><Route path="*" element={<Navigate to="/" replace/>}/></Routes></main></div></div>;
}
export default function App(){
 const [user,setUser]=useState(undefined),[startupError,setStartupError]=useState('');
 const check=()=>{setUser(undefined);setStartupError('');api('/auth/me').then(setUser).catch(e=>{if(e.status===401)setUser(null);else{setStartupError('Cannot reach MedChain backend. '+e.message);setUser(null);}});};
 useEffect(()=>{check();const handler=()=>setUser(null);window.addEventListener('medchain:unauthorized',handler);return()=>window.removeEventListener('medchain:unauthorized',handler);},[]);
 if(user===undefined)return <Loading/>;
 if(startupError)return <div className="startup-error"><Brand/><Message error={startupError}/><Button onClick={check}>Try again</Button></div>;
 return user?<Workspace user={user} onLogout={()=>setUser(null)}/>:<Login onLogin={setUser}/>;
}
