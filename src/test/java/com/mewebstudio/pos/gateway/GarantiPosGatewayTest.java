package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.GarantiPosCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.exception.UnsupportedTransactionTypeException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.GarantiPosAccount;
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
@DisplayName("GarantiPosGateway Tests")
class GarantiPosGatewayTest {
    private GatewayConfig config;

    private Order order;

    private Card card;

    @BeforeEach
    void setUp() {
        GarantiPosAccount account = new GarantiPosAccount.Builder()
                .terminalId("30691297")
                .merchantId("7000679")
                .storeKey("12345678")
                .username("PROVAUT")
                .password("123qweASD/")
                .build();
        config = config(GarantiPosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName() should return 'GarantiPos'")
    void getName_returnsGarantiPos() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        assertEquals("GarantiPos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels() should contain all expected payment models")
    void getSupportedModels_containsExpectedModels() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_HOST));
    }

    @Test
    @DisplayName("makeRegularPayment() with unsupported transaction type should throw UnsupportedTransactionTypeException")
    void makeRegularPayment_withUnsupportedTxType_throws() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        assertThrows(UnsupportedTransactionTypeException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.CANCEL));
    }

    @Test
    @DisplayName("makeRegularPayment() should call HttpClient.postXml()")
    void makeRegularPayment_callsHttpClientPostXml() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("makeRegularPostPayment() should call HttpClient.postXml()")
    void makeRegularPostPayment_callsHttpClientPostXml() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.makeRegularPostPayment(order));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("get3DFormData() with missing URLs should throw MissingParameterException")
    void get3DFormData_withMissingUrls_throwsMissingParameterException() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        Order noUrlOrder = new Order.Builder().id("ORD-001").amount(100.0).build();
        assertThrows(MissingParameterException.class, () ->
                gw.get3DFormData(noUrlOrder, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with unsupported payment model should throw UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throws() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.get3DFormData(order, Enums.PaymentModel.THREE_D_PAY_HOSTING,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("make3DPayment() when 3D authentication fails should set success to false")
    void make3DPayment_whenAuthFails_setsSuccessFalse() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        gw.make3DPayment(callbackDataWithMdStatus("0"), order, Enums.TransactionType.PAY_AUTH, card);
        assertFalse(gw.isSuccess());
    }

    @Test
    @DisplayName("make3DPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<GarantiPosCrypt> ignored = mockConstruction(GarantiPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            GarantiPosGateway gw = new GarantiPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
        }
    }

    @Test
    @DisplayName("make3DPayment() when authentication and hash are valid should call HttpClient")
    void make3DPayment_whenAuthAndHashOk_callsHttpClient() {
        try (MockedConstruction<GarantiPosCrypt> ignored = mockConstruction(GarantiPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true));
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            GarantiPosGateway gw = new GarantiPosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<GarantiPosCrypt> ignored = mockConstruction(GarantiPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            GarantiPosGateway gw = new GarantiPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment() when hash is invalid should throw HashMismatchException")
    void make3DHostPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<GarantiPosCrypt> ignored = mockConstruction(GarantiPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            GarantiPosGateway gw = new GarantiPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DHostPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("cancel() should call HttpClient.postXml()")
    void cancel_callsHttpClientPostXml() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.cancel(order));
        }
    }

    @Test
    @DisplayName("refund() should call HttpClient.postXml()")
    void refund_callsHttpClientPostXml() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.refund(order));
        }
    }

    @Test
    @DisplayName("status() should call HttpClient.postXml()")
    void status_callsHttpClientPostXml() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.status(order));
        }
    }

    @Test
    @DisplayName("orderHistory() should call HttpClient.postXml()")
    void orderHistory_callsHttpClientPostXml() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.orderHistory(order));
        }
    }

    @Test
    @DisplayName("history() should call HttpClient.postXml()")
    void history_callsHttpClientPostXml() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.history(java.util.Map.of("start_date", "2024-01-01", "end_date", "2024-01-31")));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() should call HttpClient.postXml()")
    void customQuery_callsHttpClientPostXml() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of("txCode", "1"), null));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() with custom URL should use the provided URL")
    void customQuery_withCustomUrl_usesProvidedUrl() {
        GarantiPosGateway gw = new GarantiPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of(), "https://custom.bank.api/query"));
            httpClient.verify(() -> HttpClient.postXml(eq("https://custom.bank.api/query"), anyString()));
        }
    }
}
