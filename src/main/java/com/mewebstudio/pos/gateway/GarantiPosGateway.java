package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.GarantiPosCrypt;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.UnsupportedTransactionTypeException;
import com.mewebstudio.pos.mapper.request.GarantiPosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.GarantiPosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.GarantiPosAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;

import java.util.List;
import java.util.Map;

/**
 * GarantiPosGateway.
 *
 * <p>Payment gateway implementation for Garanti BBVA bank.</p>
 * <p>Uses an XML-based API ({@code GVPSRequest} root element) with SHA-512 hashing.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_SECURE, THREE_D_PAY, THREE_D_HOST.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see GarantiPosAccount
 * @see GarantiPosCrypt
 * @see GarantiPosRequestDataMapper
 * @see GarantiPosResponseDataMapper
 */
@Gateway(name = "GarantiPos", accountClass = GarantiPosAccount.class)
public final class GarantiPosGateway extends AbstractBaseGateway {
    /**
     * Supported payment models for this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE,
            Enums.PaymentModel.THREE_D_PAY,
            Enums.PaymentModel.THREE_D_HOST
    );

    private static final String XML_ROOT = "GVPSRequest";

    private final ICrypt crypt;

    /**
     * Constructs the gateway, wires crypt, request mapper, and response mapper.
     *
     * @param config gateway configuration (must use {@link GarantiPosAccount})
     */
    public GarantiPosGateway(GatewayConfig config) {
        super(config);
        this.crypt = new GarantiPosCrypt();
        this.requestDataMapper = new GarantiPosRequestDataMapper(this.crypt);
        this.responseDataMapper = new GarantiPosResponseDataMapper();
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
                    "GarantiPos regular payment supports PAY_AUTH or PAY_PRE_AUTH only.");
        }
        GarantiPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePaymentRequestData(
                account, order, txType, card);
        Map<String, Object> rawData = sendXml(requestData);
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
        GarantiPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(
                account, order);
        Map<String, Object> rawData = sendXml(requestData);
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
        GarantiPosAccount account = getAccount();
        return requestDataMapper.create3DFormData(account, order, model, txType,
                getEndpointUrl(model), card);
    }

    /**
     * {@inheritDoc}
     *
     * @param callbackData POST data from bank 3D callback
     * @param order        order details
     * @param txType       transaction type
     * @param card         card details (unused — 3D data comes from callback)
     * @throws HashMismatchException if 3D hash verification fails
     */
    @Override
    public void make3DPayment(Map<String, String> callbackData, Order order,
                              Enums.TransactionType txType, Card card) {
        GarantiPosAccount account = getAccount();
        if (!is3DAuthSuccess(callbackData)) {
            response = buildErrorResponse(
                    "3D authentication failed. mdStatus=" + callbackData.get("mdstatus"));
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
        GarantiPosAccount account = getAccount();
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
        GarantiPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createCancelRequestData(account, order);
        Map<String, Object> rawData = sendXml(requestData);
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
        GarantiPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createRefundRequestData(
                account, order, Enums.TransactionType.REFUND);
        Map<String, Object> rawData = sendXml(requestData);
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
        GarantiPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        Map<String, Object> rawData = sendXml(requestData);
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
        GarantiPosAccount account = getAccount();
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
        GarantiPosAccount account = getAccount();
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
        GarantiPosAccount account = getAccount();
        Map<String, Object> data = requestDataMapper.createCustomQueryRequestData(account, requestData);
        String url = apiUrl != null ? apiUrl : getEndpointUrl(Enums.PaymentModel.NON_SECURE);
        response = sendXml(data, url);
        success = true;
    }

    /**
     * {@inheritDoc}
     */
    private GarantiPosAccount getAccount() {
        if (!(config.getAccount() instanceof GarantiPosAccount)) {
            throw new IllegalStateException("GarantiPosGateway requires a GarantiPosAccount.");
        }
        return (GarantiPosAccount) config.getAccount();
    }

    /**
     * Sends an XML request to the GarantiPos endpoint and parses the XML response into a nested map.
     *
     * @param requestData the request data to be sent as XML
     * @return a nested map representing the parsed XML response
     * @throws GatewayException if the request fails or the response cannot be parsed
     */
    private Map<String, Object> sendXml(Map<String, Object> requestData) {
        return sendXml(requestData, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
    }

    /**
     * Sends an XML request to the specified URL and parses the XML response into a nested map.
     *
     * @param requestData the request data to be sent as XML
     * @param url         the endpoint URL to send the request to
     * @return a nested map representing the parsed XML response
     * @throws GatewayException if the request fails or the response cannot be parsed
     * @see #sendXml(Map, String)
     */
    private Map<String, Object> sendXml(Map<String, Object> requestData, String url) {
        try {
            String xml = XmlUtil.mapToXml(XML_ROOT, requestData);
            logger.debug("GarantiPos request: {}", xml);
            String rawResponse = HttpClient.postXml(url, xml);
            logger.debug("GarantiPos response: {}", rawResponse);
            return XmlUtil.parseToNestedMap(rawResponse);
        } catch (Exception e) {
            throw new GatewayException("GarantiPos XML request failed: " + e.getMessage(), e);
        }
    }
}
