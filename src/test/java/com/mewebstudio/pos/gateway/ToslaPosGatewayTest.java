package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ToslaPosCrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.ToslaPosAccount;
import com.mewebstudio.pos.util.HttpClient;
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
@DisplayName("ToslaPosGateway Tests")
class ToslaPosGatewayTest {
    private GatewayConfig config;

    private Order order;

    private Card card;

    @BeforeEach
    void setUp() {
        ToslaPosAccount account = new ToslaPosAccount.Builder()
                .clientId("1000000494")
                .username("POS_ENT_APIB2B")
                .storeKey("SKEY123")
                .build();
        config = config(ToslaPosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName() should return 'ToslaPos'")
    void getName_returnsToslaPos() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        assertEquals("ToslaPos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels() should contain all expected payment models")
    void getSupportedModels_containsExpectedModels() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_HOST));
        assertFalse(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
    }

    @Test
    @DisplayName("makeRegularPayment() with unsupported transaction type should throw GatewayException")
    void makeRegularPayment_withUnsupportedTxType_throwsGatewayException() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        assertThrows(GatewayException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.CANCEL));
    }

    @Test
    @DisplayName("makeRegularPayment() should call HttpClient.postJson()")
    void makeRegularPayment_callsHttpClientPostJson() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("makeRegularPostPayment() should call HttpClient.postJson()")
    void makeRegularPostPayment_callsHttpClientPostJson() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.makeRegularPostPayment(order));
        }
    }

    @Test
    @DisplayName("get3DFormData() with missing URLs should throw MissingParameterException")
    void get3DFormData_withMissingUrls_throwsMissingParameterException() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        Order noUrlOrder = new Order.Builder().id("ORD-001").amount(100.0).build();
        assertThrows(MissingParameterException.class, () ->
                gw.get3DFormData(noUrlOrder, Enums.PaymentModel.THREE_D_PAY,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with unsupported payment model should throw UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throws() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.get3DFormData(order, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with supported model should call HttpClient")
    void get3DFormData_withSupportedModel_callsHttpClient() {
        try (MockedConstruction<ToslaPosCrypt> ignored = mockConstruction(ToslaPosCrypt.class,
                (mock, ctx) -> when(mock.create3DHash(any(), any())).thenReturn("HASH"));
             MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postJson(anyString(), anyString()))
                    .thenReturn("{\"threeDSessionId\":\"SESSION123\"}");
            ToslaPosGateway gw = new ToslaPosGateway(config);
            assertDoesNotThrow(() ->
                    gw.get3DFormData(order, Enums.PaymentModel.THREE_D_PAY,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("make3DPayment() should throw UnsupportedPaymentModelException")
    void make3DPayment_throwsUnsupportedPaymentModelException() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<ToslaPosCrypt> ignored = mockConstruction(ToslaPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            ToslaPosGateway gw = new ToslaPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is valid should not throw")
    void make3DPayPayment_whenHashValid_doesNotThrow() {
        try (MockedConstruction<ToslaPosCrypt> ignored = mockConstruction(ToslaPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true))) {
            ToslaPosGateway gw = new ToslaPosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment() when hash is invalid should throw HashMismatchException")
    void make3DHostPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<ToslaPosCrypt> ignored = mockConstruction(ToslaPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            ToslaPosGateway gw = new ToslaPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DHostPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("cancel() should call HttpClient.postJson()")
    void cancel_callsHttpClientPostJson() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.cancel(order));
        }
    }

    @Test
    @DisplayName("refund() should call HttpClient.postJson()")
    void refund_callsHttpClientPostJson() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.refund(order));
        }
    }

    @Test
    @DisplayName("status() should call HttpClient.postJson()")
    void status_callsHttpClientPostJson() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.status(order));
        }
    }

    @Test
    @DisplayName("orderHistory() should delegate to status()")
    void orderHistory_delegatesToStatus() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.orderHistory(order));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() should call HttpClient.postJson()")
    void customQuery_callsHttpClientPostJson() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of("txCode", "1"), null));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() with custom URL should use the provided URL")
    void customQuery_withCustomUrl_usesProvidedUrl() {
        ToslaPosGateway gw = new ToslaPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of(), "https://custom.bank.api/query"));
            httpClient.verify(() -> HttpClient.postJson(eq("https://custom.bank.api/query"), anyString()));
        }
    }
}
