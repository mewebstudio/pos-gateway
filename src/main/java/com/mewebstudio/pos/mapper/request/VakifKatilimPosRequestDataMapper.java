package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.KuveytPosAccount;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * VakifKatilimPosRequestDataMapper.
 *
 * <p>Builds Vakıf Katılım Virtual POS XML API request structures.</p>
 *
 * <p>Uses {@link KuveytPosAccount} for credentials.</p>
 * <p>Amount is sent as integer (kuruş): 100.00 TRY → 10000.</p>
 * <p>Installment maps to {@code "0"} for single payments.</p>
 * <p>Currency codes are 4-digit zero-padded ISO 4217 numeric codes.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class VakifKatilimPosRequestDataMapper extends AbstractRequestDataMapper {
    private static final String API_VERSION = "1.0.0";

    private static final Map<Enums.Currency, String> CURRENCY_CODES = Map.of(
            Enums.Currency.TRY, "0949",
            Enums.Currency.USD, "0840",
            Enums.Currency.EUR, "0978",
            Enums.Currency.GBP, "0826",
            Enums.Currency.JPY, "0392",
            Enums.Currency.RUB, "0810"
    );

    /**
     * Constructs the mapper with secure type mappings.
     *
     * @param crypt hash implementation
     */
    public VakifKatilimPosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        secureTypeMappings.put(Enums.PaymentModel.THREE_D_SECURE, "3");
        secureTypeMappings.put(Enums.PaymentModel.NON_SECURE, "5");
    }

    /**
     * {@inheritDoc}
     *
     * <p>3D form data for VakifKatilim is built from the bank's enrollment check response.
     * For 3D Secure model, inputs come from the bank HTML. For 3D Host, inputs are built here.</p>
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
        KuveytPosAccount kuveyt = cast(account);

        if (model == Enums.PaymentModel.THREE_D_HOST) {
            Map<String, String> inputs = new LinkedHashMap<>();
            inputs.put("UserName", kuveyt.getUsername());
            inputs.put("HashPassword", crypt.createHash(account, Map.of("storeKey", kuveyt.getStoreKey() != null ? kuveyt.getStoreKey() : "")));
            inputs.put("MerchantId", kuveyt.getMerchantId());
            inputs.put("MerchantOrderId", order.getId());
            inputs.put("Amount", formatAmount(order.getAmount()));
            inputs.put("FECCurrencyCode", mapCurrency(order.getCurrency()));
            inputs.put("OkUrl", order.getSuccessUrl());
            inputs.put("FailUrl", order.getFailUrl());
            inputs.put("PaymentType", "1");
            return new ThreeDFormData(gatewayUrl, inputs);
        }

        return new ThreeDFormData(gatewayUrl, new LinkedHashMap<>());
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
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> additionalData = new LinkedHashMap<>();
        Map<String, Object> additionalDataList = new LinkedHashMap<>();
        Map<String, Object> additionalDataItem = new LinkedHashMap<>();
        additionalDataItem.put("Key", "MD");
        additionalDataItem.put("Data", callbackData.getOrDefault("MD", ""));
        additionalDataList.put("VPosAdditionalData", additionalDataItem);
        additionalData.put("AdditionalDataList", additionalDataList);

        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("OkUrl", order.getSuccessUrl());
        result.put("FailUrl", order.getFailUrl());
        result.put("HashData", "");
        result.put("APIVersion", API_VERSION);
        result.put("AdditionalData", additionalData);
        result.put("InstallmentCount", mapInstallment(order.getInstallment()));
        result.put("Amount", formatAmount(order.getAmount()));
        result.put("MerchantOrderId", callbackData.getOrDefault("MerchantOrderId", order.getId()));
        result.put("TransactionSecurity", secureTypeMappings.getOrDefault(Enums.PaymentModel.THREE_D_SECURE, "3"));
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
        result.put("HashPassword", crypt.createHash(account, Map.of("storeKey", kuveyt.getStoreKey() != null ? kuveyt.getStoreKey() : "")));
        result.put("MerchantOrderId", order.getId());
        result.put("InstallmentCount", mapInstallment(order.getInstallment()));
        result.put("Amount", formatAmount(order.getAmount()));
        result.put("FECCurrencyCode", mapCurrency(order.getCurrency()));
        result.put("CurrencyCode", mapCurrency(order.getCurrency()));
        result.put("TransactionSecurity", secureTypeMappings.getOrDefault(Enums.PaymentModel.NON_SECURE, "5"));
        result.put("CardNumber", card.getNumber());
        result.put("CardExpireDateYear", card.getExpiryYear());
        result.put("CardExpireDateMonth", card.getExpiryMonth());
        result.put("CardCVV2", card.getCvv());
        result.put("CardHolderName", card.getHolderName() != null ? card.getHolderName() : "");
        result.put("HashData", crypt.createHash(account, result));
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("HashPassword", crypt.createHash(account, Map.of("storeKey", kuveyt.getStoreKey() != null ? kuveyt.getStoreKey() : "")));
        result.put("MerchantOrderId", order.getId());
        result.put("OrderId", order.getGroupId() != null ? order.getGroupId() : "");
        result.put("CustomerIPAddress", order.getIp() != null ? order.getIp() : "");
        result.put("HashData", crypt.createHash(account, result));
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("MerchantOrderId", order.getId());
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
        result.put("HashPassword", crypt.createHash(account, Map.of("storeKey", kuveyt.getStoreKey() != null ? kuveyt.getStoreKey() : "")));
        result.put("MerchantOrderId", order.getId());
        result.put("OrderId", order.getGroupId() != null ? order.getGroupId() : "");
        result.put("PaymentType", "1");
        if (order.getAmount() != null) {
            result.put("Amount", formatAmount(order.getAmount()));
        }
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
        result.put("HashPassword", crypt.createHash(account, Map.of("storeKey", kuveyt.getStoreKey() != null ? kuveyt.getStoreKey() : "")));
        result.put("MerchantOrderId", order.getId());
        result.put("OrderId", order.getGroupId() != null ? order.getGroupId() : "");
        result.put("HashData", crypt.createHash(account, result));
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Expects {@code data} to contain {@code start_date} and {@code end_date} (ISO-8601 date strings),
     * optionally {@code page} (default 1) and {@code page_size} (default 10).</p>
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        KuveytPosAccount kuveyt = cast(account);
        int page = data.containsKey("page") ? (int) data.get("page") : 1;
        int pageSize = data.containsKey("page_size") ? (int) data.get("page_size") : 10;
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("StartDate", data.getOrDefault("start_date", LocalDate.now().minusDays(90)).toString());
        result.put("EndDate", data.getOrDefault("end_date", LocalDate.now()).toString());
        result.put("LowerLimit", (page - 1) * pageSize);
        result.put("UpperLimit", pageSize);
        result.put("ProvNumber", null);
        result.put("OrderStatus", null);
        result.put("TranResult", null);
        result.put("OrderNo", null);
        result.put("HashData", crypt.createHash(account, result));
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Expects {@code order} to contain {@code start_date}, {@code end_date} (ISO-8601 strings),
     * and optionally {@code auth_code}.</p>
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("StartDate", LocalDate.now().minusDays(30).toString());
        result.put("EndDate", LocalDate.now().toString());
        result.put("LowerLimit", 0);
        result.put("UpperLimit", 100);
        result.put("ProvNumber", null);
        result.put("OrderStatus", null);
        result.put("TranResult", null);
        result.put("OrderNo", null);
        result.put("HashData", crypt.createHash(account, result));
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        KuveytPosAccount kuveyt = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(accountData(kuveyt));
        result.put("APIVersion", API_VERSION);
        result.put("HashPassword", crypt.createHash(account, Map.of("storeKey", kuveyt.getStoreKey() != null ? kuveyt.getStoreKey() : "")));
        result.putAll(requestData);
        if (!result.containsKey("HashData")) {
            result.put("HashData", crypt.createHash(account, result));
        }
        return result;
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
     * Returns the 4-digit zero-padded currency code for Vakıf Katılım API.
     *
     * @param currency normalized currency
     * @return zero-padded code (e.g., {@code "0949"} for TRY)
     */
    private String mapCurrency(Enums.Currency currency) {
        return CURRENCY_CODES.getOrDefault(currency, "0" + currency.getNumericCode());
    }

    /**
     * Builds the account credential fields shared by all API requests.
     *
     * @param account KuveytPos account
     * @return map with {@code MerchantId}, {@code CustomerId}, {@code UserName}, {@code SubMerchantId}
     */
    private Map<String, Object> accountData(KuveytPosAccount account) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("MerchantId", account.getMerchantId());
        data.put("CustomerId", account.getCustomerId());
        data.put("UserName", account.getUsername());
        data.put("SubMerchantId", account.getSubMerchantId() != null ? account.getSubMerchantId() : "0");
        return data;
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
            throw new IllegalArgumentException("VakifKatilimPosRequestDataMapper requires a KuveytPosAccount.");
        }
        return (KuveytPosAccount) account;
    }
}
