package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.crypt.PayFlexCrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.mapper.request.PayFlexV4PosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.PayFlexV4PosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.PayFlexAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PayFlexV4PosGateway.
 *
 * <p>Payment gateway implementation for VakıfBank PayFlex VPOS 7/24.
 * Delegates all request building to {@link PayFlexV4PosRequestDataMapper}
 * and all response normalization to {@link PayFlexV4PosResponseDataMapper}.</p>
 *
 * <p>Non-secure and management operations use form-encoded POST.
 * The 3D enrollment uses an OOS form POST to the configured 3D endpoint
 * that returns XML containing the ACS URL and form fields required for
 * the customer redirect.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_SECURE, THREE_D_PAY.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see PayFlexAccount
 * @see PayFlexCrypt
 * @see PayFlexV4PosRequestDataMapper
 * @see PayFlexV4PosResponseDataMapper
 */
@Gateway(name = "PayFlexV4Pos", accountClass = PayFlexAccount.class)
public final class PayFlexV4PosGateway extends AbstractBaseGateway {
    /**
     * Payment models supported by this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE,
            Enums.PaymentModel.THREE_D_PAY
    );

    /**
     * Crypt implementation used for hash operations.
     */
    private final ICrypt crypt = new PayFlexCrypt();

    /**
     * Constructs the gateway, wiring the request and response data mappers.
     *
     * @param config gateway configuration; the account must be a {@link PayFlexAccount}
     * @see PayFlexV4PosRequestDataMapper
     * @see PayFlexV4PosResponseDataMapper
     */
    public PayFlexV4PosGateway(GatewayConfig config) {
        super(config);
        this.requestDataMapper = new PayFlexV4PosRequestDataMapper(this.crypt);
        this.responseDataMapper = new PayFlexV4PosResponseDataMapper();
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
     * Executes a non-secure (direct) payment via form-encoded POST.
     *
     * <p>Delegates request building to
     * {@link PayFlexV4PosRequestDataMapper#createNonSecurePaymentRequestData} and
     * response normalization to
     * {@link PayFlexV4PosResponseDataMapper#mapPaymentResponse}.</p>
     *
     * @param order  order details
     * @param card   card details
     * @param txType transaction type (PAY_AUTH or PAY_PRE_AUTH)
     * @throws GatewayException if the HTTP request or response processing fails
     * @see PayFlexV4PosRequestDataMapper#createNonSecurePaymentRequestData
     * @see PayFlexV4PosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        PayFlexAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePaymentRequestData(
                account, order, txType, card);
        logger.info("PayFlexV4Pos non-secure payment request for order: {}", order.getId());
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Executes a post-authorization (capture) payment via form-encoded POST.
     *
     * <p>Delegates request building to
     * {@link PayFlexV4PosRequestDataMapper#createNonSecurePostAuthPaymentRequestData} and
     * response normalization to
     * {@link PayFlexV4PosResponseDataMapper#mapPaymentResponse}.</p>
     *
     * @param order order details including the reference from the pre-auth
     * @throws GatewayException if the HTTP request or response processing fails
     * @see PayFlexV4PosRequestDataMapper#createNonSecurePostAuthPaymentRequestData
     * @see PayFlexV4PosResponseDataMapper#mapPaymentResponse
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        PayFlexAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(
                account, order);
        logger.info("PayFlexV4Pos post-auth request for order: {}", order.getId());
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapPaymentResponse(rawData, Enums.TransactionType.PAY_POST_AUTH, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Performs the OOS 3D enrollment and returns ACS redirect form data.
     *
     * <p>Step 1: Calls
     * {@link PayFlexV4PosRequestDataMapper#create3DFormData} to build the OOS
     * enrollment form inputs, then POSTs them as a form to the OOS endpoint URL
     * returned by the mapper. The bank responds with an XML document.</p>
     *
     * <p>Step 2: Parses the XML to extract {@code ACSUrl}, {@code PaReq}, and
     * {@code MD}, then returns a {@link ThreeDFormData} targeting the ACS URL.</p>
     *
     * @param order  order details; success and fail URLs must be set
     * @param model  payment model (THREE_D_SECURE or THREE_D_PAY)
     * @param txType transaction type
     * @param card   card details (maybe {@code null})
     * @return populated {@link ThreeDFormData} targeting the ACS URL
     * @throws GatewayException                 if the enrollment request, XML parsing, or ACS URL extraction fails
     * @throws UnsupportedPaymentModelException if {@code model} is not supported
     * @see PayFlexV4PosRequestDataMapper#create3DFormData
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model,
                                        Enums.TransactionType txType, Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        PayFlexAccount account = getAccount();
        ThreeDFormData formData = requestDataMapper.create3DFormData(
                account, order, model, txType, getEndpointUrl(model), card);
        logger.info("PayFlexV4Pos OOS enrollment request for order: {}", order.getId());
        String rawXmlResponse = HttpClient.postForm(formData.gatewayUrl(), formData.inputs());
        Map<String, Object> parsed = XmlUtil.parseToNestedMap(rawXmlResponse);
        String acsUrl = (String) parsed.getOrDefault("ACSUrl", parsed.get("AcsUrl"));
        if (acsUrl == null || acsUrl.isBlank()) {
            throw new GatewayException("ACSUrl not found in PayFlexV4 enrollment response.");
        }
        String paReq = (String) parsed.getOrDefault("PaReq", "");
        String md = (String) parsed.getOrDefault("MD", parsed.getOrDefault("Md", ""));
        Map<String, String> acsInputs = new LinkedHashMap<>();
        acsInputs.put("PaReq", paReq != null ? paReq : "");
        acsInputs.put("MD", md != null ? md : "");
        acsInputs.put("TermUrl", order.getSuccessUrl());
        return new ThreeDFormData(acsUrl, acsInputs);
    }

    /**
     * Completes a THREE_D_SECURE payment after the ACS callback.
     *
     * <p>Verifies the callback hash and 3D authentication status before
     * sending the provision request via form-encoded POST. Delegates request
     * building to {@link PayFlexV4PosRequestDataMapper#create3DPaymentRequestData}
     * and response normalization to
     * {@link PayFlexV4PosResponseDataMapper#map3DPaymentData}.</p>
     *
     * @param callbackData POST parameters received from the ACS callback
     * @param order        order details
     * @param txType       transaction type
     * @param card         card details (maybe {@code null})
     * @throws HashMismatchException if the callback hash verification fails
     * @throws GatewayException      if the HTTP request or response processing fails
     * @see PayFlexV4PosRequestDataMapper#create3DPaymentRequestData
     * @see PayFlexV4PosResponseDataMapper#map3DPaymentData
     */
    @Override
    public void make3DPayment(Map<String, String> callbackData, Order order,
                              Enums.TransactionType txType, Card card) {
        PayFlexAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        if (!is3DAuthSuccess(callbackData)) {
            response = buildErrorResponse(
                    "3D authentication failed. Status=" + callbackData.get("Status"));
            success = false;
            return;
        }
        Map<String, Object> requestData = requestDataMapper.create3DPaymentRequestData(
                account, order, txType, callbackData);
        logger.info("PayFlexV4Pos 3D provision request for order: {}", order.getId());
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.map3DPaymentData(callbackData, rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Completes a THREE_D_PAY payment using the bank callback data.
     *
     * <p>Verifies the callback hash before delegating response normalization to
     * {@link PayFlexV4PosResponseDataMapper#map3DPayResponseData}.</p>
     *
     * @param callbackData POST parameters received from the bank callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if the callback hash verification fails
     * @see PayFlexV4PosResponseDataMapper#map3DPayResponseData
     */
    @Override
    public void make3DPayPayment(Map<String, String> callbackData, Order order,
                                 Enums.TransactionType txType) {
        PayFlexAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DPayResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Not supported by PayFlexV4Pos.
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
                "PayFlexV4Pos does not support the THREE_D_HOST payment model.");
    }

    /**
     * Cancels an existing payment via form-encoded POST.
     *
     * <p>Delegates request building to
     * {@link PayFlexV4PosRequestDataMapper#createCancelRequestData} and
     * response normalization to
     * {@link PayFlexV4PosResponseDataMapper#mapCancelResponse}.</p>
     *
     * @param order order whose payment is to be canceled
     * @throws GatewayException if the HTTP request or response processing fails
     * @see PayFlexV4PosRequestDataMapper#createCancelRequestData
     * @see PayFlexV4PosResponseDataMapper#mapCancelResponse
     */
    @Override
    public void cancel(Order order) {
        PayFlexAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createCancelRequestData(account, order);
        logger.info("PayFlexV4Pos cancel for order: {}", order.getId());
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapCancelResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Refunds an existing payment via form-encoded POST.
     *
     * <p>Delegates request building to
     * {@link PayFlexV4PosRequestDataMapper#createRefundRequestData} and
     * response normalization to
     * {@link PayFlexV4PosResponseDataMapper#mapRefundResponse}.</p>
     *
     * @param order order whose payment is to be refunded
     * @throws GatewayException if the HTTP request or response processing fails
     * @see PayFlexV4PosRequestDataMapper#createRefundRequestData
     * @see PayFlexV4PosResponseDataMapper#mapRefundResponse
     */
    @Override
    public void refund(Order order) {
        PayFlexAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createRefundRequestData(
                account, order, Enums.TransactionType.REFUND);
        logger.info("PayFlexV4Pos refund for order: {}", order.getId());
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapRefundResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Queries the status of an existing order via form-encoded POST.
     *
     * <p>Delegates request building to
     * {@link PayFlexV4PosRequestDataMapper#createStatusRequestData} and
     * response normalization to
     * {@link PayFlexV4PosResponseDataMapper#mapStatusResponse}.</p>
     *
     * @param order order to query
     * @throws GatewayException if the HTTP request or response processing fails
     * @see PayFlexV4PosRequestDataMapper#createStatusRequestData
     * @see PayFlexV4PosResponseDataMapper#mapStatusResponse
     */
    @Override
    public void status(Order order) {
        PayFlexAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        logger.info("PayFlexV4Pos status query for order: {}", order.getId());
        Map<String, Object> rawData = sendForm(requestData);
        response = responseDataMapper.mapStatusResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Not supported by PayFlexV4Pos.
     *
     * @param order unused
     * @throws UnsupportedOperationException always
     */
    @Override
    public void orderHistory(Order order) {
        throw new UnsupportedOperationException(
                "PayFlexV4Pos does not support order history queries.");
    }

    /**
     * {@inheritDoc}
     *
     * @param requestData raw request fields
     * @param apiUrl      custom endpoint URL; {@code null} uses the default non-secure endpoint
     */
    @Override
    public void customQuery(Map<String, Object> requestData, String apiUrl) {
        PayFlexAccount account = getAccount();
        Map<String, Object> data = requestDataMapper.createCustomQueryRequestData(account, requestData);
        String url = apiUrl != null ? apiUrl : getEndpointUrl(Enums.PaymentModel.NON_SECURE);
        response = sendForm(data, url);
        success = true;
    }

    /**
     * Returns the gateway account cast to {@link PayFlexAccount}.
     *
     * @return typed account instance
     * @throws IllegalStateException if the configured account is not a {@link PayFlexAccount}
     * @see PayFlexAccount
     */
    private PayFlexAccount getAccount() {
        if (!(config.getAccount() instanceof PayFlexAccount)) {
            throw new IllegalStateException("PayFlexV4PosGateway requires a PayFlexAccount.");
        }
        return (PayFlexAccount) config.getAccount();
    }

    /**
     * Converts a {@code Map<String, Object>} to a {@code Map<String, String>}
     * by calling {@link Object#toString()} on each value.
     *
     * @param source source map with object values
     * @return map with string values; {@code null} values become the string {@code "null"}
     */
    private Map<String, String> toStringMap(Map<String, Object> source) {
        Map<String, String> result = new LinkedHashMap<>();
        if (source != null) {
            source.forEach((key, value) -> result.put(key, value != null ? value.toString() : ""));
        }
        return result;
    }

    /**
     * Widens a {@code Map<String, String>} to a {@code Map<String, Object>}.
     *
     * @param source source map with string values
     * @return map with object values
     */
    private Map<String, Object> toObjectMap(Map<String, String> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (source != null) {
            result.putAll(source);
        }
        return result;
    }

    /**
     * Parses a URL-encoded response string (e.g., {@code key1=val1&key2=val2})
     * into a string map. Values are decoded with {@link URLDecoder}.
     *
     * @param raw URL-encoded response body
     * @return parsed key-value map; empty map if {@code raw} is blank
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

    /**
     * Converts the request data to a string map, POSTs it as a form to the NON_SECURE endpoint,
     * and returns the URL-encoded response as an object map.
     *
     * @param requestData request payload
     * @return parsed response as an object map
     * @throws GatewayException if the HTTP request fails
     * @see HttpClient#postForm(String, Map)
     */
    private Map<String, Object> sendForm(Map<String, Object> requestData) {
        return sendForm(requestData, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
    }

    /**
     * Sends a form-encoded POST request to the specified URL with the given request data.
     * Logs the request and response for debugging purposes.
     *
     * @param requestData request payload as a map of key-value pairs
     * @param url         endpoint URL to send the request to
     * @return parsed response as an object map
     * @throws GatewayException if the HTTP request fails
     * @see HttpClient#postForm(String, Map)
     */
    private Map<String, Object> sendForm(Map<String, Object> requestData, String url) {
        Map<String, String> form = toStringMap(requestData);
        logger.debug("PayFlexV4Pos form request: {}", form);
        String raw = HttpClient.postForm(url, form);
        logger.debug("PayFlexV4Pos form response: {}", raw);
        return toObjectMap(parseUrlEncoded(raw));
    }
}
