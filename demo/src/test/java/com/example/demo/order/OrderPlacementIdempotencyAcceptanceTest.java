package com.example.demo.order;

import com.example.demo.common.data.OrderedItem;
import com.example.demo.common.events.OrderPlacedEvent;
import com.example.demo.order.application.OrderService;
import com.example.demo.order.domain.Order;
import com.example.demo.order.domain.OrderRequest;
import com.example.demo.order.infra.adapters.repo.order.OrderSpringRepo;
import com.example.demo.order.infra.entities.OrderEntity;
import com.example.demo.order.ports.in.OrderServicePort;
import com.example.demo.stock.infra.adapters.repo.ProductRepo;
import com.example.demo.stock.infra.adapters.repo.ProductSpringRepo;
import com.example.demo.stock.infra.adapters.repo.StockReservationSpringRepo;
import com.example.demo.stock.infra.entities.ProductEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ApplicationModuleTest(mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES)
@AutoConfigureMockMvc
@RecordApplicationEvents
class OrderPlacementIdempotencyAcceptanceTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ApplicationEvents events;
    @MockitoSpyBean
    OrderServicePort orderService;

    @Autowired
    ProductSpringRepo productRepository;

    private Integer productId;

    @BeforeEach
    void seedProduct() {
        var product = new ProductEntity();
        product.setName("Test product");
        product.setPrice(BigDecimal.TEN);
        product.setAmountInStock(100);

        productId = productRepository.save(product).getId();
    }
    @Test
    void retryReturnsSameResponseAndPlacesOneOrder() throws Exception {
        String key = UUID.randomUUID().toString();

        String first = place(key, 1)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        place(key, 1)
                .andExpect(status().isOk())
                .andExpect(content().json(first, JsonCompareMode.STRICT));

        verify(orderService, times(1)).placeOrder(any());
        assertThat(events.stream(OrderPlacedEvent.class)).hasSize(1);
    }

    @Test
    void sameKeyWithDifferentRequestIsRejected() throws Exception {
        String key = UUID.randomUUID().toString();

        place(key, 1).andExpect(status().isOk());
        place(key, 2).andExpect(status().isUnprocessableEntity());

        verify(orderService, times(1)).placeOrder(any());
    }

    @Test
    void concurrentRequestsPlaceOneOrder() throws Exception {
        String key = UUID.randomUUID().toString();
        Callable<MvcResult> call = () -> place(key, 1).andReturn();

        List<MvcResult> results;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var futures = executor.invokeAll(List.of(call, call));
            results = List.of(futures.get(0).get(), futures.get(1).get());
        }

        var okResponses = results.stream()
                .filter(r -> r.getResponse().getStatus() == 200)
                .toList();
        var conflictResponses = results.stream()
                .filter(r -> r.getResponse().getStatus() == 409)
                .toList();

        assertThat(okResponses).hasSize(1);
        assertThat(conflictResponses).hasSize(1);

        String winnerBody = okResponses.get(0).getResponse().getContentAsString();
        place(key, 1)
                .andExpect(status().isOk())
                .andExpect(content().json(winnerBody, JsonCompareMode.STRICT));

        verify(orderService, times(1)).placeOrder(any());
        assertThat(events.stream(OrderPlacedEvent.class)).hasSize(1);
    }

    private ResultActions place(String headerValue, int quantity) throws Exception {
        return mvc.perform(post("/api/v1/orders")
                .header("Idempotency-Key", headerValue)
                .contentType(MediaType.APPLICATION_JSON.toString())
                .content("""
                    {
                      "items": [{"productId": %d, "quantity": %d}],
                      "paymentToken": "tok_test",
                      "couponCode": null
                    }
                    """.formatted(productId, quantity)));
    }
}