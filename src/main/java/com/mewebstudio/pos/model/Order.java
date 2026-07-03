package com.mewebstudio.pos.model;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

import java.math.BigDecimal;

/**
 * Order.
 *
 * <p>Represents a payment order used across all gateway operations.</p>
 * <p>Use the nested {@link Builder} to construct instances with validation.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
public class Order {
    private String id;

    private String groupId;

    private String subMerchantId;

    private BigDecimal amount;

    private Enums.Currency currency = Enums.Currency.TRY;

    private int installment = 0;

    private String successUrl;

    private String failUrl;

    private String ip;

    private String email;

    private Address billingAddress;

    private Address shippingAddress;

    private Order() {
    }

    /**
     * Returns the merchant order ID.
     *
     * @return order ID
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the group ID used for grouping related orders.
     *
     * @return group ID, or {@code null} if not set
     */
    public String getGroupId() {
        return groupId;
    }

    /**
     * Returns the sub-merchant ID for marketplace payments.
     *
     * @return sub-merchant ID, or {@code null} if not set
     */
    public String getSubMerchantId() {
        return subMerchantId;
    }

    /**
     * Returns the payment amount.
     *
     * @return amount as BigDecimal
     */
    public BigDecimal getAmount() {
        return amount;
    }

    /**
     * Returns the currency.
     *
     * @return currency
     */
    public Enums.Currency getCurrency() {
        return currency;
    }

    /**
     * Returns the instalment count (0 or 1 = single payment).
     *
     * @return instalment count
     */
    public int getInstallment() {
        return installment;
    }

    /**
     * Returns the success callback URL.
     *
     * @return success URL, or {@code null} if not set
     */
    public String getSuccessUrl() {
        return successUrl;
    }

    /**
     * Returns the failure callback URL.
     *
     * @return fail URL, or {@code null} if not set
     */
    public String getFailUrl() {
        return failUrl;
    }

    /**
     * Returns the customer IP address.
     *
     * @return IP address string, or {@code null} if not set
     */
    public String getIp() {
        return ip;
    }

    /**
     * Returns the customer e-mail address.
     *
     * @return e-mail, or {@code null} if not set
     */
    public String getEmail() {
        return email;
    }

    /**
     * Returns the billing address.
     *
     * @return billing address, or {@code null} if not set
     */
    public Address getBillingAddress() {
        return billingAddress;
    }

    /**
     * Returns the shipping address.
     *
     * @return shipping address, or {@code null} if not set
     */
    public Address getShippingAddress() {
        return shippingAddress;
    }

    /**
     * Overrides the success URL (used by some gateways during callback processing).
     *
     * @param successUrl success callback URL
     */
    public void setSuccessUrl(String successUrl) {
        this.successUrl = successUrl;
    }

    /**
     * Overrides the failure URL (used by some gateways during callback processing).
     *
     * @param failUrl failure callback URL
     */
    public void setFailUrl(String failUrl) {
        this.failUrl = failUrl;
    }

    /**
     * Returns the amount formatted as a decimal string (e.g. "100.00").
     *
     * @return formatted amount string
     */
    public String getFormattedAmount() {
        return String.format("%.2f", amount);
    }

    /**
     * Returns the amount in the lowest currency unit (kuruş for TRY), as a plain integer string.
     *
     * @return amount in lowest unit (e.g. "10000" for 100.00 TRY)
     */
    public String getAmountInLowestUnit() {
        return amount.multiply(BigDecimal.valueOf(100)).toBigInteger().toString();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return String.format("Order{id='%s', amount=%s %s, installment=%d}",
                id, amount, currency.getCode(), installment);
    }

    /**
     * Builder for {@link Order}.
     */
    public static class Builder {
        private final Order order = new Order();

        /**
         * Sets the merchant order ID.
         *
         * @param id unique order identifier
         * @return this builder
         */
        public Builder id(String id) {
            order.id = id;
            return this;
        }

        /**
         * Sets the group ID.
         *
         * @param groupId group identifier
         * @return this builder
         */
        public Builder groupId(String groupId) {
            order.groupId = groupId;
            return this;
        }

        /**
         * Sets the sub-merchant ID.
         *
         * @param subMerchantId sub-merchant identifier
         * @return this builder
         */
        public Builder subMerchantId(String subMerchantId) {
            order.subMerchantId = subMerchantId;
            return this;
        }

        /**
         * Sets the payment amount.
         *
         * @param amount payment amount
         * @return this builder
         */
        public Builder amount(BigDecimal amount) {
            order.amount = amount;
            return this;
        }

        /**
         * Sets the payment amount from a double value.
         *
         * @param amount payment amount
         * @return this builder
         */
        public Builder amount(double amount) {
            order.amount = BigDecimal.valueOf(amount);
            return this;
        }

        /**
         * Sets the currency.
         *
         * @param currency ISO 4217 currency
         * @return this builder
         */
        public Builder currency(Enums.Currency currency) {
            order.currency = currency;
            return this;
        }

        /**
         * Sets the instalment count (0 or 1 = single payment).
         *
         * @param installment instalment count
         * @return this builder
         */
        public Builder installment(int installment) {
            order.installment = installment;
            return this;
        }

        /**
         * Sets the success callback URL.
         *
         * @param successUrl URL to redirect to on payment success
         * @return this builder
         */
        public Builder successUrl(String successUrl) {
            order.successUrl = successUrl;
            return this;
        }

        /**
         * Sets the failure callback URL.
         *
         * @param failUrl URL to redirect to on payment failure
         * @return this builder
         */
        public Builder failUrl(String failUrl) {
            order.failUrl = failUrl;
            return this;
        }

        /**
         * Sets the customer IP address.
         *
         * @param ip IP address string
         * @return this builder
         */
        public Builder ip(String ip) {
            order.ip = ip;
            return this;
        }

        /**
         * Sets the customer e-mail address.
         *
         * @param email e-mail address
         * @return this builder
         */
        public Builder email(String email) {
            order.email = email;
            return this;
        }

        /**
         * Sets the billing address.
         *
         * @param billingAddress billing address
         * @return this builder
         */
        public Builder billingAddress(Address billingAddress) {
            order.billingAddress = billingAddress;
            return this;
        }

        /**
         * Sets the shipping address.
         *
         * @param shippingAddress shipping address
         * @return this builder
         */
        public Builder shippingAddress(Address shippingAddress) {
            order.shippingAddress = shippingAddress;
            return this;
        }

        /**
         * Builds and validates the {@link Order} instance.
         *
         * @return validated Order
         * @throws MissingParameterException if order ID or amount is missing / invalid
         */
        public Order build() {
            if (order.id == null || order.id.isBlank())
                throw new MissingParameterException("Order ID is required.");
            if (order.amount == null || order.amount.compareTo(BigDecimal.ZERO) <= 0)
                throw new MissingParameterException("Order amount must be greater than zero.");
            return order;
        }
    }
}
