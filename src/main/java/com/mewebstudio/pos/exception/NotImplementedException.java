package com.mewebstudio.pos.exception;

/**
 * NotImplementedException.
 *
 * <p>Thrown when a gateway operation or method has not been implemented.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
public class NotImplementedException extends UnsupportedOperationException {
    /**
     * Constructs the exception with the default message.
     */
    public NotImplementedException() {
        super("Not implemented.");
    }

    /**
     * Constructs the exception with a custom message.
     *
     * @param message detail message
     */
    public NotImplementedException(String message) {
        super(message);
    }

    /**
     * Constructs the exception with a custom message and cause.
     *
     * @param message detail message
     * @param cause   root cause
     */
    public NotImplementedException(String message, Throwable cause) {
        super(message, cause);
    }
}
