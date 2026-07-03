package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.PayFlexCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.exception.GatewayException;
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
@DisplayName("PayFlexV4PosGateway Tests")
class PayFlexV4PosGatewayTest {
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
        config = config(PayFlexV4PosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName() should return 'PayFlexV4Pos'")
    void getName_returnsPayFlexV4Pos() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        assertEquals("PayFlexV4Pos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels() should contain all expected payment models")
    void getSupportedModels_containsExpectedModels() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
    }

    @Test
    @DisplayName("makeRegularPayment() with unsupported transaction type should throw GatewayException")
    void makeRegularPayment_withUnsupportedTxType_throwsGatewayException() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        assertThrows(GatewayException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.CANCEL));
    }

    @Test
    @DisplayName("makeRegularPayment() should call HttpClient.postForm()")
    void makeRegularPayment_callsHttpClientPostForm() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            assertDoesNotThrow(() -> gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("makeRegularPostPayment() should call HttpClient.postForm()")
    void makeRegularPostPayment_callsHttpClientPostForm() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            assertDoesNotThrow(() -> gw.makeRegularPostPayment(order));
        }
    }

    @Test
    @DisplayName("get3DFormData() with missing URLs should throw MissingParameterException")
    void get3DFormData_withMissingUrls_throwsMissingParameterException() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        Order noUrlOrder = new Order.Builder().id("ORD-001").amount(100.0).build();
        assertThrows(MissingParameterException.class, () ->
                gw.get3DFormData(noUrlOrder, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with unsupported payment model should throw UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throws() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.get3DFormData(order, Enums.PaymentModel.THREE_D_PAY_HOSTING,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with supported model should call HttpClient and XmlUtil")
    void get3DFormData_withSupportedModel_callsHttpClientAndXmlUtil() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("<VERes/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(
                    java.util.Map.of("ACSUrl", "https://acs.example.com/3d",
                            "PaReq", "XXXX", "MD", "YYYY"));
            assertDoesNotThrow(() ->
                    gw.get3DFormData(order, Enums.PaymentModel.THREE_D_SECURE,
                            Enums.TransactionType.PAY_AUTH, card));
        }
    }

    @Test
    @DisplayName("make3DPayment() when 3D authentication fails should set success to false")
    void make3DPayment_whenAuthFails_setsSuccessFalse() {
        try (MockedConstruction<PayFlexCrypt> ignored = mockConstruction(PayFlexCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true))) {
            PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
            gw.make3DPayment(callbackDataWithMdStatus("0"), order, Enums.TransactionType.PAY_AUTH, card);
            assertFalse(gw.isSuccess());
        }
    }

    @Test
    @DisplayName("make3DPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<PayFlexCrypt> ignored = mockConstruction(PayFlexCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
        }
    }

    @Test
    @DisplayName("make3DPayment() when authentication and hash are valid should call HttpClient")
    void make3DPayment_whenAuthAndHashOk_callsHttpClient() {
        try (MockedConstruction<PayFlexCrypt> ignored = mockConstruction(PayFlexCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true));
             MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<PayFlexCrypt> ignored = mockConstruction(PayFlexCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment() should throw UnsupportedOperationException")
    void make3DHostPayment_throwsUnsupportedOperationException() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        assertThrows(UnsupportedOperationException.class, () ->
                gw.make3DHostPayment(callbackDataWithMdStatus("1"), order, Enums.TransactionType.PAY_AUTH));
    }

    @Test
    @DisplayName("cancel() should call HttpClient.postForm()")
    void cancel_callsHttpClientPostForm() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            assertDoesNotThrow(() -> gw.cancel(order));
        }
    }

    @Test
    @DisplayName("refund() should call HttpClient.postForm()")
    void refund_callsHttpClientPostForm() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            assertDoesNotThrow(() -> gw.refund(order));
        }
    }

    @Test
    @DisplayName("status() should call HttpClient.postForm()")
    void status_callsHttpClientPostForm() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
            assertDoesNotThrow(() -> gw.status(order));
        }
    }

    @Test
    @DisplayName("orderHistory() should throw UnsupportedOperationException")
    void orderHistory_throwsUnsupportedOperationException() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        assertThrows(UnsupportedOperationException.class, () -> gw.orderHistory(order));
    }

    @Test
    @DisplayName("customQuery() should call HttpClient.postForm()")
    void customQuery_callsHttpClientPostForm() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("");
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of("cmd", "test"), null));
            httpClient.verify(() -> HttpClient.postForm(anyString(), anyMap()));
        }
    }

    @Test
    @DisplayName("customQuery() with custom URL should use the provided URL")
    void customQuery_withCustomUrl_usesProvidedUrl() {
        PayFlexV4PosGateway gw = new PayFlexV4PosGateway(config);
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("");
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of(), "https://custom.bank.api/query"));
            httpClient.verify(() -> HttpClient.postForm(eq("https://custom.bank.api/query"), anyMap()));
        }
    }
}
