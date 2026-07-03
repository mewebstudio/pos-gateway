package com.mewebstudio.pos.model;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
@DisplayName("Order Tests")
class OrderTest {
    @Test
    @DisplayName("build() with required fields should succeed")
    void build_withRequiredFields_succeeds() {
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .build();

        assertEquals("ORD-001", order.getId());
        assertEquals(new BigDecimal("100.00"), order.getAmount());
    }

    @Test
    @DisplayName("build() default currency should be TRY")
    void build_defaultCurrencyIsTry() {
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .build();

        assertEquals(Enums.Currency.TRY, order.getCurrency());
    }

    @Test
    @DisplayName("build() default installment should be zero")
    void build_defaultInstallmentIsZero() {
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .build();

        assertEquals(0, order.getInstallment());
    }

    @Test
    @DisplayName("build() with optional fields should succeed")
    void build_withOptionalFields_succeeds() {
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .currency(Enums.Currency.USD)
                .installment(3)
                .successUrl("https://example.com/success")
                .failUrl("https://example.com/fail")
                .ip("1.2.3.4")
                .email("test@example.com")
                .groupId("GROUP-1")
                .subMerchantId("SUB-1")
                .build();

        assertEquals(Enums.Currency.USD, order.getCurrency());
        assertEquals(3, order.getInstallment());
        assertEquals("https://example.com/success", order.getSuccessUrl());
        assertEquals("https://example.com/fail", order.getFailUrl());
        assertEquals("1.2.3.4", order.getIp());
        assertEquals("test@example.com", order.getEmail());
        assertEquals("GROUP-1", order.getGroupId());
        assertEquals("SUB-1", order.getSubMerchantId());
    }

    @Test
    @DisplayName("build() with double amount should succeed")
    void build_withDoubleAmount_succeeds() {
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(100.50)
                .build();

        assertEquals(BigDecimal.valueOf(100.50), order.getAmount());
    }

    @Test
    @DisplayName("build() without ID should throw MissingParameterException")
    void build_withoutId_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Order.Builder()
                .amount(new BigDecimal("100.00"))
                .build());
    }

    @Test
    @DisplayName("build() with blank ID should throw MissingParameterException")
    void build_withBlankId_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Order.Builder()
                .id("  ")
                .amount(new BigDecimal("100.00"))
                .build());
    }

    @Test
    @DisplayName("build() without amount should throw MissingParameterException")
    void build_withoutAmount_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Order.Builder()
                .id("ORD-001")
                .build());
    }

    @Test
    @DisplayName("build() with zero amount should throw MissingParameterException")
    void build_withZeroAmount_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Order.Builder()
                .id("ORD-001")
                .amount(BigDecimal.ZERO)
                .build());
    }

    @Test
    @DisplayName("build() with negative amount should throw MissingParameterException")
    void build_withNegativeAmount_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("-1.00"))
                .build());
    }

    @Test
    @DisplayName("getFormattedAmount() should return two decimal places")
    void getFormattedAmount_returnsTwoDecimalPlaces() {
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100"))
                .build();

        assertEquals("100.00", order.getFormattedAmount());
    }

    @Test
    @DisplayName("getAmountInLowestUnit() should return amount multiplied by 100")
    void getAmountInLowestUnit_returnsAmountMultipliedBy100() {
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.50"))
                .build();

        assertEquals("10050", order.getAmountInLowestUnit());
    }

    @Test
    @DisplayName("setSuccessUrl() should override the existing URL")
    void setSuccessUrl_overridesUrl() {
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .successUrl("https://old.com/success")
                .build();

        order.setSuccessUrl("https://new.com/success");
        assertEquals("https://new.com/success", order.getSuccessUrl());
    }

    @Test
    @DisplayName("setFailUrl() should override the existing URL")
    void setFailUrl_overridesUrl() {
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .failUrl("https://old.com/fail")
                .build();

        order.setFailUrl("https://new.com/fail");
        assertEquals("https://new.com/fail", order.getFailUrl());
    }

    @Test
    @DisplayName("toString() should contain order ID and amount")
    void toString_containsOrderIdAndAmount() {
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .build();

        String str = order.toString();
        assertTrue(str.contains("ORD-001"));
        assertTrue(str.contains("100.00"));
    }
}
