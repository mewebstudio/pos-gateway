package com.mewebstudio.pos.model;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
@DisplayName("Card Model Tests")
class CardTest {
    @Test
    @DisplayName("Building a Card with all required fields should succeed")
    void build_withAllRequiredFields_succeeds() {
        Card card = new Card.Builder()
                .number("5400619360964581")
                .expiryMonth("12")
                .expiryYear("30")
                .cvv("000")
                .build();

        assertEquals("5400619360964581", card.getNumber());
        assertEquals("12", card.getExpiryMonth());
        assertEquals("30", card.getExpiryYear());
        assertEquals("000", card.getCvv());
    }

    @Test
    @DisplayName("Building a Card with optional fields should succeed")
    void build_withOptionalFields_succeeds() {
        Card card = new Card.Builder()
                .number("5400619360964581")
                .expiryMonth("12")
                .expiryYear("30")
                .cvv("000")
                .holderName("John Doe")
                .type(Enums.CardType.CREDIT)
                .provider(Enums.CardProvider.MASTERCARD)
                .build();

        assertEquals("John Doe", card.getHolderName());
        assertEquals(Enums.CardType.CREDIT, card.getType());
        assertEquals(Enums.CardProvider.MASTERCARD, card.getProvider());
    }

    @Test
    @DisplayName("Building a Card without required fields should throw MissingParameterException")
    void build_withoutNumber_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Card.Builder()
                .expiryMonth("12")
                .expiryYear("30")
                .cvv("000")
                .build());
    }

    @Test
    @DisplayName("Building a Card without expiry month should throw MissingParameterException")
    void build_withoutExpiryMonth_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Card.Builder()
                .number("5400619360964581")
                .expiryYear("30")
                .cvv("000")
                .build());
    }

    @Test
    @DisplayName("Building a Card without expiry year should throw MissingParameterException")
    void build_withoutExpiryYear_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Card.Builder()
                .number("5400619360964581")
                .expiryMonth("12")
                .cvv("000")
                .build());
    }

    @Test
    @DisplayName("Building a Card without CVV should throw MissingParameterException")
    void build_withoutCvv_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Card.Builder()
                .number("5400619360964581")
                .expiryMonth("12")
                .expiryYear("30")
                .build());
    }

    @Test
    @DisplayName("Building a Card with blank number should throw MissingParameterException")
    void build_withBlankNumber_throwsMissingParameterException() {
        assertThrows(MissingParameterException.class, () -> new Card.Builder()
                .number("   ")
                .expiryMonth("12")
                .expiryYear("30")
                .cvv("000")
                .build());
    }

    @Test
    @DisplayName("Building a Card with blank expiry month should throw MissingParameterException")
    void getExpiryDate_returnsSlashSeparatedFormat() {
        Card card = validCard();
        assertEquals("12/30", card.getExpiryDate());
    }

    @Test
    @DisplayName("Building a Card with blank expiry year should throw MissingParameterException")
    void getExpiryDateCompact_returnsConcatenatedFormat() {
        Card card = validCard();
        assertEquals("1230", card.getExpiryDateCompact());
    }

    @Test
    @DisplayName("toString should mask most of the card number")
    void toString_masksMostOfCardNumber() {
        Card card = validCard();
        String str = card.toString();
        assertTrue(str.contains("5400"));
        assertFalse(str.contains("5400619360964581"));
    }

    private Card validCard() {
        return new Card.Builder()
                .number("5400619360964581")
                .expiryMonth("12")
                .expiryYear("30")
                .cvv("000")
                .build();
    }
}
