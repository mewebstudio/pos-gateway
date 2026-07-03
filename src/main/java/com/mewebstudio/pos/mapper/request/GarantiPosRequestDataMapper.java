package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.GarantiPosAccount;
import com.mewebstudio.pos.model.account.IAccount;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GarantiPosRequestDataMapper.
 *
 * <p>Builds Garanti BBVA Virtual POS XML API request structures.</p>
 *
 * <p>Amount is sent as integer (kuruş): 100.00 TRY → 10000.</p>
 * <p>Hash is computed via {@link ICrypt#createHash(IAccount, Map)} and placed in
 * {@code Terminal.HashData}.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class GarantiPosRequestDataMapper extends AbstractRequestDataMapper {
    private static final String API_VERSION = "512";

    private static final String MOTO = "N";

    /**
     * Constructs the mapper with transaction type and secure type mappings.
     *
     * @param crypt hash implementation
     */
    public GarantiPosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "sales");
        txTypeMappings.put(Enums.TransactionType.PAY_PRE_AUTH, "preauth");
        txTypeMappings.put(Enums.TransactionType.PAY_POST_AUTH, "postauth");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "void");
        txTypeMappings.put(Enums.TransactionType.REFUND, "refund");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "refund");
        txTypeMappings.put(Enums.TransactionType.ORDER_HISTORY, "orderhistoryinq");
        txTypeMappings.put(Enums.TransactionType.HISTORY, "orderlistinq");
        txTypeMappings.put(Enums.TransactionType.STATUS, "orderinq");

        secureTypeMappings.put(Enums.PaymentModel.THREE_D_SECURE, "3D");
        secureTypeMappings.put(Enums.PaymentModel.THREE_D_PAY, "3D_PAY");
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
        GarantiPosAccount garanti = cast(account);

        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("secure3dsecuritylevel", secureTypeMappings.getOrDefault(model, "3D"));
        inputs.put("mode", getMode());
        inputs.put("apiversion", API_VERSION);
        inputs.put("terminalprovuserid", garanti.getUsername());
        inputs.put("terminaluserid", garanti.getUsername());
        inputs.put("terminalmerchantid", garanti.getMerchantId());
        inputs.put("terminalid", garanti.getTerminalId());
        inputs.put("txntype", mapTxType(txType));
        inputs.put("txnamount", formatAmount(order.getAmount()));
        inputs.put("txncurrencycode", order.getCurrency().getNumericCode());
        inputs.put("txninstallmentcount", mapInstallment(order.getInstallment()));
        inputs.put("orderid", order.getId());
        inputs.put("successurl", order.getSuccessUrl());
        inputs.put("errorurl", order.getFailUrl());
        inputs.put("customeripaddress", order.getIp() != null ? order.getIp() : "");

        if (card != null) {
            inputs.put("cardnumber", card.getNumber());
            inputs.put("cardexpiredatemonth", card.getExpiryMonth());
            inputs.put("cardexpiredateyear", card.getExpiryYear());
            inputs.put("cardcvv2", card.getCvv());
        }

        inputs.put("secure3dhash", crypt.create3DHash(account, inputs));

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
        GarantiPosAccount garanti = cast(account);
        Map<String, Object> result = buildBaseRequest(garanti, false);
        setResultCustomer(result, callbackData.getOrDefault("customeripaddress", ""));
        setResultOrder(result, callbackData.getOrDefault("orderid", order.getId()));

        Map<String, Object> secure3D = new LinkedHashMap<>();
        secure3D.put("AuthenticationCode", callbackData.getOrDefault("cavv", ""));
        secure3D.put("SecurityLevel", callbackData.getOrDefault("eci", ""));
        secure3D.put("TxnID", callbackData.getOrDefault("xid", ""));
        secure3D.put("Md", callbackData.getOrDefault("md", ""));

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("Type", callbackData.getOrDefault("txntype", mapTxType(txType)));
        transaction.put("InstallmentCnt", mapInstallment(order.getInstallment()));
        transaction.put("Amount", callbackData.getOrDefault("txnamount", formatAmount(order.getAmount())));
        transaction.put("CurrencyCode",
                callbackData.getOrDefault("txncurrencycode", order.getCurrency().getNumericCode()));
        transaction.put("CardholderPresentCode", "13");
        transaction.put("MotoInd", MOTO);
        transaction.put("Secure3D", secure3D);
        result.put("Transaction", transaction);

        Map<String, Object> terminal = terminalData(garanti, false);
        terminal.put("HashData", crypt.createHash(account, result));
        result.put("Terminal", terminal);
        return result;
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
        GarantiPosAccount garanti = cast(account);
        Map<String, Object> result = buildBaseRequest(garanti, false);
        setResultCustomer(result, order.getIp());
        setResultOrder(result, order.getId());

        Map<String, Object> cardData = new LinkedHashMap<>();
        cardData.put("Number", card.getNumber());
        cardData.put("ExpireDate", card.getExpiryDateCompact());
        cardData.put("CVV2", card.getCvv());
        result.put("Card", cardData);

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("Type", mapTxType(txType));
        transaction.put("InstallmentCnt", mapInstallment(order.getInstallment()));
        transaction.put("Amount", formatAmount(order.getAmount()));
        transaction.put("CurrencyCode", order.getCurrency().getNumericCode());
        transaction.put("CardholderPresentCode", "0");
        transaction.put("MotoInd", MOTO);
        result.put("Transaction", transaction);

        Map<String, Object> terminal = terminalData(garanti, false);
        terminal.put("HashData", crypt.createHash(account, result));
        result.put("Terminal", terminal);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        GarantiPosAccount garanti = cast(account);
        Map<String, Object> result = buildBaseRequest(garanti, false);
        setResultCustomer(result, order.getIp());
        setResultOrder(result, order.getId());

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("Type", mapTxType(Enums.TransactionType.PAY_POST_AUTH));
        transaction.put("Amount", formatAmount(order.getAmount()));
        transaction.put("CurrencyCode", order.getCurrency().getNumericCode());
        transaction.put("OriginalRetrefNum", order.getGroupId() != null ? order.getGroupId() : "");
        result.put("Transaction", transaction);

        Map<String, Object> terminal = terminalData(garanti, false);
        terminal.put("HashData", crypt.createHash(account, result));
        result.put("Terminal", terminal);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        GarantiPosAccount garanti = cast(account);
        Map<String, Object> result = buildBaseRequest(garanti, false);
        setResultCustomer(result, order.getIp());
        setResultOrder(result, order.getId());

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("Type", mapTxType(Enums.TransactionType.STATUS));
        transaction.put("InstallmentCnt", mapInstallment(0));
        transaction.put("Amount", formatAmount(BigDecimal.ONE));
        transaction.put("CurrencyCode", order.getCurrency().getNumericCode());
        transaction.put("CardholderPresentCode", "0");
        transaction.put("MotoInd", MOTO);
        result.put("Transaction", transaction);

        Map<String, Object> terminal = terminalData(garanti, false);
        terminal.put("HashData", crypt.createHash(account, result));
        result.put("Terminal", terminal);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        GarantiPosAccount garanti = cast(account);
        Map<String, Object> result = buildBaseRequest(garanti, true);
        setResultCustomer(result, order.getIp());
        setResultOrder(result, order.getId());

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("Type", mapTxType(Enums.TransactionType.CANCEL));
        transaction.put("InstallmentCnt", mapInstallment(0));
        transaction.put("Amount", formatAmount(BigDecimal.ONE));
        transaction.put("CurrencyCode", order.getCurrency().getNumericCode());
        transaction.put("CardholderPresentCode", "0");
        transaction.put("MotoInd", MOTO);
        transaction.put("OriginalRetrefNum", order.getGroupId() != null ? order.getGroupId() : "");
        result.put("Transaction", transaction);

        Map<String, Object> terminal = terminalData(garanti, true);
        terminal.put("HashData", crypt.createHash(account, result));
        result.put("Terminal", terminal);
        return result;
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
        GarantiPosAccount garanti = cast(account);
        Map<String, Object> result = buildBaseRequest(garanti, true);
        setResultCustomer(result, order.getIp());
        setResultOrder(result, order.getId());

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("Type", mapTxType(refundTxType));
        transaction.put("InstallmentCnt", mapInstallment(0));
        transaction.put("Amount", formatAmount(order.getAmount()));
        transaction.put("CurrencyCode", order.getCurrency().getNumericCode());
        transaction.put("CardholderPresentCode", "0");
        transaction.put("MotoInd", MOTO);
        transaction.put("OriginalRetrefNum", order.getGroupId() != null ? order.getGroupId() : "");
        result.put("Transaction", transaction);

        Map<String, Object> terminal = terminalData(garanti, true);
        terminal.put("HashData", crypt.createHash(account, result));
        result.put("Terminal", terminal);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        GarantiPosAccount garanti = cast(account);
        Map<String, Object> result = buildBaseRequest(garanti, false);
        setResultCustomer(result, order.getIp());
        setResultOrder(result, order.getId());

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("Type", mapTxType(Enums.TransactionType.ORDER_HISTORY));
        transaction.put("InstallmentCnt", mapInstallment(0));
        transaction.put("Amount", formatAmount(BigDecimal.ONE));
        transaction.put("CurrencyCode", order.getCurrency().getNumericCode());
        transaction.put("CardholderPresentCode", "0");
        transaction.put("MotoInd", MOTO);
        result.put("Transaction", transaction);

        Map<String, Object> terminal = terminalData(garanti, false);
        terminal.put("HashData", crypt.createHash(account, result));
        result.put("Terminal", terminal);
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Expects {@code data} to contain {@code start_date} and {@code end_date} as ISO-8601 strings,
     * and optionally {@code page} (default 1) and {@code ip}.</p>
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        GarantiPosAccount garanti = cast(account);
        Map<String, Object> result = buildBaseRequest(garanti, false);
        String ip = data.containsKey("ip") ? (String) data.get("ip") : "";
        setResultCustomer(result, ip);

        Map<String, Object> orderNode = new LinkedHashMap<>();
        orderNode.put("OrderID", null);
        orderNode.put("GroupID", null);
        orderNode.put("Description", null);
        orderNode.put("StartDate", data.getOrDefault("start_date", "").toString());
        orderNode.put("EndDate", data.getOrDefault("end_date", "").toString());
        orderNode.put("ListPageNum", data.getOrDefault("page", 1).toString());
        result.put("Order", orderNode);

        Map<String, Object> transaction = new LinkedHashMap<>();
        transaction.put("Type", mapTxType(Enums.TransactionType.HISTORY));
        transaction.put("Amount", formatAmount(BigDecimal.ONE));
        transaction.put("CurrencyCode", Enums.Currency.TRY.getNumericCode());
        transaction.put("CardholderPresentCode", "0");
        transaction.put("MotoInd", MOTO);
        result.put("Transaction", transaction);

        Map<String, Object> terminal = terminalData(garanti, false);
        terminal.put("HashData", crypt.createHash(account, result));
        result.put("Terminal", terminal);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        GarantiPosAccount garanti = cast(account);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("Mode", getMode());
        result.put("Version", API_VERSION);
        result.put("Terminal", terminalData(garanti, false));
        result.putAll(requestData);
        Object terminal = result.get("Terminal");
        if (terminal instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> terminalMap = (Map<String, Object>) terminal;
            if (terminalMap.getOrDefault("HashData", "").toString().isEmpty()) {
                terminalMap.put("HashData", crypt.createHash(account, result));
            }
        }
        return result;
    }

    /**
     * Overrides base to return amount formatted as integer cents (e.g. 100.00 → "10000").
     *
     * @param amount payment amount
     * @return amount string as integer cents
     */
    @Override
    protected String formatAmount(BigDecimal amount) {
        return String.valueOf(amount.multiply(BigDecimal.valueOf(100)).toBigInteger());
    }

    /**
     * Overrides base: single payment returns {@code ""} (not {@code "0"}).
     *
     * @param installment installment count
     * @return installment string
     */
    @Override
    protected String mapInstallment(int installment) {
        return installment > 1 ? String.valueOf(installment) : "";
    }

    /**
     * Builds the skeleton request map with Mode, Version, and a placeholder Terminal.
     *
     * @param account  GarantiPos account
     * @param isRefund whether this is a refund/cancel operation
     * @return base request map
     */
    private Map<String, Object> buildBaseRequest(GarantiPosAccount account, boolean isRefund) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("Mode", getMode());
        result.put("Version", API_VERSION);
        result.put("Terminal", terminalData(account, isRefund));
        return result;
    }

    /**
     * Builds the Terminal section of the request.
     *
     * @param account  GarantiPos account
     * @param isRefund if true, uses the refund username
     * @return terminal map (HashData will be empty — caller must fill it)
     */
    private Map<String, Object> terminalData(GarantiPosAccount account, boolean isRefund) {
        String user = isRefund && account.getRefundUsername() != null
                ? account.getRefundUsername()
                : account.getUsername();
        Map<String, Object> terminal = new LinkedHashMap<>();
        terminal.put("ProvUserID", user);
        terminal.put("UserID", user);
        terminal.put("HashData", "");
        terminal.put("ID", account.getTerminalId());
        terminal.put("MerchantID", account.getMerchantId());
        return terminal;
    }

    /**
     * Sets the Customer section on the request map.
     *
     * @param result    request map to mutate
     * @param ipAddress customer IP address
     */
    private void setResultCustomer(Map<String, Object> result, String ipAddress) {
        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("IPAddress", ipAddress != null ? ipAddress : "");
        result.put("Customer", customer);
    }

    /**
     * Sets the Order section on the request map.
     *
     * @param result  request map to mutate
     * @param orderId order identifier
     */
    private void setResultOrder(Map<String, Object> result, String orderId) {
        Map<String, Object> order = new LinkedHashMap<>();
        order.put("OrderID", orderId);
        result.put("Order", order);
    }

    /**
     * Returns "TEST" in test mode, "PROD" otherwise.
     *
     * @return mode string
     */
    private String getMode() {
        return "PROD";
    }

    /**
     * Casts {@link IAccount} to {@link GarantiPosAccount}.
     *
     * @param account account to cast
     * @return GarantiPosAccount
     * @throws IllegalArgumentException if account is not a GarantiPosAccount
     */
    private GarantiPosAccount cast(IAccount account) {
        if (!(account instanceof GarantiPosAccount)) {
            throw new IllegalArgumentException("GarantiPosRequestDataMapper requires a GarantiPosAccount.");
        }
        return (GarantiPosAccount) account;
    }
}
