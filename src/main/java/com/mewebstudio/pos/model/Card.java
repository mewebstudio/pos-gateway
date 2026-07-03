package com.mewebstudio.pos.model;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * Card.
 *
 * <p>Represents credit or debit card data used in payment requests.</p>
 * <p>Use the nested {@link Builder} to construct instances with validation.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
public class Card {
    private String number;

    private String expiryMonth;

    private String expiryYear;

    private String cvv;

    private String holderName;

    private Enums.CardType type;

    private Enums.CardProvider provider;

    private Card() {
    }

    /**
     * Returns the card number (PAN).
     *
     * @return card number
     */
    public String getNumber() {
        return number;
    }

    /**
     * Returns the two-digit expiry month (e.g. "09").
     *
     * @return expiry month
     */
    public String getExpiryMonth() {
        return expiryMonth;
    }

    /**
     * Returns the two-digit expiry year (e.g. "26").
     *
     * @return expiry year
     */
    public String getExpiryYear() {
        return expiryYear;
    }

    /**
     * Returns the card security code (CVV/CVC).
     *
     * @return CVV
     */
    public String getCvv() {
        return cvv;
    }

    /**
     * Returns the cardholder name as embossed on the card.
     *
     * @return cardholder name, or {@code null} if not set
     */
    public String getHolderName() {
        return holderName;
    }

    /**
     * Returns the card funding type (credit or debit).
     *
     * @return card type, or {@code null} if not set
     */
    public Enums.CardType getType() {
        return type;
    }

    /**
     * Returns the card scheme / provider.
     *
     * @return card provider, or {@code null} if not set
     */
    public Enums.CardProvider getProvider() {
        return provider;
    }

    /**
     * Returns the expiry date in "MM/YY" format.
     *
     * @return expiry date string
     */
    public String getExpiryDate() {
        return expiryMonth + "/" + expiryYear;
    }

    /**
     * Returns the expiry date in compact "MMYY" format used by most Turkish bank APIs.
     *
     * @return compact expiry date string
     */
    public String getExpiryDateCompact() {
        return expiryMonth + expiryYear;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return String.format("Card{number='%s****', expiry='%s/%s', holder='%s'}",
                number.substring(0, Math.min(4, number.length())), expiryMonth, expiryYear, holderName);
    }

    /**
     * Builder for {@link Card}.
     */
    public static class Builder {
        private final Card card = new Card();

        /**
         * Sets the card number (PAN).
         *
         * @param number card number
         * @return this builder
         */
        public Builder number(String number) {
            card.number = number;
            return this;
        }

        /**
         * Sets the two-digit expiry month.
         *
         * @param expiryMonth expiry month (e.g. "09")
         * @return this builder
         */
        public Builder expiryMonth(String expiryMonth) {
            card.expiryMonth = expiryMonth;
            return this;
        }

        /**
         * Sets the two-digit expiry year.
         *
         * @param expiryYear expiry year (e.g. "26")
         * @return this builder
         */
        public Builder expiryYear(String expiryYear) {
            card.expiryYear = expiryYear;
            return this;
        }

        /**
         * Sets the card security code (CVV/CVC).
         *
         * @param cvv CVV value
         * @return this builder
         */
        public Builder cvv(String cvv) {
            card.cvv = cvv;
            return this;
        }

        /**
         * Sets the cardholder name.
         *
         * @param holderName cardholder name
         * @return this builder
         */
        public Builder holderName(String holderName) {
            card.holderName = holderName;
            return this;
        }

        /**
         * Sets the card funding type.
         *
         * @param type credit or debit
         * @return this builder
         */
        public Builder type(Enums.CardType type) {
            card.type = type;
            return this;
        }

        /**
         * Sets the card scheme / provider.
         *
         * @param provider Visa, Mastercard, etc.
         * @return this builder
         */
        public Builder provider(Enums.CardProvider provider) {
            card.provider = provider;
            return this;
        }

        /**
         * Builds and validates the {@link Card} instance.
         *
         * @return validated Card
         * @throws MissingParameterException if card number, expiry month, expiry year, or CVV is missing
         */
        public Card build() {
            if (card.number == null || card.number.isBlank())
                throw new MissingParameterException("Card number is required.");
            if (card.expiryMonth == null || card.expiryMonth.isBlank())
                throw new MissingParameterException("Expiry month is required.");
            if (card.expiryYear == null || card.expiryYear.isBlank())
                throw new MissingParameterException("Expiry year is required.");
            if (card.cvv == null || card.cvv.isBlank())
                throw new MissingParameterException("CVV is required.");
            return card;
        }
    }
}
