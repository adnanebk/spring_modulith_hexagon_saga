package com.example.demo.stock.infra.adapters.api;

import com.example.demo.stock.infra.adapters.repo.ProductSpringRepo;
import com.example.demo.stock.infra.entities.ProductEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProductCatalogAcceptanceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductSpringRepo productRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedCatalog() {
        jdbcTemplate.update("DELETE FROM product_entity");
        seedProduct(101, "Widget", "Tools", "Steel workshop accessory", "12.50", 4);
        seedProduct(102, "Hammer", "Tools", "Widget repair tool", "20.00", 8);
        seedProduct(103, "Blue paint", "Home", "Interior wall paint", "8.00", 2);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("searchExamples")
    void searches_catalog_by_specified_filters(
            String example,
            String requestUri,
            int[] expectedIds
    ) throws Exception {
        var result = mockMvc.perform(get(requestUri));

        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(expectedIds.length));

        for (int index = 0; index < expectedIds.length; index++) {
            result.andExpect(jsonPath("$.data[" + index + "].id").value(expectedIds[index]));
        }
    }

    static Stream<Arguments> searchExamples() {
        return Stream.of(
                Arguments.of(
                        "default search returns the catalog in id ascending order",
                        "/api/v1/products",
                        new int[]{101, 102, 103}
                ),
                Arguments.of(
                        "search term matches name or description case-insensitively",
                        "/api/v1/products?searchTerm=widget",
                        new int[]{101, 102}
                ),
                Arguments.of(
                        "category matches exactly",
                        "/api/v1/products?category=Tools",
                        new int[]{101, 102}
                ),
                Arguments.of(
                        "price bounds are inclusive",
                        "/api/v1/products?minPrice=12.50&maxPrice=20.00",
                        new int[]{101, 102}
                ),
                Arguments.of(
                        "catalog is sortable by price descending",
                        "/api/v1/products?sort=price&direction=desc",
                        new int[]{102, 101, 103}
                )
        );
    }

    @Test
    void default_search_exposes_only_the_catalog_entry_and_page_fields() throws Exception {
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(101))
                .andExpect(jsonPath("$.data[0].name").value("Widget"))
                .andExpect(jsonPath("$.data[0].category").value("Tools"))
                .andExpect(jsonPath("$.data[0].description").value("Steel workshop accessory"))
                .andExpect(jsonPath("$.data[0].price").value(12.50))
                .andExpect(jsonPath("$.data[0].amountInStock").value(4))
                .andExpect(jsonPath("$.data[0].length()").value(6))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void patching_price_updates_only_the_requested_field_and_returns_empty_body() throws Exception {
        mockMvc.perform(patch("/api/v1/products/101")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":14.00}"))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        ProductEntity updated = productRepository.findById(101).orElseThrow();
        assertEquals("Widget", updated.getName());
        assertDecimalEquals("14.00", updated.getPrice());
        assertEquals("Steel workshop accessory", updated.getDescription());
        assertEquals(4, updated.getAmountInStock());
    }

    @Test
    void patching_supported_fields_changes_only_fields_in_the_request() throws Exception {
        mockMvc.perform(patch("/api/v1/products/101")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"Premium Widget",
                                  "price":15.75,
                                  "description":"Updated workshop accessory",
                                  "amountInStock":9
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        ProductEntity updated = productRepository.findById(101).orElseThrow();
        assertEquals("Premium Widget", updated.getName());
        assertDecimalEquals("15.75", updated.getPrice());
        assertEquals("Updated workshop accessory", updated.getDescription());
        assertEquals(9, updated.getAmountInStock());
    }

    @Test
    void patching_an_unknown_product_returns_resource_not_found() throws Exception {
        mockMvc.perform(patch("/api/v1/products/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":14.00}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }

    private void seedProduct(
            int id,
            String name,
            String category,
            String description,
            String price,
            int amountInStock
    ) {
        jdbcTemplate.update(
                "INSERT INTO product_entity (id, name, category, description, price, amount_in_stock, version) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                id,
                name,
                category,
                description,
                new BigDecimal(price),
                amountInStock,
                0
        );
    }

    private static void assertDecimalEquals(String expected, BigDecimal actual) {
        org.junit.jupiter.api.Assertions.assertEquals(
                0,
                new BigDecimal(expected).compareTo(actual)
        );
    }
}
