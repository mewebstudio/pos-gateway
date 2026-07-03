package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.exception.CryptException;
import com.mewebstudio.pos.model.account.EstPosAccount;
import com.mewebstudio.pos.model.account.IAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mewebstudio.pos.exception.NotImplementedException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * EstV3PosCrypt.
 *
 * <p>Hash implementation for the EstPos V3 gateway (Payten/Asseco).</p>
 * <p>Uses SHA-512 with Base64 encoding. All form inputs are sorted (natural, case-insensitive),
 * then the store key is appended. Pipe characters and backslashes are escaped.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class EstV3PosCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(EstV3PosCrypt.class);

    private static final String SEPARATOR = "|";

    /**
     * {@inheritDoc}
     *
     * <p>Algorithm:
     * <ol>
     *   <li>Sort inputs by key (natural, case-insensitive)</li>
     *   <li>Remove hash/encoding/nationalidno keys</li>
     *   <li>Append store key as last element</li>
     *   <li>Escape '\' → '\\' and '|' → '\|' in values</li>
     *   <li>Join with '|', SHA-512, Base64-encode</li>
     * </ol>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        EstPosAccount estAccount = cast(account);
        TreeMap<String, String> sorted = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        sorted.putAll(formInputs);
        sorted.remove("hash");
        sorted.remove("Hash");
        sorted.remove("HASH");
        sorted.remove("encoding");
        sorted.remove("Encoding");
        sorted.remove("nationalidno");
        sorted.remove("NationalIdNo");

        List<String> values = new ArrayList<>(sorted.values());
        values.add(estAccount.getStoreKey());

        List<String> escaped = new ArrayList<>();
        for (String v : values) {
            String s = v != null ? v : "";
            s = s.replace("\\", "\\\\");
            s = s.replace(SEPARATOR, "\\" + SEPARATOR);
            escaped.add(s);
        }
        String hashStr = String.join(SEPARATOR, escaped);
        return hashStringSha512Base64(hashStr);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Same algorithm as {@link #create3DHash}: rebuilds hash from callback data
     * (excluding HASH field) and compares to the received HASH value.</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        String actual = create3DHash(account, callbackData);
        String expected = callbackData.getOrDefault("HASH", callbackData.getOrDefault("hash", ""));
        if (expected.equals(actual)) {
            logger.debug("3D hash check passed.");
            return true;
        }
        logger.error("3D hash check failed. expected={}, actual={}", expected, actual);
        return false;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Not used for EstV3Pos API requests.</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        throw new NotImplementedException("createHash is not used for EstV3Pos.");
    }

    /**
     * {@inheritDoc}
     *
     * @param str           input to hash
     * @param encryptionKey ignored in base implementation (HMAC subclasses override)
     * @return Base64-encoded SHA-512 hash of the input string
     */
    @Override
    public String hashString(String str, String encryptionKey) {
        return hashStringSha512Base64(str);
    }

    /**
     * Hashes the input string using SHA-512 and encodes the result in Base64.
     *
     * @param input the string to hash
     * @return the Base64-encoded SHA-512 hash of the input string
     * @throws CryptException if the hashing algorithm is not available
     */
    private String hashStringSha512Base64(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-512");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            throw new CryptException("SHA-512 hashing failed.", e);
        }
    }

    /**
     * Casts the given IAccount to EstPosAccount, throwing an exception if the cast is invalid.
     *
     * @param account the IAccount instance to cast
     * @return the cast EstPosAccount instance
     * @throws IllegalArgumentException if the account is not an instance of EstPosAccount
     */
    private EstPosAccount cast(IAccount account) {
        if (!(account instanceof EstPosAccount)) {
            throw new IllegalArgumentException("Expected EstPosAccount but got: " + account.getClass().getName());
        }
        return (EstPosAccount) account;
    }
}
