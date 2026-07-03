package com.mewebstudio.pos.mapper.response;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Order;

import java.util.Map;

/**
 * IResponseDataMapper.
 *
 * <p>Contract for normalizing raw bank API responses into a consistent key-value structure.</p>
 *
 * <p>Each gateway implements its own concrete mapper that translates bank-specific field names,
 * status codes, and amount formats into the standard normalized fields defined here.</p>
 *
 * <p>Normalized response keys shared across all mappers:</p>
 * <ul>
 *   <li>{@code status} — {@code "approved"} or {@code "declined"}</li>
 *   <li>{@code order_id}, {@code transaction_id}, {@code auth_code}, {@code ref_ret_num}</li>
 *   <li>{@code proc_return_code}, {@code status_detail}, {@code error_code}, {@code error_message}</li>
 *   <li>{@code amount}, {@code currency}, {@code installment_count}, {@code transaction_type}</li>
 *   <li>{@code order_status} — {@link Enums.PaymentStatus} value; only in status/history responses</li>
 *   <li>{@code all} — the raw bank response as received</li>
 * </ul>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractResponseDataMapper
 */
public interface IResponseDataMapper {
    /**
     * Normalizes a non-3D (regular) payment API response.
     *
     * @param rawData raw bank response as a nested map
     * @param txType  the transaction type that was executed
     * @param order   the order used in the request
     * @return normalized response map
     */
    Map<String, Object> mapPaymentResponse(Map<String, Object> rawData, Enums.TransactionType txType, Order order);

    /**
     * Normalizes a 3D Secure two-step payment response by combining the 3D auth callback
     * with the subsequent provision (API) response.
     *
     * @param raw3DAuthData  POST fields received from the bank's 3D callback
     * @param rawPaymentData provision response from the bank API, or {@code null} if not performed
     * @param txType         the transaction type
     * @param order          the order used in the request
     * @return normalized response map
     */
    Map<String, Object> map3DPaymentData(
            Map<String, String> raw3DAuthData,
            Map<String, Object> rawPaymentData,
            Enums.TransactionType txType,
            Order order
    );

    /**
     * Normalizes a 3D Pay response where the bank processes the payment directly
     * during the 3D redirect (no separate provision call).
     *
     * @param raw3DAuthData POST fields received from the bank's 3D callback
     * @param txType        the transaction type
     * @param order         the order used in the request
     * @return normalized response map
     */
    Map<String, Object> map3DPayResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    );

    /**
     * Normalizes a 3D Host response where the bank's hosted page handles all card entry
     * and charges the card during the redirect.
     *
     * @param raw3DAuthData POST fields received from the bank's 3D callback
     * @param txType        the transaction type
     * @param order         the order used in the request
     * @return normalized response map
     */
    Map<String, Object> map3DHostResponseData(
            Map<String, String> raw3DAuthData,
            Enums.TransactionType txType,
            Order order
    );

    /**
     * Normalizes a refund API response.
     *
     * @param rawData raw bank response as a nested map
     * @return normalized response map
     */
    Map<String, Object> mapRefundResponse(Map<String, Object> rawData);

    /**
     * Normalizes a cancel API response.
     *
     * @param rawData raw bank response as a nested map
     * @return normalized response map
     */
    Map<String, Object> mapCancelResponse(Map<String, Object> rawData);

    /**
     * Normalizes a status query API response.
     *
     * <p>The {@code order_status} key will be populated with a {@link Enums.PaymentStatus} value
     * indicating the current state of the order (e.g., {@code PAYMENT_COMPLETED}, {@code CANCELED}).</p>
     *
     * @param rawData raw bank response as a nested map
     * @return normalized response map including {@code order_status}
     */
    Map<String, Object> mapStatusResponse(Map<String, Object> rawData);

    /**
     * Normalizes an order history API response.
     *
     * <p>The response includes a {@code transactions} list, each entry with {@code order_status}.</p>
     *
     * @param rawData raw bank response as a nested map
     * @return normalized response map including a {@code transactions} list
     */
    Map<String, Object> mapOrderHistoryResponse(Map<String, Object> rawData);

    /**
     * Normalizes a history API response (account-level transaction history).
     *
     * @param rawData raw bank response as a nested map
     * @return normalized response map including a {@code transactions} list
     */
    Map<String, Object> mapHistoryResponse(Map<String, Object> rawData);

    /**
     * Extracts the MD status code from the 3D callback POST data.
     *
     * <p>MD status indicates the result of the 3D authentication step.
     * Typically, "1" means full authentication, "2"–"4" means half authentication,
     * "0" or "5"–"9" means failure (gateway-specific).</p>
     *
     * @param raw3DAuthData POST fields received from the bank's 3D callback
     * @return MD status string, or {@code null} if not present
     */
    String extractMdStatus(Map<String, String> raw3DAuthData);

    /**
     * Returns {@code true} if the MD status indicates a successful or half-authentication.
     *
     * @param mdStatus MD status string from {@link #extractMdStatus}
     * @return true if the 3D authentication step can be considered successful
     */
    boolean is3dAuthSuccess(String mdStatus);
}
