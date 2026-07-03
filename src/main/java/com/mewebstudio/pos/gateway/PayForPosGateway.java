package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.crypt.PayForPosCrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.mapper.request.PayForPosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.PayForPosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.PayForAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;

import java.util.List;
import java.util.Map;

/**
 * PayForPosGateway.
 *
 * <p>Payment gateway implementation for PayFor (QNB Finansbank / Ziraat Katılım).</p>
 * <p>Uses an XML-based API with the root element {@code PayforRequest} and SHA-1 hashing.</p>
 * <p>All request data is built by {@link PayForPosRequestDataMapper}
 * and all response data is mapped by {@link PayForPosResponseDataMapper}.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_SECURE, THREE_D_PAY, THREE_D_HOST.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see PayForAccount
 * @see PayForPosCrypt
 * @see PayForPosRequestDataMapper
 * @see PayForPosResponseDataMapper
 */
@Gateway(name = "PayForPos", accountClass = PayForAccount.class)
public final class PayForPosGateway extends AbstractBaseGateway {
    /**
     * Supported payment models for this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE,
            Enums.PaymentModel.THREE_D_PAY,
            Enums.PaymentModel.THREE_D_HOST
    );

    private static final String XML_ROOT = "PayforRequest";

    private final ICrypt crypt = new PayForPosCrypt();

    /**
     * Constructs the gateway, wiring the crypt, request data mapper, and response data mapper.
     *
     * @param config gateway configuration; the account must be a {@link PayForAccount}
     * @see PayForPosRequestDataMapper
     * @see PayForPosResponseDataMapper
     */
    public PayForPosGateway(GatewayConfig config) {
        super(config);
        this.requestDataMapper = new PayForPosRequestDataMapper(this.crypt);
        this.responseDataMapper = new PayForPosResponseDataMapper();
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
     * <p>Delegates request building to the request data mapper, posts an XML message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order  order details including amount, currency, and installment count
     * @param card   card details including number, expiry, and CVV
     * @param txType transaction type; typically {@code PAY_AUTH} or {@code PAY_PRE_AUTH}
     * @throws GatewayException if the XML request or response parsing fails
     * @see PayForPosRequestDataMapper#createNonSecurePaymentRequestData
     * @see PayForPosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        PayForAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePaymentRequestData(
                account, order, txType, card);
        Map<String, Object> rawData = sendXml(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Captures a previously pre-authorized payment (post-authorization).
     *
     * <p>Delegates request building to the request data mapper, posts an XML message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details; must reference the original pre-authorization
     * @throws GatewayException if the XML request or response parsing fails
     * @see PayForPosRequestDataMapper#createNonSecurePostAuthPaymentRequestData
     * @see PayForPosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        PayForAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(
                account, order);
        Map<String, Object> rawData = sendXml(requestData);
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
     * @param model  payment model; {@code THREE_D_SECURE}, {@code THREE_D_PAY}, or {@code THREE_D_HOST}
     * @param txType transaction type for the underlying payment
     * @param card   card details; required for {@code THREE_D_SECURE} and {@code THREE_D_PAY}
     * @return ThreeDFormData containing the redirect URL and signed form inputs
     * @see PayForPosRequestDataMapper#create3DFormData
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model,
                                        Enums.TransactionType txType, Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        PayForAccount account = getAccount();
        logger.info("PayForPos 3D form data prepared for model: {}", model);
        return requestDataMapper.create3DFormData(account, order, model, txType, getEndpointUrl(model), card);
    }

    /**
     * Completes a 3D Secure payment using the callback data received from the bank.
     *
     * <p>Verifies the callback hash first, then checks 3D authentication status before
     * sending a provision XML request to the NON_SECURE endpoint.</p>
     *
     * @param callbackData POST parameters received from the bank's 3D callback
     * @param order        order details for the provision request
     * @param txType       transaction type for the provision
     * @param card         card details (unused in the provision request; data comes from callback)
     * @throws HashMismatchException if the bank-supplied hash does not match the computed hash
     * @throws GatewayException      if the provision XML request or response parsing fails
     * @see PayForPosRequestDataMapper#create3DPaymentRequestData
     * @see PayForPosResponseDataMapper#map3DPaymentData
     */
    @Override
    public void make3DPayment(Map<String, String> callbackData, Order order,
                              Enums.TransactionType txType, Card card) {
        PayForAccount account = getAccount();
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
        Map<String, Object> rawData = sendXml(requestData);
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
     * @see PayForPosResponseDataMapper#map3DPayResponseData
     */
    @Override
    public void make3DPayPayment(Map<String, String> callbackData, Order order,
                                 Enums.TransactionType txType) {
        PayForAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DPayResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Completes a 3D Host payment using the callback data received from the bank.
     *
     * <p>For PayForPos the 3D Host flow is identical to the 3D Pay flow; this method
     * delegates to {@link #make3DPayPayment(Map, Order, Enums.TransactionType)}.</p>
     *
     * @param callbackData POST parameters received from the bank's 3D host callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if the bank-supplied hash does not match the computed hash
     * @see #make3DPayPayment(Map, Order, Enums.TransactionType)
     */
    @Override
    public void make3DHostPayment(Map<String, String> callbackData, Order order,
                                  Enums.TransactionType txType) {
        make3DPayPayment(callbackData, order, txType);
    }

    /**
     * Cancels a previously authorized or captured payment.
     *
     * <p>Delegates request building to the request data mapper, posts an XML message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details; must reference the original transaction
     * @throws GatewayException if the XML request or response parsing fails
     * @see PayForPosRequestDataMapper#createCancelRequestData
     * @see PayForPosResponseDataMapper#mapCancelResponse
     */
    @Override
    public void cancel(Order order) {
        PayForAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createCancelRequestData(account, order);
        Map<String, Object> rawData = sendXml(requestData);
        response = responseDataMapper.mapCancelResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Refunds a previously captured payment, fully or partially.
     *
     * <p>Delegates request building to the request data mapper, posts an XML message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details including the amount to refund
     * @throws GatewayException if the XML request or response parsing fails
     * @see PayForPosRequestDataMapper#createRefundRequestData
     * @see PayForPosResponseDataMapper#mapRefundResponse
     */
    @Override
    public void refund(Order order) {
        PayForAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createRefundRequestData(
                account, order, Enums.TransactionType.REFUND);
        Map<String, Object> rawData = sendXml(requestData);
        response = responseDataMapper.mapRefundResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Queries the current status of an order.
     *
     * <p>Delegates request building to the request data mapper, posts an XML message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details; the order ID is used to identify the transaction
     * @throws GatewayException if the XML request or response parsing fails
     * @see PayForPosRequestDataMapper#createStatusRequestData
     * @see PayForPosResponseDataMapper#mapStatusResponse
     */
    @Override
    public void status(Order order) {
        PayForAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        Map<String, Object> rawData = sendXml(requestData);
        response = responseDataMapper.mapStatusResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Queries the transaction history for an order.
     *
     * <p>Delegates request building to the request data mapper, posts an XML message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details; the order ID is used to identify the transaction
     * @throws GatewayException if the XML request or response parsing fails
     * @see PayForPosRequestDataMapper#createOrderHistoryRequestData
     * @see PayForPosResponseDataMapper#mapOrderHistoryResponse
     */
    @Override
    public void orderHistory(Order order) {
        PayForAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createOrderHistoryRequestData(account, order);
        Map<String, Object> rawData = sendXml(requestData);
        response = responseDataMapper.mapOrderHistoryResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @param data query parameters ({@code start_date}, {@code end_date}, optionally {@code page})
     */
    @Override
    public void history(Map<String, Object> data) {
        PayForAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createHistoryRequestData(account, data);
        Map<String, Object> rawData = sendXml(requestData);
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
        PayForAccount account = getAccount();
        Map<String, Object> data = requestDataMapper.createCustomQueryRequestData(account, requestData);
        String url = apiUrl != null ? apiUrl : getEndpointUrl(Enums.PaymentModel.NON_SECURE);
        response = sendXml(data, url);
        success = true;
    }

    /**
     * Returns the gateway account cast to {@link PayForAccount}.
     *
     * @return account instance
     * @throws IllegalStateException if the configured account is not a {@link PayForAccount}
     * @see PayForAccount
     */
    private PayForAccount getAccount() {
        if (!(config.getAccount() instanceof PayForAccount)) {
            throw new IllegalStateException("PayForPosGateway requires a PayForAccount.");
        }
        return (PayForAccount) config.getAccount();
    }

    /**
     * Serializes the request data map to XML, posts it to the NON_SECURE endpoint,
     * and parses the raw XML response into a nested map.
     *
     * @param requestData key-value pairs to serialize as XML children of {@value #XML_ROOT}
     * @return parsed response as a nested map
     * @throws GatewayException if the HTTP request fails or the response cannot be parsed
     * @see XmlUtil#mapToXml(String, Map)
     * @see XmlUtil#parseToNestedMap(String)
     * @see HttpClient#postXml(String, String)
     */
    private Map<String, Object> sendXml(Map<String, Object> requestData) {
        return sendXml(requestData, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
    }

    /**
     * Sends an XML request to the specified URL and returns the parsed response.
     *
     * @param requestData key-value pairs to serialize as XML children of {@value #XML_ROOT}
     * @param url         endpoint URL to post the XML to
     * @return parsed response as a nested map
     * @throws GatewayException if the HTTP request fails or the response cannot be parsed
     * @see XmlUtil#mapToXml(String, Map)
     * @see XmlUtil#parseToNestedMap(String)
     * @see HttpClient#postXml(String, String)
     */
    private Map<String, Object> sendXml(Map<String, Object> requestData, String url) {
        try {
            String xml = XmlUtil.mapToXml(XML_ROOT, requestData);
            logger.debug("PayForPos request XML: {}", xml);
            String rawResponse = HttpClient.postXml(url, xml);
            logger.debug("PayForPos response XML: {}", rawResponse);
            return XmlUtil.parseToNestedMap(rawResponse);
        } catch (Exception e) {
            throw new GatewayException("PayForPos XML request failed: " + e.getMessage(), e);
        }
    }
}
