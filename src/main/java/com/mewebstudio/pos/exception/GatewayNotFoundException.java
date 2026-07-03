package com.mewebstudio.pos.exception;

/**
 * GatewayNotFoundException.
 *
 * <p>Thrown when no gateway implementation can be found for the given account type or name
 * in the {@link com.mewebstudio.pos.Pos} factory registry.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see com.mewebstudio.pos.Pos
 */
public class GatewayNotFoundException extends GatewayException {
    /**
     * Constructs the exception with the default message.
     */
    public GatewayNotFoundException() {
        super("Gateway not found.");
    }

    /**
     * Constructs the exception with a custom message.
     *
     * @param message detail message
     */
    public GatewayNotFoundException(String message) {
        super(message);
    }

    /**
     * Constructs the exception with a custom message and cause.
     *
     * @param message detail message
     * @param cause   root cause
     */
    public GatewayNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
