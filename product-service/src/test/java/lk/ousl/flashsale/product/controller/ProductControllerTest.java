package lk.ousl.flashsale.product.controller;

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

import java.math.BigDecimal;
import java.util.List;
import lk.ousl.flashsale.product.dto.ProductRequest;
import lk.ousl.flashsale.product.dto.ProductResponse;
import lk.ousl.flashsale.product.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService service;

    @Test
    void listAndGetProduct() throws Exception {
        ProductResponse sample = new ProductResponse(
                1L, "Silk Saree", "Limited edition", new BigDecimal("49.99"), "https://cdn.example.com/s.jpg", 0L, "8081");
        when(service.getAll()).thenReturn(List.of(sample));
        when(service.getById(1L)).thenReturn(sample);

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Silk Saree"));

        mockMvc.perform(get("/api/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Silk Saree"));
    }

    @Test
    void createUpdateAndDeleteProduct() throws Exception {
        ProductResponse created = new ProductResponse(
                1L, "Silk Saree", "Limited edition", new BigDecimal("49.99"), "https://cdn.example.com/s.jpg", 0L, "8081");
        ProductResponse updated = new ProductResponse(
                1L, "Silk Saree Gold", "Updated", new BigDecimal("59.99"), "https://cdn.example.com/g.jpg", 1L, "8081");

        when(service.create(any(ProductRequest.class))).thenReturn(created);
        when(service.update(eq(1L), any(ProductRequest.class))).thenReturn(updated);
        doNothing().when(service).delete(1L);

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Silk Saree","description":"Limited edition","price":49.99,"imageUrl":"https://cdn.example.com/s.jpg"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));

        mockMvc.perform(put("/api/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Silk Saree Gold","description":"Updated","price":59.99,"imageUrl":"https://cdn.example.com/g.jpg"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Silk Saree Gold"));

        mockMvc.perform(delete("/api/products/1"))
                .andExpect(status().isNoContent());

        verify(service).delete(1L);
    }
}
