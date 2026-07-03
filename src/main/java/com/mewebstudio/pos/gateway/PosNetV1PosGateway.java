package com.mewebstudio.pos.gateway;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.crypt.PosNetV1PosCrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.mapper.request.PosNetV1PosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.PosNetV1PosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.PosNetAccount;
import com.mewebstudio.pos.util.HttpClient;

import java.util.List;
import java.util.Map;

/**
 * PosNetV1PosGateway.
 *
 * <p>Payment gateway implementation for PosNet V1 (Yapı Kredi JSON API).
 * Delegates all request building to {@link PosNetV1PosRequestDataMapper}
 * and all response normalization to {@link PosNetV1PosResponseDataMapper}.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_SECURE, THREE_D_PAY.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see PosNetAccount
 * @see PosNetV1PosCrypt
 * @see PosNetV1PosRequestDataMapper
 * @see PosNetV1PosResponseDataMapper
 */
@Gateway(name = "PosNetV1Pos", accountClass = PosNetAccount.class)
public final class PosNetV1PosGateway extends AbstractBaseGateway {
    /**
     * Payment models supported by this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE,
            Enums.PaymentModel.THREE_D_PAY
    );

    /**
     * Shared JSON object mapper (thread-safe after construction).
     */
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * Crypt implementation used for MAC/hash operations.
     */
    private final ICrypt crypt = new PosNetV1PosCrypt();

    /**
     * Constructs the gateway, wiring the request and response data mappers.
     *
     * @param config gateway configuration; the account must be a {@link PosNetAccount}
     * @see PosNetV1PosRequestDataMapper
     * @see PosNetV1PosResponseDataMapper
     */
    public PosNetV1PosGateway(GatewayConfig config) {
        super(config);
        this.requestDataMapper = new PosNetV1PosRequestDataMapper(this.crypt);
        this.responseDataMapper = new PosNetV1PosResponseDataMapper();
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
     * Executes a non-secure (direct) payment.
     *
     * <p>Delegates request building to
     * {@link PosNetV1PosRequestDataMapper#createNonSecurePaymentRequestData} and
     * response normalization to
     * {@link PosNetV1PosResponseDataMapper#mapPaymentResponse}.</p>
     *
     * @param order  order details
     * @param card   card details
     * @param txType transaction type (PAY_AUTH or PAY_PRE_AUTH)
     * @throws GatewayException if the JSON request or response processing fails
     * @see PosNetV1PosRequestDataMapper#createNonSecurePaymentRequestData
     * @see PosNetV1PosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        PosNetAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePaymentRequestData(
                account, order, txType, card);
        logger.info("PosNetV1Pos non-secure payment request for order: {}", order.getId());
        Map<String, Object> rawData = sendJson(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Executes a post-authorization (capture) payment.
     *
     * <p>Delegates request building to
     * {@link PosNetV1PosRequestDataMapper#createNonSecurePostAuthPaymentRequestData} and
     * response normalization to
     * {@link PosNetV1PosResponseDataMapper#mapPaymentResponse}.</p>
     *
     * @param order order details including the reference/group identifier from the pre-auth
     * @throws GatewayException if the JSON request or response processing fails
     * @see PosNetV1PosRequestDataMapper#createNonSecurePostAuthPaymentRequestData
     * @see PosNetV1PosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        PosNetAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(
                account, order);
        logger.info("PosNetV1Pos post-auth request for order: {}", order.getId());
        Map<String, Object> rawData = sendJson(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, Enums.TransactionType.PAY_POST_AUTH, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Builds 3D Secure form data for customer redirect.
     *
     * <p>Delegates entirely to
     * {@link PosNetV1PosRequestDataMapper#create3DFormData}.</p>
     *
     * @param order  order details; success and fail URLs must be set
     * @param model  payment model (THREE_D_SECURE or THREE_D_PAY)
     * @param txType transaction type
     * @param card   card details (maybe {@code null} for host-based models)
     * @return populated {@link ThreeDFormData} ready for HTML form rendering
     * @throws UnsupportedPaymentModelException if {@code model} is not supported
     * @see PosNetV1PosRequestDataMapper#create3DFormData
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model,
                                        Enums.TransactionType txType, Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        PosNetAccount account = getAccount();
        logger.info("PosNetV1Pos 3D form data prepared for order: {}", order.getId());
        return requestDataMapper.create3DFormData(account, order, model, txType, getEndpointUrl(model), card);
    }

    /**
     * Completes a THREE_D_SECURE payment after the bank callback.
     *
     * <p>Verifies the callback hash and 3D authentication status before
     * sending the provision request. Delegates request building to
     * {@link PosNetV1PosRequestDataMapper#create3DPaymentRequestData} and
     * response normalization to
     * {@link PosNetV1PosResponseDataMapper#map3DPaymentData}.</p>
     *
     * @param callbackData POST parameters received from the bank callback
     * @param order        order details
     * @param txType       transaction type
     * @param card         card details (maybe {@code null})
     * @throws HashMismatchException if the callback hash verification fails
     * @throws GatewayException      if the JSON request or response processing fails
     * @see PosNetV1PosRequestDataMapper#create3DPaymentRequestData
     * @see PosNetV1PosResponseDataMapper#map3DPaymentData
     */
    @Override
    public void make3DPayment(Map<String, String> callbackData, Order order,
                              Enums.TransactionType txType, Card card) {
        PosNetAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        if (!is3DAuthSuccess(callbackData)) {
            response = buildErrorResponse(
                    "3D authentication failed. MdStatus=" + callbackData.get("MdStatus"));
            success = false;
            return;
        }
        Map<String, Object> requestData = requestDataMapper.create3DPaymentRequestData(
                account, order, txType, callbackData);
        logger.info("PosNetV1Pos 3D provision request for order: {}", order.getId());
        Map<String, Object> rawData = sendJson(requestData);
        response = responseDataMapper.map3DPaymentData(callbackData, rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Completes a THREE_D_PAY payment using only the bank callback data.
     *
     * <p>Verifies the callback hash before delegating response normalization to
     * {@link PosNetV1PosResponseDataMapper#map3DPayResponseData}.</p>
     *
     * @param callbackData POST parameters received from the bank callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if the callback hash verification fails
     * @see PosNetV1PosResponseDataMapper#map3DPayResponseData
     */
    @Override
    public void make3DPayPayment(Map<String, String> callbackData, Order order,
                                 Enums.TransactionType txType) {
        PosNetAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DPayResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Not supported by PosNetV1Pos.
     *
     * @param callbackData unused
     * @param order        unused
     * @param txType       unused
     * @throws UnsupportedOperationException always
     */
    @Override
    public void make3DHostPayment(Map<String, String> callbackData, Order order,
                                  Enums.TransactionType txType) {
        throw new UnsupportedOperationException(
                "PosNetV1Pos does not support the THREE_D_HOST payment model.");
    }

    /**
     * Cancels an existing payment.
     *
     * <p>Delegates request building to
     * {@link PosNetV1PosRequestDataMapper#createCancelRequestData} and
     * response normalization to
     * {@link PosNetV1PosResponseDataMapper#mapCancelResponse}.</p>
     *
     * @param order order whose payment is to be canceled
     * @throws GatewayException if the JSON request or response processing fails
     * @see PosNetV1PosRequestDataMapper#createCancelRequestData
     * @see PosNetV1PosResponseDataMapper#mapCancelResponse
     */
    @Override
    public void cancel(Order order) {
        PosNetAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createCancelRequestData(account, order);
        logger.info("PosNetV1Pos cancel for order: {}", order.getId());
        Map<String, Object> rawData = sendJson(requestData);
        response = responseDataMapper.mapCancelResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Refunds an existing payment (full or partial).
     *
     * <p>Delegates request building to
     * {@link PosNetV1PosRequestDataMapper#createRefundRequestData} and
     * response normalization to
     * {@link PosNetV1PosResponseDataMapper#mapRefundResponse}.</p>
     *
     * @param order order whose payment is to be refunded
     * @throws GatewayException if the JSON request or response processing fails
     * @see PosNetV1PosRequestDataMapper#createRefundRequestData
     * @see PosNetV1PosResponseDataMapper#mapRefundResponse
     */
    @Override
    public void refund(Order order) {
        PosNetAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createRefundRequestData(
                account, order, Enums.TransactionType.REFUND);
        logger.info("PosNetV1Pos refund for order: {}", order.getId());
        Map<String, Object> rawData = sendJson(requestData);
        response = responseDataMapper.mapRefundResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Queries the status of an existing order.
     *
     * <p>Delegates request building to
     * {@link PosNetV1PosRequestDataMapper#createStatusRequestData} and
     * response normalization to
     * {@link PosNetV1PosResponseDataMapper#mapStatusResponse}.</p>
     *
     * @param order order to query
     * @throws GatewayException if the JSON request or response processing fails
     * @see PosNetV1PosRequestDataMapper#createStatusRequestData
     * @see PosNetV1PosResponseDataMapper#mapStatusResponse
     */
    @Override
    public void status(Order order) {
        PosNetAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        logger.info("PosNetV1Pos status query for order: {}", order.getId());
        Map<String, Object> rawData = sendJson(requestData);
        response = responseDataMapper.mapStatusResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Retrieves transaction history for an order by delegating to {@link #status(Order)}.
     *
     * @param order order whose history is requested
     * @throws GatewayException if the underlying status request fails
     * @see #status(Order)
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
        PosNetAccount account = getAccount();
        Map<String, Object> data = requestDataMapper.createCustomQueryRequestData(account, requestData);
        String url = apiUrl != null ? apiUrl : getEndpointUrl(Enums.PaymentModel.NON_SECURE);
        response = sendJson(data, url);
        success = true;
    }

    /**
     * Returns the gateway account cast to {@link PosNetAccount}.
     *
     * @return typed account instance
     * @throws IllegalStateException if the configured account is not a {@link PosNetAccount}
     * @see PosNetAccount
     */
    private PosNetAccount getAccount() {
        if (!(config.getAccount() instanceof PosNetAccount)) {
            throw new IllegalStateException("PosNetV1PosGateway requires a PosNetAccount.");
        }
        return (PosNetAccount) config.getAccount();
    }

    /**
     * Serialises {@code body} to JSON, POSTs it to the NON_SECURE endpoint, and parses the
     * JSON response into a {@code Map<String, Object>}.
     *
     * @param body request payload
     * @return parsed response map
     * @throws GatewayException if serialization, HTTP communication, or response parsing fails
     * @see HttpClient#postJson(String, String)
     */
    private Map<String, Object> sendJson(Map<String, Object> body) {
        return sendJson(body, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
    }

    /**
     * Serialises {@code body} to JSON, POSTs it to the specified {@code url}, and parses the
     * JSON response into a {@code Map<String, Object>}.
     *
     * @param body request payload
     * @param url  target endpoint URL
     * @return parsed response map
     * @throws GatewayException if serialization, HTTP communication, or response parsing fails
     * @see HttpClient#postJson(String, String)
     */
    private Map<String, Object> sendJson(Map<String, Object> body, String url) {
        try {
            String json = OBJECT_MAPPER.writeValueAsString(body);
            logger.debug("PosNetV1Pos request: {}", json);
            String rawResponse = HttpClient.postJson(url, json);
            logger.debug("PosNetV1Pos response: {}", rawResponse);
            return OBJECT_MAPPER.readValue(rawResponse, new TypeReference<>() {
            });
        } catch (Exception e) {
            throw new GatewayException("PosNetV1Pos JSON request failed: " + e.getMessage(), e);
        }
    }
}
