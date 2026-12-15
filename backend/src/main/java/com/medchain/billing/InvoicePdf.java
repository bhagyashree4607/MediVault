package com.medchain.billing;

import java.io.*;
import java.util.Map;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import org.springframework.stereotype.Component;

@Component
public class InvoicePdf {
    // Standard PDF fonts are Latin-only. Replace unsupported glyphs rather than fail PDF generation.
    private String safe(Object value){return String.valueOf(value).replaceAll("[^\\x20-\\x7E]","?");}
    private void text(PDPageContentStream s,int x,int y,int size,String value,boolean bold)throws IOException{
        s.beginText();s.setFont(new PDType1Font(bold?Standard14Fonts.FontName.HELVETICA_BOLD:Standard14Fonts.FontName.HELVETICA),size);
        s.newLineAtOffset(x,y);s.showText(value);s.endText();
    }
    private String shorten(Object v,int max){String s=safe(v);return s.length()>max?s.substring(0,max-3)+"...":s;}
    public byte[] generate(BillingService.Invoice invoice)throws IOException{
        try(var doc=new PDDocument();var bytes=new ByteArrayOutputStream()){
            int start=0;var items=invoice.items();Map<String,Object> h=invoice.header();
            do{
                var page=new PDPage(PDRectangle.A4);doc.addPage(page);
                try(var s=new PDPageContentStream(doc,page)){
                    s.setNonStrokingColor(15/255f,118/255f,110/255f);s.addRect(0,790,595,52);s.fill();
                    s.setNonStrokingColor(1f,1f,1f);text(s,40,810,22,"MedChain",true);
                    s.setNonStrokingColor(0f,0f,0f);
                    text(s,40,760,15,"Sales invoice",true);text(s,40,742,10,safe(h.get("invoice_number")),false);
                    text(s,40,724,10,"Customer: "+shorten(h.get("customer_name"),70),false);
                    text(s,40,708,10,"Date: "+safe(h.get("created_at"))+"  |  Payment: "+safe(invoice.payment().get("method")),false);
                    text(s,40,681,10,"Medicine / batch",true);text(s,285,681,10,"Qty",true);text(s,335,681,10,"Unit INR",true);text(s,450,681,10,"Total INR",true);
                    int y=660;
                    while(start<items.size() && y>=150){
                        var i=items.get(start++);
                        text(s,40,y,10,shorten(i.get("medicine_name"),39),true);
                        text(s,40,y-12,8,"Batch "+shorten(i.get("batch_number"),45)+" | Tax "+safe(i.get("tax_rate"))+"%",false);
                        text(s,285,y,10,safe(i.get("quantity")),false);text(s,335,y,10,safe(i.get("unit_price")),false);text(s,450,y,10,safe(i.get("total")),false);
                        y-=31;
                    }
                    if(start==items.size()){
                        text(s,330,115,10,"Subtotal: INR "+safe(h.get("subtotal")),false);
                        text(s,330,100,10,"Discount: INR "+safe(h.get("discount")),false);
                        text(s,330,85,10,"Tax: INR "+safe(h.get("tax")),false);
                        text(s,330,65,13,"Total: INR "+safe(h.get("total")),true);
                    }else text(s,40,75,10,"Continued on next page",false);
                    text(s,40,35,9,"MedChain MVP | Operational sales record, not a certified tax invoice.",false);
                }
            }while(start<items.size());
            doc.save(bytes);return bytes.toByteArray();
        }
    }
}
