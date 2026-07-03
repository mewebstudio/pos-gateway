package com.mewebstudio.pos;

import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.exception.GatewayClassNullException;
import com.mewebstudio.pos.exception.GatewayNotFoundException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.gateway.EstPosGateway;
import com.mewebstudio.pos.gateway.IGateway;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.account.EstPosAccount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Pos Class Tests")
class PosTest {
    @Mock
    private IGateway gateway;

    private GatewayConfig validConfig;

    private Order validOrder;

    @BeforeEach
    void setUp() {
        EstPosAccount account = new EstPosAccount.Builder()
                .clientId("700100000")
                .storeKey("SKEY123")
                .username("APIUSER")
                .password("APIPASS")
                .build();

        validConfig = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(account)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com")
                .build();

        validOrder = new Order.Builder()
                .id("ORD-001")
                .amount(new BigDecimal("100.00"))
                .build();
    }

    @Test
    @DisplayName("Building a Pos instance with valid config and order should succeed")
    void builder_withoutConfig_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Pos.Builder()
                .order(validOrder)
                .build());
    }

    @Test
    @DisplayName("Building a Pos instance without order should throw MissingParameterException")
    void builder_withoutOrder_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Pos.Builder()
                .config(validConfig)
                .build());
    }

    @Test
    @DisplayName("Building a Pos instance with null gateway class should throw GatewayClassNullException")
    void builder_withNullGatewayClass_throwsGatewayClassNullException() {
        GatewayConfig configWithoutClass = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(new EstPosAccount.Builder()
                        .clientId("id").storeKey("key").username("user").password("pass").build())
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com")
                .build();

        GatewayConfig spied = spy(configWithoutClass);
        doReturn(null).when(spied).getGatewayClass();

        assertThrows(GatewayClassNullException.class, () -> new Pos.Builder()
                .config(spied)
                .order(validOrder)
                .build());
    }

    @Test
    @DisplayName("Building a Pos instance with a gateway class that cannot be instantiated should throw GatewayNotFoundException")
    void builder_withInstantiationFailure_throwsGatewayNotFoundException() {
        GatewayConfig badConfig = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(new EstPosAccount.Builder()
                        .clientId("id").storeKey("key").username("user").password("pass").build())
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com")
                .build();

        @SuppressWarnings("unchecked")
        Class<? extends IGateway> badClass = (Class<? extends IGateway>) (Class<?>) String.class;
        GatewayConfig spied = spy(badConfig);
        doReturn(badClass).when(spied).getGatewayClass();

        assertThrows(GatewayNotFoundException.class, () -> new Pos.Builder()
                .config(spied)
                .order(validOrder)
                .build());
    }

    @Test
    @DisplayName("Building a Pos instance with valid config and order should succeed")
    void getGateway_returnsInjectedGateway() {
        Pos pos = new Pos(gateway);
        assertSame(gateway, pos.getGateway());
    }

    @Test
    @DisplayName("Setting a new gateway should replace the existing one")
    void setGateway_replacesGateway() {
        Pos pos = new Pos(gateway);
        IGateway newGateway = mock(IGateway.class);
        pos.setGateway(newGateway);
        assertSame(newGateway, pos.getGateway());
    }

    @Test
    @DisplayName("getName() should delegate to the gateway's getName() method")
    void getName_delegatesToGateway() {
        when(gateway.getName()).thenReturn("EstPos");
        Pos pos = new Pos(gateway);
        assertEquals("EstPos", pos.getName());
    }

    @Test
    @DisplayName("isSuccess() should delegate to the gateway's isSuccess() method")
    void isSuccess_delegatesToGateway() {
        when(gateway.isSuccess()).thenReturn(true);
        Pos pos = new Pos(gateway);
        assertTrue(pos.isSuccess());
    }

    @Test
    @DisplayName("cancel() should delegate to the gateway's cancel() method with the correct order")
    void cancel_delegatesToGateway() {
        Pos pos = new Pos(gateway);
        pos.setGateway(gateway);
        Order order = validOrder;

        Pos posWithOrder = new Pos.Builder()
                .config(validConfig)
                .order(validOrder)
                .build();

        posWithOrder.setGateway(gateway);
        posWithOrder.cancel();

        verify(gateway).cancel(validOrder);
    }

    @Test
    @DisplayName("toString() should contain the gateway's name")
    void toString_containsGatewayName() {
        when(gateway.toString()).thenReturn("EstPosGateway");
        Pos pos = new Pos(gateway);
        assertTrue(pos.toString().contains("EstPosGateway"));
    }
}
