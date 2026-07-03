package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.Map;

/**
 * PayFlexCPV4PosResponseDataMapper.
 *
 * <p>Normalizes VakıfBank PayFlex Common Payment V4 API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "0000"} in {@code Rc} or {@code ResultCode}</li>
 *   <li>is3dAuthSuccess: always returns {@code true}</li>
 *   <li>extractMdStatus: always returns {@code null}</li>
 *   <li>Only 3D Pay and 3D Host responses are supported; all others throw
 *       {@link UnsupportedOperationException}</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class PayFlexCPV4PosResponseDataMapper extends AbstractResponseDataMapper {
    /**
     * Success code for PayFlex CPV4.
     */
    public static final String PROCEDURE_SUCCESS_CODE = "0000";

    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public PayFlexCPV4PosResponseDataMapper() {
        codes.put(PROCEDURE_SUCCESS_CODE, TX_APPROVED);
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4 does not support non-3D payment responses
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        throw new UnsupportedOperationException("mapPaymentResponse is not implemented for PayFlexCPV4.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4 does not support 3D Secure provisioning
     */
    @Override
    public Map<String, Object> map3DPaymentData(
            Map<String, String> raw3DAuthData,
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DPaymentData is not implemented for PayFlexCPV4.");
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
        Map<String, Object> objectMap = toObjectMap(raw3DAuthData);
        objectMap = emptyStringsToNull(objectMap);

        Map<String, Object> response = getCommonPaymentResponse(objectMap, txType);
        response.put("md_status", null);
        response.put("md_error_message", null);
        response.put("transaction_security", null);
        response.put("transaction_id", safeStr(objectMap, "TransactionId"));
        response.put("masked_number", safeStr(objectMap, "MaskedPan"));

        if (TX_APPROVED.equals(response.get("status"))) {
            response.put("auth_code", safeStr(objectMap, "AuthCode"));
            response.put("ref_ret_num", safeStr(objectMap, "TransactionId"));
            response.put("order_id", safeStr(objectMap, "OrderID"));
            String amountCode = safeStr(objectMap, "AmountCode");
            response.put("currency", amountCode != null ? mapCurrencyByNumericCode(amountCode) : null);
            String amount = safeStr(objectMap, "Amount");
            response.put("amount", amount != null ? formatAmount(amount) : null);
            response.put("transaction_time", safeStr(objectMap, "HostDate"));
            response.put("installment_count", mapInstallment(safeStr(objectMap, "InstallmentCount")));
        }

        return response;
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
        Map<String, Object> response = map3DPayResponseData(raw3DAuthData, txType, order);
        response.put("payment_model", Enums.PaymentModel.THREE_D_HOST.getValue());
        return response;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4 does not support refund
     */
    @Override
    public Map<String, Object> mapRefundResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapRefundResponse is not implemented for PayFlexCPV4.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4 does not support cancel
     */
    @Override
    public Map<String, Object> mapCancelResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapCancelResponse is not implemented for PayFlexCPV4.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4 does not support status query
     */
    @Override
    public Map<String, Object> mapStatusResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapStatusResponse is not implemented for PayFlexCPV4.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4 does not support order history
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapOrderHistoryResponse is not implemented for PayFlexCPV4.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4 does not support history
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapHistoryResponse is not implemented for PayFlexCPV4.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>PayFlexCPV4: always returns {@code true} — 3D auth is always considered successful.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return true;
    }

    /**
     * {@inheritDoc}
     *
     * <p>PayFlexCPV4: always returns {@code null} — no mdStatus field exists.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>PayFlexCPV4 uses {@code Rc} or {@code ResultCode} as the return code field.</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        if (rawData == null) {
            return null;
        }
        String rc = safeStr(rawData, "Rc");
        return rc != null ? rc : safeStr(rawData, "ResultCode");
    }

    /**
     * Builds a common payment response from raw bank data for the {@code THREE_D_PAY} model.
     *
     * @param responseData raw response map
     * @param txType       the transaction type
     * @return normalized partial response map
     */
    private Map<String, Object> getCommonPaymentResponse(
            Map<String, Object> responseData,
            Enums.TransactionType txType
    ) {
        String resultCode = getProcReturnCode(responseData);
        String errorCode = safeStr(responseData, "ErrorCode");
        String errorMsg = null;
        String status = TX_DECLINED;

        if (errorCode != null) {
            resultCode = errorCode;
            errorMsg = firstNonNull(safeStr(responseData, "Message"), safeStr(responseData, "ResponseMessage"));
        } else if (PROCEDURE_SUCCESS_CODE.equals(resultCode)) {
            status = TX_APPROVED;
        } else {
            errorMsg = safeStr(responseData, "Message");
        }

        Map<String, Object> response = getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_PAY);
        response.put("proc_return_code", resultCode);
        response.put("status", status);
        response.put("status_detail", null);
        response.put("error_code", TX_DECLINED.equals(status) ? resultCode : null);
        response.put("error_message", errorMsg);
        response.put("all", responseData);
        return response;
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
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        if (source != null) {
            result.putAll(source);
        }
        return result;
    }
}
