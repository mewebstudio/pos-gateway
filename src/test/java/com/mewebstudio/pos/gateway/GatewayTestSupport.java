package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;
import org.mockito.MockedStatic;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;

/**
 * Shared test utilities for gateway unit tests.
 */
class GatewayTestSupport {
    static Order order(String id) {
        return new Order.Builder()
                .id(id)
                .amount(new BigDecimal("100.00"))
                .currency(Enums.Currency.TRY)
                .successUrl("https://example.com/success")
                .failUrl("https://example.com/fail")
                .build();
    }

    static Card card() {
        return new Card.Builder()
                .number("5400619360964581")
                .expiryMonth("12")
                .expiryYear("30")
                .cvv("000")
                .type(Enums.CardType.CREDIT)
                .provider(Enums.CardProvider.MASTERCARD)
                .build();
    }

    static GatewayConfig config(Class<? extends IGateway> gatewayClass, IAccount account) {
        return new GatewayConfig.Builder()
                .gatewayClass(gatewayClass)
                .account(account)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com/pay")
                .endpoint(Enums.PaymentModel.THREE_D_SECURE, "https://api.example.com/3d")
                .endpoint(Enums.PaymentModel.THREE_D_PAY, "https://api.example.com/3dpay")
                .endpoint(Enums.PaymentModel.THREE_D_HOST, "https://api.example.com/3dhost")
                .build();
    }

    static Map<String, String> callbackDataWithMdStatus(String mdStatus) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("mdStatus", mdStatus);
        data.put("oid", "ORD-001");
        return data;
    }

    /**
     * Stubs HttpClient.postXml and XmlUtil methods for XML-based gateways.
     */
    static MockedStatic<HttpClient> stubXml(MockedStatic<XmlUtil> xmlUtil) {
        MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
        httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn("<Response/>");
        xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<Request/>");
        xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());
        return httpClient;
    }

    /**
     * Stubs HttpClient.postJson for JSON-based gateways.
     */
    static MockedStatic<HttpClient> stubJson() {
        MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
        httpClient.when(() -> HttpClient.postJson(anyString(), anyString())).thenReturn("{}");
        return httpClient;
    }

    /**
     * Stubs HttpClient.postForm for form-based gateways.
     */
    static MockedStatic<HttpClient> stubForm(MockedStatic<XmlUtil> xmlUtil) {
        MockedStatic<HttpClient> httpClient = mockStatic(HttpClient.class);
        httpClient.when(() -> HttpClient.postForm(anyString(), anyMap())).thenReturn("{}");
        xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<Request/>");
        xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(Map.of());
        return httpClient;
    }
}
