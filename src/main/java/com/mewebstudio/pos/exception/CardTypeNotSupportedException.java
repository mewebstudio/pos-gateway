package com.mewebstudio.pos.exception;

/**
 * CardTypeNotSupportedException.
 *
 * <p>Thrown when the provided card type is not supported by the target gateway.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see GatewayException
 */
public class CardTypeNotSupportedException extends GatewayException {
    private final String cardType;

    /**
     * Constructs the exception with the unsupported card type.
     *
     * @param cardType the card type string that is not supported (e.g. "DEBIT")
     */
    public CardTypeNotSupportedException(String cardType) {
        super("Card type is not supported by this gateway: " + cardType);
        this.cardType = cardType;
    }

    /**
     * Constructs the exception with the unsupported card type and a custom message.
     *
     * @param cardType the card type string that is not supported
     * @param message  custom detail message
     */
    public CardTypeNotSupportedException(String cardType, String message) {
        super(message);
        this.cardType = cardType;
    }

    /**
     * Returns the card type that triggered this exception.
     *
     * @return unsupported card type string
     */
    public String getCardType() {
        return cardType;
    }
}
