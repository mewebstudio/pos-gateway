package com.mewebstudio.pos.gateway;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.AkbankPosCrypt;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.exception.GatewayException;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.UnsupportedTransactionTypeException;
import com.mewebstudio.pos.mapper.request.AkbankPosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.AkbankPosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.AkbankPosAccount;
import com.mewebstudio.pos.util.HttpClient;

import java.util.List;
import java.util.Map;

/**
 * AkbankPosGateway.
 *
 * <p>Payment gateway implementation for Akbank Virtual POS JSON API.</p>
 *
 * <p>Supported payment models: NON_SECURE, THREE_D_SECURE, THREE_D_PAY, THREE_D_HOST.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see AkbankPosAccount
 * @see AkbankPosCrypt
 * @see AkbankPosRequestDataMapper
 * @see AkbankPosResponseDataMapper
 */
@Gateway(name = "AkbankPos", accountClass = AkbankPosAccount.class)
public final class AkbankPosGateway extends AbstractBaseGateway {
    /**
     * Supported payment models for this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE,
            Enums.PaymentModel.THREE_D_PAY,
            Enums.PaymentModel.THREE_D_HOST
    );

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final ICrypt crypt;

    /**
     * Constructs the gateway, wires crypt, request mapper, and response mapper.
     *
     * @param config gateway configuration (must use {@link AkbankPosAccount})
     */
    public AkbankPosGateway(GatewayConfig config) {
        super(config);
        this.crypt = new AkbankPosCrypt();
        this.requestDataMapper = new AkbankPosRequestDataMapper(this.crypt);
        this.responseDataMapper = new AkbankPosResponseDataMapper();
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
                    "AkbankPos regular payment supports PAY_AUTH or PAY_PRE_AUTH only.");
        }
        AkbankPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePaymentRequestData(
                account, order, txType, card);
        Map<String, Object> rawData = sendJson(requestData);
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
        AkbankPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(
                account, order);
        Map<String, Object> rawData = sendJson(requestData);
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
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model, Enums.TransactionType txType,
                                        Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        AkbankPosAccount account = getAccount();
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
        AkbankPosAccount account = getAccount();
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
        Map<String, Object> rawData = sendJson(requestData);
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
        AkbankPosAccount account = getAccount();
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
        AkbankPosAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DHostResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @param order order to cancel
     */
    @Override
    public void cancel(Order order) {
        AkbankPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createCancelRequestData(account, order);
        Map<String, Object> rawData = sendJson(requestData);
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
        AkbankPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createRefundRequestData(
                account, order, Enums.TransactionType.REFUND);
        Map<String, Object> rawData = sendJson(requestData);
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
        AkbankPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        Map<String, Object> rawData = sendJson(requestData);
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
        AkbankPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createOrderHistoryRequestData(account, order);
        Map<String, Object> rawData = sendJson(requestData);
        response = responseDataMapper.mapOrderHistoryResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     *
     * @param data query parameters ({@code start_date}, {@code end_date} or {@code batch_num})
     */
    @Override
    public void history(Map<String, Object> data) {
        AkbankPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createHistoryRequestData(account, data);
        Map<String, Object> rawData = sendJson(requestData);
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
        AkbankPosAccount account = getAccount();
        Map<String, Object> data = requestDataMapper.createCustomQueryRequestData(account, requestData);
        String url = apiUrl != null ? apiUrl : getEndpointUrl(Enums.PaymentModel.NON_SECURE);
        response = sendJson(data, url);
        success = true;
    }

    /**
     * {@inheritDoc}
     */
    private AkbankPosAccount getAccount() {
        if (!(config.getAccount() instanceof AkbankPosAccount)) {
            throw new IllegalStateException("AkbankPosGateway requires an AkbankPosAccount.");
        }
        return (AkbankPosAccount) config.getAccount();
    }

    /**
     * Sends a JSON request to the gateway endpoint and returns the parsed response as a map.
     *
     * @param body request body as a map
     * @return parsed response as a map
     * @throws GatewayException if the request fails or the response cannot be parsed
     */
    private Map<String, Object> sendJson(Map<String, Object> body) {
        return sendJson(body, getEndpointUrl(Enums.PaymentModel.NON_SECURE));
    }

    /**
     * Sends a JSON request to the specified URL and returns the parsed response as a map.
     *
     * @param body request body as a map
     * @param url  endpoint URL
     * @return parsed response as a map
     * @throws GatewayException if the request fails or the response cannot be parsed
     */
    private Map<String, Object> sendJson(Map<String, Object> body, String url) {
        try {
            String json = OBJECT_MAPPER.writeValueAsString(body);
            logger.debug("AkbankPos request: {}", json);
            String rawResponse = HttpClient.postJson(url, json);
            logger.debug("AkbankPos response: {}", rawResponse);
            return OBJECT_MAPPER.readValue(rawResponse, new TypeReference<>() {
            });
        } catch (Exception e) {
            throw new GatewayException("AkbankPos JSON request failed: " + e.getMessage(), e);
        }
    }
}
