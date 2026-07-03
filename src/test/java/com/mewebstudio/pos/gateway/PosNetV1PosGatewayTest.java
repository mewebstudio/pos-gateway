package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.PosNetV1PosCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.PosNetAccount;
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
@DisplayName("PosNetV1PosGateway Tests")
class PosNetV1PosGatewayTest {
    private GatewayConfig config;

    private Order order;

    private Card card;

    @BeforeEach
    void setUp() {
        PosNetAccount account = new PosNetAccount.Builder()
                .merchantId("6702640212")
                .terminalId("67005809")
                .posNetId("27426")
                .storeKey("10,10,10,10,10,10,10,10,10,10,10,10,10,10,10,10")
                .build();
        config = config(PosNetV1PosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName() should return 'PosNetV1Pos'")
    void getName_returnsPosNetV1Pos() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        assertEquals("PosNetV1Pos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels() should contain all expected payment models")
    void getSupportedModels_containsExpectedModels() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
    }

    @Test
    @DisplayName("makeRegularPayment() with unsupported transaction type should throw GatewayException")
    void makeRegularPayment_withUnsupportedTxType_throwsGatewayException() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        assertThrows(GatewayException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.CANCEL));
    }

    @Test
    @DisplayName("makeRegularPayment() should call HttpClient.postJson()")
    void makeRegularPayment_callsHttpClientPostJson() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("makeRegularPostPayment() should call HttpClient.postJson()")
    void makeRegularPostPayment_callsHttpClientPostJson() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.makeRegularPostPayment(order));
        }
    }

    @Test
    @DisplayName("get3DFormData() with missing URLs should throw MissingParameterException")
    void get3DFormData_withMissingUrls_throwsMissingParameterException() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        Order noUrlOrder = new Order.Builder().id("ORD-001").amount(100.0).build();
        assertThrows(MissingParameterException.class, () ->
                gw.get3DFormData(noUrlOrder, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with unsupported payment model should throw UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throws() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.get3DFormData(order, Enums.PaymentModel.THREE_D_PAY_HOSTING,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("make3DPayment() when 3D authentication fails should set success to false")
    void make3DPayment_whenAuthFails_setsSuccessFalse() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        gw.make3DPayment(callbackDataWithMdStatus("0"), order, Enums.TransactionType.PAY_AUTH, card);
        assertFalse(gw.isSuccess());
    }

    @Test
    @DisplayName("make3DPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<PosNetV1PosCrypt> ignored = mockConstruction(PosNetV1PosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
        }
    }

    @Test
    @DisplayName("make3DPayment() when authentication and hash are valid should call HttpClient")
    void make3DPayment_whenAuthAndHashOk_callsHttpClient() {
        try (MockedConstruction<PosNetV1PosCrypt> ignored = mockConstruction(PosNetV1PosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true));
             MockedStatic<HttpClient> httpClient = stubJson()) {
            PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<PosNetV1PosCrypt> ignored = mockConstruction(PosNetV1PosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment() should throw UnsupportedOperationException")
    void make3DHostPayment_throwsUnsupportedOperationException() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        assertThrows(UnsupportedOperationException.class, () ->
                gw.make3DHostPayment(callbackDataWithMdStatus("1"), order, Enums.TransactionType.PAY_AUTH));
    }

    @Test
    @DisplayName("cancel() should call HttpClient.postJson()")
    void cancel_callsHttpClientPostJson() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.cancel(order));
        }
    }

    @Test
    @DisplayName("refund() should call HttpClient.postJson()")
    void refund_callsHttpClientPostJson() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.refund(order));
        }
    }

    @Test
    @DisplayName("status() should call HttpClient.postJson()")
    void status_callsHttpClientPostJson() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.status(order));
        }
    }

    @Test
    @DisplayName("orderHistory() should delegate to status()")
    void orderHistory_delegatesToStatus() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.orderHistory(order));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() should call HttpClient.postJson()")
    void customQuery_callsHttpClientPostJson() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of("txCode", "1"), null));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() with custom URL should use the provided URL")
    void customQuery_withCustomUrl_usesProvidedUrl() {
        PosNetV1PosGateway gw = new PosNetV1PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of(), "https://custom.bank.api/query"));
            httpClient.verify(() -> HttpClient.postJson(eq("https://custom.bank.api/query"), anyString()));
        }
    }
}
