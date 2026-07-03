package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ParamPosResponseDataMapper.
 *
 * <p>Normalizes Param Virtual POS (Turkish Fintech) API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: integer {@code > 0} in {@code Sonuc} or {@code TURKPOS_RETVAL_Sonuc}</li>
 *   <li>is3dAuthSuccess: checks {@code "1"}</li>
 *   <li>extractMdStatus: reads {@code mdStatus}</li>
 *   <li>mapRefundResponse delegates to mapCancelResponse</li>
 *   <li>mapOrderHistoryResponse throws {@link UnsupportedOperationException}</li>
 *   <li>Amount format: comma-decimal, no division (e.g., {@code "1056,20"} → {@code 1056.20})</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class ParamPosResponseDataMapper extends AbstractResponseDataMapper {
    private static final Map<String, Enums.PaymentStatus> ORDER_STATUS_MAPPINGS = Map.of(
            "FAIL", Enums.PaymentStatus.ERROR,
            "BANK_FAIL", Enums.PaymentStatus.ERROR,
            "SUCCESS", Enums.PaymentStatus.PAYMENT_COMPLETED,
            "CANCEL", Enums.PaymentStatus.CANCELED,
            "REFUND", Enums.PaymentStatus.FULLY_REFUNDED,
            "PARTIAL_REFUND", Enums.PaymentStatus.PARTIALLY_REFUNDED
    );

    private static final Map<String, String> STATUS_TX_MAPPINGS = Map.of(
            "SALE", Enums.TransactionType.PAY_AUTH.getValue(),
            "PRE_AUTH", Enums.TransactionType.PAY_PRE_AUTH.getValue(),
            "POST_AUTH", Enums.TransactionType.PAY_POST_AUTH.getValue()
    );

    private static final Map<String, String> HISTORY_TX_MAPPINGS = Map.of(
            "Satış", Enums.TransactionType.PAY_AUTH.getValue(),
            "İptal", Enums.TransactionType.CANCEL.getValue(),
            "İade", Enums.TransactionType.REFUND.getValue()
    );

    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public ParamPosResponseDataMapper() {
        codes.put("1", TX_APPROVED);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        logger.debug("ParamPos: mapping payment response");
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawData == null || rawData.isEmpty()) {
            return defaultResponse;
        }
        rawData = emptyStringsToNull(rawData);

        Map<String, Object> payResult = extractPayResult(rawData, txType, order);

        String procReturnCode = getProcReturnCode(payResult);
        boolean isPostAuth = txType == Enums.TransactionType.PAY_POST_AUTH;
        String status = TX_DECLINED;
        if (isApproved(procReturnCode)) {
            if (isPostAuth || isApprovedWithId(payResult)) {
                status = TX_APPROVED;
            }
        }

        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        mapped.put("error_message", TX_APPROVED.equals(status) ? null : firstSafeStr(payResult, "Sonuc_Str", "Bank_HostMsg"));
        mapped.put("all", rawData);

        if (TX_APPROVED.equals(status)) {
            String currency = order != null ? order.getCurrency().getCode() : null;
            if (!"TRY".equals(currency)) {
                mapped.put("order_id", order != null ? order.getId() : null);
            } else {
                mapped.put("order_id", safeStr(payResult, "Siparis_ID"));
                if (txType != Enums.TransactionType.PAY_PRE_AUTH) {
                    mapped.put("ref_ret_num", safeStr(payResult, "Bank_HostRefNum"));
                }
                mapped.put("transaction_id", safeStr(payResult, "Bank_Trans_ID"));
                mapped.put("auth_code", safeStr(payResult, "Bank_AuthCode"));
            }
            mapped.put("amount", order != null ? order.getAmount().doubleValue() : null);
            mapped.put("currency", currency);
            mapped.put("transaction_time", "now");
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
        Map<String, Object> raw3D = emptyStringsToNull(toObjectMap(raw3DAuthData));
        String mdStatus = extractMdStatus(raw3DAuthData);
        String orderId = safeStr(raw3D, "orderId");
        String amountStr = safeStr(raw3D, "transactionAmount");

        Map<String, Object> paymentResponseData = rawPaymentData != null
                ? map3DPaymentResponseCommon(rawPaymentData, txType, order)
                : getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_SECURE);

        Map<String, Object> threeDResponse = new LinkedHashMap<>();
        threeDResponse.put("transaction_security", null);
        threeDResponse.put("md_status", mdStatus);
        threeDResponse.put("order_id", orderId);
        threeDResponse.put("amount", amountStr != null ? formatAmount(amountStr) : null);
        threeDResponse.put("currency", order != null ? order.getCurrency().getCode() : null);
        threeDResponse.put("installment_count", null);
        threeDResponse.put("md_error_message", null);
        threeDResponse.put("3d_all", raw3DAuthData);

        Map<String, Object> result = mergePreferNonNull(threeDResponse, paymentResponseData);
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
        Map<String, Object> raw3D = emptyStringsToNull(toObjectMap(raw3DAuthData));
        String procReturnCode = getProcReturnCode(raw3D);
        String dekontId = safeStr(raw3D, "TURKPOS_RETVAL_Dekont_ID");

        String status = TX_DECLINED;
        if (isApproved(procReturnCode) && isPositiveInt(dekontId)) {
            status = TX_APPROVED;
        }

        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_PAY);
        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("md_status", null);
        mapped.put("md_error_message", null);
        mapped.put("transaction_security", null);
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        mapped.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(raw3D, "TURKPOS_RETVAL_Sonuc_Str"));
        mapped.put("all", raw3DAuthData);

        if (TX_APPROVED.equals(status)) {
            mapped.put("order_id", safeStr(raw3D, "TURKPOS_RETVAL_Siparis_ID"));
            String amtStr = safeStr(raw3D, "TURKPOS_RETVAL_Tahsilat_Tutari");
            mapped.put("amount", amtStr != null ? formatAmount(amtStr) : null);
            String pbStr = safeStr(raw3D, "TURKPOS_RETVAL_PB");
            mapped.put("currency", pbStr != null ? mapCurrencyAlphaCode(pbStr) : null);
            mapped.put("installment_count", mapInstallment(safeStr(raw3D, "TURKPOS_RETVAL_Taksit")));
            mapped.put("masked_number", safeStr(raw3D, "TURKPOS_RETVAL_KK_No"));
            mapped.put("transaction_time", safeStr(raw3D, "TURKPOS_RETVAL_Islem_Tarih"));
        }

        return mergePreferNonNull(defaultResponse, mapped);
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

        Map<String, Object> cancelResponse = extractCancelResult(rawData);
        String procReturnCode = getProcReturnCode(cancelResponse);
        String status = TX_DECLINED;
        if (isApproved(procReturnCode)) {
            status = TX_APPROVED;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", null);
        result.put("group_id", null);
        result.put("auth_code", null);
        result.put("ref_ret_num", null);
        result.put("proc_return_code", procReturnCode);
        result.put("transaction_id", null);
        result.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        result.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(cancelResponse, "Sonuc_Str"));
        result.put("status", status);
        result.put("status_detail", null);
        result.put("all", rawData);

        if (TX_APPROVED.equals(status) && rawData.containsKey("TP_Islem_Iptal_Iade_Kismi2Response")) {
            result.put("auth_code", safeStr(cancelResponse, "Bank_AuthCode"));
            result.put("ref_ret_num", safeStr(cancelResponse, "Bank_HostRefNum"));
            result.put("transaction_id", safeStr(cancelResponse, "Bank_Trans_ID"));
        }

        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapStatusResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        Map<String, Object> statusResponse = safeNestedMap(rawData, "TP_Islem_Sorgulama4Response", "TP_Islem_Sorgulama4Result");
        String procReturnCode = statusResponse != null ? getProcReturnCode(statusResponse) : null;
        String status = isApproved(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> defaultResponse = getDefaultStatusResponse(rawData);
        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", null);
        defaultResponse.put("error_message", TX_APPROVED.equals(status) ? null
                : safeStr(statusResponse, "Sonuc_Str"));

        if (TX_APPROVED.equals(status)) {
            Map<String, Object> dtBilgi = safeMap(statusResponse, "DT_Bilgi");
            if (dtBilgi != null) {
                defaultResponse.put("order_id", safeStr(dtBilgi, "Siparis_ID"));
                defaultResponse.put("transaction_id", safeStr(dtBilgi, "Bank_Trans_ID"));
                defaultResponse.put("auth_code", safeStr(dtBilgi, "Bank_AuthCode"));
                defaultResponse.put("ref_ret_num", safeStr(dtBilgi, "Bank_HostRefNum"));
                defaultResponse.put("masked_number", safeStr(dtBilgi, "KK_No"));
                String totalTutar = safeStr(dtBilgi, "Toplam_Tutar");
                Double firstAmount = totalTutar != null ? Double.parseDouble(totalTutar) : null;
                defaultResponse.put("first_amount", firstAmount);
                String durum = safeStr(dtBilgi, "Durum");
                Enums.PaymentStatus orderStatus = durum != null ? ORDER_STATUS_MAPPINGS.get(durum) : null;
                defaultResponse.put("order_status", orderStatus != null ? orderStatus.getValue() : null);
                String txTypeMapped = STATUS_TX_MAPPINGS.get(safeStr(dtBilgi, "Islem_Tip"));
                defaultResponse.put("transaction_type", txTypeMapped);
                if (Enums.TransactionType.PAY_AUTH.getValue().equals(txTypeMapped)) {
                    defaultResponse.put("capture_amount", firstAmount);
                } else if (Enums.TransactionType.PAY_PRE_AUTH.getValue().equals(txTypeMapped)
                        && Enums.PaymentStatus.PAYMENT_COMPLETED.getValue().equals(defaultResponse.get("order_status"))) {
                    defaultResponse.put("order_status", Enums.PaymentStatus.PRE_AUTH_COMPLETED.getValue());
                }
                String tarih = safeStr(dtBilgi, "Tarih");
                defaultResponse.put("transaction_time", tarih);
                String totalIade = safeStr(dtBilgi, "Toplam_Iade_Tutar");
                if (totalIade != null) {
                    try {
                        if (Double.parseDouble(totalIade) > 0) {
                            defaultResponse.put("refund_amount", formatAmount(totalIade));
                            defaultResponse.put("refund_time", tarih);
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
                if (Enums.PaymentStatus.CANCELED.getValue().equals(defaultResponse.get("order_status"))) {
                    defaultResponse.put("cancel_time", tarih);
                }
                Object captureAmt = defaultResponse.get("capture_amount");
                defaultResponse.put("capture", firstAmount != null && firstAmount.equals(captureAmt));
                defaultResponse.put("capture_time", Boolean.TRUE.equals(defaultResponse.get("capture")) ? tarih : null);
            }
        }

        return defaultResponse;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException Param does not support order history
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapOrderHistoryResponse is not implemented for ParamPos.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        Map<String, Object> rawResult = safeNestedMap(rawData, "TP_Islem_IzlemeResponse", "TP_Islem_IzlemeResult");
        String procReturnCode = rawResult != null ? getProcReturnCode(rawResult) : null;
        String status = isApproved(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        List<Map<String, Object>> transactions = new ArrayList<>();
        if (TX_APPROVED.equals(status)) {
            Map<String, Object> newDataSet = safeNestedMap(rawResult, "DT_Bilgi", "diffgr:diffgram", "NewDataSet");
            Object dtBilgiObj = newDataSet != null ? newDataSet.get("Temp") : null;
            if (dtBilgiObj instanceof List<?> list) {
                List<Map<String, Object>> temp = new ArrayList<>();
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> tx = (Map<String, Object>) m;
                        temp.add(mapSingleHistoryTransaction(emptyStringsToNull(tx)));
                    }
                }
                for (int i = temp.size() - 1; i >= 0; i--) {
                    transactions.add(temp.get(i));
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("proc_return_code", procReturnCode);
        result.put("error_code", null);
        result.put("error_message", null);
        result.put("status", status);
        result.put("status_detail", null);
        result.put("trans_count", transactions.size());
        result.put("transactions", transactions);
        result.put("all", rawData);

        if (!TX_APPROVED.equals(status) && rawResult != null) {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(rawResult, "Sonuc_Str"));
        }

        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Param: checks {@code "1"}.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return "1".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Param: reads {@code mdStatus}.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return raw3DAuthData != null ? raw3DAuthData.get("mdStatus") : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Param: reads {@code Sonuc} or {@code TURKPOS_RETVAL_Sonuc} as integer string.
     * Returns the integer value as a string.</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        if (rawData == null) {
            return null;
        }
        Object v = rawData.get("Sonuc");
        if (v == null) {
            v = rawData.get("TURKPOS_RETVAL_Sonuc");
        }
        return v != null ? v.toString() : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Amount format: comma-decimal, no division (e.g., {@code "1056,20"} → {@code 1056.20}).</p>
     */
    @Override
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
     * Returns {@code true} when the proc return code represents an approved transaction.
     *
     * <p>Param: checks integer {@code > 0}.</p>
     *
     * @param procReturnCode raw code string
     * @return true if approved
     */
    private boolean isApproved(String procReturnCode) {
        if (procReturnCode == null) {
            return false;
        }
        try {
            return Integer.parseInt(procReturnCode) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Returns {@code true} when {@code Islem_ID} in the pay result is a positive integer.
     *
     * @param payResult pay result map
     * @return true if Islem_ID > 0
     */
    private boolean isApprovedWithId(Map<String, Object> payResult) {
        if (payResult == null) {
            return false;
        }
        String id = safeStr(payResult, "Islem_ID");
        if (id == null) {
            return false;
        }
        try {
            return Integer.parseInt(id) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Returns {@code true} when the string represents a positive integer.
     *
     * @param s string to test
     * @return true if parseable as int > 0
     */
    private boolean isPositiveInt(String s) {
        if (s == null) {
            return false;
        }
        try {
            return Integer.parseInt(s) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Extracts the payment result sub-map based on transaction type and currency.
     *
     * @param rawData raw response
     * @param txType  transaction type
     * @param order   current order (for currency check)
     * @return payment result map
     */
    private Map<String, Object> extractPayResult(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        String currency = order != null ? order.getCurrency().getCode() : "TRY";
        if (txType == Enums.TransactionType.PAY_PRE_AUTH) {
            return safeNestedMap(rawData, "TP_Islem_Odeme_OnProv_WMDResponse", "TP_Islem_Odeme_OnProv_WMDResult");
        }
        if (txType == Enums.TransactionType.PAY_POST_AUTH) {
            return safeNestedMap(rawData, "TP_Islem_Odeme_OnProv_KapaResponse", "TP_Islem_Odeme_OnProv_KapaResult");
        }
        if (!"TRY".equals(currency)) {
            return safeNestedMap(rawData, "TP_Islem_Odeme_WDResponse", "TP_Islem_Odeme_WDResult");
        }
        return safeNestedMap(rawData, "TP_WMD_UCDResponse", "TP_WMD_UCDResult");
    }

    /**
     * Extracts the cancel/refund result sub-map.
     *
     * @param rawData raw response
     * @return cancel result map
     */
    private Map<String, Object> extractCancelResult(Map<String, Object> rawData) {
        Map<String, Object> result = safeNestedMap(rawData, "TP_Islem_Iptal_Iade_Kismi2Response", "TP_Islem_Iptal_Iade_Kismi2Result");
        if (result != null) {
            return result;
        }
        return safeNestedMap(rawData, "TP_Islem_Iptal_OnProvResponse", "TP_Islem_Iptal_OnProvResult");
    }

    /**
     * Maps a single history transaction from the account-level history response.
     *
     * @param rawTx raw transaction map
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleHistoryTransaction(Map<String, Object> rawTx) {
        String procReturnCode = getProcReturnCode(rawTx);
        String status = isApproved(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> tx = getDefaultOrderHistoryTxResponse();
        tx.put("proc_return_code", procReturnCode);
        tx.put("order_id", safeStr(rawTx, "ORJ_ORDER_ID"));
        tx.put("transaction_time", safeStr(rawTx, "Tarih"));
        tx.put("transaction_type", mapHistoryTxType(safeStr(rawTx, "Tip_Str")));
        tx.put("status", status);

        if (TX_APPROVED.equals(status)) {
            String pb = safeStr(rawTx, "PB");
            tx.put("currency", pb != null ? mapCurrencyAlphaCode(pb) : null);
            String tutarStr = safeStr(rawTx, "Tutar");
            Double amount = tutarStr != null ? formatAmount(tutarStr) : null;

            if (Enums.TransactionType.PAY_AUTH.getValue().equals(tx.get("transaction_type"))) {
                tx.put("first_amount", amount);
                tx.put("capture_amount", amount);
                tx.put("capture", true);
                tx.put("capture_time", safeStr(rawTx, "Tarih"));
            }

            String totalIade = safeStr(rawTx, "Toplam_Iade_Tutar");
            if (totalIade != null) {
                try {
                    if (Double.parseDouble(totalIade) > 0) {
                        tx.put("refund_amount", formatAmount(totalIade));
                    }
                } catch (NumberFormatException ignored) {
                }
            }

            if (Enums.TransactionType.CANCEL.getValue().equals(tx.get("transaction_type")) && amount != null && amount < 0) {
                tx.put("refund_amount", tx.get("first_amount"));
            }

            String islemGuvenlik = safeStr(rawTx, "Islem_Guvenlik");
            tx.put("payment_model", resolvePaymentModel(islemGuvenlik) != null
                    ? resolvePaymentModel(islemGuvenlik).getValue() : null);
        } else {
            tx.put("error_code", procReturnCode);
            tx.put("error_message", safeStr(rawTx, "Sonuc_Str"));
        }

        return tx;
    }

    /**
     * Maps a 3D payment provision response (used inside map3DPaymentData).
     *
     * @param rawPaymentData raw provision response
     * @param txType         transaction type
     * @param order          current order
     * @return normalized response map
     */
    private Map<String, Object> map3DPaymentResponseCommon(
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType,
            Order order
    ) {
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_SECURE);
        if (rawPaymentData.isEmpty()) {
            return defaultResponse;
        }

        rawPaymentData = emptyStringsToNull(rawPaymentData);
        Map<String, Object> payResult = safeNestedMap(rawPaymentData, "TP_WMD_PayResponse", "TP_WMD_PayResult");
        if (payResult == null) {
            return defaultResponse;
        }

        String procReturnCode = getProcReturnCode(payResult);
        String status = TX_DECLINED;
        String dekontId = safeStr(payResult, "Dekont_ID");
        if (isApproved(procReturnCode) && isPositiveInt(dekontId)) {
            status = TX_APPROVED;
        }

        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        mapped.put("error_message", TX_APPROVED.equals(status) ? null
                : firstSafeStr(payResult, "Sonuc_Ack", "Bank_HostMsg"));
        mapped.put("all", rawPaymentData);

        if (TX_APPROVED.equals(status)) {
            mapped.put("order_id", safeStr(payResult, "Siparis_ID"));
            mapped.put("transaction_id", safeStr(payResult, "Bank_Trans_ID"));
            mapped.put("auth_code", safeStr(payResult, "Bank_AuthCode"));
            mapped.put("ref_ret_num", safeStr(payResult, "Bank_HostRefNum"));
            mapped.put("currency", order != null ? order.getCurrency().getCode() : null);
            mapped.put("transaction_time", "now");
        }

        return mergePreferNonNull(defaultResponse, mapped);
    }

    /**
     * Maps Param history type string to standard tx type value.
     *
     * @param tipStr raw type string (e.g., {@code "Satış"}, {@code "İptal"})
     * @return standard transaction type value or {@code null}
     */
    private String mapHistoryTxType(String tipStr) {
        if (tipStr == null) {
            return null;
        }
        return HISTORY_TX_MAPPINGS.get(tipStr);
    }

    /**
     * Returns the first non-null string value for the given keys from a map.
     *
     * @param map  source map
     * @param keys keys to try in order
     * @return first non-null string value or {@code null}
     */
    private String firstSafeStr(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            String v = safeStr(map, key);
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    /**
     * Safely reads a nested map traversing the given successive keys.
     *
     * @param map  root map
     * @param keys successive keys
     * @return nested map or {@code null}
     */
    private Map<String, Object> safeNestedMap(Map<String, Object> map, String... keys) {
        Map<String, Object> current = map;
        for (String key : keys) {
            current = safeMap(current, key);
            if (current == null) {
                return null;
            }
        }
        return current;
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
