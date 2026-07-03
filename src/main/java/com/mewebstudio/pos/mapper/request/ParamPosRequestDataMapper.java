package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.ParamPosAccount;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * ParamPosRequestDataMapper.
 *
 * <p>Builds Param (PAYU / Param Yazılım) flat form-encoded request structures.</p>
 *
 * <p>Amounts use European decimal format with dot-thousands and comma-decimal:
 * {@code 1250.50 → "1.250,50"}.</p>
 * <p>Currency codes: TRY→1000, USD→1001, EUR→1002, GBP→1003.</p>
 * <p>Installment maps to {@code "0"} for single payments.</p>
 * <p>All request maps are flat ({@code Map<String,Object>} with string values) for
 * direct serialization via form POST.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class ParamPosRequestDataMapper extends AbstractRequestDataMapper {
    private static final Map<Enums.Currency, String> CURRENCY_CODES = Map.of(
            Enums.Currency.TRY, "1000",
            Enums.Currency.USD, "1001",
            Enums.Currency.EUR, "1002",
            Enums.Currency.GBP, "1003"
    );

    /**
     * Constructs the mapper with transaction type mappings.
     *
     * @param crypt hash implementation
     */
    public ParamPosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "Auth");
        txTypeMappings.put(Enums.TransactionType.PAY_PRE_AUTH, "PreAuth");
        txTypeMappings.put(Enums.TransactionType.PAY_POST_AUTH, "PostAuth");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "Iptal");
        txTypeMappings.put(Enums.TransactionType.REFUND, "Iade");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "Iade");
        txTypeMappings.put(Enums.TransactionType.STATUS, "Durum");

        secureTypeMappings.put(Enums.PaymentModel.THREE_D_SECURE, "3d");
        secureTypeMappings.put(Enums.PaymentModel.NON_SECURE, "ns");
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
        ParamPosAccount param = cast(account);

        Map<String, String> inputs = new LinkedHashMap<>(credentialData(param));
        inputs.put("ISLEM_TIPI", mapTxType(txType));
        inputs.put("SIPARIS_ID", order.getId());
        inputs.put("TUTAR", formatAmount(order.getAmount()));
        inputs.put("DOVIZ_KOD", mapCurrency(order.getCurrency()));
        inputs.put("TAKSIT", mapInstallment(order.getInstallment()));
        inputs.put("HATA_URL", order.getFailUrl());
        inputs.put("OKUrl", order.getSuccessUrl());

        if (card != null) {
            inputs.put("KK_NO", card.getNumber());
            inputs.put("KK_AY", card.getExpiryMonth());
            inputs.put("KK_YIL", card.getExpiryYear());
            inputs.put("KK_CVV2", card.getCvv());
            inputs.put("KK_SAHIBI", card.getHolderName() != null ? card.getHolderName() : "");
        }

        inputs.put("HASH", crypt.create3DHash(account, inputs));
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
        ParamPosAccount param = cast(account);
        Map<String, String> hashData = new LinkedHashMap<>(credentialData(param));
        hashData.put("ISLEM_TIPI", mapTxType(txType));
        hashData.put("SIPARIS_ID", order.getId());
        hashData.put("TUTAR", formatAmount(order.getAmount()));
        hashData.put("DOVIZ_KOD", mapCurrency(order.getCurrency()));
        hashData.put("TAKSIT", mapInstallment(order.getInstallment()));
        hashData.put("HATA_URL", order.getFailUrl() != null ? order.getFailUrl() : "");
        hashData.put("OKUrl", order.getSuccessUrl() != null ? order.getSuccessUrl() : "");
        hashData.put("UCD_MD", callbackData.getOrDefault("UCD_MD", ""));
        hashData.put("UCD_ISLEM_NO", callbackData.getOrDefault("UCD_ISLEM_NO", ""));
        Map<String, Object> data = new LinkedHashMap<>(hashData);
        data.put("HASH", crypt.create3DHash(account, hashData));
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
        ParamPosAccount param = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(credentialData(param));
        data.put("ISLEM_TIPI", mapTxType(txType));
        data.put("KK_NO", card.getNumber());
        data.put("KK_AY", card.getExpiryMonth());
        data.put("KK_YIL", card.getExpiryYear());
        data.put("KK_CVV2", card.getCvv());
        data.put("TUTAR", formatAmount(order.getAmount()));
        data.put("DOVIZ_KOD", mapCurrency(order.getCurrency()));
        data.put("SIPARIS_ID", order.getId());
        data.put("TAKSIT", mapInstallment(order.getInstallment()));
        data.put("HATA_URL", "");
        data.put("OKUrl", "");
        data.put("HASH", crypt.createHash(account, data));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        ParamPosAccount param = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(credentialData(param));
        data.put("ISLEM_TIPI", mapTxType(Enums.TransactionType.PAY_POST_AUTH));
        data.put("SIPARIS_ID", order.getId());
        data.put("DURUM", "SATIS");
        data.put("TAHSILAT_TUTARI", formatAmount(order.getAmount()));
        data.put("HASH", crypt.createHash(account, data));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        ParamPosAccount param = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(credentialData(param));
        data.put("ISLEM_TIPI", mapTxType(Enums.TransactionType.STATUS));
        data.put("SIPARIS_ID", order.getId());
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        ParamPosAccount param = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(credentialData(param));
        data.put("ISLEM_TIPI", mapTxType(Enums.TransactionType.CANCEL));
        data.put("SIPARIS_ID", order.getId());
        data.put("TUTAR", formatAmount(order.getAmount()));
        data.put("HASH", crypt.createHash(account, data));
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
        ParamPosAccount param = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(credentialData(param));
        data.put("ISLEM_TIPI", mapTxType(refundTxType));
        data.put("SIPARIS_ID", order.getId());
        data.put("TUTAR", formatAmount(order.getAmount()));
        data.put("HASH", crypt.createHash(account, data));
        return data;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Expects {@code data} to contain {@code start_date} and {@code end_date}.</p>
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        ParamPosAccount param = cast(account);
        Map<String, Object> result = new LinkedHashMap<>(credentialData(param));
        result.put("ISLEM_TIPI", mapTxType(Enums.TransactionType.STATUS));
        result.put("TARIH_BAS", data.getOrDefault("start_date", "").toString());
        result.put("TARIH_SON", data.getOrDefault("end_date", "").toString());
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException ParamPos does not support order history queries
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createOrderHistoryRequestData is not supported for ParamPos.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        Map<String, Object> data = new LinkedHashMap<>(credentialData(cast(account)));
        data.putAll(requestData);
        return data;
    }

    /**
     * Overrides base: formats amount as European decimal string (dot-thousands, comma-decimal).
     * Example: 1250.50 → {@code "1.250,50"}.
     *
     * @param amount payment amount
     * @return European-formatted amount string
     */
    @Override
    protected String formatAmount(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        DecimalFormat fmt = new DecimalFormat("#,##0.00", symbols);
        return fmt.format(amount);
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
     * Returns the Param-specific currency code.
     *
     * @param currency normalized currency
     * @return Param currency code (e.g., {@code "1000"} for TRY)
     */
    private String mapCurrency(Enums.Currency currency) {
        return CURRENCY_CODES.getOrDefault(currency, currency.getNumericCode());
    }

    /**
     * Builds the credential fields shared by all form-encoded API requests.
     *
     * @param account ParamPos account
     * @return map with {@code CLIENT_CODE}, {@code CLIENT_USERNAME}, {@code CLIENT_PASSWORD}, {@code GUID}
     */
    private Map<String, String> credentialData(ParamPosAccount account) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("CLIENT_CODE", account.getClientId());
        data.put("CLIENT_USERNAME", account.getUsername());
        data.put("CLIENT_PASSWORD", account.getPassword());
        data.put("GUID", account.getSecretKey() != null ? account.getSecretKey() : "");
        return data;
    }

    /**
     * Casts {@link IAccount} to {@link ParamPosAccount}.
     *
     * @param account account to cast
     * @return ParamPosAccount
     * @throws IllegalArgumentException if account is not a ParamPosAccount
     */
    private ParamPosAccount cast(IAccount account) {
        if (!(account instanceof ParamPosAccount)) {
            throw new IllegalArgumentException("ParamPosRequestDataMapper requires a ParamPosAccount.");
        }
        return (ParamPosAccount) account;
    }
}
