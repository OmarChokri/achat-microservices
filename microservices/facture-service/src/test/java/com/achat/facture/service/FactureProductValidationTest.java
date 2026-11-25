package com.achat.facture.service;

import com.achat.facture.api.DetailFactureRequest;
import com.achat.facture.api.FactureRequest;
import com.achat.facture.domain.Facture;
import com.achat.facture.repository.FactureRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FactureProductValidationTest {
    @Mock
    private FactureRepository factureRepository;

    @Mock
    private ProductCatalogService productCatalogService;

    @InjectMocks
    private FactureService factureService;

    @Test
    void validatesProductBeforePersistingAnInvoice() {
        FactureRequest request = request();
        when(factureRepository.save(any(Facture.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        factureService.create(request);

        verify(productCatalogService).validateProduct("p-1");
        verify(factureRepository).save(any(Facture.class));
    }

    @Test
    void doesNotPersistAnInvoiceWhenProductValidationFails() {
        FactureRequest request = request();
        org.mockito.Mockito.doThrow(new ResponseStatusException(
                org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                "Product catalog unavailable"
        )).when(productCatalogService).validateProduct("p-1");

        assertThrows(ResponseStatusException.class, () -> factureService.create(request));

        verify(factureRepository, never()).save(any(Facture.class));
    }

    private FactureRequest request() {
        return new FactureRequest(
                42L,
                List.of(new DetailFactureRequest("p-1", 2, new BigDecimal("12.50"), 0))
        );
    }
}
