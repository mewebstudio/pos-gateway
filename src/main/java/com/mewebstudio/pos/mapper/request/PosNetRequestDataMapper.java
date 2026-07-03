package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.PosNetAccount;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * PosNetRequestDataMapper.
 *
 * <p>Builds Yapı Kredi PosNet XML API request structures.</p>
 *
 * <p>Amount is sent as integer (kuruş): 100.00 TRY → 10000.</p>
 * <p>Installment is zero-left-padded to 2 digits; single payment is {@code "00"}.</p>
 * <p>Currency codes are alphabetical (TL, US, EU, GB, JP, RU).</p>
 * <p>Order IDs are zero-right-padded to 20 characters.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class PosNetRequestDataMapper extends AbstractRequestDataMapper {
    private static final int ORDER_ID_LENGTH = 20;

    private static final Map<Enums.Currency, String> CURRENCY_CODES = Map.of(
            Enums.Currency.TRY, "TL",
            Enums.Currency.USD, "US",
            Enums.Currency.EUR, "EU",
            Enums.Currency.GBP, "GB",
            Enums.Currency.JPY, "JP",
            Enums.Currency.RUB, "RU"
    );

    /**
     * Constructs the mapper with transaction type mappings.
     *
     * @param crypt hash implementation
     */
    public PosNetRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "Sale");
        txTypeMappings.put(Enums.TransactionType.PAY_PRE_AUTH, "Auth");
        txTypeMappings.put(Enums.TransactionType.PAY_POST_AUTH, "Capt");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "reverse");
        txTypeMappings.put(Enums.TransactionType.REFUND, "return");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "return");
        txTypeMappings.put(Enums.TransactionType.STATUS, "agreement");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThreeDFormData create3DFormData(
            IAccount account,
            Order order,
            Enums.PaymentModel model,
            Enums.TransactionType txType,
            String gatewayUrl,
            Card card
    ) {
        PosNetAccount posNet = cast(account);

        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("mid", posNet.getMerchantId());
        inputs.put("tid", posNet.getTerminalId());
        inputs.put("tranType", mapTxType(txType));
        inputs.put("amount", formatAmount(order.getAmount()));
        inputs.put("currency", mapCurrency(order.getCurrency()));
        inputs.put("orderid", padOrderId(order.getId()));
        inputs.put("installmentCount", mapInstallment(order.getInstallment()));
        inputs.put("successUrl", order.getSuccessUrl());
        inputs.put("failUrl", order.getFailUrl());

        if (card != null) {
            inputs.put("cardno", card.getNumber());
            inputs.put("expireDate", card.getExpiryDateCompact());
            inputs.put("cvv", card.getCvv());
            inputs.put("cardHolderName", card.getHolderName() != null ? card.getHolderName() : "");
        }

        inputs.put("mac", crypt.create3DHash(account, inputs));

        return new ThreeDFormData(gatewayUrl, inputs);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> create3DPaymentRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType txType,
            Map<String, String> callbackData
    ) {
        PosNetAccount posNet = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(posNet));

        Map<String, Object> oosTranData = new LinkedHashMap<>();
        oosTranData.put("bankData", callbackData.getOrDefault("BankPacket", ""));
        oosTranData.put("merchantData", callbackData.getOrDefault("MerchantPacket", ""));
        oosTranData.put("sign", callbackData.getOrDefault("Sign", ""));
        oosTranData.put("wpAmount", formatAmount(order.getAmount()));
        oosTranData.put("mac", crypt.create3DHash(account, Map.of(
                "BankPacket", callbackData.getOrDefault("BankPacket", ""),
                "MerchantPacket", callbackData.getOrDefault("MerchantPacket", ""),
                "Sign", callbackData.getOrDefault("Sign", "")
        )));
        data.put("oosTranData", oosTranData);
        data.put("tranType", mapTxType(txType));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePaymentRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType txType,
            Card card
    ) {
        PosNetAccount posNet = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(posNet));

        Map<String, Object> saleData = new LinkedHashMap<>();
        saleData.put("orderID", padOrderId(order.getId()));
        saleData.put("installment", mapInstallment(order.getInstallment()));
        saleData.put("amount", formatAmount(order.getAmount()));
        saleData.put("currencyCode", mapCurrency(order.getCurrency()));
        saleData.put("ccno", card.getNumber());
        saleData.put("expDate", card.getExpiryDateCompact());
        saleData.put("cvc", card.getCvv());
        data.put(mapTxType(txType), saleData);
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        PosNetAccount posNet = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(posNet));

        Map<String, Object> captData = new LinkedHashMap<>();
        captData.put("hostlogkey", order.getGroupId() != null ? order.getGroupId() : "");
        captData.put("amount", formatAmount(order.getAmount()));
        captData.put("currencyCode", mapCurrency(order.getCurrency()));
        captData.put("installment", mapInstallment(order.getInstallment()));
        data.put(mapTxType(Enums.TransactionType.PAY_POST_AUTH), captData);
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        PosNetAccount posNet = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(posNet));

        Map<String, Object> agreementData = new LinkedHashMap<>();
        agreementData.put("orderID", padOrderId(order.getId()));
        data.put(mapTxType(Enums.TransactionType.STATUS), agreementData);
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        PosNetAccount posNet = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(posNet));

        Map<String, Object> reverseData = new LinkedHashMap<>();
        reverseData.put("transaction", order.getGroupId() != null ? "sale" : "preauth");
        reverseData.put("orderID", padOrderId(order.getId()));
        data.put(mapTxType(Enums.TransactionType.CANCEL), reverseData);
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createRefundRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType refundTxType
    ) {
        PosNetAccount posNet = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(posNet));

        Map<String, Object> returnData = new LinkedHashMap<>();
        returnData.put("orderID", padOrderId(order.getId()));
        returnData.put("amount", formatAmount(order.getAmount()));
        returnData.put("currencyCode", mapCurrency(order.getCurrency()));
        data.put(mapTxType(refundTxType), returnData);
        return data;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNet does not support history queries
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        throw new UnsupportedOperationException("createHistoryRequestData is not supported for PosNet.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNet does not support order history queries
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createOrderHistoryRequestData is not supported for PosNet.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.putAll(requestData);
        return data;
    }

    /**
     * Overrides base to return amount formatted as integer cents (e.g. 100.00 → "10000").
     *
     * @param amount payment amount
     * @return amount as integer cents string
     */
    @Override
    protected String formatAmount(BigDecimal amount) {
        return String.valueOf(amount.multiply(BigDecimal.valueOf(100)).toBigInteger());
    }

    /**
     * Overrides base: installment is zero-left-padded to 2 digits; single payment is {@code "00"}.
     *
     * @param installment installment count
     * @return 2-digit installment string
     */
    @Override
    protected String mapInstallment(int installment) {
        return installment > 1 ? String.format("%02d", installment) : "00";
    }

    /**
     * Right-pads the order ID with zeros to {@value #ORDER_ID_LENGTH} characters.
     *
     * @param orderId order identifier
     * @return padded order ID
     */
    private String padOrderId(String orderId) {
        if (orderId == null) {
            return "0".repeat(ORDER_ID_LENGTH);
        }
        if (orderId.length() >= ORDER_ID_LENGTH) {
            return orderId.substring(0, ORDER_ID_LENGTH);
        }
        return String.format("%-" + ORDER_ID_LENGTH + "s", orderId).replace(' ', '0');
    }

    /**
     * Returns the alphabetical currency code used by PosNet API.
     *
     * @param currency normalized currency
     * @return alphabetical code (e.g., {@code "TL"} for TRY)
     */
    private String mapCurrency(Enums.Currency currency) {
        return CURRENCY_CODES.getOrDefault(currency, currency.getCode());
    }

    /**
     * Builds the account credential fields shared by all API requests.
     *
     * @param account PosNet account
     * @return map with {@code mid} and {@code tid}
     */
    private Map<String, Object> accountData(PosNetAccount account) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("mid", account.getMerchantId());
        data.put("tid", account.getTerminalId());
        return data;
    }

    /**
     * Casts {@link IAccount} to {@link PosNetAccount}.
     *
     * @param account account to cast
     * @return PosNetAccount
     * @throws IllegalArgumentException if account is not a PosNetAccount
     */
    private PosNetAccount cast(IAccount account) {
        if (!(account instanceof PosNetAccount)) {
            throw new IllegalArgumentException("PosNetRequestDataMapper requires a PosNetAccount.");
        }
        return (PosNetAccount) account;
    }
}
