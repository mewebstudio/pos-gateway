package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.exception.CardTypeNotSupportedException;
import com.mewebstudio.pos.exception.CardTypeRequiredException;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.KuveytPosAccount;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * KuveytPosRequestDataMapper.
 *
 * <p>Builds Kuveyt Türk Virtual POS XML API request structures.</p>
 *
 * <p>Amount is sent as integer (kuruş): 100.00 TRY → 10000.</p>
 * <p>Installment maps to {@code "0"} for single payments.</p>
 * <p>Currency codes are 4-digit zero-padded ISO 4217 numeric codes.</p>
 * <p>All requests serialize into a {@code KuveytTurkVPosMessage} XML root element.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class KuveytPosRequestDataMapper extends AbstractRequestDataMapper {
    private static final String API_VERSION = "TDV2.0.0";

    private static final Map<Enums.Currency, String> CURRENCY_CODES = Map.of(
            Enums.Currency.TRY, "0949",
            Enums.Currency.USD, "0840",
            Enums.Currency.EUR, "0978"
    );

    private static final Map<Enums.CardProvider, String> CARD_TYPE_MAPPING = Map.of(
            Enums.CardProvider.VISA, "Visa",
            Enums.CardProvider.MASTERCARD, "MasterCard",
            Enums.CardProvider.TROY, "Troy"
    );

    /**
     * Constructs the mapper with transaction type, secure type, and currency mappings.
     *
     * @param crypt hash implementation
     */
    public KuveytPosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "Sale");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "SaleReversal");
        txTypeMappings.put(Enums.TransactionType.STATUS, "GetMerchantOrderDetail");
        txTypeMappings.put(Enums.TransactionType.REFUND, "DrawBack");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "PartialDrawback");

        secureTypeMappings.put(Enums.PaymentModel.THREE_D_SECURE, "3");
        secureTypeMappings.put(Enums.PaymentModel.NON_SECURE, "0");

    }

    /**
     * {@inheritDoc}
     *
     * <p>KuveytPos 3D form data is built from the bank's enrollment check XML response.
     * This method returns the enrollment check request fields; the gateway sends them to the bank
     * and extracts the 3D redirect form from the HTML/XML response.</p>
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
        return new ThreeDFormData(gatewayUrl, new java.util.LinkedHashMap<>());
    }

    /**
     * Builds the enrollment check request sent to the bank to initiate 3D Secure.
     *
     * @param account GatewayConfig account (KuveytPosAccount)
     * @param order   order
     * @param card    credit card
     * @return enrollment check request fields map
     */
    public Map<String, Object> createEnrollmentCheckRequestData(IAccount account, Order order, Card card) {
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("APIVersion", API_VERSION);
        result.put("OkUrl", order.getSuccessUrl() != null ? order.getSuccessUrl() : "");
        result.put("FailUrl", order.getFailUrl() != null ? order.getFailUrl() : "");
        result.put("HashData", "");
        result.put("TransactionType", mapTxType(Enums.TransactionType.PAY_AUTH));
        result.put("TransactionSecurity", secureTypeMappings.getOrDefault(Enums.PaymentModel.THREE_D_SECURE, "3"));
        result.put("InstallmentCount", mapInstallment(order.getInstallment()));
        result.put("Amount", formatAmount(order.getAmount()));
        result.put("DisplayAmount", formatAmount(order.getAmount()));
        result.put("CurrencyCode", mapCurrency(order.getCurrency()));
        result.put("MerchantOrderId", order.getId());
        result.put("TransactionId", "");
        if (card != null) {
            result.put("CardType", mapCardType(card.getProvider()));
            result.put("CardHolderName", card.getHolderName() != null ? card.getHolderName() : "");
            result.put("CardNumber", card.getNumber());
            result.put("CardExpireDateYear", card.getExpiryYear());
            result.put("CardExpireDateMonth", card.getExpiryMonth());
            result.put("CardCVV2", card.getCvv());
        }
        result.put("HashData", crypt.createHash(account, result));
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Builds the provision request sent after 3D callback.</p>
     */
    @Override
    public Map<String, Object> create3DPaymentRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType txType,
            Map<String, String> callbackData
    ) {
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("APIVersion", API_VERSION);
        result.put("OkUrl", order.getSuccessUrl() != null ? order.getSuccessUrl() : "");
        result.put("FailUrl", order.getFailUrl() != null ? order.getFailUrl() : "");
        result.put("HashData", "");
        result.put("TransactionType", mapTxType(txType));
        result.put("TransactionSecurity", secureTypeMappings.getOrDefault(Enums.PaymentModel.THREE_D_SECURE, "3"));
        result.put("InstallmentCount", callbackData.getOrDefault("VPosMessage.InstallmentCount",
                mapInstallment(order.getInstallment())));
        result.put("Amount", callbackData.getOrDefault("VPosMessage.Amount", formatAmount(order.getAmount())));
        result.put("DisplayAmount", callbackData.getOrDefault("VPosMessage.Amount", formatAmount(order.getAmount())));
        result.put("CurrencyCode", callbackData.getOrDefault("VPosMessage.CurrencyCode", mapCurrency(order.getCurrency())));
        result.put("MerchantOrderId", callbackData.getOrDefault("VPosMessage.MerchantOrderId", order.getId()));
        result.put("TransactionId", callbackData.getOrDefault("TransactionId", ""));
        result.put("HashData", crypt.createHash(account, result));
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
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("APIVersion", API_VERSION);
        result.put("OkUrl", "");
        result.put("FailUrl", "");
        result.put("HashData", "");
        result.put("TransactionType", mapTxType(txType));
        result.put("TransactionSecurity", "1");
        result.put("MerchantOrderId", order.getId());
        result.put("Amount", formatAmount(order.getAmount()));
        result.put("DisplayAmount", formatAmount(order.getAmount()));
        result.put("CurrencyCode", mapCurrency(order.getCurrency()));
        result.put("InstallmentCount", mapInstallment(order.getInstallment()));
        result.put("TransactionId", "");
        result.put("CardHolderName", card.getHolderName() != null ? card.getHolderName() : "");
        result.put("CardNumber", card.getNumber());
        result.put("CardExpireDateYear", card.getExpiryYear());
        result.put("CardExpireDateMonth", card.getExpiryMonth());
        result.put("CardCVV2", card.getCvv());
        result.put("HashData", crypt.createHash(account, result));
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support post-auth
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createNonSecurePostAuthPaymentRequestData is not supported for KuveytPos.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("APIVersion", API_VERSION);
        result.put("HashData", "");
        result.put("TransactionType", mapTxType(Enums.TransactionType.STATUS));
        result.put("Amount", "0");
        result.put("CurrencyCode", mapCurrency(order.getCurrency()));
        result.put("MerchantOrderId", order.getId());
        result.put("TransactionId", "");
        result.put("HashData", crypt.createHash(account, result));
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("APIVersion", API_VERSION);
        result.put("HashData", "");
        result.put("TransactionType", mapTxType(Enums.TransactionType.CANCEL));
        result.put("Amount", formatAmount(order.getAmount()));
        result.put("CurrencyCode", mapCurrency(order.getCurrency()));
        result.put("MerchantOrderId", order.getId());
        result.put("TransactionId", "");
        result.put("HashData", crypt.createHash(account, result));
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
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("APIVersion", API_VERSION);
        result.put("HashData", "");
        result.put("TransactionType", mapTxType(refundTxType));
        result.put("Amount", formatAmount(order.getAmount()));
        result.put("CurrencyCode", mapCurrency(order.getCurrency()));
        result.put("MerchantOrderId", order.getId());
        result.put("TransactionId", "");
        result.put("HashData", crypt.createHash(account, result));
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support history queries
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        throw new UnsupportedOperationException("createHistoryRequestData is not supported for KuveytPos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support order history queries
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createOrderHistoryRequestData is not supported for KuveytPos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support custom queries
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        throw new UnsupportedOperationException("createCustomQueryRequestData is not supported for KuveytPos.");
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
     * Builds the account credential fields shared by all API requests.
     *
     * @param account KuveytPos account
     * @return map with {@code MerchantId}, {@code CustomerId}, {@code UserName}
     */
    private Map<String, Object> accountData(KuveytPosAccount account) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("MerchantId", account.getMerchantId());
        data.put("CustomerId", account.getCustomerId());
        data.put("UserName", account.getUsername());
        return data;
    }

    /**
     * Returns the 4-digit zero-padded currency code for Kuveyt Türk API.
     *
     * @param provider card provider (e.g., {@link Enums.CardProvider#VISA})
     * @return zero-padded code (e.g., {@code "0949"} for TRY)
     */
    private String mapCardType(Enums.CardProvider provider) {
        if (provider == null) {
            throw new CardTypeRequiredException("Card provider is required for KuveytPos.");
        }
        String mapped = CARD_TYPE_MAPPING.get(provider);
        if (mapped == null) {
            throw new CardTypeNotSupportedException(provider.name());
        }
        return mapped;
    }

    private String mapCurrency(Enums.Currency currency) {
        return CURRENCY_CODES.getOrDefault(currency, "0" + currency.getNumericCode());
    }

    /**
     * Casts {@link IAccount} to {@link KuveytPosAccount}.
     *
     * @param account account to cast
     * @return KuveytPosAccount
     * @throws IllegalArgumentException if account is not a KuveytPosAccount
     */
    private KuveytPosAccount cast(IAccount account) {
        if (!(account instanceof KuveytPosAccount)) {
            throw new IllegalArgumentException("KuveytPosRequestDataMapper requires a KuveytPosAccount.");
        }
        return (KuveytPosAccount) account;
    }
}
