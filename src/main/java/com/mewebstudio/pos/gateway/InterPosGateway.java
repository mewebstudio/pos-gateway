package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.crypt.InterPosCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.UnsupportedTransactionTypeException;
import com.mewebstudio.pos.mapper.request.InterPosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.InterPosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.InterPosAccount;
import com.mewebstudio.pos.util.HttpClient;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * InterPosGateway.
 *
 * <p>Payment gateway implementation for InterPos (Denizbank).</p>
 * <p>Uses a form-encoded POST API with SHA-1 hashing.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_SECURE, THREE_D_PAY, THREE_D_HOST.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see InterPosAccount
 * @see InterPosCrypt
 * @see InterPosRequestDataMapper
 * @see InterPosResponseDataMapper
 */
@Gateway(name = "InterPos", accountClass = InterPosAccount.class)
public final class InterPosGateway extends AbstractBaseGateway {
    /**
     * Supported payment models for this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE,
            Enums.PaymentModel.THREE_D_PAY,
            Enums.PaymentModel.THREE_D_HOST
    );

    private final ICrypt crypt;

    /**
     * Constructs the gateway, wires crypt, request mapper, and response mapper.
     *
     * @param config gateway configuration (must use {@link InterPosAccount})
     */
    public InterPosGateway(GatewayConfig config) {
        super(config);
        this.crypt = new InterPosCrypt();
        this.requestDataMapper = new InterPosRequestDataMapper(this.crypt);
        this.responseDataMapper = new InterPosResponseDataMapper();
    }

    /**
     * {@inheritDoc}
     *
     * @return immutable list of supported payment models
     */
    @Override
    public List<Enums.PaymentModel> getSupportedModels() {
        return SUPPORTED_MODELS;
    }

    /**
     * {@inheritDoc}
     *
     * @param order  order details
     * @param card   card details
     * @param txType must be PAY_AUTH or PAY_PRE_AUTH
     * @throws UnsupportedTransactionTypeException if txType is not PAY_AUTH or PAY_PRE_AUTH
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        if (txType != Enums.TransactionType.PAY_AUTH && txType != Enums.TransactionType.PAY_PRE_AUTH) {
            throw new UnsupportedTransactionTypeException(
                    "InterPos regular payment supports PAY_AUTH or PAY_PRE_AUTH only.");
        }
        InterPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePaymentRequestData(
                account, order, txType, card);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @param order order details
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        InterPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(
                account, order);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, Enums.TransactionType.PAY_POST_AUTH, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @param order  order details (must have successUrl and failUrl)
     * @param model  payment model
     * @param txType transaction type
     * @param card   card details (maybe null for 3D_HOST)
     * @return ThreeDFormData with gateway URL and form inputs including hash
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model,
                                        Enums.TransactionType txType, Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        InterPosAccount account = getAccount();
        return requestDataMapper.create3DFormData(account, order, model, txType,
                getEndpointUrl(model), card);
    }

    /**
     * {@inheritDoc}
     *
     * @param callbackData POST data from bank 3D callback
     * @param order        order details
     * @param txType       transaction type
     * @param card         card details (unused — card data comes from callback)
     * @throws HashMismatchException if 3D hash verification fails
     */
    @Override
    public void make3DPayment(Map<String, String> callbackData, Order order,
                              Enums.TransactionType txType, Card card) {
        InterPosAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        if (!is3DAuthSuccess(callbackData)) {
            response = buildErrorResponse(
                    "3D authentication failed. mdStatus=" + callbackData.get("MdStatus"));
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
     * {@inheritDoc}
     *
     * @param callbackData POST data from bank 3D callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if 3D hash verification fails
     */
    @Override
    public void make3DPayPayment(Map<String, String> callbackData, Order order,
                                 Enums.TransactionType txType) {
        InterPosAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DPayResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @param callbackData POST data from bank 3D callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if 3D hash verification fails
     */
    @Override
    public void make3DHostPayment(Map<String, String> callbackData, Order order,
                                  Enums.TransactionType txType) {
        make3DPayPayment(callbackData, order, txType);
    }

    /**
     * {@inheritDoc}
     *
     * @param order order to cancel
     */
    @Override
    public void cancel(Order order) {
        InterPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createCancelRequestData(account, order);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapCancelResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @param order order to refund (amount determines full/partial refund)
     */
    @Override
    public void refund(Order order) {
        InterPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createRefundRequestData(
                account, order, Enums.TransactionType.REFUND);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapRefundResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @param order order to query
     */
    @Override
    public void status(Order order) {
        InterPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapStatusResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @param order order to query history for
     */
    @Override
    public void orderHistory(Order order) {
        status(order);
    }

    /**
     * {@inheritDoc}
     *
     * @param requestData raw request fields
     * @param apiUrl      custom endpoint URL; {@code null} uses the default non-secure endpoint
     */
    @Override
    public void customQuery(Map<String, Object> requestData, String apiUrl) {
        InterPosAccount account = getAccount();
        Map<String, Object> data = requestDataMapper.createCustomQueryRequestData(account, requestData);
        String url = apiUrl != null ? apiUrl : getEndpointUrl(Enums.PaymentModel.NON_SECURE);
        response = sendForm(data, url);
        success = true;
    }

    /**
     * Gets the account from the configuration and ensures it is an InterPosAccount.
     *
     * @return the InterPosAccount
     * @throws IllegalStateException if the account is not an InterPosAccount
     */
    private InterPosAccount getAccount() {
        if (!(config.getAccount() instanceof InterPosAccount)) {
            throw new IllegalStateException("InterPosGateway requires an InterPosAccount.");
        }
        return (InterPosAccount) config.getAccount();
    }

    /**
     * Sends a form-encoded POST request to the InterPos endpoint and parses the response.
     *
     * @param requestData request data as a map of key-value pairs
     * @return response data as a map of key-value pairs
     */
    private Map<String, Object> sendForm(Map<String, Object> requestData) {
        return sendForm(requestData, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
    }

    private Map<String, Object> sendForm(Map<String, Object> requestData, String url) {
        String rawResponse = HttpClient.postForm(url, toStringMap(requestData));
        return toObjectMap(parseUrlEncoded(rawResponse));
    }

    /**
     * Converts a map of String to Object into a map of String to String, using toString() for non-null values.
     *
     * @param data the input map with Object values
     * @return a new map with String values
     */
    private Map<String, String> toStringMap(Map<String, Object> data) {
        Map<String, String> result = new LinkedHashMap<>();
        data.forEach((k, v) -> result.put(k, v != null ? v.toString() : ""));
        return result;
    }

    /**
     * Converts a map of String to String into a map of String to Object.
     *
     * @param data the input map with String values
     * @return a new map with Object values
     */
    private Map<String, Object> toObjectMap(Map<String, String> data) {
        return new LinkedHashMap<>(data);
    }

    /**
     * Parses a URL-encoded string into a map of key-value pairs.
     *
     * @param raw the URL-encoded string (e.g., "key1=value1&key2=value2")
     * @return a map of key-value pairs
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
            } else if (kv.length == 1) {
                result.put(kv[0], "");
            }
        }
        return result;
    }
}
