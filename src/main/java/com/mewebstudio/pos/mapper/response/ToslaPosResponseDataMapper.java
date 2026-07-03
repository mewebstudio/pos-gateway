package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ToslaPosResponseDataMapper.
 *
 * <p>Normalizes Tosla (ACTBank) Virtual POS API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "00"} in {@code BankResponseCode}</li>
 *   <li>Cancel/refund success: checked via integer {@code Code == 0} in the raw response</li>
 *   <li>is3dAuthSuccess: checks {@code "1"}</li>
 *   <li>extractMdStatus: reads {@code MdStatus}</li>
 *   <li>mapHistoryResponse throws {@link UnsupportedOperationException}</li>
 *   <li>map3DPaymentData throws {@link UnsupportedOperationException}</li>
 *   <li>map3DHostResponseData delegates to map3DPayResponseData with THREE_D_HOST model</li>
 *   <li>Amount format: float / 100 (e.g., {@code "100001"} → {@code 1000.01})</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class ToslaPosResponseDataMapper extends AbstractResponseDataMapper {
    private static final Map<Integer, Enums.PaymentStatus> ORDER_STATUS_MAPPINGS = Map.of(
            0, Enums.PaymentStatus.ERROR,
            1, Enums.PaymentStatus.PAYMENT_COMPLETED,
            2, Enums.PaymentStatus.CANCELED,
            3, Enums.PaymentStatus.PARTIALLY_REFUNDED,
            4, Enums.PaymentStatus.FULLY_REFUNDED,
            5, Enums.PaymentStatus.PRE_AUTH_COMPLETED
    );

    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public ToslaPosResponseDataMapper() {
        codes.put(PROCEDURE_SUCCESS_CODE, TX_APPROVED);
        codes.put("0", TX_APPROVED);
        codes.put("101", "transaction_not_found");
        codes.put("998", "invalid_transaction");
        codes.put("999", "general_error");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        logger.debug("Tosla: mapping payment response");
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawData == null || rawData.isEmpty()) {
            return defaultResponse;
        }
        rawData = emptyStringsToNull(rawData);

        String procReturnCode = getProcReturnCode(rawData);
        String errorCode = safeStr(rawData, "Code");
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("order_id", safeStr(rawData, "OrderId"));
        mapped.put("currency", order != null ? order.getCurrency().getCode() : null);
        mapped.put("amount", order != null ? order.getAmount().doubleValue() : null);
        mapped.put("transaction_id", safeStr(rawData, "TransactionId"));
        mapped.put("transaction_time", TX_APPROVED.equals(status) ? "now" : null);
        mapped.put("transaction_type", null);
        mapped.put("ref_ret_num", safeStr(rawData, "HostReferenceNumber"));
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("status_detail", getStatusDetail(errorCode));
        mapped.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        mapped.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(rawData, "Message"));
        mapped.put("all", rawData);

        return mergePreferNonNull(defaultResponse, mapped);
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException Tosla does not support 3D Secure provisioning
     */
    @Override
    public Map<String, Object> map3DPaymentData(
            Map<String, String> raw3DAuthData,
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DPaymentData is not implemented for Tosla.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> map3DPayResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        Map<String, Object> raw3D = emptyStringsToNull(toObjectMap(raw3DAuthData));
        String procReturnCode = safeStr(raw3D, "BankResponseCode");
        String mdStatus = extractMdStatus(raw3DAuthData);
        Integer requestStatus = safeInt(raw3D, "RequestStatus");
        Enums.PaymentStatus transactionStatus = requestStatus != null ? ORDER_STATUS_MAPPINGS.get(requestStatus) : null;

        String status = TX_DECLINED;
        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode)
                && transactionStatus == Enums.PaymentStatus.PAYMENT_COMPLETED
                && is3dAuthSuccess(mdStatus)) {
            status = TX_APPROVED;
        }

        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_PAY);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("order_id", safeStr(raw3D, "OrderId"));
        response.put("transaction_type", null);
        response.put("transaction_security", mdStatus != null ? mapResponseTransactionSecurity(mdStatus) : null);
        response.put("currency", order != null ? order.getCurrency().getCode() : null);
        response.put("amount", order != null ? order.getAmount().doubleValue() : null);
        response.put("md_status", mdStatus);
        response.put("status", status);
        response.put("proc_return_code", procReturnCode);
        response.put("tx_status", transactionStatus != null ? transactionStatus.getValue() : null);
        response.put("md_error_message", null);
        response.put("all", raw3DAuthData);

        if (!TX_APPROVED.equals(status)) {
            response.put("error_message", safeStr(raw3D, "BankResponseMessage"));
            response.put("error_code", procReturnCode);
        } else {
            response.put("transaction_time", "now");
        }

        return mergePreferNonNull(defaultResponse, response);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Delegates to {@link #map3DPayResponseData} with THREE_D_HOST model.</p>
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
     */
    @Override
    public Map<String, Object> mapRefundResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        Integer errorCode = safeInt(rawData, "Code");
        String status = (errorCode != null && errorCode == 0) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", safeStr(rawData, "OrderId"));
        result.put("auth_code", safeStr(rawData, "AuthCode"));
        result.put("ref_ret_num", safeStr(rawData, "HostReferenceNumber"));
        result.put("proc_return_code", procReturnCode);
        result.put("transaction_id", safeStr(rawData, "TransactionId"));
        result.put("error_code", TX_DECLINED.equals(status) ? (errorCode != null ? errorCode.toString() : null) : null);
        result.put("error_message", TX_DECLINED.equals(status) ? safeStr(rawData, "Message") : null);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(errorCode != null ? errorCode.toString() : null));
        result.put("all", rawData);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapCancelResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        Integer errorCode = safeInt(rawData, "Code");
        String status = (errorCode != null && errorCode == 0) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", safeStr(rawData, "OrderId"));
        result.put("auth_code", safeStr(rawData, "AuthCode"));
        result.put("ref_ret_num", safeStr(rawData, "HostReferenceNumber"));
        result.put("proc_return_code", procReturnCode);
        result.put("transaction_id", safeStr(rawData, "TransactionId"));
        result.put("error_code", TX_DECLINED.equals(status) ? (errorCode != null ? errorCode.toString() : null) : null);
        result.put("error_message", TX_DECLINED.equals(status) ? safeStr(rawData, "Message") : null);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(errorCode != null ? errorCode.toString() : null));
        result.put("all", rawData);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapStatusResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        Integer errorCode = safeInt(rawData, "Code");
        String status = (errorCode != null && errorCode == 0) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> defaultResponse = getDefaultStatusResponse(rawData);
        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("order_id", safeStr(rawData, "OrderId"));
        defaultResponse.put("auth_code", safeStr(rawData, "AuthCode"));

        String txIdStr = safeStr(rawData, "TransactionId");
        Integer txId = txIdStr != null ? parseIntSafe(txIdStr) : null;
        defaultResponse.put("transaction_id", txId != null && txId > 0 ? txIdStr : null);

        defaultResponse.put("masked_number", safeStr(rawData, "CardNo"));

        Integer requestStatus = safeInt(rawData, "RequestStatus");
        Enums.PaymentStatus orderStatus = requestStatus != null ? ORDER_STATUS_MAPPINGS.get(requestStatus) : null;
        defaultResponse.put("order_status", orderStatus != null ? orderStatus.getValue() : safeStr(rawData, "RequestStatus"));

        String txTypeMapped = safeStr(rawData, "TransactionType");
        defaultResponse.put("transaction_type", txTypeMapped);

        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", getStatusDetail(errorCode != null ? errorCode.toString() : null));

        boolean isPaymentTx = Enums.TransactionType.PAY_AUTH.getValue().equals(txTypeMapped)
                || Enums.TransactionType.PAY_POST_AUTH.getValue().equals(txTypeMapped)
                || Enums.TransactionType.PAY_PRE_AUTH.getValue().equals(txTypeMapped);

        if (TX_APPROVED.equals(status)) {
            defaultResponse.put("installment_count", safeStr(rawData, "InstallmentCount"));
            Integer currencyInt = safeInt(rawData, "Currency");
            if (currencyInt != null && currencyInt > 0) {
                defaultResponse.put("currency", mapCurrencyByNumericCode(currencyInt.toString()));
                defaultResponse.put("transaction_time", safeStr(rawData, "CreateDate"));
                String amountStr = safeStr(rawData, "Amount");
                defaultResponse.put("first_amount", amountStr != null ? formatAmount(amountStr) : null);
            }
            String refundedAmtStr = safeStr(rawData, "RefundedAmount");
            if (refundedAmtStr != null) {
                try {
                    double refundedAmt = Double.parseDouble(refundedAmtStr);
                    if (refundedAmt > 0) {
                        defaultResponse.put("refund_amount", formatAmount(refundedAmtStr));
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && isPaymentTx) {
                defaultResponse.put("capture_amount", defaultResponse.get("first_amount"));
                Object fa = defaultResponse.get("first_amount");
                Object ca = defaultResponse.get("capture_amount");
                boolean capture = fa instanceof Double d1 && ca instanceof Double d2 && d1 <= d2;
                defaultResponse.put("capture", capture);
                defaultResponse.put("capture_time", defaultResponse.get("transaction_time"));
            }
        } else {
            defaultResponse.put("error_message", safeStr(rawData, "BankResponseMessage"));
        }

        return defaultResponse;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        Integer errorCode = safeInt(rawData, "Code");
        String status = (errorCode != null && errorCode == 0) ? TX_APPROVED : TX_DECLINED;

        List<Map<String, Object>> transactions = new ArrayList<>();
        String orderId = null;
        if (TX_APPROVED.equals(status)) {
            Object txsObj = rawData.get("Transactions");
            if (txsObj instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> txMap = (Map<String, Object>) m;
                        Map<String, Object> mapped = mapSingleHistoryResponse(txMap);
                        transactions.add(mapped);
                        orderId = (String) mapped.get("order_id");
                    }
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", orderId);
        result.put("proc_return_code", null);
        result.put("error_code", TX_DECLINED.equals(status) ? (errorCode != null ? errorCode.toString() : null) : null);
        result.put("error_message", TX_DECLINED.equals(status)
                ? firstNonNull(safeStr(rawData, "message"), safeStr(rawData, "Message")) : null);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(errorCode != null ? errorCode.toString() : null));
        result.put("trans_count", TX_APPROVED.equals(status) ? transactions.size() : 0);
        result.put("transactions", transactions);
        result.put("all", rawData);
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException Tosla does not support account-level history
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapHistoryResponse is not implemented for Tosla.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Tosla: checks {@code "1"}.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return "1".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Tosla: reads {@code MdStatus}.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return raw3DAuthData != null ? raw3DAuthData.get("MdStatus") : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Tosla uses {@code BankResponseCode} as the return code field.</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        return safeStr(rawData, "BankResponseCode");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Tosla amount format: float / 100 (e.g., {@code "100001"} → {@code 1000.01}).</p>
     */
    @Override
    protected double formatAmount(String amount) {
        if (amount == null || amount.isBlank()) {
            return 0.0;
        }
        try {
            return Float.parseFloat(amount) / 100.0f;
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * Maps a single history transaction used in mapOrderHistoryResponse.
     *
     * @param rawData raw transaction map
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleHistoryResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        Integer errorCode = safeInt(rawData, "Code");
        String status = (errorCode != null && errorCode == 0) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> tx = getDefaultOrderHistoryTxResponse();
        tx.put("proc_return_code", procReturnCode);
        tx.put("order_id", safeStr(rawData, "OrderId"));
        tx.put("auth_code", safeStr(rawData, "AuthCode"));

        String txIdStr = safeStr(rawData, "TransactionId");
        Integer txId = txIdStr != null ? parseIntSafe(txIdStr) : null;
        tx.put("transaction_id", txId != null && txId > 0 ? txIdStr : null);

        tx.put("masked_number", safeStr(rawData, "CardNo"));

        Integer requestStatus = safeInt(rawData, "RequestStatus");
        Enums.PaymentStatus orderStatus = requestStatus != null ? ORDER_STATUS_MAPPINGS.get(requestStatus) : null;
        tx.put("order_status", orderStatus != null ? orderStatus.getValue() : safeStr(rawData, "RequestStatus"));

        String txTypeMapped = safeStr(rawData, "TransactionType");
        tx.put("transaction_type", txTypeMapped);
        tx.put("status", status);
        tx.put("status_detail", getStatusDetail(errorCode != null ? errorCode.toString() : null));

        boolean isPaymentTx = Enums.TransactionType.PAY_AUTH.getValue().equals(txTypeMapped)
                || Enums.TransactionType.PAY_POST_AUTH.getValue().equals(txTypeMapped)
                || Enums.TransactionType.PAY_PRE_AUTH.getValue().equals(txTypeMapped);

        if (TX_APPROVED.equals(status)) {
            Integer currencyInt = safeInt(rawData, "Currency");
            if (currencyInt != null && currencyInt > 0) {
                tx.put("currency", mapCurrencyByNumericCode(currencyInt.toString()));
                tx.put("transaction_time", safeStr(rawData, "CreateDate"));
                String amountStr = safeStr(rawData, "Amount");
                tx.put("first_amount", amountStr != null ? formatAmount(amountStr) : null);
            }
            if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && isPaymentTx) {
                String merchantComm = safeStr(rawData, "MerchantCommissionAmount");
                String netAmt = safeStr(rawData, "NetAmount");
                if (merchantComm != null && netAmt != null) {
                    try {
                        double captureAmount = (Double.parseDouble(merchantComm) + Double.parseDouble(netAmt));
                        tx.put("capture_amount", formatAmount(String.valueOf(captureAmount)));
                    } catch (NumberFormatException ignored) {
                    }
                }
                Object fa = tx.get("first_amount");
                Object ca = tx.get("capture_amount");
                boolean capture = fa instanceof Double d1 && ca instanceof Double d2 && d1 <= d2;
                tx.put("capture", capture);
                tx.put("capture_time", tx.get("transaction_time"));
            }
        } else {
            tx.put("error_message", safeStr(rawData, "BankResponseMessage"));
        }

        return tx;
    }

    /**
     * Safely reads an integer value at the given key.
     *
     * @param map source map
     * @param key key to look up
     * @return integer value or {@code null}
     */
    private Integer safeInt(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        Object v = map.get(key);
        if (v == null) {
            return null;
        }
        try {
            return Integer.parseInt(v.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Returns the first non-null value from the arguments.
     *
     * @param values candidate values
     * @param <T>    value type
     * @return first non-null or {@code null}
     */
    @SafeVarargs
    private <T> T firstNonNull(T... values) {
        for (T v : values) {
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    /**
     * Converts a string-keyed map to an object-keyed map.
     *
     * @param source source map
     * @return object-valued map
     */
    private Map<String, Object> toObjectMap(Map<String, ?> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (source != null) {
            result.putAll(source);
        }
        return result;
    }
}
