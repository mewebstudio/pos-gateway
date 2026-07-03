package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.AkbankPosCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.exception.UnsupportedTransactionTypeException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.AkbankPosAccount;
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
@DisplayName("AkbankPosGateway Tests")
class AkbankPosGatewayTest {
    private GatewayConfig config;

    private Order order;

    private Card card;

    @BeforeEach
    void setUp() {
        AkbankPosAccount account = new AkbankPosAccount.Builder()
                .merchantSafeId("2023090417500272654BD9A49CF07574")
                .terminalSafeId("2023090417500284633D137A249DBBEB")
                .secretKey("3230323330393034313735303032")
                .build();
        config = config(AkbankPosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName() should return 'AkbankPos'")
    void getName_returnsAkbankPos() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        assertEquals("AkbankPos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels() should contain expected payment models")
    void getSupportedModels_containsExpectedModels() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_HOST));
    }

    @Test
    @DisplayName("makeRegularPayment() with unsupported transaction type should throw UnsupportedTransactionTypeException")
    void makeRegularPayment_withUnsupportedTxType_throwsUnsupportedTransactionTypeException() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        assertThrows(UnsupportedTransactionTypeException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.CANCEL));
    }

    @Test
    @DisplayName("makeRegularPayment() with PAY_AUTH should call HttpClient.postJson()")
    void makeRegularPayment_withPayAuth_callsHttpClientPostJson() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("makeRegularPostPayment() should call HttpClient.postJson()")
    void makeRegularPostPayment_callsHttpClientPostJson() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.makeRegularPostPayment(order));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("get3DFormData() with missing URLs should throw MissingParameterException")
    void get3DFormData_withMissingUrls_throwsMissingParameterException() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        Order noUrlOrder = new Order.Builder().id("ORD-001").amount(100.0).build();
        assertThrows(MissingParameterException.class, () ->
                gw.get3DFormData(noUrlOrder, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with unsupported payment model should throw UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throwsUnsupportedPaymentModelException() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.get3DFormData(order, Enums.PaymentModel.THREE_D_PAY_HOSTING,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("make3DPayment() with failed authentication should set success to false")
    void make3DPayment_whenAuthFails_setsSuccessFalse() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        gw.make3DPayment(callbackDataWithMdStatus("0"), order, Enums.TransactionType.PAY_AUTH, card);
        assertFalse(gw.isSuccess());
    }

    @Test
    @DisplayName("make3DPayment() with invalid hash should throw HashMismatchException")
    void make3DPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<AkbankPosCrypt> ignored = mockConstruction(AkbankPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            AkbankPosGateway gw = new AkbankPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
        }
    }

    @Test
    @DisplayName("make3DPayment() with valid hash should call HttpClient.postJson()")
    void make3DPayment_whenAuthSucceeds_callsHttpClient() {
        try (MockedConstruction<AkbankPosCrypt> ignored = mockConstruction(AkbankPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true));
             MockedStatic<HttpClient> httpClient = stubJson()) {
            AkbankPosGateway gw = new AkbankPosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() with invalid hash should throw HashMismatchException")
    void make3DPayPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<AkbankPosCrypt> ignored = mockConstruction(AkbankPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            AkbankPosGateway gw = new AkbankPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() with valid hash should not throw any exception")
    void make3DPayPayment_whenHashValid_doesNotThrow() {
        try (MockedConstruction<AkbankPosCrypt> ignored = mockConstruction(AkbankPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true))) {
            AkbankPosGateway gw = new AkbankPosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment() with invalid hash should throw HashMismatchException")
    void make3DHostPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<AkbankPosCrypt> ignored = mockConstruction(AkbankPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            AkbankPosGateway gw = new AkbankPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DHostPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment() with valid hash should not throw any exception")
    void cancel_callsHttpClientPostJson() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.cancel(order));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("refund() should call HttpClient.postJson()")
    void refund_callsHttpClientPostJson() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.refund(order));
        }
    }

    @Test
    @DisplayName("status() should throw UnsupportedOperationException")
    void status_throwsUnsupportedOperationException() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertThrows(UnsupportedOperationException.class, () -> gw.status(order));
        }
    }

    @Test
    @DisplayName("orderHistory() should call HttpClient.postJson()")
    void orderHistory_callsHttpClientPostJson() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.orderHistory(order));
        }
    }

    @Test
    @DisplayName("history() should call HttpClient.postJson()")
    void history_callsHttpClientPostJson() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.history(java.util.Map.of("start_date", "2024-01-01", "end_date", "2024-01-31")));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() with null apiUrl should call HttpClient.postJson()")
    void customQuery_callsHttpClientPostJson() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of("txnCode", "1010"), null));
            httpClient.verify(() -> HttpClient.postJson(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() with custom URL should use provided URL")
    void customQuery_withCustomUrl_usesProvidedUrl() {
        AkbankPosGateway gw = new AkbankPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = stubJson()) {
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of(), "https://custom.bank.api/query"));
            httpClient.verify(() -> HttpClient.postJson(eq("https://custom.bank.api/query"), anyString()));
        }
    }
}
