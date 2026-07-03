package com.mewebstudio.pos.config;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.gateway.EstPosGateway;
import com.mewebstudio.pos.model.account.EstPosAccount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
@DisplayName("GatewayConfig Test")
class GatewayConfigTest {
    private EstPosAccount account;

    @BeforeEach
    void setUp() {
        account = new EstPosAccount.Builder()
                .clientId("700100000")
                .storeKey("SKEY123")
                .username("APIUSER")
                .password("APIPASS")
                .build();
    }

    @Test
    @DisplayName("Build with required fields succeeds")
    void build_withRequiredFields_succeeds() {
        GatewayConfig config = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(account)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com")
                .build();

        assertEquals(EstPosGateway.class, config.getGatewayClass());
        assertEquals(account, config.getAccount());
        assertFalse(config.isTestMode());
    }

    @Test
    @DisplayName("Build with test mode sets test mode to true")
    void build_withTestMode_setsTestModeTrue() {
        GatewayConfig config = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(account)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com")
                .testMode(true)
                .build();

        assertTrue(config.isTestMode());
    }

    @Test
    @DisplayName("Build without gateway class throws MissingParameterException")
    void build_withoutGatewayClass_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new GatewayConfig.Builder()
                .account(account)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com")
                .build());
    }

    @Test
    @DisplayName("Build without account throws MissingParameterException")
    void build_withoutAccount_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com")
                .build());
    }

    @Test
    @DisplayName("Build without endpoints throws MissingParameterException")
    void build_withoutEndpoints_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(account)
                .build());
    }

    @Test
    @DisplayName("Get endpoint URL returns configured URL for given payment model")
    void getEndpointUrl_returnsConfiguredUrl() {
        GatewayConfig config = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(account)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com/pay")
                .endpoint(Enums.PaymentModel.THREE_D_SECURE, "https://api.example.com/3d")
                .build();

        assertEquals("https://api.example.com/pay", config.getEndpointUrl(Enums.PaymentModel.NON_SECURE));
        assertEquals("https://api.example.com/3d", config.getEndpointUrl(Enums.PaymentModel.THREE_D_SECURE));
    }

    @Test
    @DisplayName("Get endpoint URL falls back to non-secure when model not configured")
    void getEndpointUrl_fallsBackToNonSecureWhenModelNotConfigured() {
        GatewayConfig config = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(account)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com/pay")
                .build();

        assertEquals("https://api.example.com/pay", config.getEndpointUrl(Enums.PaymentModel.THREE_D_SECURE));
    }

    @Test
    @DisplayName("Get endpoint URL throws MissingParameterException when no endpoint configured for model")
    void getEndpointUrl_throwsWhenNoEndpointConfigured() {
        GatewayConfig config = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(account)
                .endpoint(Enums.PaymentModel.THREE_D_SECURE, "https://api.example.com/3d")
                .build();

        assertThrows(MissingParameterException.class, () ->
                config.getEndpointUrl(Enums.PaymentModel.NON_SECURE));
    }

    @Test
    @DisplayName("Get endpoints returns an immutable map")
    void getEndpoints_returnsImmutableMap() {
        GatewayConfig config = new GatewayConfig.Builder()
                .gatewayClass(EstPosGateway.class)
                .account(account)
                .endpoint(Enums.PaymentModel.NON_SECURE, "https://api.example.com")
                .build();

        assertThrows(UnsupportedOperationException.class, () ->
                config.getEndpoints().put(Enums.PaymentModel.THREE_D_PAY, "https://other.com"));
    }
}
