package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.PayFlexCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.PayFlexAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static com.mewebstudio.pos.gateway.GatewayTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PayFlexCPV4PosGateway Tests")
class PayFlexCPV4PosGatewayTest {
    private GatewayConfig config;

    private Order order;

    private Card card;

    @BeforeEach
    void setUp() {
        PayFlexAccount account = new PayFlexAccount.Builder()
                .merchantId("655500056")
                .password("XXXXXX")
                .terminalId("VP000579")
                .build();
        config = config(PayFlexCPV4PosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName() should return 'PayFlexCPV4Pos'")
    void getName_returnsPayFlexCPV4Pos() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        assertEquals("PayFlexCPV4Pos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels() should contain all expected payment models")
    void getSupportedModels_containsExpectedModels() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_HOST));
    }

    @Test
    @DisplayName("makeRegularPayment() should throw UnsupportedPaymentModelException")
    void makeRegularPayment_throwsUnsupportedPaymentModelException() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
    }

    @Test
    @DisplayName("makeRegularPostPayment() should throw UnsupportedPaymentModelException")
    void makeRegularPostPayment_throwsUnsupportedPaymentModelException() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.makeRegularPostPayment(order));
    }

    @Test
    @DisplayName("get3DFormData() with missing URLs should throw MissingParameterException")
    void get3DFormData_withMissingUrls_throwsMissingParameterException() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        Order noUrlOrder = new Order.Builder().id("ORD-001").amount(100.0).build();
        assertThrows(MissingParameterException.class, () ->
                gw.get3DFormData(noUrlOrder, Enums.PaymentModel.THREE_D_PAY,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with unsupported payment model should throw UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throws() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.get3DFormData(order, Enums.PaymentModel.NON_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("make3DPayment() should throw UnsupportedPaymentModelException")
    void make3DPayment_throwsUnsupportedPaymentModelException() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<PayFlexCrypt> ignored = mockConstruction(PayFlexCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is valid should not throw")
    void make3DPayPayment_whenHashValid_doesNotThrow() {
        try (MockedConstruction<PayFlexCrypt> ignored = mockConstruction(PayFlexCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true))) {
            PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment() when hash is invalid should throw HashMismatchException")
    void make3DHostPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<PayFlexCrypt> ignored = mockConstruction(PayFlexCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DHostPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment() when hash is valid should not throw")
    void make3DHostPayment_whenHashValid_doesNotThrow() {
        try (MockedConstruction<PayFlexCrypt> ignored = mockConstruction(PayFlexCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true))) {
            PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DHostPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("cancel() should throw UnsupportedPaymentModelException")
    void cancel_throwsUnsupportedPaymentModelException() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () -> gw.cancel(order));
    }

    @Test
    @DisplayName("refund() should throw UnsupportedPaymentModelException")
    void refund_throwsUnsupportedPaymentModelException() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () -> gw.refund(order));
    }

    @Test
    @DisplayName("status() should throw UnsupportedPaymentModelException")
    void status_throwsUnsupportedPaymentModelException() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () -> gw.status(order));
    }

    @Test
    @DisplayName("orderHistory() should throw UnsupportedPaymentModelException")
    void orderHistory_throwsUnsupportedPaymentModelException() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () -> gw.orderHistory(order));
    }

    @Test
    @DisplayName("customQuery() should call HttpClient.postForm()")
    void customQuery_callsHttpClientPostForm() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("<Response/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(java.util.Map.of());
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of("cmd", "test"), null));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("customQuery() with custom URL should use the provided URL")
    void customQuery_withCustomUrl_usesProvidedUrl() {
        PayFlexCPV4PosGateway gw = new PayFlexCPV4PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("<Response/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(java.util.Map.of());
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of(), "https://custom.bank.api/query"));
            httpClient.verify(() -> HttpClient.postForm(eq("https://custom.bank.api/query"), anyMap()));
        }
    }
}
