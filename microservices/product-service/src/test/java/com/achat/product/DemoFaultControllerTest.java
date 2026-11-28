package com.achat.product;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DemoFaultControllerTest {
    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new DemoFaultController())
            .build();

    @Test
    void acceptsTheNamedDelayQueryParameter() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/demo/faults/slow").param("delayMs", "0"))
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(content().string("Completed after 0 ms"));
    }
}
