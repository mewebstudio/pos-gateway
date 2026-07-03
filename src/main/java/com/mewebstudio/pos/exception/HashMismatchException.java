package com.mewebstudio.pos.exception;

/**
 * HashMismatchException.
 *
 * <p>Thrown when the 3D Secure hash received from the bank does not match the locally computed value.</p>
 * <p>This indicates a possible tampering or misconfiguration and should abort the payment.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see GatewayException
 */
public class HashMismatchException extends GatewayException {
    /**
     * Constructs a HashMismatchException with the default message.
     */
    public HashMismatchException() {
        super("3D Secure hash verification failed.");
    }

    /**
     * Constructs a HashMismatchException with a custom message.
     *
     * @param message error message
     */
    public HashMismatchException(String message) {
        super(message);
    }
}
