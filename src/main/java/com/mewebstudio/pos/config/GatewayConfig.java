package com.mewebstudio.pos.config;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.gateway.IGateway;
import com.mewebstudio.pos.model.account.IAccount;

import java.util.HashMap;
import java.util.Map;

/**
 * GatewayConfig.
 *
 * <p>Configuration class for a payment gateway instance.</p>
 * <p>Holds the gateway class, account credentials, endpoint URLs, and test mode flag.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see IGateway
 * @see IAccount
 */
public class GatewayConfig {
    private final Class<? extends IGateway> gatewayClass;

    private final IAccount account;

    /**
     * Endpoint URLs keyed by payment model.
     * e.g. NON_SECURE -&gt; "https://api.bank.com/payment"
     * THREE_D_SECURE -&gt; "https://3d.bank.com/gate"
     */
    private final Map<Enums.PaymentModel, String> endpoints;

    private final boolean testMode;

    /**
     * Constructs a GatewayConfig from the builder.
     *
     * @param builder the builder instance
     */
    private GatewayConfig(Builder builder) {
        this.gatewayClass = builder.gatewayClass;
        this.account = builder.account;
        this.endpoints = Map.copyOf(builder.endpoints);
        this.testMode = builder.testMode;
    }

    /**
     * Returns the gateway implementation class.
     *
     * @return gateway class
     */
    public Class<? extends IGateway> getGatewayClass() {
        return gatewayClass;
    }

    /**
     * Returns the account credentials for this configuration.
     *
     * @return account instance
     */
    public IAccount getAccount() {
        return account;
    }

    /**
     * Returns the endpoint URL map keyed by payment model.
     *
     * @return immutable endpoint map
     */
    public Map<Enums.PaymentModel, String> getEndpoints() {
        return endpoints;
    }

    /**
     * Returns whether this configuration runs in test (sandbox) mode.
     *
     * @return {@code true} if test mode is active
     */
    public boolean isTestMode() {
        return testMode;
    }

    /**
     * Returns the endpoint URL for the given payment model.
     *
     * <p>Falls back to the {@code NON_SECURE} endpoint if no specific URL is
     * configured for {@code model}.</p>
     *
     * @param model payment model
     * @return endpoint URL
     * @throws MissingParameterException if no endpoint is configured for the model
     */
    public String getEndpointUrl(Enums.PaymentModel model) {
        String url = endpoints.get(model);
        if (url == null) {
            url = endpoints.get(Enums.PaymentModel.NON_SECURE);
        }
        if (url == null) {
            throw new MissingParameterException("No endpoint configured for payment model: " + model);
        }
        return url;
    }

    /**
     * GatewayConfig builder.
     *
     * @see GatewayConfig
     */
    public static class Builder {

        private Class<? extends IGateway> gatewayClass;

        private IAccount account;

        private final Map<Enums.PaymentModel, String> endpoints = new HashMap<>();

        private boolean testMode = false;

        /**
         * Sets the gateway class.
         *
         * @param gatewayClass class implementing {@link IGateway}
         * @return this builder
         */
        public Builder gatewayClass(Class<? extends IGateway> gatewayClass) {
            this.gatewayClass = gatewayClass;
            return this;
        }

        /**
         * Sets the account credentials.
         *
         * @param account account instance
         * @return this builder
         */
        public Builder account(IAccount account) {
            this.account = account;
            return this;
        }

        /**
         * Adds an endpoint URL for the given payment model.
         *
         * @param model payment model
         * @param url   endpoint URL
         * @return this builder
         */
        public Builder endpoint(Enums.PaymentModel model, String url) {
            this.endpoints.put(model, url);
            return this;
        }

        /**
         * Enables or disables test mode.
         *
         * @param testMode true for test mode
         * @return this builder
         */
        public Builder testMode(boolean testMode) {
            this.testMode = testMode;
            return this;
        }

        /**
         * Builds the GatewayConfig.
         *
         * @return GatewayConfig
         * @throws MissingParameterException if required parameters are missing
         */
        public GatewayConfig build() {
            if (gatewayClass == null) {
                throw new MissingParameterException("Gateway class is required.");
            }
            if (account == null) {
                throw new MissingParameterException("Account is required.");
            }
            if (endpoints.isEmpty()) {
                throw new MissingParameterException("At least one endpoint is required.");
            }
            return new GatewayConfig(this);
        }
    }
}
