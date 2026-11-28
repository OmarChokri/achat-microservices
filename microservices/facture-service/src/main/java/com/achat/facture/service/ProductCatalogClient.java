package com.achat.facture.service;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.math.BigDecimal;

@FeignClient(name = "product-service" , url = "http://localhost:9999" )
public interface ProductCatalogClient {
    @GetMapping("/api/products/{id}")
    ProductCatalogResponse findById(@PathVariable("id") String id);

    record ProductCatalogResponse(String id, String name, BigDecimal price, String category) {
    }
}
