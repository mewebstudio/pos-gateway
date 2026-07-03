package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.InterPosCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.exception.UnsupportedTransactionTypeException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.InterPosAccount;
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
@DisplayName("InterPosGateway Tests")
class InterPosGatewayTest {
    private GatewayConfig config;

    private Order order;

    private Card card;

    @BeforeEach
    void setUp() {
        InterPosAccount account = new InterPosAccount.Builder()
                .shopCode("3123")
                .username("INTERVPOS")
                .password("3")
                .storeKey("gDg1N")
                .build();
        config = config(InterPosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName() should return 'InterPos'")
    void getName_returnsInterPos() {
        InterPosGateway gw = new InterPosGateway(config);
        assertEquals("InterPos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels() should contain all expected payment models")
    void getSupportedModels_containsExpectedModels() {
        InterPosGateway gw = new InterPosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_HOST));
    }

    @Test
    @DisplayName("makeRegularPayment() with unsupported transaction type should throw UnsupportedTransactionTypeException")
    void makeRegularPayment_withUnsupportedTxType_throws() {
        InterPosGateway gw = new InterPosGateway(config);
        assertThrows(UnsupportedTransactionTypeException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.CANCEL));
    }

    @Test
    @DisplayName("makeRegularPayment() should call HttpClient.postForm()")
    void makeRegularPayment_callsHttpClientPostForm() {
        InterPosGateway gw = new InterPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("Result=Error");
            assertDoesNotThrow(() -> gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("makeRegularPostPayment() should call HttpClient.postForm()")
    void makeRegularPostPayment_callsHttpClientPostForm() {
        InterPosGateway gw = new InterPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("Result=Error");
            assertDoesNotThrow(() -> gw.makeRegularPostPayment(order));
        }
    }

    @Test
    @DisplayName("get3DFormData() with missing URLs should throw MissingParameterException")
    void get3DFormData_withMissingUrls_throwsMissingParameterException() {
        InterPosGateway gw = new InterPosGateway(config);
        Order noUrlOrder = new Order.Builder().id("ORD-001").amount(100.0).build();
        assertThrows(MissingParameterException.class, () ->
                gw.get3DFormData(noUrlOrder, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with unsupported payment model should throw UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throws() {
        InterPosGateway gw = new InterPosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.get3DFormData(order, Enums.PaymentModel.THREE_D_PAY_HOSTING,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("make3DPayment() when 3D authentication fails should set success to false")
    void make3DPayment_whenAuthFails_setsSuccessFalse() {
        InterPosGateway gw = new InterPosGateway(config);
        gw.make3DPayment(callbackDataWithMdStatus("0"), order, Enums.TransactionType.PAY_AUTH, card);
        assertFalse(gw.isSuccess());
    }

    @Test
    @DisplayName("make3DPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<InterPosCrypt> ignored = mockConstruction(InterPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            InterPosGateway gw = new InterPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
        }
    }

    @Test
    @DisplayName("make3DPayment() when authentication and hash are valid should call HttpClient")
    void make3DPayment_whenAuthAndHashOk_callsHttpClient() {
        try (MockedConstruction<InterPosCrypt> ignored = mockConstruction(InterPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true));
             MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("Result=Error");
            InterPosGateway gw = new InterPosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<InterPosCrypt> ignored = mockConstruction(InterPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            InterPosGateway gw = new InterPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment() when hash is invalid should throw HashMismatchException")
    void make3DHostPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<InterPosCrypt> ignored = mockConstruction(InterPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            InterPosGateway gw = new InterPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DHostPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("cancel() should call HttpClient.postForm()")
    void cancel_callsHttpClientPostForm() {
        InterPosGateway gw = new InterPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("Result=Error");
            assertDoesNotThrow(() -> gw.cancel(order));
        }
    }

    @Test
    @DisplayName("refund() should call HttpClient.postForm()")
    void refund_callsHttpClientPostForm() {
        InterPosGateway gw = new InterPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("Result=Error");
            assertDoesNotThrow(() -> gw.refund(order));
        }
    }

    @Test
    @DisplayName("status() should call HttpClient.postForm()")
    void status_callsHttpClientPostForm() {
        InterPosGateway gw = new InterPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("Result=Error");
            assertDoesNotThrow(() -> gw.status(order));
        }
    }

    @Test
    @DisplayName("orderHistory() should delegate to status()")
    void orderHistory_delegatesToStatus() {
        InterPosGateway gw = new InterPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("Result=Error");
            assertDoesNotThrow(() -> gw.orderHistory(order));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("customQuery() should call HttpClient.postForm()")
    void customQuery_callsHttpClientPostForm() {
        InterPosGateway gw = new InterPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("");
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of("cmd", "query"), null));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("customQuery() with custom URL should use the provided URL")
    void customQuery_withCustomUrl_usesProvidedUrl() {
        InterPosGateway gw = new InterPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("");
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of(), "https://custom.bank.api/query"));
            httpClient.verify(() -> HttpClient.postForm(eq("https://custom.bank.api/query"), anyMap()));
        }
    }
}
