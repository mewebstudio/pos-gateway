package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * InterPosResponseDataMapper.
 *
 * <p>Normalizes Deniz Bank InterPos API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "00"} in {@code ProcReturnCode}</li>
 *   <li>is3dAuthSuccess: accepts {@code "1"}, {@code "2"}, {@code "3"}, {@code "4"}</li>
 *   <li>extractMdStatus: reads {@code 3DStatus}</li>
 *   <li>Amount format: comma-decimal, dot-thousands (e.g., {@code "1.056,2"} → {@code 1056.2})</li>
 *   <li>mapRefundResponse delegates to mapCancelResponse</li>
 *   <li>mapHistoryResponse and mapOrderHistoryResponse throw {@link UnsupportedOperationException}</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class InterPosResponseDataMapper extends AbstractResponseDataMapper {
    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public InterPosResponseDataMapper() {
        codes.put(PROCEDURE_SUCCESS_CODE, TX_APPROVED);
        codes.put("81", "invalid_credentials");
        codes.put("E31", "invalid_transaction");
        codes.put("E39", "invalid_transaction");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        logger.debug("InterPos: mapping payment response");
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawData == null || rawData.isEmpty()) {
            return defaultResponse;
        }
        rawData = emptyStringsToNull(rawData);

        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", getStatusDetail(procReturnCode));
        defaultResponse.put("order_id", safeStr(rawData, "OrderId"));
        defaultResponse.put("transaction_id", safeStr(rawData, "TransId"));
        defaultResponse.put("auth_code", safeStr(rawData, "AuthCode"));
        defaultResponse.put("error_code", safeStr(rawData, "ErrorCode"));
        defaultResponse.put("error_message", safeStr(rawData, "ErrorMessage"));
        defaultResponse.put("currency", order != null ? order.getCurrency().getCode() : null);
        defaultResponse.put("amount", order != null ? order.getAmount().doubleValue() : null);
        defaultResponse.put("all", rawData);

        if (TX_APPROVED.equals(status)) {
            defaultResponse.put("transaction_time", safeStr(rawData, "TRXDATE"));
        }
        return defaultResponse;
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
        return map3DCommonResponseData(raw3DAuthData, rawPaymentData != null
                ? toObjectMap(rawPaymentData) : null, txType, Enums.PaymentModel.THREE_D_SECURE);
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
        return map3DCommonResponseData(raw3DAuthData, toObjectMap(raw3DAuthData), txType, Enums.PaymentModel.THREE_D_PAY);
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
        return map3DCommonResponseData(raw3DAuthData, toObjectMap(raw3DAuthData), txType, Enums.PaymentModel.THREE_D_HOST);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Delegates to {@link #mapCancelResponse}.</p>
     */
    @Override
    public Map<String, Object> mapRefundResponse(Map<String, Object> rawData) {
        return mapCancelResponse(rawData);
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
        result.put("order_id", safeStr(rawData, "OrderId"));
        result.put("group_id", null);
        result.put("auth_code", safeStr(rawData, "AuthCode"));
        result.put("ref_ret_num", null);
        result.put("proc_return_code", procReturnCode);
        result.put("transaction_id", safeStr(rawData, "TransId"));
        result.put("error_code", safeStr(rawData, "ErrorCode"));
        result.put("error_message", safeStr(rawData, "ErrorMessage"));
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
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
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> defaultResponse = getDefaultStatusResponse(rawData);
        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", getStatusDetail(procReturnCode));
        defaultResponse.put("order_id", safeStr(rawData, "OrderId"));
        defaultResponse.put("transaction_id", safeStr(rawData, "TransId"));
        defaultResponse.put("error_code", !TX_APPROVED.equals(status) ? procReturnCode : null);
        defaultResponse.put("error_message", !TX_APPROVED.equals(status) ? safeStr(rawData, "ErrorMessage") : null);

        String refundedAmount = safeStr(rawData, "RefundedAmount");
        if (refundedAmount != null) {
            try {
                if (Double.parseDouble(refundedAmount) > 0) {
                    defaultResponse.put("refund_amount", formatAmount(refundedAmount));
                }
            } catch (NumberFormatException ignored) {
            }
        }

        String voidDate = safeStr(rawData, "VoidDate");
        if (voidDate != null && !voidDate.isEmpty() && !"1.1.0001 00:00:00".equals(voidDate)) {
            defaultResponse.put("cancel_time", voidDate);
        }

        defaultResponse.put("order_status", null);
        defaultResponse.put("capture_amount", null);
        defaultResponse.put("capture", null);
        return defaultResponse;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException InterPos does not support order history
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapOrderHistoryResponse is not implemented for InterPos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException InterPos does not support history
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapHistoryResponse is not implemented for InterPos.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>InterPos: mdStatus {@code "1"}, {@code "2"}, {@code "3"}, {@code "4"} = success.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return "1".equals(mdStatus) || "2".equals(mdStatus) || "3".equals(mdStatus) || "4".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>InterPos: reads the {@code 3DStatus} field.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return raw3DAuthData != null ? raw3DAuthData.get("3DStatus") : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Amount format: comma-decimal, dot-thousands (e.g., {@code "1.056,2"} → {@code 1056.2}).</p>
     */
    @Override
    protected double formatAmount(String amount) {
        if (amount == null || amount.isBlank()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(amount.replace(".", "").replace(",", "."));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * Shared internal mapping for all 3D payment models.
     *
     * @param raw3DAuthData  3D auth POST fields
     * @param rawPaymentData provision response (maybe null or same as raw3DAuthData)
     * @param txType         the transaction type
     * @param paymentModel   the payment model
     * @return normalized response map
     */
    private Map<String, Object> map3DCommonResponseData(
            Map<String, String> raw3DAuthData,
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType,
            Enums.PaymentModel paymentModel
    ) {
        Map<String, Object> raw3D = emptyStringsToNull(toObjectMap(raw3DAuthData));
        String mdStatus = extractMdStatus(raw3DAuthData);
        String procReturnCode = safeStr(raw3D, "ProcReturnCode");

        Map<String, Object> paymentResponseData = rawPaymentData != null
                ? map3DPaymentResponse(rawPaymentData, txType, paymentModel)
                : getDefaultPaymentResponse(txType, paymentModel);

        Map<String, Object> threeDResponse = new LinkedHashMap<>();
        threeDResponse.put("order_id", paymentResponseData.containsKey("order_id") && paymentResponseData.get("order_id") != null
                ? paymentResponseData.get("order_id") : safeStr(raw3D, "OrderId"));
        threeDResponse.put("proc_return_code", paymentResponseData.containsKey("proc_return_code") && paymentResponseData.get("proc_return_code") != null
                ? paymentResponseData.get("proc_return_code") : procReturnCode);
        threeDResponse.put("transaction_security", mdStatus != null ? mapResponseTransactionSecurity(mdStatus) : null);
        threeDResponse.put("payment_model", paymentModel.getValue());
        threeDResponse.put("md_status", mdStatus);
        threeDResponse.put("masked_number", safeStr(raw3D, "Pan"));
        threeDResponse.put("month", null);
        threeDResponse.put("year", null);
        String purchAmt = safeStr(raw3D, "PurchAmount");
        threeDResponse.put("amount", purchAmt != null ? formatAmount(purchAmt) : null);
        threeDResponse.put("currency", safeStr(raw3D, "Currency") != null
                ? mapCurrencyByNumericCode(safeStr(raw3D, "Currency")) : null);
        String trxDate = safeStr(raw3D, "TRXDATE");
        threeDResponse.put("transaction_time", !paymentResponseData.containsKey("transaction_time")
                && trxDate != null ? trxDate : null);
        threeDResponse.put("eci", safeStr(raw3D, "Eci"));
        threeDResponse.put("tx_status", safeStr(raw3D, "TxnStat"));
        threeDResponse.put("cavv", null);
        threeDResponse.put("md_error_message", safeStr(raw3D, "ErrorMessage"));
        threeDResponse.put("error_code", paymentResponseData.containsKey("error_code") && paymentResponseData.get("error_code") != null
                ? paymentResponseData.get("error_code") : safeStr(raw3D, "ErrorCode"));
        threeDResponse.put("error_message", paymentResponseData.containsKey("error_message") && paymentResponseData.get("error_message") != null
                ? paymentResponseData.get("error_message") : safeStr(raw3D, "ErrorMessage"));
        threeDResponse.put("status_detail", paymentResponseData.containsKey("status_detail") && paymentResponseData.get("status_detail") != null
                ? paymentResponseData.get("status_detail") : getStatusDetail(procReturnCode));

        if (paymentModel == Enums.PaymentModel.THREE_D_SECURE) {
            threeDResponse.put("3d_all", raw3DAuthData);
        }

        return mergePreferNonNull(paymentResponseData, threeDResponse);
    }

    /**
     * Maps a 3D payment provision response.
     *
     * @param rawPaymentData raw provision response
     * @param txType         transaction type
     * @param paymentModel   payment model
     * @return normalized response map
     */
    private Map<String, Object> map3DPaymentResponse(
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType,
            Enums.PaymentModel paymentModel
    ) {
        if (rawPaymentData == null || rawPaymentData.isEmpty()) {
            return getDefaultPaymentResponse(txType, paymentModel);
        }
        rawPaymentData = emptyStringsToNull(rawPaymentData);
        String procReturnCode = getProcReturnCode(rawPaymentData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> result = getDefaultPaymentResponse(txType, paymentModel);
        result.put("proc_return_code", procReturnCode);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("order_id", safeStr(rawPaymentData, "OrderId"));
        result.put("transaction_id", safeStr(rawPaymentData, "TransId"));
        result.put("auth_code", safeStr(rawPaymentData, "AuthCode"));
        result.put("error_code", safeStr(rawPaymentData, "ErrorCode"));
        result.put("error_message", safeStr(rawPaymentData, "ErrorMessage"));
        result.put("all", rawPaymentData);
        if (TX_APPROVED.equals(status)) {
            result.put("transaction_time", safeStr(rawPaymentData, "TRXDATE"));
        }
        return result;
    }

    /**
     * Converts a {@code Map<String, String>} to {@code Map<String, Object>}.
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
