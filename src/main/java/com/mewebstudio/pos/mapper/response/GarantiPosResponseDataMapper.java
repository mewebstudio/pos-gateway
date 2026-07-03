package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GarantiPosResponseDataMapper.
 *
 * <p>Normalizes Garanti BBVA Virtual POS API responses.</p>
 *
 * <p>Bank-specific details:</p>
 * <ul>
 *   <li>Success code: {@code "00"} in {@code Transaction.Response.Code} (nested)</li>
 *   <li>is3dAuthSuccess: accepts {@code "1"}, {@code "2"}, {@code "3"}, {@code "4"}</li>
 *   <li>extractMdStatus: reads {@code mdstatus} (all lowercase)</li>
 *   <li>mapRefundResponse delegates to mapCancelResponse</li>
 *   <li>map3DHostResponseData throws {@link UnsupportedOperationException}</li>
 *   <li>Amount format: integer cents / 100 (e.g., {@code "100001"} → {@code 1000.01})</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public class GarantiPosResponseDataMapper extends AbstractResponseDataMapper {
    /**
     * Constructs the mapper and initializes bank response codes.
     */
    public GarantiPosResponseDataMapper() {
        codes.put(PROCEDURE_SUCCESS_CODE, TX_APPROVED);
        codes.put("96", "general_error");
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
        codes.put("92", "invalid_transaction");
        codes.put("99", "general_error");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order) {
        logger.debug("GarantiPos: mapping payment response");
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, Enums.PaymentModel.NON_SECURE);
        if (rawData == null || rawData.isEmpty()) {
            return defaultResponse;
        }
        rawData = emptyStringsToNull(rawData);

        String procReturnCode = getProcReturnCode(rawData);
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> transaction = safeMap(rawData, "Transaction");

        String provDate = transaction != null ? safeStr(transaction, "ProvDate") : null;
        Map<String, Object> response = safeMap(transaction, "Response");

        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("order_id", safeNestedStr(rawData, "OrderID"));
        mapped.put("group_id", safeNestedStr(rawData, "GroupID"));
        mapped.put("auth_code", TX_APPROVED.equals(status) ? safeStr(transaction, "AuthCode") : null);
        mapped.put("ref_ret_num", TX_APPROVED.equals(status) ? safeStr(transaction, "RetrefNum") : null);
        mapped.put("batch_num", TX_APPROVED.equals(status) ? safeStr(transaction, "BatchNum") : null);
        mapped.put("transaction_time", TX_APPROVED.equals(status) ? provDate : null);
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("status", status);
        mapped.put("currency", order != null ? order.getCurrency().getCode() : null);
        mapped.put("amount", order != null ? order.getAmount().doubleValue() : null);
        mapped.put("status_detail", getStatusDetail(procReturnCode));
        mapped.put("error_code", TX_APPROVED.equals(status) ? null : safeStr(response, "ReasonCode"));
        mapped.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(response, "ErrorMsg"));
        mapped.put("all", rawData);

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
        logger.debug("GarantiPos: mapping 3D payment data");
        Map<String, Object> commonResult = map3DCommonResponseData(raw3DAuthData, Enums.PaymentModel.THREE_D_SECURE);
        String mdStatus = extractMdStatus(raw3DAuthData);

        if (is3dAuthSuccess(mdStatus)) {
            commonResult.put("auth_code", raw3DAuthData.get("authcode"));
            commonResult.put("transaction_id", raw3DAuthData.get("transid"));
            commonResult.put("ref_ret_num", raw3DAuthData.get("hostrefnum"));
            commonResult.put("masked_number", raw3DAuthData.get("MaskedPan"));
            commonResult.put("tx_status", raw3DAuthData.get("txnstatus"));
            commonResult.put("eci", raw3DAuthData.get("eci"));
            commonResult.put("cavv", raw3DAuthData.get("cavv"));
        }

        Enums.PaymentModel paymentModel = resolvePaymentModel(raw3DAuthData.get("secure3dsecuritylevel"));
        if (paymentModel == null) {
            paymentModel = Enums.PaymentModel.THREE_D_SECURE;
        }
        Map<String, Object> defaultPaymentResponse = getDefaultPaymentResponse(txType, paymentModel);

        if (!TX_APPROVED.equals(commonResult.get("status")) || rawPaymentData == null) {
            return mergePreferNonNull(defaultPaymentResponse, commonResult);
        }

        Map<String, Object> rawPayment = emptyStringsToNull(rawPaymentData);
        String procReturnCode = getProcReturnCode(rawPayment);
        String paymentStatus = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;
        Map<String, Object> transaction = safeMap(rawPayment, "Transaction");
        Map<String, Object> txResponse = safeMap(transaction, "Response");
        String provDate = transaction != null ? safeStr(transaction, "ProvDate") : null;

        Map<String, Object> mappedPayment = new LinkedHashMap<>();
        mappedPayment.put("group_id", safeStr(transaction, "SequenceNum"));
        mappedPayment.put("auth_code", safeStr(transaction, "AuthCode"));
        mappedPayment.put("ref_ret_num", safeStr(transaction, "RetrefNum"));
        mappedPayment.put("batch_num", safeStr(transaction, "BatchNum"));
        mappedPayment.put("transaction_time", TX_APPROVED.equals(paymentStatus) ? provDate : null);
        mappedPayment.put("error_code", TX_APPROVED.equals(paymentStatus) ? null : safeStr(txResponse, "ReasonCode"));
        mappedPayment.put("error_message", TX_APPROVED.equals(paymentStatus) ? null : safeStr(txResponse, "ErrorMsg"));
        mappedPayment.put("all", rawPaymentData);
        mappedPayment.put("proc_return_code", procReturnCode);
        mappedPayment.put("status", paymentStatus);
        mappedPayment.put("status_detail", getStatusDetail(procReturnCode));

        Map<String, Object> mergedPayment = mergePreferNonNull(defaultPaymentResponse, mappedPayment);
        return mergePreferNonNull(commonResult, mergedPayment);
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
        Map<String, Object> threeDAuthResult = map3DCommonResponseData(raw3DAuthData, Enums.PaymentModel.THREE_D_PAY);
        String threeDAuthStatus = (String) threeDAuthResult.get("status");
        String procReturnCode = raw3DAuthData.get("procreturncode");
        String paymentStatus = TX_APPROVED.equals(threeDAuthStatus) && PROCEDURE_SUCCESS_CODE.equals(procReturnCode)
                ? TX_APPROVED : TX_DECLINED;

        Enums.PaymentModel paymentModel = resolvePaymentModel(raw3DAuthData.get("secure3dsecuritylevel"));
        if (paymentModel == null) {
            paymentModel = Enums.PaymentModel.THREE_D_PAY;
        }
        Map<String, Object> defaultResponse = getDefaultPaymentResponse(txType, paymentModel);
        defaultResponse.put("status", paymentStatus);
        defaultResponse.put("all", raw3DAuthData);

        if (TX_APPROVED.equals(threeDAuthStatus)) {
            threeDAuthResult.put("auth_code", raw3DAuthData.get("authcode"));
            threeDAuthResult.put("transaction_id", raw3DAuthData.get("transid"));
            threeDAuthResult.put("ref_ret_num", raw3DAuthData.get("hostrefnum"));
            threeDAuthResult.put("masked_number", raw3DAuthData.get("MaskedPan"));
            threeDAuthResult.put("tx_status", raw3DAuthData.get("txnstatus"));
            threeDAuthResult.put("eci", raw3DAuthData.get("eci"));
            threeDAuthResult.put("cavv", raw3DAuthData.get("cavv"));
        }

        if (!TX_APPROVED.equals(paymentStatus)) {
            defaultResponse.put("error_message", raw3DAuthData.get("errmsg"));
            defaultResponse.put("error_code", procReturnCode);
        } else {
            defaultResponse.put("transaction_time", "now");
        }

        return mergePreferNonNull(threeDAuthResult, defaultResponse);
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException Garanti does not support 3D Host
     */
    @Override
    public Map<String, Object> map3DHostResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    ) {
        throw new UnsupportedOperationException("map3DHostResponseData is not implemented for GarantiPos.");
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

        Map<String, Object> transaction = safeMap(rawData, "Transaction");
        Map<String, Object> txResponse = safeMap(transaction, "Response");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", safeNestedStr(rawData, "OrderID"));
        result.put("group_id", safeNestedStr(rawData, "GroupID"));
        result.put("transaction_id", null);
        result.put("auth_code", safeStr(transaction, "AuthCode"));
        result.put("ref_ret_num", safeStr(transaction, "RetrefNum"));
        result.put("proc_return_code", procReturnCode);
        result.put("error_code", safeStr(txResponse, "Code"));
        result.put("error_message", safeStr(txResponse, "ErrorMsg"));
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

        Map<String, Object> transaction = safeMap(rawData, "Transaction");
        Map<String, Object> txResponse = safeMap(transaction, "Response");
        Map<String, Object> orderInqResult = safeNestedMap(rawData, "Order", "OrderInqResult");

        Map<String, Object> defaultResponse = getDefaultStatusResponse(rawData);

        String orderStatusRaw = safeStr(orderInqResult, "Status");
        String orderStatus = "WAITINGPOSTAUTH".equals(orderStatusRaw)
                ? Enums.PaymentStatus.PRE_AUTH_COMPLETED.getValue()
                : orderStatusRaw;

        Map<String, Object> mapped = new LinkedHashMap<>();
        mapped.put("order_id", safeNestedStr(rawData, "OrderID"));
        mapped.put("auth_code", safeStr(orderInqResult, "AuthCode"));
        mapped.put("ref_ret_num", safeStr(orderInqResult, "RetrefNum"));
        mapped.put("installment_count", mapInstallment(safeStr(orderInqResult, "InstallmentCnt")));
        mapped.put("proc_return_code", procReturnCode);
        mapped.put("order_status", orderStatus);
        mapped.put("status", status);
        mapped.put("status_detail", getStatusDetail(procReturnCode));
        mapped.put("error_code", TX_APPROVED.equals(status) ? null : safeStr(txResponse, "Code"));
        mapped.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(txResponse, "ErrorMsg"));

        if (TX_APPROVED.equals(status) && orderInqResult != null) {
            String transTime = firstNonNull(safeStr(orderInqResult, "ProvDate"), safeStr(orderInqResult, "PreAuthDate"));
            mapped.put("transaction_time", transTime);
            mapped.put("capture_time", safeStr(orderInqResult, "AuthDate"));
            mapped.put("masked_number", safeStr(orderInqResult, "CardNumberMasked"));
            String amount = safeStr(orderInqResult, "AuthAmount");
            Double captureAmount = amount != null ? formatAmount(amount) : null;
            mapped.put("capture_amount", captureAmount);
            String firstAmountRaw = amount != null && Double.parseDouble(amount) > 0
                    ? amount : safeStr(orderInqResult, "PreAuthAmount");
            Double firstAmount = firstAmountRaw != null ? formatAmount(firstAmountRaw) : null;
            mapped.put("first_amount", firstAmount);
            mapped.put("capture", firstAmount != null && firstAmount > 0
                    ? captureAmount != null && captureAmount.equals(firstAmount) : null);
        }

        return mergePreferNonNull(defaultResponse, mapped);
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
        if (TX_APPROVED.equals(status)) {
            Object rawTxs = getNestedValue(rawData, "Order", "OrderHistInqResult", "OrderTxnList", "OrderTxn");
            if (rawTxs instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> tx = (Map<String, Object>) m;
                        transactions.add(mapSingleOrderHistoryTx(tx));
                    }
                }
            } else if (rawTxs instanceof Map<?, ?> single) {
                @SuppressWarnings("unchecked")
                Map<String, Object> tx = (Map<String, Object>) single;
                transactions.add(mapSingleOrderHistoryTx(tx));
            }
        }

        Map<String, Object> txResponse = safeNestedMap(rawData, "Transaction", "Response");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", safeNestedStr(rawData, "OrderID"));
        result.put("proc_return_code", procReturnCode);
        result.put("error_code", TX_DECLINED.equals(status) ? procReturnCode : null);
        result.put("error_message", TX_DECLINED.equals(status) ? safeStr(txResponse, "ErrorMsg") : null);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("trans_count", transactions.size());
        result.put("transactions", transactions);
        result.put("all", rawData);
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
        if (TX_APPROVED.equals(status)) {
            Object rawTxs = getNestedValue(rawData, "Order", "OrderListInqResult", "OrderTxnList", "OrderTxn");
            if (rawTxs instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> tx = (Map<String, Object>) m;
                        transactions.add(mapSingleHistoryTx(tx));
                    }
                }
            } else if (rawTxs instanceof Map<?, ?> single) {
                @SuppressWarnings("unchecked")
                Map<String, Object> tx = (Map<String, Object>) single;
                transactions.add(mapSingleHistoryTx(tx));
            }
        }

        Map<String, Object> txResponse = safeNestedMap(rawData, "Transaction", "Response");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("proc_return_code", procReturnCode);
        result.put("error_code", TX_DECLINED.equals(status) ? procReturnCode : null);
        result.put("error_message", TX_DECLINED.equals(status) ? safeStr(txResponse, "ErrorMsg") : null);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("trans_count", transactions.size());
        result.put("transactions", transactions);
        result.put("all", rawData);
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Garanti: mdStatus {@code "1"}, {@code "2"}, {@code "3"}, {@code "4"} = success.</p>
     */
    @Override
    public boolean is3dAuthSuccess(String mdStatus) {
        return "1".equals(mdStatus) || "2".equals(mdStatus) || "3".equals(mdStatus) || "4".equals(mdStatus);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Garanti: reads {@code mdstatus} (all lowercase).</p>
     */
    @Override
    public String extractMdStatus(Map<String, String> raw3DAuthData) {
        return raw3DAuthData != null ? raw3DAuthData.get("mdstatus") : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Garanti: proc-return-code is nested at {@code Transaction.Response.Code}.</p>
     */
    @Override
    protected String getProcReturnCode(Map<String, Object> rawData) {
        Map<String, Object> transaction = safeMap(rawData, "Transaction");
        Map<String, Object> response = safeMap(transaction, "Response");
        return safeStr(response, "Code");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Garanti format: integer cents / 100 (e.g., {@code "100001"} → {@code 1000.01}).</p>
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
     * <p>Garanti uses {@code "Pesin"} or {@code "1"} to mean no installments.</p>
     */
    @Override
    protected int mapInstallment(String installment) {
        if (installment == null || installment.isBlank()) {
            return 0;
        }
        if ("Pesin".equals(installment) || "1".equals(installment)) {
            return 0;
        }
        return super.mapInstallment(installment);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Garanti security level: {@code "1"} = Full 3D; {@code "2"/"3"/"4"} = Half 3D.</p>
     */
    @Override
    protected String mapResponseTransactionSecurity(String mdStatus) {
        if (!is3dAuthSuccess(mdStatus)) {
            return "MPI fallback";
        }
        return "1".equals(mdStatus) ? "Full 3D Secure" : "Half 3D Secure";
    }

    /**
     * Builds the common 3D response map for Garanti 3D callback data.
     *
     * @param raw3DAuthData raw 3D auth POST fields
     * @param paymentModel  the payment model in use
     * @return partial normalized response
     */
    private Map<String, Object> map3DCommonResponseData(Map<String, String> raw3DAuthData, Enums.PaymentModel paymentModel) {
        String procReturnCode = raw3DAuthData.get("procreturncode");
        String mdStatus = extractMdStatus(raw3DAuthData);

        String status = is3dAuthSuccess(mdStatus) && !"Error".equals(raw3DAuthData.get("response"))
                ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", raw3DAuthData.get("oid"));
        result.put("transaction_id", null);
        result.put("auth_code", null);
        result.put("ref_ret_num", null);
        result.put("transaction_security", mdStatus != null ? mapResponseTransactionSecurity(mdStatus) : null);
        result.put("transaction_type", raw3DAuthData.get("txntype"));
        result.put("proc_return_code", procReturnCode);
        result.put("md_status", mdStatus);
        result.put("status", status);
        result.put("status_detail", getStatusDetail(procReturnCode));
        result.put("masked_number", null);
        String amountStr = raw3DAuthData.get("txnamount");
        result.put("amount", amountStr != null ? formatAmount(amountStr) : null);
        result.put("currency", raw3DAuthData.get("txncurrencycode") != null
                ? mapCurrencyByNumericCode(raw3DAuthData.get("txncurrencycode")) : null);
        result.put("installment_count", mapInstallment(raw3DAuthData.get("txninstallmentcount")));
        result.put("tx_status", null);
        result.put("eci", null);
        result.put("cavv", null);
        result.put("error_code", "Error".equals(raw3DAuthData.get("response")) ? procReturnCode : null);
        result.put("error_message", TX_APPROVED.equals(status) ? null : raw3DAuthData.get("errmsg"));
        result.put("md_error_message", TX_APPROVED.equals(status) ? null : raw3DAuthData.get("mderrormessage"));

        if (paymentModel == Enums.PaymentModel.THREE_D_SECURE) {
            result.put("3d_all", raw3DAuthData);
        }
        return result;
    }

    /**
     * Maps a single order-history transaction from order-history response.
     *
     * @param rawTx raw transaction map
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleOrderHistoryTx(Map<String, Object> rawTx) {
        String procReturnCode = safeStr(rawTx, "Status");
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> tx = getDefaultOrderHistoryTxResponse();
        tx.put("auth_code", safeStr(rawTx, "AuthCode"));
        tx.put("ref_ret_num", safeStr(rawTx, "RetrefNum"));
        tx.put("proc_return_code", procReturnCode);
        tx.put("status", status);
        tx.put("status_detail", getStatusDetail(procReturnCode));
        tx.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        tx.put("transaction_type", safeStr(rawTx, "Type"));

        if (TX_APPROVED.equals(status)) {
            String transTime = firstNonNull(safeStr(rawTx, "ProvDate"),
                    safeStr(rawTx, "PreAuthDate"), safeStr(rawTx, "AuthDate"));
            tx.put("transaction_time", transTime);
            tx.put("capture_time", safeStr(rawTx, "AuthDate"));
            String amount = safeStr(rawTx, "AuthAmount");
            Double captureAmount = amount != null ? formatAmount(amount) : null;
            tx.put("capture_amount", captureAmount);
            String firstAmtRaw = amount != null && !amount.equals("0") ? amount : safeStr(rawTx, "PreAuthAmount");
            Double firstAmount = firstAmtRaw != null ? formatAmount(firstAmtRaw) : null;
            tx.put("first_amount", firstAmount);
            tx.put("capture", firstAmount != null && firstAmount > 0
                    ? captureAmount != null && captureAmount.equals(firstAmount) : null);
            String currencyCode = safeStr(rawTx, "CurrencyCode");
            tx.put("currency", currencyCode != null && !"0".equals(currencyCode)
                    ? mapCurrencyByNumericCode(currencyCode) : null);
        }
        return tx;
    }

    /**
     * Maps a single history transaction from the account-level history response.
     *
     * @param rawTx raw transaction map
     * @return normalized transaction map
     */
    private Map<String, Object> mapSingleHistoryTx(Map<String, Object> rawTx) {
        String procReturnCode = safeStr(rawTx, "ResponseCode");
        String status = PROCEDURE_SUCCESS_CODE.equals(procReturnCode) ? TX_APPROVED : TX_DECLINED;

        Map<String, Object> tx = getDefaultOrderHistoryTxResponse();
        tx.put("auth_code", safeStr(rawTx, "AuthCode"));
        tx.put("ref_ret_num", safeStr(rawTx, "RetrefNum"));
        tx.put("order_id", safeStr(rawTx, "OrderID"));
        tx.put("batch_num", safeStr(rawTx, "BatchNum"));
        tx.put("proc_return_code", procReturnCode);
        tx.put("transaction_type", safeStr(rawTx, "TrxType"));
        tx.put("order_status", mapHistoryOrderStatus(safeStr(rawTx, "Status"), (String) tx.get("transaction_type")));
        tx.put("status", status);
        tx.put("status_detail", getStatusDetail(procReturnCode));
        tx.put("error_code", TX_APPROVED.equals(status) ? null : procReturnCode);
        tx.put("error_message", TX_APPROVED.equals(status) ? null : safeStr(rawTx, "SysErrMsg"));
        tx.put("payment_model", "3D".equals(safeStr(rawTx, "SafeType"))
                ? Enums.PaymentModel.THREE_D_SECURE.getValue() : Enums.PaymentModel.NON_SECURE.getValue());
        tx.put("transaction_time", safeStr(rawTx, "LastTrxDate"));

        if (TX_APPROVED.equals(status)) {
            tx.put("masked_number", safeStr(rawTx, "CardNumberMasked"));
            tx.put("installment_count", mapInstallment(safeStr(rawTx, "InstallmentCnt")));
            tx.put("currency", safeStr(rawTx, "CurrencyCode") != null
                    ? mapCurrencyByNumericCode(safeStr(rawTx, "CurrencyCode")) : null);
            String authAmount = safeStr(rawTx, "AuthAmount");
            Double firstAmount = authAmount != null ? formatAmount(authAmount) : null;
            tx.put("first_amount", firstAmount);

            if (Enums.PaymentStatus.PAYMENT_COMPLETED.getValue().equals(tx.get("order_status"))) {
                tx.put("capture_amount", firstAmount);
                tx.put("capture", firstAmount != null && firstAmount > 0 ? Boolean.TRUE : null);
                tx.put("capture_time", safeStr(rawTx, "LastTrxDate"));
            }
        }
        return tx;
    }

    /**
     * Maps a Garanti history status string to a {@link Enums.PaymentStatus} value.
     *
     * @param txStatus raw status string (e.g., {@code "Basarili"}, {@code "Iptal"})
     * @param txType   mapped transaction type string
     * @return payment status value or {@code null}
     */
    private String mapHistoryOrderStatus(String txStatus, String txType) {
        if (txType == null || txStatus == null) {
            return null;
        }
        if ("Basarili".equals(txStatus) || "Onaylandi".equals(txStatus)) {
            if (Enums.TransactionType.CANCEL.getValue().equals(txType)) {
                return Enums.PaymentStatus.CANCELED.getValue();
            }
            if (Enums.TransactionType.REFUND.getValue().equals(txType)) {
                return Enums.PaymentStatus.FULLY_REFUNDED.getValue();
            }
            if (Enums.TransactionType.PAY_AUTH.getValue().equals(txType)
                    || Enums.TransactionType.PAY_POST_AUTH.getValue().equals(txType)) {
                return Enums.PaymentStatus.PAYMENT_COMPLETED.getValue();
            }
            if (Enums.TransactionType.PAY_PRE_AUTH.getValue().equals(txType)) {
                return Enums.PaymentStatus.PRE_AUTH_COMPLETED.getValue();
            }
            return null;
        }
        if ("Iptal".equals(txStatus)) {
            return null;
        }
        return Enums.PaymentStatus.ERROR.getValue();
    }

    /**
     * Safely reads a string value nested under the {@code "Order"} key.
     *
     * @param map      the root map
     * @param innerKey second-level key under {@code "Order"}
     * @return string value or {@code null}
     */
    private String safeNestedStr(Map<String, Object> map, String innerKey) {
        Map<String, Object> outer = safeMap(map, "Order");
        return safeStr(outer, innerKey);
    }

    /**
     * Safely reads a nested map two levels deep.
     *
     * @param map  the root map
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
     * Traverses nested maps by the given keys and returns the final value.
     *
     * @param map  root map
     * @param keys successive keys
     * @return value at the deepest key or {@code null}
     */
    @SuppressWarnings("unchecked")
    private Object getNestedValue(Map<String, Object> map, String... keys) {
        Object current = map;
        for (String key : keys) {
            if (!(current instanceof Map)) {
                return null;
            }
            current = ((Map<String, Object>) current).get(key);
        }
        return current;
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
}
