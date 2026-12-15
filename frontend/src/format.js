export const money=v=>new Intl.NumberFormat('en-IN',{style:'currency',currency:'INR',maximumFractionDigits:2}).format(Number(v||0));
export const count=v=>new Intl.NumberFormat('en-IN').format(Number(v||0));
export const date=v=>v?String(v).slice(0,10):'—';
export const dateTime=v=>v?String(v).replace('T',' ').slice(0,16):'—';
export const businessDate=()=>new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Kolkata',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date());
export const labels={VALID:'Valid',NEAR_EXPIRY:'Near expiry',EXPIRED:'Expired',QUARANTINED:'Quarantined'};
export function filterRows(rows,search,fields){const q=search.trim().toLowerCase();return q?rows.filter(r=>fields.some(f=>String(r[f]??'').toLowerCase().includes(q))):rows;}

export function csvCell(value){let s=String(value??'');if(/^[\s\uFEFF]*[=+@-]/.test(s)||/^[\t\r\n]/.test(s))s="'"+s;return '"'+s.replaceAll('"','""')+'"';}
