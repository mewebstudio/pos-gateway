package com.mewebstudio.pos.model;

import java.util.Map;

/**
 * ThreeDFormData.
 *
 * <p>Holds all data required to render a 3D Secure redirect form:
 * the target gateway URL, the HTTP method, and the hidden input fields.</p>
 * <p>Call {@link #toHtmlForm()} to produce an auto-submitting HTML form string.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
public record ThreeDFormData(String gatewayUrl, String method, Map<String, String> inputs) {
    /**
     * Constructs a new ThreeDFormData instance with the specified gateway URL, HTTP method, and input fields.
     *
     * @param gatewayUrl The URL of the payment gateway to which the form will be submitted.
     * @param method     The HTTP method to be used for form submission (e.g., "POST").
     * @param inputs     A map of input field names and their corresponding values to be included in the form.
     */
    public ThreeDFormData {
    }

    /**
     * Constructs a new ThreeDFormData instance with the specified gateway URL and input fields.
     *
     * @param gatewayUrl The URL of the payment gateway to which the form will be submitted.
     * @param inputs     A map of input field names and their corresponding values to be included in the form.
     */
    public ThreeDFormData(String gatewayUrl, Map<String, String> inputs) {
        this(gatewayUrl, "POST", inputs);
    }

    /**
     * Returns the gateway URL to which the form will be submitted.
     *
     * @return The gateway URL as a string.
     */
    @Override
    public String gatewayUrl() {
        return gatewayUrl;
    }

    /**
     * Returns the HTTP method to be used for form submission (e.g., "POST").
     *
     * @return The HTTP method as a string.
     */
    @Override
    public String method() {
        return method;
    }

    /**
     * Returns the map of input field names and their corresponding values to be included in the form.
     *
     * @return A map of input field names and values.
     */
    @Override
    public Map<String, String> inputs() {
        return inputs;
    }

    /**
     * Generates an HTML form string that can be rendered in a web page and automatically submitted.
     *
     * @return A string containing the HTML form with hidden input fields and a script to submit the form.
     */
    public String toHtmlForm() {
        StringBuilder sb = new StringBuilder();
        sb.append("<form method=\"")
                .append(method).append("\" action=\"")
                .append(gatewayUrl)
                .append("\" id=\"pos3dForm\">\n");

        for (Map.Entry<String, String> entry : inputs.entrySet()) {
            sb.append("<input type=\"hidden\" name=\"").append(entry.getKey())
                    .append("\" value=\"").append(entry.getValue()).append("\"/>\n");
        }

        sb.append("</form>\n");
        sb.append("<script>document.getElementById('pos3dForm').submit();</script>\n");

        return sb.toString();
    }

    /**
     * Returns a string representation of the ThreeDFormData object, including the gateway URL and input fields.
     *
     * @return A string representation of the ThreeDFormData object.
     */
    @Override
    public String toString() {
        return String.format("ThreeDFormData{gatewayUrl='%s', inputs=%s}", gatewayUrl, inputs);
    }
}
