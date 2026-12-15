package com.medchain.supplier;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api")
public class SupplierController {
    private final SupplierService service;
    public SupplierController(SupplierService service){this.service=service;}
    @GetMapping("/suppliers") List<Map<String,Object>> list(){return service.list();}
    @PostMapping("/suppliers") @ResponseStatus(HttpStatus.CREATED) Map<String,Long> create(@Valid @RequestBody SupplierService.SupplierInput r,Principal p){return Map.of("id",service.save(null,r,p.getName()));}
    @PutMapping("/suppliers/{id}") Map<String,Long> update(@PathVariable long id,@Valid @RequestBody SupplierService.SupplierInput r,Principal p){return Map.of("id",service.save(id,r,p.getName()));}
    @GetMapping("/purchases") List<Map<String,Object>> receipts(){return service.receipts();}
    @PostMapping("/purchases") @ResponseStatus(HttpStatus.CREATED) Map<String,Long> receive(@Valid @RequestBody SupplierService.ReceiptInput r,Principal p){return Map.of("id",service.receive(r,p.getName()));}
}
