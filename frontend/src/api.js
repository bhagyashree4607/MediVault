export class ApiError extends Error {
  constructor(message,status){super(message);this.status=status;}
}
export async function api(path,{method='GET',body,signal}={}){
  const headers={Accept:'application/json'};
  if(method!=='GET'&&method!=='HEAD'){
    const response=await fetch('/api/auth/csrf',{credentials:'same-origin',cache:'no-store'});
    if(!response.ok)throw new ApiError('Could not obtain a security token',response.status);
    const csrf=await response.json();headers[csrf.headerName]=csrf.token;
  }
  if(body!==undefined)headers['Content-Type']='application/json';
  const response=await fetch('/api'+path,{method,headers,body:body===undefined?undefined:JSON.stringify(body),credentials:'same-origin',cache:'no-store',signal});
  if(!response.ok){
    const error=await response.json().catch(()=>({}));
    if(response.status===401&&path!='/auth/login')window.dispatchEvent(new Event('medchain:unauthorized'));
    throw new ApiError(error.message||'Server request failed ('+response.status+')',response.status);
  }
  return response.status===204?null:response.json();
}
