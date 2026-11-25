package com.achat.facture.service;

import com.achat.facture.service.ProductCatalogClient.ProductCatalogResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductCatalogServiceTest {
    @Mock
    private ProductCatalogClient productCatalogClient;

    @InjectMocks
    private ProductCatalogService productCatalogService;

    @Test
    void acceptsAValidProductFromTheCatalog() {
        when(productCatalogClient.findById("p-1"))
                .thenReturn(new ProductCatalogResponse("p-1", "Laptop", new BigDecimal("1200.00"), "Electronics"));

        assertDoesNotThrow(() -> productCatalogService.validateProduct("p-1"));
    }

    @Test
    void rejectsAnInconsistentCatalogResponse() {
        when(productCatalogClient.findById("p-1"))
                .thenReturn(new ProductCatalogResponse("different-id", "Laptop", new BigDecimal("1200.00"), "Electronics"));

        assertThrows(
                ProductCatalogService.InvalidProductResponseException.class,
                () -> productCatalogService.validateProduct("p-1")
        );
    }

    @Test
    void mapsAnInvalidRemoteResponseToBadGateway() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> productCatalogService.fallback(
                        "p-1",
                        new ProductCatalogService.InvalidProductResponseException("p-1")
                )
        );

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
    }
}
