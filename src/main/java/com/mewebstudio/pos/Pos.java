package com.mewebstudio.pos;

import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.exception.GatewayClassNullException;
import com.mewebstudio.pos.exception.GatewayNotFoundException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.gateway.IGateway;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;

import java.util.List;
import java.util.Map;

/**
 * Pos.
 *
 * <p>Main facade for all payment gateway operations.</p>
 * <p>Use the nested {@link Builder} to configure and instantiate this class.
 * The Builder accepts all parameters needed for the operation so that method
 * calls on the resulting {@code Pos} instance require no arguments.</p>
 *
 * <p>Example — non-secure payment:</p>
 * <pre>
 *     Pos pos = new Pos.Builder()
 *         .config(config)
 *         .order(order)
 *         .card(card)
 *         .txType(TransactionType.PAY_AUTH)
 *         .build();
 *     pos.makeRegularPayment();
 *     if (pos.isSuccess()) { ... }
 * </pre>
 *
 * <p>Example — 3D Secure form:</p>
 * <pre>
 *     Pos pos = new Pos.Builder()
 *         .config(config)
 *         .order(order)
 *         .card(card)
 *         .model(PaymentModel.THREE_D_SECURE)
 *         .txType(TransactionType.PAY_AUTH)
 *         .build();
 *     ThreeDFormData form = pos.get3DFormData();
 * </pre>
 *
 * <p>Example — cancel:</p>
 * <pre>
 *     Pos pos = new Pos.Builder()
 *         .config(config)
 *         .order(order)
 *         .build();
 *     pos.cancel();
 * </pre>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see IGateway
 * @see GatewayConfig
 * @see Builder
 */
public class Pos {
    private IGateway gateway;

    private Order order;

    private Card card;

    private Enums.PaymentModel model;

    private Enums.TransactionType txType;

    /**
     * Default constructor.
     */
    public Pos() {
    }

    /**
     * Constructs a {@code Pos} instance with the given gateway.
     *
     * @param gateway gateway implementation to delegate operations to
     */
    public Pos(IGateway gateway) {
        this.gateway = gateway;
    }

    /**
     * Returns the underlying gateway implementation.
     *
     * @return active gateway
     */
    public IGateway getGateway() {
        return gateway;
    }

    /**
     * Replaces the underlying gateway implementation.
     *
     * @param gateway new gateway implementation
     */
    public void setGateway(IGateway gateway) {
        this.gateway = gateway;
    }

    /**
     * Returns the name of the active gateway (e.g. "EstPos", "GarantiPos").
     *
     * @return gateway name
     */
    public String getName() {
        return gateway.getName();
    }

    /**
     * Returns the list of payment models supported by the active gateway.
     *
     * @return immutable list of supported payment models
     */
    public List<Enums.PaymentModel> getSupportedModels() {
        return gateway.getSupportedModels();
    }

    /**
     * Performs a non-secure (regular) payment using the order, card and txType set in the builder.
     */
    public void makeRegularPayment() {
        gateway.makeRegularPayment(order, card, txType);
    }

    /**
     * Closes a pre-authorized payment (post-auth / capture) using the order set in the builder.
     */
    public void makeRegularPostPayment() {
        gateway.makeRegularPostPayment(order);
    }

    /**
     * Builds the 3D Secure form data for browser redirect using the order, model, txType and card set in the builder.
     *
     * @return {@link ThreeDFormData} with the action URL and hidden form fields
     */
    public ThreeDFormData get3DFormData() {
        return gateway.get3DFormData(order, model, txType, card);
    }

    /**
     * Processes the bank callback after 3D Secure authentication (THREE_D_SECURE model).
     *
     * @param callbackData POST parameters received from the bank callback
     */
    public void make3DPayment(Map<String, String> callbackData) {
        gateway.make3DPayment(callbackData, order, txType, card);
    }

    /**
     * Processes the bank callback for the THREE_D_PAY / THREE_D_PAY_HOSTING model.
     *
     * @param callbackData POST parameters received from the bank callback
     */
    public void make3DPayPayment(Map<String, String> callbackData) {
        gateway.make3DPayPayment(callbackData, order, txType);
    }

    /**
     * Processes the bank callback for the THREE_D_HOST model.
     *
     * @param callbackData POST parameters received from the bank callback
     */
    public void make3DHostPayment(Map<String, String> callbackData) {
        gateway.make3DHostPayment(callbackData, order, txType);
    }

    /**
     * Cancels the order set in the builder.
     */
    public void cancel() {
        gateway.cancel(order);
    }

    /**
     * Refunds the order set in the builder.
     */
    public void refund() {
        gateway.refund(order);
    }

    /**
     * Queries the current status of the order set in the builder.
     */
    public void status() {
        gateway.status(order);
    }

    /**
     * Queries the full transaction history of the order set in the builder.
     */
    public void orderHistory() {
        gateway.orderHistory(order);
    }

    /**
     * Queries the date-range transaction history.
     *
     * <p>Expected keys in {@code data}: {@code start_date}, {@code end_date}, optionally {@code page} and {@code ip}.
     * The exact set of accepted fields is gateway-specific.</p>
     *
     * @param data query parameters
     * @throws UnsupportedOperationException if the gateway does not support date-range history queries
     */
    public void history(Map<String, Object> data) {
        gateway.history(data);
    }

    /**
     * Sends a custom (raw) request to the bank API.
     *
     * <p>The gateway adds authentication and encodes the payload. The raw response is available
     * via {@link #getResponse()}.</p>
     *
     * @param requestData raw request fields
     * @param apiUrl      custom endpoint URL; pass {@code null} to use the gateway default
     * @throws UnsupportedOperationException if the gateway does not support custom queries
     */
    public void customQuery(Map<String, Object> requestData, String apiUrl) {
        gateway.customQuery(requestData, apiUrl);
    }

    /**
     * Returns whether the last operation was successful.
     *
     * @return {@code true} if the last operation succeeded
     */
    public boolean isSuccess() {
        return gateway.isSuccess();
    }

    /**
     * Returns the raw response from the bank for the last operation.
     *
     * @return map of response field names to their values
     */
    public Map<String, Object> getResponse() {
        return gateway.getResponse();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return String.format("%s{gateway=%s}", getClass().getName(), gateway);
    }

    /**
     * Builder for {@link Pos}.
     *
     * <p>Sets all parameters needed for the target operation before calling {@link #build()}.
     * The {@code config} and {@code order} parameters are always required.
     * {@code card} is required for payment operations; {@code model} and {@code txType} for 3D and pay flows.</p>
     *
     * @see GatewayConfig
     * @see Pos
     */
    public static class Builder {
        private GatewayConfig config;

        private Order order;

        private Card card;

        private Enums.PaymentModel model = Enums.PaymentModel.NON_SECURE;

        private Enums.TransactionType txType = Enums.TransactionType.PAY_AUTH;

        /**
         * Default constructor.
         */
        public Builder() {
        }

        /**
         * Sets the gateway configuration (class, account, endpoints).
         *
         * @param config gateway configuration
         * @return this builder
         */
        public Builder config(GatewayConfig config) {
            this.config = config;
            return this;
        }

        /**
         * Sets the order for the operation.
         *
         * @param order order details
         * @return this builder
         */
        public Builder order(Order order) {
            this.order = order;
            return this;
        }

        /**
         * Sets the card for payment operations.
         *
         * @param card credit card information
         * @return this builder
         */
        public Builder card(Card card) {
            this.card = card;
            return this;
        }

        /**
         * Sets the payment model (defaults to {@link Enums.PaymentModel#NON_SECURE}).
         *
         * @param model payment model
         * @return this builder
         */
        public Builder model(Enums.PaymentModel model) {
            this.model = model;
            return this;
        }

        /**
         * Sets the transaction type (defaults to {@link Enums.TransactionType#PAY_AUTH}).
         *
         * @param txType transaction type
         * @return this builder
         */
        public Builder txType(Enums.TransactionType txType) {
            this.txType = txType;
            return this;
        }

        /**
         * Builds the {@link Pos} facade and instantiates the gateway.
         *
         * @return configured Pos instance
         * @throws MissingParameterException if config or order is not set
         * @throws GatewayClassNullException if the gateway class is null in the config
         * @throws GatewayNotFoundException  if the gateway class cannot be instantiated
         */
        public Pos build() {
            validateParams();

            Pos pos = new Pos(instantiateGateway(config));
            pos.order = this.order;
            pos.card = this.card;
            pos.model = this.model;
            pos.txType = this.txType;
            return pos;
        }

        /**
         * Validates that required parameters are set before building the Pos instance.
         *
         * @throws MissingParameterException if config or order is not set
         */
        private void validateParams() {
            if (config == null) {
                throw new MissingParameterException("Config parameter is required.");
            }
            if (order == null) {
                throw new MissingParameterException("Order parameter is required.");
            }
        }
    }

    /**
     * Instantiates the gateway class specified in the configuration.
     *
     * @param config gateway configuration containing the class to instantiate
     * @return instance of the gateway
     * @throws GatewayClassNullException if the gateway class is null in the config
     * @throws GatewayNotFoundException  if the gateway class cannot be instantiated
     */
    private static IGateway instantiateGateway(GatewayConfig config) {
        Class<? extends IGateway> gatewayClass = config.getGatewayClass();
        if (gatewayClass == null) {
            throw new GatewayClassNullException();
        }
        try {
            return gatewayClass.getConstructor(GatewayConfig.class).newInstance(config);
        } catch (Exception e) {
            throw new GatewayNotFoundException("Cannot instantiate gateway class: " + gatewayClass.getName(), e);
        }
    }
}
