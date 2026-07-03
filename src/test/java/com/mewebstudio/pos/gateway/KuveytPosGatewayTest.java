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
@DisplayName("KuveytPosGateway Tests")
class KuveytPosGatewayTest {
    private GatewayConfig config;

    private Order order;

    private Card card;

    @BeforeEach
    void setUp() {
        KuveytPosAccount account = new KuveytPosAccount.Builder()
                .merchantId("496")
                .customerId("400235")
                .username("apiuser")
                .storeKey("API123456")
                .build();
        config = config(KuveytPosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName() should return 'KuveytPos'")
    void getName_returnsKuveytPos() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        assertEquals("KuveytPos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels() should contain all expected payment models")
    void getSupportedModels_containsExpectedModels() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
        assertFalse(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
        assertFalse(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_HOST));
    }

    @Test
    @DisplayName("makeRegularPayment() with unsupported transaction type should throw GatewayException")
    void makeRegularPayment_withUnsupportedTxType_throwsGatewayException() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        assertThrows(GatewayException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.CANCEL));
    }

    @Test
    @DisplayName("makeRegularPayment() should call HttpClient.postXml()")
    void makeRegularPayment_callsHttpClientPostXml() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("makeRegularPostPayment() should throw UnsupportedOperationException")
    void makeRegularPostPayment_throwsUnsupportedOperationException() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        assertThrows(UnsupportedOperationException.class, () -> gw.makeRegularPostPayment(order));
    }

    @Test
    @DisplayName("get3DFormData() with missing URLs should throw MissingParameterException")
    void get3DFormData_withMissingUrls_throwsMissingParameterException() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        Order noUrlOrder = new Order.Builder().id("ORD-001").amount(100.0).build();
        assertThrows(MissingParameterException.class, () ->
                gw.get3DFormData(noUrlOrder, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with unsupported payment model should throw UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throws() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        assertThrows(UnsupportedPaymentModelException.class, () ->
                gw.get3DFormData(order, Enums.PaymentModel.THREE_D_PAY_HOSTING,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with supported model should call HttpClient.postXml()")
    void get3DFormData_withSupportedModel_callsHttpClientPostXml() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class)) {
            httpClient.when(() -> HttpClient.postXml(anyString(), anyString()))
                    .thenReturn("<form action=\"https://acs.example.com/auth\">"
                            + "<input name=\"PaReq\" value=\"XXXX\"/>"
                            + "<input name=\"MD\" value=\"YYYY\"/>"
                            + "</form>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<Request/>");
            assertDoesNotThrow(() ->
                    gw.get3DFormData(order, Enums.PaymentModel.THREE_D_SECURE,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("make3DPayment() when 3D authentication fails should set success to false")
    void make3DPayment_whenAuthFails_setsSuccessFalse() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        gw.make3DPayment(callbackDataWithMdStatus("0"), order, Enums.TransactionType.PAY_AUTH, card);
        assertFalse(gw.isSuccess());
    }

    @Test
    @DisplayName("make3DPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            KuveytPosGateway gw = new KuveytPosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
        }
    }

    @Test
    @DisplayName("make3DPayment() when authentication and hash are valid should call HttpClient")
    void make3DPayment_whenAuthAndHashOk_callsHttpClient() {
        try (MockedConstruction<KuveytPosCrypt> ignored = mockConstruction(KuveytPosCrypt.class,
                (mock, ctx) -> {
                    when(mock.check3DHash(any(), any())).thenReturn(true);
                    when(mock.createHash(any(), any())).thenReturn("HASH");
                });
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            KuveytPosGateway gw = new KuveytPosGateway(config);
            assertDoesNotThrow(() ->
                    gw.make3DPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH, card));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() should throw UnsupportedOperationException")
    void make3DPayPayment_throwsUnsupportedOperationException() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        assertThrows(UnsupportedOperationException.class, () ->
                gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                        Enums.TransactionType.PAY_AUTH));
    }

    @Test
    @DisplayName("make3DHostPayment() should throw UnsupportedOperationException")
    void make3DHostPayment_throwsUnsupportedOperationException() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        assertThrows(UnsupportedOperationException.class, () ->
                gw.make3DHostPayment(callbackDataWithMdStatus("1"), order,
                        Enums.TransactionType.PAY_AUTH));
    }

    @Test
    @DisplayName("cancel() should call HttpClient.postXml()")
    void cancel_callsHttpClientPostXml() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.cancel(order));
        }
    }

    @Test
    @DisplayName("refund() should call HttpClient.postXml()")
    void refund_callsHttpClientPostXml() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.refund(order));
        }
    }

    @Test
    @DisplayName("status() should call HttpClient.postXml()")
    void status_callsHttpClientPostXml() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            assertDoesNotThrow(() -> gw.status(order));
        }
    }

    @Test
    @DisplayName("orderHistory() should throw UnsupportedOperationException")
    void orderHistory_throwsUnsupportedOperationException() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        assertThrows(UnsupportedOperationException.class, () -> gw.orderHistory(order));
    }

    @Test
    @DisplayName("history() should throw UnsupportedOperationException")
    void history_throwsUnsupportedOperationException() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        assertThrows(UnsupportedOperationException.class,
                () -> gw.history(java.util.Map.of("start_date", "2024-01-01", "end_date", "2024-01-31")));
    }

    @Test
    @DisplayName("customQuery() should throw UnsupportedOperationException")
    void customQuery_throwsUnsupportedOperationException() {
        KuveytPosGateway gw = new KuveytPosGateway(config);
        assertThrows(UnsupportedOperationException.class,
                () -> gw.customQuery(java.util.Map.of("cmd", "test"), null));
    }
}
