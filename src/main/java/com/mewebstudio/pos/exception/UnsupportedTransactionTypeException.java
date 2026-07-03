package com.mewebstudio.pos.exception;

/**
 * UnsupportedTransactionTypeException.
 *
 * <p>Thrown when the requested {@link com.mewebstudio.pos.Enums.TransactionType} is not supported
 * by the current gateway implementation.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see GatewayException
 * @see com.mewebstudio.pos.Enums.TransactionType
 */
public class UnsupportedTransactionTypeException extends GatewayException {
    /**
     * Constructs an UnsupportedTransactionTypeException with the default message.
     */
    public UnsupportedTransactionTypeException() {
        super("Unsupported transaction type for this gateway.");
    }

    /**
     * Constructs an UnsupportedTransactionTypeException with a custom message.
     *
     * @param message error message
     */
    public UnsupportedTransactionTypeException(String message) {
        super(message);
    }
}
