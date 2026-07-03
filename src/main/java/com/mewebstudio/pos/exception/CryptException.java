package com.mewebstudio.pos.exception;

/**
 * CryptException.
 *
 * <p>Thrown when a cryptographic operation (hashing or signature verification) fails.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see GatewayException
 */
public class CryptException extends GatewayException {
    /**
     * Constructs a new CryptException with the given message.
     *
     * @param message error message
     */
    public CryptException(String message) {
        super(message);
    }

    /**
     * Constructs a new CryptException with a message and a cause.
     *
     * @param message error message
     * @param cause   the underlying cause
     */
    public CryptException(String message, Throwable cause) {
        super(message, cause);
    }
}
