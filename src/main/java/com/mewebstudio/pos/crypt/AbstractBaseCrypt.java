package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.exception.CryptException;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AbstractBaseCrypt.
 *
 * <p>Base class for all crypt implementations.</p>
 * <p>Provides common hashing and helper utilities.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see ICrypt
 */
public abstract class AbstractBaseCrypt {
    protected static final String HASH_ALGORITHM = "SHA-1";

    protected static final String HASH_SEPARATOR = "";

    private static final String HEX_CHARS = "0123456789ABCDEF";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /**
     * Generates a random hexadecimal string of the given length.
     *
     * @param length desired length
     * @return random hex string
     */
    public String generateRandomString(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(HEX_CHARS.charAt(SECURE_RANDOM.nextInt(HEX_CHARS.length())));
        }
        return sb.toString();
    }

    /**
     * Hashes the string with SHA-1 and encodes the result as Base64.
     *
     * @param str           input to hash
     * @param encryptionKey ignored in base implementation (HMAC subclasses override)
     * @return Base64-encoded SHA-1 hash
     * @throws CryptException if the hash algorithm is unavailable
     */
    public String hashString(String str, String encryptionKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            byte[] bytes = digest.digest(str.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            throw new CryptException("Hashing failed: " + e.getMessage(), e);
        }
    }

    /**
     * Builds a hash value from selected fields in a data map.
     *
     * <p>Looks up {@code hashParamsKey} in data, splits it by {@code separator},
     * then concatenates the corresponding field values plus the store key, and hashes.</p>
     *
     * @param storeKey      the store/secret key appended to the hash input
     * @param data          the full data map (callback or response fields)
     * @param hashParamsKey field name that contains the ordered list of hash parameters
     * @param separator     separator character between parameter names
     * @return computed hash string
     */
    public String hashFromParams(String storeKey, Map<String, String> data, String hashParamsKey, String separator) {
        String hashParams = data.getOrDefault(hashParamsKey, "");
        if (hashParams.isEmpty()) {
            return "";
        }
        List<String> paramNames = Arrays.asList(hashParams.split(separator));
        String hashInput = buildHashInput(data, paramNames, storeKey);
        return hashString(hashInput, storeKey);
    }

    /**
     * Concatenates hash parameters and appends the store key.
     *
     * @param data       source data map
     * @param paramNames ordered list of field names to include
     * @param storeKey   key to append at the end
     * @return concatenated string ready for hashing
     */
    protected String buildHashInput(Map<String, String> data, List<String> paramNames, String storeKey) {
        String values = paramNames.stream()
                .map(key -> data.getOrDefault(key, ""))
                .collect(Collectors.joining(HASH_SEPARATOR));
        return concatenateHashKey(storeKey, values);
    }

    /**
     * Appends the hash key to the existing hash string.
     *
     * <p>Default: hashString + storeKey. Subclasses may override.</p>
     *
     * @param hashKey    store/secret key
     * @param hashString concatenated parameter values
     * @return final string to be hashed
     */
    protected String concatenateHashKey(String hashKey, String hashString) {
        return hashString + hashKey;
    }
}
