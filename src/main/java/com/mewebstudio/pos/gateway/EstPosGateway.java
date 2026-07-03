package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.EstPosCrypt;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.UnsupportedTransactionTypeException;
import com.mewebstudio.pos.mapper.request.EstPosRequestDataMapper;
import com.mewebstudio.pos.mapper.request.IRequestDataMapper;
import com.mewebstudio.pos.mapper.response.EstPosResponseDataMapper;
import com.mewebstudio.pos.mapper.response.IResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.EstPosAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;

import java.util.List;
import java.util.Map;

/**
 * EstPosGateway.
 *
 * <p>Payment gateway implementation for Payten (Asseco) EST POS system.</p>
 * <p>Used by: Akbank (legacy), TEB, Finansbank (legacy), Halkbank, and others.</p>
 *
 * <p>Supported payment models: NON_SECURE, 3D_SECURE, 3D_PAY, 3D_HOST, 3D_PAY_HOSTING.</p>
 * <p>Uses XML-based API with SHA-1 hashing.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see EstPosAccount
 * @see EstPosCrypt
 * @see EstPosRequestDataMapper
 * @see EstPosResponseDataMapper
 */
@Gateway(name = "EstPos", accountClass = EstPosAccount.class)
public class EstPosGateway extends AbstractBaseGateway {
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.NON_SECURE,
            Enums.PaymentModel.THREE_D_SECURE,
            Enums.PaymentModel.THREE_D_PAY,
            Enums.PaymentModel.THREE_D_HOST,
            Enums.PaymentModel.THREE_D_PAY_HOSTING
    );

    /**
     * Constructs the gateway, wiring the request and response data mappers.
     *
     * @param config gateway configuration (must use {@link EstPosAccount})
     */
    public EstPosGateway(GatewayConfig config) {
        super(config);
        this.requestDataMapper = new EstPosRequestDataMapper(new EstPosCrypt());
        this.responseDataMapper = new EstPosResponseDataMapper();
    }

    /**
     * Constructs the gateway with the given mapper instances.
     *
     * <p>Used by subclasses that supply their own mappers and crypt.</p>
     *
     * @param config             gateway configuration
     * @param requestDataMapper  request data mapper
     * @param responseDataMapper response data mapper
     */
    protected EstPosGateway(GatewayConfig config, IRequestDataMapper requestDataMapper,
                            IResponseDataMapper responseDataMapper) {
        super(config);
        this.requestDataMapper = requestDataMapper;
        this.responseDataMapper = responseDataMapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Enums.PaymentModel> getSupportedModels() {
        return SUPPORTED_MODELS;
    }

    /**
     * Returns the crypt instance used for 3D hash verification at runtime.
     *
     * @return ICrypt instance
     */
    protected ICrypt getCryptInstance() {
        return new EstPosCrypt();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        if (txType != Enums.TransactionType.PAY_AUTH && txType != Enums.TransactionType.PAY_PRE_AUTH) {
            throw new UnsupportedTransactionTypeException(
                    "EstPos regular payment supports PAY_AUTH or PAY_PRE_AUTH only."
            );
        }
        EstPosAccount account = getAccount();
        Map<String, Object> requestData =
                requestDataMapper.createNonSecurePaymentRequestData(account, order, txType, card);
        String xml = XmlUtil.mapToXml("CC5Request", requestData);
        logger.info("EstPos non-secure payment request to: {}", getEndpointUrl(Enums.PaymentModel.NON_SECURE));
        String rawResponse = HttpClient.postXml(getEndpointUrl(Enums.PaymentModel.NON_SECURE), xml);
        processResponse(rawResponse, txType, order);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        EstPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createNonSecurePostAuthPaymentRequestData(account, order);
        String xml = XmlUtil.mapToXml("CC5Request", requestData);
        logger.info("EstPos post-auth request to: {}", getEndpointUrl(Enums.PaymentModel.NON_SECURE));
        String rawResponse = HttpClient.postXml(getEndpointUrl(Enums.PaymentModel.NON_SECURE), xml);
        processResponse(rawResponse, Enums.TransactionType.PAY_POST_AUTH, order);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model, Enums.TransactionType txType, Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        EstPosAccount account = getAccount();
        logger.info("EstPos 3D form data prepared for model: {}", model);
        return requestDataMapper.create3DFormData(account, order, model, txType, getEndpointUrl(model), card);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void make3DPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType, Card card) {
        EstPosAccount account = getAccount();
        ICrypt crypt = getCryptInstance();

        if (!is3DAuthSuccess(callbackData)) {
            response = buildErrorResponse("3D authentication failed. mdStatus=" + callbackData.get("mdStatus"));
            success = false;
            return;
        }
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }

        Map<String, Object> requestData =
                requestDataMapper.create3DPaymentRequestData(account, order, txType, callbackData);
        String xml = XmlUtil.mapToXml("CC5Request", requestData);
        logger.info("EstPos 3D provision request to: {}", getEndpointUrl(Enums.PaymentModel.NON_SECURE));
        String rawResponse = HttpClient.postXml(getEndpointUrl(Enums.PaymentModel.NON_SECURE), xml);
        Map<String, Object> rawData = XmlUtil.parseToNestedMap(rawResponse);
        response = responseDataMapper.map3DPaymentData(callbackData, rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void make3DPayPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType) {
        EstPosAccount account = getAccount();
        ICrypt crypt = getCryptInstance();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DPayResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void make3DHostPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType) {
        EstPosAccount account = getAccount();
        ICrypt crypt = getCryptInstance();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DHostResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void cancel(Order order) {
        EstPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createCancelRequestData(account, order);
        String xml = XmlUtil.mapToXml("CC5Request", requestData);
        logger.info("EstPos cancel request for order: {}", order.getId());
        String rawResponse = HttpClient.postXml(getEndpointUrl(Enums.PaymentModel.NON_SECURE), xml);
        Map<String, Object> rawData = XmlUtil.parseToNestedMap(rawResponse);
        response = responseDataMapper.mapCancelResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void refund(Order order) {
        EstPosAccount account = getAccount();
        Map<String, Object> requestData =
                requestDataMapper.createRefundRequestData(account, order, Enums.TransactionType.REFUND);
        String xml = XmlUtil.mapToXml("CC5Request", requestData);
        logger.info("EstPos refund request for order: {}", order.getId());
        String rawResponse = HttpClient.postXml(getEndpointUrl(Enums.PaymentModel.NON_SECURE), xml);
        Map<String, Object> rawData = XmlUtil.parseToNestedMap(rawResponse);
        response = responseDataMapper.mapRefundResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void status(Order order) {
        EstPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createStatusRequestData(account, order);
        String xml = XmlUtil.mapToXml("CC5Request", requestData);
        logger.info("EstPos status query for order: {}", order.getId());
        String rawResponse = HttpClient.postXml(getEndpointUrl(Enums.PaymentModel.NON_SECURE), xml);
        Map<String, Object> rawData = XmlUtil.parseToNestedMap(rawResponse);
        response = responseDataMapper.mapStatusResponse(rawData);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void orderHistory(Order order) {
        EstPosAccount account = getAccount();
        Map<String, Object> requestData = requestDataMapper.createOrderHistoryRequestData(account, order);
        String xml = XmlUtil.mapToXml("CC5Request", requestData);
        logger.info("EstPos order history query for order: {}", order.getId());
        String rawResponse = HttpClient.postXml(getEndpointUrl(Enums.PaymentModel.NON_SECURE), xml);
        Map<String, Object> rawData = XmlUtil.parseToNestedMap(rawResponse);
        response = responseDataMapper.mapOrderHistoryResponse(rawData);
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
        EstPosAccount account = getAccount();
        Map<String, Object> data = requestDataMapper.createCustomQueryRequestData(account, requestData);
        String url = apiUrl != null ? apiUrl : getEndpointUrl(Enums.PaymentModel.NON_SECURE);
        String xml = XmlUtil.mapToXml("CC5Request", data);
        logger.debug("EstPos custom query request to: {}", url);
        String rawResponse = HttpClient.postXml(url, xml);
        response = XmlUtil.parseToNestedMap(rawResponse);
        success = true;
    }

    /**
     * Returns the account cast to {@link EstPosAccount}.
     *
     * @return EstPosAccount instance
     * @throws IllegalStateException if the account is not an EstPosAccount
     */
    private EstPosAccount getAccount() {
        if (!(config.getAccount() instanceof EstPosAccount)) {
            throw new IllegalStateException("EstPosGateway requires an EstPosAccount.");
        }
        return (EstPosAccount) config.getAccount();
    }

    /**
     * Parses an XML response, maps it via the response mapper, and sets {@link #response} and {@link #success}.
     *
     * @param rawXml raw XML response string from the bank
     * @param txType transaction type that was executed
     * @param order  order used in the request
     */
    private void processResponse(String rawXml, Enums.TransactionType txType, Order order) {
        Map<String, Object> rawData = XmlUtil.parseToNestedMap(rawXml);
        response = responseDataMapper.mapPaymentResponse(rawData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
        if (!success) {
            logger.warn("EstPos payment failed. error={}", response.get("error_message"));
        }
    }
}
