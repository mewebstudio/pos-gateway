package com.mewebstudio.pos.exception;

/**
 * GatewayException.
 *
 * <p>Base unchecked exception for all payment gateway errors.</p>
 * <p>All domain-specific exceptions extend this class.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see CryptException
 * @see HashMismatchException
 * @see MissingParameterException
 * @see UnsupportedPaymentModelException
 * @see UnsupportedTransactionTypeException
 */
public class GatewayException extends RuntimeException {
    /**
     * Constructs a new GatewayException with the given message.
     *
     * @param message error message
     */
    public GatewayException(String message) {
        super(message);
    }

    /**
     * Constructs a new GatewayException with a message and a cause.
     *
     * @param message error message
     * @param cause   the underlying cause
     */
    public GatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
