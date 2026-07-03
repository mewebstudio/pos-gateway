package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.crypt.PosNetCrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.mapper.request.PosNetRequestDataMapper;
import com.mewebstudio.pos.mapper.response.PosNetResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.PosNetAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;

import java.util.List;
import java.util.Map;

/**
 * PosNetGateway.
 *
 * <p>Payment gateway implementation for PosNet (Yapı Kredi Bank).</p>
 * <p>Uses an XML-based API with the root element {@code posnetRequest} and SHA-256 hashing.</p>
 * <p>All request data is built by {@link PosNetRequestDataMapper}
 * and all response data is mapped by {@link PosNetResponseDataMapper}.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_SECURE, THREE_D_PAY.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see PosNetAccount
 * @see PosNetCrypt
 * @see PosNetRequestDataMapper
 * @see PosNetResponseDataMapper
 */
@Gateway(name = "PosNet", accountClass = PosNetAccount.class)
public final class PosNetGateway extends AbstractBaseGateway {
    /**
     * Supported payment models for this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE,
            Enums.PaymentModel.THREE_D_PAY
    );

    private static final String XML_ROOT = "posnetRequest";

    private final ICrypt crypt = new PosNetCrypt();

    /**
     * Constructs the gateway, wiring the crypt, request data mapper, and response data mapper.
     *
     * @param config gateway configuration; the account must be a {@link PosNetAccount}
     * @see PosNetRequestDataMapper
     * @see PosNetResponseDataMapper
     */
    public PosNetGateway(GatewayConfig config) {
        super(config);
        this.requestDataMapper = new PosNetRequestDataMapper(this.crypt);
        this.responseDataMapper = new PosNetResponseDataMapper();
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
     * @param txType transaction type; must be {@code PAY_AUTH} or {@code PAY_PRE_AUTH}
     * @throws GatewayException if the XML request or response parsing fails
     * @see PosNetRequestDataMapper#createNonSecurePaymentRequestData
     * @see PosNetResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        PosNetAccount account = getAccount();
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
     * @see PosNetRequestDataMapper#createNonSecurePostAuthPaymentRequestData
     * @see PosNetResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        PosNetAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(
                account, order);
        Map<String, Object> rawData = sendXml(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, Enums.TransactionType.PAY_POST_AUTH, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Builds 3D Secure form data for browser redirect.
     *
     * <p>Delegates entirely to the request data mapper which computes the MAC and returns
     * a ready-to-use {@link ThreeDFormData}.</p>
     *
     * @param order  order details; must have {@code successUrl} and {@code failUrl} set
     * @param model  payment model; {@code THREE_D_SECURE} or {@code THREE_D_PAY}
     * @param txType transaction type for the underlying payment
     * @param card   card details
     * @return ThreeDFormData containing the redirect URL and signed form inputs
     * @see PosNetRequestDataMapper#create3DFormData
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model,
                                        Enums.TransactionType txType, Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        PosNetAccount account = getAccount();
        logger.info("PosNet 3D form data prepared for model: {}", model);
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
     * @param card         card details; may be {@code null} when not required by the flow
     * @throws HashMismatchException if the bank-supplied MAC does not match the computed MAC
     * @throws GatewayException      if the provision XML request or response parsing fails
     * @see PosNetRequestDataMapper#create3DPaymentRequestData
     * @see PosNetResponseDataMapper#map3DPaymentData
     */
    @Override
    public void make3DPayment(Map<String, String> callbackData, Order order,
                              Enums.TransactionType txType, Card card) {
        PosNetAccount account = getAccount();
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
     * request is needed. The callback MAC is verified and the response is mapped directly
     * from the callback data.</p>
     *
     * @param callbackData POST parameters received from the bank's 3D pay callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if the bank-supplied MAC does not match the computed MAC
     * @see PosNetResponseDataMapper#map3DPayResponseData
     */
    @Override
    public void make3DPayPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType) {
        PosNetAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DPayResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Not supported by PosNet.
     *
     * @param callbackData POST parameters from the bank callback (unused)
     * @param order        order details (unused)
     * @param txType       transaction type (unused)
     * @throws UnsupportedOperationException always; PosNet does not support the 3D_HOST model
     * @see Enums.PaymentModel#THREE_D_HOST
     */
    @Override
    public void make3DHostPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType) {
        throw new UnsupportedOperationException("PosNet does not support the 3D_HOST model.");
    }

    /**
     * Cancels a previously authorized or captured payment.
     *
     * <p>Delegates request building to the request data mapper, posts an XML message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details; must reference the original transaction
     * @throws GatewayException if the XML request or response parsing fails
     * @see PosNetRequestDataMapper#createCancelRequestData
     * @see PosNetResponseDataMapper#mapCancelResponse
     */
    @Override
    public void cancel(Order order) {
        PosNetAccount account = getAccount();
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
     * @see PosNetRequestDataMapper#createRefundRequestData
     * @see PosNetResponseDataMapper#mapRefundResponse
     */
    @Override
    public void refund(Order order) {
        PosNetAccount account = getAccount();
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
     * @see PosNetRequestDataMapper#createStatusRequestData
     * @see PosNetResponseDataMapper#mapStatusResponse
     */
    @Override
    public void status(Order order) {
        PosNetAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        Map<String, Object> rawData = sendXml(requestData);
        response = responseDataMapper.mapStatusResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Queries the transaction history for an order.
     *
     * <p>PosNet exposes order history through the same endpoint as order status,
     * so this method delegates directly to {@link #status(Order)}.</p>
     *
     * @param order order details; the order ID is used to identify the transaction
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
        response = sendXml(data, url);
        success = true;
    }

    /**
     * Returns the gateway account cast to {@link PosNetAccount}.
     *
     * @return account instance
     * @throws IllegalStateException if the configured account is not a {@link PosNetAccount}
     * @see PosNetAccount
     */
    private PosNetAccount getAccount() {
        if (!(config.getAccount() instanceof PosNetAccount)) {
            throw new IllegalStateException("PosNetGateway requires a PosNetAccount.");
        }
        return (PosNetAccount) config.getAccount();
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
     * Serializes the request data map to XML, posts it to the specified endpoint,
     * and parses the raw XML response into a nested map.
     *
     * @param requestData key-value pairs to serialize as XML children of {@value #XML_ROOT}
     * @param url         target endpoint URL
     * @return parsed response as a nested map
     * @throws GatewayException if the HTTP request fails or the response cannot be parsed
     * @see XmlUtil#mapToXml(String, Map)
     * @see XmlUtil#parseToNestedMap(String)
     * @see HttpClient#postXml(String, String)
     */
    private Map<String, Object> sendXml(Map<String, Object> requestData, String url) {
        try {
            String xml = XmlUtil.mapToXml(XML_ROOT, requestData);
            logger.debug("PosNet request XML: {}", xml);
            String rawResponse = HttpClient.postXml(url, xml);
            logger.debug("PosNet response XML: {}", rawResponse);
            return XmlUtil.parseToNestedMap(rawResponse);
        } catch (Exception e) {
            throw new GatewayException("PosNet XML request failed: " + e.getMessage(), e);
        }
    }
}
