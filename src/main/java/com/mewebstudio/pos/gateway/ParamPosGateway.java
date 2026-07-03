package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.crypt.ParamPosCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.mapper.request.ParamPosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.ParamPosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.ParamPosAccount;
import com.mewebstudio.pos.util.HttpClient;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ParamPosGateway.
 *
 * <p>Payment gateway implementation for Param payment system.</p>
 * <p>Uses a form-encoded POST API ({@code application/x-www-form-urlencoded}) with SHA-1 hashing.</p>
 * <p>All request data is built by {@link ParamPosRequestDataMapper}
 * and all response data is mapped by {@link ParamPosResponseDataMapper}.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_SECURE, THREE_D_PAY.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see ParamPosAccount
 * @see ParamPosCrypt
 * @see ParamPosRequestDataMapper
 * @see ParamPosResponseDataMapper
 */
@Gateway(name = "ParamPos", accountClass = ParamPosAccount.class)
public final class ParamPosGateway extends AbstractBaseGateway {
    /**
     * Supported payment models for this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE,
            Enums.PaymentModel.THREE_D_PAY
    );

    private final ICrypt crypt = new ParamPosCrypt();

    /**
     * Constructs the gateway, wiring the crypt, request data mapper, and response data mapper.
     *
     * @param config gateway configuration; the account must be a {@link ParamPosAccount}
     * @see ParamPosRequestDataMapper
     * @see ParamPosResponseDataMapper
     */
    public ParamPosGateway(GatewayConfig config) {
        super(config);
        this.requestDataMapper = new ParamPosRequestDataMapper(this.crypt);
        this.responseDataMapper = new ParamPosResponseDataMapper();
    }

    /**
     * {@inheritDoc}
     *
     * @return immutable list of supported payment models
     * @see #SUPPORTED_MODELS
     */
    @Override
    public List<Enums.PaymentModel> getSupportedModels() {
        return SUPPORTED_MODELS;
    }

    /**
     * Executes a non-secure (server-side) payment request.
     *
     * <p>Delegates request building to the request data mapper, posts a form-encoded message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order  order details including amount, currency, and installment count
     * @param card   card details including number, expiry, and CVV
     * @param txType transaction type; must be {@code PAY_AUTH} or {@code PAY_PRE_AUTH}
     * @see ParamPosRequestDataMapper#createNonSecurePaymentRequestData
     * @see ParamPosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        ParamPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePaymentRequestData(
                account, order, txType, card);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Captures a previously pre-authorized payment (post-authorization).
     *
     * <p>Delegates request building to the request data mapper, posts a form-encoded message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details; must reference the original pre-authorization
     * @see ParamPosRequestDataMapper#createNonSecurePostAuthPaymentRequestData
     * @see ParamPosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        ParamPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(
                account, order);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, Enums.TransactionType.PAY_POST_AUTH, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Builds 3D Secure form data for browser redirect.
     *
     * <p>Delegates entirely to the request data mapper which computes the hash and returns
     * a ready-to-use {@link ThreeDFormData}.</p>
     *
     * @param order  order details; must have {@code successUrl} and {@code failUrl} set
     * @param model  payment model; {@code THREE_D_SECURE} or {@code THREE_D_PAY}
     * @param txType transaction type for the underlying payment
     * @param card   card details; required for {@code THREE_D_SECURE}, may be {@code null} for pay
     * @return ThreeDFormData containing the redirect URL and signed form inputs
     * @see ParamPosRequestDataMapper#create3DFormData
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model,
                                        Enums.TransactionType txType, Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        ParamPosAccount account = getAccount();
        logger.info("ParamPos 3D form data prepared for model: {}", model);
        return requestDataMapper.create3DFormData(account, order, model, txType, getEndpointUrl(model), card);
    }

    /**
     * Completes a 3D Secure payment using the callback data received from the bank.
     *
     * <p>Verifies the callback hash first, then checks 3D authentication status before
     * sending a provision request to the NON_SECURE endpoint.</p>
     *
     * @param callbackData POST parameters received from the bank's 3D callback
     * @param order        order details for the provision request
     * @param txType       transaction type for the provision
     * @param card         card details (maybe {@code null} when not required by the flow)
     * @throws HashMismatchException if the bank-supplied hash does not match the computed hash
     * @see ParamPosRequestDataMapper#create3DPaymentRequestData
     * @see ParamPosResponseDataMapper#map3DPaymentData
     */
    @Override
    public void make3DPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType, Card card) {
        ParamPosAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        if (!is3DAuthSuccess(callbackData)) {
            response = buildErrorResponse("3D authentication failed.");
            success = false;
            return;
        }
        Map<String, Object> requestData = requestDataMapper.create3DPaymentRequestData(
                account, order, txType, callbackData);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.map3DPaymentData(callbackData, rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Completes a 3D Pay payment using the callback data received from the bank.
     *
     * <p>In the 3D Pay model the bank handles card authorization; no additional provision
     * request is needed. The callback hash is verified and the response is mapped directly
     * from the callback data.</p>
     *
     * @param callbackData POST parameters received from the bank's 3D pay callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if the bank-supplied hash does not match the computed hash
     * @see ParamPosResponseDataMapper#map3DPayResponseData
     */
    @Override
    public void make3DPayPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType) {
        ParamPosAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DPayResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Not supported by ParamPos.
     *
     * @param callbackData POST parameters from the bank callback (unused)
     * @param order        order details (unused)
     * @param txType       transaction type (unused)
     * @throws UnsupportedOperationException always; ParamPos does not support the 3D_HOST model
     * @see Enums.PaymentModel#THREE_D_HOST
     */
    @Override
    public void make3DHostPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType) {
        throw new UnsupportedOperationException("ParamPos does not support the 3D_HOST model.");
    }

    /**
     * Cancels a previously authorized or captured payment.
     *
     * <p>Delegates request building to the request data mapper, posts a form-encoded message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details; must reference the original transaction
     * @see ParamPosRequestDataMapper#createCancelRequestData
     * @see ParamPosResponseDataMapper#mapCancelResponse
     */
    @Override
    public void cancel(Order order) {
        ParamPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createCancelRequestData(account, order);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapCancelResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Refunds a previously captured payment, fully or partially.
     *
     * <p>Delegates request building to the request data mapper, posts a form-encoded message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details including the amount to refund
     * @see ParamPosRequestDataMapper#createRefundRequestData
     * @see ParamPosResponseDataMapper#mapRefundResponse
     */
    @Override
    public void refund(Order order) {
        ParamPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createRefundRequestData(
                account, order, Enums.TransactionType.REFUND);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapRefundResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Queries the current status of an order.
     *
     * <p>Delegates request building to the request data mapper, posts a form-encoded message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details; the order ID is used to identify the transaction
     * @see ParamPosRequestDataMapper#createStatusRequestData
     * @see ParamPosResponseDataMapper#mapStatusResponse
     */
    @Override
    public void status(Order order) {
        ParamPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapStatusResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Not supported by ParamPos.
     *
     * @param order order details (unused)
     * @throws UnsupportedOperationException always; ParamPos does not support order history queries
     */
    @Override
    public void orderHistory(Order order) {
        throw new UnsupportedOperationException("ParamPos does not support order history queries.");
    }

    /**
     * {@inheritDoc}
     *
     * @param data query parameters ({@code start_date}, {@code end_date}, optionally {@code page})
     */
    @Override
    public void history(Map<String, Object> data) {
        ParamPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createHistoryRequestData(account, data);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapHistoryResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @param requestData raw request fields
     * @param apiUrl      custom endpoint URL; {@code null} uses the default non-secure endpoint
     */
    @Override
    public void customQuery(Map<String, Object> requestData, String apiUrl) {
        ParamPosAccount account = getAccount();
        Map<String, Object> data = requestDataMapper.createCustomQueryRequestData(account, requestData);
        String url = apiUrl != null ? apiUrl : getEndpointUrl(Enums.PaymentModel.NON_SECURE);
        response = sendForm(data, url);
        success = true;
    }

    /**
     * Returns the gateway account cast to {@link ParamPosAccount}.
     *
     * @return account instance
     * @throws IllegalStateException if the configured account is not a {@link ParamPosAccount}
     * @see ParamPosAccount
     */
    private ParamPosAccount getAccount() {
        if (!(config.getAccount() instanceof ParamPosAccount)) {
            throw new IllegalStateException("ParamPosGateway requires a ParamPosAccount.");
        }
        return (ParamPosAccount) config.getAccount();
    }

    /**
     * Converts a {@code Map<String, Object>} to a {@code Map<String, String>} by calling
     * {@link Object#toString()} on each value; {@code null} values are mapped to empty strings.
     *
     * @param source source map with object values
     * @return new map with all values as strings
     */
    private Map<String, String> toStringMap(Map<String, Object> source) {
        Map<String, String> result = new LinkedHashMap<>();
        source.forEach((k, v) -> result.put(k, v != null ? v.toString() : ""));
        return result;
    }

    /**
     * Widens a {@code Map<String, String>} to a {@code Map<String, Object>} without copying values.
     *
     * @param source source map with string values
     * @return new map with the same entries typed as {@code Object}
     */
    private Map<String, Object> toObjectMap(Map<String, String> source) {
        return new LinkedHashMap<>(source);
    }

    /**
     * Parses a URL-encoded ({@code key=value&...}) response string into a string map.
     *
     * <p>Values are decoded using {@link StandardCharsets#UTF_8}. Pairs with no {@code =} are
     * stored with an empty-string value. Decoding failures fall back to the raw encoded value.</p>
     *
     * @param raw raw URL-encoded response string; may be {@code null} or blank
     * @return parsed key-value pairs; never {@code null}
     * @see URLDecoder#decode(String, java.nio.charset.Charset)
     */
    private Map<String, String> parseUrlEncoded(String raw) {
        Map<String, String> result = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return result;
        }
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                try {
                    result.put(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
                } catch (Exception e) {
                    result.put(kv[0], kv[1]);
                }
            } else if (kv.length == 1 && !kv[0].isBlank()) {
                result.put(kv[0], "");
            }
        }
        return result;
    }

    /**
     * Converts the request data map to string form, posts it as a URL-encoded form to the
     * NON_SECURE endpoint, and returns the URL-encoded response as a nested object map.
     *
     * @param requestData key-value pairs built by the request data mapper
     * @return parsed response as a map of {@code Object} values
     * @see HttpClient#postForm(String, Map)
     * @see #toStringMap(Map)
     * @see #parseUrlEncoded(String)
     * @see #toObjectMap(Map)
     */
    private Map<String, Object> sendForm(Map<String, Object> requestData) {
        return sendForm(requestData, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
    }

    /**
     * Sends a form-encoded POST request to the specified URL and returns the parsed response.
     *
     * @param requestData key-value pairs built by the request data mapper
     * @param url         endpoint URL to send the request to
     * @return parsed response as a map of {@code Object} values
     */
    private Map<String, Object> sendForm(Map<String, Object> requestData, String url) {
        Map<String, String> form = toStringMap(requestData);
        logger.debug("ParamPos form request: {}", form);
        String rawResponse = HttpClient.postForm(url, form);
        logger.debug("ParamPos form response: {}", rawResponse);
        return toObjectMap(parseUrlEncoded(rawResponse));
    }
}
