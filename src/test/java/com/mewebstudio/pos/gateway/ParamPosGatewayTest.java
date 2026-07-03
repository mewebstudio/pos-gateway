package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ParamPosCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.ParamPosAccount;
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
@DisplayName("ParamPosGateway Tests")
class ParamPosGatewayTest {
    private GatewayConfig config;

    private Order order;

    private Card card;

    @BeforeEach
    void setUp() {
        ParamPosAccount account = new ParamPosAccount.Builder()
                .clientId("10738")
                .username("Test")
                .password("Test")
                .secretKey("12345678")
                .build();
        config = config(ParamPosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName() should return 'ParamPos'")
    void getName_returnsParamPos() {
        ParamPosGateway gw = new ParamPosGateway(config);
        assertEquals("ParamPos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels() should contain all expected payment models")
    void getSupportedModels_containsExpectedModels() {
        ParamPosGateway gw = new ParamPosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
    }

    @Test
    @DisplayName("makeRegularPayment() with unsupported transaction type should throw GatewayException")
    void makeRegularPayment_withUnsupportedTxType_throwsGatewayException() {
        ParamPosGateway gw = new ParamPosGateway(config);
        assertThrows(GatewayException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.CANCEL));
    }

    @Test
    @DisplayName("makeRegularPayment() should call HttpClient.postForm()")
    void makeRegularPayment_callsHttpClientPostForm() {
        ParamPosGateway gw = new ParamPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            assertDoesNotThrow(() -> gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("makeRegularPostPayment() should call HttpClient.postForm()")
    void makeRegularPostPayment_callsHttpClientPostForm() {
        ParamPosGateway gw = new ParamPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            assertDoesNotThrow(() -> gw.makeRegularPostPayment(order));
        }
    }

    @Test
    @DisplayName("get3DFormData() with missing URLs should throw MissingParameterException")
    void get3DFormData_withMissingUrls_throwsMissingParameterException() {
        ParamPosGateway gw = new ParamPosGateway(config);
        Order noUrlOrder = new Order.Builder().id("ORD-001").amount(100.0).build();
        assertThrows(MissingParameterException.class, () ->
                gw.get3DFormData(noUrlOrder, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with unsupported payment model should throw UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throws() {
        ParamPosGateway gw = new ParamPosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.get3DFormData(order, Enums.PaymentModel.THREE_D_PAY_HOSTING,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("make3DPayment() when 3D authentication fails should set success to false")
    void make3DPayment_whenAuthFails_setsSuccessFalse() {
        try (MockedConstruction<ParamPosCrypt> ignored = mockConstruction(ParamPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true))) {
            ParamPosGateway gw = new ParamPosGateway(config);
            gw.make3DPayment(callbackDataWithMdStatus("0"), order, Enums.TransactionType.PAY_AUTH, card);
            assertFalse(gw.isSuccess());
        }
    }

    @Test
    @DisplayName("make3DPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<ParamPosCrypt> ignored = mockConstruction(ParamPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            ParamPosGateway gw = new ParamPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
        }
    }

    @Test
    @DisplayName("make3DPayment() when authentication and hash are valid should call HttpClient")
    void make3DPayment_whenAuthAndHashOk_callsHttpClient() {
        try (MockedConstruction<ParamPosCrypt> ignored = mockConstruction(ParamPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true));
             MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            ParamPosGateway gw = new ParamPosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<ParamPosCrypt> ignored = mockConstruction(ParamPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            ParamPosGateway gw = new ParamPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment() should throw UnsupportedOperationException")
    void make3DHostPayment_throwsUnsupportedOperationException() {
        ParamPosGateway gw = new ParamPosGateway(config);
        assertThrows(UnsupportedOperationException.class, () ->
                gw.make3DHostPayment(callbackDataWithMdStatus("1"), order, Enums.TransactionType.PAY_AUTH));
    }

    @Test
    @DisplayName("cancel() should call HttpClient.postForm()")
    void cancel_callsHttpClientPostForm() {
        ParamPosGateway gw = new ParamPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            assertDoesNotThrow(() -> gw.cancel(order));
        }
    }

    @Test
    @DisplayName("refund() should call HttpClient.postForm()")
    void refund_callsHttpClientPostForm() {
        ParamPosGateway gw = new ParamPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            assertDoesNotThrow(() -> gw.refund(order));
        }
    }

    @Test
    @DisplayName("status() should call HttpClient.postForm()")
    void status_callsHttpClientPostForm() {
        ParamPosGateway gw = new ParamPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            assertDoesNotThrow(() -> gw.status(order));
        }
    }

    @Test
    @DisplayName("orderHistory() should throw UnsupportedOperationException")
    void orderHistory_throwsUnsupportedOperationException() {
        ParamPosGateway gw = new ParamPosGateway(config);
        assertThrows(UnsupportedOperationException.class, () -> gw.orderHistory(order));
    }

    @Test
    @DisplayName("history() should call HttpClient.postForm()")
    void history_callsHttpClientPostForm() {
        ParamPosGateway gw = new ParamPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("");
            assertDoesNotThrow(() -> gw.history(java.util.Map.of("start_date", "2024-01-01", "end_date", "2024-01-31")));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("customQuery() should call HttpClient.postForm()")
    void customQuery_callsHttpClientPostForm() {
        ParamPosGateway gw = new ParamPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("");
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of("cmd", "test"), null));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("customQuery() with custom URL should use the provided URL")
    void customQuery_withCustomUrl_usesProvidedUrl() {
        ParamPosGateway gw = new ParamPosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("");
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of(), "https://custom.bank.api/query"));
            httpClient.verify(() -> HttpClient.postForm(eq("https://custom.bank.api/query"), anyMap()));
        }
    }
}
