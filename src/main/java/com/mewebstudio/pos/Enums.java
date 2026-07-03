package com.mewebstudio.pos;

/**
 * Enums.
 *
 * <p>Central enumeration container for all shared constant types used across the pos-gateway library.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
public final class Enums {
    private Enums() {
    }

    /**
     * Supported UI / API language codes.
     */
    public enum Language {
        TR("tr"),
        EN("en");

        private final String value;

        Language(String value) {
            this.value = value;
        }

        /**
         * Returns the string value of the language code (e.g. "tr", "en").
         *
         * @return language string value
         */
        public String getValue() {
            return value;
        }
    }

    /**
     * Supported ISO 4217 currencies.
     */
    public enum Currency {
        TRY("TRY", "949"),
        USD("USD", "840"),
        EUR("EUR", "978"),
        GBP("GBP", "826"),
        JPY("JPY", "392"),
        CHF("CHF", "756"),
        AZN("AZN", "944"),
        SEK("SEK", "752"),
        DKK("DKK", "208"),
        CAD("CAD", "124"),
        AUD("AUD", "036"),
        NOK("NOK", "578"),
        RUB("RUB", "643"),
        CNY("CNY", "156"),
        AED("AED", "784"),
        SAR("SAR", "682");

        private final String code;
        private final String numericCode;

        Currency(String code, String numericCode) {
            this.code = code;
            this.numericCode = numericCode;
        }

        /**
         * Returns the ISO 4217 alpha currency code (e.g. "TRY").
         *
         * @return alpha currency code
         */
        public String getCode() {
            return code;
        }

        /**
         * Returns the ISO 4217 numeric currency code (e.g. "949").
         *
         * @return numeric currency code
         */
        public String getNumericCode() {
            return numericCode;
        }

        /**
         * Finds a Currency by its alpha code (case-insensitive).
         *
         * @param code alpha code to look up
         * @return matching Currency
         * @throws IllegalArgumentException if the code is not recognized
         */
        public static Currency fromCode(String code) {
            for (Currency c : values()) {
                if (c.code.equalsIgnoreCase(code)) return c;
            }
            throw new IllegalArgumentException("Unknown currency code: " + code);
        }
    }

    /**
     * Payment models supported by Turkish bank gateways.
     */
    public enum PaymentModel {
        NON_SECURE("regular"),
        THREE_D_SECURE("3d"),
        THREE_D_PAY("3d_pay"),
        THREE_D_PAY_HOSTING("3d_pay_hosting"),
        THREE_D_HOST("3d_host");

        private final String value;

        PaymentModel(String value) {
            this.value = value;
        }

        /**
         * Returns the string value of the payment model.
         *
         * @return model string value
         */
        public String getValue() {
            return value;
        }
    }

    /**
     * Transaction types supported across all gateways.
     */
    public enum TransactionType {
        PAY_AUTH("pay"),
        PAY_PRE_AUTH("pre"),
        PAY_POST_AUTH("post"),
        CANCEL("cancel"),
        REFUND("refund"),
        REFUND_PARTIAL("refund_partial"),
        STATUS("status"),
        ORDER_HISTORY("order_history"),
        HISTORY("history");

        private final String value;

        TransactionType(String value) {
            this.value = value;
        }

        /**
         * Returns the string value of the transaction type.
         *
         * @return transaction type string value
         */
        public String getValue() {
            return value;
        }

        /**
         * Returns the {@link TransactionType} whose {@link #getValue()} matches the given string,
         * or {@code null} if no match is found.
         *
         * @param value string value to look up
         * @return matching enum constant or {@code null}
         */
        public static TransactionType fromValue(String value) {
            if (value == null) {
                return null;
            }
            for (TransactionType t : values()) {
                if (t.value.equals(value)) {
                    return t;
                }
            }
            return null;
        }
    }

    /**
     * Card funding types.
     */
    public enum CardType {
        CREDIT("credit"),
        DEBIT("debit");

        private final String value;

        CardType(String value) {
            this.value = value;
        }

        /**
         * Returns the string value of the card type.
         *
         * @return card type string value
         */
        public String getValue() {
            return value;
        }
    }

    /**
     * Card scheme / provider.
     */
    public enum CardProvider {
        VISA("VISA"),
        MASTERCARD("MASTER"),
        AMERICAN_EXPRESS("AMEX"),
        TROY("TROY");

        private final String value;

        CardProvider(String value) {
            this.value = value;
        }

        /**
         * Returns the string value of the card provider.
         *
         * @return card provider string value
         */
        public String getValue() {
            return value;
        }
    }

    /**
     * High-level payment status codes returned after processing.
     */
    public enum PaymentStatus {
        ERROR("ERROR"),
        PAYMENT_COMPLETED("PAYMENT_COMPLETED"),
        PAYMENT_PENDING("PAYMENT_PENDING"),
        CANCELED("CANCELED"),
        PARTIALLY_REFUNDED("PARTIALLY_REFUNDED"),
        FULLY_REFUNDED("FULLY_REFUNDED"),
        PRE_AUTH_COMPLETED("PRE_AUTH_COMPLETED");

        private final String value;

        PaymentStatus(String value) {
            this.value = value;
        }

        /**
         * Returns the string value of the payment status.
         *
         * @return payment status string value
         */
        public String getValue() {
            return value;
        }
    }
}
