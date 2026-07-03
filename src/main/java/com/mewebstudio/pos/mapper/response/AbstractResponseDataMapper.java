package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AbstractResponseDataMapper.
 *
 * <p>Base class for all response data mapper implementations. Provides:</p>
 * <ul>
 *   <li>Normalized status constants ({@link #TX_APPROVED}, {@link #TX_DECLINED})</li>
 *   <li>Default success code ({@link #PROCEDURE_SUCCESS_CODE})</li>
 *   <li>Default response template builders for payment, status, and history responses</li>
 *   <li>Utility helpers: amount formatting, installment parsing, null-safe access, empty-string normalization</li>
 * </ul>
 *
 * <p>All response keys use snake_case naming.</p>
 *
 * <p>Subclasses must implement all methods from {@link IResponseDataMapper}
 * and may override {@link #getProcReturnCode}, {@link #formatAmount}, and {@link #mapInstallment}
 * for gateway-specific behavior.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see IResponseDataMapper
 */
public abstract class AbstractResponseDataMapper implements IResponseDataMapper {
    /**
     * Normalized value for a successful response.
     */
    public static final String TX_APPROVED = "approved";

    /**
     * Normalized value for a declined/failed response.
     */
    public static final String TX_DECLINED = "declined";

    /**
     * Default bank return code indicating success. Subclasses may override.
     */
    public static final String PROCEDURE_SUCCESS_CODE = "00";

    protected final Logger logger = LoggerFactory.getLogger(getClass());

    /**
     * Bank-specific proc-return-code → human-readable label map.
     */
    protected Map<String, String> codes = new LinkedHashMap<>();

    /**
     * Constructs the base mapper. Subclasses populate {@link #codes} in their own constructors.
     */
    protected AbstractResponseDataMapper() {
    }

    /**
     * Returns the default normalized payment response template populated with null/declined values.
     *
     * @param txType       the transaction type executed
     * @param paymentModel the payment model used
     * @return mutable template map with snake_case keys
     */
    protected Map<String, Object> getDefaultPaymentResponse(Enums.TransactionType txType, Enums.PaymentModel paymentModel) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("order_id", null);
        r.put("transaction_id", null);
        r.put("transaction_time", null);
        r.put("transaction_type", txType != null ? txType.getValue() : null);
        r.put("installment_count", null);
        r.put("currency", null);
        r.put("amount", null);
        r.put("payment_model", paymentModel != null ? paymentModel.getValue() : null);
        r.put("auth_code", null);
        r.put("ref_ret_num", null);
        r.put("batch_num", null);
        r.put("proc_return_code", null);
        r.put("status", TX_DECLINED);
        r.put("status_detail", null);
        r.put("error_code", null);
        r.put("error_message", null);
        r.put("all", null);
        return r;
    }

    /**
     * Returns the default normalized status-query response template, pre-filled with raw data.
     *
     * @param rawData the raw bank response to store in {@code all}
     * @return mutable template map with snake_case keys
     */
    protected Map<String, Object> getDefaultStatusResponse(Map<String, Object> rawData) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("order_id", null);
        r.put("auth_code", null);
        r.put("proc_return_code", null);
        r.put("transaction_id", null);
        r.put("transaction_time", null);
        r.put("capture_time", null);
        r.put("error_message", null);
        r.put("ref_ret_num", null);
        r.put("order_status", null);
        r.put("transaction_type", null);
        r.put("first_amount", null);
        r.put("capture_amount", null);
        r.put("status", TX_DECLINED);
        r.put("error_code", null);
        r.put("status_detail", null);
        r.put("capture", null);
        r.put("currency", null);
        r.put("masked_number", null);
        r.put("refund_amount", null);
        r.put("installment_count", null);
        r.put("refund_time", null);
        r.put("cancel_time", null);
        r.put("all", rawData);
        return r;
    }

    /**
     * Returns the default normalized order-history transaction template.
     *
     * @return mutable template map with snake_case keys
     */
    protected Map<String, Object> getDefaultOrderHistoryTxResponse() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("auth_code", null);
        r.put("proc_return_code", null);
        r.put("transaction_id", null);
        r.put("transaction_time", null);
        r.put("capture_time", null);
        r.put("error_message", null);
        r.put("ref_ret_num", null);
        r.put("order_status", null);
        r.put("transaction_type", null);
        r.put("first_amount", null);
        r.put("capture_amount", null);
        r.put("status", TX_DECLINED);
        r.put("error_code", null);
        r.put("status_detail", null);
        r.put("capture", null);
        r.put("currency", null);
        r.put("masked_number", null);
        return r;
    }

    /**
     * Looks up the human-readable status detail for a proc-return-code.
     *
     * @param procReturnCode bank return code
     * @return label string, or {@code null} if not in the codes map
     */
    protected String getStatusDetail(String procReturnCode) {
        return procReturnCode != null ? codes.get(procReturnCode) : null;
    }

    /**
     * Extracts the procedure return code from a raw response map.
     *
     * <p>Default implementation looks for the key {@code "ProcReturnCode"}.
     * Subclasses override this to use the gateway-specific key.</p>
     *
     * @param rawData the raw bank response
     * @return proc-return-code string, or {@code null}
     */
    protected String getProcReturnCode(Map<String, Object> rawData) {
        return safeStr(rawData, "ProcReturnCode");
    }

    /**
     * Parses a bank amount string to a {@code double}.
     *
     * <p>Default implementation: {@code "1000.01"} → {@code 1000.01}.
     * Subclasses may override for gateway-specific formats.</p>
     *
     * @param amount raw amount string from the bank
     * @return parsed amount, or {@code 0.0} if null/blank
     */
    protected double formatAmount(String amount) {
        if (amount == null || amount.isBlank()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(amount.replace(",", "."));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * Parses a bank installment string to an {@code int}.
     *
     * @param installment raw installment string from the bank
     * @return installment count, or {@code 0} if null/blank/non-numeric
     */
    protected int mapInstallment(String installment) {
        if (installment == null || installment.isBlank()) {
            return 0;
        }
        try {
            int v = Integer.parseInt(installment.trim());
            return (v <= 1) ? 0 : v;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Merges two maps, preferring non-null values from {@code override} over {@code base}.
     *
     * @param base     the base template map
     * @param override the override map
     * @return new merged map
     */
    protected Map<String, Object> mergePreferNonNull(Map<String, Object> base, Map<String, Object> override) {
        Map<String, Object> result = new LinkedHashMap<>(base);
        for (Map.Entry<String, Object> entry : override.entrySet()) {
            if (entry.getValue() != null || !result.containsKey(entry.getKey())) {
                result.put(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    /**
     * Recursively replaces empty strings with {@code null} in a raw response map.
     *
     * @param data the raw map to normalize
     * @return new map with empty strings replaced by {@code null}
     */
    @SuppressWarnings("unchecked")
    protected Map<String, Object> emptyStringsToNull(Map<String, Object> data) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof String s) {
                String trimmed = s.trim();
                result.put(entry.getKey(), trimmed.isEmpty() ? null : trimmed);
            } else if (value instanceof Map) {
                result.put(entry.getKey(), emptyStringsToNull((Map<String, Object>) value));
            } else {
                result.put(entry.getKey(), value);
            }
        }
        return result;
    }

    /**
     * Returns the string value at {@code key} from {@code map}, or {@code null} if absent.
     *
     * @param map the source map
     * @param key the key to look up
     * @return string value or {@code null}
     */
    protected String safeStr(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        Object v = map.get(key);
        return v != null ? v.toString() : null;
    }

    /**
     * Returns the value at {@code key} cast to {@code Map<String, Object>}, or {@code null}.
     *
     * @param map the source map
     * @param key the key to look up
     * @return nested map or {@code null}
     */
    @SuppressWarnings("unchecked")
    protected Map<String, Object> safeMap(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        Object v = map.get(key);
        return v instanceof Map ? (Map<String, Object>) v : null;
    }

    /**
     * Returns the string representation of the 3D transaction security level.
     *
     * @param mdStatus MD status string
     * @return human-readable security level label
     */
    protected String mapResponseTransactionSecurity(String mdStatus) {
        if ("1".equals(mdStatus)) {
            return "Full 3D Secure";
        }
        if ("2".equals(mdStatus) || "3".equals(mdStatus) || "4".equals(mdStatus)) {
            return "Half 3D Secure";
        }
        return "MPI fallback";
    }

    /**
     * {@inheritDoc}
     *
     * <p>Default: returns {@code true} when {@code mdStatus} equals {@code "1"}.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return "1".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Default: returns the value of the {@code "mdStatus"} key in the callback data.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return raw3DAuthData != null ? raw3DAuthData.get("mdStatus") : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Default implementation returns an empty/declined template.
     * Subclasses should override to provide gateway-specific normalization.</p>
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        return getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Default: delegates to {@link #map3DPayResponseData} with payment_model set to THREE_D_HOST.</p>
     */
    @Override
    public Map<String, Object> map3DHostResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        Map<String, Object> result = map3DPayResponseData(raw3DAuthData, txType, order);
        result.put("payment_model", Enums.PaymentModel.THREE_D_HOST.getValue());
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Default throws {@link UnsupportedOperationException}.
     * Gateways that support history queries must override.</p>
     *
     * @throws UnsupportedOperationException always
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapHistoryResponse is not implemented for this gateway.");
    }

    /**
     * Maps an ISO 4217 numeric currency code to the corresponding alpha code.
     *
     * <p>E.g., {@code "0949"} or {@code "949"} → {@code "TRY"}.</p>
     *
     * @param numericCode numeric code string (with or without leading zeros)
     * @return alpha code, or the original input if not recognized
     */
    protected String mapCurrencyByNumericCode(String numericCode) {
        if (numericCode == null) {
            return null;
        }
        String padded = numericCode.length() < 4
                ? "0".repeat(4 - numericCode.length()) + numericCode
                : numericCode;
        for (Enums.Currency c : Enums.Currency.values()) {
            if (c.getNumericCode().equals(padded)) {
                return c.getCode();
            }
        }
        return numericCode;
    }

    /**
     * Maps a raw currency code (including aliases) to the normalized ISO alpha code.
     *
     * <p>Handles Turkish aliases: {@code "TL"} and {@code "TRL"} → {@code "TRY"}.</p>
     *
     * @param code raw code from bank
     * @return normalized alpha code, or the original if unrecognized
     */
    protected String mapCurrencyAlphaCode(String code) {
        if (code == null) {
            return null;
        }
        if ("TL".equalsIgnoreCase(code) || "TRL".equalsIgnoreCase(code)) {
            return "TRY";
        }
        try {
            return Enums.Currency.fromCode(code).getCode();
        } catch (IllegalArgumentException e) {
            return code;
        }
    }

    /**
     * Resolves a {@link Enums.PaymentModel} from a raw secure-type string.
     *
     * <p>Tries matching by {@link Enums.PaymentModel#getValue()} then by common aliases.</p>
     *
     * @param secureType raw secure type string from bank callback or response
     * @return matching PaymentModel, or {@code null} if unrecognized
     */
    protected Enums.PaymentModel resolvePaymentModel(String secureType) {
        if (secureType == null) {
            return null;
        }
        for (Enums.PaymentModel m : Enums.PaymentModel.values()) {
            if (m.getValue().equalsIgnoreCase(secureType)) {
                return m;
            }
        }
        return switch (secureType.toUpperCase()) {
            case "3D" -> Enums.PaymentModel.THREE_D_SECURE;
            case "NONSECURE", "NON_SECURE" -> Enums.PaymentModel.NON_SECURE;
            case "3D_PAY" -> Enums.PaymentModel.THREE_D_PAY;
            case "3D_HOST" -> Enums.PaymentModel.THREE_D_HOST;
            default -> null;
        };
    }

    /**
     * Returns the integer value of a string, or {@code 0} on failure.
     *
     * @param s input string
     * @return parsed int or 0
     */
    protected int parseIntSafe(String s) {
        if (s == null || s.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Returns {@code null} for blank/empty strings; otherwise the trimmed value.
     *
     * @param s input string
     * @return null if blank, trimmed string otherwise
     */
    protected String nullIfBlank(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
