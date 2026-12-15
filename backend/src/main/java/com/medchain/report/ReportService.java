package com.medchain.report;

import com.medchain.common.Db;
import com.medchain.inventory.InventoryService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private final Db db;private final InventoryService inventory;
    public ReportService(Db db,InventoryService inventory){this.db=db;this.inventory=inventory;}
    private BigDecimal sales(LocalDate start,LocalDate end){
        return db.jdbc.queryForObject("SELECT COALESCE(SUM(total),0) FROM sales_invoices WHERE created_at>=? AND created_at<?",BigDecimal.class,start.atStartOfDay(),end.atStartOfDay());
    }
    @Transactional(readOnly=true)
    public Map<String,Object> dashboard(){
        var today=db.today();var medicines=inventory.medicines();var batches=inventory.batches();
        long available=medicines.stream().mapToLong(m->((Number)m.get("available_stock")).longValue()).sum();
        long low=medicines.stream().filter(m->((Number)m.get("available_stock")).longValue()<=((Number)m.get("minimum_stock")).longValue()).count();
        long near=batches.stream().filter(b->"NEAR_EXPIRY".equals(b.get("expiry_status"))&&((Number)b.get("quantity")).intValue()>0).count();
        long expired=batches.stream().filter(b->"EXPIRED".equals(b.get("expiry_status"))&&((Number)b.get("quantity")).intValue()>0).count();
        BigDecimal valuation=db.jdbc.queryForObject("SELECT COALESCE(SUM(quantity*purchase_price),0) FROM medicine_batches WHERE status='SELLABLE' AND expires_on>?",BigDecimal.class,today);
        var chart=new ArrayList<Map<String,Object>>();
        for(int i=6;i>=0;i--){var d=today.minusDays(i);chart.add(Map.of("date",d.toString(),"sales",sales(d,d.plusDays(1))));}
        var out=new LinkedHashMap<String,Object>();
        out.put("medicineCount",medicines.size());out.put("availableStock",available);out.put("lowStockCount",low);out.put("nearExpiryCount",near);
        out.put("expiredBatchCount",expired);out.put("inventoryValue",valuation);out.put("todaySales",sales(today,today.plusDays(1)));
        out.put("monthlyRevenue",sales(today.withDayOfMonth(1),today.withDayOfMonth(1).plusMonths(1)));
        out.put("invoiceCount",db.jdbc.queryForObject("SELECT COUNT(*) FROM sales_invoices",Long.class));
        out.put("salesTrend",chart);
        out.put("recentInvoices",db.jdbc.queryForList("SELECT id,invoice_number,customer_name,created_at,total FROM sales_invoices ORDER BY id DESC LIMIT 8"));
        return out;
    }
    @Transactional(readOnly=true)
    public Map<String,Object> reports(LocalDate from,LocalDate to){
        if(to.isBefore(from)||to.isAfter(from.plusDays(366)))throw com.medchain.common.ApiException.bad("Date range must be within 367 days");
        var medicines=inventory.medicines();var batches=inventory.batches();
        return Map.of("totalSales",sales(from,to.plusDays(1)),
            "salesByDay",db.jdbc.queryForList("SELECT CAST(created_at AS DATE) AS sale_date,COUNT(*) AS invoices,SUM(total) AS revenue FROM sales_invoices WHERE created_at>=? AND created_at<? GROUP BY CAST(created_at AS DATE) ORDER BY sale_date",from.atStartOfDay(),to.plusDays(1).atStartOfDay()),
            "inventory",medicines,"lowStock",medicines.stream().filter(m->((Number)m.get("available_stock")).longValue()<=((Number)m.get("minimum_stock")).longValue()).toList(),
            "expiry",batches.stream().filter(b->List.of("NEAR_EXPIRY","EXPIRED","QUARANTINED").contains(b.get("expiry_status"))&&((Number)b.get("quantity")).intValue()>0).toList());
    }
}
