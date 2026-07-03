package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;

import java.util.List;
import java.util.Map;

/**
 * IGateway.
 *
 * <p>Interface that must be implemented by all payment gateway classes.</p>
 * <p>Covers all payment operations: regular payment, 3D Secure, post-auth, cancel, refund, and status queries.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseGateway
 */
public interface IGateway {
    /**
     * Returns the gateway name (e.g. "EstPos", "GarantiPos").
     *
     * @return gateway name string
     */
    String getName();

    /**
     * Returns the list of payment models supported by this gateway.
     *
     * @return immutable list of supported {@link Enums.PaymentModel} values
     */
    List<Enums.PaymentModel> getSupportedModels();

    /**
     * Performs a non-secure (regular) payment without 3D Secure authentication.
     *
     * @param order  order details
     * @param card   credit card information
     * @param txType transaction type (PAY_AUTH or PAY_PRE_AUTH)
     */
    void makeRegularPayment(Order order, Card card, Enums.TransactionType txType);

    /**
     * Closes a pre-authorized payment (post-auth / capture).
     *
     * @param order order details with the pre-auth transaction reference
     */
    void makeRegularPostPayment(Order order);

    /**
     * Builds the 3D Secure form data for browser redirect.
     *
     * @param order  order details — must include {@code successUrl} and {@code failUrl}
     * @param model  payment model (THREE_D_SECURE, THREE_D_PAY, THREE_D_HOST, etc.)
     * @param txType transaction type
     * @param card   credit card information (maybe null for bank-hosted 3D_HOST model)
     * @return {@link ThreeDFormData} with the action URL and form field map to render as an HTML POST form
     */
    ThreeDFormData get3DFormData(Order order, Enums.PaymentModel model, Enums.TransactionType txType, Card card);

    /**
     * Processes the bank callback after 3D Secure authentication (THREE_D_SECURE model).
     *
     * <p>Verifies the hash, then performs a provision request to complete the payment.</p>
     *
     * @param callbackData POST parameters received from the bank callback
     * @param order        original order details
     * @param txType       transaction type
     * @param card         credit card information (required by some banks for the provision step)
     */
    void make3DPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType, Card card);

    /**
     * Processes the bank callback for the THREE_D_PAY / THREE_D_PAY_HOSTING model.
     *
     * <p>The bank has already charged the card; this method only validates the hash and maps the response.</p>
     *
     * @param callbackData POST parameters received from the bank callback
     * @param order        original order details
     * @param txType       transaction type
     */
    void make3DPayPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType);

    /**
     * Processes the bank callback for the THREE_D_HOST model.
     *
     * @param callbackData POST parameters received from the bank callback
     * @param order        original order details
     * @param txType       transaction type
     */
    void make3DHostPayment(Map<String, String> callbackData, Order order, Enums.TransactionType txType);

    /**
     * Cancels an order.
     *
     * @param order order to cancel — must include the original transaction reference fields
     */
    void cancel(Order order);

    /**
     * Refunds an order (full or partial amount).
     *
     * @param order order to refund — set the amount for partial refunds
     */
    void refund(Order order);

    /**
     * Queries the current status of an order.
     *
     * @param order order to query
     */
    void status(Order order);

    /**
     * Queries the full transaction history of an order.
     *
     * @param order order to query history for
     */
    void orderHistory(Order order);

    /**
     * Queries the date-range transaction history.
     *
     * <p>Expected keys in {@code data}: {@code start_date}, {@code end_date}, optionally {@code page} and {@code ip}.
     * The exact set of accepted fields is gateway-specific.</p>
     *
     * @param data query parameters
     * @throws UnsupportedOperationException if the gateway does not support date-range history queries
     */
    void history(Map<String, Object> data);

    /**
     * Sends a custom (raw) request to the bank API.
     *
     * <p>Allows callers to send any bank-specific request. The gateway adds its own authentication fields
     * and encodes the payload in the transport format used by that gateway.
     * The raw response is stored and available via {@link #getResponse()}.</p>
     *
     * @param requestData raw request fields
     * @param apiUrl      custom endpoint URL; pass {@code null} to use the gateway default non-secure endpoint
     * @throws UnsupportedOperationException if the gateway does not support custom queries
     */
    void customQuery(Map<String, Object> requestData, String apiUrl);

    /**
     * Returns whether the last operation was successful.
     *
     * @return {@code true} if the last operation succeeded
     */
    boolean isSuccess();

    /**
     * Returns the raw response from the bank for the last operation.
     *
     * @return map of response field names to their values
     */
    Map<String, Object> getResponse();
}
