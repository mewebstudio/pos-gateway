package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.exception.CardTypeRequiredException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.InterPosAccount;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * InterPosRequestDataMapper.
 *
 * <p>Builds Deniz Bank InterPos (DenizbankPos) API request structures.</p>
 *
 * <p>Requests are sent as HTML form fields over HTTPS.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class InterPosRequestDataMapper extends AbstractRequestDataMapper {
    private static final String MOTO = "0";

    /**
     * Constructs the mapper with transaction type and secure type mappings.
     *
     * @param crypt hash implementation
     */
    public InterPosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "Auth");
        txTypeMappings.put(Enums.TransactionType.PAY_PRE_AUTH, "PreAuth");
        txTypeMappings.put(Enums.TransactionType.PAY_POST_AUTH, "PostAuth");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "Void");
        txTypeMappings.put(Enums.TransactionType.REFUND, "Refund");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "Refund");
        txTypeMappings.put(Enums.TransactionType.STATUS, "StatusHistory");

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
        InterPosAccount inter = cast(account);

        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("ShopCode", inter.getShopCode());
        inputs.put("TxnType", mapTxType(txType));
        inputs.put("SecureType", secureTypeMappings.getOrDefault(model, "3DModel"));
        inputs.put("PurchAmount", order.getAmount().toPlainString());
        inputs.put("OrderId", order.getId());
        inputs.put("OkUrl", order.getSuccessUrl());
        inputs.put("FailUrl", order.getFailUrl());
        inputs.put("Rnd", crypt.generateRandomString(32));
        inputs.put("Lang", getLang(account));
        inputs.put("Currency", order.getCurrency().getNumericCode());
        inputs.put("InstallmentCount", mapInstallment(order.getInstallment()));

        if (card != null) {
            inputs.put("CardType", mapCardType(card));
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
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.put("TxnType", mapTxType(txType));
        data.put("SecureType", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "NonSecure"));
        data.put("OrderId", order.getId());
        data.put("PurchAmount", order.getAmount().toPlainString());
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("InstallmentCount", mapInstallment(order.getInstallment()));
        data.put("MD", callbackData.getOrDefault("MD", ""));
        data.put("PayerTxnId", callbackData.getOrDefault("PayerTxnId", ""));
        data.put("Eci", callbackData.getOrDefault("Eci", ""));
        data.put("PayerAuthenticationCode", callbackData.getOrDefault("PayerAuthenticationCode", ""));
        data.put("MOTO", MOTO);
        data.put("Lang", getLang(account));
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
        data.put("TxnType", mapTxType(txType));
        data.put("SecureType", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "NonSecure"));
        data.put("OrderId", order.getId());
        data.put("PurchAmount", order.getAmount().toPlainString());
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("InstallmentCount", mapInstallment(order.getInstallment()));
        data.put("MOTO", MOTO);
        data.put("Lang", getLang(account));
        data.put("CardType", mapCardType(card));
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
        data.put("TxnType", mapTxType(Enums.TransactionType.PAY_POST_AUTH));
        data.put("SecureType", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "NonSecure"));
        data.put("OrderId", null);
        data.put("orgOrderId", order.getId());
        data.put("PurchAmount", order.getAmount().toPlainString());
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("MOTO", MOTO);
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.put("OrderId", null);
        data.put("orgOrderId", order.getId());
        data.put("TxnType", mapTxType(Enums.TransactionType.STATUS));
        data.put("SecureType", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "NonSecure"));
        data.put("Lang", getLang(account));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        Map<String, Object> data = new LinkedHashMap<>(accountData(cast(account)));
        data.put("OrderId", null);
        data.put("orgOrderId", order.getId());
        data.put("TxnType", mapTxType(Enums.TransactionType.CANCEL));
        data.put("SecureType", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "NonSecure"));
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
        data.put("OrderId", null);
        data.put("orgOrderId", order.getId());
        data.put("PurchAmount", order.getAmount().toPlainString());
        data.put("TxnType", mapTxType(refundTxType));
        data.put("SecureType", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "NonSecure"));
        data.put("Lang", getLang(account));
        data.put("MOTO", MOTO);
        return data;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException InterPos does not support history queries
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        throw new UnsupportedOperationException("createHistoryRequestData is not supported for InterPos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException InterPos does not support order history queries
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createOrderHistoryRequestData is not supported for InterPos.");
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
     * Overrides base: single payment returns {@code ""}.
     *
     * @param installment installment count
     * @return installment string
     */
    @Override
    protected String mapInstallment(int installment) {
        return installment > 1 ? String.valueOf(installment) : "";
    }

    /**
     * Builds the account credential fields shared by all API requests.
     *
     * @param account InterPos account
     * @return map with {@code UserCode}, {@code UserPass}, {@code ShopCode}
     */
    private Map<String, Object> accountData(InterPosAccount account) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("UserCode", account.getUsername());
        data.put("UserPass", account.getPassword());
        data.put("ShopCode", account.getShopCode());
        return data;
    }

    /**
     * Maps the card provider to the InterPos {@code CardType} field value.
     *
     * <p>InterPos requires: VISA → {@code "0"}, MASTERCARD → {@code "1"},
     * AMEX → {@code "2"}, TROY → {@code "3"}.</p>
     *
     * @param card card details
     * @return InterPos CardType string
     * @throws CardTypeRequiredException if {@code card.getProvider()} is {@code null}
     */
    private String mapCardType(Card card) {
        if (card.getProvider() == null) {
            throw new CardTypeRequiredException("InterPos");
        }
        return switch (card.getProvider()) {
            case VISA -> "0";
            case MASTERCARD -> "1";
            case AMERICAN_EXPRESS -> "2";
            case TROY -> "3";
        };
    }

    /**
     * Casts {@link IAccount} to {@link InterPosAccount}.
     *
     * @param account account to cast
     * @return InterPosAccount
     * @throws IllegalArgumentException if account is not an InterPosAccount
     */
    private InterPosAccount cast(IAccount account) {
        if (!(account instanceof InterPosAccount)) {
            throw new IllegalArgumentException("InterPosRequestDataMapper requires an InterPosAccount.");
        }
        return (InterPosAccount) account;
    }
}
