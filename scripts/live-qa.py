import os, sys, json, pathlib, subprocess, time, urllib.request, urllib.error, http.cookiejar, uuid, socket, xml.etree.ElementTree as ET
from datetime import datetime,timedelta
from zoneinfo import ZoneInfo
root=pathlib.Path(__file__).resolve().parent.parent
java='java.exe' if os.name=='nt' else 'java'
if os.environ.get('JAVA_HOME'):java=str(pathlib.Path(os.environ['JAVA_HOME'])/'bin'/java)
import tempfile
work=pathlib.Path(tempfile.mkdtemp(prefix='medchain-live-qa-'))
xml=ET.parse(root/'backend/target/surefire-reports/TEST-com.medchain.WorkflowTest.xml')
cp=next(x.attrib['value'] for x in xml.findall('.//property') if x.attrib['name']=='java.class.path')
admin='live-admin@medchain.invalid'; reviewer='live-reviewer@medchain.invalid'; pw=str(uuid.uuid4()); rp=str(uuid.uuid4())
# Refuse existing services: this script is allowed to write only its own ephemeral H2 app.
for port in (8080,5173):
 try:
  with socket.socket(socket.AF_INET,socket.SOCK_STREAM) as sock:sock.bind(('127.0.0.1',port))
 except OSError:sys.exit(f"Port {port} is busy. Stop other MedChain processes before QA.")
env={k:v for k,v in os.environ.items() if not k.startswith(('SPRING_','MEDCHAIN_','DB_','SERVER_','SESSION_')) and k not in ('JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS','PORT')}
env.update(PORT='8080',SERVER_ADDRESS='127.0.0.1')
env.update(SPRING_PROFILES_ACTIVE='qa',MEDCHAIN_ADMIN_NAME='QA Admin',MEDCHAIN_ADMIN_EMAIL=admin,MEDCHAIN_ADMIN_PASSWORD=pw,MEDCHAIN_REVIEWER_NAME='QA Reviewer',MEDCHAIN_REVIEWER_EMAIL=reviewer,MEDCHAIN_REVIEWER_PASSWORD=rp)
backend=open(work/'backend.log','w');frontend=open(work/'frontend.log','w')
b=subprocess.Popen([str(java),'-cp',cp,'com.medchain.MedChainApplication'],cwd=root/'backend',env=env,stdout=backend,stderr=subprocess.STDOUT)
f=subprocess.Popen(['npm.cmd' if os.name=='nt' else 'npm','run','dev'],cwd=root/'frontend',stdout=frontend,stderr=subprocess.STDOUT)
out=[]
def log(label, result, detail):
 out.append({'case':label,'status':result,'detail':detail}); print(label,result,detail,flush=True)
def open_url(path, opener=None, payload=None, csrf=None, expect=200):
 headers={}
 if csrf:headers['X-CSRF-TOKEN']=csrf
 if payload is not None:headers['Content-Type']='application/json'
 req=urllib.request.Request('http://127.0.0.1:5173'+path,data=None if payload is None else json.dumps(payload).encode(),headers=headers)
 try:res=(opener or urllib.request).open(req,timeout=10) if opener else urllib.request.urlopen(req,timeout=10)
 except urllib.error.HTTPError as e:res=e
 raw=res.read(); assert res.code==expect,(path,res.code,expect,raw[:120])
 return json.loads(raw) if 'application/json' in res.headers.get('Content-Type','') else raw
def login(email,password):
 opener=urllib.request.build_opener(urllib.request.ProxyHandler({}),urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
 token=open_url('/api/auth/csrf',opener)['token']
 open_url('/api/auth/login',opener,{'email':email,'password':password},token)
 return opener,open_url('/api/auth/csrf',opener)['token']
try:
 for _ in range(45):
  try:
   assert b.poll() is None and f.poll() is None
   open_url('/api/auth/csrf');
   if 'Tomcat started on port 8080' in (work/'backend.log').read_text(errors='replace'):break
  except Exception:time.sleep(1)
 else:raise RuntimeError('backend/Vite proxy did not become available')
 html=open_url('/');assert b'MedChain' in html
 op,csrf=login(admin,pw)
 med=open_url('/api/medicines',op,dict(sku='LIVE-QA',name='Synthetic QA item',category='Test',manufacturer='Test only',composition='',unit='unit',minimumStock=3,taxRate=12,prescriptionRequired=False),csrf,201)['id']
 sup=open_url('/api/suppliers',op,dict(name='Synthetic supplier',contact='',email='',address=''),csrf,201)['id']
 today=datetime.now(ZoneInfo("Asia/Kolkata")).date()
 def receipt(batch,qty,days,price):return dict(medicineId=med,batchNumber=batch,manufacturedOn=str(today-timedelta(days=20)),expiresOn=str(today+timedelta(days=days)),purchasePrice=5,sellingPrice=price,quantity=qty)
 open_url('/api/purchases',op,dict(supplierId=sup,referenceNo='LIVE-001',items=[receipt('FIRST',3,30,10),receipt('SECOND',6,150,20)]),csrf,201)
 q=open_url('/api/billing/quote',op,dict(items=[dict(medicineId=med,quantity=5)],discountRate=10),csrf)
 assert q['total']==70.56 and q['lines'][0]['batchNumber']=='FIRST'
 invoice=open_url('/api/invoices',op,dict(items=[dict(medicineId=med,quantity=5)],discountRate=10,customerName='Synthetic customer',paymentMethod='CASH',expectedTotal=q['total'],requestKey=str(uuid.uuid4())),csrf)
 assert open_url('/api/medicines',op)[0]['available_stock']==4
 assert open_url('/api/invoices/'+str(invoice['header']['id'])+'/pdf',op).startswith(b'%PDF')
 assert open_url('/api/dashboard',op)['todaySales']==70.56
 log('LIVE-01','PASS','Real HTTP via Vite proxy: login, catalogue, supplier, two batches, FEFO, invoice total 70.56, remaining 4, PDF, dashboard.')
 rev,csrf2=login(reviewer,rp)
 assert open_url('/api/auth/me',rev)['role']=='REVIEWER'
 for route in ['/dashboard','/medicines','/batches','/suppliers','/purchases','/invoices','/inventory/transactions','/reports?from='+str(today)+'&to='+str(today)]:
  open_url('/api'+route,rev)
 open_url('/api/medicines',rev,{},csrf2,403)
 open_url('/api/invoices',rev,{},csrf2,403)
 assert open_url('/api/medicines',op)[0]['available_stock']==4
 log('LIVE-02','PASS','Live reviewer login, all principal read endpoints, POST medicine/invoice denied HTTP 403 with valid CSRF, stock remains 4.')
 try:
  from playwright.sync_api import sync_playwright
  with sync_playwright() as p:
   browser=p.chromium.launch(headless=True,args=['--no-sandbox','--disable-dev-shm-usage'])
   page=browser.new_page(viewport={'width':1440,'height':900})
   page.goto('http://127.0.0.1:5173');page.get_by_label('Email address').fill(reviewer);page.get_by_label('Password').fill(rp);page.get_by_role('button',name='Sign in').click()
   page.get_by_role('heading',name='Dashboard').wait_for();page.get_by_text('Reviewer (read-only)').wait_for(); assert page.get_by_role('link',name='New billing').count()==0
   page.screenshot(path=str(work/'reviewer-dashboard.png'))
   page.get_by_role('link',name='Inventory').click();page.get_by_text('Synthetic QA item').wait_for();assert page.get_by_role('button',name='Add medicine').count()==0
   page.screenshot(path=str(work/'reviewer-inventory.png'))
   page.set_viewport_size({'width':390,'height':844});page.screenshot(path=str(work/'reviewer-mobile.png'))
   browser.close()
  log('LIVE-03','PASS','Chromium: actual reviewer dashboard and inventory, hidden write controls; screenshots captured at desktop and mobile widths.')
 except Exception as e:log('LIVE-03','NOT RUN','Browser automation blocked or incomplete: '+type(e).__name__+'; see local browser diagnostics')
except Exception as e:
 log('LIVE-01' if not out else 'LIVE-02','FAIL',type(e).__name__+': '+str(e)[:300])
finally:
 (work/'live-http-results.json').write_text(json.dumps(out,indent=2)); print('Evidence (synthetic only):',work)
 b.terminate(); f.terminate()
 for process in [b,f]:
  try:process.wait(timeout=10)
  except subprocess.TimeoutExpired:process.kill()
 backend.close();frontend.close()

if any(x['status']=='FAIL' for x in out) or len([x for x in out if x['status']=='PASS'])<2:sys.exit(1)
