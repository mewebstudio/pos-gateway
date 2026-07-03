package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * VakifKatilimPosResponseDataMapper.
 *
 * <p>Normalizes Vakıf Katılım Virtual POS API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "00"} in {@code ResponseCode}</li>
 *   <li>is3dAuthSuccess: checks if mdStatus equals {@code "00"} (same as PROCEDURE_SUCCESS_CODE)</li>
 *   <li>extractMdStatus: uses {@code getProcReturnCode}</li>
 *   <li>Currency: padded to 4 chars (e.g., {@code "949"} → {@code "0949"})</li>
 *   <li>Amount format: float / 100 (e.g., {@code "101"} → {@code 1.01})</li>
 *   <li>mapRefundResponse delegates to mapCancelResponse</li>
 *   <li>map3DPayResponseData throws {@link UnsupportedOperationException}</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class VakifKatilimPosResponseDataMapper extends AbstractResponseDataMapper {
    private static final Map<Integer, Enums.PaymentStatus> ORDER_STATUS_MAPPINGS = Map.of(
            1, Enums.PaymentStatus.PAYMENT_COMPLETED,
            4, Enums.PaymentStatus.FULLY_REFUNDED,
            5, Enums.PaymentStatus.PARTIALLY_REFUNDED,
            6, Enums.PaymentStatus.CANCELED
    );

    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public VakifKatilimPosResponseDataMapper() {
        codes.put(PROCEDURE_SUCCESS_CODE, TX_APPROVED);
        codes.put("CardNotEnrolled", "reject");
        codes.put("51", "reject");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        logger.debug("VakifKatilim: mapping payment response");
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
        result.put("order_id", safeStr(rawData, "MerchantOrderId"));
        result.put("remote_order_id", safeStr(rawData, "OrderId"));
        result.put("all", rawData);

        if (!TX_APPROVED.equals(status)) {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(rawData, "ResponseMessage"));
            return result;
        }

        Map<String, Object> vPosMessage = safeMap(rawData, "VPosMessage");
        result.put("auth_code", safeStr(rawData, "ProvisionNumber"));
        result.put("ref_ret_num", safeStr(rawData, "RRN"));
        result.put("batch_num", vPosMessage != null ? safeStr(vPosMessage, "BatchID") : null);
        result.put("transaction_id", safeStr(rawData, "Stan"));
        result.put("masked_number", vPosMessage != null ? safeStr(vPosMessage, "CardNumber") : null);
        String amount = vPosMessage != null ? safeStr(vPosMessage, "Amount") : null;
        result.put("amount", amount != null ? formatAmount(amount) : null);
        String currencyCode = vPosMessage != null ? safeStr(vPosMessage, "CurrencyCode") : null;
        result.put("currency", currencyCode != null ? mapCurrencyPadded(currencyCode) : null);
        result.put("installment_count", mapInstallment(vPosMessage != null ? safeStr(vPosMessage, "InstallmentCount") : null));

        String txTime = safeStr(rawData, "TransactionTime");
        if (txTime != null && !txTime.startsWith("0001-01-01") && !txTime.startsWith("00010101")) {
            result.put("transaction_time", txTime);
        } else {
            result.put("transaction_time", "now");
        }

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

        if (rawPaymentData == null || rawPaymentData.isEmpty()) {
            String pmStr = (String) threeDResponse.get("payment_model");
            Enums.PaymentModel pm = pmStr != null ? resolvePaymentModel(pmStr) : Enums.PaymentModel.THREE_D_SECURE;
            return mergePreferNonNull(getDefaultPaymentResponse(resolvedTxType, pm), threeDResponse);
        }

        Map<String, Object> paymentResponseData = map3DPaymentPaymentResponse(rawPaymentData, resolvedTxType);
        paymentResponseData.put("payment_model", threeDResponse.get("payment_model"));
        return mergePreferNonNull(threeDResponse, paymentResponseData);
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException VakifKatilim does not support 3D Pay
     */
    @Override
    public Map<String, Object> map3DPayResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DPayResponseData is not implemented for VakifKatilim.");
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
        Map<String, Object> raw3D = emptyStringsToNull(toObjectMap(raw3DAuthData));
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.THREE_D_HOST);

        String procReturnCode = getProcReturnCode(raw3D);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        defaultResponse.put("md_status", null);
        defaultResponse.put("md_error_message", null);
        defaultResponse.put("transaction_security", null);
        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("status", status);
        defaultResponse.put("status_detail", getStatusDetail(procReturnCode));
        defaultResponse.put("all", raw3DAuthData);

        if (!TX_APPROVED.equals(status)) {
            defaultResponse.put("error_code", procReturnCode);
            defaultResponse.put("error_message", safeStr(raw3D, "ResponseMessage"));
            return defaultResponse;
        }

        defaultResponse.put("order_id", safeStr(raw3D, "MerchantOrderId"));
        defaultResponse.put("remote_order_id", safeStr(raw3D, "OrderId"));
        defaultResponse.put("ref_ret_num", safeStr(raw3D, "RRN"));
        defaultResponse.put("transaction_id", safeStr(raw3D, "Stan"));
        defaultResponse.put("auth_code", safeStr(raw3D, "ProvisionNumber"));
        defaultResponse.put("transaction_time", "now");

        return defaultResponse;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapStatusResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        Map<String, Object> defaultResponse = getDefaultStatusResponse(rawData);
        String procReturnCode = getProcReturnCode(rawData);

        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
            Map<String, Object> vPosOrderData = safeMap(rawData, "VPosOrderData");
            Map<String, Object> orderContract = vPosOrderData != null ? safeMap(vPosOrderData, "OrderContract") : null;
            if (orderContract != null) {
                Map<String, Object> mapped = mapSingleHistoryTransaction(orderContract);
                return mergePreferNonNull(defaultResponse, mapped);
            }
        }

        defaultResponse.put("proc_return_code", procReturnCode);
        defaultResponse.put("error_code", procReturnCode);
        defaultResponse.put("error_message", safeStr(rawData, "ResponseMessage"));
        defaultResponse.put("order_id", safeStr(rawData, "MerchantOrderId"));
        return defaultResponse;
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
        String status = TX_DECLINED;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", null);
        result.put("auth_code", null);
        result.put("proc_return_code", null);
        result.put("transaction_id", null);
        result.put("currency", null);
        result.put("error_message", null);
        result.put("ref_ret_num", null);
        result.put("status", status);
        result.put("error_code", null);
        result.put("status_detail", null);
        result.put("all", rawData);

        Map<String, Object> vPosMessage = safeMap(rawData, "VPosMessage");
        String procReturnCode = getProcReturnCode(rawData);

        if (procReturnCode == null) {
            return result;
        }

        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
            status = TX_APPROVED;
        }

        result.put("proc_return_code", procReturnCode);
        result.put("order_id", vPosMessage != null ? safeStr(vPosMessage, "MerchantOrderId") : null);
        result.put("remote_order_id", safeStr(rawData, "OrderId"));
        result.put("status", status);

        if (!TX_APPROVED.equals(status)) {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(rawData, "ResponseMessage"));
        } else {
            result.put("transaction_id", safeStr(rawData, "Stan"));
            result.put("ref_ret_num", safeStr(rawData, "RRN"));
        }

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
        Map<String, Object> vPosOrderData = safeMap(rawData, "VPosOrderData");
        if (vPosOrderData != null) {
            Object contractObj = vPosOrderData.get("OrderContract");
            if (contractObj instanceof List<?> list) {
                List<Map<String, Object>> temp = new ArrayList<>();
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> tx = (Map<String, Object>) m;
                        temp.add(mapSingleHistoryTransaction(tx));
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
        result.put("status_detail", procReturnCode != null ? getStatusDetail(procReturnCode) : null);
        result.put("trans_count", transactions.size());
        result.put("transactions", transactions);
        result.put("all", rawData);

        if (procReturnCode != null && !PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(rawData, "ResponseMessage"));
        }

        return result;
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
        String remoteOrderId = null;

        Map<String, Object> vPosOrderData = safeMap(rawData, "VPosOrderData");
        if (vPosOrderData != null) {
            Object contractObj = vPosOrderData.get("OrderContract");
            if (contractObj instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> tx = (Map<String, Object>) m;
                        transactions.add(mapSingleOrderHistoryTransaction(tx));
                        orderId = safeStr(tx, "MerchantOrderId");
                        remoteOrderId = safeStr(tx, "OrderId");
                    }
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("proc_return_code", procReturnCode);
        result.put("order_id", orderId);
        result.put("remote_order_id", remoteOrderId);
        result.put("error_code", null);
        result.put("error_message", null);
        result.put("status", status);
        result.put("status_detail", procReturnCode != null ? getStatusDetail(procReturnCode) : null);
        result.put("trans_count", transactions.size());
        result.put("transactions", transactions);
        result.put("all", rawData);

        if (procReturnCode != null && !PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(rawData, "ResponseMessage"));
        }

        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>VakifKatilim: mdStatus is the ResponseCode; success when it equals {@code "00"}.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return PROCEDURE_SUCCESS_CODE.equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>VakifKatilim: mdStatus is the ResponseCode field.</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        if (raw3DAuthData == null) {
            return null;
        }
        Map<String, Object> objectMap = toObjectMap(raw3DAuthData);
        return getProcReturnCode(objectMap);
    }

    /**
     * {@inheritDoc}
     *
     * <p>VakifKatilim uses {@code ResponseCode} as the return code field.</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        return safeStr(rawData, "ResponseCode");
    }

    /**
     * {@inheritDoc}
     *
     * <p>VakifKatilim amount format: float / 100 (e.g., {@code "101"} → {@code 1.01}).</p>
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
     * Builds the common 3D response map for VakifKatilim 3D callback data.
     *
     * @param raw3DAuthData raw 3D auth POST fields
     * @return partial normalized response
     */
    private Map<String, Object> map3DCommonResponseData(Map<String, String> raw3DAuthData) {
        Map<String, Object> objectMap = emptyStringsToNull(toObjectMap(raw3DAuthData));
        String procReturnCode = getProcReturnCode(objectMap);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        String orderId = safeStr(objectMap, "MerchantOrderId");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", orderId);
        result.put("transaction_security", null);
        result.put("transaction_type", null);
        result.put("proc_return_code", procReturnCode);
        result.put("md_status", null);
        result.put("payment_model", Enums.PaymentModel.THREE_D_SECURE.getValue());
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("amount", null);
        result.put("currency", null);
        result.put("tx_status", null);
        result.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        result.put("md_error_message", TX_APPROVED.equals(status) ? null : safeStr(objectMap, "ResponseMessage"));
        result.put("3d_all", raw3DAuthData);
        return result;
    }

    /**
     * Maps a 3D payment provision response.
     *
     * @param rawPaymentData raw provision response
     * @param txType         transaction type
     * @return normalized response map
     */
    private Map<String, Object> map3DPaymentPaymentResponse(
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType
    ) {
        rawPaymentData = emptyStringsToNull(rawPaymentData);
        Map<String, Object> result = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawPaymentData.isEmpty()) {
            return result;
        }

        String procReturnCode = getProcReturnCode(rawPaymentData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        result.put("proc_return_code", procReturnCode);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("all", rawPaymentData);

        if (!TX_APPROVED.equals(status)) {
            result.put("error_code", procReturnCode);
            result.put("error_message", safeStr(rawPaymentData, "ResponseMessage"));
            return result;
        }

        Map<String, Object> vPosMessage = safeMap(rawPaymentData, "VPosMessage");
        result.put("auth_code", safeStr(rawPaymentData, "ProvisionNumber"));
        result.put("ref_ret_num", safeStr(rawPaymentData, "RRN"));
        result.put("batch_num", vPosMessage != null ? safeStr(vPosMessage, "BatchID") : null);
        result.put("transaction_id", safeStr(rawPaymentData, "Stan"));
        result.put("masked_number", vPosMessage != null ? safeStr(vPosMessage, "CardNumber") : null);
        String amount = vPosMessage != null ? safeStr(vPosMessage, "Amount") : null;
        result.put("amount", amount != null ? formatAmount(amount) : null);
        String currencyCode = vPosMessage != null ? safeStr(vPosMessage, "CurrencyCode") : null;
        result.put("currency", currencyCode != null ? mapCurrencyPadded(currencyCode) : null);
        result.put("installment_count",
                mapInstallment(vPosMessage != null ? safeStr(vPosMessage, "InstallmentCount") : null));
        result.put("transaction_time", "now");
        return result;
    }

    /**
     * Maps a single history transaction (used in mapHistoryResponse).
     *
     * @param rawTx raw transaction map
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleHistoryTransaction(Map<String, Object> rawTx) {
        Map<String, Object> response = mapSingleOrderHistoryTransaction(rawTx);
        response.put("order_id", safeStr(rawTx, "MerchantOrderId"));
        response.put("remote_order_id", safeStr(rawTx, "OrderId"));
        return response;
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
        tx.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(rawTx, "ResponseExplain"));
        String fecCode = safeStr(rawTx, "FEC");
        tx.put("currency", fecCode != null ? mapCurrencyPadded(fecCode) : null);
        tx.put("payment_model", resolvePaymentModel(safeStr(rawTx, "TransactionSecurity")) != null
                ? resolvePaymentModel(safeStr(rawTx, "TransactionSecurity")).getValue() : null);
        tx.put("ref_ret_num", safeStr(rawTx, "RRN"));
        tx.put("transaction_id", safeStr(rawTx, "Stan"));
        tx.put("transaction_time", safeStr(rawTx, "OrderDate"));

        if (TX_APPROVED.equals(status)) {
            tx.put("auth_code", safeStr(rawTx, "ProvNumber"));
            tx.put("installment_count", mapInstallment(safeStr(rawTx, "InstallmentCount")));
            tx.put("masked_number", safeStr(rawTx, "CardNumber"));
            String firstAmountStr = safeStr(rawTx, "FirstAmount");
            tx.put("first_amount", firstAmountStr != null ? Double.parseDouble(firstAmountStr) : null);

            String lastOrderStatusStr = safeStr(rawTx, "LastOrderStatus");
            Integer lastOrderStatus = lastOrderStatusStr != null ? parseIntSafe(lastOrderStatusStr) : null;
            Enums.PaymentStatus lastStatusMapped = lastOrderStatus != null ? ORDER_STATUS_MAPPINGS.get(lastOrderStatus) : null;
            tx.put("order_status", lastStatusMapped != null ? lastStatusMapped.getValue() : safeStr(rawTx, "LastOrderStatusDescription"));

            String orderStatusStr = safeStr(rawTx, "OrderStatus");
            Integer orderStatusInt = orderStatusStr != null ? parseIntSafe(orderStatusStr) : null;
            Enums.PaymentStatus initialOrderStatus = orderStatusInt != null ? ORDER_STATUS_MAPPINGS.get(orderStatusInt) : null;

            if (initialOrderStatus == Enums.PaymentStatus.PAYMENT_COMPLETED) {
                String tranAmt = safeStr(rawTx, "TranAmount");
                tx.put("capture_amount", tranAmt != null ? Double.parseDouble(tranAmt) : 0.0);
                Object fa = tx.get("first_amount");
                Object ca = tx.get("capture_amount");
                boolean capture = fa instanceof Double d1 && ca instanceof Double d2 && d1.equals(d2);
                tx.put("capture", capture);
                if (capture) {
                    tx.put("capture_time", safeStr(rawTx, "OrderDate"));
                }
            } else if (initialOrderStatus == Enums.PaymentStatus.CANCELED) {
                tx.put("cancel_time", safeStr(rawTx, "OrderDate"));
            }
        }

        return tx;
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
