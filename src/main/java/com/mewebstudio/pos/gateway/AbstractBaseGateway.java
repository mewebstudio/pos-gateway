package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.mapper.request.IRequestDataMapper;
import com.mewebstudio.pos.mapper.response.IResponseDataMapper;
import com.mewebstudio.pos.model.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AbstractBaseGateway.
 *
 * <p>Base class for all payment gateway implementations.</p>
 * <p>Provides common utilities: URL resolution, amount formatting, 3D auth check, model validation.</p>
 *
 * <p>Every concrete subclass <strong>must</strong> be annotated with {@link Gateway}.
 * The annotation is validated in the constructor; instantiation fails immediately with
 * {@link IllegalStateException} if it is absent.</p>
 *
 * <p>Normalized response fields injected on every {@link #getResponse()} call:</p>
 * <ul>
 *   <li>{@code status} — {@code "approved"} or {@code "declined"}</li>
 *   <li>{@code order_status} — {@link Enums.PaymentStatus} value; only populated by {@code status()} queries</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see IGateway
 * @see Gateway
 */
public abstract class AbstractBaseGateway implements IGateway {
    /**
     * Normalized status value for a successful operation.
     */
    public static final String TX_APPROVED = "approved";

    /**
     * Normalized status value for a failed operation.
     */
    public static final String TX_DECLINED = "declined";

    protected final Logger logger = LoggerFactory.getLogger(getClass());

    protected final GatewayConfig config;

    protected IRequestDataMapper requestDataMapper;

    protected IResponseDataMapper responseDataMapper;

    protected Map<String, Object> response = new LinkedHashMap<>();

    protected boolean success = false;

    /**
     * Constructs a base gateway with the given configuration.
     *
     * @param config gateway configuration
     * @throws IllegalStateException if the concrete class is not annotated with {@link Gateway}
     */
    protected AbstractBaseGateway(GatewayConfig config) {
        if (getClass().getAnnotation(Gateway.class) == null) {
            throw new IllegalStateException(getClass().getSimpleName() + " must be annotated with @Gateway");
        }
        this.config = config;
    }

    /**
     * Returns the gateway name declared in the {@link Gateway} annotation.
     *
     * @return gateway name
     */
    @Override
    public String getName() {
        return getClass().getAnnotation(Gateway.class).name();
    }

    /**
     * Returns whether the last operation was successful.
     *
     * @return true if successful, false otherwise
     */
    @Override
    public boolean isSuccess() {
        return success;
    }

    /**
     * Returns the response map from the last operation.
     *
     * <p>Always injects the normalized {@code status} field ({@value #TX_APPROVED} or {@value #TX_DECLINED})
     * so callers never need to inspect the raw bank-specific response codes.</p>
     *
     * @return response map with at least the {@code status} key set
     */
    @Override
    public Map<String, Object> getResponse() {
        response.put("status", success ? TX_APPROVED : TX_DECLINED);
        return response;
    }

    /**
     * Returns the endpoint URL for the given payment model from config.
     *
     * @param model payment model
     * @return endpoint URL string
     */
    protected String getEndpointUrl(Enums.PaymentModel model) {
        return config.getEndpointUrl(model);
    }

    /**
     * Validates that the order has success and fail URLs set.
     *
     * @param order order to validate
     * @throws MissingParameterException if either URL is missing
     */
    protected void checkUrls(Order order) {
        if (order.getSuccessUrl() == null || order.getSuccessUrl().isBlank()) {
            throw new MissingParameterException("Success URL is required for 3D payments.");
        }
        if (order.getFailUrl() == null || order.getFailUrl().isBlank()) {
            throw new MissingParameterException("Fail URL is required for 3D payments.");
        }
    }

    /**
     * Validates that the gateway supports the requested payment model.
     *
     * @param model payment model to validate
     * @throws UnsupportedPaymentModelException if the model is not in {@link #getSupportedModels()}
     */
    protected void checkSupportedModel(Enums.PaymentModel model) {
        if (!getSupportedModels().contains(model)) {
            throw new UnsupportedPaymentModelException(getName() + " does not support model: " + model);
        }
    }

    /**
     * Formats an amount as a decimal string with two decimal places (e.g., "100.00").
     *
     * @param amount the amount to format
     * @return formatted amount string
     */
    protected String formatAmount(BigDecimal amount) {
        return String.format("%.2f", amount);
    }

    /**
     * Checks whether the 3D Secure authentication was successful based on mdStatus.
     *
     * <p>mdStatus values:
     * <ul>
     *   <li>1 — full authentication</li>
     *   <li>2, 3, 4 — half authentication (card not enrolled, attempt, etc.)</li>
     *   <li>0, 5–9 — authentication failed</li>
     * </ul>
     *
     * @param callbackData POST data received from the bank callback
     * @return true if authentication succeeded or card is not enrolled (mdStatus 1–4)
     */
    protected boolean is3DAuthSuccess(Map<String, String> callbackData) {
        String mdStatus = callbackData.getOrDefault("mdStatus",
                callbackData.getOrDefault("MdStatus", "0"));
        return "1".equals(mdStatus) || "2".equals(mdStatus) || "3".equals(mdStatus) || "4".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException always — override in gateways that support date-range history
     */
    @Override
    public void history(Map<String, Object> data) {
        throw new UnsupportedOperationException(getName() + " does not support date-range history queries.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException always — override in gateways that support custom queries
     */
    @Override
    public void customQuery(Map<String, Object> requestData, String apiUrl) {
        throw new UnsupportedOperationException(getName() + " does not support custom queries.");
    }

    /**
     * Builds a response map representing an error state.
     *
     * @param errorMessage human-readable error description
     * @return map with "status" = "error" and "error" = errorMessage
     */
    protected Map<String, Object> buildErrorResponse(String errorMessage) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "error");
        resp.put("error", errorMessage);
        return resp;
    }
}
