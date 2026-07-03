package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AkbankPosResponseDataMapper.
 *
 * <p>Normalizes Akbank Virtual POS API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "VPS-0000"} in {@code responseCode}</li>
 *   <li>No mapStatusResponse (throws {@link UnsupportedOperationException})</li>
 *   <li>Amount format: plain float, no division</li>
 *   <li>is3dAuthSuccess: checks if mdStatus equals {@code "VPS-0000"}</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class AkbankPosResponseDataMapper extends AbstractResponseDataMapper {
    /**
     * Akbank success code differs from the default {@code "00"}.
     */
    public static final String PROCEDURE_SUCCESS_CODE = "VPS-0000";

    private static final Map<String, Enums.PaymentStatus> ORDER_STATUS_MAPPINGS = Map.of(
            "N", Enums.PaymentStatus.PAYMENT_COMPLETED,
            "S", Enums.PaymentStatus.ERROR,
            "V", Enums.PaymentStatus.CANCELED,
            "R", Enums.PaymentStatus.FULLY_REFUNDED,
            "Başarılı", Enums.PaymentStatus.PAYMENT_COMPLETED,
            "Başarısız", Enums.PaymentStatus.ERROR,
            "İptal", Enums.PaymentStatus.CANCELED
    );

    private static final Map<String, Enums.PaymentStatus> RECURRING_ORDER_STATUS_MAPPINGS = Map.of(
            "S", Enums.PaymentStatus.PAYMENT_COMPLETED,
            "W", Enums.PaymentStatus.PAYMENT_PENDING,
            "V", Enums.PaymentStatus.CANCELED,
            "C", Enums.PaymentStatus.CANCELED
    );

    /**
     * Constructs the mapper.
     */
    public AkbankPosResponseDataMapper() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        logger.debug("AkbankPos: mapping payment response");
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawData == null || rawData.isEmpty()) {
            return defaultResponse;
        }
        rawData = emptyStringsToNull(rawData);

        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("transaction_type", safeStr(rawData, "txnCode"));
        mapped.put("currency", order != null ? order.getCurrency().getCode() : null);
        mapped.put("amount", order != null ? order.getAmount().doubleValue() : null);
        mapped.put("recurring_id", safeNestedStr(rawData, "order", "orderTrackId"));
        mapped.put("installment_count", mapInstallment(safeNestedStr(rawData, "order", "installCount")));
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("status_detail", getStatusDetail(procReturnCode));
        mapped.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        mapped.put("error_message", TX_APPROVED.equals(status) ? null
                : firstNonNull(safeStr(rawData, "hostMessage"),
                safeStr(rawData, "responseMessage")));
        mapped.put("transaction_time", TX_APPROVED.equals(status) ? safeStr(rawData, "txnDateTime") : null);
        mapped.put("all", rawData);

        if (TX_APPROVED.equals(status)) {
            mapped.put("order_id", safeNestedStr(rawData, "order", "orderId"));
            mapped.put("batch_num", safeNestedStr(rawData, "transaction", "batchNumber"));
            mapped.put("auth_code", safeNestedStr(rawData, "transaction", "authCode"));
            mapped.put("ref_ret_num", safeNestedStr(rawData, "transaction", "rrn"));
        } else {
            mapped.put("order_id", safeNestedStr(rawData, "order", "orderId"));
        }

        return mergePreferNonNull(defaultResponse, mapped);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> map3DPaymentData(
            Map<String, String> raw3DAuthData,
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType,
            Order order
    ) {
        logger.debug("AkbankPos: mapping 3D payment data");
        Map<String, Object> paymentResponse = rawPaymentData != null
                ? mapPaymentResponse(rawPaymentData, txType, order)
                : getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_SECURE);

        Map<String, Object> threeDResponse = map3DResponseData(raw3DAuthData, Enums.PaymentModel.THREE_D_SECURE);
        threeDResponse.put("3d_all", new java.util.HashMap<>(raw3DAuthData));

        Map<String, Object> result = mergePreferNonNull(threeDResponse, paymentResponse);
        result.put("payment_model", Enums.PaymentModel.THREE_D_SECURE.getValue());
        return result;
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
        String procReturnCode = raw3DAuthData.get("responseCode");
        String mdStatus = extractMdStatus(raw3DAuthData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && is3dAuthSuccess(mdStatus)
                ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_PAY);
        Map<String, Object> threeDResponse = map3DResponseData(raw3DAuthData, Enums.PaymentModel.THREE_D_PAY);

        defaultResponse.put("all", raw3DAuthData);
        defaultResponse.put("status", status);
        defaultResponse.put("amount", order != null ? order.getAmount().doubleValue() : null);
        defaultResponse.put("currency", order != null ? order.getCurrency().getCode() : null);

        if (TX_APPROVED.equals(status)) {
            defaultResponse.put("transaction_time", raw3DAuthData.get("txnDateTime"));
            defaultResponse.put("auth_code", raw3DAuthData.get("authCode"));
            defaultResponse.put("batch_num", raw3DAuthData.get("batchNumber"));
            defaultResponse.put("ref_ret_num", raw3DAuthData.get("rrn"));
        }

        return mergePreferNonNull(defaultResponse, threeDResponse);
    }

    /**
     * {@inheritDoc}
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
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recurring_id", safeNestedStr(rawData, "order", "orderTrackId"));
        result.put("auth_code", null);
        result.put("ref_ret_num", null);
        result.put("transaction_id", null);
        result.put("proc_return_code", procReturnCode);
        result.put("error_code", null);
        result.put("error_message", null);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("all", rawData);

        if (TX_APPROVED.equals(status)) {
            result.put("order_id", safeNestedStr(rawData, "order", "orderId"));
            result.put("auth_code", safeNestedStr(rawData, "transaction", "authCode"));
            result.put("ref_ret_num", safeNestedStr(rawData, "transaction", "rrn"));
        } else {
            result.put("order_id", safeNestedStr(rawData, "order", "orderId"));
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(rawData, "responseMessage"));
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapCancelResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recurring_id", safeNestedStr(rawData, "order", "orderTrackId"));
        result.put("auth_code", null);
        result.put("ref_ret_num", null);
        result.put("transaction_id", null);
        result.put("proc_return_code", procReturnCode);
        result.put("error_code", null);
        result.put("error_message", null);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("all", rawData);

        result.put("order_id", safeNestedStr(rawData, "order", "orderId"));
        if (!TX_APPROVED.equals(status)) {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(rawData, "responseMessage"));
        }
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException Akbank does not support status queries
     */
    @Override
    public Map<String, Object> mapStatusResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapStatusResponse is not implemented for AkbankPos.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        List<Map<String, Object>> transactions = new ArrayList<>();
        String orderId = null;

        if (TX_APPROVED.equals(status)) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> txList = (List<Map<String, Object>>) rawData.get("txnDetailList");
            if (txList != null) {
                for (Map<String, Object> rawTx : txList) {
                    boolean isRecurring = "R".equals(safeStr(rawTx, "requestType"));
                    if (orderId == null) {
                        orderId = firstNonNull(safeStr(rawTx, "orgOrderId"), safeStr(rawTx, "orderId"));
                    }
                    transactions.add(isRecurring
                            ? mapSingleRecurringOrderHistoryTx(rawTx)
                            : mapSingleOrderHistoryTx(rawTx));
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", orderId);
        result.put("proc_return_code", procReturnCode);
        result.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(rawData, "responseMessage"));
        result.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        result.put("trans_count", transactions.size());
        result.put("transactions", transactions);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("all", rawData);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        List<Map<String, Object>> transactions = new ArrayList<>();
        if (TX_APPROVED.equals(status)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) rawData.get("data");
            if (data != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> txList = (List<Map<String, Object>>) data.get("txnDetailList");
                if (txList != null) {
                    for (Map<String, Object> rawTx : txList) {
                        transactions.add(mapSingleHistoryTx(rawTx));
                    }
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("proc_return_code", procReturnCode);
        result.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        result.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(rawData, "responseMessage"));
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("trans_count", transactions.size());
        result.put("transactions", transactions);
        result.put("all", rawData);
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Akbank: mdStatus is the {@code responseCode}; success when it equals {@code "VPS-0000"}.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return PROCEDURE_SUCCESS_CODE.equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Akbank: mdStatus is the {@code responseCode} field.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return raw3DAuthData != null ? raw3DAuthData.get("responseCode") : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Akbank uses {@code responseCode} as the return code field.</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        return safeStr(rawData, "responseCode");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Akbank amounts are plain floats (no division needed).</p>
     */
    @Override
    protected double formatAmount(String amount) {
        if (amount == null || amount.isBlank()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(amount);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>Akbank: installment &gt; 1 returns the count; otherwise 0.</p>
     */
    @Override
    protected int mapInstallment(String installment) {
        if (installment == null || installment.isBlank()) {
            return 0;
        }
        try {
            int v = Integer.parseInt(installment.trim());
            return v > 1 ? v : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Maps common 3D response fields shared between 3D Pay and 3D Secure models.
     *
     * @param raw3DAuthData raw 3D callback data
     * @param paymentModel  the payment model
     * @return partial response map
     */
    private Map<String, Object> map3DResponseData(Map<String, String> raw3DAuthData, Enums.PaymentModel paymentModel) {
        String procReturnCode = raw3DAuthData.get("responseCode");
        boolean authSuccess = is3dAuthSuccess(procReturnCode);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("proc_return_code", procReturnCode);
        response.put("payment_model", paymentModel.getValue());
        response.put("transaction_security", null);
        response.put("md_status", null);
        response.put("order_id", raw3DAuthData.get("orderId"));
        response.put("masked_number", null);
        response.put("eci", authSuccess ? raw3DAuthData.get("secureEcomInd") : null);
        response.put("md_error_message", authSuccess ? null : raw3DAuthData.get("responseMessage"));
        return response;
    }

    /**
     * Maps a single non-recurring order history transaction.
     *
     * @param rawTx raw transaction map
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleOrderHistoryTx(Map<String, Object> rawTx) {
        rawTx = emptyStringsToNull(rawTx);
        Map<String, Object> tx = getDefaultOrderHistoryTxResponse();
        String procReturnCode = getProcReturnCode(rawTx);
        tx.put("proc_return_code", procReturnCode);
        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
            tx.put("status", TX_APPROVED);
        }
        tx.put("status_detail", getStatusDetail(procReturnCode));
        tx.put("currency", safeStr(rawTx, "currencyCode"));
        tx.put("installment_count", mapInstallment(safeStr(rawTx, "installCount")));
        tx.put("transaction_type", safeStr(rawTx, "txnCode"));
        tx.put("first_amount", safeStr(rawTx, "amount") != null ? formatAmount(safeStr(rawTx, "amount")) : null);
        tx.put("transaction_time", safeStr(rawTx, "txnDateTime"));

        if (TX_APPROVED.equals(tx.get("status"))) {
            tx.put("masked_number", safeStr(rawTx, "maskedCardNumber"));
            tx.put("ref_ret_num", safeStr(rawTx, "rrn"));
            tx.put("batch_num", safeStr(rawTx, "batchNumber"));
            tx.put("auth_code", safeStr(rawTx, "authCode"));

            Enums.PaymentStatus orderStatus = mapOrderStatus(
                    safeStr(rawTx, "txnStatus"),
                    safeStr(rawTx, "preAuthStatus")
            );
            tx.put("order_status", orderStatus != null ? orderStatus.getValue() : null);

            if (orderStatus == Enums.PaymentStatus.PAYMENT_COMPLETED) {
                double firstAmt = tx.get("first_amount") instanceof Double d ? d : 0.0;
                tx.put("capture_amount", firstAmt);
                tx.put("capture", true);
                tx.put("capture_time", safeStr(rawTx, "txnDateTime"));
            }
        } else {
            tx.put("error_code", procReturnCode);
        }
        return tx;
    }

    /**
     * Maps a single recurring order history transaction.
     *
     * @param rawTx raw transaction map
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleRecurringOrderHistoryTx(Map<String, Object> rawTx) {
        rawTx = emptyStringsToNull(rawTx);
        Map<String, Object> tx = getDefaultOrderHistoryTxResponse();
        String procReturnCode = getProcReturnCode(rawTx);
        tx.put("proc_return_code", procReturnCode);

        String requestStatus = safeStr(rawTx, "requestStatus");
        Enums.PaymentStatus recurringStatus = RECURRING_ORDER_STATUS_MAPPINGS.get(requestStatus);
        tx.put("order_status", recurringStatus != null ? recurringStatus.getValue() : requestStatus);

        if (procReturnCode == null) {
            tx.put("status", null);
        } else if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
            tx.put("status", TX_APPROVED);
        }

        tx.put("status_detail", getStatusDetail(procReturnCode));
        tx.put("recurring_order", safeStr(rawTx, "recurringOrder"));
        tx.put("masked_number", safeStr(rawTx, "maskedCardNumber"));
        tx.put("currency", safeStr(rawTx, "currencyCode"));
        tx.put("installment_count", mapInstallment(safeStr(rawTx, "installCount")));
        tx.put("transaction_type", safeStr(rawTx, "txnCode"));
        tx.put("first_amount", safeStr(rawTx, "amount") != null ? formatAmount(safeStr(rawTx, "amount")) : null);

        if (TX_APPROVED.equals(tx.get("status"))) {
            tx.put("auth_code", safeStr(rawTx, "authCode"));
            if (recurringStatus == Enums.PaymentStatus.PAYMENT_PENDING) {
                tx.put("transaction_time", null);
            } else {
                tx.put("transaction_time", safeStr(rawTx, "txnDateTime"));
            }
            if (recurringStatus == Enums.PaymentStatus.PAYMENT_COMPLETED) {
                double firstAmt = tx.get("first_amount") instanceof Double d ? d : 0.0;
                tx.put("batch_num", safeStr(rawTx, "batchNumber"));
                tx.put("ref_ret_num", safeStr(rawTx, "rrn"));
                tx.put("capture_amount", firstAmt);
                tx.put("capture", true);
                tx.put("capture_time", safeStr(rawTx, "txnDateTime"));
            }
        } else {
            tx.put("error_code", procReturnCode);
        }
        return tx;
    }

    /**
     * Maps a single history transaction (account-level).
     *
     * @param rawTx raw transaction map
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleHistoryTx(Map<String, Object> rawTx) {
        Map<String, Object> tx = mapSingleOrderHistoryTx(rawTx);
        tx.put("order_id", safeStr(rawTx, "orderId"));
        return tx;
    }

    /**
     * Resolves the order status from Akbank's {@code txnStatus} and {@code preAuthStatus} fields.
     *
     * @param txnStatus     transaction status code
     * @param preAuthStatus pre-auth status: {@code "O"} = open, {@code "C"} = closed
     * @return resolved PaymentStatus or {@code null}
     */
    private Enums.PaymentStatus mapOrderStatus(String txnStatus, String preAuthStatus) {
        Enums.PaymentStatus orderStatus = txnStatus != null ? ORDER_STATUS_MAPPINGS.get(txnStatus) : null;
        if (orderStatus == Enums.PaymentStatus.PAYMENT_COMPLETED && "O".equals(preAuthStatus)) {
            return Enums.PaymentStatus.PRE_AUTH_COMPLETED;
        }
        return orderStatus;
    }

    /**
     * Safely reads a nested string value from {@code map.get(outerKey).get(innerKey)}.
     *
     * @param map      outer map
     * @param outerKey first-level key
     * @param innerKey second-level key
     * @return string value or {@code null}
     */
    @SuppressWarnings("unchecked")
    private String safeNestedStr(Map<String, Object> map, String outerKey, String innerKey) {
        Object outer = map != null ? map.get(outerKey) : null;
        if (!(outer instanceof Map)) {
            return null;
        }
        Object v = ((Map<String, Object>) outer).get(innerKey);
        return v != null ? v.toString() : null;
    }

    /**
     * Returns the first non-null value from the arguments.
     *
     * @param values string values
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
}
