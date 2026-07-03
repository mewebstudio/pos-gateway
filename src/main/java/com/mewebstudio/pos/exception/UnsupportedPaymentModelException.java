package com.mewebstudio.pos.exception;

/**
 * UnsupportedPaymentModelException.
 *
 * <p>Thrown when the requested {@link com.mewebstudio.pos.Enums.PaymentModel} is not supported
 * by the current gateway implementation.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see GatewayException
 * @see com.mewebstudio.pos.Enums.PaymentModel
 */
public class UnsupportedPaymentModelException extends GatewayException {
    /**
     * Constructs an UnsupportedPaymentModelException with the default message.
     */
    public UnsupportedPaymentModelException() {
        super("Unsupported payment model for this gateway.");
    }

    /**
     * Constructs an UnsupportedPaymentModelException with a custom message.
     *
     * @param message error message
     */
    public UnsupportedPaymentModelException(String message) {
        super(message);
    }
}
