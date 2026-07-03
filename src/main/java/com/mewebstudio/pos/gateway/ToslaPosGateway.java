package com.mewebstudio.pos.gateway;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.crypt.ToslaPosCrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.mapper.request.ToslaPosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.ToslaPosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.ToslaPosAccount;
import com.mewebstudio.pos.util.HttpClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ToslaPosGateway.
 *
 * <p>Payment gateway implementation for Tosla (ACTBank) Virtual POS.
 * Delegates all request building to {@link ToslaPosRequestDataMapper}
 * and all response normalization to {@link ToslaPosResponseDataMapper}.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_PAY, THREE_D_HOST.</p>
 *
 * <p>The 3D flow requires a two-step enrollment: first an
 * {@code Init3DSaleRequest} returns a {@code ThreeDSessionId}, then
 * the card data is submitted to the {@code ThreeDSecurePayment} endpoint.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see ToslaPosAccount
 * @see ToslaPosCrypt
 * @see ToslaPosRequestDataMapper
 * @see ToslaPosResponseDataMapper
 */
@Gateway(name = "ToslaPos", accountClass = ToslaPosAccount.class)
public final class ToslaPosGateway extends AbstractBaseGateway {
    /**
     * Payment models supported by this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_PAY,
            Enums.PaymentModel.THREE_D_HOST
    );

    /**
     * Shared JSON object mapper (thread-safe after construction).
     */
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * Crypt implementation used for hash/signature operations.
     */
    private final ICrypt crypt = new ToslaPosCrypt();

    /**
     * Constructs the gateway, wiring the request and response data mappers.
     *
     * @param config gateway configuration; the account must be a {@link ToslaPosAccount}
     * @see ToslaPosRequestDataMapper
     * @see ToslaPosResponseDataMapper
     */
    public ToslaPosGateway(GatewayConfig config) {
        super(config);
        this.requestDataMapper = new ToslaPosRequestDataMapper(this.crypt);
        this.responseDataMapper = new ToslaPosResponseDataMapper();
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
     * {@link ToslaPosRequestDataMapper#createNonSecurePaymentRequestData} and
     * response normalization to
     * {@link ToslaPosResponseDataMapper#mapPaymentResponse}.
     * Posts to {@code <NON_SECURE_URL>/Payment}.</p>
     *
     * @param order  order details
     * @param card   card details
     * @param txType transaction type (PAY_AUTH or PAY_PRE_AUTH)
     * @throws GatewayException if the JSON request or response processing fails
     * @see ToslaPosRequestDataMapper#createNonSecurePaymentRequestData
     * @see ToslaPosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        ToslaPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePaymentRequestData(
                account, order, txType, card);
        logger.info("ToslaPos non-secure payment request for order: {}", order.getId());
        String paymentUrl = getEndpointUrl(Enums.PaymentModel.NON_SECURE) + "/Payment";
        Map<String, Object> rawData = sendJson(requestData, paymentUrl);
        response = responseDataMapper.mapPaymentResponse(rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Executes a post-authorization (capture) payment.
     *
     * <p>Delegates request building to
     * {@link ToslaPosRequestDataMapper#createNonSecurePostAuthPaymentRequestData} and
     * response normalization to
     * {@link ToslaPosResponseDataMapper#mapPaymentResponse}.
     * Posts to {@code <NON_SECURE_URL>/Payment}.</p>
     *
     * @param order order details including the reference from the pre-auth
     * @throws GatewayException if the JSON request or response processing fails
     * @see ToslaPosRequestDataMapper#createNonSecurePostAuthPaymentRequestData
     * @see ToslaPosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        ToslaPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(
                account, order);
        logger.info("ToslaPos post-auth request for order: {}", order.getId());
        String paymentUrl = getEndpointUrl(Enums.PaymentModel.NON_SECURE) + "/Payment";
        Map<String, Object> rawData = sendJson(requestData, paymentUrl);
        response = responseDataMapper.mapPaymentResponse(rawData, Enums.TransactionType.PAY_POST_AUTH, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Performs the two-step 3D enrollment and returns the final redirect form data.
     *
     * <p>Step 1: Calls
     * {@link ToslaPosRequestDataMapper#create3DFormData} to obtain init request inputs,
     * then POSTs them to {@code <model_URL>/Init3DSaleRequest} to receive a
     * {@code ThreeDSessionId}.</p>
     *
     * <p>Step 2: Builds the final form containing the {@code ThreeDSessionId} (and
     * optionally card data) targeting {@code <model_URL>/ThreeDSecurePayment}.</p>
     *
     * @param order  order details; success and fail URLs must be set
     * @param model  payment model (THREE_D_PAY or THREE_D_HOST)
     * @param txType transaction type
     * @param card   card details (maybe {@code null} for host-based flow)
     * @return populated {@link ThreeDFormData} targeting the bank's 3D payment page
     * @throws GatewayException                 if the enrollment request or response parsing fails
     * @throws UnsupportedPaymentModelException if {@code model} is not supported
     * @see ToslaPosRequestDataMapper#create3DFormData
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model,
                                        Enums.TransactionType txType, Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        ToslaPosAccount account = getAccount();
        ThreeDFormData formData = requestDataMapper.create3DFormData(
                account, order, model, txType,
                getEndpointUrl(model) + "/Init3DSaleRequest", card);
        logger.info("ToslaPos 3D enrollment request for order: {}", order.getId());
        Map<String, Object> initBody = new LinkedHashMap<>(formData.inputs());
        Map<String, Object> rawData = sendJson(initBody, formData.gatewayUrl());
        Object sid = rawData.get("threeDSessionId");
        if (sid == null) {
            sid = rawData.get("ThreeDSessionId");
        }
        if (sid == null) {
            throw new GatewayException("threeDSessionId not found in enrollment response.");
        }
        Map<String, String> finalInputs = new LinkedHashMap<>();
        finalInputs.put("ThreeDSessionId", sid.toString());
        if (card != null) {
            finalInputs.put("Pan", card.getNumber());
            finalInputs.put("Expiry", card.getExpiryDateCompact());
            finalInputs.put("Cvv", card.getCvv());
        }
        return new ThreeDFormData(getEndpointUrl(model) + "/ThreeDSecurePayment", finalInputs);
    }

    /**
     * Not supported by ToslaPos — use {@link #make3DPayPayment} or
     * {@link #make3DHostPayment} instead.
     *
     * @param callbackData unused
     * @param order        unused
     * @param txType       unused
     * @param card         unused
     * @throws UnsupportedPaymentModelException always
     */
    @Override
    public void make3DPayment(Map<String, String> callbackData, Order order,
                              Enums.TransactionType txType, Card card) {
        throw new UnsupportedPaymentModelException(
                "ToslaPos does not support THREE_D_SECURE. Use THREE_D_PAY or THREE_D_HOST.");
    }

    /**
     * Completes a THREE_D_PAY payment using the bank callback data.
     *
     * <p>Verifies the callback hash before delegating to
     * {@link ToslaPosResponseDataMapper#map3DPayResponseData}.</p>
     *
     * @param callbackData POST parameters received from the bank callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if the callback hash verification fails
     * @see ToslaPosResponseDataMapper#map3DPayResponseData
     */
    @Override
    public void make3DPayPayment(Map<String, String> callbackData, Order order,
                                 Enums.TransactionType txType) {
        ToslaPosAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DPayResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Completes a THREE_D_HOST payment using the bank callback data.
     *
     * <p>Verifies the callback hash before delegating to
     * {@link ToslaPosResponseDataMapper#map3DHostResponseData}.</p>
     *
     * @param callbackData POST parameters received from the bank callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if the callback hash verification fails
     * @see ToslaPosResponseDataMapper#map3DHostResponseData
     */
    @Override
    public void make3DHostPayment(Map<String, String> callbackData, Order order,
                                  Enums.TransactionType txType) {
        ToslaPosAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DHostResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Cancels an existing payment.
     *
     * <p>Delegates request building to
     * {@link ToslaPosRequestDataMapper#createCancelRequestData} and
     * response normalization to
     * {@link ToslaPosResponseDataMapper#mapCancelResponse}.
     * Posts to {@code <NON_SECURE_URL>/Payment}.</p>
     *
     * @param order order whose payment is to be canceled
     * @throws GatewayException if the JSON request or response processing fails
     * @see ToslaPosRequestDataMapper#createCancelRequestData
     * @see ToslaPosResponseDataMapper#mapCancelResponse
     */
    @Override
    public void cancel(Order order) {
        ToslaPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createCancelRequestData(account, order);
        logger.info("ToslaPos cancel for order: {}", order.getId());
        String paymentUrl = getEndpointUrl(Enums.PaymentModel.NON_SECURE) + "/Payment";
        Map<String, Object> rawData = sendJson(requestData, paymentUrl);
        response = responseDataMapper.mapCancelResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Refunds an existing payment (full or partial).
     *
     * <p>Delegates request building to
     * {@link ToslaPosRequestDataMapper#createRefundRequestData} and
     * response normalization to
     * {@link ToslaPosResponseDataMapper#mapRefundResponse}.
     * Posts to {@code <NON_SECURE_URL>/Payment}.</p>
     *
     * @param order order whose payment is to be refunded
     * @throws GatewayException if the JSON request or response processing fails
     * @see ToslaPosRequestDataMapper#createRefundRequestData
     * @see ToslaPosResponseDataMapper#mapRefundResponse
     */
    @Override
    public void refund(Order order) {
        ToslaPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createRefundRequestData(
                account, order, Enums.TransactionType.REFUND);
        logger.info("ToslaPos refund for order: {}", order.getId());
        String paymentUrl = getEndpointUrl(Enums.PaymentModel.NON_SECURE) + "/Payment";
        Map<String, Object> rawData = sendJson(requestData, paymentUrl);
        response = responseDataMapper.mapRefundResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Queries the status of an existing order.
     *
     * <p>Delegates request building to
     * {@link ToslaPosRequestDataMapper#createStatusRequestData} and
     * response normalization to
     * {@link ToslaPosResponseDataMapper#mapStatusResponse}.
     * Posts to {@code <NON_SECURE_URL>/Payment}.</p>
     *
     * @param order order to query
     * @throws GatewayException if the JSON request or response processing fails
     * @see ToslaPosRequestDataMapper#createStatusRequestData
     * @see ToslaPosResponseDataMapper#mapStatusResponse
     */
    @Override
    public void status(Order order) {
        ToslaPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        logger.info("ToslaPos status query for order: {}", order.getId());
        String paymentUrl = getEndpointUrl(Enums.PaymentModel.NON_SECURE) + "/Payment";
        Map<String, Object> rawData = sendJson(requestData, paymentUrl);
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
        ToslaPosAccount account = getAccount();
        Map<String, Object> data = requestDataMapper.createCustomQueryRequestData(account, requestData);
        String url = apiUrl != null ? apiUrl : getEndpointUrl(Enums.PaymentModel.NON_SECURE);
        response = sendJson(data, url);
        success = true;
    }

    /**
     * Returns the gateway account cast to {@link ToslaPosAccount}.
     *
     * @return typed account instance
     * @throws IllegalStateException if the configured account is not a {@link ToslaPosAccount}
     * @see ToslaPosAccount
     */
    private ToslaPosAccount getAccount() {
        if (!(config.getAccount() instanceof ToslaPosAccount)) {
            throw new IllegalStateException("ToslaPosGateway requires a ToslaPosAccount.");
        }
        return (ToslaPosAccount) config.getAccount();
    }

    /**
     * Serialises {@code body} to JSON, POSTs it to {@code url}, and parses the JSON
     * response into a {@code Map<String, Object>}.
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
            logger.debug("ToslaPos request to {}: {}", url, json);
            String rawResponse = HttpClient.postJson(url, json);
            logger.debug("ToslaPos response: {}", rawResponse);
            return OBJECT_MAPPER.readValue(rawResponse, new TypeReference<>() {
            });
        } catch (Exception e) {
            throw new GatewayException("ToslaPos JSON request failed: " + e.getMessage(), e);
        }
    }
}
