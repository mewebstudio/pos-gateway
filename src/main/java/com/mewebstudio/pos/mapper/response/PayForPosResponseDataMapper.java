package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PayForPosResponseDataMapper.
 *
 * <p>Normalizes QNB Finansbank PayFor API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "00"} in {@code ProcReturnCode}</li>
 *   <li>is3dAuthSuccess: checks {@code "1"}</li>
 *   <li>extractMdStatus: reads {@code 3DStatus}</li>
 *   <li>mapRefundResponse delegates to mapCancelResponse</li>
 *   <li>map3DHostResponseData delegates to map3DPayResponseData</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class PayForPosResponseDataMapper extends AbstractResponseDataMapper {
    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public PayForPosResponseDataMapper() {
        codes.put(PROCEDURE_SUCCESS_CODE, TX_APPROVED);
        codes.put("96", "general_error");
        codes.put("V004", "invalid_credentials");
        codes.put("V001", "invalid_credentials");
        codes.put("V111", "general_error");
        codes.put("V013", "reject");
        codes.put("V014", "request_rejected");
        codes.put("V015", "request_rejected");
        codes.put("V025", "general_error");
        codes.put("V029", "general_error");
        codes.put("V034", "try_again");
        codes.put("V036", "general_error");
        codes.put("M025", "general_error");
        codes.put("M042", "general_error");
        codes.put("M002", "invalid_transaction");
        codes.put("M012", "invalid_transaction");
        codes.put("MR15", "try_again");
        codes.put("M041", "reject");
        codes.put("M049", "invalid_credentials");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        Map<String, Object> defaultPaymentResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawData == null || rawData.isEmpty()) {
            return defaultPaymentResponse;
        }
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("order_id", safeStr(rawData, "TransId"));
        mapped.put("transaction_id", safeStr(rawData, "TransId"));
        mapped.put("transaction_time", TX_APPROVED.equals(status) ? "now" : null);
        mapped.put("auth_code", safeStr(rawData, "AuthCode"));
        mapped.put("currency", order != null ? order.getCurrency().getCode() : null);
        mapped.put("amount", order != null ? order.getAmount().doubleValue() : null);
        mapped.put("ref_ret_num", safeStr(rawData, "HostRefNum"));
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("status_detail", getStatusDetail(procReturnCode));
        mapped.put("error_code", TX_DECLINED.equals(status) ? procReturnCode : null);
        mapped.put("error_message", TX_DECLINED.equals(status) ? safeStr(rawData, "ErrMsg") : null);
        mapped.put("all", rawData);

        return mergePreferNonNull(defaultPaymentResponse, mapped);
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
        Map<String, Object> raw3D = emptyStringsToNull(toObjectMap(raw3DAuthData));
        String procReturnCode = getProcReturnCode(raw3D);
        String mdStatus = extractMdStatus(raw3DAuthData);
        String threeDAuthStatus = is3dAuthSuccess(mdStatus) ? TX_APPROVED : TX_DECLINED;
        Map<String, Object> mapped3DResponseData = map3DCommonResponseData(raw3DAuthData);

        String resolvedTxType = (String) mapped3DResponseData.get("transaction_type");
        Enums.TransactionType finalTxType = Enums.TransactionType.fromValue(resolvedTxType);
        if (finalTxType == null) finalTxType = txType;
        String paymentModel = (String) mapped3DResponseData.getOrDefault("payment_model",
                Enums.PaymentModel.THREE_D_SECURE.getValue());

        Map<String, Object> paymentResponseData = new LinkedHashMap<>();
        if (TX_APPROVED.equals(threeDAuthStatus) && rawPaymentData != null) {
            paymentResponseData = map3DPaymentResponseCommon(rawPaymentData, finalTxType, paymentModel);
        }

        Map<String, Object> threeDResponse = new LinkedHashMap<>();
        threeDResponse.put("transaction_id", null);
        threeDResponse.put("auth_code", safeStr(raw3D, "AuthCode"));
        threeDResponse.put("ref_ret_num", safeStr(raw3D, "HostRefNum"));
        threeDResponse.put("order_id", safeStr(raw3D, "OrderId"));
        threeDResponse.put("proc_return_code", procReturnCode);
        threeDResponse.put("status", TX_DECLINED);
        threeDResponse.put("status_detail", getStatusDetail(procReturnCode));
        threeDResponse.put("error_code", !TX_APPROVED.equals(threeDAuthStatus) ? procReturnCode : null);
        threeDResponse.put("error_message", !TX_APPROVED.equals(threeDAuthStatus) ? safeStr(raw3D, "ErrMsg") : null);

        if (paymentResponseData.isEmpty()) {
            Map<String, Object> result = mergePreferNonNull(
                    getDefaultPaymentResponse(finalTxType,
                            Enums.PaymentModel.valueOf(paymentModel.replace("-", "_").toUpperCase())),
                    threeDResponse);
            return mergePreferNonNull(result, mapped3DResponseData);
        }

        Map<String, Object> result = mergePreferNonNull(threeDResponse, mapped3DResponseData);
        return mergePreferNonNull(result, paymentResponseData);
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
        String procReturnCode = getProcReturnCode(raw3D);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> threeDResponse = new LinkedHashMap<>();
        threeDResponse.put("transaction_id", null);
        threeDResponse.put("auth_code", safeStr(raw3D, "AuthCode"));
        threeDResponse.put("ref_ret_num", safeStr(raw3D, "HostRefNum"));
        threeDResponse.put("order_id", safeStr(raw3D, "OrderId"));
        threeDResponse.put("proc_return_code", procReturnCode);
        threeDResponse.put("status", status);
        threeDResponse.put("status_detail", getStatusDetail(procReturnCode));
        threeDResponse.put("error_code", !TX_APPROVED.equals(status) ? procReturnCode : null);
        threeDResponse.put("error_message", !TX_APPROVED.equals(status) ? safeStr(raw3D, "ErrMsg") : null);
        threeDResponse.put("all", raw3DAuthData);

        Map<String, Object> commonData = map3DCommonResponseData(raw3DAuthData);
        String resolvedTxType = (String) commonData.get("transaction_type");
        Enums.TransactionType finalTxType = Enums.TransactionType.fromValue(resolvedTxType);
        if (finalTxType == null) finalTxType = txType;
        String paymentModel = (String) commonData.getOrDefault("payment_model",
                Enums.PaymentModel.THREE_D_PAY.getValue());

        Enums.PaymentModel pm;
        try {
            pm = Enums.PaymentModel.valueOf(paymentModel.replace("-", "_").toUpperCase());
        } catch (IllegalArgumentException e) {
            pm = Enums.PaymentModel.THREE_D_PAY;
        }

        Map<String, Object> defaultPaymentResponse = getDefaultPaymentResponse(finalTxType, pm);
        Map<String, Object> result = mergePreferNonNull(defaultPaymentResponse, threeDResponse);
        return mergePreferNonNull(result, commonData);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Delegates to {@link #map3DPayResponseData}.</p>
     */
    @Override
    public Map<String, Object> map3DHostResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        return map3DPayResponseData(raw3DAuthData, txType, order);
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
        result.put("order_id", safeStr(rawData, "TransId"));
        result.put("auth_code", TX_DECLINED.equals(status) ? null : safeStr(rawData, "AuthCode"));
        result.put("ref_ret_num", safeStr(rawData, "HostRefNum"));
        result.put("proc_return_code", procReturnCode);
        result.put("transaction_id", safeStr(rawData, "TransId"));
        result.put("error_code", TX_DECLINED.equals(status) ? procReturnCode : null);
        result.put("error_message", TX_DECLINED.equals(status) ? safeStr(rawData, "ErrMsg") : null);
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
        defaultResponse.put("order_id", safeStr(rawData, "OrderId"));
        defaultResponse.put("installment_count", mapInstallment(safeStr(rawData, "InstallmentCount")));
        String rawCurrency = safeStr(rawData, "Currency");
        defaultResponse.put("currency", rawCurrency != null ? mapCurrencyByNumericCode(rawCurrency) : null);
        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", getStatusDetail(procReturnCode));

        if (TX_APPROVED.equals(status)) {
            String orderStatus = null;
            defaultResponse.put("auth_code", safeStr(rawData, "AuthCode"));
            defaultResponse.put("ref_ret_num", safeStr(rawData, "HostRefNum"));
            defaultResponse.put("masked_number", safeStr(rawData, "CardMask"));
            String purchAmount = safeStr(rawData, "PurchAmount");
            Double firstAmount = purchAmount != null ? formatAmount(purchAmount) : null;
            defaultResponse.put("first_amount", firstAmount);
            defaultResponse.put("transaction_time", safeStr(rawData, "InsertDatetime"));
            defaultResponse.put("capture", false);

            String txType = safeStr(rawData, "TxnType");
            if (Enums.TransactionType.PAY_AUTH.getValue().equals(txType)
                    || Enums.TransactionType.PAY_POST_AUTH.getValue().equals(txType)) {
                defaultResponse.put("capture", true);
                defaultResponse.put("capture_amount", firstAmount);
                defaultResponse.put("capture_time", safeStr(rawData, "InsertDatetime"));
                orderStatus = Enums.PaymentStatus.PAYMENT_COMPLETED.getValue();
            }

            String voidDate = safeStr(rawData, "VoidDate");
            if (voidDate != null) {
                try {
                    if (Long.parseLong(voidDate) > 0) {
                        String voidTime = safeStr(rawData, "VoidTime");
                        defaultResponse.put("cancel_time", voidDate + (voidTime != null ? "T" + voidTime : ""));
                    }
                } catch (NumberFormatException ignored) {
                }
            }

            String refundedAmount = safeStr(rawData, "RefundedAmount");
            if (refundedAmount != null) {
                try {
                    if (Double.parseDouble(refundedAmount) > 0) {
                        defaultResponse.put("refund_amount", formatAmount(refundedAmount));
                    }
                } catch (NumberFormatException ignored) {
                }
            }

            if ("true".equals(safeStr(rawData, "IsVoided"))) {
                orderStatus = Enums.PaymentStatus.CANCELED.getValue();
            }
            if ("true".equals(safeStr(rawData, "IsRefunded"))) {
                orderStatus = Enums.PaymentStatus.FULLY_REFUNDED.getValue();
            }
            defaultResponse.put("order_status", orderStatus);
        } else {
            defaultResponse.put("error_message", safeStr(rawData, "ErrMsg"));
        }

        return defaultResponse;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        List<Map<String, Object>> transactions = new ArrayList<>();
        String procReturnCode = null;
        String status = null;
        String orderId = null;
        Map<String, Object> paymentRequest = new LinkedHashMap<>();

        Object paymentRequestExtObj = rawData.get("PaymentRequestExtended");
        if (paymentRequestExtObj instanceof Map<?, ?> payExt) {
            @SuppressWarnings("unchecked")
            Map<String, Object> paymentRequestExtended = (Map<String, Object>) payExt;
            Object payReq = paymentRequestExtended.get("PaymentRequest");
            if (payReq instanceof Map<?, ?>) {
                @SuppressWarnings("unchecked")
                Map<String, Object> pr = (Map<String, Object>) payReq;
                paymentRequest = pr;
                procReturnCode = getProcReturnCode(paymentRequest);
                status = TX_DECLINED;
                if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
                    status = TX_APPROVED;
                    transactions.add(mapSingleOrderHistoryTransaction(paymentRequest));
                }
                orderId = safeStr(paymentRequest, "OrderId");
            } else if (payReq == null) {
                for (Object tx : paymentRequestExtended.values()) {
                    if (tx instanceof Map<?, ?> txMap) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> txTyped = (Map<String, Object>) txMap;
                        Map<String, Object> pr = safeMap(txTyped, "PaymentRequest");
                        if (pr != null) {
                            orderId = safeStr(pr, "OrderId");
                            transactions.add(mapSingleOrderHistoryTransaction(pr));
                        }
                    }
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", orderId);
        result.put("proc_return_code", procReturnCode);
        result.put("error_code", null);
        result.put("error_message", null);
        result.put("status", status);
        result.put("status_detail", procReturnCode != null ? getStatusDetail(procReturnCode) : null);
        result.put("trans_count", transactions.size());
        result.put("transactions", transactions);
        result.put("all", rawData);

        if (procReturnCode != null && !PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(paymentRequest, "ErrMsg"));
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        List<Map<String, Object>> transactions = new ArrayList<>();
        String procReturnCode = null;
        String status = null;
        Map<String, Object> paymentRequest = new LinkedHashMap<>();

        Object paymentRequestExtObj = rawData.get("PaymentRequestExtended");
        if (paymentRequestExtObj instanceof Map<?, ?> payExt) {
            @SuppressWarnings("unchecked")
            Map<String, Object> paymentRequestExtended = (Map<String, Object>) payExt;
            Object payReq = paymentRequestExtended.get("PaymentRequest");
            if (payReq instanceof Map<?, ?>) {
                @SuppressWarnings("unchecked")
                Map<String, Object> pr = (Map<String, Object>) payReq;
                paymentRequest = pr;
                procReturnCode = getProcReturnCode(paymentRequest);
                status = TX_DECLINED;
                if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
                    status = TX_APPROVED;
                    transactions.add(mapSingleHistoryTransaction(paymentRequest));
                }
            } else if (payReq == null) {
                for (Object tx : paymentRequestExtended.values()) {
                    if (tx instanceof Map<?, ?> txMap) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> txTyped = (Map<String, Object>) txMap;
                        Map<String, Object> pr = safeMap(txTyped, "PaymentRequest");
                        if (pr != null) {
                            transactions.add(mapSingleHistoryTransaction(pr));
                        }
                    }
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("proc_return_code", procReturnCode);
        result.put("error_code", null);
        result.put("error_message", null);
        result.put("status", status);
        result.put("status_detail", procReturnCode != null ? getStatusDetail(procReturnCode) : null);
        result.put("trans_count", transactions.size());
        result.put("transactions", transactions);
        result.put("all", rawData);

        if (procReturnCode != null && !PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(paymentRequest, "ErrMsg"));
        }
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>PayFor: checks {@code "1"}.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return "1".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>PayFor: reads {@code 3DStatus}.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return raw3DAuthData != null ? raw3DAuthData.get("3DStatus") : null;
    }

    /**
     * Extracts common 3D response data from the 3D auth callback.
     *
     * @param raw3DAuthData raw 3D auth POST fields
     * @return partial normalized response map
     */
    private Map<String, Object> map3DCommonResponseData(Map<String, String> raw3DAuthData) {
        Map<String, Object> raw3D = emptyStringsToNull(toObjectMap(raw3DAuthData));
        String procReturnCode = getProcReturnCode(raw3D);
        String mdStatus = extractMdStatus(raw3DAuthData);
        String threeDAuthStatus = is3dAuthSuccess(mdStatus) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("transaction_security", null);
        result.put("transaction_type", safeStr(raw3D, "TxnType"));
        result.put("payment_model", resolvePaymentModel(safeStr(raw3D, "SecureType")) != null
                ? resolvePaymentModel(safeStr(raw3D, "SecureType")).getValue() : Enums.PaymentModel.THREE_D_PAY.getValue());
        result.put("masked_number", safeStr(raw3D, "CardMask"));
        String purchAmount = safeStr(raw3D, "PurchAmount");
        result.put("amount", purchAmount != null ? formatAmount(purchAmount) : null);
        String rawCurrency = safeStr(raw3D, "Currency");
        result.put("currency", rawCurrency != null ? mapCurrencyByNumericCode(rawCurrency) : null);
        result.put("tx_status", safeStr(raw3D, "TxnResult"));
        result.put("md_status", mdStatus);
        result.put("md_error_code", TX_DECLINED.equals(threeDAuthStatus) ? procReturnCode : null);
        result.put("md_error_message", TX_DECLINED.equals(threeDAuthStatus) ? safeStr(raw3D, "ErrMsg") : null);
        result.put("md_status_detail", getStatusDetail(procReturnCode));
        result.put("eci", safeStr(raw3D, "Eci"));

        if (TX_APPROVED.equals(threeDAuthStatus)) {
            result.put("installment_count", mapInstallment(safeStr(raw3D, "InstallmentCount")));
            result.put("transaction_time", safeStr(raw3D, "TransactionDate"));
            result.put("batch_num", safeStr(raw3D, "BatchNo"));
        }

        String pm = (String) result.get("payment_model");
        if (Enums.PaymentModel.THREE_D_SECURE.getValue().equals(pm)) {
            result.put("3d_all", raw3DAuthData);
        }

        return result;
    }

    /**
     * Maps a 3D payment provision response.
     *
     * @param rawPaymentData raw provision response
     * @param txType         transaction type (used for default response template)
     * @param paymentModel   payment model string value
     * @return normalized response map
     */
    private Map<String, Object> map3DPaymentResponseCommon(
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType,
            String paymentModel
    ) {
        Enums.PaymentModel pm;
        try {
            pm = Enums.PaymentModel.valueOf(paymentModel.replace("-", "_").toUpperCase());
        } catch (IllegalArgumentException e) {
            pm = Enums.PaymentModel.THREE_D_SECURE;
        }

        Map<String, Object> defaultPaymentResponse = getDefaultPaymentResponse(txType, pm);
        if (rawPaymentData == null || rawPaymentData.isEmpty()) {
            return defaultPaymentResponse;
        }

        rawPaymentData = emptyStringsToNull(rawPaymentData);
        String procReturnCode = getProcReturnCode(rawPaymentData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("order_id", safeStr(rawPaymentData, "TransId"));
        mapped.put("transaction_id", safeStr(rawPaymentData, "TransId"));
        mapped.put("auth_code", safeStr(rawPaymentData, "AuthCode"));
        mapped.put("ref_ret_num", safeStr(rawPaymentData, "HostRefNum"));
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("status_detail", getStatusDetail(procReturnCode));
        mapped.put("error_code", TX_DECLINED.equals(status) ? procReturnCode : null);
        mapped.put("error_message", TX_DECLINED.equals(status) ? safeStr(rawPaymentData, "ErrMsg") : null);
        mapped.put("all", rawPaymentData);

        return mergePreferNonNull(defaultPaymentResponse, mapped);
    }

    /**
     * Maps a single order-history transaction entry.
     *
     * @param rawTx raw transaction map
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleOrderHistoryTransaction(Map<String, Object> rawTx) {
        String procReturnCode = getProcReturnCode(rawTx);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> tx = getDefaultOrderHistoryTxResponse();
        tx.put("proc_return_code", procReturnCode);
        tx.put("status", status);
        tx.put("status_detail", getStatusDetail(procReturnCode));
        tx.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        String txType = safeStr(rawTx, "TxnType");
        tx.put("transaction_type", txType);
        String rawCurrency = safeStr(rawTx, "Currency");
        tx.put("currency", rawCurrency != null ? mapCurrencyByNumericCode(rawCurrency) : null);

        if (TX_APPROVED.equals(status)) {
            String orderStatus = null;
            tx.put("auth_code", safeStr(rawTx, "AuthCode"));
            tx.put("ref_ret_num", safeStr(rawTx, "HostRefNum"));
            tx.put("masked_number", safeStr(rawTx, "CardMask"));
            String purchAmount = safeStr(rawTx, "PurchAmount");
            Double firstAmount = purchAmount != null ? formatAmount(purchAmount) : null;
            tx.put("first_amount", firstAmount);
            tx.put("transaction_time", safeStr(rawTx, "InsertDatetime"));

            if (Enums.TransactionType.PAY_AUTH.getValue().equals(txType)
                    || Enums.TransactionType.PAY_POST_AUTH.getValue().equals(txType)) {
                tx.put("capture", true);
                tx.put("capture_amount", firstAmount);
                tx.put("capture_time", safeStr(rawTx, "InsertDatetime"));
                orderStatus = Enums.PaymentStatus.PAYMENT_COMPLETED.getValue();
            } else if (Enums.TransactionType.PAY_PRE_AUTH.getValue().equals(txType)) {
                tx.put("capture", false);
                orderStatus = Enums.PaymentStatus.PRE_AUTH_COMPLETED.getValue();
            }
            tx.put("order_status", orderStatus);
        }
        return tx;
    }

    /**
     * Maps a single history transaction (adds order_id).
     *
     * @param rawTx raw transaction map
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleHistoryTransaction(Map<String, Object> rawTx) {
        Map<String, Object> mapped = mapSingleOrderHistoryTransaction(rawTx);
        mapped.put("order_id", safeStr(rawTx, "OrderId"));
        return mapped;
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
