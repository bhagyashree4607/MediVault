package com.medchain;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medchain.billing.BillingService;
import com.medchain.common.ApiException;
import com.medchain.common.Db;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("qa")
class WorkflowTest {
    static final String ADMIN="qa-admin@medchain.invalid";
    static final String PASSWORD=UUID.randomUUID().toString();
    static final String REVIEWER="qa-reviewer@medchain.invalid", REVIEWER_PASS=UUID.randomUUID().toString();
    @DynamicPropertySource static void properties(DynamicPropertyRegistry p){
        String mysql=System.getenv("MEDCHAIN_TEST_DB_URL");
        if(mysql!=null) {
            String user=System.getenv("MEDCHAIN_TEST_DB_USER");
            com.medchain.common.EnvironmentGuard.validate("qa",mysql,user,true,false,null);
            try(var c=java.sql.DriverManager.getConnection(mysql,user,System.getenv("MEDCHAIN_TEST_DB_PASSWORD"));
                var st=c.createStatement();var r=st.executeQuery("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()")){
                if(!r.next()||r.getInt(1)!=0)throw new IllegalStateException("External test schema must be empty; no data will be modified");
            }catch(java.sql.SQLException ex){throw new IllegalStateException("Isolated test database unavailable",ex);}
        }
        p.add("medchain.reviewer.name",()->"QA Reviewer");
        p.add("medchain.reviewer.email",()->REVIEWER);
        p.add("medchain.reviewer.password",()->REVIEWER_PASS);
        p.add("spring.datasource.url",()->mysql==null?"jdbc:h2:mem:medchain-test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1":mysql);
        p.add("spring.datasource.username",()->mysql==null?"sa":System.getenv("MEDCHAIN_TEST_DB_USER"));
        p.add("spring.datasource.password",()->mysql==null?"":System.getenv("MEDCHAIN_TEST_DB_PASSWORD"));
        p.add("medchain.admin.email",()->ADMIN);
        p.add("medchain.admin.name",()->"QA Admin");
        p.add("medchain.admin.password",()->PASSWORD);
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired Db db;
    @Autowired BillingService billing;

    record Session(MockHttpSession session,String token,String header){}
    Session token(MockHttpSession session)throws Exception{
        var request=get("/api/auth/csrf");if(session!=null)request.session(session);
        var result=mvc.perform(request).andExpect(status().isOk()).andReturn();
        var data=json(result);
        return new Session((MockHttpSession)result.getRequest().getSession(),data.get("token").asText(),data.get("headerName").asText());
    }
    Session login(String email,String password)throws Exception{
        var t=token(null);
        var result=mvc.perform(post("/api/auth/login").session(t.session()).header(t.header(),t.token()).contentType("application/json")
            .content(mapper.writeValueAsString(Map.of("email",email,"password",password))))
            .andExpect(status().isOk()).andReturn();
        return token((MockHttpSession)result.getRequest().getSession());
    }
    JsonNode json(MvcResult result)throws Exception{return mapper.readTree(result.getResponse().getContentAsByteArray());}
    MvcResult send(Session s,String path,Object body,int status)throws Exception{
        return mvc.perform(post(path).session(s.session()).header(s.header(),s.token()).contentType("application/json").content(mapper.writeValueAsString(body)))
            .andExpect(status().is(status)).andReturn();
    }
    String random(){return UUID.randomUUID().toString().substring(0,8);}
    long medicine(Session s,boolean restricted)throws Exception{
        return json(send(s,"/api/medicines",Map.of("sku","QA-"+random(),"name","Test item "+random(),"category","QA supplies","manufacturer","QA only",
          "composition","","unit","unit","minimumStock",2,"taxRate",12,"prescriptionRequired",restricted),201)).get("id").asLong();
    }
    long supplier(Session s)throws Exception{return json(send(s,"/api/suppliers",Map.of("name","QA supplier "+random(),"contact","","email","","address",""),201)).get("id").asLong();}
    Map<String,Object> received(long medicine,String batch,int qty,int price,int days){
        return Map.of("medicineId",medicine,"batchNumber",batch,"manufacturedOn",db.today().minusDays(10).toString(),
            "expiresOn",db.today().plusDays(days).toString(),"purchasePrice",5,"sellingPrice",price,"quantity",qty);
    }
    long receive(Session s,long supplier,Object... items)throws Exception{
        return json(send(s,"/api/purchases",Map.of("supplierId",supplier,"referenceNo","QA-"+random(),"items",List.of(items)),201)).get("id").asLong();
    }
    Map<String,Object> quote(long med,int qty){return Map.of("items",List.of(Map.of("medicineId",med,"quantity",qty)),"discountRate",10);}
    Map<String,Object> checkout(long med,int qty,BigDecimal total,String key){
        var body=new LinkedHashMap<>(quote(med,qty));
        body.put("customerName","QA walk-in");body.put("paymentMethod","CASH");body.put("expectedTotal",total);body.put("requestKey",key);return body;
    }
    int quantity(long med,String batch){return db.jdbc.queryForObject("SELECT quantity FROM medicine_batches WHERE medicine_id=? AND batch_number=?",Integer.class,med,batch);}

    @Test void authAndRoleProtection()throws Exception{
        mvc.perform(get("/api/medicines")).andExpect(status().isUnauthorized());
        var t=token(null);
        send(t,"/api/auth/login",Map.of("email",ADMIN,"password",UUID.randomUUID().toString()),401);
        var admin=login(ADMIN,PASSWORD);
        var unauth=token(null);
        send(unauth,"/api/medicines",Map.of(),401);
        mvc.perform(post("/api/auth/login").session(unauth.session()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
        String email="pharm-"+random()+"@medchain.invalid",pass=UUID.randomUUID().toString();
        send(admin,"/api/admin/users",Map.of("name","QA Pharmacist","email",email,"password",pass,"role","PHARMACIST"),201);
        send(admin,"/api/admin/users",Map.of("name","Duplicate","email",email,"password",pass,"role","PHARMACIST"),409);
        send(admin,"/api/admin/users",Map.of("name","Bad role","email","invalid-role@medchain.invalid","password",pass,"role","ROOT"),400);
        var pharmacist=login(email,pass);
        mvc.perform(get("/api/admin/users").session(pharmacist.session())).andExpect(status().isForbidden());
        mvc.perform(get("/api/medicines").session(pharmacist.session())).andExpect(status().isOk());
        mvc.perform(post("/api/medicines").session(pharmacist.session()).contentType("application/json").content("{}"))
            .andExpect(status().isForbidden());
        assertNotEquals(pass,db.jdbc.queryForObject("SELECT password_hash FROM app_users WHERE email=?",String.class,email));
        mvc.perform(post("/api/auth/logout").session(pharmacist.session()).header(pharmacist.header(),pharmacist.token())).andExpect(status().isNoContent());
    }
    @Test void purchaseFefoInvoicePdfIdempotencyAndReports()throws Exception{
        var s=login(ADMIN,PASSWORD);long med=medicine(s,false),supplier=supplier(s);
        receive(s,supplier,received(med,"EARLY",3,10,30),received(med,"LATE",6,20,180));
        assertEquals(3,quantity(med,"EARLY"));assertEquals(6,quantity(med,"LATE"));
        var q=json(send(s,"/api/billing/quote",quote(med,5),200));
        assertEquals(2,q.get("lines").size());assertEquals("EARLY",q.get("lines").get(0).get("batchNumber").asText());
        assertEquals(3,q.get("lines").get(0).get("quantity").asInt());
        assertEquals(0,new BigDecimal("70.56").compareTo(q.get("total").decimalValue()));
        var body=checkout(med,5,q.get("total").decimalValue(),UUID.randomUUID().toString());
        var sale=json(send(s,"/api/invoices",body,200));long invoice=sale.get("header").get("id").asLong();
        assertEquals(0,quantity(med,"EARLY"));assertEquals(4,quantity(med,"LATE"));
        var repeat=json(send(s,"/api/invoices",body,200));
        assertEquals(invoice,repeat.get("header").get("id").asLong());assertEquals(4,quantity(med,"LATE"));
        var changed=new LinkedHashMap<>(body);changed.put("customerName","Different customer");send(s,"/api/invoices",changed,409);
        var pdf=mvc.perform(get("/api/invoices/"+invoice+"/pdf").session(s.session())).andExpect(status().isOk()).andExpect(content().contentType("application/pdf")).andReturn().getResponse().getContentAsByteArray();
        try(var doc=org.apache.pdfbox.Loader.loadPDF(pdf)){assertTrue(doc.getNumberOfPages()>0);assertTrue(new org.apache.pdfbox.text.PDFTextStripper().getText(doc).contains(sale.get("header").get("invoice_number").asText()));}
        assertEquals(2,db.jdbc.queryForObject("SELECT COUNT(*) FROM inventory_transactions WHERE invoice_id=?",Integer.class,invoice));
        assertEquals(1,db.jdbc.queryForObject("SELECT COUNT(*) FROM payments WHERE invoice_id=?",Integer.class,invoice));
        mvc.perform(get("/api/dashboard").session(s.session())).andExpect(status().isOk()).andExpect(jsonPath("$.todaySales").isNumber());
        mvc.perform(get("/api/reports").param("from",db.today().toString()).param("to",db.today().toString()).session(s.session())).andExpect(status().isOk()).andExpect(jsonPath("$.salesByDay").isArray());
    }
    @Test void rejectsExpiredRestrictedAndInsufficientStock()throws Exception{
        var s=login(ADMIN,PASSWORD);long normal=medicine(s,false),restricted=medicine(s,true),supplier=supplier(s);
        receive(s,supplier,received(normal,"OK",2,10,40),received(restricted,"RX",3,10,40));
        // Explicit test fixture: expired existing batch that could have been received before expiry.
        db.jdbc.update("INSERT INTO medicine_batches(medicine_id,batch_number,manufactured_on,expires_on,purchase_price,selling_price,quantity) VALUES (?,?,?,?,?,?,?)",
            normal,"OLD",db.today().minusDays(30),db.today().minusDays(1),5,10,50);
        send(s,"/api/billing/quote",quote(normal,3),409);
        send(s,"/api/billing/quote",quote(restricted,1),409);
        send(s,"/api/invoices",checkout(normal,3,BigDecimal.ONE,UUID.randomUUID().toString()),409);
        send(s,"/api/invoices",checkout(normal,1,BigDecimal.ONE,UUID.randomUUID().toString()),409);
        assertEquals(2,quantity(normal,"OK"));assertEquals(50,quantity(normal,"OLD"));assertEquals(3,quantity(restricted,"RX"));
    }
    @Test void medicineEditArchiveMultipleItemsAndHistoricalPrices()throws Exception{
        var s=login(ADMIN,PASSWORD);long first=medicine(s,false),second=medicine(s,false),sup=supplier(s);
        receive(s,sup,received(first,"A",1,10,40),received(second,"B",2,20,50));
        mvc.perform(delete("/api/medicines/"+first).session(s.session()).header(s.header(),s.token())).andExpect(status().isConflict());
        var inputs=List.of(Map.of("medicineId",first,"quantity",1),Map.of("medicineId",second,"quantity",1));
        var quote=json(send(s,"/api/billing/quote",Map.of("items",inputs,"discountRate",0),200));
        var sale=json(send(s,"/api/invoices",Map.of("items",inputs,"discountRate",0,"customerName","QA multi-item","paymentMethod","UPI","requestKey",UUID.randomUUID().toString(),"expectedTotal",quote.get("total").decimalValue()),200));
        long id=sale.get("header").get("id").asLong();
        assertEquals(2,sale.get("items").size());
        assertEquals(0,quantity(first,"A"));assertEquals(1,quantity(second,"B"));
        var m=db.one("SELECT sku FROM medicines WHERE id=?",first);
        var update=Map.of("sku",m.get("sku"),"name","Renamed test item","category","QA supplies","manufacturer","QA only","composition","","unit","unit","minimumStock",2,"taxRate",18,"prescriptionRequired",false);
        mvc.perform(put("/api/medicines/"+first).session(s.session()).header(s.header(),s.token()).contentType("application/json").content(mapper.writeValueAsString(update))).andExpect(status().isOk());
        assertEquals("Renamed test item",db.one("SELECT name FROM medicines WHERE id=?",first).get("name"));
        assertEquals(0,new BigDecimal("12").compareTo((BigDecimal)db.one("SELECT tax_rate FROM invoice_items WHERE invoice_id=? AND medicine_id=?",id,first).get("tax_rate")));
        mvc.perform(delete("/api/medicines/"+first).session(s.session()).header(s.header(),s.token())).andExpect(status().isNoContent());
        assertEquals(Boolean.FALSE,db.one("SELECT active FROM medicines WHERE id=?",first).get("active"));
    }
    @Test void purchaseRollbackOnSecondItemFailure()throws Exception{
        var s=login(ADMIN,PASSWORD);long med=medicine(s,false),sup=supplier(s);
        String ref="QA-"+random();
        send(s,"/api/purchases",Map.of("supplierId",sup,"referenceNo",ref,"items",List.of(received(med,"NEW",3,10,20),received(Long.MAX_VALUE,"FAIL",1,10,20))),404);
        assertEquals(0,db.jdbc.queryForObject("SELECT COUNT(*) FROM purchase_receipts WHERE reference_no=?",Integer.class,ref));
        assertEquals(0,db.jdbc.queryForObject("SELECT COUNT(*) FROM medicine_batches WHERE medicine_id=?",Integer.class,med));
    }
    @Test void concurrentCheckoutDoesNotOversell()throws Exception{
        var s=login(ADMIN,PASSWORD);long med=medicine(s,false),sup=supplier(s);
        receive(s,sup,received(med,"ONLY",5,10,40));
        var total=billing.quote(new BillingService.QuoteInput(List.of(new BillingService.Item(med,4)),BigDecimal.ZERO)).total();
        var executor=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
        Callable<Boolean> task=()->{start.await();try{billing.checkout(new BillingService.CheckoutInput(List.of(new BillingService.Item(med,4)),BigDecimal.ZERO,"QA","CASH",UUID.randomUUID().toString(),total),ADMIN);return true;}catch(ApiException e){assertEquals(409,e.status.value());return false;}};
        try{var a=executor.submit(task);var b=executor.submit(task);start.countDown();assertNotEquals(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS));assertEquals(1,quantity(med,"ONLY"));}finally{executor.shutdownNow();}
    }

    int rows(String table){return db.jdbc.queryForObject("SELECT COUNT(*) FROM "+table,Integer.class);}
    Map<String,Object> snapshot(){
        var counts=new LinkedHashMap<String,Object>();
        for(String t:List.of("app_users","medicines","medicine_batches","suppliers","purchase_receipts","purchase_receipt_items","sales_invoices","invoice_items","payments","inventory_transactions","audit_logs"))
            counts.put(t,rows(t));
        counts.put("stock",db.jdbc.queryForList("SELECT id,quantity FROM medicine_batches ORDER BY id"));
        return counts;
    }
    @Test void reviewerCanInspectButCannotMutate()throws Exception{
        var admin=login(ADMIN,PASSWORD);long med=medicine(admin,false),sup=supplier(admin);
        receive(admin,sup,received(med,"REVIEW",5,10,40));
        var q=json(send(admin,"/api/billing/quote",quote(med,1),200));
        long id=json(send(admin,"/api/invoices",checkout(med,1,q.get("total").decimalValue(),UUID.randomUUID().toString()),200)).get("header").get("id").asLong();
        var r=login(REVIEWER,REVIEWER_PASS);
        var before=snapshot();
        send(r,"/api/medicines",Map.of("sku","REVIEWER-VALID","name","QA denied","category","QA","manufacturer","QA","composition","","unit","unit","minimumStock",0,"taxRate",0),403);
        send(r,"/api/invoices",checkout(med,1,q.get("total").decimalValue(),UUID.randomUUID().toString()),403);
        mvc.perform(get("/api/auth/me").session(r.session())).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("REVIEWER")).andExpect(jsonPath("$.passwordHash").doesNotExist());
        for(String path:List.of("/dashboard","/medicines","/batches","/inventory/transactions","/suppliers","/purchases","/invoices","/invoices/"+id,"/invoices/"+id+"/pdf","/reports?from="+db.today()+"&to="+db.today()))
            mvc.perform(get("/api"+path).session(r.session())).andExpect(status().isOk());
        for(String path:List.of("/medicines","/suppliers","/purchases","/billing/quote","/invoices","/admin/users","/invoices/"+id+"/cancel","/returns","/settings"))
            send(r,"/api"+path,Map.of(),403);
        for(String path:List.of("/medicines/"+med,"/suppliers/"+sup,"/invoices/"+id,"/batches/1","/admin/users/1","/settings"))
            mvc.perform(put("/api"+path).session(r.session()).header(r.header(),r.token()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
        for(String path:List.of("/medicines/"+med,"/inventory/transactions/1","/invoices/"+id,"/suppliers/"+sup,"/admin/users/1"))
            mvc.perform(delete("/api"+path).session(r.session()).header(r.header(),r.token())).andExpect(status().isForbidden());
        mvc.perform(patch("/api/medicines/"+med).session(r.session()).header(r.header(),r.token()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
        for(String path:List.of("/admin/users","/admin/audit","/settings"))mvc.perform(get("/api"+path).session(r.session())).andExpect(status().isForbidden());
        var ex=assertThrows(ApiException.class,()->billing.checkout(new BillingService.CheckoutInput(List.of(new BillingService.Item(med,1)),BigDecimal.ZERO,"QA","CASH",UUID.randomUUID().toString(),BigDecimal.ONE),REVIEWER));
        assertEquals(403,ex.status.value());assertEquals(before,snapshot());
        mvc.perform(post("/api/auth/logout").session(r.session()).header(r.header(),r.token())).andExpect(status().isNoContent());
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
    }
    @Test void validationAndDuplicateRequestsPreserveData()throws Exception{
        var s=login(ADMIN,PASSWORD);long med=medicine(s,false),sup=supplier(s);
        var m=new LinkedHashMap<String,Object>();m.putAll(Map.of("sku",db.one("SELECT sku FROM medicines WHERE id=?",med).get("sku"),"name","Duplicate","category","QA supplies","manufacturer","QA","composition","","unit","unit","minimumStock",2,"taxRate",12));
        send(s,"/api/medicines",m,409);
        var before=snapshot();
        send(s,"/api/medicines",Map.of(),400);m.put("sku","QA-"+random());m.put("minimumStock",-1);send(s,"/api/medicines",m,400);
        send(s,"/api/suppliers",Map.of("name","QA","contact","","address","","email","not-email"),400);
        send(s,"/api/purchases",Map.of("supplierId",sup,"referenceNo","X"+random(),"items",List.of(received(med,"NEG",-2,10,40))),400);
        send(s,"/api/purchases",Map.of("supplierId",sup,"referenceNo","X"+random(),"items",List.of(received(med,"EXPIRED",2,10,0))),400);
        send(s,"/api/purchases",Map.of("supplierId",Long.MAX_VALUE,"referenceNo","X"+random(),"items",List.of(received(med,"UNKNOWN",2,10,10))),404);
        send(s,"/api/billing/quote",quote(med,-1),400);
        var sale=checkout(med,1,BigDecimal.ONE,UUID.randomUUID().toString());sale.put("customerName"," ");send(s,"/api/invoices",sale,400);
        sale.put("customerName","X".repeat(181));send(s,"/api/invoices",sale,400);
        sale.put("customerName","QA");sale.put("paymentMethod","INVALID");send(s,"/api/invoices",sale,400);
        mvc.perform(get("/api/reports").session(s.session())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/reports").param("from",db.today().toString()).param("to",db.today().minusDays(1).toString()).session(s.session())).andExpect(status().isBadRequest());
        assertEquals(before,snapshot());
        var receipt=Map.of("supplierId",sup,"referenceNo","QA-"+random(),"items",List.of(received(med,"DUP",2,10,90)));
        send(s,"/api/purchases",receipt,201);before=snapshot();send(s,"/api/purchases",receipt,409);assertEquals(before,snapshot());
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->db.jdbc.update("UPDATE medicine_batches SET quantity=-1 WHERE medicine_id=?",med));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->db.jdbc.update("INSERT INTO medicine_batches(medicine_id,batch_number,manufactured_on,expires_on,purchase_price,selling_price,quantity) VALUES (?,?,?,?,?,?,?)",Long.MAX_VALUE,"FK",db.today().minusDays(1),db.today().plusDays(1),1,1,1));
        assertEquals(2,quantity(med,"DUP"));
    }
    @Test void expiryBoundarySupplierAuditAndReportTotals()throws Exception{
        var s=login(ADMIN,PASSWORD);long med=medicine(s,false),sup=supplier(s);
        var contact=Map.of("name","QA updated supplier","contact","Test line","email","supplier@example.invalid","address","Synthetic");
        mvc.perform(put("/api/suppliers/"+sup).session(s.session()).header(s.header(),s.token()).contentType("application/json").content(mapper.writeValueAsString(contact))).andExpect(status().isOk());
        assertEquals("QA updated supplier",db.one("SELECT name FROM suppliers WHERE id=?",sup).get("name"));
        assertEquals(1,db.jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action='SUPPLIER_UPDATED' AND entity_id=? AND user_id=? AND created_at IS NOT NULL",Integer.class,sup,db.userId(ADMIN)));
        receive(s,sup,received(med,"90",2,10,90),received(med,"91",1,10,91));
        db.jdbc.update("INSERT INTO medicine_batches(medicine_id,batch_number,manufactured_on,expires_on,purchase_price,selling_price,quantity) VALUES (?,?,?,?,?,?,?)",med,"TODAY",db.today().minusDays(1),db.today(),5,10,4);
        var batch=json(mvc.perform(get("/api/batches").session(s.session())).andExpect(status().isOk()).andReturn());
        var statuses=new HashMap<String,String>();for(var b:batch)if(b.get("medicine_id").asLong()==med)statuses.put(b.get("batch_number").asText(),b.get("expiry_status").asText());
        assertEquals(Map.of("90","NEAR_EXPIRY","91","VALID","TODAY","EXPIRED"),statuses);
        var q=json(send(s,"/api/billing/quote",quote(med,1),200));send(s,"/api/invoices",checkout(med,1,q.get("total").decimalValue(),UUID.randomUUID().toString()),200);
        var d=json(mvc.perform(get("/api/dashboard").session(s.session())).andExpect(status().isOk()).andReturn());
        var report=json(mvc.perform(get("/api/reports").param("from",db.today().toString()).param("to",db.today().toString()).session(s.session())).andExpect(status().isOk()).andReturn());
        var total=db.jdbc.queryForObject("SELECT COALESCE(SUM(total),0) FROM sales_invoices WHERE created_at>=? AND created_at<?",BigDecimal.class,db.today().atStartOfDay(),db.today().plusDays(1).atStartOfDay());
        assertEquals(0,total.compareTo(d.get("todaySales").decimalValue()));assertEquals(0,total.compareTo(report.get("totalSales").decimalValue()));
        var month=db.jdbc.queryForObject("SELECT COALESCE(SUM(total),0) FROM sales_invoices WHERE created_at>=? AND created_at<?",BigDecimal.class,db.today().withDayOfMonth(1).atStartOfDay(),db.today().withDayOfMonth(1).plusMonths(1).atStartOfDay());
        assertEquals(0,month.compareTo(d.get("monthlyRevenue").decimalValue()));
        assertTrue(java.util.stream.StreamSupport.stream(report.get("lowStock").spliterator(),false).anyMatch(m->m.get("id").asLong()==med));
        assertTrue(java.util.stream.StreamSupport.stream(report.get("expiry").spliterator(),false).anyMatch(m->m.get("medicine_id").asLong()==med&&m.get("batch_number").asText().equals("TODAY")));
        mvc.perform(get("/api/admin/audit").session(s.session())).andExpect(status().isOk()).andExpect(jsonPath("$[0].actor_name").exists()).andExpect(jsonPath("$[0].created_at").exists());
    }
    @Test void hostileInputPasswordHashAndAuthenticationThrottle()throws Exception{
        var s=login(ADMIN,PASSWORD);
        String hash=db.jdbc.queryForObject("SELECT password_hash FROM app_users WHERE email=?",String.class,REVIEWER);
        assertTrue(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().matches(REVIEWER_PASS,hash));
        assertNotEquals(REVIEWER_PASS,hash);
        var result=mvc.perform(get("/api/admin/users").session(s.session())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertFalse(result.contains(hash));assertFalse(result.contains(REVIEWER_PASS));assertFalse(result.contains("password"));
        var t=token(null);send(t,"/api/auth/login",Map.of("email","x' OR '1'='1","password","x"),400);
        String malicious="QA-' OR '1'='1-"+random(),html="<img src=x onerror=alert(1)>";
        long med=json(send(s,"/api/medicines",Map.of("sku",malicious,"name",html,"category","QA","manufacturer","QA","composition","","unit","unit","minimumStock",0,"taxRate",0),201)).get("id").asLong();
        assertEquals(malicious,db.one("SELECT sku FROM medicines WHERE id=?",med).get("sku"));assertEquals(html,db.one("SELECT name FROM medicines WHERE id=?",med).get("name"));
        String email="unknown-"+random()+"@medchain.invalid";
        for(int i=0;i<5;i++)send(t,"/api/auth/login",Map.of("email",email,"password","wrong"),401);
        send(t,"/api/auth/login",Map.of("email",email,"password","wrong"),429);
    }
    @Test void unsupportedCancellationAndReturnDoNotChangeRecords()throws Exception{
        var s=login(ADMIN,PASSWORD);var before=snapshot();
        send(s,"/api/invoices/1/cancel",Map.of(),403);send(s,"/api/returns",Map.of(),403);
        assertEquals(before,snapshot());
    }
}
