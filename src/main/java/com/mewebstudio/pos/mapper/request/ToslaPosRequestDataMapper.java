package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.ToslaPosAccount;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ToslaPosRequestDataMapper.
 *
 * <p>Builds Tosla (Tosla Ödeme) JSON API request structures.</p>
 *
 * <p>Amount is sent as integer (kuruş): 100.00 TRY → 10000.</p>
 * <p>Installment maps to {@code "0"} for single payments.</p>
 * <p>Every request includes a {@code TimeSpan} (YmdHis) and a hash computed via
 * {@link ICrypt#createHash}.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class ToslaPosRequestDataMapper extends AbstractRequestDataMapper {
    private static final DateTimeFormatter TIME_SPAN_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    /**
     * Constructs the mapper with transaction type and secure type mappings.
     *
     * @param crypt hash implementation
     */
    public ToslaPosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "1");
        txTypeMappings.put(Enums.TransactionType.PAY_PRE_AUTH, "2");
        txTypeMappings.put(Enums.TransactionType.PAY_POST_AUTH, "3");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "4");
        txTypeMappings.put(Enums.TransactionType.REFUND, "5");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "5");

        secureTypeMappings.put(Enums.PaymentModel.THREE_D_SECURE, "3D");
        secureTypeMappings.put(Enums.PaymentModel.THREE_D_PAY, "3D_PAY");
        secureTypeMappings.put(Enums.PaymentModel.NON_SECURE, "NS");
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
        ToslaPosAccount tosla = cast(account);
        String timeSpan = timeSpan();

        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("CallbackUrl", order.getSuccessUrl());
        inputs.put("ClientId", tosla.getClientId());
        inputs.put("ApiUser", tosla.getUsername());
        inputs.put("OrderId", order.getId());
        inputs.put("CartAmount", formatAmount(order.getAmount()));
        inputs.put("Installment", mapInstallment(order.getInstallment()));
        inputs.put("Currency", order.getCurrency().getNumericCode());
        inputs.put("Mode", model == Enums.PaymentModel.THREE_D_PAY ? "P" : "3D");
        inputs.put("TimeSpan", timeSpan);
        inputs.put("Lang", getLang(account).toUpperCase());

        if (card != null) {
            inputs.put("CardNumber", card.getNumber());
            inputs.put("CardMonth", card.getExpiryMonth());
            inputs.put("CardYear", card.getExpiryYear());
            inputs.put("CardCvv", card.getCvv());
        }

        inputs.put("Hash", crypt.create3DHash(account, inputs));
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
        ToslaPosAccount tosla = cast(account);
        String timeSpan = timeSpan();
        Map<String, Object> data = new LinkedHashMap<>(accountData(tosla));
        data.put("OrderId", order.getId());
        data.put("Amount", formatAmount(order.getAmount()));
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("Installment", mapInstallment(order.getInstallment()));
        data.put("PaymentType", mapTxType(txType));
        data.put("TimeSpan", timeSpan);
        data.put("BankMd", callbackData.getOrDefault("BankMd", ""));
        data.put("Hash", crypt.createHash(account, data));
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
        ToslaPosAccount tosla = cast(account);
        String timeSpan = timeSpan();
        Map<String, Object> data = new LinkedHashMap<>(accountData(tosla));
        data.put("OrderId", order.getId());
        data.put("Amount", formatAmount(order.getAmount()));
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("Installment", mapInstallment(order.getInstallment()));
        data.put("PaymentType", mapTxType(txType));
        data.put("TimeSpan", timeSpan);
        data.put("CardNumber", card.getNumber());
        data.put("CardExpireMonth", card.getExpiryMonth());
        data.put("CardExpireYear", card.getExpiryYear());
        data.put("Cvv", card.getCvv());
        data.put("Hash", crypt.createHash(account, data));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        ToslaPosAccount tosla = cast(account);
        String timeSpan = timeSpan();
        Map<String, Object> data = new LinkedHashMap<>(accountData(tosla));
        data.put("OrderId", order.getId());
        data.put("Amount", formatAmount(order.getAmount()));
        data.put("TimeSpan", timeSpan);
        data.put("PaymentType", mapTxType(Enums.TransactionType.PAY_POST_AUTH));
        data.put("Hash", crypt.createHash(account, data));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        ToslaPosAccount tosla = cast(account);
        String timeSpan = timeSpan();
        Map<String, Object> data = new LinkedHashMap<>(accountData(tosla));
        data.put("OrderId", order.getId());
        data.put("TimeSpan", timeSpan);
        data.put("Hash", crypt.createHash(account, data));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        ToslaPosAccount tosla = cast(account);
        String timeSpan = timeSpan();
        Map<String, Object> data = new LinkedHashMap<>(accountData(tosla));
        data.put("OrderId", order.getId());
        data.put("TimeSpan", timeSpan);
        data.put("PaymentType", mapTxType(Enums.TransactionType.CANCEL));
        data.put("Hash", crypt.createHash(account, data));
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
        ToslaPosAccount tosla = cast(account);
        String timeSpan = timeSpan();
        Map<String, Object> data = new LinkedHashMap<>(accountData(tosla));
        data.put("OrderId", order.getId());
        data.put("Amount", formatAmount(order.getAmount()));
        data.put("TimeSpan", timeSpan);
        data.put("PaymentType", mapTxType(refundTxType));
        data.put("Hash", crypt.createHash(account, data));
        return data;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException ToslaPos does not support history queries
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        throw new UnsupportedOperationException("createHistoryRequestData is not supported for ToslaPos.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Expects {@code order} to provide an order identifier for the lookup.</p>
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        ToslaPosAccount tosla = cast(account);
        String timeSpan = timeSpan();
        Map<String, Object> data = new LinkedHashMap<>(accountData(tosla));
        data.put("OrderId", order.getId());
        data.put("TimeSpan", timeSpan);
        data.put("Hash", crypt.createHash(account, data));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        ToslaPosAccount tosla = cast(account);
        String timeSpan = timeSpan();
        Map<String, Object> data = new LinkedHashMap<>(accountData(tosla));
        data.put("TimeSpan", timeSpan);
        data.putAll(requestData);
        if (!data.containsKey("Hash")) {
            data.put("Hash", crypt.createHash(account, data));
        }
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
     * Returns the current date-time in Istanbul timezone formatted as {@code yyyyMMddHHmmss}.
     *
     * @return time span string
     */
    private String timeSpan() {
        return LocalDateTime.now(ISTANBUL).format(TIME_SPAN_FORMATTER);
    }

    /**
     * Builds the account credential fields shared by all API requests.
     *
     * @param account ToslaPos account
     * @return map with {@code ClientId} and {@code ApiUser}
     */
    private Map<String, Object> accountData(ToslaPosAccount account) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ClientId", account.getClientId());
        data.put("ApiUser", account.getUsername());
        return data;
    }

    /**
     * Casts {@link IAccount} to {@link ToslaPosAccount}.
     *
     * @param account account to cast
     * @return ToslaPosAccount
     * @throws IllegalArgumentException if account is not a ToslaPosAccount
     */
    private ToslaPosAccount cast(IAccount account) {
        if (!(account instanceof ToslaPosAccount)) {
            throw new IllegalArgumentException("ToslaPosRequestDataMapper requires a ToslaPosAccount.");
        }
        return (ToslaPosAccount) account;
    }
}
