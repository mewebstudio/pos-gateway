package com.mewebstudio.pos.exception;

/**
 * GatewayClassNullException.
 *
 * <p>Thrown when the gateway class is null or not configured in the factory registry.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see GatewayNotFoundException
 */
public class GatewayClassNullException extends GatewayException {
    /**
     * Constructs the exception with the default message.
     */
    public GatewayClassNullException() {
        super("Gateway class must be specified.");
    }

    /**
     * Constructs the exception with a custom message.
     *
     * @param message detail message
     */
    public GatewayClassNullException(String message) {
        super(message);
    }

    /**
     * Constructs the exception with a custom message and cause.
     *
     * @param message detail message
     * @param cause   root cause
     */
    public GatewayClassNullException(String message, Throwable cause) {
        super(message, cause);
    }
}
