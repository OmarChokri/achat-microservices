package com.achat.facture.service;

import com.achat.facture.service.ProductCatalogClient.ProductCatalogResponse;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductCatalogService {
    private final ProductCatalogClient productCatalogClient;

    public ProductCatalogService(ProductCatalogClient productCatalogClient) {
        this.productCatalogClient = productCatalogClient;
    }

    @Retry(name = "productCatalog", fallbackMethod = "fallback")
    @CircuitBreaker(name = "productCatalog", fallbackMethod = "fallback")
    public void validateProduct(String productId) {
        ProductCatalogResponse product;
        try {
            product = productCatalogClient.findById(productId);
        } catch (FeignException.NotFound exception) {
            throw new UnknownProductException(productId, exception);
        }

        if (product == null || !productId.equals(product.id()) || product.price() == null) {
            throw new InvalidProductResponseException(productId);
        }
    }

    public void fallback(String productId, Throwable throwable) {
        if (throwable instanceof UnknownProductException) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, throwable.getMessage(), throwable);
        }
        if (throwable instanceof InvalidProductResponseException) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, throwable.getMessage(), throwable);
        }
        throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Product catalog is temporarily unavailable",
                throwable
        );
    }

    static class UnknownProductException extends RuntimeException {
        UnknownProductException(String productId, Throwable cause) {
            super("Unknown product: " + productId, cause);
        }
    }

    static class InvalidProductResponseException extends RuntimeException {
        InvalidProductResponseException(String productId) {
            super("Product catalog returned invalid data for: " + productId);
        }
    }
}
