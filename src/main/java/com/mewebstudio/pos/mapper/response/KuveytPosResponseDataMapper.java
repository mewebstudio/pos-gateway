package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * KuveytPosResponseDataMapper.
 *
 * <p>Normalizes Kuveyt Türk Virtual POS API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "00"} in {@code ResponseCode}</li>
 *   <li>is3dAuthSuccess: checks if mdStatus equals {@code "00"}</li>
 *   <li>extractMdStatus: uses {@code getProcReturnCode}</li>
 *   <li>Amount format: integer cents / 100 (e.g., {@code "101"} → {@code 1.01})</li>
 *   <li>Currency: padded to 4 chars (e.g., {@code "949"} → {@code "0949"})</li>
 *   <li>map3DPayResponseData and map3DHostResponseData throw {@link UnsupportedOperationException}</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class KuveytPosResponseDataMapper extends AbstractResponseDataMapper {
    private static final Map<Integer, Enums.PaymentStatus> ORDER_STATUS_MAPPINGS = Map.of(
            1, Enums.PaymentStatus.PAYMENT_COMPLETED,
            4, Enums.PaymentStatus.FULLY_REFUNDED,
            5, Enums.PaymentStatus.PARTIALLY_REFUNDED,
            6, Enums.PaymentStatus.CANCELED
    );

    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public KuveytPosResponseDataMapper() {
        codes.put(PROCEDURE_SUCCESS_CODE, TX_APPROVED);
        codes.put("ApiUserNotDefined", "invalid_transaction");
        codes.put("EmptyMDException", "invalid_transaction");
        codes.put("HashDataError", "invalid_transaction");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        logger.debug("KuveytPos: mapping payment response");
        rawData = emptyStringsToNull(rawData);
        Map<String, Object> result = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawData.isEmpty()) {
            return result;
        }

        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        result.put("proc_return_code", procReturnCode);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("all", rawData);

        if (!TX_APPROVED.equals(status)) {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(rawData, "ResponseMessage"));
            return result;
        }

        Map<String, Object> vPosMessage = safeMap(rawData, "VPosMessage");
        result.put("auth_code", safeStr(rawData, "ProvisionNumber"));
        result.put("order_id", safeStr(rawData, "MerchantOrderId"));
        result.put("remote_order_id", safeStr(rawData, "OrderId"));
        result.put("ref_ret_num", safeStr(rawData, "RRN"));
        result.put("batch_num", vPosMessage != null ? safeStr(vPosMessage, "BatchID") : null);
        result.put("transaction_id", safeStr(rawData, "Stan"));
        result.put("amount", vPosMessage != null && safeStr(vPosMessage, "Amount") != null
                ? formatAmount(safeStr(vPosMessage, "Amount")) : null);
        result.put("currency", vPosMessage != null && safeStr(vPosMessage, "CurrencyCode") != null
                ? mapCurrencyPadded(safeStr(vPosMessage, "CurrencyCode")) : null);
        result.put("installment_count", mapInstallment(vPosMessage != null ? safeStr(vPosMessage, "InstallmentCount") : null));
        result.put("masked_number", vPosMessage != null ? safeStr(vPosMessage, "CardNumber") : null);
        result.put("transaction_time", "now");
        return result;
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
        Map<String, Object> threeDResponse = map3DCommonResponseData(raw3DAuthData);
        String txTypeStr = (String) threeDResponse.get("transaction_type");
        Enums.TransactionType resolvedTxType = Enums.TransactionType.fromValue(txTypeStr);
        if (resolvedTxType == null) resolvedTxType = txType;

        Enums.PaymentModel paymentModel = resolvePaymentModel((String) threeDResponse.get("payment_model"));
        if (paymentModel == null) {
            paymentModel = Enums.PaymentModel.THREE_D_SECURE;
        }

        if (rawPaymentData == null || rawPaymentData.isEmpty()) {
            return mergePreferNonNull(getDefaultPaymentResponse(resolvedTxType, paymentModel), threeDResponse);
        }

        Map<String, Object> paymentResponseData = mapPaymentResponse(rawPaymentData, resolvedTxType, order);
        paymentResponseData.put("payment_model", threeDResponse.get("payment_model"));
        return mergePreferNonNull(threeDResponse, paymentResponseData);
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support 3D Pay
     */
    @Override
    public Map<String, Object> map3DPayResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DPayResponseData is not implemented for KuveytPos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support 3D Host
     */
    @Override
    public Map<String, Object> map3DHostResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DHostResponseData is not implemented for KuveytPos.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapRefundResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", null);
        result.put("auth_code", null);
        result.put("proc_return_code", null);
        result.put("transaction_id", null);
        result.put("currency", null);
        result.put("error_message", null);
        result.put("ref_ret_num", null);
        result.put("status", TX_DECLINED);
        result.put("error_code", null);
        result.put("status_detail", null);
        result.put("all", rawData);

        Map<String, Object> drawbackResult = getDrawbackResult(rawData);
        if (drawbackResult == null) {
            return result;
        }
        Map<String, Object> value = safeMap(drawbackResult, "Value");
        String procReturnCode = value != null ? getProcReturnCode(value) : null;
        if (procReturnCode == null) {
            return result;
        }
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        result.put("proc_return_code", procReturnCode);
        result.put("status", status);

        Map<String, Object> results = safeMap(drawbackResult, "Results");
        if (!TX_APPROVED.equals(status) && results != null) {
            Object resultEntry = results.get("Result");
            if (resultEntry instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked")
                Map<String, Object> r = (Map<String, Object>) m;
                result.put("error_code", safeStr(r, "ErrorCode") != null ? safeStr(r, "ErrorCode") : procReturnCode);
                result.put("error_message", safeStr(r, "ErrorMessage"));
            }
            return result;
        }

        result.put("ref_ret_num", safeStr(value, "RRN"));
        result.put("transaction_id", safeStr(value, "Stan"));
        result.put("order_id", safeStr(value, "MerchantOrderId"));
        result.put("remote_order_id", safeStr(value, "OrderId"));
        if (TX_APPROVED.equals(status)) {
            result.put("currency", mapCurrencyPadded(safeStr(value, "CurrencyCode")));
            result.put("auth_code", safeStr(value, "ProvisionNumber"));
        } else {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(value, "ResponseMessage"));
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapCancelResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", null);
        result.put("auth_code", null);
        result.put("proc_return_code", null);
        result.put("transaction_id", null);
        result.put("currency", null);
        result.put("error_message", null);
        result.put("ref_ret_num", null);
        result.put("status", TX_DECLINED);
        result.put("error_code", null);
        result.put("status_detail", null);
        result.put("all", rawData);

        Map<String, Object> saleReversalResult = safeNestedMap(rawData, "SaleReversalResponse", "SaleReversalResult");
        if (saleReversalResult == null) {
            return result;
        }
        Map<String, Object> value = safeMap(saleReversalResult, "Value");
        String procReturnCode = value != null ? getProcReturnCode(value) : null;
        if (procReturnCode == null) {
            return result;
        }
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        result.put("proc_return_code", procReturnCode);
        result.put("status", status);

        Map<String, Object> results = safeMap(saleReversalResult, "Results");
        if (!TX_APPROVED.equals(status) && results != null) {
            Object resultEntry = results.get("Result");
            if (resultEntry instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked")
                Map<String, Object> r = (Map<String, Object>) m;
                result.put("error_code", safeStr(r, "ErrorCode") != null ? safeStr(r, "ErrorCode") : procReturnCode);
                result.put("error_message", safeStr(r, "ErrorMessage"));
            }
            return result;
        }

        result.put("ref_ret_num", safeStr(value, "RRN"));
        result.put("transaction_id", safeStr(value, "Stan"));
        result.put("order_id", safeStr(value, "MerchantOrderId"));
        result.put("remote_order_id", safeStr(value, "OrderId"));
        result.put("currency", mapCurrencyPadded(safeStr(value, "CurrencyCode")));
        if (TX_APPROVED.equals(status)) {
            result.put("auth_code", safeStr(value, "ProvisionNumber"));
        } else {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(value, "ResponseMessage"));
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapStatusResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        Map<String, Object> defaultResponse = getDefaultStatusResponse(rawData);

        Map<String, Object> data = safeNestedMap(rawData,
                "GetMerchantOrderDetailResponse", "GetMerchantOrderDetailResult", "Value");

        if (data == null || !data.containsKey("OrderContract")) {
            Map<String, Object> errResult = safeNestedMap(rawData,
                    "GetMerchantOrderDetailResponse", "GetMerchantOrderDetailResult", "Results", "Result");
            if (errResult != null) {
                defaultResponse.put("error_code", safeStr(errResult, "ErrorCode"));
                defaultResponse.put("error_message", safeStr(errResult, "ErrorMessage"));
            }
            return defaultResponse;
        }

        Map<String, Object> orderContract = safeMap(data, "OrderContract");
        String procReturnCode = orderContract != null ? getProcReturnCode(orderContract) : null;
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        defaultResponse.put("status", status);
        defaultResponse.put("proc_return_code", procReturnCode);

        if (TX_APPROVED.equals(status)) {
            Integer lastOrderStatus = safeInt(orderContract);
            Enums.PaymentStatus orderStatus = lastOrderStatus != null ? ORDER_STATUS_MAPPINGS.get(lastOrderStatus) : null;
            defaultResponse.put("order_status", orderStatus != null ? orderStatus.getValue() : null);
            defaultResponse.put("order_id", safeStr(orderContract, "MerchantOrderId"));
            defaultResponse.put("remote_order_id", safeStr(orderContract, "OrderId"));
            defaultResponse.put("auth_code", safeStr(orderContract, "ProvNumber"));
            defaultResponse.put("ref_ret_num", safeStr(orderContract, "RRN"));
            defaultResponse.put("transaction_id", safeStr(orderContract, "Stan"));
            defaultResponse.put("currency", mapCurrencyPadded(safeStr(orderContract, "FEC")));
            String firstAmt = safeStr(orderContract, "FirstAmount");
            defaultResponse.put("first_amount", firstAmt != null ? Double.parseDouble(firstAmt) : null);
            defaultResponse.put("masked_number", safeStr(orderContract, "CardNumber"));
            defaultResponse.put("transaction_time", safeStr(orderContract, "OrderDate"));
            defaultResponse.put("installment_count", mapInstallment(safeStr(orderContract, "InstallmentCount")));

            if (orderStatus == Enums.PaymentStatus.PAYMENT_COMPLETED) {
                defaultResponse.put("capture_amount", defaultResponse.get("first_amount"));
                Object fa = defaultResponse.get("first_amount");
                boolean capture = fa instanceof Double d && d > 0;
                defaultResponse.put("capture", capture);
                if (capture) {
                    defaultResponse.put("capture_time", safeStr(orderContract, "UpdateSystemDate"));
                }
            } else if (orderStatus == Enums.PaymentStatus.CANCELED) {
                defaultResponse.put("cancel_time", safeStr(orderContract, "UpdateSystemDate"));
            } else if (orderStatus == Enums.PaymentStatus.FULLY_REFUNDED) {
                defaultResponse.put("refund_time", safeStr(orderContract, "UpdateSystemDate"));
            }
        }
        return defaultResponse;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support order history
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapOrderHistoryResponse is not implemented for KuveytPos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException KuveytPos does not support history
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapHistoryResponse is not implemented for KuveytPos.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>KuveytPos: mdStatus is the {@code ResponseCode}; success when it equals {@code "00"}.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return PROCEDURE_SUCCESS_CODE.equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>KuveytPos: mdStatus is the {@code ResponseCode} field.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        if (raw3DAuthData == null) {
            return null;
        }
        Map<String, Object> objectMap = new LinkedHashMap<>(raw3DAuthData);
        return getProcReturnCode(objectMap);
    }

    /**
     * {@inheritDoc}
     *
     * <p>KuveytPos uses {@code ResponseCode} as the return code field.</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        return safeStr(rawData, "ResponseCode");
    }

    /**
     * {@inheritDoc}
     *
     * <p>KuveytPos amount format: integer cents / 100 (e.g., {@code "101"} → {@code 1.01}).</p>
     */
    @Override
    protected double formatAmount(String amount) {
        if (amount == null || amount.isBlank()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(amount) / 100.0;
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>KuveytPos: always returns {@code "MPI fallback"} (3D details not exposed).</p>
     */
    @Override
    protected String mapResponseTransactionSecurity(String mdStatus) {
        return "MPI fallback";
    }

    /**
     * Builds the common 3D response map for KuveytPos 3D callback data.
     *
     * @param raw3DAuthData raw 3D auth POST fields
     * @return partial normalized response
     */
    private Map<String, Object> map3DCommonResponseData(Map<String, String> raw3DAuthData) {
        Map<String, Object> objectMap = new LinkedHashMap<>(raw3DAuthData);
        objectMap = emptyStringsToNull(objectMap);
        String procReturnCode = getProcReturnCode(objectMap);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> vPosMessage = safeMap(objectMap, "VPosMessage");
        String orderId = vPosMessage != null ? safeStr(vPosMessage, "MerchantOrderId")
                : safeStr(objectMap, "MerchantOrderId");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", orderId);
        result.put("transaction_security", "MPI fallback");
        result.put("transaction_type", null);
        result.put("proc_return_code", procReturnCode);
        result.put("md_status", null);
        result.put("payment_model", null);
        result.put("status", status);
        result.put("status_detail", TX_APPROVED.equals(status) ? null : getStatusDetail(procReturnCode));
        result.put("amount", null);
        result.put("currency", null);
        result.put("masked_number", null);
        result.put("tx_status", null);
        result.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        result.put("md_error_message", TX_APPROVED.equals(status) ? null : safeStr(objectMap, "ResponseMessage"));
        result.put("3d_all", objectMap);

        if (TX_APPROVED.equals(status) && vPosMessage != null) {
            result.put("payment_model", resolvePaymentModel(safeStr(vPosMessage, "TransactionSecurity")) != null
                    ? resolvePaymentModel(safeStr(vPosMessage, "TransactionSecurity")).getValue() : null);
            result.put("amount", safeStr(vPosMessage, "Amount") != null
                    ? formatAmount(safeStr(vPosMessage, "Amount")) : null);
            result.put("currency", mapCurrencyPadded(safeStr(vPosMessage, "CurrencyCode")));
            result.put("masked_number", safeStr(vPosMessage, "CardNumber"));
            String batchId = safeStr(vPosMessage, "BatchID");
            if (batchId != null && !batchId.equals("0")) {
                result.put("batch_num", batchId);
            }
        }
        return result;
    }

    /**
     * Pads a currency numeric code to 4 characters and maps to alpha code.
     *
     * <p>E.g., {@code "949"} → padded to {@code "0949"} → {@code "TRY"}.</p>
     *
     * @param code raw currency code from bank
     * @return alpha currency code or original if unrecognized
     */
    private String mapCurrencyPadded(String code) {
        if (code == null) {
            return null;
        }
        String padded = code.length() < 4 ? "0".repeat(4 - code.length()) + code : code;
        return mapCurrencyByNumericCode(padded);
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
     * Returns the drawback result map from either partial or full refund response structures.
     *
     * @param rawData raw response
     * @return drawback result map or {@code null}
     */
    private Map<String, Object> getDrawbackResult(Map<String, Object> rawData) {
        Map<String, Object> result = safeNestedMap(rawData, "PartialDrawbackResponse", "PartialDrawbackResult");
        if (result == null) {
            result = safeNestedMap(rawData, "DrawBackResponse", "DrawBackResult");
        }
        return result;
    }

    /**
     * Safely reads the {@code LastOrderStatus} integer from the order contract map.
     *
     * @param map source map
     * @return integer value or {@code null}
     */
    private Integer safeInt(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        Object v = map.get("LastOrderStatus");
        if (v == null) {
            return null;
        }
        try {
            return Integer.parseInt(v.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
