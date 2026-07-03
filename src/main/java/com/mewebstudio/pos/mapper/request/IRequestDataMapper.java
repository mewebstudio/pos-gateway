package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;

import java.util.Map;

/**
 * IRequestDataMapper.
 *
 * <p>Contract for building gateway-specific API request data from normalized input.</p>
 *
 * <p>Each gateway implements its own concrete mapper that translates {@link Order}, {@link Card},
 * and {@link IAccount} objects into the raw key-value (or nested map) structures expected by
 * the bank's API.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public interface IRequestDataMapper {
    /**
     * Builds the form data required for the 3D Secure redirect step.
     *
     * @param account    gateway account credentials
     * @param order      order details (id, amount, currency, URLs, etc.)
     * @param model      payment model (3D_SECURE, 3D_PAY, 3D_HOST, etc.)
     * @param txType     transaction type
     * @param gatewayUrl bank's 3D redirect URL
     * @param card       credit card (maybe {@code null} for host-based models)
     * @return form data ready for HTML rendering
     */
    ThreeDFormData create3DFormData(
            IAccount account,
            Order order,
            Enums.PaymentModel model,
            Enums.TransactionType txType,
            String gatewayUrl,
            Card card
    );

    /**
     * Builds the provision request data sent to the bank API after 3D callback.
     *
     * @param account      gateway account credentials
     * @param order        order details
     * @param txType       transaction type
     * @param callbackData POST fields received from the bank's 3D callback
     * @return request data map to be serialized and sent to the bank
     */
    Map<String, Object> create3DPaymentRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType txType,
            Map<String, String> callbackData
    );

    /**
     * Builds a non-3D (regular) payment request.
     *
     * @param account gateway account credentials
     * @param order   order details
     * @param txType  transaction type (PAY_AUTH or PAY_PRE_AUTH)
     * @param card    credit card data
     * @return request data map
     */
    Map<String, Object> createNonSecurePaymentRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType txType,
            Card card
    );

    /**
     * Builds a post-authorization (capture) request for a pre-authorized payment.
     *
     * @param account gateway account credentials
     * @param order   order with id and capture amount
     * @return request data map
     */
    Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order);

    /**
     * Builds a status query request.
     *
     * @param account gateway account credentials
     * @param order   order to query
     * @return request data map
     */
    Map<String, Object> createStatusRequestData(IAccount account, Order order);

    /**
     * Builds a cancel (void) request.
     *
     * @param account gateway account credentials
     * @param order   order to cancel
     * @return request data map
     */
    Map<String, Object> createCancelRequestData(IAccount account, Order order);

    /**
     * Builds a refund request.
     *
     * @param account      gateway account credentials
     * @param order        order with refund amount
     * @param refundTxType refund transaction type (REFUND or REFUND_PARTIAL)
     * @return request data map
     */
    Map<String, Object> createRefundRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType refundTxType
    );

    /**
     * Builds an order history query request.
     *
     * @param account gateway account credentials
     * @param order   order whose history to retrieve
     * @return request data map
     */
    Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order);

    /**
     * Builds an account-level history query request.
     *
     * @param account gateway account credentials
     * @param data    optional filter parameters (dates, batch number, etc.)
     * @return request data map
     * @throws UnsupportedOperationException if the gateway does not support history queries
     */
    Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data);

    /**
     * Adds account credentials and default fields to a manually constructed request.
     *
     * @param account     gateway account credentials
     * @param requestData user-supplied request fields
     * @return merged request data map
     */
    Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData);
}
