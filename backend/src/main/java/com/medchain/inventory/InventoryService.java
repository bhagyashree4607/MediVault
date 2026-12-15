package com.medchain.inventory;

import com.medchain.common.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {
    public record MedicineInput(@NotBlank @Size(max=64) String sku,@NotBlank @Size(max=180) String name,
        @NotBlank @Size(max=100) String category,@NotBlank @Size(max=180) String manufacturer,
        @NotNull @Size(max=500) String composition,@NotBlank @Size(max=40) String unit,
        @NotNull @Min(0) @Max(100000000) Integer minimumStock,
        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer=3,fraction=2) BigDecimal taxRate,
        boolean prescriptionRequired){}
    private final Db db;
    public InventoryService(Db db){this.db=db;}
    public List<Map<String,Object>> medicines(){
        return db.jdbc.queryForList("""
          SELECT m.id,m.sku,m.name,c.name AS category,m.manufacturer,m.composition,m.unit,m.minimum_stock,m.tax_rate,
          m.prescription_required,m.active,
          COALESCE(SUM(CASE WHEN b.status='SELLABLE' AND b.expires_on>? THEN b.quantity ELSE 0 END),0) AS available_stock,
          COALESCE(SUM(b.quantity),0) AS total_stock
          FROM medicines m JOIN medicine_categories c ON c.id=m.category_id
          LEFT JOIN medicine_batches b ON b.medicine_id=m.id
          WHERE m.active=TRUE
          GROUP BY m.id,m.sku,m.name,c.name,m.manufacturer,m.composition,m.unit,m.minimum_stock,m.tax_rate,m.prescription_required,m.active
          ORDER BY m.name,m.id
          """,db.today());
    }
    public List<Map<String,Object>> batches(){
        return db.jdbc.queryForList("""
          SELECT b.*,m.name AS medicine_name,m.sku,m.active AS medicine_active,s.name AS category,
          CASE WHEN b.status='QUARANTINED' THEN 'QUARANTINED' WHEN b.expires_on<=? THEN 'EXPIRED'
          WHEN b.expires_on<=? THEN 'NEAR_EXPIRY' ELSE 'VALID' END AS expiry_status
          FROM medicine_batches b JOIN medicines m ON m.id=b.medicine_id JOIN medicine_categories s ON s.id=m.category_id
          ORDER BY b.expires_on,b.id
          """,db.today(),db.today().plusDays(90));
    }
    private long category(String name){
        var rows=db.jdbc.queryForList("SELECT id FROM medicine_categories WHERE name=?",name.strip());
        return rows.isEmpty()?db.insert("INSERT INTO medicine_categories(name) VALUES (?)",name.strip()):((Number)rows.getFirst().get("id")).longValue();
    }
    @Transactional
    public long save(Long id,MedicineInput r,String actor){
        long operator=db.operatorId(actor);db.lockStock(); long cat=category(r.category()); long result;
        if(id==null){
            result=db.insert("""
                INSERT INTO medicines(sku,name,category_id,manufacturer,composition,unit,minimum_stock,tax_rate,prescription_required)
                VALUES (?,?,?,?,?,?,?,?,?)
                """,r.sku().strip(),r.name().strip(),cat,r.manufacturer().strip(),r.composition().strip(),r.unit().strip(),r.minimumStock(),r.taxRate(),r.prescriptionRequired());
        }else{
            var current=db.one("SELECT unit FROM medicines WHERE id=? AND active=TRUE",id);
            if(!r.unit().strip().equals(current.get("unit")) && db.jdbc.queryForObject("SELECT COUNT(*) FROM medicine_batches WHERE medicine_id=?",Long.class,id)>0)
                throw ApiException.conflict("Stock unit cannot change after batches exist");
            db.jdbc.update("""
                UPDATE medicines SET sku=?,name=?,category_id=?,manufacturer=?,composition=?,unit=?,minimum_stock=?,tax_rate=?,prescription_required=? WHERE id=?
                """,r.sku().strip(),r.name().strip(),cat,r.manufacturer().strip(),r.composition().strip(),r.unit().strip(),r.minimumStock(),r.taxRate(),r.prescriptionRequired(),id);
            result=id;
        }
        db.audit(operator,id==null?"MEDICINE_CREATED":"MEDICINE_UPDATED",result);
        return result;
    }
    @Transactional
    public void archive(long id,String actor){
        long operator=db.operatorId(actor);db.lockStock();
        db.one("SELECT id FROM medicines WHERE id=? AND active=TRUE",id);
        if(db.jdbc.queryForObject("SELECT COUNT(*) FROM medicine_batches WHERE medicine_id=? AND quantity>0",Long.class,id)>0)
            throw ApiException.conflict("Cannot archive medicine while any physical stock remains");
        db.jdbc.update("UPDATE medicines SET active=FALSE WHERE id=?",id);
        db.audit(operator,"MEDICINE_ARCHIVED",id);
    }
    public List<Map<String,Object>> transactions(){
        return db.jdbc.queryForList("""
            SELECT t.*,m.name AS medicine_name,b.batch_number,u.name AS performed_by_name
            FROM inventory_transactions t JOIN medicine_batches b ON b.id=t.batch_id
            JOIN medicines m ON m.id=b.medicine_id JOIN app_users u ON u.id=t.performed_by
            ORDER BY t.id DESC LIMIT 200
            """);
    }
}
