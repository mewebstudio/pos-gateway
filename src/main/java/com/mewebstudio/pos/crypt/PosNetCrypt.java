package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.exception.CryptException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.PosNetAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mewebstudio.pos.exception.NotImplementedException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;

/**
 * PosNetCrypt.
 *
 * <p>Hash implementation for the PosNet (Yapı Kredi Bank) payment gateway.</p>
 * <p>Uses SHA-256 with Base64 encoding and ";" separator.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class PosNetCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(PosNetCrypt.class);

    private static final String POSNET_HASH_ALGORITHM = "SHA-256";

    private static final String POSNET_SEPARATOR = ";";

    /**
     * {@inheritDoc}
     *
     * <p>Not used for PosNet 3D form data.</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        throw new NotImplementedException("create3DHash is not used for PosNet.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Verifies the MAC value in the callback using mdStatus, xid, amount, currency,
     * merchantId and security data (SHA-256 of storeKey;terminalId).</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        PosNetAccount posNetAccount = cast(account);
        if (posNetAccount.getStoreKey() == null) {
            throw new MissingParameterException("Store key is missing!");
        }
        String securityData = createSecurityData(posNetAccount.getStoreKey(), posNetAccount.getTerminalId());
        String input = String.join(POSNET_SEPARATOR, Arrays.asList(
                callbackData.getOrDefault("mdStatus", ""),
                callbackData.getOrDefault("xid", ""),
                callbackData.getOrDefault("amount", ""),
                callbackData.getOrDefault("currency", ""),
                posNetAccount.getMerchantId(),
                securityData
        ));
        String actual = hashStringSha256(input);
        String expected = callbackData.getOrDefault("mac", "");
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
     * <p>Hash order: orderId | amount | currency | merchantId | SHA-256(storeKey;terminalId)</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        PosNetAccount posNetAccount = cast(account);
        if (posNetAccount.getStoreKey() == null) {
            throw new MissingParameterException("Store key is missing!");
        }
        String securityData = createSecurityData(posNetAccount.getStoreKey(), posNetAccount.getTerminalId());
        String input = String.join(POSNET_SEPARATOR, Arrays.asList(
                String.valueOf(requestData.getOrDefault("orderId", "")),
                String.valueOf(requestData.getOrDefault("amount", "")),
                String.valueOf(requestData.getOrDefault("currency", "")),
                posNetAccount.getMerchantId(),
                securityData
        ));
        return hashStringSha256(input);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Hashes the input string using SHA-256 and encodes the result in Base64.</p>
     */
    @Override
    public String hashString(String str, String encryptionKey) {
        return hashStringSha256(str);
    }

    /**
     * Creates security data: Base64(SHA-256(storeKey;terminalId)).
     *
     * @param storeKey   store key
     * @param terminalId terminal ID
     * @return Base64-encoded SHA-256 hash
     */
    public String createSecurityData(String storeKey, String terminalId) {
        String input = storeKey + POSNET_SEPARATOR + terminalId;
        return hashStringSha256(input);
    }

    /**
     * Hashes the input string using SHA-256 and encodes the result in Base64.
     *
     * @param input the string to hash
     * @return the Base64-encoded SHA-256 hash of the input string
     * @throws CryptException if the hashing algorithm is not available
     */
    private String hashStringSha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance(POSNET_HASH_ALGORITHM);
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            throw new CryptException("SHA-256 hashing failed.", e);
        }
    }

    /**
     * Casts IAccount to PosNetAccount, throwing an exception if the type is incorrect.
     *
     * @param account the IAccount instance to cast
     * @return the cast PosNetAccount instance
     * @throws IllegalArgumentException if the account is not an instance of PosNetAccount
     */
    private PosNetAccount cast(IAccount account) {
        if (!(account instanceof PosNetAccount)) {
            throw new IllegalArgumentException("Expected PosNetAccount but got: " + account.getClass().getName());
        }
        return (PosNetAccount) account;
    }
}
