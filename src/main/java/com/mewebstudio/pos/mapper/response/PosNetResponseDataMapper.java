package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PosNetResponseDataMapper.
 *
 * <p>Normalizes Yapı Kredi PosNet API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "1"} in {@code approved}</li>
 *   <li>is3dAuthSuccess: accepts {@code "1"}, {@code "2"}, {@code "3"}, {@code "4"}</li>
 *   <li>extractMdStatus: reads {@code oosResolveMerchantDataResponse.mdStatus} (nested)</li>
 *   <li>mapRefundResponse delegates to mapCancelResponse</li>
 *   <li>map3DPayResponseData and map3DHostResponseData throw {@link UnsupportedOperationException}</li>
 *   <li>Amount format (payment): integer cents / 100 (e.g., {@code "100001"} → {@code 1000.01})</li>
 *   <li>Amount format (status): comma-decimal string (e.g., {@code "1,16"} → {@code 1.16})</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class PosNetResponseDataMapper extends AbstractResponseDataMapper {
    /**
     * Success code for PosNet.
     */
    public static final String PROCEDURE_SUCCESS_CODE = "1";

    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public PosNetResponseDataMapper() {
        codes.put(PROCEDURE_SUCCESS_CODE, TX_APPROVED);
        codes.put("0", "declined");
        codes.put("2", "declined");
        codes.put("0001", "bank_call");
        codes.put("0005", "reject");
        codes.put("0007", "bank_call");
        codes.put("0012", "reject");
        codes.put("0014", "reject");
        codes.put("0030", "bank_call");
        codes.put("0041", "reject");
        codes.put("0043", "reject");
        codes.put("0051", "reject");
        codes.put("0053", "bank_call");
        codes.put("0054", "reject");
        codes.put("0057", "reject");
        codes.put("0058", "reject");
        codes.put("0062", "reject");
        codes.put("0065", "reject");
        codes.put("0091", "bank_call");
        codes.put("0123", "transaction_not_found");
        codes.put("0444", "bank_call");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        logger.debug("PosNet: mapping payment response");
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawData == null || rawData.isEmpty()) {
            return defaultResponse;
        }

        rawData = emptyStringsToNull(rawData);
        String errorCode = safeStr(rawData, "respCode");
        String procReturnCode = getProcReturnCode(rawData);
        String status = TX_DECLINED;
        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && errorCode == null) {
            status = TX_APPROVED;
        }

        defaultResponse.put("order_id", order != null ? order.getId() : null);
        defaultResponse.put("currency", order != null ? order.getCurrency().getCode() : null);
        defaultResponse.put("amount", order != null ? order.getAmount().doubleValue() : null);
        defaultResponse.put("auth_code", safeStr(rawData, "authCode"));
        defaultResponse.put("ref_ret_num", safeStr(rawData, "hostlogkey"));
        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", getStatusDetail(errorCode != null ? errorCode : procReturnCode));
        defaultResponse.put("error_code", errorCode);
        defaultResponse.put("error_message", safeStr(rawData, "respText"));
        defaultResponse.put("all", rawData);

        if (TX_APPROVED.equals(status)) {
            Map<String, Object> instInfo = safeMap(rawData, "instInfo");
            defaultResponse.put("installment_count", mapInstallment(instInfo != null ? safeStr(instInfo, "inst1") : null));
            defaultResponse.put("transaction_time", "now");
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
        Map<String, Object> raw3D = emptyStringsToNull(toObjectMap(raw3DAuthData));
        String procReturnCode = getProcReturnCode(raw3D);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_SECURE);

        if (!raw3D.containsKey("oosResolveMerchantDataResponse")) {
            defaultResponse.put("proc_return_code", procReturnCode);
            defaultResponse.put("error_code", safeStr(raw3D, "respCode"));
            defaultResponse.put("error_message", safeStr(raw3D, "respText"));
            defaultResponse.put("3d_all", raw3DAuthData);
            return defaultResponse;
        }

        Map<String, Object> oosResolve = safeMap(raw3D, "oosResolveMerchantDataResponse");
        String mdStatus = extractMdStatus(raw3DAuthData);
        String transactionSecurity = mdStatus != null ? mapResponseTransactionSecurity(mdStatus) : null;

        Map<String, Object> threeDResponse = new LinkedHashMap<>();
        threeDResponse.put("order_id", order != null ? order.getId() : null);
        threeDResponse.put("remote_order_id", oosResolve != null ? safeStr(oosResolve, "xid") : null);
        threeDResponse.put("transaction_security", transactionSecurity);
        String amount = oosResolve != null ? safeStr(oosResolve, "amount") : null;
        threeDResponse.put("amount", amount != null ? formatAmount(amount) : null);
        String currency = oosResolve != null ? safeStr(oosResolve, "currency") : null;
        threeDResponse.put("currency", currency != null ? mapCurrencyByNumericCode(currency) : null);
        threeDResponse.put("proc_return_code", procReturnCode);
        threeDResponse.put("status", status);
        threeDResponse.put("status_detail", getStatusDetail(procReturnCode));
        threeDResponse.put("md_status", mdStatus);
        threeDResponse.put("md_error_message", oosResolve != null ? safeStr(oosResolve, "mdErrorMessage") : null);
        threeDResponse.put("3d_all", raw3DAuthData);

        Map<String, Object> paymentResponseData;
        if (rawPaymentData == null) {
            paymentResponseData = defaultResponse;
        } else {
            paymentResponseData = map3dPaymentResponseCommon(rawPaymentData, txType);
        }

        return mergePreferNonNull(threeDResponse, paymentResponseData);
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNet does not support 3D Pay
     */
    @Override
    public Map<String, Object> map3DPayResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DPayResponseData is not implemented for PosNet.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNet does not support 3D Host
     */
    @Override
    public Map<String, Object> map3DHostResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DHostResponseData is not implemented for PosNet.");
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
        String errorCode = safeStr(rawData, "respCode");
        String procReturnCode = getProcReturnCode(rawData);
        String status = TX_DECLINED;
        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && rawData != null && errorCode == null) {
            status = TX_APPROVED;
        }

        Map<String, Object> results = new LinkedHashMap<>();
        results.put("auth_code", null);
        results.put("transaction_id", null);
        results.put("ref_ret_num", null);
        results.put("group_id", null);
        results.put("date", null);
        results.put("transaction_type", safeStr(rawData, "state"));
        results.put("proc_return_code", procReturnCode);
        results.put("status", status);
        results.put("status_detail", getStatusDetail(procReturnCode));
        results.put("error_code", errorCode);
        results.put("error_message", safeStr(rawData, "respText"));
        results.put("all", rawData);

        Map<String, Object> transactionDetails = safeMap(rawData, "transaction");
        if (transactionDetails != null) {
            results.put("auth_code", safeStr(transactionDetails, "authCode"));
            results.put("transaction_id", null);
            results.put("ref_ret_num", safeStr(transactionDetails, "hostlogkey"));
            results.put("date", safeStr(transactionDetails, "tranDate"));
        }

        return results;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapStatusResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String errorCode = safeStr(rawData, "respCode");
        String procReturnCode = getProcReturnCode(rawData);
        String status = TX_DECLINED;
        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && rawData.containsKey("transactions") && errorCode == null) {
            status = TX_APPROVED;
        }

        Map<String, Object> defaultResponse = getDefaultStatusResponse(rawData);
        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", getStatusDetail(procReturnCode));
        defaultResponse.put("error_code", !TX_APPROVED.equals(status) ? errorCode : null);
        defaultResponse.put("error_message", !TX_APPROVED.equals(status) ? safeStr(rawData, "respText") : null);

        Map<String, Object> transactions = safeMap(rawData, "transactions");
        if (transactions != null) {
            Map<String, Object> transactionDetails = safeMap(transactions, "transaction");
            if (transactionDetails != null) {
                String currencyCode = safeStr(transactionDetails, "currencyCode");
                defaultResponse.put("currency", currencyCode != null ? mapCurrencyByNumericCode(currencyCode) : null);
                String amt = safeStr(transactionDetails, "amount");
                defaultResponse.put("first_amount", amt != null ? formatStatusAmount(amt) : null);
                String stateStr = safeStr(transactionDetails, "state");
                defaultResponse.put("transaction_type", stateStr);
                defaultResponse.put("order_id", safeStr(transactionDetails, "orderID"));
                defaultResponse.put("auth_code", safeStr(transactionDetails, "authCode"));
                defaultResponse.put("ref_ret_num", safeStr(transactionDetails, "hostlogkey"));
                defaultResponse.put("transaction_time", safeStr(transactionDetails, "tranDate"));
            }
        }

        return defaultResponse;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String errorCode = safeStr(rawData, "respCode");
        String procReturnCode = getProcReturnCode(rawData);
        String status = TX_DECLINED;
        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && rawData.containsKey("transactions") && errorCode == null) {
            status = TX_APPROVED;
        }

        String state = null;
        List<Map<String, Object>> refunds = new ArrayList<>();
        Map<String, Object> txResults = new LinkedHashMap<>();

        Map<String, Object> transactions = safeMap(rawData, "transactions");
        if (transactions != null) {
            Object transactionDetails = transactions.get("transaction");
            if (transactionDetails instanceof Map<?, ?>) {
                @SuppressWarnings("unchecked")
                Map<String, Object> td = (Map<String, Object>) transactionDetails;
                state = safeStr(td, "state");
                txResults.put("auth_code", safeStr(td, "authCode"));
                txResults.put("transaction_id", null);
                txResults.put("ref_ret_num", safeStr(td, "hostlogkey"));
                txResults.put("date", safeStr(td, "tranDate"));
            } else if (transactionDetails instanceof List<?> list) {
                for (int i = 0; i < list.size(); i++) {
                    if (!(list.get(i) instanceof Map<?, ?> m)) {
                        continue;
                    }
                    @SuppressWarnings("unchecked")
                    Map<String, Object> td = (Map<String, Object>) m;
                    if (i == 0) {
                        state = safeStr(td, "state");
                        txResults.put("auth_code", safeStr(td, "authCode"));
                        txResults.put("transaction_id", null);
                        txResults.put("ref_ret_num", safeStr(td, "hostlogkey"));
                        txResults.put("date", safeStr(td, "tranDate"));
                    } else {
                        String currCode = safeStr(td, "currencyCode");
                        Map<String, Object> refund = new LinkedHashMap<>();
                        refund.put("amount", safeStr(td, "amount") != null ? Double.parseDouble(safeStr(td, "amount")) : null);
                        refund.put("currency", currCode != null ? mapCurrencyByNumericCode(currCode) : null);
                        refund.put("auth_code", safeStr(td, "authCode"));
                        refund.put("date", safeStr(td, "tranDate"));
                        refunds.add(refund);
                    }
                }
            }
        }

        Map<String, Object> results = new LinkedHashMap<>();
        results.put("auth_code", null);
        results.put("transaction_id", null);
        results.put("ref_ret_num", null);
        results.put("group_id", null);
        results.put("date", null);
        results.put("transaction_type", state);
        results.put("proc_return_code", procReturnCode);
        results.put("status", status);
        results.put("status_detail", getStatusDetail(procReturnCode));
        results.put("error_code", errorCode);
        results.put("error_message", safeStr(rawData, "respText"));
        results.put("refunds", refunds);
        results.put("all", rawData);
        results.putAll(txResults);
        return results;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNet does not support history
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapHistoryResponse is not implemented for PosNet.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>PosNet: mdStatus {@code "1"}, {@code "2"}, {@code "3"}, {@code "4"} = success.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return "1".equals(mdStatus) || "2".equals(mdStatus) || "3".equals(mdStatus) || "4".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>PosNet: reads {@code oosResolveMerchantDataResponse.mdStatus} (nested).</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        if (raw3DAuthData == null) {
            return null;
        }
        Map<String, Object> objectMap = toObjectMap(raw3DAuthData);
        Map<String, Object> oosResolve = safeMap(objectMap, "oosResolveMerchantDataResponse");
        return oosResolve != null ? safeStr(oosResolve, "mdStatus") : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>PosNet uses {@code approved} as the return code field.</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        return safeStr(rawData, "approved");
    }

    /**
     * {@inheritDoc}
     *
     * <p>PosNet payment amount format: integer cents / 100 (e.g., {@code "100001"} → {@code 1000.01}).</p>
     */
    @Override
    protected double formatAmount(String amount) {
        if (amount == null || amount.isBlank()) {
            return 0.0;
        }
        try {
            return (int) Double.parseDouble(amount) / 100.0;
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * Parses a status/history amount string with comma-decimal format.
     *
     * <p>Example: {@code "1,16"} → {@code 1.16}.</p>
     *
     * @param amount raw amount string
     * @return parsed double
     */
    private double formatStatusAmount(String amount) {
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
     * Maps a 3D payment provision response for the {@code THREE_D_SECURE} model.
     *
     * @param rawPaymentData raw provision response
     * @param txType         transaction type
     * @return normalized response map
     */
    private Map<String, Object> map3dPaymentResponseCommon(
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType
    ) {
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_SECURE);
        if (rawPaymentData == null || rawPaymentData.isEmpty()) {
            return defaultResponse;
        }
        rawPaymentData = emptyStringsToNull(rawPaymentData);
        String errorCode = safeStr(rawPaymentData, "respCode");
        String procReturnCode = getProcReturnCode(rawPaymentData);
        String status = TX_DECLINED;
        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && errorCode == null) {
            status = TX_APPROVED;
        }

        defaultResponse.put("auth_code", safeStr(rawPaymentData, "authCode"));
        defaultResponse.put("ref_ret_num", safeStr(rawPaymentData, "hostlogkey"));
        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", getStatusDetail(errorCode != null ? errorCode : procReturnCode));
        defaultResponse.put("error_code", errorCode);
        defaultResponse.put("error_message", safeStr(rawPaymentData, "respText"));
        defaultResponse.put("all", rawPaymentData);

        if (TX_APPROVED.equals(status)) {
            Map<String, Object> instInfo = safeMap(rawPaymentData, "instInfo");
            defaultResponse.put("installment_count", mapInstallment(instInfo != null ? safeStr(instInfo, "inst1") : null));
            defaultResponse.put("transaction_time", "now");
        }
        return defaultResponse;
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
