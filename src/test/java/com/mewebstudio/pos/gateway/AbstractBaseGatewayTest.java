package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.EstPosAccount;
import com.mewebstudio.pos.model.account.IAccount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
@DisplayName("AbstractBaseGateway Tests")
class AbstractBaseGatewayTest {
    /**
     * Minimal concrete gateway with @Gateway annotation for testing base class behavior.
     */
    @Gateway(name = "TestGateway", accountClass = EstPosAccount.class)
    private static class AnnotatedGateway extends AbstractBaseGateway {
        AnnotatedGateway(GatewayConfig config) {
            super(config);
        }

        @Override
        public List<Enums.PaymentModel> getSupportedModels() {
            return List.of(Enums.PaymentModel.NON_SECURE, Enums.PaymentModel.THREE_D_SECURE);
        }

        @Override
        public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        }

        @Override
        public void makeRegularPostPayment(Order order) {
        }

        @Override
        public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model, Enums.TransactionType txType, Card card) {
            return null;
        }

        @Override
        public void make3DPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType, Card card) {
        }

        @Override
        public void make3DPayPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType) {
        }

        @Override
        public void make3DHostPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType) {
        }

        @Override
        public void cancel(Order order) {
        }

        @Override
        public void refund(Order order) {
        }

        @Override
        public void status(Order order) {
        }

        @Override
        public void orderHistory(Order order) {
        }

        public String testFormatAmount(BigDecimal amount) {
            return formatAmount(amount);
        }

        public boolean testIs3DAuthSuccess(Map<String, String> data) {
            return is3DAuthSuccess(data);
        }

        public void testCheckUrls(Order order) {
            checkUrls(order);
        }

        public void testCheckSupportedModel(Enums.PaymentModel model) {
            checkSupportedModel(model);
        }

        public void setSuccessForTest(boolean value) {
            success = value;
        }
    }

    /**
     * Concrete class missing the @Gateway annotation to test enforcement.
     */
    private static class UnannotatedGateway extends AbstractBaseGateway {
        UnannotatedGateway(GatewayConfig config) {
            super(config);
        }

        @Override
        public List<Enums.PaymentModel> getSupportedModels() {
            return List.of();
        }

        @Override
        public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        }

        @Override
        public void makeRegularPostPayment(Order order) {
        }

        @Override
        public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model, Enums.TransactionType txType, Card card) {
            return null;
        }

        @Override
        public void make3DPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType, Card card) {
        }

        @Override
        public void make3DPayPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType) {
        }

        @Override
        public void make3DHostPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType) {
        }

        @Override
        public void cancel(Order order) {
        }

        @Override
        public void refund(Order order) {
        }

        @Override
        public void status(Order order) {
        }

        @Override
        public void orderHistory(Order order) {
        }
    }

    private GatewayConfig config;

    @BeforeEach
    void setUp() {
        IAccount account = new EstPosAccount.Builder()
                .clientId("700100000")
                .storeKey("SKEY123")
                .username("APIUSER")
                .password("APIPASS")
                .build();

        config = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(account)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com")
                .build();
    }

    @Test
    @DisplayName("Constructor without @Gateway annotation throws IllegalStateException")
    void constructor_withoutGatewayAnnotation_throwsIllegalStateException() {
        assertThrows(IllegalStateException.class, () -> new UnannotatedGateway(config));
    }

    @Test
    @DisplayName("getName returns the name from @Gateway annotation")
    void getName_returnsAnnotationName() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        assertEquals("TestGateway", gateway.getName());
    }

    @Test
    @DisplayName("getAccount returns the account from GatewayConfig")
    void isSuccess_returnsFalseInitially() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        assertFalse(gateway.isSuccess());
    }

    @Test
    @DisplayName("getResponse injects TX_DECLINED status when not successful")
    void getResponse_injectsDeclinedStatusWhenNotSuccess() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        Map<String, Object> response = gateway.getResponse();
        assertEquals(AbstractBaseGateway.TX_DECLINED, response.get("status"));
    }

    @Test
    @DisplayName("getResponse injects TX_APPROVED status when successful")
    void getResponse_injectsApprovedStatusWhenSuccess() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        gateway.setSuccessForTest(true);
        Map<String, Object> response = gateway.getResponse();
        assertEquals(AbstractBaseGateway.TX_APPROVED, response.get("status"));
    }

    @Test
    @DisplayName("formatAmount returns string with two decimal places")
    void formatAmount_returnsTwoDecimalPlaces() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        assertEquals("100.00", gateway.testFormatAmount(new BigDecimal("100")));
        assertEquals("99.90", gateway.testFormatAmount(new BigDecimal("99.90")));
        assertEquals("0.01", gateway.testFormatAmount(new BigDecimal("0.01")));
    }

    @Test
    @DisplayName("is3DAuthSuccess returns true for mdStatus 1")
    void is3DAuthSuccess_returnsTrueForMdStatus1() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        assertTrue(gateway.testIs3DAuthSuccess(Map.of("mdStatus", "1")));
    }

    @Test
    @DisplayName("is3DAuthSuccess returns true for mdStatus 2, 3, 4")
    void is3DAuthSuccess_returnsTrueForHalfAuth2To4() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        assertTrue(gateway.testIs3DAuthSuccess(Map.of("mdStatus", "2")));
        assertTrue(gateway.testIs3DAuthSuccess(Map.of("mdStatus", "3")));
        assertTrue(gateway.testIs3DAuthSuccess(Map.of("mdStatus", "4")));
    }

    @Test
    @DisplayName("is3DAuthSuccess returns false for mdStatus 0")
    void is3DAuthSuccess_returnsFalseForMdStatus0() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        assertFalse(gateway.testIs3DAuthSuccess(Map.of("mdStatus", "0")));
    }

    @Test
    @DisplayName("is3DAuthSuccess returns false for mdStatus 5, 6, 7, 8, 9")
    void is3DAuthSuccess_returnsFalseForMdStatus5To9() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        for (String status : List.of("5", "6", "7", "8", "9")) {
            assertFalse(gateway.testIs3DAuthSuccess(Map.of("mdStatus", status)),
                    "mdStatus " + status + " should be failure");
        }
    }

    @Test
    @DisplayName("is3DAuthSuccess accepts upper case MdStatus key")
    void is3DAuthSuccess_acceptsUpperCaseMdStatus() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        assertTrue(gateway.testIs3DAuthSuccess(Map.of("MdStatus", "1")));
    }

    @Test
    @DisplayName("is3DAuthSuccess returns false when mdStatus key is absent")
    void is3DAuthSuccess_returnsFalseWhenKeyAbsent() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        assertFalse(gateway.testIs3DAuthSuccess(Map.of()));
    }

    @Test
    @DisplayName("checkUrls throws MissingParameterException when successUrl is missing")
    void checkUrls_throwsWhenSuccessUrlMissing() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .failUrl("https://example.com/fail")
                .build();

        assertThrows(MissingParameterException.class, () -> gateway.testCheckUrls(order));
    }

    @Test
    @DisplayName("checkUrls throws MissingParameterException when failUrl is missing")
    void checkUrls_throwsWhenFailUrlMissing() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .successUrl("https://example.com/success")
                .build();

        assertThrows(MissingParameterException.class, () -> gateway.testCheckUrls(order));
    }

    @Test
    @DisplayName("checkUrls does not throw when both successUrl and failUrl are present")
    void checkUrls_doesNotThrowWhenBothUrlsPresent() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        Order order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .successUrl("https://example.com/success")
                .failUrl("https://example.com/fail")
                .build();

        assertDoesNotThrow(() -> gateway.testCheckUrls(order));
    }

    @Test
    @DisplayName("checkSupportedModel throws UnsupportedPaymentModelException for unsupported model")
    void checkSupportedModel_throwsForUnsupportedModel() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gateway.testCheckSupportedModel(Enums.PaymentModel.THREE_D_HOST));
    }

    @Test
    @DisplayName("checkSupportedModel does not throw for supported model")
    void checkSupportedModel_doesNotThrowForSupportedModel() {
        AnnotatedGateway gateway = new AnnotatedGateway(config);
        assertDoesNotThrow(() -> gateway.testCheckSupportedModel(Enums.PaymentModel.NON_SECURE));
        assertDoesNotThrow(() -> gateway.testCheckSupportedModel(Enums.PaymentModel.THREE_D_SECURE));
    }
}
