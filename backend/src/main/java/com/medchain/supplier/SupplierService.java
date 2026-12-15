package com.medchain.supplier;

import com.medchain.common.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Service
public class SupplierService {
    public record SupplierInput(@NotBlank @Size(max=180) String name,@NotNull @Size(max=100) String contact,
        @NotNull @Email @Size(max=190) String email,@NotNull @Size(max=500) String address){}
    public record ReceivedItem(@NotNull @Positive Long medicineId,@NotBlank @Size(max=80) String batchNumber,
        @NotNull LocalDate manufacturedOn,@NotNull LocalDate expiresOn,
        @NotNull @DecimalMin("0") @Digits(integer=10,fraction=2) BigDecimal purchasePrice,
        @NotNull @DecimalMin("0") @Digits(integer=10,fraction=2) BigDecimal sellingPrice,
        @NotNull @Min(1) @Max(1000000) Integer quantity){}
    public record ReceiptInput(@NotNull @Positive Long supplierId,@NotBlank @Size(max=100) String referenceNo,
        @NotEmpty @Size(max=100) List<@NotNull @Valid ReceivedItem> items){}
    private final Db db;
    public SupplierService(Db db){this.db=db;}
    public List<Map<String,Object>> list(){return db.jdbc.queryForList("SELECT * FROM suppliers ORDER BY name,id");}
    @Transactional public long save(Long id,SupplierInput r,String actor){
        long operator=db.operatorId(actor);long result;
        if(id==null) result=db.insert("INSERT INTO suppliers(name,contact,email,address) VALUES (?,?,?,?)",r.name().strip(),r.contact().strip(),r.email().strip(),r.address().strip());
        else{
            db.one("SELECT id FROM suppliers WHERE id=?",id);
            db.jdbc.update("UPDATE suppliers SET name=?,contact=?,email=?,address=? WHERE id=?",r.name().strip(),r.contact().strip(),r.email().strip(),r.address().strip(),id);
            result=id;
        }
        db.audit(operator,id==null?"SUPPLIER_CREATED":"SUPPLIER_UPDATED",result);return result;
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public long receive(ReceiptInput r,String actor){
        long user=db.operatorId(actor);db.lockStock();
        db.one("SELECT id FROM suppliers WHERE id=?",r.supplierId());
        BigDecimal total=BigDecimal.ZERO;
        for(var i:r.items()){
            if(i.manufacturedOn().isAfter(db.today()) || !i.expiresOn().isAfter(db.today()) || !i.expiresOn().isAfter(i.manufacturedOn()))
                throw ApiException.bad("Invalid manufacture/expiry dates; expired goods cannot be accepted");
            total=total.add(i.purchasePrice().multiply(BigDecimal.valueOf(i.quantity())));
        }
        if(total.compareTo(new BigDecimal("9999999999999999.99"))>0)throw ApiException.bad("Receipt total too large");
        long receipt=db.insert("INSERT INTO purchase_receipts(supplier_id,reference_no,received_at,received_by,total_cost) VALUES (?,?,?,?,?)",
            r.supplierId(),r.referenceNo().strip(),db.now(),user,total);
        for(var i:r.items()){
            db.one("SELECT id FROM medicines WHERE id=? AND active=TRUE",i.medicineId());
            var rows=db.jdbc.queryForList("SELECT * FROM medicine_batches WHERE medicine_id=? AND batch_number=?",i.medicineId(),i.batchNumber().strip());
            long batch;
            if(rows.isEmpty()){
                batch=db.insert("INSERT INTO medicine_batches(medicine_id,batch_number,manufactured_on,expires_on,purchase_price,selling_price,quantity) VALUES (?,?,?,?,?,?,?)",
                    i.medicineId(),i.batchNumber().strip(),i.manufacturedOn(),i.expiresOn(),i.purchasePrice(),i.sellingPrice(),i.quantity());
            }else{
                var b=rows.getFirst();
                if(!b.get("manufactured_on").toString().equals(i.manufacturedOn().toString()) ||
                   !b.get("expires_on").toString().equals(i.expiresOn().toString()) ||
                   ((BigDecimal)b.get("purchase_price")).compareTo(i.purchasePrice())!=0 ||
                   ((BigDecimal)b.get("selling_price")).compareTo(i.sellingPrice())!=0 ||
                   !"SELLABLE".equals(b.get("status")))
                    throw ApiException.conflict("Existing batch has different dates, prices or status");
                batch=((Number)b.get("id")).longValue();
                if(((Number)b.get("quantity")).longValue()+i.quantity()>Integer.MAX_VALUE)throw ApiException.bad("Batch quantity too large");
                db.jdbc.update("UPDATE medicine_batches SET quantity=quantity+? WHERE id=?",i.quantity(),batch);
            }
            db.jdbc.update("INSERT INTO purchase_receipt_items(receipt_id,batch_id,quantity,unit_cost) VALUES (?,?,?,?)",receipt,batch,i.quantity(),i.purchasePrice());
            db.jdbc.update("INSERT INTO inventory_transactions(batch_id,movement,quantity_change,receipt_id,performed_by,created_at) VALUES (?,'PURCHASE',?,?,?,?)",
                batch,i.quantity(),receipt,user,db.now());
        }
        db.audit(user,"PURCHASE_RECEIVED",receipt);
        return receipt;
    }
    public List<Map<String,Object>> receipts(){
        return db.jdbc.queryForList("SELECT r.*,s.name AS supplier_name FROM purchase_receipts r JOIN suppliers s ON s.id=r.supplier_id ORDER BY r.id DESC");
    }
}
