package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.crypt.KuveytPosCrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.mapper.request.VakifKatilimPosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.VakifKatilimPosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.KuveytPosAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * VakifKatilimPosGateway.
 *
 * <p>Payment gateway implementation for Vakıf Katılım bank.</p>
 * <p>Uses an XML-based API with the root element {@code VakifKatilimVPosMessage} and SHA-1 hashing.</p>
 * <p>Reuses {@link KuveytPosAccount} and {@link KuveytPosCrypt} for account credentials and hashing.</p>
 * <p>All request data is built by {@link VakifKatilimPosRequestDataMapper}
 * and all response data is mapped by {@link VakifKatilimPosResponseDataMapper}.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_SECURE, THREE_D_HOST.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see KuveytPosAccount
 * @see KuveytPosCrypt
 * @see VakifKatilimPosRequestDataMapper
 * @see VakifKatilimPosResponseDataMapper
 */
@Gateway(name = "VakifKatilimPos", accountClass = KuveytPosAccount.class)
public final class VakifKatilimPosGateway extends AbstractBaseGateway {
    /**
     * Supported payment models for this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE,
            Enums.PaymentModel.THREE_D_HOST
    );

    private static final String XML_ROOT = "VakifKatilimVPosMessage";

    private final ICrypt crypt = new KuveytPosCrypt();

    /**
     * Constructs the gateway, wiring the crypt, request data mapper, and response data mapper.
     *
     * @param config gateway configuration; the account must be a {@link KuveytPosAccount}
     * @see VakifKatilimPosRequestDataMapper
     * @see VakifKatilimPosResponseDataMapper
     */
    public VakifKatilimPosGateway(GatewayConfig config) {
        super(config);
        this.requestDataMapper = new VakifKatilimPosRequestDataMapper(this.crypt);
        this.responseDataMapper = new VakifKatilimPosResponseDataMapper();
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
     * @see VakifKatilimPosRequestDataMapper#createNonSecurePaymentRequestData
     * @see VakifKatilimPosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        KuveytPosAccount account = getAccount();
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
     * @see VakifKatilimPosRequestDataMapper#createNonSecurePostAuthPaymentRequestData
     * @see VakifKatilimPosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        KuveytPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(
                account, order);
        Map<String, Object> rawData = sendXml(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, Enums.TransactionType.PAY_POST_AUTH, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Builds 3D Secure form data for browser redirect.
     *
     * <p>For {@code THREE_D_HOST}: delegates entirely to the request data mapper which returns
     * a ready-to-use {@link ThreeDFormData}.</p>
     *
     * <p>For {@code THREE_D_SECURE}: retrieves base request data from the mapper, overrides
     * enrollment-specific fields ({@code OkUrl}, {@code FailUrl}, {@code TransactionSecurity},
     * {@code HashData}), serializes to XML, posts to the bank's enrollment endpoint, and wraps
     * the raw XML response in a {@link ThreeDFormData} as the {@code AuthenticationResponse} input.</p>
     *
     * @param order  order details; must have {@code successUrl} and {@code failUrl} set
     * @param model  payment model; {@code THREE_D_HOST} or {@code THREE_D_SECURE}
     * @param txType transaction type for the underlying payment
     * @param card   card details; required for {@code THREE_D_SECURE}, may be {@code null} for host
     * @return ThreeDFormData containing the redirect URL and form inputs
     * @throws GatewayException if the enrollment request or response parsing fails
     * @see VakifKatilimPosRequestDataMapper#create3DFormData
     * @see VakifKatilimPosRequestDataMapper#createNonSecurePaymentRequestData
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model,
                                        Enums.TransactionType txType, Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        KuveytPosAccount account = getAccount();

        if (Enums.PaymentModel.THREE_D_HOST.equals(model)) {
            return requestDataMapper.create3DFormData(
                    account, order, model, txType, getEndpointUrl(model), card);
        }

        // THREE_D_SECURE: build base data, inject enrollment fields, post for ACS response
        Map<String, Object> enrollData = requestDataMapper.createNonSecurePaymentRequestData(
                account, order, txType, card);
        enrollData.put("OkUrl", order.getSuccessUrl());
        enrollData.put("FailUrl", order.getFailUrl());
        enrollData.put("TransactionSecurity", "3");
        enrollData.put("HashData", crypt.createHash(account, enrollData));
        String xml = XmlUtil.mapToXml(XML_ROOT, enrollData);
        logger.info("VakifKatilimPos 3D enrollment request for order: {}", order.getId());
        String rawResponse = HttpClient.postXml(getEndpointUrl(model), xml);
        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("AuthenticationResponse", rawResponse);
        return new ThreeDFormData(getEndpointUrl(model), inputs);
    }

    /**
     * Completes a 3D Secure payment using the callback data received from the bank.
     *
     * <p>Verifies 3D authentication status and the callback hash before sending a provision
     * XML request to the NON_SECURE endpoint.</p>
     *
     * @param callbackData POST parameters received from the bank's 3D callback
     * @param order        order details for the provision request
     * @param txType       transaction type for the provision (e.g., {@code PAY_AUTH})
     * @param card         card details; may be {@code null} when called from host payment flow
     * @throws HashMismatchException if the bank-supplied hash does not match the computed hash
     * @throws GatewayException      if the provision XML request or response parsing fails
     * @see VakifKatilimPosRequestDataMapper#create3DPaymentRequestData
     * @see VakifKatilimPosResponseDataMapper#map3DPaymentData
     */
    @Override
    public void make3DPayment(Map<String, String> callbackData, Order order,
                              Enums.TransactionType txType, Card card) {
        KuveytPosAccount account = getAccount();
        if (!is3DAuthSuccess(callbackData)) {
            response = buildErrorResponse("3D authentication failed.");
            success = false;
            return;
        }
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        Map<String, Object> requestData = requestDataMapper.create3DPaymentRequestData(
                account, order, txType, callbackData);
        Map<String, Object> rawData = sendXml(requestData);
        response = responseDataMapper.map3DPaymentData(callbackData, rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Not supported by VakifKatilimPos.
     *
     * @param callbackData POST parameters from the bank callback (unused)
     * @param order        order details (unused)
     * @param txType       transaction type (unused)
     * @throws UnsupportedOperationException always; VakifKatilimPos does not support the 3D_PAY model
     * @see Enums.PaymentModel#THREE_D_PAY
     */
    @Override
    public void make3DPayPayment(Map<String, String> callbackData, Order order,
                                 Enums.TransactionType txType) {
        throw new UnsupportedOperationException("VakifKatilimPos does not support the 3D_PAY model.");
    }

    /**
     * Completes a 3D Host payment using the callback data received from the bank.
     *
     * <p>Delegates to {@link #make3DPayment(Map, Order, Enums.TransactionType, Card)}
     * with a {@code null} card argument, as card details are not available in the host flow.</p>
     *
     * @param callbackData POST parameters received from the bank's 3D host callback
     * @param order        order details for the provision request
     * @param txType       transaction type for the provision
     * @throws HashMismatchException if the bank-supplied hash does not match the computed hash
     * @throws GatewayException      if the provision XML request or response parsing fails
     * @see #make3DPayment(Map, Order, Enums.TransactionType, Card)
     */
    @Override
    public void make3DHostPayment(Map<String, String> callbackData, Order order,
                                  Enums.TransactionType txType) {
        make3DPayment(callbackData, order, txType, null);
    }

    /**
     * Cancels a previously authorized or captured payment.
     *
     * <p>Delegates request building to the request data mapper, posts an XML message
     * to the NON_SECURE endpoint, and delegates response parsing to the response data mapper.</p>
     *
     * @param order order details; must reference the original transaction
     * @throws GatewayException if the XML request or response parsing fails
     * @see VakifKatilimPosRequestDataMapper#createCancelRequestData
     * @see VakifKatilimPosResponseDataMapper#mapCancelResponse
     */
    @Override
    public void cancel(Order order) {
        KuveytPosAccount account = getAccount();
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
     * @see VakifKatilimPosRequestDataMapper#createRefundRequestData
     * @see VakifKatilimPosResponseDataMapper#mapRefundResponse
     */
    @Override
    public void refund(Order order) {
        KuveytPosAccount account = getAccount();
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
     * @see VakifKatilimPosRequestDataMapper#createStatusRequestData
     * @see VakifKatilimPosResponseDataMapper#mapStatusResponse
     */
    @Override
    public void status(Order order) {
        KuveytPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        Map<String, Object> rawData = sendXml(requestData);
        response = responseDataMapper.mapStatusResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Queries the transaction history for an order.
     *
     * <p>VakifKatilimPos exposes order history through the same endpoint as order status,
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
     * @param data query parameters ({@code start_date}, {@code end_date}, optionally {@code page})
     */
    @Override
    public void history(Map<String, Object> data) {
        KuveytPosAccount account = getAccount();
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
        KuveytPosAccount account = getAccount();
        Map<String, Object> data = requestDataMapper.createCustomQueryRequestData(account, requestData);
        String url = apiUrl != null ? apiUrl : getEndpointUrl(Enums.PaymentModel.NON_SECURE);
        response = sendXml(data, url);
        success = true;
    }

    /**
     * Returns the gateway account cast to {@link KuveytPosAccount}.
     *
     * @return account instance
     * @throws IllegalStateException if the configured account is not a {@link KuveytPosAccount}
     * @see KuveytPosAccount
     */
    private KuveytPosAccount getAccount() {
        if (!(config.getAccount() instanceof KuveytPosAccount)) {
            throw new IllegalStateException("VakifKatilimPosGateway requires a KuveytPosAccount.");
        }
        return (KuveytPosAccount) config.getAccount();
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
     * Sends an XML request to a specified URL and returns the parsed response.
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
            logger.debug("VakifKatilimPos request XML: {}", xml);
            String rawResponse = HttpClient.postXml(url, xml);
            logger.debug("VakifKatilimPos response XML: {}", rawResponse);
            return XmlUtil.parseToNestedMap(rawResponse);
        } catch (Exception e) {
            throw new GatewayException("VakifKatilimPos XML request failed: " + e.getMessage(), e);
        }
    }
}
