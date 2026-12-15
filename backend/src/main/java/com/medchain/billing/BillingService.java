package com.medchain.billing;

import com.medchain.common.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class BillingService {
    public record Item(@NotNull @Positive Long medicineId,@NotNull @Min(1) @Max(100000) Integer quantity){}
    public record QuoteInput(@NotEmpty @Size(max=100) List<@NotNull @Valid Item> items,
        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer=3,fraction=2) BigDecimal discountRate){}
    public record CheckoutInput(@NotEmpty @Size(max=100) List<@NotNull @Valid Item> items,
        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer=3,fraction=2) BigDecimal discountRate,
        @NotBlank @Size(max=180) String customerName,@NotNull @Pattern(regexp="CASH|UPI|CARD") String paymentMethod,
        @NotBlank @Pattern(regexp="[a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12}") String requestKey,
        @NotNull @DecimalMin("0") @Digits(integer=16,fraction=2) BigDecimal expectedTotal){}
    public record Line(long medicineId,long batchId,String medicineName,String batchNumber,int quantity,
        BigDecimal unitPrice,BigDecimal unitCost,BigDecimal taxRate,BigDecimal subtotal,BigDecimal discount,BigDecimal tax,BigDecimal total){}
    public record Quote(List<Line> lines,BigDecimal subtotal,BigDecimal discount,BigDecimal tax,BigDecimal total){}
    public record Invoice(Map<String,Object> header,List<Map<String,Object>> items,Map<String,Object> payment){}
    private final Db db;
    public BillingService(Db db){this.db=db;}
    private SortedMap<Long,Integer> aggregate(List<Item> items){
        var result=new TreeMap<Long,Integer>();
        for(var i:items){
            int sum=result.merge(i.medicineId(),i.quantity(),Integer::sum);
            if(sum>100000)throw ApiException.bad("Quantity limit exceeded");
        }
        return result;
    }
    private Quote calculate(List<Item> items,BigDecimal discountRate){
        var lines=new ArrayList<Line>(); BigDecimal subtotal=BigDecimal.ZERO,discount=BigDecimal.ZERO,tax=BigDecimal.ZERO,total=BigDecimal.ZERO;
        for(var item:aggregate(items).entrySet()){
            var m=db.one("SELECT * FROM medicines WHERE id=? AND active=TRUE",item.getKey());
            if(Boolean.TRUE.equals(m.get("prescription_required")))throw ApiException.conflict("Prescription-required medicine blocked: "+m.get("name"));
            int remaining=item.getValue();
            var batches=db.jdbc.queryForList("""
              SELECT * FROM medicine_batches WHERE medicine_id=? AND status='SELLABLE' AND quantity>0 AND expires_on>?
              ORDER BY expires_on,id
              """,item.getKey(),db.today());
            for(var b:batches){
                int qty=Math.min(remaining,((Number)b.get("quantity")).intValue());
                if(qty==0)continue;
                var price=(BigDecimal)b.get("selling_price");
                var rate=(BigDecimal)m.get("tax_rate");
                var a=BillingMath.calculate(price,qty,discountRate,rate);
                lines.add(new Line(item.getKey(),((Number)b.get("id")).longValue(),m.get("name").toString(),b.get("batch_number").toString(),qty,
                    price,(BigDecimal)b.get("purchase_price"),rate,a.subtotal(),a.discount(),a.tax(),a.total()));
                subtotal=subtotal.add(a.subtotal());discount=discount.add(a.discount());tax=tax.add(a.tax());total=total.add(a.total());
                remaining-=qty;if(remaining==0)break;
            }
            if(remaining>0)throw ApiException.conflict("Insufficient eligible stock for "+m.get("name"));
        }
        if(total.compareTo(new BigDecimal("9999999999999999.99"))>0 || subtotal.compareTo(new BigDecimal("9999999999999999.99"))>0)
            throw ApiException.bad("Invoice total too large");
        return new Quote(List.copyOf(lines),BillingMath.money(subtotal),BillingMath.money(discount),BillingMath.money(tax),BillingMath.money(total));
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Quote quote(QuoteInput input){return calculate(input.items(),input.discountRate());}
    private String fingerprint(CheckoutInput r,long user){
        try{
            String s=user+"|"+aggregate(r.items())+"|"+r.discountRate().stripTrailingZeros().toPlainString()+"|"+r.customerName().strip()+"|"+r.paymentMethod()+"|"+r.expectedTotal().stripTrailingZeros().toPlainString();
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Invoice checkout(CheckoutInput r,String actor){
        long user=db.operatorId(actor);db.lockStock();String key=r.requestKey().toLowerCase(Locale.ROOT);String hash=fingerprint(r,user);
        var existing=db.jdbc.queryForList("SELECT id,request_hash FROM sales_invoices WHERE request_key=?",key);
        if(!existing.isEmpty()){
            var saved=existing.getFirst();
            if(!hash.equals(saved.get("request_hash")))throw ApiException.conflict("Checkout key already used for a different request");
            return invoice(((Number)saved.get("id")).longValue());
        }
        var q=calculate(r.items(),r.discountRate());
        if(q.total().compareTo(r.expectedTotal())!=0)throw ApiException.conflict("Price or stock allocation changed. Refresh quote and review total.");
        String number="MC-"+UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        long id=db.insert("""
          INSERT INTO sales_invoices(invoice_number,request_key,request_hash,customer_name,created_at,created_by,subtotal,discount,tax,total,discount_rate)
          VALUES (?,?,?,?,?,?,?,?,?,?,?)
          """,number,key,hash,r.customerName().strip(),db.now(),user,q.subtotal(),q.discount(),q.tax(),q.total(),r.discountRate());
        for(Line l:q.lines()){
            int changed=db.jdbc.update("UPDATE medicine_batches SET quantity=quantity-? WHERE id=? AND quantity>=? AND status='SELLABLE' AND expires_on>?",
                l.quantity(),l.batchId(),l.quantity(),db.today());
            if(changed!=1)throw ApiException.conflict("Stock changed during checkout");
            db.jdbc.update("""
              INSERT INTO invoice_items(invoice_id,medicine_id,batch_id,medicine_name,batch_number,quantity,unit_price,unit_cost,tax_rate,subtotal,discount,tax,total)
              VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
              """,id,l.medicineId(),l.batchId(),l.medicineName(),l.batchNumber(),l.quantity(),l.unitPrice(),l.unitCost(),l.taxRate(),l.subtotal(),l.discount(),l.tax(),l.total());
            db.jdbc.update("INSERT INTO inventory_transactions(batch_id,movement,quantity_change,invoice_id,performed_by,created_at) VALUES (?,'SALE',?,?,?,?)",
                l.batchId(),-l.quantity(),id,user,db.now());
        }
        db.jdbc.update("INSERT INTO payments(invoice_id,method,amount,recorded_at) VALUES (?,?,?,?)",id,r.paymentMethod(),q.total(),db.now());
        db.audit(user,"INVOICE_CREATED",id);
        return invoice(id);
    }
    public Invoice invoice(long id){
        var header=db.one("""
            SELECT i.id,i.invoice_number,i.customer_name,i.created_at,i.subtotal,i.discount,i.tax,i.total,i.discount_rate,u.name AS created_by_name
            FROM sales_invoices i JOIN app_users u ON u.id=i.created_by WHERE i.id=?
            """,id);
        return new Invoice(header,db.jdbc.queryForList("SELECT * FROM invoice_items WHERE invoice_id=? ORDER BY id",id),
            db.one("SELECT method,amount,recorded_at FROM payments WHERE invoice_id=?",id));
    }
    public List<Map<String,Object>> list(){
        return db.jdbc.queryForList("""
           SELECT i.id,i.invoice_number,i.customer_name,i.created_at,i.total,p.method
           FROM sales_invoices i JOIN payments p ON p.invoice_id=i.id ORDER BY i.id DESC LIMIT 500
           """);
    }
}
