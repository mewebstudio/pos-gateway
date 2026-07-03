package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.model.account.IAccount;

import java.util.Map;

/**
 * ICrypt.
 *
 * <p>Interface that must be implemented by all crypt classes.</p>
 * <p>Provides hash creation and verification methods for gateway security.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
public interface ICrypt {
    /**
     * Generates a cryptographically random hex string.
     *
     * @param length desired string length
     * @return random hex string
     */
    String generateRandomString(int length);

    /**
     * Hashes a string using the gateway-specific algorithm.
     *
     * @param str           input string
     * @param encryptionKey optional HMAC key (null for plain hash)
     * @return base64 or hex encoded hash
     */
    String hashString(String str, String encryptionKey);

    /**
     * Creates the 3D Secure hash from form input data.
     *
     * @param account    gateway account
     * @param formInputs form fields that will be sent to the bank's 3D gateway
     * @return hash value to include in the form
     */
    String create3DHash(IAccount account, Map<String, String> formInputs);

    /**
     * Verifies the 3D Secure hash returned in the bank callback.
     *
     * @param account      gateway account
     * @param callbackData POST data received from bank in callback
     * @return true if hash matches
     */
    boolean check3DHash(IAccount account, Map<String, String> callbackData);

    /**
     * Creates a hash for non-3D (API) requests.
     *
     * @param account     gateway account
     * @param requestData request fields used in hash computation
     * @return computed hash
     */
    String createHash(IAccount account, Map<String, Object> requestData);
}
