package com.medchain.inventory;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api")
public class InventoryController {
    private final InventoryService service;
    public InventoryController(InventoryService service){this.service=service;}
    @GetMapping("/medicines") List<Map<String,Object>> medicines(){return service.medicines();}
    @PostMapping("/medicines") @ResponseStatus(HttpStatus.CREATED) Map<String,Long> create(@Valid @RequestBody InventoryService.MedicineInput r,Principal p){return Map.of("id",service.save(null,r,p.getName()));}
    @PutMapping("/medicines/{id}") Map<String,Long> update(@PathVariable long id,@Valid @RequestBody InventoryService.MedicineInput r,Principal p){return Map.of("id",service.save(id,r,p.getName()));}
    @DeleteMapping("/medicines/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) void archive(@PathVariable long id,Principal p){service.archive(id,p.getName());}
    @GetMapping("/batches") List<Map<String,Object>> batches(){return service.batches();}
    @GetMapping("/inventory/transactions") List<Map<String,Object>> transactions(){return service.transactions();}
}
