package com.example.demo.stock.infra.adapters.api;

import com.example.demo.stock.domain.Product;
import com.example.demo.stock.domain.page.ProductPage;
import com.example.demo.stock.infra.adapters.mappers.ProductMapper;
import com.example.demo.stock.ports.in.ProductServicePort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import(ProductMapper.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductServicePort productService;

    @Test
    void searchProductsReturnsApiDtoShape() throws Exception {
        Product product = new Product();
        product.setId(7);
        product.setName("Widget");
        product.setCategory("Tools");
        product.setDescription("A useful widget");
        product.setPrice(new BigDecimal("12.50"));
        product.setAmountInStock(4);
        when(productService.searchProducts(any()))
                .thenReturn(new ProductPage(List.of(product), 2, 5, 11));

        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(7))
                .andExpect(jsonPath("$.data[0].name").value("Widget"))
                .andExpect(jsonPath("$.data[0].amountInStock").value(4))
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(11));
    }
}
