package lk.ousl.flashsale.customer.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import lk.ousl.flashsale.customer.dto.CustomerRequest;
import lk.ousl.flashsale.customer.dto.CustomerResponse;
import lk.ousl.flashsale.customer.service.CustomerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerService service;

    @Test
    void listAndGetCustomer() throws Exception {
        CustomerResponse sample = new CustomerResponse(
                1L, "Nimali", "nimali@example.com", "+94771234567", "Colombo 07");
        when(service.getAll()).thenReturn(List.of(sample));
        when(service.getById(1L)).thenReturn(sample);

        mockMvc.perform(get("/api/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("nimali@example.com"));

        mockMvc.perform(get("/api/customers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nimali"));
    }

    @Test
    void createUpdateAndDeleteCustomer() throws Exception {
        CustomerResponse created = new CustomerResponse(
                1L, "Nimali", "nimali@example.com", "+94771234567", "Colombo 07");
        CustomerResponse updated = new CustomerResponse(
                1L, "Nimali P", "nimali@example.com", "+94770000000", "Kandy");

        when(service.create(any(CustomerRequest.class))).thenReturn(created);
        when(service.update(eq(1L), any(CustomerRequest.class))).thenReturn(updated);
        doNothing().when(service).delete(1L);

        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Nimali","email":"nimali@example.com","phone":"+94771234567","address":"Colombo 07"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));

        mockMvc.perform(put("/api/customers/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Nimali P","email":"nimali@example.com","phone":"+94770000000","address":"Kandy"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address").value("Kandy"));

        mockMvc.perform(delete("/api/customers/1"))
                .andExpect(status().isNoContent());

        verify(service).delete(1L);
    }
}
