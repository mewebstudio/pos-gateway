package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.exception.CryptException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.PosNetAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;

/**
 * PosNetV1PosCrypt.
 *
 * <p>Hash implementation for PosNet V1 (Yapı Kredi JSON API).</p>
 * <p>Uses SHA-256 with Base64 encoding and no separator between values.</p>
 *
 * <p>Hash order for 3D: MerchantNo + TerminalNo + [CardNo] + [Cvv] + [ExpiredDate] + Amount + storeKey</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class PosNetV1PosCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(PosNetV1PosCrypt.class);

    /**
     * {@inheritDoc}
     *
     * <p>Hash order: MerchantNo + TerminalNo + CardNo (optional) + Cvv (optional) + ExpiredDate (optional) + Amount + storeKey</p>
     * <p>No separator used between values.</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        PosNetAccount posNetAccount = cast(account);
        if (posNetAccount.getStoreKey() == null) {
            throw new MissingParameterException("Store key is missing!");
        }
        String input = formInputs.getOrDefault("MerchantNo", "")
                + formInputs.getOrDefault("TerminalNo", "")
                + formInputs.getOrDefault("CardNo", "")
                + formInputs.getOrDefault("Cvv", "")
                + formInputs.getOrDefault("ExpiredDate", "")
                + formInputs.getOrDefault("Amount", "")
                + posNetAccount.getStoreKey();
        return hashStringSha256(input);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Verifies using MacParams field with ':' separator.</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        PosNetAccount posNetAccount = cast(account);
        if (posNetAccount.getStoreKey() == null) {
            throw new MissingParameterException("Store key is missing!");
        }
        String actual = hashFromParams(posNetAccount.getStoreKey(), callbackData, "MacParams", ":");
        String expected = callbackData.getOrDefault("Mac", "");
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
     * <p>Hash order for provision: MerchantNo + TerminalNo + SecureTransactionId + Amount + storeKey</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        PosNetAccount posNetAccount = cast(account);
        if (posNetAccount.getStoreKey() == null) {
            throw new MissingParameterException("Store key is missing!");
        }
        @SuppressWarnings("unchecked")
        Map<String, String> threeDSecureData = (Map<String, String>) requestData.get("ThreeDSecureData");
        String secureTransactionId = threeDSecureData != null
                ? threeDSecureData.getOrDefault("SecureTransactionId", "") : "";
        String input = String.valueOf(requestData.getOrDefault("MerchantNo", ""))
                + requestData.getOrDefault("TerminalNo", "")
                + secureTransactionId
                + requestData.getOrDefault("Amount", "")
                + posNetAccount.getStoreKey();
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
     * Hashes the input string using SHA-256 and encodes the result in Base64.
     *
     * @param input the string to hash
     * @return the Base64-encoded SHA-256 hash of the input string
     * @throws CryptException if the hashing algorithm is not available
     */
    private String hashStringSha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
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
