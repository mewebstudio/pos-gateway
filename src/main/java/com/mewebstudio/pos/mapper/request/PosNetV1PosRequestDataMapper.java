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
 * PosNetV1PosRequestDataMapper.
 *
 * <p>Builds Yapı Kredi PosNet V1 JSON API request structures.</p>
 *
 * <p>Amount is sent as integer (kuruş): 100.00 TRY → 10000.</p>
 * <p>Installment maps to {@code "0"} for single payments.</p>
 * <p>Currency codes are alphabetical (TL, US, EU, GB, JP, RU).</p>
 * <p>Order IDs are zero-right-padded to 20 characters; 3D orders have a "TDS_" prefix.</p>
 * <p>Each request includes a MAC hash computed via {@link ICrypt#createHash}.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class PosNetV1PosRequestDataMapper extends AbstractRequestDataMapper {
    private static final String API_VERSION = "V100";

    private static final int ORDER_ID_LENGTH = 20;

    private static final String TDS_PREFIX = "TDS_";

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
    public PosNetV1PosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "Sale");
        txTypeMappings.put(Enums.TransactionType.PAY_PRE_AUTH, "Auth");
        txTypeMappings.put(Enums.TransactionType.PAY_POST_AUTH, "Capt");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "SalRev");
        txTypeMappings.put(Enums.TransactionType.REFUND, "Return");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "Return");
        txTypeMappings.put(Enums.TransactionType.STATUS, "Agreement");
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
        String tdsOrderId = TDS_PREFIX + padOrderId(order.getId());

        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("MerchantNo", posNet.getMerchantId());
        inputs.put("TerminalNo", posNet.getTerminalId());
        inputs.put("PosnetID", posNet.getPosNetId() != null ? posNet.getPosNetId() : "");
        inputs.put("TransactionType", mapTxType(txType));
        inputs.put("OrderId", tdsOrderId);
        inputs.put("Amount", formatAmount(order.getAmount()));
        inputs.put("CurrencyCode", mapCurrency(order.getCurrency()));
        inputs.put("MerchantReturnURL", order.getSuccessUrl());
        inputs.put("InstallmentCount", mapInstallment(order.getInstallment()));
        inputs.put("Language", getLang(account).toUpperCase());

        if (card != null) {
            inputs.put("CardNo", card.getNumber());
            inputs.put("ExpiredDate", card.getExpiryDateCompact());
            inputs.put("CVV", card.getCvv());
        }

        inputs.put("MacParams", "MerchantNo:TerminalNo:PosnetID:TransactionType:OrderId:Amount:CurrencyCode:MerchantReturnURL:InstallmentCount");
        inputs.put("Mac", crypt.create3DHash(account, inputs));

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
        data.put("ApiType", "JSON");
        data.put("ApiVersion", API_VERSION);

        Map<String, Object> txn = new LinkedHashMap<>();
        txn.put("bankData", callbackData.getOrDefault("BankData", ""));
        txn.put("merchantData", callbackData.getOrDefault("MerchantData", ""));
        txn.put("mac", callbackData.getOrDefault("Mac", ""));
        txn.put("wpAmount", callbackData.getOrDefault("wpAmount", formatAmount(order.getAmount())));
        data.put("oosResolveMerchantData", txn);

        Map<String, Object> hashParams = new LinkedHashMap<>();
        hashParams.put("wpAmount", txn.get("wpAmount"));
        hashParams.put("merchantData", txn.get("merchantData"));
        data.put("mac", crypt.createHash(account, hashParams));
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
        data.put("ApiType", "JSON");
        data.put("ApiVersion", API_VERSION);
        data.put("TransactionType", mapTxType(txType));
        data.put("OrderId", padOrderId(order.getId()));
        data.put("Amount", formatAmount(order.getAmount()));
        data.put("CurrencyCode", mapCurrency(order.getCurrency()));
        data.put("InstallmentCount", mapInstallment(order.getInstallment()));
        data.put("CCNo", card.getNumber());
        data.put("ExpDate", card.getExpiryDateCompact());
        data.put("CVC", card.getCvv());
        data.put("CardHolderName", card.getHolderName() != null ? card.getHolderName() : "");

        Map<String, Object> hashParams = new LinkedHashMap<>();
        hashParams.put("MerchantNo", posNet.getMerchantId());
        hashParams.put("TerminalNo", posNet.getTerminalId());
        hashParams.put("CCNo", card.getNumber());
        hashParams.put("ExpDate", card.getExpiryDateCompact());
        hashParams.put("CVC", card.getCvv());
        hashParams.put("Amount", formatAmount(order.getAmount()));
        hashParams.put("CurrencyCode", mapCurrency(order.getCurrency()));
        hashParams.put("OrderId", padOrderId(order.getId()));
        hashParams.put("InstallmentCount", mapInstallment(order.getInstallment()));
        data.put("Mac", crypt.createHash(account, hashParams));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        PosNetAccount posNet = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(posNet));
        data.put("ApiType", "JSON");
        data.put("ApiVersion", API_VERSION);
        data.put("TransactionType", mapTxType(Enums.TransactionType.PAY_POST_AUTH));
        data.put("HostLogKey", order.getGroupId() != null ? order.getGroupId() : "");
        data.put("Amount", formatAmount(order.getAmount()));
        data.put("CurrencyCode", mapCurrency(order.getCurrency()));
        data.put("InstallmentCount", mapInstallment(order.getInstallment()));

        Map<String, Object> hashParams = new LinkedHashMap<>();
        hashParams.put("MerchantNo", posNet.getMerchantId());
        hashParams.put("TerminalNo", posNet.getTerminalId());
        hashParams.put("HostLogKey", order.getGroupId() != null ? order.getGroupId() : "");
        hashParams.put("Amount", formatAmount(order.getAmount()));
        hashParams.put("CurrencyCode", mapCurrency(order.getCurrency()));
        hashParams.put("InstallmentCount", mapInstallment(order.getInstallment()));
        data.put("Mac", crypt.createHash(account, hashParams));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        PosNetAccount posNet = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(posNet));
        data.put("ApiType", "JSON");
        data.put("ApiVersion", API_VERSION);
        data.put("TransactionType", mapTxType(Enums.TransactionType.STATUS));
        data.put("OrderId", padOrderId(order.getId()));

        Map<String, Object> hashParams = new LinkedHashMap<>();
        hashParams.put("MerchantNo", posNet.getMerchantId());
        hashParams.put("TerminalNo", posNet.getTerminalId());
        hashParams.put("OrderId", padOrderId(order.getId()));
        data.put("Mac", crypt.createHash(account, hashParams));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        PosNetAccount posNet = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(posNet));
        data.put("ApiType", "JSON");
        data.put("ApiVersion", API_VERSION);
        data.put("TransactionType", mapTxType(Enums.TransactionType.CANCEL));
        data.put("ReferenceCode", order.getGroupId() != null ? order.getGroupId() : "");
        data.put("OrderId", padOrderId(order.getId()));

        Map<String, Object> hashParams = new LinkedHashMap<>();
        hashParams.put("MerchantNo", posNet.getMerchantId());
        hashParams.put("TerminalNo", posNet.getTerminalId());
        hashParams.put("ReferenceCode", order.getGroupId() != null ? order.getGroupId() : "");
        hashParams.put("OrderId", padOrderId(order.getId()));
        data.put("Mac", crypt.createHash(account, hashParams));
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
        data.put("ApiType", "JSON");
        data.put("ApiVersion", API_VERSION);
        data.put("TransactionType", mapTxType(refundTxType));
        data.put("ReferenceCode", order.getGroupId() != null ? order.getGroupId() : "");
        data.put("OrderId", padOrderId(order.getId()));
        data.put("Amount", formatAmount(order.getAmount()));
        data.put("CurrencyCode", mapCurrency(order.getCurrency()));

        Map<String, Object> hashParams = new LinkedHashMap<>();
        hashParams.put("MerchantNo", posNet.getMerchantId());
        hashParams.put("TerminalNo", posNet.getTerminalId());
        hashParams.put("ReferenceCode", order.getGroupId() != null ? order.getGroupId() : "");
        hashParams.put("OrderId", padOrderId(order.getId()));
        hashParams.put("Amount", formatAmount(order.getAmount()));
        hashParams.put("CurrencyCode", mapCurrency(order.getCurrency()));
        data.put("Mac", crypt.createHash(account, hashParams));
        return data;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNetV1Pos does not support history queries
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        throw new UnsupportedOperationException("createHistoryRequestData is not supported for PosNetV1Pos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNetV1Pos does not support order history queries
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createOrderHistoryRequestData is not supported for PosNetV1Pos.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.put("ApiType", "JSON");
        data.put("ApiVersion", API_VERSION);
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
     * Overrides base: single payment maps to {@code "0"}.
     *
     * @param installment installment count
     * @return installment string
     */
    @Override
    protected String mapInstallment(int installment) {
        return installment > 1 ? String.valueOf(installment) : "0";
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
     * Returns the alphabetical currency code used by PosNet V1 API.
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
     * @return map with {@code MerchantNo} and {@code TerminalNo}
     */
    private Map<String, Object> accountData(PosNetAccount account) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("MerchantNo", account.getMerchantId());
        data.put("TerminalNo", account.getTerminalId());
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
            throw new IllegalArgumentException("PosNetV1PosRequestDataMapper requires a PosNetAccount.");
        }
        return (PosNetAccount) account;
    }
}
