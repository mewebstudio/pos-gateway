package com.mewebstudio.pos.exception;

/**
 * CardTypeRequiredException.
 *
 * <p>Thrown when a gateway requires the card type to be specified but it was not provided.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see GatewayException
 */
public class CardTypeRequiredException extends GatewayException {
    private final String gatewayName;

    /**
     * Constructs the exception with the gateway name that requires the card type.
     *
     * @param gatewayName name of the gateway that raised this requirement
     */
    public CardTypeRequiredException(String gatewayName) {
        super("Card type is required for this gateway: " + gatewayName);
        this.gatewayName = gatewayName;
    }

    /**
     * Constructs the exception with a custom message and the gateway name.
     *
     * @param gatewayName name of the gateway that raised this requirement
     * @param message     custom detail message
     */
    public CardTypeRequiredException(String gatewayName, String message) {
        super(message);
        this.gatewayName = gatewayName;
    }

    /**
     * Returns the name of the gateway that requires the card type.
     *
     * @return gateway name
     */
    public String getGatewayName() {
        return gatewayName;
    }
}
