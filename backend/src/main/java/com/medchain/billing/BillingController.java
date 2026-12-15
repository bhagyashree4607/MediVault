package com.medchain.billing;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api")
public class BillingController {
    private final BillingService service; private final InvoicePdf pdf;
    public BillingController(BillingService service,InvoicePdf pdf){this.service=service;this.pdf=pdf;}
    @PostMapping("/billing/quote") BillingService.Quote quote(@Valid @RequestBody BillingService.QuoteInput r){return service.quote(r);}
    @PostMapping("/invoices") BillingService.Invoice checkout(@Valid @RequestBody BillingService.CheckoutInput r,Principal p){return service.checkout(r,p.getName());}
    @GetMapping("/invoices") List<Map<String,Object>> list(){return service.list();}
    @GetMapping("/invoices/{id}") BillingService.Invoice invoice(@PathVariable long id){return service.invoice(id);}
    @GetMapping("/invoices/{id}/pdf") ResponseEntity<byte[]> pdf(@PathVariable long id)throws java.io.IOException{
        var inv=service.invoice(id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION,"inline; filename=\"invoice-"+id+".pdf\"").body(pdf.generate(inv));
    }
}
