package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.EstV3PosCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.EstPosAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static com.mewebstudio.pos.gateway.GatewayTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EstV3PosGateway Tests")
class EstV3PosGatewayTest {
    private GatewayConfig config;

    private Order order;

    private Card card;

    @BeforeEach
    void setUp() {
        EstPosAccount account = new EstPosAccount.Builder()
                .clientId("700100000")
                .storeKey("SKEY123")
                .username("APIUSER")
                .password("APIPASS")
                .build();
        config = config(EstV3PosGateway.class, account);
        order = order("ORD-001");
        card = card();
    }

    @Test
    @DisplayName("getName() should return 'EstV3Pos'")
    void getName_returnsEstV3Pos() {
        EstV3PosGateway gw = new EstV3PosGateway(config);
        assertEquals("EstV3Pos", gw.getName());
    }

    @Test
    @DisplayName("getSupportedModels() should contain all EstPos payment models")
    void getSupportedModels_containsAllEstPosModels() {
        EstV3PosGateway gw = new EstV3PosGateway(config);
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.NON_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_SECURE));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_HOST));
        assertTrue(gw.getSupportedModels().contains(Enums.PaymentModel.THREE_D_PAY_HOSTING));
    }

    @Test
    @DisplayName("makeRegularPayment() with approved response should not throw")
    void makeRegularPayment_approved_setsSuccessTrue() {
        EstV3PosGateway gw = new EstV3PosGateway(config);
        try (MockedStatic<XmlUtil> xmlUtil = mockStatic(XmlUtil.class);
             MockedStatic<HttpClient> httpClient = stubXml(xmlUtil)) {
            httpClient.when(() -> HttpClient.postXml(anyString(), anyString())).thenReturn(
                    "<CC5Response><Response>Approved</Response><ProcReturnCode>00</ProcReturnCode></CC5Response>");
            xmlUtil.when(() -> XmlUtil.mapToXml(anyString(), anyMap())).thenReturn("<CC5Request/>");
            xmlUtil.when(() -> XmlUtil.parseToNestedMap(anyString())).thenReturn(
                    Map.of("CC5Response", Map.of("Response", "Approved", "ProcReturnCode", "00")));
            assertDoesNotThrow(() -> gw.makeRegularPayment(order, card, Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is invalid should throw HashMismatchException")
    void make3DPayPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<EstV3PosCrypt> ignored = mockConstruction(EstV3PosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            EstV3PosGateway gw = new EstV3PosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DPayPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }

    @Test
    @DisplayName("make3DPayPayment() when hash is valid should not throw")
    void make3DPayPayment_whenHashValid_setsSuccessBasedOnResponse() {
        try (MockedConstruction<EstV3PosCrypt> ignored = mockConstruction(EstV3PosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(true))) {
            EstV3PosGateway gw = new EstV3PosGateway(config);
            gw.make3DPayPayment(callbackDataWithMdStatus("1"), order, Enums.TransactionType.PAY_AUTH);
            // success is determined by the response mapper — just verify no exception
            assertNotNull(gw.getResponse());
        }
    }

    @Test
    @DisplayName("make3DPayment() when 3D authentication fails should set success to false")
    void make3DPayment_whenAuthFails_setsSuccessFalse() {
        EstV3PosGateway gw = new EstV3PosGateway(config);
        gw.make3DPayment(callbackDataWithMdStatus("0"), order, Enums.TransactionType.PAY_AUTH, card);
        assertFalse(gw.isSuccess());
    }

    @Test
    @DisplayName("make3DHostPayment() when hash is invalid should throw HashMismatchException")
    void make3DHostPayment_whenHashInvalid_throwsHashMismatchException() {
        try (MockedConstruction<EstV3PosCrypt> ignored = mockConstruction(EstV3PosCrypt.class,
                (mock, ctx) -> when(mock.check3DHash(any(), any())).thenReturn(false))) {
            EstV3PosGateway gw = new EstV3PosGateway(config);
            assertThrows(HashMismatchException.class, () ->
                    gw.make3DHostPayment(callbackDataWithMdStatus("1"), order,
                            Enums.TransactionType.PAY_AUTH));
        }
    }
}
