package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.crypt.KuveytPosCrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.mapper.request.KuveytPosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.KuveytPosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.KuveytPosAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * KuveytPosGateway.
 *
 * <p>Payment gateway implementation for Kuveyt Türk bank.</p>
 * <p>Uses an XML-based API ({@code KuveytTurkVPosMessage} root element) with SHA-1 hashing.</p>
 *
 * <p>3D Secure flow sends an enrollment check XML to the bank, which returns an HTML page
 * containing the ACS redirect form. The gateway parses that HTML to extract form fields.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_SECURE.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see KuveytPosAccount
 * @see KuveytPosCrypt
 * @see KuveytPosRequestDataMapper
 * @see KuveytPosResponseDataMapper
 */
@Gateway(name = "KuveytPos", accountClass = KuveytPosAccount.class)
public final class KuveytPosGateway extends AbstractBaseGateway {
    /**
     * Supported payment models for this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE
    );

    private static final String XML_ROOT = "KuveytTurkVPosMessage";

    private static final Pattern ACS_URL_PATTERN =
            Pattern.compile("action=\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern INPUT_PATTERN =
            Pattern.compile("<input[^>]+name=\"([^\"]+)\"[^>]+value=\"([^\"]*)\"",
                    Pattern.CASE_INSENSITIVE);

    private final ICrypt crypt;

    /**
     * Constructs the gateway, wires crypt, request mapper, and response mapper.
     *
     * @param config gateway configuration (must use {@link KuveytPosAccount})
     */
    public KuveytPosGateway(GatewayConfig config) {
        super(config);
        this.crypt = new KuveytPosCrypt();
        this.requestDataMapper = new KuveytPosRequestDataMapper(this.crypt);
        this.responseDataMapper = new KuveytPosResponseDataMapper();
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
     * @param txType transaction type (PAY_AUTH supported)
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        KuveytPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePaymentRequestData(
                account, order, txType, card);
        Map<String, Object> rawData = sendXml(requestData, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
        response = responseDataMapper.mapPaymentResponse(rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support post-auth
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        throw new UnsupportedOperationException("KuveytPos does not support post-auth payments.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Sends an enrollment check XML to the bank. The bank returns an HTML page containing
     * the ACS redirect form. This method parses that HTML to extract the ACS URL and form inputs.</p>
     *
     * @param order  order details (must have successUrl and failUrl)
     * @param model  payment model
     * @param txType transaction type
     * @param card   card details
     * @return ThreeDFormData with ACS URL and form inputs (PaReq, MD, etc.)
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model, Enums.TransactionType txType,
                                        Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        KuveytPosAccount account = getAccount();
        Map<String, Object> enrollData = ((KuveytPosRequestDataMapper) requestDataMapper)
                .createEnrollmentCheckRequestData(account, order, card);
        String xml = XmlUtil.mapToXml(XML_ROOT, enrollData);
        logger.debug("KuveytPos enrollment request");
        String htmlResponse = HttpClient.postXml(getEndpointUrl(Enums.PaymentModel.THREE_D_SECURE), xml);
        return parseEnrollmentHtml(htmlResponse);
    }

    /**
     * {@inheritDoc}
     *
     * @param callbackData POST data from bank 3D callback
     * @param order        order details
     * @param txType       transaction type
     * @param card         card details (unused — data comes from callback)
     * @throws HashMismatchException if 3D hash verification fails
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
        Map<String, Object> rawData = sendXml(requestData, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
        response = responseDataMapper.map3DPaymentData(callbackData, rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support 3D_PAY model
     */
    @Override
    public void make3DPayPayment(Map<String, String> callbackData, Order order,
                                 Enums.TransactionType txType) {
        throw new UnsupportedOperationException("KuveytPos does not support 3D_PAY model.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support 3D_HOST model
     */
    @Override
    public void make3DHostPayment(Map<String, String> callbackData, Order order,
                                  Enums.TransactionType txType) {
        throw new UnsupportedOperationException("KuveytPos does not support 3D_HOST model.");
    }

    /**
     * {@inheritDoc}
     *
     * @param order order to cancel
     */
    @Override
    public void cancel(Order order) {
        KuveytPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createCancelRequestData(account, order);
        Map<String, Object> rawData = sendXml(requestData, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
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
        KuveytPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createRefundRequestData(
                account, order, Enums.TransactionType.REFUND);
        Map<String, Object> rawData = sendXml(requestData, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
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
        KuveytPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        Map<String, Object> rawData = sendXml(requestData, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
        response = responseDataMapper.mapStatusResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support order history
     */
    @Override
    public void orderHistory(Order order) {
        throw new UnsupportedOperationException("KuveytPos does not support order history queries.");
    }

    /**
     * Gets the account from the configuration, ensuring it is a KuveytPosAccount.
     *
     * @return KuveytPosAccount from configuration
     * @throws IllegalStateException if the account is not a KuveytPosAccount
     */
    private KuveytPosAccount getAccount() {
        if (!(config.getAccount() instanceof KuveytPosAccount)) {
            throw new IllegalStateException("KuveytPosGateway requires a KuveytPosAccount.");
        }
        return (KuveytPosAccount) config.getAccount();
    }

    /**
     * Sends an XML request to the bank and parses the XML response into a nested map.
     *
     * @param requestData the request data to be converted to XML
     * @param url         the endpoint URL to send the request to
     * @return a nested map representing the parsed XML response
     * @throws GatewayException if the request fails or the response cannot be parsed
     */
    private Map<String, Object> sendXml(Map<String, Object> requestData, String url) {
        try {
            String xml = XmlUtil.mapToXml(XML_ROOT, requestData);
            logger.debug("KuveytPos request: {}", xml);
            String rawResponse = HttpClient.postXml(url, xml);
            logger.debug("KuveytPos response: {}", rawResponse);
            return XmlUtil.parseToNestedMap(rawResponse);
        } catch (Exception e) {
            throw new GatewayException("KuveytPos XML request failed: " + e.getMessage(), e);
        }
    }

    /**
     * Parses the enrollment HTML returned by the bank to extract the ACS URL and form inputs.
     *
     * @param html the HTML response from the bank's enrollment check
     * @return a ThreeDFormData object containing the ACS URL and form inputs
     * @throws GatewayException if the HTML is empty or the ACS URL cannot be found
     */
    private ThreeDFormData parseEnrollmentHtml(String html) {
        if (html == null || html.isBlank()) {
            throw new GatewayException("KuveytPos enrollment returned empty response.");
        }
        String acsUrl = "";
        Matcher urlMatcher = ACS_URL_PATTERN.matcher(html);
        if (urlMatcher.find()) {
            acsUrl = urlMatcher.group(1);
        }
        Map<String, String> inputs = new LinkedHashMap<>();
        Matcher inputMatcher = INPUT_PATTERN.matcher(html);
        while (inputMatcher.find()) {
            inputs.put(inputMatcher.group(1), inputMatcher.group(2));
        }
        if (acsUrl.isBlank()) {
            throw new GatewayException("KuveytPos enrollment: ACS URL not found in response.");
        }
        return new ThreeDFormData(acsUrl, inputs);
    }
}
