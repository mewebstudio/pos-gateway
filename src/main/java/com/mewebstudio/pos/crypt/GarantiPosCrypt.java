package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.exception.CryptException;
import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.model.account.GarantiPosAccount;
import com.mewebstudio.pos.model.account.IAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Map;

/**
 * GarantiPosCrypt.
 *
 * <p>Hash implementation for Garanti BBVA payment gateway.</p>
 * <p>Uses SHA-512 for 3D hash and SHA-1 for security data.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class GarantiPosCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(GarantiPosCrypt.class);

    /**
     * {@inheritDoc}
     *
     * <p>Hash order: terminalId | orderId | amount | currency | successUrl |
     * failUrl | txType | installment | storeKey | securityData</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        GarantiPosAccount gAccount = cast(account);
        String securityData = createSecurityData(gAccount, formInputs.get("terminalid"), false);
        String input = String.join(HASH_SEPARATOR, Arrays.asList(
                formInputs.getOrDefault("terminalid", ""),
                formInputs.getOrDefault("orderid", ""),
                formInputs.getOrDefault("txnamount", ""),
                formInputs.getOrDefault("txncurrencycode", ""),
                formInputs.getOrDefault("successurl", ""),
                formInputs.getOrDefault("errorurl", ""),
                formInputs.getOrDefault("txntype", ""),
                formInputs.getOrDefault("txninstallmentcount", ""),
                gAccount.getStoreKey(),
                securityData
        ));
        return hashSha512Upper(input);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Reconstructs hash from hashparams field in callback data.</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        GarantiPosAccount gAccount = cast(account);
        if (gAccount.getStoreKey() == null) {
            throw new MissingParameterException("Store key is missing!");
        }
        String actual = hashFromParams(gAccount.getStoreKey(), callbackData, "hashparams", ":");
        String expected = callbackData.getOrDefault("hash", "");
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
     * <p>Hash order: orderId | terminalId | cardNumber | amount | currency | securityData</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        GarantiPosAccount gAccount = cast(account);
        String terminalId = String.valueOf(requestData.getOrDefault("terminalId", gAccount.getTerminalId()));
        String txType = String.valueOf(requestData.getOrDefault("txType", ""));
        boolean isRefundOrVoid = txType.equals("void") || txType.equals("refund");
        String securityData = createSecurityData(gAccount, terminalId, isRefundOrVoid);
        String input = String.join(HASH_SEPARATOR, Arrays.asList(
                String.valueOf(requestData.getOrDefault("orderId", "")),
                terminalId,
                String.valueOf(requestData.getOrDefault("cardNumber", "")),
                String.valueOf(requestData.getOrDefault("amount", "")),
                String.valueOf(requestData.getOrDefault("currency", "")),
                securityData
        ));
        return hashSha512Upper(input);
    }

    /**
     * Creates security data: SHA-1(password + terminalId padded to 9 digits), uppercase hex.
     *
     * @param account    Garanti account
     * @param terminalId terminal ID
     * @param isRefund   whether this is a refund/void
     * @return uppercase hex SHA-1 of (password + padded terminalId)
     */
    public String createSecurityData(GarantiPosAccount account, String terminalId, boolean isRefund) {
        String password = isRefund ? account.getRefundPassword() : account.getPassword();
        String paddedTerminal = String.format("%09d", Long.parseLong(terminalId));
        String input = password + paddedTerminal;
        return hashSha1Upper(input);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Base implementation uses SHA-512, subclasses may override for HMAC.</p>
     */
    @Override
    public String hashString(String str, String encryptionKey) {
        return hashSha512Upper(str);
    }

    /**
     * Hashes the input string using SHA-512 and returns the result as an uppercase hexadecimal string.
     *
     * @param input the string to hash
     * @return the uppercase hexadecimal SHA-512 hash of the input string
     * @throws CryptException if the hashing algorithm is not available
     */
    private String hashSha512Upper(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-512");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return bytesToHexUpper(bytes);
        } catch (Exception e) {
            throw new CryptException("SHA-512 hashing failed.", e);
        }
    }

    /**
     * Hashes the input string using SHA-1 and returns the result as an uppercase hexadecimal string.
     *
     * @param input the string to hash
     * @return the uppercase hexadecimal SHA-1 hash of the input string
     * @throws CryptException if the hashing algorithm is not available
     */
    private String hashSha1Upper(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return bytesToHexUpper(bytes);
        } catch (Exception e) {
            throw new CryptException("SHA-1 hashing failed.", e);
        }
    }

    /**
     * Converts a byte array to an uppercase hexadecimal string.
     *
     * @param bytes the byte array to convert
     * @return the uppercase hexadecimal representation of the byte array
     */
    private String bytesToHexUpper(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02X", b));
        }
        return sb.toString();
    }

    /**
     * Casts the given IAccount to GarantiPosAccount, throwing an exception if the cast is invalid.
     *
     * @param account the IAccount instance to cast
     * @return the cast GarantiPosAccount instance
     * @throws IllegalArgumentException if the account is not an instance of GarantiPosAccount
     */
    private GarantiPosAccount cast(IAccount account) {
        if (!(account instanceof GarantiPosAccount)) {
            throw new IllegalArgumentException("Expected GarantiPosAccount but got: " + account.getClass().getName());
        }
        return (GarantiPosAccount) account;
    }
}
