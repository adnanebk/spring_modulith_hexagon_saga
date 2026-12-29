package com.example.demo.coupon.infra.adapters.api;

import com.example.demo.coupon.public_api.AppliedCouponSummary;
import com.example.demo.coupon.domain.DiscountType;
import com.example.demo.coupon.infra.adapters.mappers.CouponMapper;
import com.example.demo.coupon.infra.adapters.mappers.CouponRuleMapper;
import com.example.demo.coupon.ports.in.CouponServicePort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CouponController.class)
@Import({CouponMapper.class, CouponRuleMapper.class})
class CouponControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CouponServicePort couponService;

    @Test
    void applyCouponReturnsApiDtoShape() throws Exception {
        when(couponService.applyCoupon(eq(3), eq("SAVE10"), any(BigDecimal.class)))
                .thenReturn(new AppliedCouponSummary(
                        new BigDecimal("30.00"),
                        new BigDecimal("45.00"),
                        DiscountType.FIXED.toString()
                ));

        mockMvc.perform(post("/api/v1/coupons/SAVE10/applications")
                        .contentType(APPLICATION_JSON)
                        .content("{\"userId\":3,\"amount\":45.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discountAmount").value(30.0))
                .andExpect(jsonPath("$.originalAmount").value(45.0))
                .andExpect(jsonPath("$.discountType").value("FIXED"));
    }
}
