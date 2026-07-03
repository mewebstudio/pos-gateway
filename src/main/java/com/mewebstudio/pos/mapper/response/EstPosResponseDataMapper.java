package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * EstPosResponseDataMapper.
 *
 * <p>Normalizes raw Payten (Asseco) EST POS XML API responses into the standard
 * key-value structure defined by {@link IResponseDataMapper}.</p>
 *
 * <p>Used by {@link com.mewebstudio.pos.gateway.EstPosGateway} and
 * {@link com.mewebstudio.pos.gateway.EstV3PosGateway}.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "00"} in {@code ProcReturnCode}</li>
 *   <li>Amount format: {@code "100001"} → {@code 1000.01} (integer cents, dots removed)</li>
 *   <li>Nested {@code Extra} element contains additional fields (TRANS_STAT, AUTH_CODE, etc.)</li>
 *   <li>MD status {@code "1"} = full 3D auth; {@code "2"}–{@code "4"} = half auth</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 * @see com.mewebstudio.pos.gateway.EstPosGateway
 */
public class EstPosResponseDataMapper extends AbstractResponseDataMapper {
    /**
     * Bank-specific order status code → normalized {@link Enums.PaymentStatus} mapping.
     *
     * <ul>
     *   <li>D / ERR → ERROR</li>
     *   <li>A / C / S → PAYMENT_COMPLETED</li>
     *   <li>PN → PAYMENT_PENDING</li>
     *   <li>CNCL / V → CANCELED</li>
     * </ul>
     */
    private static final Map<String, Enums.PaymentStatus> ORDER_STATUS_MAPPINGS = Map.of(
            "D", Enums.PaymentStatus.ERROR,
            "ERR", Enums.PaymentStatus.ERROR,
            "A", Enums.PaymentStatus.PAYMENT_COMPLETED,
            "C", Enums.PaymentStatus.PAYMENT_COMPLETED,
            "S", Enums.PaymentStatus.PAYMENT_COMPLETED,
            "PN", Enums.PaymentStatus.PAYMENT_PENDING,
            "CNCL", Enums.PaymentStatus.CANCELED,
            "V", Enums.PaymentStatus.CANCELED
    );

    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public EstPosResponseDataMapper() {
        codes.put(PROCEDURE_SUCCESS_CODE, TX_APPROVED);
        codes.put("01", "bank_call");
        codes.put("02", "bank_call");
        codes.put("05", "reject");
        codes.put("09", "try_again");
        codes.put("12", "invalid_transaction");
        codes.put("28", "reject");
        codes.put("51", "insufficient_balance");
        codes.put("54", "expired_card");
        codes.put("57", "does_not_allow_card_holder");
        codes.put("62", "restricted_card");
        codes.put("77", "request_rejected");
        codes.put("99", "general_error");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Extracts: OrderId, TransId, AuthCode, HostRefNum, ProcReturnCode, GroupId,
     * and nested Extra fields (TRXDATE, ERRORCODE, RECURRINGID).</p>
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        logger.debug("EstPos: mapping payment response");
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawData == null || rawData.isEmpty()) {
            return defaultResponse;
        }
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;
        Map<String, Object> extra = safeMap(rawData, "Extra");

        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("order_id", safeStr(rawData, "OrderId"));
        mapped.put("currency", order != null ? order.getCurrency().getCode() : null);
        mapped.put("amount", order != null ? order.getAmount().doubleValue() : null);
        mapped.put("group_id", safeStr(rawData, "GroupId"));
        mapped.put("transaction_id", safeStr(rawData, "TransId"));
        mapped.put("transaction_time", TX_APPROVED.equals(status) ? safeStr(extra, "TRXDATE") : null);
        mapped.put("auth_code", safeStr(rawData, "AuthCode"));
        mapped.put("ref_ret_num", safeStr(rawData, "HostRefNum"));
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("status_detail", getStatusDetail(procReturnCode));
        mapped.put("error_code", TX_APPROVED.equals(status) ? null : safeStr(extra, "ERRORCODE"));
        mapped.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(rawData, "ErrMsg"));
        mapped.put("recurring_id", extra != null ? safeStr(extra, "RECURRINGID") : null);
        mapped.put("all", rawData);

        logger.debug("EstPos: mapped payment response status={}", status);
        return mergePreferNonNull(defaultResponse, mapped);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Combines the 3D auth callback fields (storetype, maskedCreditCard, oid, etc.)
     * with the optional provision response.</p>
     */
    @Override
    public Map<String, Object> map3DPaymentData(
            Map<String, String> raw3DAuthData,
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType,
            Order order
    ) {
        logger.debug("EstPos: mapping 3D payment data");
        String storeType = raw3DAuthData.getOrDefault("storetype", "");
        Enums.PaymentModel paymentModel = resolvePaymentModel(storeType);
        if (paymentModel == null) {
            paymentModel = Enums.PaymentModel.NON_SECURE;
        }

        Map<String, Object> paymentResponse = rawPaymentData != null
                ? mapPaymentResponse(rawPaymentData, txType, order)
                : getDefaultPaymentResponse(txType, paymentModel);

        String mdStatus = extractMdStatus(raw3DAuthData);

        Map<String, Object> threeDResponse = new LinkedHashMap<>();
        threeDResponse.put("transaction_security", mdStatus != null ? mapResponseTransactionSecurity(mdStatus) : null);
        threeDResponse.put("md_status", mdStatus);
        threeDResponse.put("order_id", raw3DAuthData.get("oid"));
        threeDResponse.put("masked_number", raw3DAuthData.get("maskedCreditCard"));
        threeDResponse.put("month", raw3DAuthData.get("Ecom_Payment_Card_ExpDate_Month"));
        threeDResponse.put("year", raw3DAuthData.get("Ecom_Payment_Card_ExpDate_Year"));
        String amountStr = raw3DAuthData.get("amount");
        threeDResponse.put("amount", amountStr != null ? parseDecimalAmount(amountStr) : null);
        String currencyCode = raw3DAuthData.get("currency");
        threeDResponse.put("currency", "*".equals(currencyCode) ? null : mapCurrencyByNumericCode(currencyCode));
        threeDResponse.put("installment_count", mapInstallment(raw3DAuthData.get("taksit")));
        threeDResponse.put("eci", null);
        threeDResponse.put("tx_status", null);
        threeDResponse.put("cavv", null);
        threeDResponse.put("md_error_message", null);
        threeDResponse.put("3d_all", raw3DAuthData);

        if (mdStatus == null) {
            threeDResponse.put("error_code", raw3DAuthData.get("ErrorCode"));
            threeDResponse.put("error_message", raw3DAuthData.get("ErrMsg"));
        } else if (!is3dAuthSuccess(mdStatus)) {
            threeDResponse.put("md_error_message", raw3DAuthData.get("mdErrorMsg"));
        }

        if (is3dAuthSuccess(mdStatus)) {
            threeDResponse.put("eci", raw3DAuthData.get("eci"));
            threeDResponse.put("cavv", raw3DAuthData.get("cavv"));
        }

        Map<String, Object> result = mergePreferNonNull(threeDResponse, paymentResponse);
        result.put("payment_model", paymentModel.getValue());
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>3D Pay: the bank charged the card during redirect. Maps callback fields directly.</p>
     */
    @Override
    public Map<String, Object> map3DPayResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        String procReturnCode = raw3DAuthData.get("ProcReturnCode");
        String mdStatus = extractMdStatus(raw3DAuthData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) && is3dAuthSuccess(mdStatus)
                ? TX_APPROVED : TX_DECLINED;

        String storeType = raw3DAuthData.getOrDefault("storetype", "");
        Enums.PaymentModel paymentModel = resolvePaymentModel(storeType);
        if (paymentModel == null) {
            paymentModel = Enums.PaymentModel.NON_SECURE;
        }
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, paymentModel);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("order_id", raw3DAuthData.get("oid"));
        response.put("transaction_security", mdStatus != null ? mapResponseTransactionSecurity(mdStatus) : null);
        response.put("md_status", mdStatus);
        response.put("status", status);
        response.put("proc_return_code", procReturnCode);
        response.put("masked_number", raw3DAuthData.get("maskedCreditCard"));
        response.put("month", raw3DAuthData.get("Ecom_Payment_Card_ExpDate_Month"));
        response.put("year", raw3DAuthData.get("Ecom_Payment_Card_ExpDate_Year"));
        String amountStr = raw3DAuthData.get("amount");
        response.put("amount", amountStr != null ? parseDecimalAmount(amountStr) : null);
        String currencyCode = raw3DAuthData.get("currency");
        response.put("currency", mapCurrencyByNumericCode(currencyCode));
        response.put("installment_count", mapInstallment(raw3DAuthData.get("taksit")));
        response.put("tx_status", null);
        response.put("eci", null);
        response.put("cavv", null);
        response.put("md_error_message", raw3DAuthData.get("mdErrorMsg"));
        response.put("all", raw3DAuthData);

        if (TX_APPROVED.equals(status)) {
            response.put("auth_code", raw3DAuthData.get("AuthCode"));
            response.put("eci", raw3DAuthData.get("eci"));
            response.put("cavv", raw3DAuthData.get("cavv"));
            response.put("transaction_id", raw3DAuthData.get("TransId"));
            response.put("transaction_time", raw3DAuthData.get("EXTRA_TRXDATE"));
            response.put("ref_ret_num", raw3DAuthData.get("HostRefNum"));
            response.put("status_detail", getStatusDetail(procReturnCode));
            response.put("error_message", raw3DAuthData.get("ErrMsg"));
        }

        return mergePreferNonNull(defaultResponse, response);
    }

    /**
     * {@inheritDoc}
     *
     * <p>3D Host: same mapping as 3D Pay but payment_model is THREE_D_HOST.</p>
     */
    @Override
    public Map<String, Object> map3DHostResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        String mdStatus = extractMdStatus(raw3DAuthData);
        String status = is3dAuthSuccess(mdStatus) ? TX_APPROVED : TX_DECLINED;

        String storeType = raw3DAuthData.getOrDefault("storetype", "");
        Enums.PaymentModel paymentModel = resolvePaymentModel(storeType);
        if (paymentModel == null) {
            paymentModel = Enums.PaymentModel.NON_SECURE;
        }
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, paymentModel);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("order_id", raw3DAuthData.get("oid"));
        response.put("transaction_security", mdStatus != null ? mapResponseTransactionSecurity(mdStatus) : null);
        response.put("md_status", mdStatus);
        response.put("status", status);
        String amountStr = raw3DAuthData.get("amount");
        response.put("amount", amountStr != null ? parseDecimalAmount(amountStr) : null);
        String currencyCode = raw3DAuthData.get("currency");
        response.put("currency", mapCurrencyByNumericCode(currencyCode));
        response.put("installment_count", mapInstallment(raw3DAuthData.get("taksit")));
        response.put("tx_status", null);
        response.put("masked_number", null);
        response.put("month", null);
        response.put("year", null);
        response.put("eci", null);
        response.put("cavv", null);
        response.put("md_error_message", TX_APPROVED.equals(status) ? null : raw3DAuthData.get("mdErrorMsg"));
        response.put("all", raw3DAuthData);

        if (raw3DAuthData.containsKey("maskedCreditCard")) {
            response.put("masked_number", raw3DAuthData.get("maskedCreditCard"));
            response.put("month", raw3DAuthData.get("Ecom_Payment_Card_ExpDate_Month"));
            response.put("year", raw3DAuthData.get("Ecom_Payment_Card_ExpDate_Year"));
            if (TX_APPROVED.equals(status)) {
                response.put("eci", raw3DAuthData.get("eci"));
                response.put("cavv", raw3DAuthData.get("cavv"));
            }
        }

        Map<String, Object> result = mergePreferNonNull(defaultResponse, response);
        result.put("payment_model", Enums.PaymentModel.THREE_D_HOST.getValue());
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Extracts: OrderId, TransId, HostRefNum, AuthCode, GroupId, Extra.ERRORCODE, Extra.NUMCODE.</p>
     */
    @Override
    public Map<String, Object> mapRefundResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;
        Map<String, Object> extra = safeMap(rawData, "Extra");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", safeStr(rawData, "OrderId"));
        result.put("group_id", null);
        result.put("auth_code", null);
        result.put("ref_ret_num", safeStr(rawData, "HostRefNum"));
        result.put("proc_return_code", procReturnCode);
        result.put("transaction_id", safeStr(rawData, "TransId"));
        result.put("num_code", null);
        result.put("error_code", null);
        result.put("error_message", safeStr(rawData, "ErrMsg"));
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("all", rawData);

        if (TX_APPROVED.equals(status)) {
            result.put("group_id", safeStr(rawData, "GroupId"));
            result.put("auth_code", safeStr(rawData, "AuthCode"));
            result.put("num_code", safeStr(extra, "NUMCODE"));
        } else {
            String errorCode = safeStr(extra, "ERRORCODE");
            result.put("error_code", errorCode != null ? errorCode : safeStr(rawData, "ERRORCODE"));
        }

        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Extracts: OrderId, TransId, HostRefNum, AuthCode, GroupId, Extra.NUMCODE, Extra.ERRORCODE.</p>
     */
    @Override
    public Map<String, Object> mapCancelResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);

        if (rawData.containsKey("RECURRINGOPERATION")) {
            String status = "Successfull".equals(safeStr(rawData, "RESULT")) ? TX_APPROVED : TX_DECLINED;
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("order_id", safeStr(rawData, "RECORDID"));
            result.put("status", status);
            result.put("all", rawData);
            return result;
        }

        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;
        Map<String, Object> extra = safeMap(rawData, "Extra");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", safeStr(rawData, "OrderId"));
        result.put("group_id", null);
        result.put("auth_code", null);
        result.put("ref_ret_num", safeStr(rawData, "HostRefNum"));
        result.put("proc_return_code", procReturnCode);
        result.put("transaction_id", safeStr(rawData, "TransId"));
        result.put("error_code", null);
        result.put("num_code", null);
        result.put("error_message", safeStr(rawData, "ErrMsg"));
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("all", rawData);

        if (TX_APPROVED.equals(status)) {
            result.put("group_id", safeStr(rawData, "GroupId"));
            result.put("auth_code", safeStr(rawData, "AuthCode"));
            result.put("num_code", safeStr(extra, "NUMCODE"));
        } else {
            String errorCode = safeStr(extra, "ERRORCODE");
            result.put("error_code", errorCode != null ? errorCode : safeStr(rawData, "ERRORCODE"));
        }

        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Populates {@code order_status} from Extra.TRANS_STAT using {@code ORDER_STATUS_MAPPINGS}.
     * Also extracts Extra.AUTH_CODE, Extra.HOST_REF_NUM, Extra.PAN, Extra.ORIG_TRANS_AMT, etc.</p>
     */
    @Override
    public Map<String, Object> mapStatusResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;
        Map<String, Object> extra = safeMap(rawData, "Extra");

        if (extra != null && safeStr(extra, "RECURRINGID") != null) {
            return mapRecurringStatusResponse(rawData, extra);
        }

        Map<String, Object> result = getDefaultStatusResponse(rawData);
        result.put("order_id", safeStr(rawData, "OrderId"));
        result.put("proc_return_code", procReturnCode);
        result.put("transaction_id", safeStr(rawData, "TransId"));
        result.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(rawData, "ErrMsg"));
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));

        if (TX_APPROVED.equals(status) && extra != null) {
            result.put("auth_code", safeStr(extra, "AUTH_CODE"));
            result.put("ref_ret_num", safeStr(extra, "HOST_REF_NUM"));
            String origAmt = safeStr(extra, "ORIG_TRANS_AMT");
            double firstAmount = origAmt != null ? formatAmount(origAmt) : 0.0;
            result.put("first_amount", firstAmount);
            String capAmt = safeStr(extra, "CAPTURE_AMT");
            Double captureAmount = capAmt != null ? formatAmount(capAmt) : null;
            result.put("capture_amount", captureAmount);
            result.put("masked_number", safeStr(extra, "PAN"));
            result.put("num_code", safeStr(extra, "NUMCODE"));
            result.put("capture", captureAmount != null && firstAmount == captureAmount);
            String chargeTypeCd = safeStr(extra, "CHARGE_TYPE_CD");
            result.put("transaction_type", "S".equals(chargeTypeCd)
                    ? Enums.TransactionType.PAY_AUTH.getValue()
                    : Enums.TransactionType.REFUND.getValue());
            String transStat = safeStr(extra, "TRANS_STAT");
            Enums.PaymentStatus orderStatus = ORDER_STATUS_MAPPINGS.get(transStat);
            result.put("order_status", orderStatus != null ? orderStatus.getValue() : null);
            result.put("transaction_time", safeStr(extra, "AUTH_DTTM"));
            result.put("capture_time", safeStr(extra, "CAPTURE_DTTM"));
            result.put("cancel_time", safeStr(extra, "VOID_DTTM"));
        }

        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Parses EstPos order history from Extra.TRX1, Extra.TRX2, ... tab-delimited entries.</p>
     */
    @Override
    public Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData) {
        rawData = emptyStringsToNull(rawData);
        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;
        Map<String, Object> extra = safeMap(rawData, "Extra");

        List<Map<String, Object>> transactions = new ArrayList<>();
        if (extra != null) {
            int i = 1;
            while (extra.containsKey("TRX" + i)) {
                String rawTxStr = safeStr(extra, "TRX" + i);
                if (rawTxStr != null) {
                    String[] parts = rawTxStr.split("\t", -1);
                    transactions.add(0, mapSingleOrderHistoryTransaction(parts));
                }
                i++;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", safeStr(rawData, "OrderId"));
        result.put("proc_return_code", procReturnCode);
        result.put("error_message", safeStr(rawData, "ErrMsg"));
        result.put("num_code", extra != null ? safeStr(extra, "NUMCODE") : null);
        result.put("trans_count", extra != null ? parseIntSafe(safeStr(extra, "TRXCOUNT")) : 0);
        result.put("transactions", transactions);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("all", rawData);
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException EstPos does not support account-level history queries
     */
    @Override
    public Map<String, Object> mapHistoryResponse(Map<String, Object> rawData) {
        throw new UnsupportedOperationException("mapHistoryResponse is not supported for EstPos.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>EstPos considers only mdStatus {@code "1"} as full 3D authentication success.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return "1".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return raw3DAuthData != null ? raw3DAuthData.get("mdStatus") : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>EstPos uses {@code ProcReturnCode} as the return code field.</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        return safeStr(rawData, "ProcReturnCode");
    }

    /**
     * EstPos-specific amount format: {@code "100001"} (integer cents, dots stripped) → {@code 1000.01}.
     *
     * @param amount raw amount string from bank
     * @return parsed amount as double
     */
    @Override
    protected double formatAmount(String amount) {
        if (amount == null || amount.isBlank()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(amount.replace(".", "")) / 100.0;
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * Maps a recurring-payment status response.
     *
     * @param rawData the raw bank response
     * @param extra   the Extra nested map
     * @return normalized recurring status response
     */
    private Map<String, Object> mapRecurringStatusResponse(Map<String, Object> rawData, Map<String, Object> extra) {
        String recurringCount = safeStr(extra, "RECURRINGCOUNT");
        int count = parseIntSafe(recurringCount);
        String status = count > 0 ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recurringId", safeStr(extra, "RECURRINGID"));
        result.put("recurringInstallmentCount", recurringCount);
        result.put("status", status);
        result.put("num_code", safeStr(extra, "NUMCODE"));
        result.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(rawData, "ErrMsg"));
        result.put("all", rawData);

        List<Map<String, Object>> recurringOrders = new ArrayList<>();
        int i = 1;
        while (extra.containsKey("ORD_ID_" + i)) {
            recurringOrders.add(mapSingleRecurringOrderStatus(extra, i));
            i++;
        }
        result.put("recurringOrders", recurringOrders);
        return result;
    }

    /**
     * Maps a single order-history transaction from tab-delimited raw parts.
     *
     * <p>Tab field order: [0]=chargeTypeCd, [1]=transStat, [2]=origTransAmt, [3]=captureAmt,
     * [4]=txDate, [5-6]=unused, [7]=hostRefNum, [8]=authCode, [9]=procReturnCode, [10]=transId.</p>
     *
     * @param rawTx split tab fields
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleOrderHistoryTransaction(String[] rawTx) {
        Map<String, Object> tx = getDefaultOrderHistoryTxResponse();
        String procReturnCode = rawTx.length > 9 ? nullIfBlank(rawTx[9]) : null;
        if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
            tx.put("status", TX_APPROVED);
        }
        tx.put("proc_return_code", procReturnCode);
        tx.put("status_detail", getStatusDetail(procReturnCode));
        tx.put("auth_code", rawTx.length > 8 ? nullIfBlank(rawTx[8]) : null);
        tx.put("transaction_id", rawTx.length > 10 ? nullIfBlank(rawTx[10]) : null);
        String chargeTypeCd = rawTx.length > 0 ? nullIfBlank(rawTx[0]) : null;
        tx.put("transaction_type", "S".equals(chargeTypeCd)
                ? Enums.TransactionType.PAY_AUTH.getValue()
                : Enums.TransactionType.REFUND.getValue());
        String transStat = rawTx.length > 1 ? nullIfBlank(rawTx[1]) : null;
        Enums.PaymentStatus orderStatus = transStat != null ? ORDER_STATUS_MAPPINGS.get(transStat) : null;
        tx.put("order_status", orderStatus != null ? orderStatus.getValue() : null);
        tx.put("transaction_time", rawTx.length > 4 ? nullIfBlank(rawTx[4]) : null);
        String origAmt = rawTx.length > 2 ? nullIfBlank(rawTx[2]) : null;
        double firstAmount = origAmt != null ? formatAmount(origAmt) : 0.0;
        tx.put("first_amount", firstAmount);
        String capAmt = rawTx.length > 3 ? nullIfBlank(rawTx[3]) : null;
        Double captureAmount = capAmt != null ? formatAmount(capAmt) : null;
        tx.put("capture_amount", captureAmount);
        tx.put("capture", TX_APPROVED.equals(tx.get("status")) && captureAmount != null && firstAmount == captureAmount);
        tx.put("ref_ret_num", rawTx.length > 7 ? nullIfBlank(rawTx[7]) : null);
        return tx;
    }

    /**
     * Maps a single recurring order status entry from the Extra map.
     *
     * @param extra the Extra nested map
     * @param i     index (1-based)
     * @return normalized recurring order entry
     */
    private Map<String, Object> mapSingleRecurringOrderStatus(Map<String, Object> extra, int i) {
        String procReturnCode = safeStr(extra, "PROC_RET_CD_" + i);
        String status;
        if (procReturnCode == null) {
            status = null;
        } else if (PROCEDURE_SUCCESS_CODE.equals(procReturnCode)) {
            status = TX_APPROVED;
        } else {
            status = TX_DECLINED;
        }

        Map<String, Object> tx = getDefaultOrderHistoryTxResponse();
        tx.put("order_id", safeStr(extra, "ORD_ID_" + i));
        tx.put("masked_number", safeStr(extra, "PAN_" + i));
        String transStat = safeStr(extra, "TRANS_STAT_" + i);
        Enums.PaymentStatus orderStatus = transStat != null ? ORDER_STATUS_MAPPINGS.get(transStat) : null;
        tx.put("order_status", orderStatus != null ? orderStatus.getValue() : null);
        tx.put("auth_code", safeStr(extra, "AUTH_CODE_" + i));
        tx.put("proc_return_code", procReturnCode);
        String chargeTypeCd = safeStr(extra, "CHARGE_TYPE_CD_" + i);
        tx.put("transaction_type", "S".equals(chargeTypeCd)
                ? Enums.TransactionType.PAY_AUTH.getValue()
                : Enums.TransactionType.REFUND.getValue());
        tx.put("status", status);
        tx.put("status_detail", getStatusDetail(procReturnCode));
        tx.put("transaction_time", safeStr(extra, "AUTH_DTTM_" + i));
        tx.put("capture_time", safeStr(extra, "CAPTURE_DTTM_" + i));
        tx.put("transaction_id", safeStr(extra, "TRANS_ID_" + i));
        tx.put("ref_ret_num", safeStr(extra, "HOST_REF_NUM_" + i));
        String origAmt = safeStr(extra, "ORIG_TRANS_AMT_" + i);
        tx.put("first_amount", origAmt != null ? formatAmount(origAmt) : null);
        String capAmt = safeStr(extra, "CAPTURE_AMT_" + i);
        tx.put("capture_amount", capAmt != null ? formatAmount(capAmt) : null);
        return mergePreferNonNull(getDefaultOrderHistoryTxResponse(), tx);
    }

    /**
     * Parses a decimal amount string (e.g., "100.00" → 100.0).
     *
     * @param amount decimal amount string
     * @return parsed double
     */
    private double parseDecimalAmount(String amount) {
        try {
            return Double.parseDouble(amount);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }
}
