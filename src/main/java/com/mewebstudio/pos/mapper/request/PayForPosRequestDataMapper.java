package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.PayForAccount;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * PayForPosRequestDataMapper.
 *
 * <p>Builds QNB Finansbank PayFor POS XML API request structures.</p>
 *
 * <p>Installment maps to {@code "0"} for single payments (no taksit).</p>
 * <p>Amounts are sent as plain decimal strings (e.g., {@code "100.5"}).</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class PayForPosRequestDataMapper extends AbstractRequestDataMapper {
    private static final String MOTO = "0";

    /**
     * Constructs the mapper with transaction type and secure type mappings.
     *
     * @param crypt hash implementation
     */
    public PayForPosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "Auth");
        txTypeMappings.put(Enums.TransactionType.PAY_PRE_AUTH, "PreAuth");
        txTypeMappings.put(Enums.TransactionType.PAY_POST_AUTH, "PostAuth");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "Void");
        txTypeMappings.put(Enums.TransactionType.REFUND, "Refund");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "Refund");
        txTypeMappings.put(Enums.TransactionType.HISTORY, "TxnHistory");
        txTypeMappings.put(Enums.TransactionType.STATUS, "OrderInquiry");

        secureTypeMappings.put(Enums.PaymentModel.THREE_D_SECURE, "3DModel");
        secureTypeMappings.put(Enums.PaymentModel.THREE_D_PAY, "3DPay");
        secureTypeMappings.put(Enums.PaymentModel.THREE_D_HOST, "3DHost");
        secureTypeMappings.put(Enums.PaymentModel.NON_SECURE, "NonSecure");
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
        PayForAccount payFor = cast(account);

        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("MbrId", payFor.getMbrId());
        inputs.put("MerchantID", payFor.getMerchantId());
        inputs.put("UserCode", payFor.getUsername());
        inputs.put("OrderId", order.getId());
        inputs.put("Lang", getLang(account));
        inputs.put("SecureType", secureTypeMappings.getOrDefault(model, "3DModel"));
        inputs.put("TxnType", mapTxType(txType));
        inputs.put("PurchAmount", order.getAmount().toPlainString());
        inputs.put("InstallmentCount", mapInstallment(order.getInstallment()));
        inputs.put("Currency", order.getCurrency().getNumericCode());
        inputs.put("OkUrl", order.getSuccessUrl());
        inputs.put("FailUrl", order.getFailUrl());
        inputs.put("Rnd", crypt.generateRandomString(32));

        if (card != null) {
            inputs.put("CardHolderName", card.getHolderName() != null ? card.getHolderName() : "");
            inputs.put("Pan", card.getNumber());
            inputs.put("Expiry", card.getExpiryDateCompact());
            inputs.put("Cvv2", card.getCvv());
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
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("RequestGuid", callbackData.getOrDefault("RequestGuid", ""));
        data.put("UserCode", cast(account).getUsername());
        data.put("UserPass", cast(account).getPassword());
        data.put("OrderId", order.getId());
        data.put("SecureType", "3DModelPayment");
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
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.put("MOTO", MOTO);
        data.put("OrderId", order.getId());
        data.put("SecureType", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "NonSecure"));
        data.put("TxnType", mapTxType(txType));
        data.put("PurchAmount", order.getAmount().toPlainString());
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("InstallmentCount", mapInstallment(order.getInstallment()));
        data.put("Lang", getLang(account));
        data.put("CardHolderName", card.getHolderName() != null ? card.getHolderName() : "");
        data.put("Pan", card.getNumber());
        data.put("Expiry", card.getExpiryDateCompact());
        data.put("Cvv2", card.getCvv());
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.put("OrgOrderId", order.getId());
        data.put("SecureType", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "NonSecure"));
        data.put("TxnType", mapTxType(Enums.TransactionType.PAY_POST_AUTH));
        data.put("PurchAmount", order.getAmount().toPlainString());
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("Lang", getLang(account));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.put("OrgOrderId", order.getId());
        data.put("SecureType", "Inquiry");
        data.put("Lang", getLang(account));
        data.put("TxnType", mapTxType(Enums.TransactionType.STATUS));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.put("OrgOrderId", order.getId());
        data.put("SecureType", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "NonSecure"));
        data.put("TxnType", mapTxType(Enums.TransactionType.CANCEL));
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("Lang", getLang(account));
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
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.put("SecureType", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "NonSecure"));
        data.put("Lang", getLang(account));
        data.put("OrgOrderId", order.getId());
        data.put("TxnType", mapTxType(refundTxType));
        data.put("PurchAmount", order.getAmount().toPlainString());
        data.put("Currency", order.getCurrency().getNumericCode());
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.put("SecureType", "Report");
        data.put("OrderId", order.getId());
        data.put("TxnType", mapTxType(Enums.TransactionType.HISTORY));
        data.put("Lang", getLang(account));
        return data;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Expects {@code data} to contain {@code transaction_date} (formatted as "yyyyMMdd").</p>
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        Map<String, Object> result = new LinkedHashMap<>(accountData(cast(account)));
        result.put("SecureType", "Report");
        result.put("ReqDate", data.getOrDefault("transaction_date", "").toString());
        result.put("TxnType", mapTxType(Enums.TransactionType.HISTORY));
        result.put("Lang", getLang(account));
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        Map<String, Object> data = new LinkedHashMap<>(requestData);
        data.putAll(accountData(cast(account)));
        return data;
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
     * Builds the account credential fields shared by all API requests.
     *
     * @param account PayFor account
     * @return map with {@code MerchantId}, {@code UserCode}, {@code UserPass}, {@code MbrId}
     */
    private Map<String, Object> accountData(PayForAccount account) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("MerchantId", account.getMerchantId());
        data.put("UserCode", account.getUsername());
        data.put("UserPass", account.getPassword());
        data.put("MbrId", account.getMbrId());
        return data;
    }

    /**
     * Casts {@link IAccount} to {@link PayForAccount}.
     *
     * @param account account to cast
     * @return PayForAccount
     * @throws IllegalArgumentException if account is not a PayForAccount
     */
    private PayForAccount cast(IAccount account) {
        if (!(account instanceof PayForAccount)) {
            throw new IllegalArgumentException("PayForPosRequestDataMapper requires a PayForAccount.");
        }
        return (PayForAccount) account;
    }
}
