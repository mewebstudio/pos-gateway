package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * PayFlexV4PosResponseDataMapper.
 *
 * <p>Normalizes VakıfBank PayFlex V4 API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "0000"} in {@code ResultCode}</li>
 *   <li>is3dAuthSuccess: checks {@code "Y"}</li>
 *   <li>extractMdStatus: reads {@code Status}</li>
 *   <li>mapRefundResponse delegates to mapCancelResponse</li>
 *   <li>map3DPayResponseData and map3DHostResponseData throw {@link UnsupportedOperationException}</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class PayFlexV4PosResponseDataMapper extends AbstractResponseDataMapper {
    /**
     * Success code for PayFlex V4.
     */
    public static final String PROCEDURE_SUCCESS_CODE = "0000";

    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public PayFlexV4PosResponseDataMapper() {
        codes.put(PROCEDURE_SUCCESS_CODE, TX_APPROVED);
        codes.put("0312", "reject");
        codes.put("1083", "invalid_transaction");
        codes.put("1059", "invalid_transaction");
        codes.put("9039", "invalid_credentials");
        codes.put("9065", "invalid_credentials");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        logger.debug("PayFlexV4: mapping payment response");
        rawData = emptyStringsToNull(rawData);
        Map<String, Object> response = getCommonPaymentResponse(rawData, txType);
        response.put("order_id", safeStr(rawData, "OrderId"));
        String currencyCode = safeStr(rawData, "CurrencyCode");
        response.put("currency", currencyCode != null ? mapCurrencyByNumericCode(currencyCode) : null);
        String tlAmount = safeStr(rawData, "TLAmount");
        response.put("amount", tlAmount != null ? formatAmount(tlAmount) : null);
        response.put("transaction_type", null);

        if (TX_APPROVED.equals(response.get("status"))) {
            response.put("transaction_id", safeStr(rawData, "TransactionId"));
            String hostDate = safeStr(rawData, "HostDate");
            if (hostDate != null && hostDate.length() == 10) {
                hostDate = java.time.Year.now().getValue() + hostDate;
            }
            response.put("transaction_time", hostDate);
            response.put("auth_code", safeStr(rawData, "AuthCode"));
            response.put("ref_ret_num", safeStr(rawData, "TransactionId"));
            response.put("batch_num", safeStr(rawData, "BatchNo"));
        }

        return response;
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
        String threeDAuthStatus = is3dAuthSuccess(mdStatus) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> paymentResponseData;
        if (TX_APPROVED.equals(threeDAuthStatus) && rawPaymentData != null) {
            paymentResponseData = mapPaymentResponse(rawPaymentData, txType, order);
        } else {
            paymentResponseData = getDefaultPaymentResponse(txType, null);
        }

        Map<String, Object> threeDResponse = new LinkedHashMap<>();
        threeDResponse.put("eci", safeStr(raw3D, "Eci"));
        threeDResponse.put("cavv", safeStr(raw3D, "Cavv"));
        threeDResponse.put("auth_code", null);
        threeDResponse.put("order_id", safeStr(raw3D, "VerifyEnrollmentRequestId"));
        threeDResponse.put("status", threeDAuthStatus);
        String purchCurrency = safeStr(raw3D, "PurchCurrency");
        threeDResponse.put("currency", paymentResponseData.getOrDefault("currency",
                purchCurrency != null ? mapCurrencyByNumericCode(purchCurrency) : null));
        threeDResponse.put("installment_count", paymentResponseData.containsKey("installment_count")
                && paymentResponseData.get("installment_count") != null
                ? paymentResponseData.get("installment_count")
                : mapInstallment(safeStr(raw3D, "InstallmentCount")));
        threeDResponse.put("status_detail", null);
        threeDResponse.put("error_code", TX_DECLINED.equals(threeDAuthStatus) ? safeStr(raw3D, "ErrorCode") : null);
        threeDResponse.put("error_message", TX_DECLINED.equals(threeDAuthStatus) ? safeStr(raw3D, "ErrorMessage") : null);
        threeDResponse.put("md_status", mdStatus);
        threeDResponse.put("md_error_message", TX_DECLINED.equals(threeDAuthStatus) ? safeStr(raw3D, "ErrorMessage") : null);
        threeDResponse.put("transaction_security", null);
        threeDResponse.put("all", rawPaymentData);
        threeDResponse.put("3d_all", raw3DAuthData);

        return mergePreferNonNull(threeDResponse, paymentResponseData);
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexV4 does not support 3D Pay
     */
    @Override
    public Map<String, Object> map3DPayResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DPayResponseData is not implemented for PayFlexV4.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexV4 does not support 3D Host
     */
    @Override
    public Map<String, Object> map3DHostResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DHostResponseData is not implemented for PayFlexV4.");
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
        String resultCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(resultCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", safeStr(rawData, "TransactionId"));
        result.put("auth_code", TX_DECLINED.equals(status) ? null : safeStr(rawData, "AuthCode"));
        result.put("ref_ret_num", safeStr(rawData, "Rrn"));
        result.put("proc_return_code", resultCode);
        result.put("transaction_id", safeStr(rawData, "TransactionId"));
        result.put("error_code", TX_DECLINED.equals(status) ? resultCode : null);
        result.put("error_message", TX_DECLINED.equals(status) ? safeStr(rawData, "ResultDetail") : null);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(resultCode));
        result.put("all", rawData);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapStatusResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        Map<String, Object> responseInfo = safeMap(rawData, "ResponseInfo");
        String procReturnCode = responseInfo != null ? safeStr(responseInfo, "ResponseCode") : null;
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> defaultResponse = getDefaultStatusResponse(rawData);
        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", getStatusDetail(procReturnCode));

        if (TX_DECLINED.equals(status)) {
            defaultResponse.put("error_code", procReturnCode);
            defaultResponse.put("error_message", responseInfo != null ? safeStr(responseInfo, "ResponseMessage") : null);
            return defaultResponse;
        }

        Map<String, Object> txResultInfoOuter = safeMap(rawData, "TransactionSearchResultInfo");
        Map<String, Object> txResultInfo = txResultInfoOuter != null
                ? safeMap(txResultInfoOuter, "TransactionSearchResultInfo") : null;

        if (txResultInfo != null) {
            String orderProcCode = getProcReturnCode(txResultInfo);
            String orderStatus = Enums.PaymentStatus.PAYMENT_COMPLETED.getValue();
            if ("true".equals(safeStr(txResultInfo, "IsCanceled"))) {
                orderStatus = Enums.PaymentStatus.CANCELED.getValue();
            } else if ("true".equals(safeStr(txResultInfo, "IsReversed"))) {
                orderStatus = "REVERSED";
            } else if ("true".equals(safeStr(txResultInfo, "IsRefunded"))) {
                orderStatus = Enums.PaymentStatus.FULLY_REFUNDED.getValue();
            }

            defaultResponse.put("order_id", safeStr(txResultInfo, "OrderId"));
            defaultResponse.put("auth_code", safeStr(txResultInfo, "AuthCode"));
            defaultResponse.put("transaction_id", safeStr(txResultInfo, "TransactionId"));
            defaultResponse.put("ref_ret_num", safeStr(txResultInfo, "Rrn"));
            defaultResponse.put("order_status", orderStatus);
            defaultResponse.put("currency", safeStr(txResultInfo, "AmountCode") != null
                    ? mapCurrencyByNumericCode(safeStr(txResultInfo, "AmountCode")) : null);
            String txAmount = safeStr(txResultInfo, "CurrencyAmount");
            if (txAmount == null) {
                txAmount = safeStr(txResultInfo, "Amount");
            }
            defaultResponse.put("first_amount", txAmount != null ? formatAmount(txAmount) : null);
            defaultResponse.put("capture_amount", null);
            defaultResponse.put("status", PROCEDURE_SUCCESS_CODE.equals(orderProcCode) ? TX_APPROVED : TX_DECLINED);
            defaultResponse.put("error_code", PROCEDURE_SUCCESS_CODE.equals(orderProcCode) ? null : safeStr(txResultInfo, "HostResultCode"));
            defaultResponse.put("error_message", PROCEDURE_SUCCESS_CODE.equals(orderProcCode) ? null : safeStr(txResultInfo, "ResponseMessage"));
        }

        return defaultResponse;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexV4 does not support order history
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapOrderHistoryResponse is not implemented for PayFlexV4.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexV4 does not support history
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapHistoryResponse is not implemented for PayFlexV4.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>PayFlexV4: {@code "Y"} = 3D Secure, {@code "A"} = Half 3D Secure.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return "Y".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>PayFlexV4: reads the {@code Status} field.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return raw3DAuthData != null ? raw3DAuthData.get("Status") : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>PayFlexV4 uses {@code ResultCode} as the return code field.</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        return safeStr(rawData, "ResultCode");
    }

    /**
     * Builds a common payment response from raw data.
     *
     * @param responseData raw response map
     * @param txType       the transaction type
     * @return normalized partial response map
     */
    private Map<String, Object> getCommonPaymentResponse(Map<String, Object> responseData, Enums.TransactionType txType) {
        String resultCode = getProcReturnCode(responseData);
        String status = PROCEDURE_SUCCESS_CODE.equals(resultCode) ? TX_APPROVED : TX_DECLINED;

        String threeDSecureType = safeStr(responseData, "ThreeDSecureType");
        Enums.PaymentModel paymentModel = resolvePaymentModel(threeDSecureType);

        Map<String, Object> response = getDefaultPaymentResponse(txType, paymentModel);
        response.put("proc_return_code", resultCode);
        response.put("status", status);
        response.put("status_detail", getStatusDetail(resultCode));
        response.put("error_code", TX_DECLINED.equals(status) ? resultCode : null);
        response.put("error_message", TX_DECLINED.equals(status) ? safeStr(responseData, "ResultDetail") : null);
        response.put("all", responseData);
        return response;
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
