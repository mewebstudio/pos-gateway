package com.mewebstudio.pos.exception;

/**
 * MissingParameterException.
 *
 * <p>Thrown when a required parameter is absent from the gateway request or response.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see GatewayException
 */
public class MissingParameterException extends GatewayException {
    /**
     * Constructs a MissingParameterException with the given message.
     *
     * @param message error message describing the missing parameter
     */
    public MissingParameterException(String message) {
        super(message);
    }
}
