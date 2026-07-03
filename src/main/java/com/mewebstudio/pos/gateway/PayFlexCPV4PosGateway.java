package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.crypt.PayFlexCrypt;
import com.mewebstudio.pos.exception.HashMismatchException;
import com.mewebstudio.pos.exception.UnsupportedPaymentModelException;
import com.mewebstudio.pos.mapper.request.PayFlexCPV4PosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.PayFlexCPV4PosResponseDataMapper;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.PayFlexAccount;
import com.mewebstudio.pos.util.HttpClient;
import com.mewebstudio.pos.util.XmlUtil;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PayFlexCPV4PosGateway.
 *
 * <p>Payment gateway implementation for VakıfBank PayFlex Common Payment V4.
 * Delegates all request building to {@link PayFlexCPV4PosRequestDataMapper}
 * and all response normalization to {@link PayFlexCPV4PosResponseDataMapper}.</p>
 *
 * <p>Only {@code THREE_D_PAY} and {@code THREE_D_HOST} models are supported.
 * The bank hosts the entire payment page; no direct card charge is performed
 * from the merchant side.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 * @see PayFlexAccount
 * @see PayFlexCrypt
 * @see PayFlexCPV4PosRequestDataMapper
 * @see PayFlexCPV4PosResponseDataMapper
 */
@Gateway(name = "PayFlexCPV4Pos", accountClass = PayFlexAccount.class)
public final class PayFlexCPV4PosGateway extends AbstractBaseGateway {
    /**
     * Payment models supported by this gateway.
     */
    public static final List<Enums.PaymentModel> SUPPORTED_MODELS = List.of(
            Enums.PaymentModel.THREE_D_PAY,
            Enums.PaymentModel.THREE_D_HOST
    );

    /**
     * Crypt implementation used for hash verification.
     */
    private final ICrypt crypt = new PayFlexCrypt();

    /**
     * Constructs the gateway, wiring the request and response data mappers.
     *
     * @param config gateway configuration; the account must be a {@link PayFlexAccount}
     * @see PayFlexCPV4PosRequestDataMapper
     * @see PayFlexCPV4PosResponseDataMapper
     */
    public PayFlexCPV4PosGateway(GatewayConfig config) {
        super(config);
        this.requestDataMapper = new PayFlexCPV4PosRequestDataMapper(this.crypt);
        this.responseDataMapper = new PayFlexCPV4PosResponseDataMapper();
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
     * Not supported — PayFlex CP V4 only handles THREE_D_PAY and THREE_D_HOST.
     *
     * @param order  unused
     * @param card   unused
     * @param txType unused
     * @throws UnsupportedPaymentModelException always
     */
    @Override
    public void makeRegularPayment(Order order, Card card, Enums.TransactionType txType) {
        throw new UnsupportedPaymentModelException(
                "PayFlexCPV4Pos does not support NON_SECURE payments. Use THREE_D_PAY or THREE_D_HOST.");
    }

    /**
     * Not supported — PayFlex CP V4 only handles THREE_D_PAY and THREE_D_HOST.
     *
     * @param order unused
     * @throws UnsupportedPaymentModelException always
     */
    @Override
    public void makeRegularPostPayment(Order order) {
        throw new UnsupportedPaymentModelException(
                "PayFlexCPV4Pos does not support post-auth payments. Use THREE_D_PAY or THREE_D_HOST.");
    }

    /**
     * Builds 3D redirect form data for the PayFlex CP V4 hosted payment page.
     *
     * <p>Delegates entirely to
     * {@link PayFlexCPV4PosRequestDataMapper#create3DFormData}.
     * The bank hosts the payment page; no card data is submitted from the merchant.</p>
     *
     * @param order  order details; success and fail URLs must be set
     * @param model  payment model (THREE_D_PAY or THREE_D_HOST)
     * @param txType transaction type
     * @param card   card details (ignored for hosted flow, may be {@code null})
     * @return populated {@link ThreeDFormData} targeting the bank hosted payment page
     * @throws UnsupportedPaymentModelException if {@code model} is not supported
     * @see PayFlexCPV4PosRequestDataMapper#create3DFormData
     */
    @Override
    public ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model,
                                        Enums.TransactionType txType, Card card) {
        checkUrls(order);
        checkSupportedModel(model);
        PayFlexAccount account = getAccount();
        logger.info("PayFlexCPV4Pos 3D form data prepared for order: {}", order.getId());
        return requestDataMapper.create3DFormData(account, order, model, txType,
                getEndpointUrl(model), card);
    }

    /**
     * Not supported — PayFlex CP V4 does not use the THREE_D_SECURE model.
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
                "PayFlexCPV4Pos does not support THREE_D_SECURE. Use THREE_D_PAY or THREE_D_HOST.");
    }

    /**
     * Completes a THREE_D_PAY payment using the bank callback data.
     *
     * <p>Verifies the callback hash before delegating response normalization to
     * {@link PayFlexCPV4PosResponseDataMapper#map3DPayResponseData}.
     * The bank handles all payment processing on its hosted page.</p>
     *
     * @param callbackData POST parameters received from the bank callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if the callback hash verification fails
     * @see PayFlexCPV4PosResponseDataMapper#map3DPayResponseData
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
     * Completes a THREE_D_HOST payment using the bank callback data.
     *
     * <p>Verifies the callback hash before delegating response normalization to
     * {@link PayFlexCPV4PosResponseDataMapper#map3DHostResponseData}.
     * The bank handles all payment processing on its hosted page.</p>
     *
     * @param callbackData POST parameters received from the bank callback
     * @param order        order details
     * @param txType       transaction type
     * @throws HashMismatchException if the callback hash verification fails
     * @see PayFlexCPV4PosResponseDataMapper#map3DHostResponseData
     */
    @Override
    public void make3DHostPayment(Map<String, String> callbackData, Order order,
                                  Enums.TransactionType txType) {
        PayFlexAccount account = getAccount();
        if (!crypt.check3DHash(account, callbackData)) {
            throw new HashMismatchException();
        }
        response = responseDataMapper.map3DHostResponseData(callbackData, txType, order);
        success = TX_APPROVED.equals(response.get("status"));
    }

    /**
     * Not supported — PayFlex CP V4 does not expose a direct cancel API.
     *
     * @param order unused
     * @throws UnsupportedPaymentModelException always
     */
    @Override
    public void cancel(Order order) {
        throw new UnsupportedPaymentModelException(
                "PayFlexCPV4Pos does not support direct cancel operations.");
    }

    /**
     * Not supported — PayFlex CP V4 does not expose a direct refund API.
     *
     * @param order unused
     * @throws UnsupportedPaymentModelException always
     */
    @Override
    public void refund(Order order) {
        throw new UnsupportedPaymentModelException(
                "PayFlexCPV4Pos does not support direct refund operations.");
    }

    /**
     * Not supported — PayFlex CP V4 does not expose a direct status query API.
     *
     * @param order unused
     * @throws UnsupportedPaymentModelException always
     */
    @Override
    public void status(Order order) {
        throw new UnsupportedPaymentModelException(
                "PayFlexCPV4Pos does not support direct status queries.");
    }

    /**
     * Not supported — PayFlex CP V4 does not expose a direct order history API.
     *
     * @param order unused
     * @throws UnsupportedPaymentModelException always
     */
    @Override
    public void orderHistory(Order order) {
        throw new UnsupportedPaymentModelException(
                "PayFlexCPV4Pos does not support direct order history queries.");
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
            throw new IllegalStateException("PayFlexCPV4PosGateway requires a PayFlexAccount.");
        }
        return (PayFlexAccount) config.getAccount();
    }

    /**
     * Sends a form POST request to the given URL with the provided request data.
     *
     * @param requestData the request data to be sent in the form
     * @param url         the URL to which the form request should be sent
     * @return a map containing the parsed response data
     * @see HttpClient#postForm(String, Map)
     * @see XmlUtil#parseToNestedMap(String)
     */
    private Map<String, Object> sendForm(Map<String, Object> requestData, String url) {
        Map<String, String> form = new LinkedHashMap<>();
        requestData.forEach((k, v) -> form.put(k, v == null ? "" : v.toString()));
        logger.debug("PayFlexCPV4Pos form request: {}", form);
        String rawResponse = HttpClient.postForm(url, form);
        logger.debug("PayFlexCPV4Pos form response: {}", rawResponse);
        return XmlUtil.parseToNestedMap(rawResponse);
    }
}
