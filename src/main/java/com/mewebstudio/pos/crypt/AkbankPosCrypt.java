package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.model.account.AkbankPosAccount;
import com.mewebstudio.pos.model.account.IAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mewebstudio.pos.exception.NotImplementedException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;

/**
 * AkbankPosCrypt.
 *
 * <p>Hash implementation for Akbank new-generation payment gateway (JSON API).</p>
 * <p>Uses HMAC-SHA-512 with Base64 encoding.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class AkbankPosCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(AkbankPosCrypt.class);

    /**
     * {@inheritDoc}
     *
     * <p>Hash order: paymentModel | txnCode | merchantSafeId | terminalSafeId |
     * orderId | lang | amount | ccbRewardAmount | pcbRewardAmount |
     * xcbRewardAmount | currencyCode | installCount | okUrl | failUrl |
     * emailAddress | subMerchantId | creditCard | expiredDate | cvv |
     * randomNumber | requestDateTime | b2bIdentityNumber</p>
     * <p>Key: account secretKey</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        AkbankPosAccount akAccount = cast(account);
        String input = String.join("", Arrays.asList(
                formInputs.getOrDefault("paymentModel", ""),
                formInputs.getOrDefault("txnCode", ""),
                formInputs.getOrDefault("merchantSafeId", ""),
                formInputs.getOrDefault("terminalSafeId", ""),
                formInputs.getOrDefault("orderId", ""),
                formInputs.getOrDefault("lang", ""),
                formInputs.getOrDefault("amount", ""),
                formInputs.getOrDefault("ccbRewardAmount", ""),
                formInputs.getOrDefault("pcbRewardAmount", ""),
                formInputs.getOrDefault("xcbRewardAmount", ""),
                formInputs.getOrDefault("currencyCode", ""),
                formInputs.getOrDefault("installCount", ""),
                formInputs.getOrDefault("okUrl", ""),
                formInputs.getOrDefault("failUrl", ""),
                formInputs.getOrDefault("emailAddress", ""),
                formInputs.getOrDefault("subMerchantId", ""),
                formInputs.getOrDefault("creditCard", ""),
                formInputs.getOrDefault("expiredDate", ""),
                formInputs.getOrDefault("cvv", ""),
                formInputs.getOrDefault("randomNumber", ""),
                formInputs.getOrDefault("requestDateTime", ""),
                formInputs.getOrDefault("b2bIdentityNumber", "")
        ));
        return hashString(input, akAccount.getSecretKey());
    }

    /**
     * {@inheritDoc}
     *
     * <p>Verifies the callback hash using hashParams field with '+' separator.</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        AkbankPosAccount akAccount = cast(account);
        if (akAccount.getSecretKey() == null) {
            throw new MissingParameterException("Secret key is missing!");
        }
        String actual = hashFromParams(akAccount.getSecretKey(), callbackData, "hashParams", "\\+");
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
     * <p>Not used for Akbank API requests.</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        throw new NotImplementedException("createHash is not used for AkbankPos.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>HMAC-SHA-512 with the encryption key, Base64 encoded.</p>
     */
    @Override
    public String hashString(String str, String encryptionKey) {
        if (encryptionKey == null) {
            throw new MissingParameterException("Encryption key is required for AkbankPos hashing.");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(encryptionKey.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            byte[] bytes = mac.doFinal(str.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            throw new com.mewebstudio.pos.exception.CryptException("HMAC-SHA512 hashing failed.", e);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>For Akbank, the hash key is not concatenated with the hash string.</p>
     */
    @Override
    protected String concatenateHashKey(String hashKey, String hashString) {
        return hashString;
    }

    /**
     * Casts IAccount to AkbankPosAccount, throwing an exception if the type is incorrect.
     *
     * @param account the IAccount instance to cast
     * @return the cast AkbankPosAccount instance
     * @throws IllegalArgumentException if the account is not an instance of AkbankPosAccount
     */
    private AkbankPosAccount cast(IAccount account) {
        if (!(account instanceof AkbankPosAccount)) {
            throw new IllegalArgumentException("Expected AkbankPosAccount but got: " + account.getClass().getName());
        }
        return (AkbankPosAccount) account;
    }
}
