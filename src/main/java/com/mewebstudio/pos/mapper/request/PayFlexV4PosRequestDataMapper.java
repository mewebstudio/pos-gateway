package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.PayFlexAccount;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * PayFlexV4PosRequestDataMapper.
 *
 * <p>Builds VakıfBank PayFlex V4 JSON/XML API request structures.</p>
 *
 * <p>Amounts are formatted as {@code "%.2f"} decimal strings.</p>
 * <p>Installment maps to {@code "0"} for single payments.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class PayFlexV4PosRequestDataMapper extends AbstractRequestDataMapper {
    /**
     * Constructs the mapper with transaction type, secure type, and currency mappings.
     *
     * @param crypt hash implementation
     */
    public PayFlexV4PosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "Sale");
        txTypeMappings.put(Enums.TransactionType.PAY_PRE_AUTH, "Auth");
        txTypeMappings.put(Enums.TransactionType.PAY_POST_AUTH, "Capture");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "Cancel");
        txTypeMappings.put(Enums.TransactionType.REFUND, "Refund");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "Refund");
        txTypeMappings.put(Enums.TransactionType.STATUS, "TransactionInquiry");

        secureTypeMappings.put(Enums.PaymentModel.THREE_D_SECURE, "3D");
        secureTypeMappings.put(Enums.PaymentModel.THREE_D_PAY, "3D_PAY");
        secureTypeMappings.put(Enums.PaymentModel.NON_SECURE, "NS");
    }

    /**
     * {@inheritDoc}
     *
     * <p>For PayFlex V4, the 3D form data is obtained via an OOS transaction registration
     * call. The returned map contains the form fields needed to redirect the customer.
     * When {@code card} is provided, card data is included in the OOS registration request.</p>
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
        PayFlexAccount payFlex = cast(account);

        Map<String, String> inputs = new LinkedHashMap<>(accountData(payFlex));
        inputs.put("TransactionType", mapTxType(txType));
        inputs.put("PurchaseAmount", String.format("%.2f", order.getAmount()));
        inputs.put("Currency", order.getCurrency().getNumericCode());
        inputs.put("OrderId", order.getId());
        inputs.put("OkUrl", order.getSuccessUrl());
        inputs.put("FailUrl", order.getFailUrl());
        inputs.put("InstallmentCount", mapInstallment(order.getInstallment()));
        inputs.put("ClientIp", order.getIp() != null ? order.getIp() : "127.0.0.1");
        inputs.put("IsSecure", "true");
        inputs.put("AllowNotEnrolledCard", "false");
        inputs.put("UseJokerVadaa", "false");

        if (card != null) {
            inputs.put("Pan", card.getNumber());
            inputs.put("Expiry", card.getExpiryDateCompact());
            inputs.put("Cvv", card.getCvv());
            inputs.put("BrandName", mapCardProvider(card.getProvider()));
        }

        return new ThreeDFormData(gatewayUrl, inputs);
    }

    /**
     * {@inheritDoc}
     *
     * <p>After 3D callback, builds the OOS transaction data request to provision the payment.</p>
     */
    @Override
    public Map<String, Object> create3DPaymentRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType txType,
            Map<String, String> callbackData
    ) {
        PayFlexAccount payFlex = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(payFlex));
        data.put("TransactionType", mapTxType(txType));
        data.put("PurchaseAmount", String.format("%.2f", order.getAmount()));
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("OrderId", order.getId());
        data.put("InstallmentCount", mapInstallment(order.getInstallment()));
        data.put("ClientIp", order.getIp() != null ? order.getIp() : "127.0.0.1");
        data.put("Xid", callbackData.getOrDefault("Xid", ""));
        data.put("Eci", callbackData.getOrDefault("Eci", ""));
        data.put("Cavv", callbackData.getOrDefault("Cavv", ""));
        data.put("Pan", callbackData.getOrDefault("Pan", ""));
        data.put("Expiry", callbackData.getOrDefault("Expiry", ""));
        data.put("Cvv", callbackData.getOrDefault("Cvv", ""));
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
        PayFlexAccount payFlex = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(payFlex));
        data.put("Pan", card.getNumber());
        data.put("Expiry", card.getExpiryDateCompact());
        data.put("Cvv", card.getCvv());
        data.put("PurchaseAmount", String.format("%.2f", order.getAmount()));
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("OrderId", order.getId());
        data.put("ClientIp", order.getIp() != null ? order.getIp() : "127.0.0.1");
        data.put("TransactionType", mapTxType(txType));
        data.put("InstallmentCount", mapInstallment(order.getInstallment()));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        PayFlexAccount payFlex = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(payFlex));
        data.put("TransactionType", mapTxType(Enums.TransactionType.PAY_POST_AUTH));
        data.put("PurchaseAmount", String.format("%.2f", order.getAmount()));
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("ReferenceTransactionId", order.getGroupId() != null ? order.getGroupId() : "");
        data.put("ClientIp", order.getIp() != null ? order.getIp() : "127.0.0.1");
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        PayFlexAccount payFlex = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(payFlex));
        data.put("TransactionType", mapTxType(Enums.TransactionType.STATUS));
        data.put("OrderId", order.getId());
        data.put("ClientIp", order.getIp() != null ? order.getIp() : "127.0.0.1");
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        PayFlexAccount payFlex = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(payFlex));
        data.put("TransactionType", mapTxType(Enums.TransactionType.CANCEL));
        data.put("ReferenceTransactionId", order.getGroupId() != null ? order.getGroupId() : "");
        data.put("ClientIp", order.getIp() != null ? order.getIp() : "127.0.0.1");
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
        PayFlexAccount payFlex = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(payFlex));
        data.put("TransactionType", mapTxType(refundTxType));
        data.put("ReferenceTransactionId", order.getGroupId() != null ? order.getGroupId() : "");
        data.put("PurchaseAmount", String.format("%.2f", order.getAmount()));
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("ClientIp", order.getIp() != null ? order.getIp() : "127.0.0.1");
        return data;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexV4Pos does not support history queries
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        throw new UnsupportedOperationException("createHistoryRequestData is not supported for PayFlexV4Pos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexV4Pos does not support order history queries
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createOrderHistoryRequestData is not supported for PayFlexV4Pos.");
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
     * @param account PayFlex account
     * @return map with {@code MerchantId}, {@code Password}, {@code TerminalNo}
     */
    private Map<String, String> accountData(PayFlexAccount account) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("MerchantId", account.getMerchantId());
        data.put("Password", account.getPassword());
        data.put("TerminalNo", account.getTerminalId());
        return data;
    }

    /**
     * Casts {@link IAccount} to {@link PayFlexAccount}.
     *
     * @param account account to cast
     * @return PayFlexAccount
     * @throws IllegalArgumentException if account is not a PayFlexAccount
     */
    private PayFlexAccount cast(IAccount account) {
        if (!(account instanceof PayFlexAccount)) {
            throw new IllegalArgumentException("PayFlexV4PosRequestDataMapper requires a PayFlexAccount.");
        }
        return (PayFlexAccount) account;
    }

    /**
     * Maps {@link Enums.CardProvider} to PayFlex provider codes.
     *
     * @param provider card provider enum
     * @return PayFlex provider code string, or {@code null} if provider is {@code null}
     */
    private String mapCardProvider(Enums.CardProvider provider) {
        if (provider == null) {
            return null;
        }
        return switch (provider) {
            case VISA -> "100";
            case MASTERCARD -> "200";
            case TROY -> "300";
            case AMERICAN_EXPRESS -> "400";
        };
    }
}
