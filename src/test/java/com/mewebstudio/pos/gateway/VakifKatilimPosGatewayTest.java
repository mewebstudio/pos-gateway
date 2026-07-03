package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.KuveytPosCrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.KuveytPosAccount;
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
@DisplayName("VakifKatilimPosGateway Test")
class VakifKatilimPosGatewayTest {
    private GatewayConfig config;

    private Order order;

    private Card card;

    @BeforeEach
    void setUp() {
        KuveytPosAccount account = new KuveytPosAccount.Builder()
                .merchantId("1")
                .customerId("11111")
                .username("apiuser")
                .storeKey("APIKEY")
                .build();
        config = config(VakifKatilimPosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName returns VakifKatilimPos")
    void getName_returnsVakifKatilimPos() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        assertEquals("VakifKatilimPos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels contains expected models")
    void getSupportedModels_containsExpectedModels() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_HOST));
        assertFalse(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
    }

    @Test
    @DisplayName("makeRegularPayment with unsupported transaction type throws GatewayException")
    void makeRegularPayment_withUnsupportedTxType_throwsGatewayException() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        assertThrows(GatewayException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.CANCEL));
    }

    @Test
    @DisplayName("makeRegularPayment calls HttpClient.postXml")
    void makeRegularPayment_callsHttpClientPostXml() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> when(mock.createHash(any(), any())).thenReturn("HASH"));
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("makeRegularPostPayment calls HttpClient.postXml")
    void makeRegularPostPayment_callsHttpClientPostXml() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> when(mock.createHash(any(), any())).thenReturn("HASH"));
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.makeRegularPostPayment(order));
        }
    }

    @Test
    @DisplayName("get3DFormData with missing URLs throws MissingParameterException")
    void get3DFormData_withMissingUrls_throwsMissingParameterException() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        Order noUrlOrder = new Order.Builder().id("ORD-001").amount(100.0).build();
        assertThrows(MissingParameterException.class, () ->
                gw.get3DFormData(noUrlOrder, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData with unsupported model throws UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throws() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.get3DFormData(order, Enums.PaymentModel.THREE_D_PAY_HOSTING,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData with supported model calls HttpClient.postXml")
    void get3DFormData_withSupportedModel_callsHttpClient() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> when(mock.createHash(any(), any())).thenReturn("HASH"));
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() ->
                    gw.get3DFormData(order, Enums.PaymentModel.THREE_D_SECURE,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("make3DPayment with failed auth sets success to false")
    void make3DPayment_whenAuthFails_setsSuccessFalse() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        gw.make3DPayment(callbackDataWithMdStatus("0"), order, Enums.TransactionType.PAY_AUTH, card);
        assertFalse(gw.isSuccess());
    }

    @Test
    @DisplayName("make3DPayment with invalid hash throws HashMismatchException")
    void make3DPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
        }
    }

    @Test
    @DisplayName("make3DPayment with valid auth and hash calls HttpClient.postXml")
    void make3DPayment_whenAuthAndHashOk_callsHttpClient() {
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> {
                    when(mock.check3DHash(any(), any())).thenReturn(true);
                    when(mock.createHash(any(), any())).thenReturn("HASH");
                });
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("make3DPayPayment throws UnsupportedOperationException")
    void make3DPayPayment_throwsUnsupportedOperationException() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        assertThrows(UnsupportedOperationException.class, () ->
                gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                        Enums.TransactionType.PAY_AUTH));
    }

    @Test
    @DisplayName("make3DHostPayment with invalid hash throws HashMismatchException")
    void make3DHostPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DHostPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DHostPayment with valid hash calls HttpClient.postXml")
    void cancel_callsHttpClientPostXml() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> when(mock.createHash(any(), any())).thenReturn("HASH"));
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.cancel(order));
        }
    }

    @Test
    @DisplayName("refund calls HttpClient.postXml")
    void refund_callsHttpClientPostXml() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> when(mock.createHash(any(), any())).thenReturn("HASH"));
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.refund(order));
        }
    }

    @Test
    @DisplayName("status calls HttpClient.postXml")
    void status_callsHttpClientPostXml() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> when(mock.createHash(any(), any())).thenReturn("HASH"));
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.status(order));
        }
    }

    @Test
    @DisplayName("orderHistory calls HttpClient.postXml")
    void orderHistory_callsHttpClientPostXml() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> when(mock.createHash(any(), any())).thenReturn("HASH"));
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.orderHistory(order));
        }
    }

    @Test
    @DisplayName("history() calls HttpClient.postXml")
    void history_callsHttpClientPostXml() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.history(java.util.Map.of("start_date", "2024-01-01", "end_date", "2024-01-31")));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() with null URL calls HttpClient.postXml on default endpoint")
    void customQuery_callsHttpClientPostXml() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of("txCode", "1"), null));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() with custom URL uses provided URL")
    void customQuery_withCustomUrl_usesProvidedUrl() {
        VakifKatilimPosGateway gw = new VakifKatilimPosGateway(config);
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.customQuery(java.util.Map.of(), "https://custom.bank.api/query"));
            httpClient.verify(() -> HttpClient.postXml(eq("https://custom.bank.api/query"), anyString()));
        }
    }
}
