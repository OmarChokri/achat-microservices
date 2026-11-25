package com.achat.product;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api")
public class ProductController {
    private final ProductRepository productRepository;
    private final String instanceId;

    public ProductController(
            ProductRepository productRepository,
            @Value("${eureka.instance.instance-id:${spring.application.name}:${server.port}}") String instanceId
    ) {
        this.productRepository = productRepository;
        this.instanceId = instanceId;
    }

    @GetMapping("/products")
    @Retry(name = "productService", fallbackMethod = "fallbackProducts")
    @RateLimiter(name = "productService", fallbackMethod = "fallbackProducts")
    @CircuitBreaker(name = "productService", fallbackMethod = "fallbackProducts")
    @TimeLimiter(name = "productService", fallbackMethod = "fallbackProducts")
    public CompletableFuture<ResponseEntity<List<Product>>> getProducts() {
        return CompletableFuture.supplyAsync(() -> ResponseEntity.ok()
                .header("X-Service-Instance", instanceId)
                .body(productRepository.findAll()));
    }

    @GetMapping("/products/{id}")
    @Retry(name = "productService", fallbackMethod = "fallbackProduct")
    @RateLimiter(name = "productService", fallbackMethod = "fallbackProduct")
    @CircuitBreaker(name = "productService", fallbackMethod = "fallbackProduct")
    @TimeLimiter(name = "productService", fallbackMethod = "fallbackProduct")
    public CompletableFuture<ResponseEntity<Product>> getProductById(@PathVariable("id") String id) {
        return CompletableFuture.supplyAsync(() -> {
            Product product = productRepository.findById(id)
                    .orElseThrow(() -> new ProductNotFoundException(id));
            return ResponseEntity.ok()
                    .header("X-Service-Instance", instanceId)
                    .body(product);
        });
    }

    public CompletableFuture<ResponseEntity<List<Product>>> fallbackProducts(Throwable throwable) {
        return CompletableFuture.completedFuture(unavailable(rootCause(throwable)));
    }

    public CompletableFuture<ResponseEntity<Product>> fallbackProduct(String id, Throwable throwable) {
        Throwable cause = rootCause(throwable);
        if (cause instanceof ProductNotFoundException) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, cause.getMessage(), cause);
        }
        return CompletableFuture.completedFuture(unavailable(cause));
    }

    private <T> ResponseEntity<T> unavailable(Throwable throwable) {
        HttpStatus status = throwable instanceof io.github.resilience4j.ratelimiter.RequestNotPermitted
                ? HttpStatus.TOO_MANY_REQUESTS
                : HttpStatus.SERVICE_UNAVAILABLE;
        throw new ResponseStatusException(status, "Product service temporarily unavailable", throwable);
    }

    private Throwable rootCause(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause;
    }
}
