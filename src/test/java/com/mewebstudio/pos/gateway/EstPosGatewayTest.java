package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.exception.UnsupportedTransactionTypeException;
import com.mewebstudio.pos.mapper.request.IRequestDataMapper;
import com.mewebstudio.pos.mapper.response.IResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.EstPosAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.mewebstudio.pos.gateway.AbstractBaseGateway.TX_APPROVED;
import static com.mewebstudio.pos.gateway.AbstractBaseGateway.TX_DECLINED;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EstPosGateway Tests")
class EstPosGatewayTest {
    @Mock
    private IRequestDataMapper requestDataMapper;

    @Mock
    private IResponseDataMapper responseDataMapper;

    @Mock
    private ICrypt crypt;

    private GatewayConfig config;
    private Order order;
    private Card card;

    /**
     * Static nested subclass so mock fields can be passed explicitly before super() runs.
     */
    @Gateway(name = "EstPos", accountClass = EstPosAccount.class)
    private static class TestableEstPosGateway extends EstPosGateway {
        private final ICrypt crypt;

        TestableEstPosGateway(GatewayConfig config, IRequestDataMapper req,
                              IResponseDataMapper resp, ICrypt crypt) {
            super(config, req, resp);
            this.crypt = crypt;
        }

        @Override
        protected ICrypt getCryptInstance() {
            return crypt;
        }
    }

    private TestableEstPosGateway gateway;

    @BeforeEach
    void setUp() {
        EstPosAccount account = new EstPosAccount.Builder()
                .clientId("700100000")
                .storeKey("SKEY123")
                .username("APIUSER")
                .password("APIPASS")
                .build();

        config = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(account)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com/pay")
                .endpoint(Enums.PaymentModel.THREE_D_SECURE, "https://api.example.com/3d")
                .build();

        order = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .currency(Enums.Currency.TRY)
                .successUrl("https://example.com/success")
                .failUrl("https://example.com/fail")
                .build();

        card = new Card.Builder()
                .number("5400619360964581")
                .expiryMonth("12")
                .expiryYear("30")
                .cvv("000")
                .build();

        gateway = new TestableEstPosGateway(config, requestDataMapper, responseDataMapper, crypt);
    }

    @Test
    @DisplayName("getSupportedModels() should contain all expected payment models")
    void getSupportedModels_containsAllExpectedModels() {
        assertTrue(gateway.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gateway.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
        assertTrue(gateway.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
        assertTrue(gateway.getSupportedModels().contains(Enums.PaymentModel.THREE_D_HOST));
        assertTrue(gateway.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY_HOSTING));
    }

    @Test
    @DisplayName("getName() should return 'EstPos'")
    void getName_returnsEstPos() {
        assertEquals("EstPos", gateway.getName());
    }

    @Test
    @DisplayName("makeRegularPayment() with unsupported transaction type should throw UnsupportedTransactionTypeException")
    void makeRegularPayment_withUnsupportedTxType_throwsUnsupportedTransactionTypeException() {
        assertThrows(UnsupportedTransactionTypeException.class, () ->
                gateway.makeRegularPayment(order, card, Enums.TransactionType.CANCEL));
    }

    @Test
    @DisplayName("makeRegularPayment() with PAY_AUTH should set success to true")
    void makeRegularPayment_withPayAuth_setsSuccessTrue() {
        Map<String, Object> requestData = Map.of("Type", "Auth");
        Map<String, Object> approvedResponse = responseWithStatus(TX_APPROVED);

        when(requestDataMapper.createNonSecurePaymentRequestData(any(), eq(order), eq(Enums.TransactionType.PAY_AUTH), eq(card)))
                .thenReturn(requestData);
        when(responseDataMapper.mapPaymentResponse(any(), eq(Enums.TransactionType.PAY_AUTH), eq(order)))
                .thenReturn(approvedResponse);

        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {

            httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn("<CC5Response/>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<CC5Request/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());

            gateway.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH);
        }

        assertTrue(gateway.isSuccess());
        assertEquals(TX_APPROVED, gateway.getResponse().get("status"));
    }

    @Test
    @DisplayName("makeRegularPayment() with declined response should set success to false")
    void makeRegularPayment_withDeclinedResponse_setsSuccessFalse() {
        Map<String, Object> requestData = Map.of("Type", "Auth");
        Map<String, Object> declinedResponse = responseWithStatus(TX_DECLINED);

        when(requestDataMapper.createNonSecurePaymentRequestData(any(), eq(order), eq(Enums.TransactionType.PAY_AUTH), eq(card)))
                .thenReturn(requestData);
        when(responseDataMapper.mapPaymentResponse(any(), eq(Enums.TransactionType.PAY_AUTH), eq(order)))
                .thenReturn(declinedResponse);

        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {

            httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn("<CC5Response/>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<CC5Request/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());

            gateway.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH);
        }

        assertFalse(gateway.isSuccess());
        assertEquals(TX_DECLINED, gateway.getResponse().get("status"));
    }

    @Test
    @DisplayName("get3DFormData() with valid order should delegate to request mapper")
    void get3DFormData_withValidOrder_delegatesToRequestMapper() {
        ThreeDFormData expected = new ThreeDFormData("https://bank.com/3d", "POST", Map.of("key", "val"));
        when(requestDataMapper.create3DFormData(any(), eq(order), eq(Enums.PaymentModel.THREE_D_SECURE),
                eq(Enums.TransactionType.PAY_AUTH), anyString(), eq(card)))
                .thenReturn(expected);

        ThreeDFormData result = gateway.get3DFormData(order, Enums.PaymentModel.THREE_D_SECURE,
                Enums.TransactionType.PAY_AUTH, card);

        assertSame(expected, result);
    }

    @Test
    @DisplayName("get3DFormData() with missing success URL should throw MissingParameterException")
    void get3DFormData_withMissingSuccessUrl_throwsMissingParameterException() {
        Order orderWithoutUrls = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .failUrl("https://example.com/fail")
                .build();

        assertThrows(MissingParameterException.class, () ->
                gateway.get3DFormData(orderWithoutUrls, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("get3DFormData() with unsupported payment model should throw UnsupportedPaymentModelException")
    void get3DFormData_withUnsupportedModel_throwsUnsupportedPaymentModelException() {
        GatewayConfig limitedConfig = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(config.getAccount())
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com/pay")
                .build();

        EstPosGateway limitedGateway = new NonSecureOnlyGateway(
                limitedConfig, requestDataMapper, responseDataMapper, crypt);

        assertThrows(UnsupportedPaymentModelException.class, () ->
                limitedGateway.get3DFormData(order, Enums.PaymentModel.THREE_D_SECURE,
                        Enums.TransactionType.PAY_AUTH, card));
    }

    @Gateway(name = "EstPos", accountClass = EstPosAccount.class)
    private static class NonSecureOnlyGateway extends TestableEstPosGateway {
        NonSecureOnlyGateway(GatewayConfig config, IRequestDataMapper req,
                             IResponseDataMapper resp, ICrypt crypt) {
            super(config, req, resp, crypt);
        }

        @Override
        public java.util.List<Enums.PaymentModel> getSupportedModels() {
            return java.util.List.of(Enums.PaymentModel.NON_SECURE);
        }
    }

    @Test
    @DisplayName("make3DPayment() when 3D authentication fails should set success to false")
    void make3DPayment_whenAuthFails_setsSuccessFalse() {
        Map<String, String> callbackData = Map.of("mdStatus", "0");

        gateway.make3DPayment(callbackData, order, Enums.TransactionType.PAY_AUTH, card);

        assertFalse(gateway.isSuccess());
        assertEquals(TX_DECLINED, gateway.getResponse().get("status"));
    }

    @Test
    @DisplayName("make3DPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayment_whenHashMismatch_throwsHashMismatchException() {
        Map<String, String> callbackData = Map.of("mdStatus", "1");
        when(crypt.check3DHash(any(), eq(callbackData))).thenReturn(false);

        assertThrows(HashMismatchException.class, () ->
                gateway.make3DPayment(callbackData, order, Enums.TransactionType.PAY_AUTH, card));
    }

    @Test
    @DisplayName("make3DPayment() when authentication succeeds should set success to true")
    void make3DPayment_whenAuthSucceeds_setsSuccessTrue() {
        Map<String, String> callbackData = Map.of("mdStatus", "1");
        Map<String, Object> approvedResponse = responseWithStatus(TX_APPROVED);

        when(crypt.check3DHash(any(), eq(callbackData))).thenReturn(true);
        when(requestDataMapper.create3DPaymentRequestData(any(), eq(order), eq(Enums.TransactionType.PAY_AUTH), eq(callbackData)))
                .thenReturn(Map.of());
        when(responseDataMapper.map3DPaymentData(eq(callbackData), any(), eq(Enums.TransactionType.PAY_AUTH), eq(order)))
                .thenReturn(approvedResponse);

        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {

            httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn("<CC5Response/>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<CC5Request/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());

            gateway.make3DPayment(callbackData, order, Enums.TransactionType.PAY_AUTH, card);
        }

        assertTrue(gateway.isSuccess());
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is valid should set success to true")
    void make3DPayPayment_whenHashValid_setsSuccessTrue() {
        Map<String, String> callbackData = Map.of("mdStatus", "1");
        Map<String, Object> approvedResponse = responseWithStatus(TX_APPROVED);

        when(crypt.check3DHash(any(), eq(callbackData))).thenReturn(true);
        when(responseDataMapper.map3DPayResponseData(eq(callbackData), eq(Enums.TransactionType.PAY_AUTH), eq(order)))
                .thenReturn(approvedResponse);

        gateway.make3DPayPayment(callbackData, order, Enums.TransactionType.PAY_AUTH);

        assertTrue(gateway.isSuccess());
        assertEquals(TX_APPROVED, gateway.getResponse().get("status"));
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayPayment_whenHashInvalid_throwsHashMismatchException() {
        Map<String, String> callbackData = Map.of("mdStatus", "1");
        when(crypt.check3DHash(any(), eq(callbackData))).thenReturn(false);

        assertThrows(HashMismatchException.class, () ->
                gateway.make3DPayPayment(callbackData, order, Enums.TransactionType.PAY_AUTH));
    }

    @Test
    @DisplayName("make3DHostPayment() when hash is valid should set success to true")
    void make3DHostPayment_whenHashValid_setsSuccessTrue() {
        Map<String, String> callbackData = Map.of("mdStatus", "1");
        Map<String, Object> approvedResponse = responseWithStatus(TX_APPROVED);

        when(crypt.check3DHash(any(), eq(callbackData))).thenReturn(true);
        when(responseDataMapper.map3DHostResponseData(eq(callbackData), eq(Enums.TransactionType.PAY_AUTH), eq(order)))
                .thenReturn(approvedResponse);

        gateway.make3DHostPayment(callbackData, order, Enums.TransactionType.PAY_AUTH);

        assertTrue(gateway.isSuccess());
    }

    @Test
    @DisplayName("make3DHostPayment() when hash is invalid should throw HashMismatchException")
    void make3DHostPayment_whenHashInvalid_throwsHashMismatchException() {
        Map<String, String> callbackData = Map.of("mdStatus", "1");
        when(crypt.check3DHash(any(), eq(callbackData))).thenReturn(false);

        assertThrows(HashMismatchException.class, () ->
                gateway.make3DHostPayment(callbackData, order, Enums.TransactionType.PAY_AUTH));
    }

    @Test
    @DisplayName("cancel() with approved response should set success to true")
    void cancel_withApprovedResponse_setsSuccessTrue() {
        Map<String, Object> approvedResponse = responseWithStatus(TX_APPROVED);

        when(requestDataMapper.createCancelRequestData(any(), eq(order))).thenReturn(Map.of());
        when(responseDataMapper.mapCancelResponse(any())).thenReturn(approvedResponse);

        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {

            httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn("<CC5Response/>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<CC5Request/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());

            gateway.cancel(order);
        }

        assertTrue(gateway.isSuccess());
    }

    @Test
    @DisplayName("refund() with approved response should set success to true")
    void refund_withApprovedResponse_setsSuccessTrue() {
        Map<String, Object> approvedResponse = responseWithStatus(TX_APPROVED);

        when(requestDataMapper.createRefundRequestData(any(), eq(order), eq(Enums.TransactionType.REFUND)))
                .thenReturn(Map.of());
        when(responseDataMapper.mapRefundResponse(any())).thenReturn(approvedResponse);

        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {

            httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn("<CC5Response/>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<CC5Request/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());

            gateway.refund(order);
        }

        assertTrue(gateway.isSuccess());
    }

    @Test
    @DisplayName("status() with approved response should set success to true")
    void status_withApprovedResponse_setsSuccessTrue() {
        Map<String, Object> approvedResponse = responseWithStatus(TX_APPROVED);

        when(requestDataMapper.createStatusRequestData(any(), eq(order))).thenReturn(Map.of());
        when(responseDataMapper.mapStatusResponse(any())).thenReturn(approvedResponse);

        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {

            httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn("<CC5Response/>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<CC5Request/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());

            gateway.status(order);
        }

        assertTrue(gateway.isSuccess());
    }

    @Test
    @DisplayName("orderHistory() with approved response should set success to true")
    void orderHistory_withApprovedResponse_setsSuccessTrue() {
        Map<String, Object> approvedResponse = responseWithStatus(TX_APPROVED);

        when(requestDataMapper.createOrderHistoryRequestData(any(), eq(order))).thenReturn(Map.of());
        when(responseDataMapper.mapOrderHistoryResponse(any())).thenReturn(approvedResponse);

        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {

            httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn("<CC5Response/>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<CC5Request/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());

            gateway.orderHistory(order);
        }

        assertTrue(gateway.isSuccess());
    }

    @Test
    @DisplayName("makeRegularPayment() with wrong account type should throw IllegalStateException")
    void constructor_withWrongAccountType_throwsIllegalStateException() {
        com.mewebstudio.pos.model.account.GarantiPosAccount wrongAccount =
                new com.mewebstudio.pos.model.account.GarantiPosAccount.Builder()
                        .merchantId("123")
                        .terminalId("456")
                        .storeKey("key")
                        .username("user")
                        .password("pass")
                        .build();

        GatewayConfig wrongConfig = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(wrongAccount)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com")
                .build();

        TestableEstPosGateway gw = new TestableEstPosGateway(
                wrongConfig, requestDataMapper, responseDataMapper, crypt);

        assertThrows(IllegalStateException.class, () ->
                gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
    }

    @Test
    @DisplayName("customQuery() should call HttpClient.postXml()")
    void customQuery_callsHttpClientPostXml() {
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {
            httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn("<CC5Response/>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<CC5Request/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());
            assertDoesNotThrow(() -> gateway.customQuery(Map.of("extra", "field"), null));
            httpClient.verify(() -> HttpClient.postXml(anyString(), anyString()));
        }
    }

    @Test
    @DisplayName("customQuery() with custom URL should use the provided URL")
    void customQuery_withCustomUrl_usesProvidedUrl() {
        try (MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
             MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class)) {
            httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn("<CC5Response/>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<CC5Request/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());
            assertDoesNotThrow(() -> gateway.customQuery(Map.of(), "https://custom.bank.api/query"));
            httpClient.verify(() -> HttpClient.postXml(eq("https://custom.bank.api/query"), anyString()));
        }
    }

    private Map<String, Object> responseWithStatus(String status) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", status);
        return response;
    }
}
