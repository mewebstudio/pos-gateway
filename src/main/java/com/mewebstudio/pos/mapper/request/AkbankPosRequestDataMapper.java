package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.AkbankPosAccount;
import com.mewebstudio.pos.model.account.IAccount;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AkbankPosRequestDataMapper.
 *
 * <p>Builds Akbank Virtual POS JSON API request structures.</p>
 *
 * <p>TX codes are model-dependent for {@code PAY_AUTH} and {@code PAY_PRE_AUTH}:
 * NON_SECURE uses {@code "1000"}/{@code "1004"}, 3D models use {@code "3000"}/{@code "3004"}.</p>
 *
 * <p>Amounts are formatted as {@code "%.2f"} decimal strings.
 * Currency codes are integer ISO 4217 numeric codes (e.g., 949 for TRY).</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class AkbankPosRequestDataMapper extends AbstractRequestDataMapper {
    private static final String API_VERSION = "1.00";

    private static final DateTimeFormatter DT_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    /**
     * Constructs the mapper with secure type and currency mappings.
     * TX type mappings are not used directly (model-dependent — see {@link #txnCode}).
     *
     * @param crypt hash implementation
     */
    public AkbankPosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        secureTypeMappings.put(Enums.PaymentModel.THREE_D_SECURE, "3D");
        secureTypeMappings.put(Enums.PaymentModel.THREE_D_PAY, "3D_PAY");
        secureTypeMappings.put(Enums.PaymentModel.THREE_D_HOST, "3D_PAY_HOSTING");
        secureTypeMappings.put(Enums.PaymentModel.NON_SECURE, "PAY_HOSTING");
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
        AkbankPosAccount akbank = cast(account);
        String requestDateTime = requestDateTime();

        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("paymentModel", secureTypeMappings.getOrDefault(model, "3D"));
        inputs.put("txnCode", txnCode(txType, model));
        inputs.put("merchantSafeId", akbank.getMerchantSafeId());
        inputs.put("terminalSafeId", akbank.getTerminalSafeId());
        inputs.put("orderId", order.getId());
        inputs.put("lang", getLang(account).toUpperCase());
        inputs.put("amount", formatAmount(order.getAmount()));
        inputs.put("currencyCode", order.getCurrency().getNumericCode());
        inputs.put("installCount", String.valueOf(mapInstallmentInt(order.getInstallment())));
        inputs.put("okUrl", order.getSuccessUrl());
        inputs.put("failUrl", order.getFailUrl());
        inputs.put("randomNumber", crypt.generateRandomString(32));
        inputs.put("requestDateTime", requestDateTime);

        if (akbank.getSubMerchantId() != null) {
            inputs.put("subMerchantId", akbank.getSubMerchantId());
        }

        if (card != null) {
            inputs.put("creditCard", card.getNumber());
            inputs.put("expiredDate", card.getExpiryDateCompact());
            inputs.put("cvv", card.getCvv());
        }

        inputs.put("hash", crypt.create3DHash(account, inputs));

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
        Map<String, Object> data = new LinkedHashMap<>(terminalData(cast(account)));
        data.put("version", API_VERSION);
        data.put("txnCode", txnCode(txType, Enums.PaymentModel.NON_SECURE));
        data.put("requestDateTime", requestDateTime());
        data.put("randomNumber", crypt.generateRandomString(32));

        Map<String, Object> orderMap = new LinkedHashMap<>();
        orderMap.put("orderId", order.getId());
        data.put("order", orderMap);

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("amount", formatAmount(order.getAmount()));
        transaction.put("currencyCode", Integer.parseInt(order.getCurrency().getNumericCode()));
        transaction.put("motoInd", 0);
        transaction.put("installCount", mapInstallmentInt(order.getInstallment()));
        data.put("transaction", transaction);

        Map<String, Object> secure = new LinkedHashMap<>();
        secure.put("secureId", callbackData.getOrDefault("secureId", ""));
        secure.put("secureEcomInd", callbackData.getOrDefault("secureEcomInd", ""));
        secure.put("secureData", callbackData.getOrDefault("secureData", ""));
        secure.put("secureMd", callbackData.getOrDefault("secureMd", ""));
        data.put("secureTransaction", secure);

        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("ipAddress", order.getIp() != null ? order.getIp() : "");
        data.put("customer", customer);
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
        Map<String, Object> data = new LinkedHashMap<>(terminalData(cast(account)));
        data.put("version", API_VERSION);
        data.put("txnCode", txnCode(txType, Enums.PaymentModel.NON_SECURE));
        data.put("requestDateTime", requestDateTime());
        data.put("randomNumber", crypt.generateRandomString(32));

        Map<String, Object> cardMap = new LinkedHashMap<>();
        cardMap.put("cardNumber", card.getNumber());
        cardMap.put("cvv2", card.getCvv());
        cardMap.put("expireDate", card.getExpiryDateCompact());
        data.put("card", cardMap);

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("amount", formatAmount(order.getAmount()));
        transaction.put("currencyCode", Integer.parseInt(order.getCurrency().getNumericCode()));
        transaction.put("motoInd", 0);
        transaction.put("installCount", mapInstallmentInt(order.getInstallment()));
        data.put("transaction", transaction);

        Map<String, Object> orderMap = new LinkedHashMap<>();
        orderMap.put("orderId", order.getId());
        data.put("order", orderMap);

        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("ipAddress", order.getIp() != null ? order.getIp() : "");
        data.put("customer", customer);
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        Map<String, Object> data = new LinkedHashMap<>(terminalData(cast(account)));
        data.put("version", API_VERSION);
        data.put("txnCode", "1005");
        data.put("requestDateTime", requestDateTime());
        data.put("randomNumber", crypt.generateRandomString(32));

        Map<String, Object> orderMap = new LinkedHashMap<>();
        orderMap.put("orderId", order.getId());
        data.put("order", orderMap);

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("amount", formatAmount(order.getAmount()));
        transaction.put("currencyCode", Integer.parseInt(order.getCurrency().getNumericCode()));
        data.put("transaction", transaction);

        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("ipAddress", order.getIp() != null ? order.getIp() : "");
        data.put("customer", customer);
        return data;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Delegates to {@link #createOrderHistoryRequestData} — Akbank uses the same
     * order history endpoint for status queries.</p>
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        return createOrderHistoryRequestData(account, order);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        Map<String, Object> data = new LinkedHashMap<>(terminalData(cast(account)));
        data.put("txnCode", "1003");
        data.put("version", API_VERSION);
        data.put("requestDateTime", requestDateTime());
        data.put("randomNumber", crypt.generateRandomString(32));

        Map<String, Object> orderMap = new LinkedHashMap<>();
        orderMap.put("orderId", order.getId());
        data.put("order", orderMap);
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
        Map<String, Object> data = new LinkedHashMap<>(terminalData(cast(account)));
        data.put("version", API_VERSION);
        data.put("txnCode", "1002");
        data.put("requestDateTime", requestDateTime());
        data.put("randomNumber", crypt.generateRandomString(32));

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("amount", formatAmount(order.getAmount()));
        transaction.put("currencyCode", Integer.parseInt(order.getCurrency().getNumericCode()));
        data.put("transaction", transaction);

        Map<String, Object> orderMap = new LinkedHashMap<>();
        orderMap.put("orderId", order.getId());
        data.put("order", orderMap);
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        Map<String, Object> data = new LinkedHashMap<>(terminalData(cast(account)));
        data.put("version", API_VERSION);
        data.put("txnCode", "1010");
        data.put("requestDateTime", requestDateTime());
        data.put("randomNumber", crypt.generateRandomString(32));

        Map<String, Object> orderMap = new LinkedHashMap<>();
        orderMap.put("orderId", order.getId());
        data.put("order", orderMap);
        return data;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Expects {@code data} to contain one of:
     * <ul>
     *   <li>{@code batch_num} (Integer) — batch number query</li>
     *   <li>{@code start_date} and {@code end_date} (Strings in ISO-8601 format)</li>
     * </ul>
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        Map<String, Object> result = new LinkedHashMap<>(terminalData(cast(account)));
        result.put("randomNumber", crypt.generateRandomString(32));

        Map<String, Object> report = new LinkedHashMap<>();
        if (data.containsKey("batch_num")) {
            report.put("batchNumber", data.get("batch_num"));
        } else {
            report.put("startDateTime", data.getOrDefault("start_date", "").toString());
            report.put("endDateTime", data.getOrDefault("end_date", "").toString());
        }
        result.put("report", report);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        Map<String, Object> data = new LinkedHashMap<>(requestData);
        data.putAll(terminalData(cast(account)));
        data.putIfAbsent("version", API_VERSION);
        data.putIfAbsent("requestDateTime", requestDateTime());
        data.putIfAbsent("randomNumber", crypt.generateRandomString(32));
        return data;
    }

    /**
     * Overrides base: formatAmount returns "%.2f" string.
     *
     * @param amount payment amount
     * @return formatted amount string
     */
    @Override
    protected String formatAmount(BigDecimal amount) {
        return String.format("%.2f", amount);
    }

    /**
     * Returns the terminal data map for request bodies.
     *
     * @param account AkbankPos account
     * @return map with {@code terminal.merchantSafeId} and {@code terminal.terminalSafeId}
     */
    private Map<String, Object> terminalData(AkbankPosAccount account) {
        Map<String, Object> terminal = new LinkedHashMap<>();
        terminal.put("merchantSafeId", account.getMerchantSafeId());
        terminal.put("terminalSafeId", account.getTerminalSafeId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("terminal", terminal);
        if (account.getSubMerchantId() != null) {
            Map<String, Object> subMerchant = new LinkedHashMap<>();
            subMerchant.put("subMerchantId", account.getSubMerchantId());
            data.put("subMerchant", subMerchant);
        }
        return data;
    }

    /**
     * Returns the TX code for the given transaction type and payment model.
     *
     * @param txType transaction type
     * @param model  payment model
     * @return bank-specific transaction code string
     */
    private String txnCode(Enums.TransactionType txType, Enums.PaymentModel model) {
        boolean is3D = model != Enums.PaymentModel.NON_SECURE;
        return switch (txType) {
            case PAY_AUTH -> is3D ? "3000" : "1000";
            case PAY_PRE_AUTH -> is3D ? "3004" : "1004";
            case PAY_POST_AUTH -> "1005";
            case CANCEL -> "1003";
            case REFUND, REFUND_PARTIAL -> "1002";
            case ORDER_HISTORY -> "1010";
            case HISTORY -> "1009";
            default -> throw new UnsupportedOperationException("Unsupported tx type for AkbankPos: " + txType);
        };
    }

    /**
     * Returns the installment count as an integer value (minimum 1).
     *
     * @param installment raw installment count
     * @return installment integer (1 for single payment)
     */
    private int mapInstallmentInt(int installment) {
        return Math.max(installment, 1);
    }

    /**
     * Returns the current date-time in Istanbul timezone formatted for the Akbank API.
     *
     * @return formatted date-time string (e.g. {@code "2024-04-14T16:45:30.000"})
     */
    private String requestDateTime() {
        return LocalDateTime.now(ISTANBUL).format(DT_FORMATTER);
    }

    /**
     * Casts {@link IAccount} to {@link AkbankPosAccount}.
     *
     * @param account account to cast
     * @return AkbankPosAccount
     * @throws IllegalArgumentException if account is not an AkbankPosAccount
     */
    private AkbankPosAccount cast(IAccount account) {
        if (!(account instanceof AkbankPosAccount)) {
            throw new IllegalArgumentException("AkbankPosRequestDataMapper requires an AkbankPosAccount.");
        }
        return (AkbankPosAccount) account;
    }
}
