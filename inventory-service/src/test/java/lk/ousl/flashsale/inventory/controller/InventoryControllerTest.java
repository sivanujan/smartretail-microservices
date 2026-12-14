package lk.ousl.flashsale.inventory.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import lk.ousl.flashsale.inventory.dto.InventoryResponse;
import lk.ousl.flashsale.inventory.dto.ReleaseStockRequest;
import lk.ousl.flashsale.inventory.dto.ReserveStockRequest;
import lk.ousl.flashsale.inventory.dto.StockReservationResponse;
import lk.ousl.flashsale.inventory.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(InventoryController.class)
class InventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryService service;

    @Test
    void listGetAddReserveAndReleaseStock() throws Exception {
        InventoryResponse inv = new InventoryResponse(100L, 10, Instant.now());
        StockReservationResponse reserved = new StockReservationResponse(1L, 100L, 2, "RESERVED", 8);
        StockReservationResponse released = new StockReservationResponse(1L, 100L, 2, "RELEASED", 10);

        when(service.getAll()).thenReturn(List.of(inv));
        when(service.getByProductId(100L)).thenReturn(inv);
        when(service.addStock(100L, 5)).thenReturn(new InventoryResponse(100L, 15, Instant.now()));
        when(service.reserveStock(any(ReserveStockRequest.class))).thenReturn(reserved);
        when(service.releaseStock(any(ReleaseStockRequest.class))).thenReturn(List.of(released));

        mockMvc.perform(get("/api/inventory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productId").value(100));

        mockMvc.perform(get("/api/inventory/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(10));

        mockMvc.perform(post("/api/inventory/100/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(15));

        mockMvc.perform(post("/api/inventory/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":1,"productId":100,"quantity":2}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESERVED"));

        mockMvc.perform(post("/api/inventory/release")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":1,"productId":100}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("RELEASED"));
    }
}
