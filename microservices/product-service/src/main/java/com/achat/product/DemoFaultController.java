package com.achat.product;

import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/demo/faults")
@ConditionalOnProperty(name = "demo.faults.enabled", havingValue = "true")
public class DemoFaultController {

    @GetMapping("/slow")
    @TimeLimiter(name = "productService", fallbackMethod = "slowFallback")
    public CompletableFuture<ResponseEntity<String>> slow(
            @RequestParam(name = "delayMs", defaultValue = "6000") long delayMs
    ) {
        if (delayMs < 0 || delayMs > 10000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "delayMs must be between 0 and 10000");
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Demo request interrupted", exception);
            }
            return ResponseEntity.ok("Completed after " + delayMs + " ms");
        });
    }

    public CompletableFuture<ResponseEntity<String>> slowFallback(long delayMs, Throwable throwable) {
        return CompletableFuture.completedFuture(ResponseEntity
                .status(HttpStatus.GATEWAY_TIMEOUT)
                .body("Timed out after the configured 5 second limit"));
    }
}
