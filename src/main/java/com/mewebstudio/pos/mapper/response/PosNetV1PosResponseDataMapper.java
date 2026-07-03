package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * PosNetV1PosResponseDataMapper.
 *
 * <p>Normalizes Yapı Kredi PosNet V1 API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "00"} in {@code ServiceResponseData.ResponseCode} (nested)</li>
 *   <li>is3dAuthSuccess: checks {@code "1"}</li>
 *   <li>extractMdStatus: reads {@code MdStatus}</li>
 *   <li>mapRefundResponse delegates to mapCancelResponse</li>
 *   <li>map3DPayResponseData and map3DHostResponseData throw {@link UnsupportedOperationException}</li>
 *   <li>Amount format (payment): integer cents / 100 (e.g., {@code "100001"} → {@code 1000.01})</li>
 *   <li>Amount format (status): comma-decimal string (e.g., {@code "1,16"} → {@code 1.16})</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class PosNetV1PosResponseDataMapper extends AbstractResponseDataMapper {
    private static final Map<String, Enums.PaymentStatus> ORDER_STATUS_MAPPINGS = Map.of(
            Enums.TransactionType.PAY_AUTH.getValue(), Enums.PaymentStatus.PAYMENT_COMPLETED,
            Enums.TransactionType.CANCEL.getValue(), Enums.PaymentStatus.CANCELED,
            Enums.TransactionType.REFUND.getValue(), Enums.PaymentStatus.FULLY_REFUNDED
    );

    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public PosNetV1PosResponseDataMapper() {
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
        logger.debug("PosNetV1: mapping payment response");
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawData == null || rawData.isEmpty()) {
            return defaultResponse;
        }
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        String status = TX_DECLINED;
        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && TX_APPROVED.equals(getStatusDetail(procReturnCode))) {
            status = TX_APPROVED;
        }

        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("order_id", order != null ? order.getId() : null);
        mapped.put("currency", order != null ? order.getCurrency().getCode() : null);
        mapped.put("amount", order != null ? order.getAmount().doubleValue() : null);
        mapped.put("transaction_id", null);
        mapped.put("auth_code", safeStr(rawData, "AuthCode"));
        mapped.put("ref_ret_num", safeStr(rawData, "ReferenceCode"));
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("status_detail", getStatusDetail(procReturnCode));
        mapped.put("error_code", !TX_APPROVED.equals(status) ? procReturnCode : null);
        Map<String, Object> serviceResponseData = safeMap(rawData, "ServiceResponseData");
        mapped.put("error_message", !TX_APPROVED.equals(status)
                ? safeStr(serviceResponseData, "ResponseDescription") : null);
        mapped.put("all", rawData);

        if (TX_APPROVED.equals(status)) {
            Map<String, Object> installmentData = safeMap(rawData, "InstallmentData");
            mapped.put("installment_count", mapInstallment(installmentData != null
                    ? safeStr(installmentData, "InstallmentCount") : null));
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
        boolean threeDAuthApproved = is3dAuthSuccess(mdStatus);
        String transactionSecurity = mdStatus != null ? mapResponseTransactionSecurity(mdStatus) : null;

        Map<String, Object> threeDResponse = new LinkedHashMap<>();
        threeDResponse.put("order_id", order != null ? order.getId() : null);
        threeDResponse.put("remote_order_id", safeStr(raw3D, "OrderId"));
        threeDResponse.put("transaction_security", transactionSecurity);
        threeDResponse.put("masked_number", safeStr(raw3D, "CCPrefix"));
        threeDResponse.put("proc_return_code", null);
        String currencyCode = safeStr(raw3D, "CurrencyCode");
        threeDResponse.put("currency", currencyCode != null ? mapCurrencyByNumericCode(currencyCode) : null);
        threeDResponse.put("status", TX_DECLINED);
        threeDResponse.put("md_status", mdStatus);
        threeDResponse.put("md_error_message", threeDAuthApproved ? null : safeStr(raw3D, "MdErrorMessage"));
        String amount = safeStr(raw3D, "Amount");
        threeDResponse.put("amount", amount != null ? formatAmount(amount) : null);
        threeDResponse.put("3d_all", raw3DAuthData);

        Map<String, Object> paymentResponseData = map3DPaymentResponseCommon(
                rawPaymentData != null ? rawPaymentData : new LinkedHashMap<>(), txType);

        return mergePreferNonNull(threeDResponse, paymentResponseData);
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNetV1 does not support 3D Pay
     */
    @Override
    public Map<String, Object> map3DPayResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DPayResponseData is not implemented for PosNetV1.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNetV1 does not support 3D Host
     */
    @Override
    public Map<String, Object> map3DHostResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DHostResponseData is not implemented for PosNetV1.");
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
        Map<String, Object> serviceResponseData = safeMap(rawData, "ServiceResponseData");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("auth_code", null);
        result.put("transaction_id", null);
        result.put("ref_ret_num", null);
        result.put("group_id", null);
        result.put("transaction_type", null);
        result.put("proc_return_code", procReturnCode);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("error_code", !TX_APPROVED.equals(status) ? procReturnCode : null);
        result.put("error_message", !TX_APPROVED.equals(status)
                ? safeStr(serviceResponseData, "ResponseDescription") : null);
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
        String status = TX_DECLINED;
        if ("0000".equals(procReturnCode)) {
            status = TX_APPROVED;
        }

        Map<String, Object> defaultResponse = getDefaultStatusResponse(rawData);
        Map<String, Object> serviceResponseData = safeMap(rawData, "ServiceResponseData");
        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", getStatusDetail(procReturnCode));
        defaultResponse.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        defaultResponse.put("error_message", TX_APPROVED.equals(status) ? null
                : safeStr(serviceResponseData, "ResponseDescription"));

        if (TX_APPROVED.equals(status)) {
            Object transactionDataObj = rawData.get("TransactionData");
            if (transactionDataObj instanceof java.util.List<?> list) {
                Map<String, Object> rawTx = null;
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> txMap = (Map<String, Object>) m;
                        if ("1".equals(safeStr(txMap, "TransactionStatus"))) {
                            rawTx = txMap;
                            break;
                        }
                    }
                }

                if (rawTx != null) {
                    String amt = safeStr(rawTx, "Amount");
                    defaultResponse.put("first_amount", amt != null ? formatStatusAmount(amt) : null);
                    defaultResponse.put("transaction_time", safeStr(rawTx, "TransactionDate"));
                    String currCode = safeStr(rawTx, "CurrencyCode");
                    defaultResponse.put("currency", currCode != null ? mapCurrencyByNumericCode(currCode) : null);
                    defaultResponse.put("masked_number", safeStr(rawTx, "CardNo"));
                    defaultResponse.put("order_id", safeStr(rawTx, "OrderId"));
                    String txTypeMapped = safeStr(rawTx, "TransactionType");
                    defaultResponse.put("transaction_type", txTypeMapped);
                    Enums.PaymentStatus orderStatus = txTypeMapped != null
                            ? ORDER_STATUS_MAPPINGS.get(txTypeMapped) : null;
                    defaultResponse.put("order_status", orderStatus != null ? orderStatus.getValue() : null);

                    if (orderStatus == Enums.PaymentStatus.FULLY_REFUNDED) {
                        defaultResponse.put("refund_time", safeStr(rawTx, "TransactionDate"));
                    } else if (orderStatus == Enums.PaymentStatus.CANCELED) {
                        defaultResponse.put("cancel_time", safeStr(rawTx, "TransactionDate"));
                    }
                }
            }
        }

        return defaultResponse;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNetV1 does not support history
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapHistoryResponse is not implemented for PosNetV1.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PosNetV1 does not support order history
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapOrderHistoryResponse is not implemented for PosNetV1.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>PosNetV1: checks {@code "1"}.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return "1".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>PosNetV1: reads {@code MdStatus}.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return raw3DAuthData != null ? raw3DAuthData.get("MdStatus") : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>PosNetV1 uses {@code ServiceResponseData.ResponseCode} (nested).</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        Map<String, Object> serviceResponseData = safeMap(rawData, "ServiceResponseData");
        return safeStr(serviceResponseData, "ResponseCode");
    }

    /**
     * {@inheritDoc}
     *
     * <p>PosNetV1 payment amount format: integer cents / 100 (e.g., {@code "100001"} → {@code 1000.01}).</p>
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
    private Map<String, Object> map3DPaymentResponseCommon(
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType
    ) {
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_SECURE);
        if (rawPaymentData == null || rawPaymentData.isEmpty()) {
            return defaultResponse;
        }
        rawPaymentData = emptyStringsToNull(rawPaymentData);
        String procReturnCode = getProcReturnCode(rawPaymentData);
        String status = TX_DECLINED;
        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && TX_APPROVED.equals(getStatusDetail(procReturnCode))) {
            status = TX_APPROVED;
        }

        Map<String, Object> serviceResponseData = safeMap(rawPaymentData, "ServiceResponseData");
        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("transaction_id", null);
        mapped.put("auth_code", safeStr(rawPaymentData, "AuthCode"));
        mapped.put("ref_ret_num", safeStr(rawPaymentData, "ReferenceCode"));
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("status_detail", getStatusDetail(procReturnCode));
        mapped.put("error_code", !TX_APPROVED.equals(status) ? procReturnCode : null);
        mapped.put("error_message", !TX_APPROVED.equals(status)
                ? safeStr(serviceResponseData, "ResponseDescription") : null);
        mapped.put("all", rawPaymentData);

        if (TX_APPROVED.equals(status)) {
            Map<String, Object> installmentData = safeMap(rawPaymentData, "InstallmentData");
            mapped.put("installment_count", mapInstallment(installmentData != null
                    ? safeStr(installmentData, "InstallmentCount") : null));
            mapped.put("transaction_time", "now");
        }

        return mergePreferNonNull(defaultResponse, mapped);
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
