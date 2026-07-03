package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.exception.CryptException;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.ToslaPosAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mewebstudio.pos.exception.NotImplementedException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;

/**
 * ToslaPosCrypt.
 *
 * <p>Hash implementation for the Tosla payment gateway.</p>
 * <p>Uses SHA-512 with Base64 encoding.</p>
 *
 * <p>Hash order: storeKey + clientId + apiUser + rnd + timeSpan</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class ToslaPosCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(ToslaPosCrypt.class);

    /**
     * {@inheritDoc}
     *
     * <p>Not used in Tosla 3D flow — enrollment check is used instead.</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        throw new NotImplementedException("ToslaPos uses enrollment check flow, not a static 3D hash.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Verifies using HashParameters field with ',' separator; adds clientId and apiUser from account.</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        ToslaPosAccount tAccount = cast(account);
        String hashParams = callbackData.getOrDefault("HashParameters", "");
        // Build input: params joined by comma separator, then add account fields
        StringBuilder input = new StringBuilder();
        if (!hashParams.isEmpty()) {
            for (String param : hashParams.split(",")) {
                input.append(callbackData.getOrDefault(param, "")).append(",");
            }
        }
        input.append(tAccount.getClientId()).append(",");
        input.append(tAccount.getUsername());

        String actual = hashStringSha512Base64(input.toString());
        String expected = callbackData.getOrDefault("Hash", "");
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
     * <p>Hash order: storeKey + clientId + apiUser + rnd + timeSpan</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        ToslaPosAccount tAccount = cast(account);
        String rnd = String.valueOf(requestData.getOrDefault("rnd", ""));
        String timeSpan = String.valueOf(requestData.getOrDefault("timeSpan", ""));
        String input = tAccount.getStoreKey()
                + tAccount.getClientId()
                + tAccount.getUsername()
                + rnd
                + timeSpan;
        return hashStringSha512Base64(input);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Hashes the input string using SHA-512 and encodes the result in Base64.</p>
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
     * Casts IAccount to ToslaPosAccount, throwing an exception if the type is incorrect.
     *
     * @param account the IAccount instance to cast
     * @return the cast ToslaPosAccount instance
     * @throws IllegalArgumentException if the account is not an instance of ToslaPosAccount
     */
    private ToslaPosAccount cast(IAccount account) {
        if (!(account instanceof ToslaPosAccount)) {
            throw new IllegalArgumentException("Expected ToslaPosAccount but got: " + account.getClass().getName());
        }
        return (ToslaPosAccount) account;
    }
}
