package com.mewebstudio.pos.util;

import com.mewebstudio.pos.exception.GatewayException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Scanner;
import java.util.stream.Collectors;

/**
 * HttpClient.
 *
 * <p>Simple HTTP client utility for making requests to bank APIs.</p>
 * <p>Supports XML, JSON and form-encoded POST requests.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
public final class HttpClient {
    /**
     * Private constructor to prevent instantiation.
     */
    private HttpClient() {
    }

    /**
     * Sends an XML body via HTTP POST.
     *
     * @param url        target URL
     * @param xmlContent XML string
     * @return raw response body
     * @throws GatewayException on connection failure
     */
    public static String postXml(String url, String xmlContent) {
        return post(url, "application/xml; charset=UTF-8", xmlContent);
    }

    /**
     * Sends a JSON body via HTTP POST.
     *
     * @param url         target URL
     * @param jsonContent JSON string
     * @return raw response body
     * @throws GatewayException on connection failure
     */
    public static String postJson(String url, String jsonContent) {
        return post(url, "application/json; charset=UTF-8", jsonContent);
    }

    /**
     * Sends form-encoded data via HTTP POST.
     *
     * @param url    target URL
     * @param params key-value pairs
     * @return raw response body
     * @throws GatewayException on connection failure
     */
    public static String postForm(String url, Map<String, String> params) {
        String body = params.entrySet().stream()
                .map(e -> urlEncode(e.getKey()) + "=" + urlEncode(e.getValue()))
                .collect(Collectors.joining("&"));
        return post(url, "application/x-www-form-urlencoded", body);
    }

    /**
     * Performs a GET request.
     *
     * @param url    target URL
     * @param params optional query parameters
     * @return raw response body
     * @throws GatewayException on connection failure
     */
    public static String get(String url, Map<String, String> params) {
        if (params != null && !params.isEmpty()) {
            String query = params.entrySet().stream()
                    .map(e -> urlEncode(e.getKey()) + "=" + urlEncode(e.getValue()))
                    .collect(Collectors.joining("&"));
            url = url + "?" + query;
        }
        try {
            HttpURLConnection conn = openConnection(url, "GET");
            return readResponse(conn);
        } catch (IOException e) {
            throw new GatewayException("HTTP GET request failed: " + e.getMessage(), e);
        }
    }

    /**
     * Performs a POST request with the specified content type and body.
     *
     * @param url         the target URL
     * @param contentType the Content-Type header value
     * @param body        the request body
     * @return the response body as a string
     * @throws GatewayException on connection failure
     */
    private static String post(String url, String contentType, String body) {
        try {
            HttpURLConnection conn = openConnection(url, "POST");
            conn.setRequestProperty("Content-Type", contentType);
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
            return readResponse(conn);
        } catch (IOException e) {
            throw new GatewayException("HTTP POST request failed: " + e.getMessage(), e);
        }
    }

    /**
     * Opens an HttpURLConnection with the specified URL and method, setting timeouts and headers.
     *
     * @param url    the target URL
     * @param method the HTTP method (GET, POST, etc.)
     * @return the opened HttpURLConnection
     * @throws IOException if an I/O error occurs
     */
    private static HttpURLConnection openConnection(String url, String method) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(30_000);
        conn.setReadTimeout(60_000);
        conn.setRequestProperty("Accept", "*/*");
        return conn;
    }

    /**
     * Reads the response from the connection, handling both success and error streams.
     *
     * @param conn the HttpURLConnection
     * @return the response body as a string
     * @throws IOException if an I/O error occurs
     */
    private static String readResponse(HttpURLConnection conn) throws IOException {
        int code = conn.getResponseCode();
        InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        try (Scanner scanner = new Scanner(is, StandardCharsets.UTF_8).useDelimiter("\\A")) {
            return scanner.hasNext() ? scanner.next() : "";
        }
    }

    /**
     * URL-encodes a string using UTF-8.
     *
     * @param value string to encode
     * @return URL-encoded string
     */
    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return value;
        }
    }
}
